package unbbayes.web.auth;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import unbbayes.web.access.ShareLinks;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Ownership;

/**
 * Deleting an account, which cannot be undone, and removing what is left of it later (login ADR docs/design/web-login.md
 * §7, #3824).
 *
 * <p>The delete takes everything that names the person or lets them in, at once and in one transaction: the display name,
 * the provider identities, sessions, tokens, share links and memberships. The same person can therefore sign in again
 * right away, and gets a new, empty account. The account's networks are soft-deleted, and the usual purge removes them
 * ({@code unbbayes.web.delete.retention}). What stays is a row with a random id and times, which {@link #purge} removes
 * if {@code unbbayes.web.account.purge} says so. Edits in other people's networks stay, under that id.
 */
@Component
@ConditionalOnSignIn
class AccountDeletion {

	private static final Logger LOG = LoggerFactory.getLogger(AccountDeletion.class);

	/** What {@link #purge} does with accounts that were deleted long enough ago. */
	enum Purge {
		/** Nothing. */
		OFF,
		/** Says in the log how many there are. */
		LIST,
		/** Removes them for good. */
		DELETE;

		static Purge of(String text) {
			for (Purge known : values()) {
				if (known.name().toLowerCase(Locale.ROOT).equals(text.strip().toLowerCase(Locale.ROOT))) {
					return known;
				}
			}
			throw new IllegalArgumentException("unbbayes.web.account.purge must be off, list or delete, not \"" + text + "\"");
		}
	}

	/**
	 * What a person is told before they delete their account.
	 *
	 * @param networks      how many live networks it has
	 * @param shared        the names of those that somebody else can open, the last changed first; a name may be null
	 * @param deletedBefore whether it has deleted networks that could still be restored
	 */
	record Preview(int networks, List<String> shared, boolean deletedBefore) {
	}

	/** Accounts deleted longer ago than a time, that own no network any more: the purge of networks comes first. */
	private static final String DUE = " FROM users u WHERE u.deleted_at < ?"
			+ " AND NOT EXISTS (SELECT 1 FROM network n WHERE n.owner_user_id = u.id)";

	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;
	private final NetworkService networks;
	private final ShareLinks links;
	private final Purge purge;
	private final Duration retention;

	AccountDeletion(JdbcTemplate jdbc, PlatformTransactionManager transactions, NetworkService networks, ShareLinks links,
			@Value("${unbbayes.web.account.purge:off}") String purge,
			@Value("${unbbayes.web.account.delete.retention:P7D}") Duration retention) {
		if (retention.isNegative()) {
			throw new IllegalArgumentException("unbbayes.web.account.delete.retention must not be negative");
		}
		this.jdbc = jdbc;
		this.transaction = new TransactionTemplate(transactions);
		this.networks = networks;
		this.links = links;
		this.purge = Purge.of(purge);
		this.retention = retention;
	}

	/** Says at the start if deleted accounts are not removed, since a data notice may promise it. */
	void warnUnlessPurging() {
		if (purge != Purge.DELETE) {
			LOG.warn("What is left of a deleted account, an id and times, is not removed: unbbayes.web.account.purge is {}. "
					+ "With delete it is removed {} days after the account was deleted", purge.name().toLowerCase(Locale.ROOT),
					retention.toDays());
		}
	}

	/** What deleting this account would delete. */
	Preview preview(UUID user) {
		List<NetworkService.Listed> own = networks.listOwned(user, Integer.MAX_VALUE);
		Set<String> shared = links.sharedNetworks(user);
		return new Preview(own.size(), own.stream().filter(n -> shared.contains(n.id())).map(NetworkService.Listed::name).toList(),
				!networks.listDeleted(Ownership.ofUser(user), 1).isEmpty());
	}

	/**
	 * Deletes an account. If this throws, nothing has changed. Editors that have one of its networks open are closed before
	 * it returns; ending what this browser and other open editors still hold is {@link AccountSessions#accountDeleted}.
	 *
	 * @return false if there is no such account, or it is deleted already
	 */
	boolean delete(UUID user, Instant now) {
		List<String> gone = transaction.execute(status -> {
			// this row first, as linking a provider does: a link that waits for it then finds the account deleted
			if (jdbc.update("UPDATE users SET deleted_at = ?, display_name = '', gallery_maintainer = FALSE"
					+ " WHERE id = ? AND deleted_at IS NULL", Timestamp.from(now), user) == 0) {
				return null;
			}
			return clear(now, " AND id = ?", user);
		});
		if (gone == null) {
			return false;
		}
		closeEditors(gone);
		return true;
	}

	/**
	 * Clears again what a deleted account must not have. A request that was already on its way can create, claim or restore a
	 * network, or finish a sign-in, just after the account was deleted.
	 *
	 * @return how many live networks it found and deleted
	 */
	int clearLeftovers(Instant now) {
		List<String> gone = transaction.execute(status -> clear(now, ""));
		closeEditors(gone);
		return gone.size();
	}

	/**
	 * Takes everything from deleted accounts but their row and their networks, which it soft-deletes.
	 *
	 * @param which a condition on {@code users} to choose among the deleted accounts, one of this class's own texts
	 * @return the networks that were live
	 */
	private List<String> clear(Instant now, String which, Object... args) {
		String deleted = "(SELECT id FROM users WHERE deleted_at IS NOT NULL" + which + ")";
		jdbc.update("DELETE FROM identities WHERE user_id IN " + deleted, args);
		jdbc.update("DELETE FROM api_tokens WHERE user_id IN " + deleted, args);
		jdbc.update("DELETE FROM share_links WHERE created_by IN " + deleted, args);
		jdbc.update("DELETE FROM network_members WHERE user_id IN " + deleted, args);
		// here and not only through the session library, so that no session outlives the account if the server stops now
		jdbc.update("DELETE FROM spring_session WHERE principal_name IN " + deleted.replace("SELECT id", "SELECT id::text"), args);
		// an owner token must not open or restore one either, the networks deleted before included
		jdbc.update("UPDATE network SET owner_hash = NULL WHERE owner_hash IS NOT NULL AND owner_user_id IN " + deleted, args);
		Object[] withTime = new Object[args.length + 1];
		withTime[0] = Timestamp.from(now);
		System.arraycopy(args, 0, withTime, 1, args.length);
		return jdbc.queryForList("UPDATE network SET deleted_at = ? WHERE deleted_at IS NULL AND owner_user_id IN " + deleted
				+ " RETURNING id", String.class, withTime);
	}

	/** After the commit. The networks are deleted by now, so a failure here is logged and undoes nothing. */
	private void closeEditors(List<String> gone) {
		for (String id : gone) {
			try {
				networks.deletedInStore(id);
			} catch (RuntimeException e) {
				LOG.warn("The editors of a deleted account's network could not be closed", e);
			}
		}
	}

	/**
	 * Removes accounts deleted longer ago than {@code unbbayes.web.account.delete.retention}, or only counts them, as
	 * {@code unbbayes.web.account.purge} says.
	 *
	 * @return how many it removed
	 */
	int purge(Instant now) {
		if (purge == Purge.OFF) {
			return 0;
		}
		Timestamp cutoff = Timestamp.from(now.minus(retention));
		if (purge == Purge.DELETE) {
			// checked and removed in one statement; what refers to the account goes with it, by the schema
			return jdbc.update("DELETE" + DUE, cutoff);
		}
		jdbc.query("SELECT count(*) AS due, min(u.deleted_at) AS since" + DUE, rs -> {
			if (rs.getLong("due") > 0) {
				LOG.info("{} deleted accounts would be removed, the first deleted at {}: unbbayes.web.account.purge is list",
						rs.getLong("due"), rs.getTimestamp("since").toInstant());
			}
		}, cutoff);
		return 0;
	}
}
