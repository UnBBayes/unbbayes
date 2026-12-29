package unbbayes.web.auth;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * Personal access tokens, with which a script acts as an account in REST v1 (login ADR docs/design/web-login.md §6,
 * #1352), in PostgreSQL. A token is {@code ubb_pat_<id>_<secret>}: the id finds its row and may be quoted in a report, and
 * the server keeps only a hash of the secret. Every request asks the database, so a revoked token is over for the next one.
 */
@Component
@ConditionalOnSignIn
public class ApiTokens {

	/** The most tokens of one account that work at the same time. */
	static final int MOST = 20;

	/** The longest a token can last. */
	static final Duration LONGEST = Duration.ofDays(365);

	/** How precise {@code last_used_at} is, so that a busy script does not write to the database with each request. */
	static final Duration USED_EVERY = Duration.ofHours(1);

	/** How long a token that is over is kept, for whoever has to look into what happened. */
	static final Duration KEEP_ENDED = Duration.ofDays(30);

	/** What every token starts with, for the secret scanners that look for it. */
	static final String PREFIX = "ubb_pat_";

	private static final Pattern FORM = Pattern.compile(PREFIX + "([a-z2-7]{12})_([A-Za-z0-9_-]{43})");
	private static final String BASE32 = "abcdefghijklmnopqrstuvwxyz234567";
	private static final int ID_LENGTH = 12;
	private static final SecureRandom RANDOM = new SecureRandom();

	/**
	 * A token as its owner sees it; the secret is known only at the moment it is made.
	 *
	 * @param lastUsedAt null if it was never used
	 */
	public record Token(String id, String name, Set<String> scopes, Instant createdAt, Instant lastUsedAt, Instant expiresAt) {
	}

	/** A token just made, and its text, which nobody can see again. */
	public record Made(Token token, String text) {
	}

	/** Whom a token speaks for, and what it allows. */
	record Holder(UUID userId, String displayName, Set<String> scopes) {
	}

	private final JdbcTemplate jdbc;
	private volatile InstantSource clock = InstantSource.system();

	ApiTokens(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** For tests: replaces the clock that ends tokens. */
	void setClock(InstantSource clock) {
		this.clock = clock;
	}

	private Timestamp now() {
		return Timestamp.from(clock.instant());
	}

	/** The account's tokens that are not revoked, the newest first; one that has expired stays until {@link #purge}. */
	List<Token> list(UUID userId) {
		return jdbc.query("SELECT * FROM api_tokens WHERE user_id = ? AND revoked_at IS NULL ORDER BY created_at DESC, id",
				(rs, row) -> token(rs), userId);
	}

	/**
	 * Makes a token.
	 *
	 * @param name   to tell it from the others, already checked
	 * @param scopes some of {@link Caller#SCOPES}
	 * @param lasts  at most {@link #LONGEST}
	 * @return empty if the account has {@link #MOST} that work already
	 */
	Optional<Made> create(UUID userId, String name, Set<String> scopes, Duration lasts) {
		if (scopes.isEmpty() || !Caller.SCOPES.containsAll(scopes) || lasts.compareTo(LONGEST) > 0 || !lasts.isPositive()) {
			throw new IllegalArgumentException("scopes " + scopes + " for " + lasts);
		}
		Timestamp now = now();
		if (list(userId).stream().filter(t -> t.expiresAt().isAfter(now.toInstant())).count() >= MOST) {
			return Optional.empty();
		}
		String id = newId();
		String secret = Secrets.random();
		Token made = jdbc.queryForObject("INSERT INTO api_tokens (id, user_id, name, secret_hash, scopes, created_at, expires_at)"
				+ " VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING *", (rs, row) -> token(rs), id, userId, name, Secrets.hash(secret),
				new TreeSet<>(scopes).toArray(String[]::new), now, Timestamp.from(now.toInstant().plus(lasts)));
		return Optional.of(new Made(made, PREFIX + id + "_" + secret));
	}

	/**
	 * Ends one of the account's tokens.
	 *
	 * @return false if the account has no such token that is not revoked
	 */
	boolean revoke(UUID userId, String id) {
		return jdbc.update("UPDATE api_tokens SET revoked_at = ? WHERE id = ? AND user_id = ? AND revoked_at IS NULL", now(),
				id, userId) > 0;
	}

	/** Whom a token speaks for now; empty for one that is wrong, revoked or over, or whose account is deleted. */
	Optional<Holder> find(String text) {
		Matcher parts = FORM.matcher(text);
		if (!parts.matches()) {
			return Optional.empty();
		}
		String id = parts.group(1);
		byte[] hash = Secrets.hash(parts.group(2)).getBytes(StandardCharsets.US_ASCII);
		Timestamp now = now();
		Optional<Holder> found = jdbc.query("SELECT t.secret_hash, t.scopes, t.user_id, u.display_name FROM api_tokens t"
				+ " JOIN users u ON u.id = t.user_id WHERE t.id = ? AND t.revoked_at IS NULL AND t.expires_at > ?"
				+ " AND u.deleted_at IS NULL", (rs, row) -> MessageDigest.isEqual(hash,
						rs.getString("secret_hash").getBytes(StandardCharsets.US_ASCII))
								? Optional.of(new Holder(rs.getObject("user_id", UUID.class), rs.getString("display_name"), scopes(rs)))
								: Optional.<Holder>empty(),
				id, now).stream().flatMap(Optional::stream).findFirst();
		if (found.isPresent()) {
			jdbc.update("UPDATE api_tokens SET last_used_at = ? WHERE id = ? AND (last_used_at IS NULL OR last_used_at <= ?)", now,
					id, Timestamp.from(now.toInstant().minus(USED_EVERY)));
		}
		return found;
	}

	/** Removes tokens that have been over for {@link #KEEP_ENDED}; returns how many. */
	int purge() {
		Timestamp ended = Timestamp.from(clock.instant().minus(KEEP_ENDED));
		return jdbc.update("DELETE FROM api_tokens WHERE revoked_at <= ? OR expires_at <= ?", ended, ended);
	}

	/** 60 random bits: enough that two ids never meet, and nothing depends on nobody guessing one. */
	private static String newId() {
		StringBuilder id = new StringBuilder(ID_LENGTH);
		for (int i = 0; i < ID_LENGTH; i++) {
			id.append(BASE32.charAt(RANDOM.nextInt(BASE32.length())));
		}
		return id.toString();
	}

	private static Token token(ResultSet rs) throws SQLException {
		Timestamp used = rs.getTimestamp("last_used_at");
		return new Token(rs.getString("id"), rs.getString("name"), scopes(rs), rs.getTimestamp("created_at").toInstant(),
				used == null ? null : used.toInstant(), rs.getTimestamp("expires_at").toInstant());
	}

	private static Set<String> scopes(ResultSet rs) throws SQLException {
		return Set.of((String[]) rs.getArray("scopes").getArray());
	}
}
