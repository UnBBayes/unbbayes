package unbbayes.web.access;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import unbbayes.web.access.LinkGrants.Grant;
import unbbayes.web.access.LinkGrants.Role;
import unbbayes.web.auth.ConditionalOnSignIn;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;

/**
 * The accounts that joined somebody else's private network, in PostgreSQL (login ADR docs/design/web-login.md §5, #1349).
 * The only way in is a share link that works and the person's own click on Join; then the link is not needed any more.
 * Who may see or change the members is the {@link Authorizer}'s to decide.
 */
@Component
@ConditionalOnSignIn
public class NetworkMembers implements Members {

	/** The most members one network can have. Joining at the same moment may pass it by a few. */
	static final int MOST = 200;

	/**
	 * A member as the network's owner sees them. Names can be chosen freely, so the providers they sign in with are there
	 * too (ADR, #1347).
	 */
	public record Member(UUID user, String displayName, List<String> providers, Role role, Instant addedAt) {
	}

	/** SQL: the ids of the providers that the user {@code u} signs in with. */
	static final String PROVIDERS = "ARRAY(SELECT i.provider FROM identities i WHERE i.user_id = u.id"
			+ " ORDER BY i.created_at, i.provider) AS providers";

	private final JdbcTemplate jdbc;
	private final NetworkService networks;
	private final ShareLinks links;

	NetworkMembers(JdbcTemplate jdbc, NetworkService networks, ShareLinks links) {
		this.jdbc = jdbc;
		this.networks = networks;
		this.links = links;
	}

	@Override
	public Optional<Grant> find(String networkId, UUID user) {
		return jdbc.query("SELECT m.role, u.display_name, " + PROVIDERS + " FROM network_members m JOIN network n ON n.id = m.network_id"
				+ " JOIN users u ON u.id = n.owner_user_id WHERE m.network_id = ? AND m.user_id = ?",
				(rs, row) -> new Grant("", role(rs), null, owner(rs), true), networkId, user).stream().findFirst();
	}

	/** The network's owner, from a row with their {@code display_name} and {@link #PROVIDERS}. */
	static LinkGrants.Owner owner(ResultSet rs) throws SQLException {
		return new LinkGrants.Owner(rs.getString("display_name"), providers(rs));
	}

	private static List<String> providers(ResultSet rs) throws SQLException {
		return List.of((String[]) rs.getArray("providers").getArray());
	}

	/** The network's members, whoever joined first at the top. */
	public List<Member> list(String networkId) {
		return jdbc.query("SELECT m.user_id, u.display_name, m.role, m.added_at, " + PROVIDERS + " FROM network_members m"
				+ " JOIN users u ON u.id = m.user_id WHERE m.network_id = ? AND u.deleted_at IS NULL ORDER BY m.added_at, m.user_id",
				(rs, row) -> new Member(rs.getObject("user_id", UUID.class), rs.getString("display_name"),
						providers(rs), role(rs), rs.getTimestamp("added_at").toInstant()),
				networkId);
	}

	/**
	 * Makes an account a member, with the most that the links it opened allow. Joining again changes nothing, but by a link
	 * for editors a viewer becomes an editor.
	 *
	 * @param holders who the caller is to the links they opened
	 * @return the role they have now; empty if they are no member and have no link that works
	 * @throws LimitExceededException with {@link NetworkService#NOT_ALLOWED} if the network has {@link #MOST} members
	 */
	public Optional<Role> join(String networkId, UUID user, Set<String> holders) {
		Optional<Role> now = find(networkId, user).map(Grant::role);
		if (now.isEmpty() && jdbc.queryForObject("SELECT count(*) FROM network_members WHERE network_id = ?", Integer.class,
				networkId) >= MOST) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "a network can have " + MOST + " members",
					"Its owner can remove one, and the link still opens it.");
		}
		return links.join(networkId, user, holders).or(() -> now);
	}

	/**
	 * Gives a member another role. An editor they have open starts again with it.
	 *
	 * @return the member as they are now; empty if there is no such member
	 */
	public Optional<Member> change(String networkId, UUID user, Role role) {
		if (jdbc.update("UPDATE network_members SET role = ? WHERE network_id = ? AND user_id = ?", role.wire(), networkId, user) == 0) {
			return Optional.empty();
		}
		networks.accessChanged(networkId);
		return list(networkId).stream().filter(member -> member.user().equals(user)).findFirst();
	}

	/**
	 * Removes a member and closes the editors they have open, unless a link that works still lets them in.
	 *
	 * @return false if there is no such member
	 */
	public boolean remove(String networkId, UUID user) {
		boolean removed = jdbc.update("DELETE FROM network_members WHERE network_id = ? AND user_id = ?", networkId, user) > 0;
		if (removed) {
			networks.accessChanged(networkId);
		}
		return removed;
	}

	/** The networks this account is a member of, with its role there and the owner's name. */
	public Map<String, Grant> of(UUID user) {
		Map<String, Grant> grants = new HashMap<>();
		jdbc.query("SELECT m.network_id, m.role, u.display_name, " + PROVIDERS + " FROM network_members m"
				+ " JOIN network n ON n.id = m.network_id JOIN users u ON u.id = n.owner_user_id WHERE m.user_id = ?",
				rs -> { grants.put(rs.getString("network_id"), new Grant("", role(rs), null, owner(rs), true)); }, user);
		return grants;
	}

	private static Role role(ResultSet rs) throws SQLException {
		return Role.of(rs.getString("role")).orElseThrow();
	}
}
