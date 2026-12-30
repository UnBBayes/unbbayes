package unbbayes.web.auth;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import unbbayes.web.access.LinkGrants;
import unbbayes.web.access.NetworkMembers;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Ownership;

/**
 * Deleting an account, which cannot be undone, and removing what is left of it later (login ADR docs/design/web-login.md
 * §7, #3824).
 *
 * <p>The delete takes everything that names the person or lets them in, at once and in one transaction: the display name,
 * the provider identities, sessions, tokens, share links and memberships. The same person can therefore sign in again
 * right away, and gets a new, empty account. A shared network that the person hands over first stays, with its new
 * owner (#3825). The account's other networks are soft-deleted, and the usual purge removes them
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
	 * @param networks      how many networks it has that are not deleted
	 * @param shared        the names of those that somebody else can open, the last changed first; a name may be null
	 * @param deletedBefore whether it has deleted networks that could still be restored
	 * @param handOver      the shared ones again, each with who could take it over, in the same order (#3825)
	 */
	record Preview(int networks, List<String> shared, boolean deletedBefore, List<Shared> handOver) {
	}

	/**
	 * A network that somebody else can open.
	 *
	 * @param name    may be null
	 * @param editors the members who may edit it, the only ones who can take it over; empty if it can only be deleted
	 */
	record Shared(String id, String name, List<Editor> editors) {
	}

	/**
	 * Somebody who can take a network over, with the providers they sign in with and the date they joined, to tell equal
	 * names apart.
	 */
	record Editor(UUID id, String name, List<String> providers, Instant joined) {
	}

	/** Why a network was not handed over. Nothing has changed when this is thrown. */
	static final class Refused extends RuntimeException {

		private static final long serialVersionUID = 1L;

		/** The person chosen is no editor of the network any more, or it is not the account's network. */
		static final String NOT_AN_EDITOR = "not_an_editor";

		/** A network that somebody can edit has no choice: it is never deleted without one. */
		static final String NO_CHOICE = "choice_missing";

		/** The person chosen has as many networks as an account may keep. */
		static final String FULL = "recipient_full";

		private final String code;
		private final String network;

		private Refused(String code, String network) {
			super(code + " " + network);
			this.code = code;
			this.network = network;
		}

		String code() {
			return code;
		}

		/** The id of the network that could not be handed over. */
		String network() {
			return network;
		}
	}

	/** Accounts deleted longer ago than a time, that own no network any more: the purge of networks comes first. */
	private static final String DUE = " FROM users u WHERE u.deleted_at < ?"
			+ " AND NOT EXISTS (SELECT 1 FROM network n WHERE n.owner_user_id = u.id)";

	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;
	private final NetworkService networks;
	private final ShareLinks links;
	private final NetworkMembers members;
	private final AccountLimits limits;
	private final Purge purge;
	private final Duration retention;

	AccountDeletion(JdbcTemplate jdbc, PlatformTransactionManager transactions, NetworkService networks, ShareLinks links,
			NetworkMembers members, AccountLimits limits, @Value("${unbbayes.web.account.purge:off}") String purge,
			@Value("${unbbayes.web.account.delete.retention:P7D}") Duration retention) {
		if (retention.isNegative()) {
			throw new IllegalArgumentException("unbbayes.web.account.delete.retention must not be negative");
		}
		this.jdbc = jdbc;
		this.transaction = new TransactionTemplate(transactions);
		this.networks = networks;
		this.links = links;
		this.members = members;
		this.limits = limits;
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
		List<Shared> handOver = own.stream().filter(n -> shared.contains(n.id()))
				.map(n -> new Shared(n.id(), n.name(), members.list(n.id()).stream()
						.filter(member -> member.role() == LinkGrants.Role.EDITOR)
						.map(member -> new Editor(member.user(), member.displayName(), member.providers(), member.addedAt())).toList()))
				.toList();
		return new Preview(own.size(), handOver.stream().map(Shared::name).toList(),
				!networks.listDeleted(Ownership.ofUser(user), 1).isEmpty(), handOver);
	}

	/**
	 * Deletes an account, handing some of its networks over first. If this throws, nothing has changed. Editors that have
	 * one of the deleted networks open are closed before it returns; ending what this browser and other open editors still
	 * hold is {@link AccountSessions#accountDeleted}, and after that {@link #handedOver} tells those of the networks that
	 * stay.
	 *
	 * @param handOver who takes a network over, by the network's id (#3825)
	 * @param delete   the ids of the networks that somebody can edit and that are to be deleted all the same
	 * @return false if there is no such account, or it is deleted already
	 * @throws Refused if one of them can't be handed over, or one that somebody can edit is in neither
	 */
	boolean delete(UUID user, Instant now, Map<String, UUID> handOver, Set<String> delete) {
		List<String> gone = transaction.execute(status -> {
			// this row first, as linking a provider does: a link that waits for it then finds the account deleted
			if (jdbc.update("UPDATE users SET deleted_at = ?, display_name = '', gallery_maintainer = FALSE"
					+ " WHERE id = ? AND deleted_at IS NULL", Timestamp.from(now), user) == 0) {
				return null;
			}
			requireChoices(user, handOver.keySet(), delete);
			// before clear(), which takes the account's links and deletes the networks it still owns
			handOver.forEach((network, to) -> give(user, network, to));
			return clear(now, " AND id = ?", user);
		});
		if (gone == null) {
			return false;
		}
		closeEditors(gone);
		return true;
	}

	/**
	 * A network that somebody can edit needs a choice, so that none of them is deleted because a page didn't ask: one from
	 * before 1.4.0, or one that was open when somebody got the role. The role counts, also while only the owner edits.
	 */
	private void requireChoices(UUID owner, Set<String> handedOver, Set<String> delete) {
		jdbc.queryForList("SELECT n.id FROM network n WHERE n.owner_user_id = ? AND n.deleted_at IS NULL AND EXISTS "
				+ "(SELECT 1 FROM network_members m JOIN users u ON u.id = m.user_id WHERE m.network_id = n.id"
				+ " AND m.role = 'editor' AND u.deleted_at IS NULL)", String.class, owner).stream()
				.filter(id -> !handedOver.contains(id) && !delete.contains(id)).findFirst().ifPresent(id -> {
					throw new Refused(Refused.NO_CHOICE, id);
				});
	}

	/**
	 * Gives one network to one of its editors, within the delete's transaction. The network's links stay: they are the new
	 * owner's from now on, so that whoever has one keeps what it opens.
	 */
	private void give(UUID from, String network, UUID to) {
		// the row is held, so that the account can't be deleted or be given its last network in the meantime
		if (to == null || jdbc.queryForList("SELECT id FROM users WHERE id = ? AND deleted_at IS NULL FOR NO KEY UPDATE", to)
				.isEmpty()) {
			throw new Refused(Refused.NOT_AN_EDITOR, network);
		}
		if (jdbc.queryForObject("SELECT count(*) FROM network WHERE deleted_at IS NULL AND owner_user_id = ?", Long.class,
				to) >= limits.userNetworks()) {
			throw new Refused(Refused.FULL, network);
		}
		if (jdbc.update("UPDATE network n SET owner_user_id = ?, owner_hash = NULL, given_at = now() WHERE n.id = ? AND n.owner_user_id = ?"
				+ " AND n.deleted_at IS NULL AND EXISTS (SELECT 1 FROM network_members m WHERE m.network_id = n.id"
				+ " AND m.user_id = ? AND m.role = 'editor')", to, network, from, to) == 0) {
			throw new Refused(Refused.NOT_AN_EDITOR, network);
		}
		jdbc.update("DELETE FROM network_members WHERE network_id = ? AND user_id = ?", network, to);
		jdbc.update("UPDATE share_links SET created_by = ? WHERE network_id = ?", to, network);
		// a homework copy that changes hands is no longer one: the typed name and the tie go (#3892, design §9)
		jdbc.update("DELETE FROM homework_copy WHERE network_id = ?", network);
	}

	/**
	 * Has the editors of the networks that were handed over checked again: the new owner's start again as the owner's, and
	 * a switch that lets only the owner edit now means the new one. After the delete; a failure is logged and undoes nothing.
	 */
	void handedOver(Set<String> ids) {
		for (String id : ids) {
			try {
				networks.accessChanged(id);
				if (networks.isOnlyOwnerEdits(id)) {
					networks.setOnlyOwnerEdits(id, true);
				}
			} catch (RuntimeException e) {
				LOG.warn("The editors of a network that was handed over could not be checked", e);
			}
		}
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
		// their students' copies stay, without the typed names, and are kept 30 days at most (#3892)
		// held first, so that a copy being started is either seen below or refused
		jdbc.queryForList("SELECT id FROM homework WHERE owner_user_id IN " + deleted + " FOR UPDATE", args);
		jdbc.update("UPDATE homework_copy SET student_name = NULL, keep_until = LEAST(keep_until, now() + interval '30 days') "
				+ "WHERE homework_id IN (SELECT id FROM homework WHERE owner_user_id IN " + deleted + ")", args);
		jdbc.update("DELETE FROM homework WHERE owner_user_id IN " + deleted, args);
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
