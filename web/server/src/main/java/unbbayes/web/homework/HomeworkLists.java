package unbbayes.web.homework;

import java.sql.Date;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.DateTimeException;
import java.time.Instant;
import java.time.InstantSource;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import unbbayes.actions.ActionException;
import unbbayes.web.auth.Secrets;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;

/**
 * The homework an account has given, as rows of the database (#3892, design docs/design/web-homework.md §2 and §11).
 * Every method takes the account: nobody else's homework is ever found.
 */
@Component
@ConditionalOnHomework
public class HomeworkLists {

	/** How many an account may have at a time; an ended one counts until it is deleted. */
	static final int MOST = 10;
	/** The last day may be at most this long after the day it was given. */
	static final int MOST_DAYS = 50;
	static final int TITLE_LENGTH = 80;
	static final int TASK_LENGTH = 1000;
	static final int NAME_LENGTH = 80;

	/**
	 * One homework.
	 *
	 * @param code        what follows {@code #} in the link
	 * @param due         the last day
	 * @param timeZone    where that day ends
	 * @param endsAt      the end of that day, after which nobody can start
	 * @param networkName the name of the network that was given
	 */
	public record Homework(UUID id, String code, String title, String task, String teacher, LocalDate due, ZoneId timeZone,
			Instant endsAt, Instant givenAt, String networkName) {
	}

	/** The words and the last day, as the teacher sends them. */
	public record Words(String title, String task, String teacher, String due, String timeZone) {
	}

	private static final String COLUMNS = "id, code, title, task, teacher_name, due, time_zone, ends_at, given_at, network_name";

	private final JdbcTemplate jdbc;
	private final TransactionTemplate transaction;
	private final NetworkService networks;
	private volatile InstantSource clock = InstantSource.system();

	HomeworkLists(JdbcTemplate jdbc, TransactionTemplate transaction, NetworkService networks) {
		this.jdbc = jdbc;
		this.transaction = transaction;
		this.networks = networks;
	}

	/** For tests: replaces the clock. */
	public void setClock(InstantSource clock) {
		this.clock = clock;
	}

	/**
	 * What {@link #give} would refuse, so that it is said before the network is read and compiled. {@link #give} checks
	 * again, since another request may come in between.
	 *
	 * @throws LimitExceededException as {@link #give}
	 * @throws ActionException        as {@link #give}
	 */
	public void check(UUID owner, Words words) throws ActionException {
		Instant now = clock.instant();
		check(words, now, now);
		requireRoom(owner);
	}

	private void requireRoom(UUID owner) {
		if (jdbc.queryForObject("SELECT count(*) FROM homework WHERE owner_user_id = ?", Long.class, owner) >= MOST) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED,
					"an account can have " + MOST + " lists of homework at a time", "Delete one you no longer need.");
		}
	}

	/**
	 * Keeps a new homework.
	 *
	 * @param network the network as it is given
	 * @throws LimitExceededException if the account has {@link #MOST} already
	 * @throws ActionException        if a word is missing or too long, or the last day is not one that may be picked
	 */
	public Homework give(UUID owner, NetworkService.Given network, Words words) throws ActionException {
		Instant now = clock.instant();
		Checked checked = check(words, now, now);
		UUID id = UUID.randomUUID();
		String code = Secrets.random();
		return transaction.execute(status -> {
			// the account's row is held, so that two requests at once can't both take the last place
			jdbc.queryForList("SELECT id FROM users WHERE id = ? FOR NO KEY UPDATE", owner);
			requireRoom(owner);
			jdbc.update("INSERT INTO homework (id, owner_user_id, code, title, task, teacher_name, due, time_zone, ends_at,"
					+ " given_at, network_name, from_gallery, content) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", id, owner,
					code, checked.title(), checked.task(), checked.teacher(), Date.valueOf(checked.due()), checked.zone().getId(),
					Timestamp.from(checked.endsAt()), Timestamp.from(now), network.name(), network.fromGallery(),
					network.content());
			return find(owner, id).orElseThrow();
		});
	}

	/** The account's homework, the newest first. */
	public List<Homework> list(UUID owner) {
		return jdbc.query("SELECT " + COLUMNS + " FROM homework WHERE owner_user_id = ? ORDER BY given_at DESC, id",
				(rs, row) -> homework(rs), owner);
	}

	/** One of the account's homework; empty for anybody else's. */
	public Optional<Homework> find(UUID owner, UUID id) {
		return jdbc.query("SELECT " + COLUMNS + " FROM homework WHERE owner_user_id = ? AND id = ?",
				(rs, row) -> homework(rs), owner, id).stream().findFirst();
	}

	/**
	 * Changes the words or the last day. A part that is null stays as it is.
	 *
	 * @return the homework as it is now; empty if the account has none with this id
	 * @throws ActionException as {@link #give}
	 */
	public Optional<Homework> change(UUID owner, UUID id, Words words) throws ActionException {
		Homework had = find(owner, id).orElse(null);
		if (had == null) {
			return Optional.empty();
		}
		Words all = new Words(orElse(words.title(), had.title()), orElse(words.task(), had.task()),
				orElse(words.teacher(), had.teacher()), orElse(words.due(), had.due().toString()),
				orElse(words.timeZone(), had.timeZone().getId()));
		boolean newEnd = words.due() != null || words.timeZone() != null;
		// a new last day must still be to come; words can be corrected after the end
		Checked checked = check(all, had.givenAt(), newEnd ? clock.instant() : had.givenAt());
		jdbc.update("UPDATE homework SET title = ?, task = ?, teacher_name = ?, due = ?, time_zone = ?, ends_at = ?"
				+ " WHERE owner_user_id = ? AND id = ?", checked.title(), checked.task(), checked.teacher(),
				Date.valueOf(checked.due()), checked.zone().getId(), Timestamp.from(checked.endsAt()), owner, id);
		// a copy is kept from the last day on, so it moves with that day
		jdbc.update("UPDATE homework_copy SET keep_until = ? WHERE homework_id = ?",
				Timestamp.from(checked.endsAt().plus(HomeworkCopies.KEPT_AFTER_END)), id);
		return find(owner, id);
	}

	/** Deletes one of the account's homework; false if it has none with this id. */
	public boolean delete(UUID owner, UUID id) {
		List<String> copies = new ArrayList<>();
		boolean deleted = transaction.execute(status -> {
			// held first, so that a copy being started is either seen below or refused
			jdbc.queryForList("SELECT id FROM homework WHERE owner_user_id = ? AND id = ? FOR UPDATE", owner, id);
			copies.addAll(jdbc.queryForList("SELECT network_id FROM homework_copy WHERE homework_id IN "
					+ "(SELECT id FROM homework WHERE owner_user_id = ? AND id = ?)", String.class, owner, id));
			// the typed names go with the list, and a copy is kept 30 days from now at most (design §9)
			jdbc.update("UPDATE homework_copy SET student_name = NULL, keep_until = LEAST(keep_until, ?) WHERE homework_id IN "
					+ "(SELECT id FROM homework WHERE owner_user_id = ? AND id = ?)",
					Timestamp.from(clock.instant().plus(HomeworkCopies.KEPT_AFTER_END)), owner, id);
			return jdbc.update("DELETE FROM homework WHERE owner_user_id = ? AND id = ?", owner, id) > 0;
		});
		// the teacher's right to the copies ends here: whoever has one open for looking is disconnected
		copies.forEach(networks::accessChanged);
		return deleted;
	}

	private record Checked(String title, String task, String teacher, LocalDate due, ZoneId zone, Instant endsAt) {
	}

	/**
	 * @param given when it was given: the last day is counted from there
	 * @param now   the last day must end after this
	 */
	private static Checked check(Words words, Instant given, Instant now) throws ActionException {
		String title = text(words.title(), "title", TITLE_LENGTH, true);
		String task = text(words.task() == null ? "" : words.task(), "task", TASK_LENGTH, false);
		String teacher = text(words.teacher(), "teacher", NAME_LENGTH, true);
		ZoneId zone;
		LocalDate due;
		try {
			zone = ZoneId.of(String.valueOf(words.timeZone()));
			due = LocalDate.parse(String.valueOf(words.due()));
		} catch (DateTimeException e) {
			throw invalid("due must be a day such as 2027-01-29, and timeZone one such as America/Sao_Paulo");
		}
		LocalDate latest = LocalDate.ofInstant(given, zone).plusDays(MOST_DAYS);
		if (due.isAfter(latest)) {
			throw invalid("the last day can be " + latest + " at the latest, " + MOST_DAYS + " days after it was given");
		}
		Instant endsAt = due.plusDays(1).atStartOfDay(zone).toInstant();
		if (!endsAt.isAfter(now)) {
			throw invalid("the last day is over already");
		}
		return new Checked(title, task, teacher, due, zone, endsAt);
	}

	private static String text(String value, String what, int most, boolean needed) throws ActionException {
		String text = value == null ? "" : value.strip();
		if (needed && text.isEmpty()) {
			throw invalid(what + " is missing");
		}
		if (text.codePointCount(0, text.length()) > most) {
			throw invalid(what + " can have up to " + most + " characters");
		}
		if (text.indexOf('\0') >= 0) {
			throw invalid(what + " has a character that can't be kept");
		}
		return text;
	}

	private static ActionException invalid(String message) {
		return new ActionException(ActionException.INVALID_ARGUMENTS, message, null);
	}

	/** A homework and whose it is, for its link. */
	record Linked(Homework homework, UUID owner) {
	}

	Optional<Linked> byCode(String code) {
		if (code == null) {
			return Optional.empty();
		}
		return jdbc.query("SELECT " + COLUMNS + ", owner_user_id FROM homework WHERE code = ?",
				(rs, row) -> new Linked(homework(rs), rs.getObject("owner_user_id", UUID.class)), code).stream().findFirst();
	}

	/** What the homework keeps of its network. */
	NetworkService.Given given(UUID id) {
		return jdbc.queryForObject("SELECT network_name, content, from_gallery FROM homework WHERE id = ?",
				(rs, row) -> new NetworkService.Given(rs.getString(1), rs.getBytes(2), rs.getString(3)), id);
	}

	private static String orElse(String value, String other) {
		return value == null ? other : value;
	}

	private static Homework homework(ResultSet rs) throws SQLException {
		return new Homework(rs.getObject("id", UUID.class), rs.getString("code"), rs.getString("title"), rs.getString("task"),
				rs.getString("teacher_name"), rs.getDate("due").toLocalDate(), ZoneId.of(rs.getString("time_zone")),
				rs.getTimestamp("ends_at").toInstant(), rs.getTimestamp("given_at").toInstant(), rs.getString("network_name"));
	}
}
