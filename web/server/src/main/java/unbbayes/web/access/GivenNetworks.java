package unbbayes.web.access;

import java.util.Set;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import unbbayes.web.auth.ConditionalOnSignIn;

/**
 * The mark on a network that was given to its owner by somebody who deleted their account (#3825): the owner is told, until
 * they close what tells them, on every device.
 */
@Component
@ConditionalOnSignIn
public class GivenNetworks {

	private final JdbcTemplate jdbc;

	GivenNetworks(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	/** The ids of this account's networks that have the mark. */
	public Set<String> of(UUID owner) {
		return Set.copyOf(jdbc.queryForList("SELECT id FROM network WHERE owner_user_id = ? AND given_at IS NOT NULL",
				String.class, owner));
	}

	/** Whether this network is this account's and has the mark. */
	public boolean is(String networkId, UUID owner) {
		return !jdbc.queryForList("SELECT 1 FROM network WHERE id = ? AND owner_user_id = ? AND given_at IS NOT NULL",
				networkId, owner).isEmpty();
	}

	/** Takes the mark off, if the network is this account's; otherwise nothing happens. */
	public void seen(String networkId, UUID owner) {
		jdbc.update("UPDATE network SET given_at = NULL WHERE id = ? AND owner_user_id = ?", networkId, owner);
	}
}
