package unbbayes.web.homework;

import java.sql.Timestamp;
import java.time.Duration;
import java.time.Instant;
import java.time.InstantSource;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import unbbayes.actions.ActionException;
import unbbayes.web.limits.Limits;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/**
 * The students' copies of homework (#3892, design docs/design/web-homework.md §3 and §11): somebody with the link types a
 * name and gets a network of their own, made of what the homework keeps.
 */
@Component
@ConditionalOnHomework
public class HomeworkCopies {

	static final int FOR_EACH_HOMEWORK = 100;
	static final int FOR_EACH_ACCOUNT = 300;
	static final int FOR_EACH_BROWSER = 5;
	static final int NAME_LENGTH = 40;
	/** How long after its last day a guest's copy is kept. */
	static final Duration KEPT_AFTER_END = Duration.ofDays(30);

	/** What the server says when homework has had its share of it. */
	static final String NO_ROOM = "There is no room for another copy right now.";

	/** Whether a copy can be started. */
	public enum State {
		OPEN,
		/** The last day is over. */
		ENDED,
		/** This homework, or its teacher, has as many copies as it may. */
		FULL,
		/** This browser or account has as many copies of it as one may. */
		FULL_HERE
	}

	/** A copy that the caller already has, with the name typed for it. */
	public record Mine(String network, String name) {
	}

	/** A homework as somebody with its link sees it. */
	public record Offer(HomeworkLists.Homework homework, State state, List<Mine> mine) {
	}

	private final JdbcTemplate jdbc;
	private final HomeworkLists lists;
	private final NetworkService networks;
	private final Limits limits;
	private final TransactionTemplate transaction;
	/** One teacher's starts run one at a time, so the limits hold; there is one server (login ADR §2). */
	private final Object[] locks = new Object[16];
	private volatile InstantSource clock = InstantSource.system();

	HomeworkCopies(JdbcTemplate jdbc, HomeworkLists lists, NetworkService networks, Limits limits,
			TransactionTemplate transaction, @Value("${unbbayes.web.auth.guest-cookie-lifetime:P90D}") Duration guestCookie,
			@Value("${unbbayes.web.delete.retention:P7D}") Duration retention) {
		requireAccessFor(guestCookie, retention);
		this.jdbc = jdbc;
		this.lists = lists;
		this.networks = networks;
		this.limits = limits;
		this.transaction = transaction;
		for (int i = 0; i < locks.length; i++) {
			locks[i] = new Object();
		}
	}

	/**
	 * Refuses to start when a copy could outlive the guest's cookie: somebody without an account who comes back only after
	 * the end would then never open it again (design §3). A copy lasts at most the days a homework may run, one more for
	 * the end of its last day, the time it is kept after that, and the time it can be restored.
	 */
	static void requireAccessFor(Duration guestCookie, Duration retention) {
		Duration copy = Duration.ofDays(HomeworkLists.MOST_DAYS + 1).plus(KEPT_AFTER_END).plus(retention);
		if (guestCookie.compareTo(copy) <= 0) {
			throw new IllegalStateException("With homework on, unbbayes.web.auth.guest-cookie-lifetime (" + guestCookie
					+ ") must be longer than a homework copy can last, " + copy + ".");
		}
	}

	/** For tests: replaces the clock. */
	public void setClock(InstantSource clock) {
		this.clock = clock;
	}

	/**
	 * The homework of this link; empty if there is none.
	 *
	 * @param caller whose copies to name: a guest or an account; null for somebody who has none yet
	 */
	public Optional<Offer> open(String code, Ownership caller) {
		return lists.byCode(code).map(found -> {
			List<Mine> mine = mine(found.homework().id(), caller);
			return new Offer(found.homework(), state(found, mine), mine);
		});
	}

	/**
	 * Starts a copy for this guest or account.
	 *
	 * @param author who the copy's first op is by: never the typed name, which the log would keep after the list is gone
	 * @param client who the request's client is, for the limit on new networks
	 * @return the new copy; empty if the link leads nowhere
	 * @throws ActionException        {@link ActionException#INVALID_ARGUMENTS} for the name
	 * @throws LimitExceededException if no copy can be started
	 */
	public Optional<Mine> start(String code, String name, String author, String client, Ownership caller) throws ActionException {
		Optional<HomeworkLists.Linked> linked = lists.byCode(code);
		if (linked.isEmpty()) {
			return Optional.empty();
		}
		HomeworkLists.Linked found = linked.get();
		String typed = checked(name);
		synchronized (locks[Math.floorMod(found.owner().hashCode(), locks.length)]) {
			State state = state(found, mine(found.homework().id(), caller));
			if (state != State.OPEN) {
				throw refused(state, found.homework());
			}
			requireShare();
			OpResult made = networks.copyGiven(author, lists.given(found.homework().id()), client, caller);
			if (!made.isAccepted()) {
				throw new ActionException(made.code(), made.message(), made.hint());
			}
			try {
				if (!tie(made.networkId(), found.homework().id(), typed)) {
					// the teacher deleted the list meanwhile: a network without its tie must not stay
					networks.delete(made.networkId());
					return Optional.empty();
				}
			} catch (DataAccessException e) {
				networks.delete(made.networkId());
				throw e;
			}
			return Optional.of(new Mine(made.networkId(), typed));
		}
	}

	/**
	 * Ties a new network to its homework, holding the homework's row, so that a teacher's change or delete comes wholly
	 * before or after; the copy is kept from the last day as it is now.
	 *
	 * @return false if the homework is gone
	 */
	private boolean tie(String network, UUID homework, String name) {
		return transaction.execute(status -> {
			List<Timestamp> endsAt = jdbc.queryForList("SELECT ends_at FROM homework WHERE id = ? FOR SHARE", Timestamp.class,
					homework);
			if (endsAt.isEmpty()) {
				return false;
			}
			jdbc.update("INSERT INTO homework_copy (network_id, homework_id, student_name, started_at, keep_until) "
					+ "VALUES (?, ?, ?, ?, ?)", network, homework, name, Timestamp.from(clock.instant()),
					Timestamp.from(endsAt.get(0).toInstant().plus(KEPT_AFTER_END)));
			return true;
		});
	}

	private static String checked(String name) throws ActionException {
		String ret = name == null ? "" : name.strip();
		if (ret.isEmpty() || ret.codePointCount(0, ret.length()) > NAME_LENGTH
				|| ret.codePoints().anyMatch(Character::isISOControl)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					"a name has 1 to " + NAME_LENGTH + " characters", "Type a first name or a nickname.");
		}
		return ret;
	}

	private State state(HomeworkLists.Linked found, List<Mine> mine) {
		if (!clock.instant().isBefore(found.homework().endsAt())) {
			return State.ENDED;
		}
		if (count("homework_id = ?", found.homework().id()) >= FOR_EACH_HOMEWORK
				|| count("homework_id IN (SELECT id FROM homework WHERE owner_user_id = ?)", found.owner()) >= FOR_EACH_ACCOUNT) {
			return State.FULL;
		}
		return mine.size() >= FOR_EACH_BROWSER ? State.FULL_HERE : State.OPEN;
	}

	private long count(String where, Object value) {
		return jdbc.queryForObject("SELECT count(*) FROM homework_copy WHERE " + where, Long.class, value);
	}

	private List<Mine> mine(UUID homework, Ownership caller) {
		if (caller == null || caller.needsToken()) {
			return List.of();
		}
		boolean user = caller.ownerUser() != null;
		return jdbc.query("SELECT c.network_id, c.student_name FROM homework_copy c JOIN network n ON n.id = c.network_id "
				+ "WHERE c.homework_id = ? AND n.deleted_at IS NULL AND n." + (user ? "owner_user_id" : "owner_guest")
				+ " = ? ORDER BY c.started_at", (rs, row) -> new Mine(rs.getString(1), rs.getString(2)), homework,
				user ? caller.ownerUser() : caller.ownerGuest());
	}

	/**
	 * Homework may take half of the networks and half of the counted storage this server keeps, so that a class can't push
	 * out everybody else (Uber TL on #3892). Only a new copy is refused: the copies there are open and take edits.
	 */
	private void requireShare() {
		// an account's copy whose list is gone is that account's network like any other, and takes no share
		String counted = "FROM homework_copy c JOIN network n ON n.id = c.network_id "
				+ "WHERE c.homework_id IS NOT NULL OR n.owner_guest IS NOT NULL";
		long copies = jdbc.queryForObject("SELECT count(*) " + counted, Long.class);
		long bytes = jdbc.queryForObject("SELECT coalesce(sum(coalesce(octet_length(args), 0) + coalesce(octet_length(result), "
				+ "0)), 0) FROM op WHERE network_id IN (SELECT c.network_id " + counted + ")", Long.class);
		if (copies >= limits.networks() / 2 || bytes >= limits.storageBytes() / 2) {
			throw new LimitExceededException(NetworkService.NETWORK_LIMIT, NO_ROOM, "Try again in a few days.");
		}
	}

	private static LimitExceededException refused(State state, HomeworkLists.Homework homework) {
		String message = switch (state) {
			case ENDED -> "this homework ended on " + homework.due();
			case FULL -> "this homework has no room for another copy";
			case FULL_HERE -> "you have " + FOR_EACH_BROWSER + " copies of this homework, the most there can be here";
			case OPEN -> throw new IllegalStateException("nothing to refuse");
		};
		return new LimitExceededException(NetworkService.NOT_ALLOWED, message,
				state == State.FULL_HERE ? "Go on with one of them." : "Ask " + homework.teacher() + ".");
	}
}
