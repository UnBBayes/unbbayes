package unbbayes.web.access;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import unbbayes.web.auth.ConditionalOnSignIn;
import unbbayes.web.auth.Secrets;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;

/**
 * The links that open a private network for whoever has them, and who has opened one, in PostgreSQL (login ADR
 * docs/design/web-login.md §5, #1349). Who may make or revoke a link is the {@link Authorizer}'s to decide.
 *
 * <p>Nothing here can open a network by itself: a link's token and a holder's cookie are only kept as hashes. Every
 * question is answered from the database, so a revoked link is over for the very next request.
 */
@Component
@ConditionalOnSignIn
public class ShareLinks implements LinkGrants {

	/** The most links of one network that work at the same time. */
	static final int MOST = 20;

	/**
	 * The most browsers and sign-ins that can have one link open: anyone can open a link again and again without a cookie,
	 * and each time is a row. Many at the same moment may pass it by a few.
	 */
	static final int MOST_HOLDERS = 1000;

	/** How long a browser may use a link before it has to open it again, if the link itself has no end. */
	static final Duration GRANT_LIFETIME = Duration.ofDays(90);

	/** How long a link that is over is kept, for whoever has to look into what happened. */
	static final Duration KEEP_ENDED = Duration.ofDays(30);

	/** A link that works: not revoked, and not past its end. Its one parameter is the time now. */
	private static final String WORKS = "l.revoked_at IS NULL AND (l.expires_at IS NULL OR l.expires_at > ?)";

	/** A link as its owner sees it; the token is known only at the moment it is made. */
	public record Link(UUID id, Role role, Instant createdAt, Instant expiresAt) {
	}

	/** A link just made, with the token that opens it. */
	public record Made(Link link, String token) {
	}

	/** What opening a link gave: the network, what may be done there, and when the holder's last link ends. */
	public record Opened(String networkId, Role role, Instant holderEnds) {
	}

	private final JdbcTemplate jdbc;
	private final NetworkService networks;
	private volatile InstantSource clock = InstantSource.system();

	ShareLinks(JdbcTemplate jdbc, NetworkService networks) {
		this.jdbc = jdbc;
		this.networks = networks;
	}

	/** For tests: replaces the clock that ends links. */
	public void setClock(InstantSource clock) {
		this.clock = clock;
	}

	private Timestamp now() {
		return Timestamp.from(clock.instant());
	}

	/** The network's links that work, the oldest first. */
	public List<Link> list(String networkId) {
		return jdbc.query("SELECT id, role, created_at, expires_at FROM share_links l WHERE network_id = ? AND " + WORKS
				+ " ORDER BY created_at, id", (rs, row) -> link(rs), networkId, now());
	}

	/**
	 * Makes a link.
	 *
	 * @param expiresAt when it ends, or null for one that works until it is revoked
	 * @throws LimitExceededException with {@link NetworkService#NOT_ALLOWED} if the network has {@link #MOST} already
	 */
	public Made create(String networkId, UUID owner, Role role, Instant expiresAt) {
		if (list(networkId).size() >= MOST) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "a network can have " + MOST + " links at a time",
					"Revoke one that is no longer needed first.");
		}
		String token = Secrets.random();
		return new Made(jdbc.queryForObject("INSERT INTO share_links (id, network_id, token_hash, role, created_by, created_at,"
				+ " expires_at) VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id, role, created_at, expires_at", (rs, row) -> link(rs),
				UUID.randomUUID(), networkId, Secrets.hash(token), role.wire(), owner, now(),
				expiresAt == null ? null : Timestamp.from(expiresAt)), token);
	}

	/**
	 * Ends a link, and with it what everyone who opened it may do: their open editors are closed now.
	 *
	 * @return false if the network has no such link that works
	 */
	public boolean revoke(String networkId, UUID link) {
		Timestamp now = now();
		boolean revoked = jdbc.update("UPDATE share_links l SET revoked_at = ? WHERE id = ? AND network_id = ? AND " + WORKS,
				now, link, networkId, now) > 0;
		if (revoked) {
			networks.accessChanged(networkId);
		}
		return revoked;
	}

	/**
	 * Lets a holder in by a link's token. Opening a link again keeps the grant, and starts its time again.
	 *
	 * @param holder the hash the holder is known by, see {@code GrantCookies}
	 * @return empty if no link that works has this token
	 * @throws LimitExceededException with {@link NetworkService#NOT_ALLOWED} if {@link #MOST_HOLDERS} others have it open;
	 *         a holder who has opened it before is let in all the same
	 */
	public Optional<Opened> open(String token, String holder) {
		if (!Secrets.isWellFormed(token)) {
			return Optional.empty();
		}
		Timestamp now = now();
		// one statement, so the link cannot end between looking it up and granting it. LEAST skips a null; a link without a
		// row in g works, but is full
		List<Opened> opened = jdbc.query("WITH l AS (SELECT id, network_id, role, expires_at FROM share_links l WHERE token_hash = ?"
				+ " AND " + WORKS + "), g AS (INSERT INTO link_grants (id, share_link_id, holder_hash, created_at, expires_at)"
				+ " SELECT ?, id, ?, ?, LEAST(expires_at, ?) FROM l WHERE EXISTS (SELECT 1 FROM link_grants o"
				+ " WHERE o.share_link_id = l.id AND o.holder_hash = ?) OR (SELECT count(*) FROM link_grants o"
				+ " WHERE o.share_link_id = l.id AND o.expires_at > ?) < ? ON CONFLICT (share_link_id, holder_hash)"
				+ " DO UPDATE SET expires_at = EXCLUDED.expires_at RETURNING expires_at)"
				+ " SELECT l.network_id, l.role, g.expires_at FROM l LEFT JOIN g ON true",
				(rs, row) -> new Opened(rs.getString("network_id"), role(rs),
						Optional.ofNullable(rs.getTimestamp("expires_at")).map(Timestamp::toInstant).orElse(null)),
				Secrets.hash(token), now, UUID.randomUUID(), holder, now, Timestamp.from(now.toInstant().plus(GRANT_LIFETIME)),
				holder, now, MOST_HOLDERS);
		if (!opened.isEmpty() && opened.getFirst().holderEnds() == null) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "this link is open in " + MOST_HOLDERS
					+ " browsers already, the most one link can have", "Ask the network's owner for a new link.");
		}
		return opened.stream().findFirst().map(o -> new Opened(o.networkId(), o.role(), holderEnds(holder, now, o.holderEnds())));
	}

	/** When the last link this holder has opened ends, so that a short link does not end the cookie of a longer one. */
	private Instant holderEnds(String holder, Timestamp now, Instant atLeast) {
		Timestamp last = jdbc.queryForObject("SELECT max(g.expires_at) FROM link_grants g JOIN share_links l ON l.id = g.share_link_id"
				+ " WHERE g.holder_hash = ? AND " + WORKS, Timestamp.class, holder, now);
		return last == null || last.toInstant().isBefore(atLeast) ? atLeast : last.toInstant();
	}

	@Override
	public Optional<Grant> find(String networkId, Set<String> holders) {
		if (networkId == null || holders.isEmpty()) {
			return Optional.empty();
		}
		Timestamp now = now();
		return jdbc.query("SELECT g.id, l.role, g.expires_at, u.display_name, " + NetworkMembers.PROVIDERS
				+ " FROM link_grants g JOIN share_links l ON l.id = g.share_link_id JOIN network n ON n.id = l.network_id"
				+ " JOIN users u ON u.id = n.owner_user_id WHERE l.network_id = ? AND g.holder_hash = ANY (?) AND g.expires_at > ? AND " + WORKS
				+ " ORDER BY l.role = 'editor' DESC, g.expires_at DESC, g.id LIMIT 1",
				(rs, row) -> new Grant(rs.getString("id"), role(rs), rs.getTimestamp("expires_at").toInstant(),
						NetworkMembers.owner(rs)),
				networkId, holders.toArray(String[]::new), now, now).stream().findFirst();
	}

	/**
	 * Makes an account a member of a network by the links it has open; see {@link NetworkMembers#join}. It locks
	 * the link: the insert may have to wait for an edit of the network, and a revoke that ended in that time would not be
	 * seen. So either the member is there before the revoke returns, or the link makes none.
	 *
	 * @return the role the member has now; empty if none of the holders has a link that works
	 */
	Optional<Role> join(String networkId, UUID user, Set<String> holders) {
		if (holders.isEmpty()) {
			return Optional.empty();
		}
		Timestamp now = now();
		return jdbc.query("INSERT INTO network_members AS m (network_id, user_id, role, added_by, added_at)"
				+ " SELECT l.network_id, ?, l.role, l.created_by, ? FROM link_grants g JOIN share_links l ON l.id = g.share_link_id"
				+ " WHERE l.network_id = ? AND g.holder_hash = ANY (?) AND g.expires_at > ? AND " + WORKS
				+ " ORDER BY l.role = 'editor' DESC LIMIT 1 FOR SHARE OF l ON CONFLICT (network_id, user_id) DO UPDATE"
				+ " SET role = CASE WHEN m.role = 'editor' THEN m.role ELSE EXCLUDED.role END RETURNING role",
				(rs, row) -> role(rs), user, now, networkId, holders.toArray(String[]::new), now, now).stream().findFirst();
	}

	/**
	 * The live networks of an account that somebody else can open (#3824): somebody has joined, or a link of it works.
	 *
	 * @return their ids
	 */
	public Set<String> sharedNetworks(UUID owner) {
		return Set.copyOf(jdbc.queryForList("SELECT n.id FROM network n WHERE n.owner_user_id = ? AND n.deleted_at IS NULL AND ("
				+ "EXISTS (SELECT 1 FROM network_members m JOIN users u ON u.id = m.user_id WHERE m.network_id = n.id"
				+ " AND u.deleted_at IS NULL) OR EXISTS (SELECT 1 FROM share_links l WHERE l.network_id = n.id AND " + WORKS + "))",
				String.class, owner, now()));
	}

	/** Removes grants that are over, and links that have been over for {@link #KEEP_ENDED}; returns how many rows. */
	public int purge() {
		Timestamp ended = Timestamp.from(clock.instant().minus(KEEP_ENDED));
		return jdbc.update("DELETE FROM link_grants WHERE expires_at <= ?", now())
				+ jdbc.update("DELETE FROM share_links WHERE revoked_at <= ? OR expires_at <= ?", ended, ended);
	}

	private static Link link(ResultSet rs) throws SQLException {
		Timestamp expires = rs.getTimestamp("expires_at");
		return new Link(rs.getObject("id", UUID.class), role(rs), rs.getTimestamp("created_at").toInstant(),
				expires == null ? null : expires.toInstant());
	}

	private static Role role(ResultSet rs) throws SQLException {
		return Role.of(rs.getString("role")).orElseThrow();
	}
}
