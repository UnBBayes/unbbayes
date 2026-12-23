package unbbayes.web.auth;

import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * The accounts and the provider identities that open them, in PostgreSQL (login ADR docs/design/web-login.md §3).
 * An identity is the provider's id and the provider's own stable id for the person. Two accounts are never joined
 * because something about them looks alike.
 */
class UserStore {

	/** The longest display name, in characters as a person counts them. */
	static final int MAX_NAME = 40;

	/** An account, as far as signing in needs it. */
	record User(UUID id, String displayName) {
	}

	private static final RowMapper<User> USER = (rs, row) -> new User(rs.getObject("id", UUID.class),
			rs.getString("display_name"));

	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;

	UserStore(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
		this.jdbc = jdbc;
		this.transaction = new TransactionTemplate(transactions);
	}

	/**
	 * The account an identity opens, made on its first sign-in. The name is taken from the provider only then: the
	 * user may change it later, and a sign-in must not change it back.
	 *
	 * @param name the provider's name for the person, may be null
	 * @return empty if the account is deleted
	 */
	Optional<User> signIn(String provider, String subject, String name, Instant now) {
		return transaction.execute(status -> {
			Optional<User> known = find(provider, subject, now);
			if (known.isPresent() || exists(provider, subject)) {
				return known;
			}
			User user = new User(UUID.randomUUID(), cleanName(name));
			Timestamp at = Timestamp.from(now);
			jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at) VALUES (?, ?, ?, ?)", user.id(),
					user.displayName(), at, at);
			int added = jdbc.update("INSERT INTO identities (provider, subject, user_id, created_at) VALUES (?, ?, ?, ?)"
					+ " ON CONFLICT DO NOTHING", provider, subject, user.id(), at);
			if (added == 0) {
				// the same person's first sign-in finished in another request meanwhile: use that account
				jdbc.update("DELETE FROM users WHERE id = ?", user.id());
				return find(provider, subject, now);
			}
			return Optional.of(user);
		});
	}

	private boolean exists(String provider, String subject) {
		return !jdbc.queryForList("SELECT 1 FROM identities WHERE provider = ? AND subject = ?", provider, subject)
				.isEmpty();
	}

	private Optional<User> find(String provider, String subject, Instant now) {
		List<User> found = jdbc.query("UPDATE users u SET last_seen_at = ? FROM identities i WHERE i.provider = ?"
				+ " AND i.subject = ? AND u.id = i.user_id AND u.deleted_at IS NULL RETURNING u.id, u.display_name", USER,
				Timestamp.from(now), provider, subject);
		return found.stream().findFirst();
	}

	/** An account by id; empty if there is none or it is deleted. */
	Optional<User> byId(UUID id) {
		return jdbc.query("SELECT id, display_name FROM users WHERE id = ? AND deleted_at IS NULL", USER, id).stream()
				.findFirst();
	}

	/**
	 * A provider's name made safe to show to others: no control or invisible formatting characters (which could
	 * reorder the text around it), single spaces, at most {@link #MAX_NAME} characters, and never empty.
	 */
	static String cleanName(String name) {
		String clean = name == null ? ""
				: name.replaceAll("\\s+", " ").replaceAll("[\\p{Cc}\\p{Cf}\\p{Co}\\p{Cn}\\p{Cs}\\p{Zl}\\p{Zp}]", "").strip();
		if (clean.codePointCount(0, clean.length()) > MAX_NAME) {
			clean = clean.substring(0, clean.offsetByCodePoints(0, MAX_NAME)).strip();
		}
		return clean.isEmpty() ? "User" : clean;
	}
}
