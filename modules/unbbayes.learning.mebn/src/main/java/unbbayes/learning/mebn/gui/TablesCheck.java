package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * The user's tables, as {@code mebn-learning check-data} sees them with the user's choices (#3019). It runs the program and reads its
 * {@code check.json}; it works nothing out itself. The choices are kept in a folder of UnBBayes' own, never in the user's, so that they are there when
 * the same tables are opened again. Swing thread only; the program runs on a thread of its own, one at a time.
 */
final class TablesCheck {

	/** What the program found with some choices. */
	static final class Reading {
		private final JSONObject check;
		private final JSONObject choices;
		private final File dir;
		/** The same in every reading that differs from another one only in what the user chose on the page Columns. */
		private final Object rows;
		private final JSONObject asked;

		Reading(JSONObject check, JSONObject choices, File dir, Object rows) {
			this.check = check;
			this.choices = choices;
			this.dir = dir;
			this.rows = rows;
			asked = null;
		}

		/** @param asked what the program was asked with first: the ticks that don't fit any more were taken out for {@code found} */
		private Reading(Reading found, JSONObject asked) {
			check = found.check;
			choices = found.choices;
			dir = found.dir;
			rows = found.rows;
			this.asked = asked;
		}

		/** @return whether only the choices of the page Columns are other ones */
		boolean hasTheRowsOf(Reading other) {
			return other != null && rows == other.rows;
		}

		/** @return check.json (python/mebn-learning/docs/own-data.md) */
		JSONObject getCheck() {
			return check;
		}

		/** @return whether the tables can be learned from as they are */
		boolean isReady() {
			return check.optBoolean("ready");
		}

		File leftOut() {
			return new File(dir, "left-out.csv");
		}

		List<JSONObject> list(String name) {
			return objects(check.optJSONArray(name));
		}

		/** @return a table of check.json, or null */
		JSONObject table(String name) {
			for (JSONObject t : list("tables")) {
				if (t.getString("table").equals(name)) {
					return t;
				}
			}
			return null;
		}

		/** @return how many proposed links the user hasn't confirmed or given up */
		int waiting() {
			int waiting = 0;
			for (JSONObject link : list("links")) {
				waiting += DataWords.isWaiting(link) ? 1 : 0;
			}
			return waiting;
		}

		/** @return what the user should look at: every problem but a key that the user has settled */
		List<JSONObject> toCheck() {
			List<JSONObject> open = new ArrayList<JSONObject>();
			for (JSONObject p : list("problems")) {
				if (!CHOOSE_KEY.equals(p.optString("choice")) || withoutKey().contains(p.getString("table"))) {
					open.add(p);
				}
			}
			return open;
		}

		/** @return the columns that can be learned, in the user's order: also those that aren't, and a part of a key of several columns (#3315) */
		List<JSONObject> columns() {
			final List<String> order = strings(choices.optJSONArray("order"));
			List<JSONObject> all = new ArrayList<JSONObject>();
			for (JSONObject c : list("columns")) {
				if (isPart(c) || !"key".equals(c.optString("reason")) && !"link".equals(c.optString("reason"))) {
					all.add(c);
				}
			}
			if (!order.isEmpty()) { // the program keeps the order of those it learns, and puts the others where the file has them
				Collections.sort(all, new Comparator<JSONObject>() {
					public int compare(JSONObject a, JSONObject b) {
						return Integer.compare(at(a), at(b));
					}

					private int at(JSONObject c) {
						int at = order.indexOf(nameOf(c));
						return at < 0 ? order.size() : at;
					}
				});
			}
			if (order.isEmpty() || choices.optInt(ORDER_V) != KNOWS_PARTS) {
				partsFirst(all);
			}
			return all;
		}

		/**
		 * An order from before #3315 has the parts of keys at its end, because they weren't on the page, and one in database.json can leave them out. At the
		 * end they could explain nothing. So those that aren't learned are shown before the other columns of their table, where the program puts them too.
		 */
		private void partsFirst(List<JSONObject> all) {
			List<JSONObject> parts = new ArrayList<JSONObject>(), inFile = list("columns");
			for (JSONObject c : inFile) {
				if (isPart(c) && !c.optBoolean("learn")) {
					parts.add(c);
				}
			}
			all.removeAll(parts);
			for (JSONObject part : parts) {
				int at = -1, later = -1;
				for (int i = 0; i < all.size(); i++) {
					JSONObject c = all.get(i);
					if (!parts.contains(c)) {
						boolean after = !isPart(c) || inFile.indexOf(c) > inFile.indexOf(part);
						at = at < 0 && after && c.getString("table").equals(part.getString("table")) ? i : at;
						later = later < 0 && inFile.indexOf(c) > inFile.indexOf(part) ? i : later;
					}
				}
				all.add(at >= 0 ? at : later >= 0 ? later : all.size(), part);
			}
		}

		/** @return a column by its name, or null */
		JSONObject column(String name) {
			for (JSONObject c : list("columns")) {
				if (nameOf(c).equals(name)) {
					return c;
				}
			}
			return null;
		}

		/** @return those of {@link #columns()} that are learned */
		List<JSONObject> learned() {
			List<JSONObject> learned = new ArrayList<JSONObject>();
			for (JSONObject c : columns()) {
				if (c.optBoolean("learn")) {
					learned.add(c);
				}
			}
			return learned;
		}

		/** @return whether these are the choices it was found with, or was asked with, before the ticks that no longer fit were taken out */
		boolean isOf(JSONObject asked) {
			return choices.similar(asked) || this.asked != null && this.asked.similar(asked);
		}

		List<JSONObject> linksOf(String table) {
			List<JSONObject> links = new ArrayList<JSONObject>();
			for (JSONObject k : list("links")) {
				if (k.getString("table").equals(table)) {
					links.add(k);
				}
			}
			return links;
		}

		/** @return the problem that a table has with its key, or null */
		JSONObject keyProblem(String table) {
			for (JSONObject p : list("problems")) {
				if (NO_KEY.equals(p.getString("problem")) && p.getString("table").equals(table)) {
					return p;
				}
			}
			return null;
		}

		/** @return the tables that have no key yet, or one that is only proposed; none while a file can't be read, because that comes first */
		List<String> withoutKey() {
			List<String> names = new ArrayList<String>();
			for (JSONObject t : list("files_not_read").isEmpty() ? list("tables") : Collections.<JSONObject>emptyList()) {
				if (t.optBoolean("used") && (t.isNull("key") || PROPOSED.equals(t.optString("key_by")))) {
					names.add(t.getString("table"));
				}
			}
			return names;
		}
	}

	/** Gets what the program found. */
	interface Answer {
		/** @param reading null when the program couldn't say; {@link TablesCheck#getFailure} has why */
		void got(Reading reading);
	}

	static final String NO_KEY = "no-key", EMPTY_KEY = "empty-key", UNMATCHED_KEY = "unmatched-key", EMPTY_VALUE = "empty-value", EMPTY_ROW_KEY = "empty-row-key";
	static final String CHOOSE_KEY = "choose-key", LEAVE_TABLE_OUT = "leave-table-out", DROP_LINK = "drop-link";
	static final String PROPOSED = "proposed";

	/** In the choices, beside the order: the user saw the parts of keys in it, so it is shown as it is. */
	private static final String ORDER_V = "order_v";
	private static final int KNOWS_PARTS = 2;

	static final String CATEGORY = "category", NUMBER = "number", DATE = "date", LEAVE_OUT = "leave-out", LEAVE_COLUMN_OUT = "leave-column-out";

	/** What the user can do with an arc of the model (python/mebn-learning/docs/learn-data.md). */
	static final String REMOVE = "remove", USE = "use";
	/** Why a choice about an arc has nothing to hold on to now: a column isn't learned, the parent comes after the child, a link is gone, or only one path is left. */
	static final String NOT_LEARNED = "column", BELOW = "order", NO_LINK = "link", ONE_PATH = "path";

	private final File source;
	private final File home;
	private final List<String> program;
	private final List<Runnable> listeners = new ArrayList<Runnable>();
	/** One for all, so the program runs once at a time, also when the tables are opened again before the last check has ended. */
	private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(new ThreadFactory() {
		public Thread newThread(Runnable r) {
			Thread t = new Thread(r, "mebn-learning check-data");
			t.setDaemon(true);
			return t;
		}
	});
	/** The checks that have a place on the disk. When UnBBayes ends, nobody closes their pages. */
	private static final Set<TablesCheck> OPEN = Collections.synchronizedSet(new LinkedHashSet<TablesCheck>());
	private static final int LEAVE_SECONDS = 10;

	static {
		Runtime.getRuntime().addShutdownHook(new Thread("mebn-learning check-data end") {
			@Override
			public void run() {
				for (TablesCheck open : OPEN.toArray(new TablesCheck[0])) {
					open.close();
				}
				try { // what a page that was just closed removes, too
					WORKER.submit(new Runnable() {
						public void run() {
						}
					}).get(LEAVE_SECONDS, TimeUnit.SECONDS);
				} catch (Exception e) { // the next UnBBayes that opens tables removes it
					e.printStackTrace();
				}
			}
		});
	}

	private final File places;
	/** Where the program writes, or null before it runs. The worker's only. */
	private CheckPlace place;
	/** The choices in force: {@code {"v": 1, "choices": [...]}}. */
	private JSONObject mine;
	/** The choices of an earlier run, as they came: only looking at them doesn't replace the user's last ones. */
	private JSONObject lent;
	private LearnSettings settings;
	private Reading reading;
	private String failure;
	/** The choices with a change to the columns that the program is looking at, or null. */
	private JSONObject wanted;
	private volatile PipelineProcess going;
	private volatile int turn;
	private boolean busy;
	private volatile boolean closed;
	/** The table being read, its number and of how many, or null. */
	private JSONObject progress;

	/**
	 * @param source a folder of CSV files, or an SQLite file
	 * @param places where UnBBayes keeps what it knows about each source
	 * @param program how to start mebn-learning, or null when it isn't there
	 */
	TablesCheck(File source, File places, List<String> program) {
		this.source = source.getAbsoluteFile();
		this.program = program;
		this.places = places;
		String name = this.source.getName().replaceAll("[^\\p{L}\\p{N}._-]", "_");
		home = new File(places, (name.length() > 40 ? name.substring(0, 40) : name) + "-" + Integer.toHexString(this.source.getPath().hashCode()));
		mine = saved(choicesFile());
		settings = LearnSettings.fromJson(savedSettings());
	}

	/** The tables of an earlier run, with the choices and settings that it had. */
	TablesCheck(OwnDataRequest run, File places, List<String> program) {
		this(run.getSource(), places, program);
		lent = saved(run.getChoices());
		mine = lent;
		settings = run.getSettings();
	}

	/** @return where the checks of this user are kept */
	static File places() {
		return new File(new File(System.getProperty("user.home"), ".unbbayes"), "mebn-learning-checks");
	}

	File getSource() {
		return source;
	}

	/** @return the file with the choices, for {@code --choices} */
	File choicesFile() {
		return new File(home, "my-choices.json");
	}

	/** @return what was found last with the choices in force, or null */
	Reading getReading() {
		return reading;
	}

	/** @return whether the program is reading the tables for the choices in force */
	boolean isBusy() {
		return busy;
	}

	/** @return the {@code table} that is being read, its {@code number} and {@code of} how many, or null */
	JSONObject getProgress() {
		return progress;
	}

	/** @return what the program said when it couldn't check the tables; empty when it said nothing, null when all is well */
	String getFailure() {
		return failure;
	}

	boolean hasChoices() {
		return mine.getJSONArray("choices").length() > 0 || mine.has("columns") || mine.has("order") || !arcs().isEmpty();
	}

	/**
	 * @return the settings, without what the tables don't have now: the column of dates, or as many periods. The user's own stay as they are until
	 *         they are set again, so they come back with the dates
	 */
	LearnSettings getSettings() {
		if (reading == null || LearnSettings.RANDOM_ROWS.equals(settings.getDate())) {
			return settings;
		}
		for (JSONObject d : reading.list("dates")) {
			if (nameOf(d).equals(settings.getDate())) {
				JSONObject by = settings.getPeriod() == null || d.optJSONObject("by") == null ? null : d.getJSONObject("by").optJSONObject(settings.getPeriod());
				return by != null && settings.getTestPeriods() < by.optInt("periods") ? settings : settings.withPeriods(null, 0);
			}
		}
		return settings.withDate(null).withPeriods(null, 0);
	}

	void setSettings(LearnSettings settings) {
		this.settings = settings;
		lent = null;
		try {
			save();
		} catch (IOException e) {
			e.printStackTrace(); // they still hold for this window
		}
	}

	JSONObject getChoices() {
		return mine;
	}

	/** @return a copy of the choices for one run, which stays as it is: the run can only go on with the same ones */
	File choicesForRun() throws IOException {
		File copy = new File(home, "run-" + UUID.randomUUID().toString().substring(0, 8) + ".json");
		write(copy, toLearn());
		return copy;
	}

	/** @return whether a run learned with these choices and settings, so that nothing was changed since */
	boolean isAsIn(OwnDataRequest run) {
		JSONObject then = saved(run.getChoices()), now = toLearn();
		for (String part : new String[] { "choices", "columns", "arcs" }) {
			JSONArray a = then.optJSONArray(part), b = now.optJSONArray(part);
			if (!(a == null ? new JSONArray() : a).similar(b == null ? new JSONArray() : b)) {
				return false;
			}
		}
		return settings.equals(run.getSettings()) && isInOrder(then, run);
	}

	/** Only the columns that are learned count: moving another changes nothing. */
	private boolean isInOrder(JSONObject then, OwnDataRequest run) {
		List<String> now = new ArrayList<String>(), before = strings(then.optJSONArray("order"));
		for (JSONObject c : reading.learned()) {
			now.add(nameOf(c));
		}
		if (before.isEmpty()) { // the program's own order: the run has it, once it has read the tables
			try {
				File check = new File(new File(run.getOutDir(), "check"), "check.json");
				for (JSONObject c : check.isFile() ? objects(json(check).optJSONArray("columns")) : Collections.<JSONObject>emptyList()) {
					before.add(nameOf(c));
				}
			} catch (IOException e) {
				before.clear();
			} catch (JSONException e) {
				before.clear(); // damaged
			}
			if (before.isEmpty()) {
				return !mine.has("order");
			}
		}
		before.retainAll(now);
		return before.equals(now);
	}

	// ---- the arcs, which the user changes on the page Review

	/** @return the choices about arcs, also those that {@link #hinders} keeps from the next run */
	List<JSONObject> arcs() {
		return objects(mine.optJSONArray("arcs"));
	}

	/**
	 * @param links the path that the choice is about, as in the run's report.json
	 * @param same the other paths that lead every row to the same rows
	 * @param choice {@link #REMOVE} or {@link #USE}
	 * @return a choice about an arc. The program looks only at its first four fields; the other paths are for {@link #hinders}
	 */
	static JSONObject arc(String child, String parent, List<String> links, List<List<String>> same, String choice) {
		JSONArray paths = new JSONArray();
		for (List<String> path : same) {
			paths.put(new JSONArray(path));
		}
		return new JSONObject().put("child", child).put("parent", parent).put("links", new JSONArray(links)).put("choice", choice).put("same_rows", paths);
	}

	/**
	 * The program refuses a choice about an arc that it can't find, and then nothing is learned. So such a choice waits here until what it needs is back.
	 *
	 * @return why a choice about an arc can't be used with what is chosen now, or null when it can
	 */
	String hinders(JSONObject arc) {
		List<String> learned = new ArrayList<String>();
		for (JSONObject c : reading.learned()) {
			learned.add(nameOf(c));
		}
		int child = learned.indexOf(arc.getString("child")), parent = learned.indexOf(arc.getString("parent"));
		if (child < 0 || parent < 0) {
			return NOT_LEARNED;
		}
		if (parent > child) {
			return BELOW;
		}
		if (missingLink(strings(arc.getJSONArray("links"))) != null) {
			return NO_LINK;
		}
		JSONArray same = arc.optJSONArray("same_rows");
		if (USE.equals(arc.getString("choice")) && same != null) { // a file that another program wrote may not say which they are
			for (int i = 0; i < same.length(); i++) {
				if (missingLink(strings(same.getJSONArray(i))) == null) {
					return null;
				}
			}
			return ONE_PATH;
		}
		return null;
	}

	/** @return the first link of a path that the tables don't have now, as {@code Table.Column}, or null */
	String missingLink(List<String> path) {
		Set<String> used = new LinkedHashSet<String>();
		for (JSONObject k : reading.list("links")) {
			if (k.optBoolean("used")) {
				used.add(k.getString("table") + "." + DataWords.join(strings(k.getJSONArray("columns")), "+"));
			}
		}
		for (String link : path) {
			String name = link.startsWith("~") ? link.substring(1) : link;
			if (!used.contains(name)) {
				return name;
			}
		}
		return null;
	}

	/** @return the choices in force and this one about an arc, in place of any earlier one about it or a path to the same rows */
	JSONObject withArc(JSONObject arc) {
		return withArcs(without(arcs(), arc), arc);
	}

	private static List<JSONObject> without(List<JSONObject> arcs, JSONObject arc) {
		Set<List<String>> paths = new LinkedHashSet<List<String>>();
		paths.add(strings(arc.getJSONArray("links")));
		for (int i = 0; arc.optJSONArray("same_rows") != null && i < arc.getJSONArray("same_rows").length(); i++) {
			paths.add(strings(arc.getJSONArray("same_rows").getJSONArray(i)));
		}
		List<JSONObject> others = new ArrayList<JSONObject>();
		for (JSONObject a : arcs) {
			if (!a.getString("child").equals(arc.getString("child")) || !a.getString("parent").equals(arc.getString("parent")) || !paths.contains(strings(a.getJSONArray("links")))) {
				others.add(a);
			}
		}
		return others;
	}

	private JSONObject withArcs(List<JSONObject> arcs, JSONObject more) {
		JSONObject next = new JSONObject((wanted == null ? mine : wanted).toString());
		JSONArray all = new JSONArray(arcs);
		if (more != null) {
			all.put(more);
		}
		return next.put("arcs", all);
	}

	/** Takes a choice about an arc. The program isn't asked, because it looks at the arcs only when it learns. */
	void choose(JSONObject arc) {
		take(withArc(arc));
	}

	/** Forgets a choice about an arc. */
	void forget(JSONObject arc) {
		take(withArcs(without(arcs(), arc), null));
	}

	private void take(JSONObject choices) {
		if (wanted != null) {
			change(choices, new Refused() {
				public void because(String why) {
					// what the program is looking at is refused, and that is said where it was asked
				}
			});
			return;
		}
		lent = null;
		use(new Reading(reading.check, choices, reading.dir, reading.rows));
	}

	/** @return the choices for the program: those in force, without what {@link #hinders} has a reason against */
	JSONObject toLearn() {
		return toLearn(mine);
	}

	/** @return these choices, without what {@link #hinders} has a reason against now, and without the arcs of a column that they leave out */
	JSONObject toLearn(JSONObject choices) {
		Set<String> leftOut = new LinkedHashSet<String>();
		for (JSONObject c : objects(choices.optJSONArray("columns"))) {
			if (LEAVE_OUT.equals(c.optString("treat"))) {
				leftOut.add(nameOf(c));
			}
		}
		JSONArray arcs = new JSONArray();
		for (JSONObject a : objects(choices.optJSONArray("arcs"))) {
			if (hinders(a) == null && !leftOut.contains(a.getString("child")) && !leftOut.contains(a.getString("parent"))) {
				arcs.put(a);
			}
		}
		return arcs.length() == objects(choices.optJSONArray("arcs")).size() ? choices : new JSONObject(choices.toString()).put("arcs", arcs);
	}

	/** @return the choices in force, with a column left out */
	JSONObject withoutColumn(JSONObject column) {
		return with(mine, nameOf(column), new JSONObject().put("table", column.getString("table")).put("column", column.getString("column")).put("treat", LEAVE_OUT));
	}

	// ---- the columns

	/** @return the column's name for the program */
	static String nameOf(JSONObject column) {
		return column.getString("table") + "." + column.getString("column");
	}

	/** @return how the user wants a column treated, also while the program looks at it; null for the usual way */
	String wanted(JSONObject column) {
		for (JSONObject c : objects((wanted == null ? mine : wanted).optJSONArray("columns"))) {
			if (nameOf(c).equals(nameOf(column))) {
				return c.getString("treat");
			}
		}
		return null;
	}

	/** @return whether the program is looking at a change to the columns */
	boolean isTrying() {
		return wanted != null;
	}

	/** @return whether a column is part of a key or a link of several columns, and can be learned: it starts unticked (#3315) */
	static boolean isPart(JSONObject column) {
		return column.has("part");
	}

	private static boolean isLearned(String treat) {
		return treat != null && !LEAVE_OUT.equals(treat) && !DATE.equals(treat);
	}

	/** @return the learned columns of other tables that have the same values as this one, of which only one can be learned */
	private List<JSONObject> rivals(JSONObject column) {
		List<JSONObject> rivals = new ArrayList<JSONObject>();
		for (JSONObject c : reading.columns()) {
			if (learns(c) && (sameValues(column).contains(nameOf(c)) || sameValues(c).contains(nameOf(column)))) {
				rivals.add(c);
			}
		}
		return rivals;
	}

	private static List<String> sameValues(JSONObject column) {
		return namesIn(column, "same_values");
	}

	/** @return the columns that a part of a key names, as {@code Table.Column} */
	static List<String> namesIn(JSONObject column, String field) {
		List<String> names = new ArrayList<String>();
		for (JSONObject c : objects(isPart(column) ? column.getJSONObject("part").optJSONArray(field) : null)) {
			names.add(nameOf(c));
		}
		return names;
	}

	/** @return the column that is learned in place of this one, because it has the same values, or null */
	String learnedInstead(JSONObject column) {
		List<JSONObject> rivals = learns(column) ? Collections.<JSONObject>emptyList() : rivals(column);
		return rivals.isEmpty() ? null : nameOf(rivals.get(0));
	}

	/** @return the column that is learned now and the one that gave way to it, when that was the last change, or null */
	String[] getMoved() {
		return moved;
	}

	/** @return whether a column is learned, or will be when the program agrees to what it is looking at */
	boolean learns(JSONObject column) {
		String treat = isTrying() ? wanted(column) : null;
		if (isTrying() && isPart(column)) {
			return isLearned(treat);
		}
		return hoped.contains(nameOf(column)) || (treat == null ? column.optBoolean("learn") : !LEAVE_OUT.equals(treat) && !DATE.equals(treat));
	}

	/**
	 * Treats a column in another way, when the program says that it can be.
	 *
	 * @param treat {@link #CATEGORY}, {@link #NUMBER}, {@link #DATE} or {@link #LEAVE_OUT}
	 * @param refused called when it can't be, with what the program said; nothing has changed then
	 */
	void treat(JSONObject column, String treat, Refused refused) {
		JSONObject before = wanted == null ? mine : wanted, choice = new JSONObject().put("table", column.getString("table")).put("column", column.getString("column")).put("treat", treat);
		if (isLearned(treat)) {
			before = inPlace(before, column);
		}
		String[] moving = isLearned(treat) ? movingTo(column) : null;
		hoped.remove(nameOf(column));
		// a part of a key isn't learned unless it is chosen
		change(with(before, nameOf(column), isPart(column) && LEAVE_OUT.equals(treat) ? null : choice), refused, moving);
	}

	/** @return the choices without the columns that have the same values as this one, which will be learned; and with the order that the page shows */
	private JSONObject inPlace(JSONObject choices, JSONObject column) {
		JSONObject next = choices;
		for (JSONObject c : rivals(column)) {
			next = with(next, nameOf(c), isPart(c) ? null : new JSONObject().put("table", c.getString("table")).put("column", c.getString("column")).put("treat", LEAVE_OUT));
			hoped.remove(nameOf(c));
		}
		if (isPart(column) && next.has("order") && next.optInt(ORDER_V) != KNOWS_PARTS) {
			List<String> shown = new ArrayList<String>();
			for (JSONObject c : new Reading(reading.check, next, reading.dir, reading.rows).columns()) {
				shown.add(nameOf(c));
			}
			next = withOrder(next, shown);
		}
		return next;
	}

	private String[] movingTo(JSONObject column) {
		List<JSONObject> rivals = rivals(column);
		return rivals.isEmpty() ? null : new String[] { nameOf(column), nameOf(rivals.get(0)) };
	}

	/** Learns a column that isn't: as usual, or as a category when it usually isn't learned. */
	void learn(JSONObject column, Refused refused) {
		String[] moving = movingTo(column);
		JSONObject before = inPlace(wanted == null ? mine : wanted, column);
		String usual = isPart(column) ? column.getJSONObject("part").optString("usual") : null;
		JSONObject next = with(before, nameOf(column), usual == null ? null : new JSONObject().put("table", column.getString("table")).put("column", column.getString("column"))
				.put("treat", NUMBER.equals(usual) ? NUMBER : CATEGORY)); // a part of a key isn't learned unless it is chosen
		JSONArray choices = new JSONArray();
		for (JSONObject c : objects(next.getJSONArray("choices"))) { // the choice for its empty cells may have left it out
			if (!(LEAVE_COLUMN_OUT.equals(c.optString("choice")) && c.getString("table").equals(column.getString("table")) && strings(c.optJSONArray("columns")).contains(column.getString("column")))) {
				choices.put(c);
			}
		}
		if (usual == null) {
			hoped.add(nameOf(column));
		}
		change(next.put("choices", choices), refused, moving);
	}

	/** @return a copy of the choices with this one for a column, or, with null, with none for it */
	private static JSONObject with(JSONObject choices, String column, JSONObject choice) {
		JSONArray all = new JSONArray();
		for (JSONObject c : objects(choices.optJSONArray("columns"))) {
			if (!nameOf(c).equals(column)) {
				all.put(c);
			}
		}
		return new JSONObject(choices.toString()).put("columns", choice == null ? all : all.put(choice));
	}

	/** Gets why the program refused a change. */
	interface Refused {
		void because(String why);
	}

	/** The columns that the user wants to learn, while the program is asked whether it learns them as they are. */
	private final Set<String> hoped = new LinkedHashSet<String>();

	/** The last change moved a tick: the column that is learned now, and the one that gave way. */
	private String[] moved;

	private void change(JSONObject next, Refused refused) {
		change(next, refused, null);
	}

	private void change(final JSONObject next, final Refused refused, final String[] moving) {
		lent = null;
		moved = null;
		final Object rows = reading.rows;
		tryOut(next, new Answer() {
			public void got(Reading found) {
				wanted = null;
				if (found == null) {
					String why = failure;
					failure = null;
					hoped.clear();
					refused.because(why);
					changed();
					return;
				}
				JSONObject more = next;
				for (JSONObject c : found.columns()) {
					if (hoped.contains(nameOf(c)) && !c.optBoolean("learn")) {
						more = with(more, nameOf(c), new JSONObject().put("table", c.getString("table")).put("column", c.getString("column")).put("treat", CATEGORY));
					}
				}
				hoped.clear();
				if (more != next) {
					change(more, refused, moving);
				} else {
					moved = moving;
					take(new Reading(found.check, found.choices, found.dir, rows));
				}
			}
		});
		wanted = next;
		changed();
	}

	/**
	 * Puts the columns in this order. The program isn't asked: it only learns from it.
	 *
	 * @param names the names of {@link Reading#columns()}, in the new order
	 */
	void order(List<String> names, Refused refused) {
		if (wanted != null) {
			change(withOrder(wanted, names), refused);
			return;
		}
		lent = null;
		use(new Reading(reading.check, withOrder(mine, names), reading.dir, reading.rows));
	}

	/**
	 * @return the choices with this order. Every other column gets a place too, before those of its table: one that is learned later, such as that of a
	 *         link given up, must be in the list, and at the end it could explain nothing
	 */
	private JSONObject withOrder(JSONObject choices, List<String> names) {
		List<String> all = new ArrayList<String>(names);
		for (JSONObject t : reading.list("tables")) {
			List<String> others = new ArrayList<String>();
			int first = all.size();
			for (JSONObject c : objects(t.optJSONArray("columns"))) {
				String name = t.getString("table") + "." + c.getString("column");
				int at = all.indexOf(name);
				if (at < 0) {
					others.add(name);
				} else {
					first = Math.min(first, at);
				}
			}
			all.addAll(first, others);
		}
		return new JSONObject(choices.toString()).put("order", new JSONArray(all)).put(ORDER_V, KNOWS_PARTS);
	}

	void addListener(Runnable listener) {
		listeners.add(listener);
	}

	/** Reads the tables again, with the same choices. */
	void read() {
		readWith(mine);
	}

	/** Forgets every choice, and reads the tables again. */
	void startAnew() {
		readWith(none());
	}

	/** @return the choice made for a problem, or null for the usual one */
	JSONObject chosen(JSONObject problem) {
		for (JSONObject c : objects(mine.getJSONArray("choices"))) {
			if (id(c).equals(id(problem))) {
				return c;
			}
		}
		return null;
	}

	/** Makes a choice for these problems, and reads the tables again with it. The usual choice, the first one that a problem offers, isn't written down. */
	void choose(List<JSONObject> problems, String choice) {
		JSONObject next = mine;
		for (JSONObject p : problems) {
			boolean usual = !NO_KEY.equals(p.getString("problem")) && choice.equals(p.getJSONArray("choices").getString(0));
			next = with(next, p, usual ? null : choice, null, null);
		}
		readWith(next);
	}

	/** @return the choices in force and this key for a table, with these links; null for links lets the program propose them */
	JSONObject withKey(String table, List<String> key, List<JSONObject> links) {
		return with(mine, keyOf(table), CHOOSE_KEY, key, links);
	}

	void leaveOut(String table) {
		readWith(with(mine, keyOf(table), LEAVE_TABLE_OUT, null, null));
	}

	private static JSONObject keyOf(String table) {
		return new JSONObject().put("problem", NO_KEY).put("table", table);
	}

	private JSONObject with(JSONObject choices, JSONObject problem, String choice, List<String> key, List<JSONObject> links) {
		JSONObject next = withoutKeys(new JSONObject(choices.toString()), problem.getString("table"), key, links);
		JSONArray all = new JSONArray();
		for (JSONObject c : objects(choices.getJSONArray("choices"))) {
			if (!id(c).equals(id(problem))) {
				all.put(c);
			}
		}
		if (choice != null) {
			JSONObject c = new JSONObject().put("problem", problem.getString("problem")).put("table", problem.getString("table"))
					.put("columns", new JSONArray(strings(problem.optJSONArray("columns")))).put("choice", choice);
			if (problem.has("references")) {
				c.put("references", problem.getString("references"));
			}
			if (key != null) {
				c.put("key", new JSONArray(key));
				if (links != null) {
					c.put("links", new JSONArray(links));
				}
			}
			all.put(c);
		}
		return next.put("choices", all);
	}

	/**
	 * A column that becomes a key or part of a link isn't learned any more, and the program refuses a choice that says so. The ticked parts of keys and
	 * links stay: {@link #run} asks the program which of them still can.
	 */
	private JSONObject withoutKeys(JSONObject choices, String table, List<String> key, List<JSONObject> links) {
		if (key == null || !choices.has("columns")) {
			return choices;
		}
		Set<String> taken = new LinkedHashSet<String>(key);
		for (JSONObject link : links == null ? Collections.<JSONObject>emptyList() : links) {
			taken.addAll(strings(link.getJSONArray("columns")));
		}
		JSONArray left = new JSONArray();
		for (JSONObject c : objects(choices.getJSONArray("columns"))) {
			boolean may = !c.getString("table").equals(table) || LEAVE_OUT.equals(c.getString("treat")) || isTickedPart(c);
			if (may || links != null && !taken.contains(c.getString("column"))) { // null: the program proposes links, which can take any column
				left.put(c);
			}
		}
		return choices.put("columns", left);
	}

	private static String id(JSONObject p) {
		return p.getString("problem") + '\n' + p.getString("table") + '\n' + strings(p.optJSONArray("columns")) + '\n' + p.optString("references");
	}

	/** Reads the tables with other choices, which are then those in force. */
	void readWith(final JSONObject choices) {
		busy = true;
		hoped.clear();
		if (choices != mine) {
			lent = null;
		}
		run(choices, new Answer() {
			public void got(Reading found) {
				busy = false;
				mine = found == null ? choices : found.choices; // also when the program refuses them: the page says so, and offers to start anew
				use(found);
			}
		}, true);
		changed();
	}

	/** Checks the tables with other choices, and changes nothing. A newer question replaces an older one, which then gets no answer. */
	void tryOut(JSONObject choices, Answer answer) {
		run(choices, answer, false);
	}

	/** Stops a trial: its answer isn't wanted any more. */
	void stopTrying() {
		if (!busy) {
			turn++;
			stopProgram();
		}
	}

	/** Takes what was tried as the choices in force, or, with null, says that there is nothing to show. */
	void use(Reading found) {
		moved = null;
		take(found);
	}

	private void take(Reading found) {
		reading = found;
		if (found != null) {
			if (found.choices != mine) {
				lent = null;
			}
			mine = found.choices; // those that were tried
			failure = null;
		}
		try {
			save();
		} catch (IOException e) {
			failure = String.valueOf(e.getMessage());
			reading = null;
		}
		changed();
	}

	/** @return whether a choice for a column says to learn a part of a key or a link */
	private boolean isTickedPart(JSONObject choice) {
		JSONObject column = reading == null ? null : reading.column(nameOf(choice));
		return column != null && isPart(column) && isLearned(choice.optString("treat"));
	}

	/** @return the choices about keys, links and rows. They decide which columns are part of a key or a link */
	private static JSONArray structure(JSONObject choices) {
		JSONArray all = new JSONArray();
		for (JSONObject c : objects(choices.getJSONArray("choices"))) {
			if (!EMPTY_VALUE.equals(c.optString("problem"))) {
				all.put(c);
			}
		}
		return all;
	}

	/**
	 * Asks the program. With other keys or links, a ticked part of a key may no longer be one, and the program would refuse everything. So it is asked
	 * without such ticks first, and then with those that still fit.
	 */
	private void run(final JSONObject choices, final Answer answer, final boolean shown) {
		final List<JSONObject> ticks = new ArrayList<JSONObject>();
		if (reading != null && !structure(choices).similar(structure(reading.choices))) {
			for (JSONObject c : objects(choices.optJSONArray("columns"))) {
				if (isTickedPart(c)) {
					ticks.add(c);
				}
			}
		}
		if (ticks.isEmpty()) {
			runOnce(choices, answer, shown);
			return;
		}
		JSONObject without = choices;
		for (JSONObject tick : ticks) {
			without = with(without, nameOf(tick), null);
		}
		runOnce(without, new Answer() {
			public void got(Reading found) {
				JSONObject next = found == null ? null : withTicks(found, ticks);
				if (next == null || next == found.choices) {
					answer.got(found == null ? null : new Reading(found, choices));
					return;
				}
				runOnce(next, new Answer() {
					public void got(Reading again) {
						answer.got(again == null ? null : new Reading(again, choices));
					}
				}, shown);
			}
		}, shown);
	}

	/** @return the choices that were asked with, and the ticks that fit what was found. Of columns with the same values, the first in the order is learned */
	private static JSONObject withTicks(Reading found, List<JSONObject> ticks) {
		JSONObject next = found.choices;
		Set<String> learned = new LinkedHashSet<String>();
		for (JSONObject c : found.learned()) {
			learned.add(nameOf(c));
		}
		for (JSONObject c : found.columns()) {
			for (JSONObject tick : ticks) {
				if (nameOf(tick).equals(nameOf(c)) && isPart(c) && Collections.disjoint(sameValues(c), learned)) {
					next = with(next, nameOf(c), tick);
					learned.add(nameOf(c));
				}
			}
		}
		return next;
	}

	private void runOnce(final JSONObject choices, final Answer answer, final boolean shown) {
		final int now = ++turn;
		wanted = null;
		stopProgram();
		progress = null;
		final String name = reading != null && reading.dir.getName().equals("a") ? "b" : "a";
		WORKER.execute(new Runnable() {
			public void run() {
				String why = "";
				Reading found = null;
				try {
					if (program != null && now == turn && !closed) {
						if (place == null) {
							OPEN.add(TablesCheck.this);
							CheckPlace.sweep(places);
							place = CheckPlace.make(places, home);
						}
						File dir = place.file(name), file = place.file("asked.json");
						CheckPlace.remove(dir);
						write(file, choices);
						PipelineProcess process = new PipelineProcess(argv(dir, file), null);
						going = process;
						if (now != turn || closed) { // meanwhile
							process.cancel();
						}
						why = ask(process, now, shown);
						going = null;
						CheckPlace.remove(new File(dir, "data")); // the copy of the rows; the page needs only what the program says about them
						if (why == null) {
							found = new Reading(json(new File(dir, "check.json")), choices, dir, new Object());
						}
					}
				} catch (IOException e) {
					why = String.valueOf(e.getMessage());
				} catch (JSONException e) {
					why = String.valueOf(e.getMessage());
				}
				final Reading result = found;
				final String said = why;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (now == turn && !closed) {
							progress = null;
							failure = result == null ? said : null;
							answer.got(result);
						}
					}
				});
			}
		});
	}

	private void stopProgram() {
		PipelineProcess last = going;
		if (last != null) {
			last.cancel();
		}
	}

	private List<String> argv(File dir, File choices) {
		List<String> argv = new ArrayList<String>(program);
		Collections.addAll(argv, "check-data", source.getPath(), dir.getPath(), "--choices", choices.getPath(), "--progress", "json");
		return argv;
	}

	/** @return null when the tables were checked, also when something is left to settle; else what the program said */
	private String ask(PipelineProcess process, final int now, final boolean shown) throws IOException {
		final StringBuilder errors = new StringBuilder();
		final boolean[] done = { false };
		process.run(new PipelineProcess.LineSink() {
			public void line(String line) {
				final ProgressEvent e = ProgressEvent.parse(line);
				if (e == null) {
					if (line.startsWith(PipelineProcess.ERROR)) {
						errors.append(errors.length() == 0 ? "" : "\n").append(line.substring(PipelineProcess.ERROR.length()));
					}
				} else if (e.isRun()) {
					done[0] = ProgressEvent.DONE.equals(e.getState());
				} else if (shown && e.getDetail().has("table")) {
					SwingUtilities.invokeLater(new Runnable() {
						public void run() {
							if (now == turn && !closed) {
								progress = e.getDetail();
								changed();
							}
						}
					});
				}
			}
		});
		return done[0] ? null : errors.toString();
	}

	/** Stops the program, and removes what it wrote. The choices stay. */
	void close() {
		closed = true;
		stopProgram();
		WORKER.execute(new Runnable() {
			public void run() {
				try {
					if (place != null) {
						place.remove();
						place = null;
					}
				} catch (IOException e) {
					e.printStackTrace(); // the next check of any tables tries again
				} finally {
					OPEN.remove(TablesCheck.this);
				}
			}
		});
	}

	private void changed() {
		for (Runnable listener : new ArrayList<Runnable>(listeners)) {
			listener.run();
		}
	}

	// ---- files

	private static JSONObject none() {
		return new JSONObject().put("v", 1).put("choices", new JSONArray());
	}

	private static JSONObject saved(File file) {
		try {
			JSONObject saved = file.isFile() ? json(file) : none();
			return saved.optJSONArray("choices") == null ? none() : saved;
		} catch (IOException e) {
			return none();
		} catch (JSONException e) {
			return none(); // damaged
		}
	}

	private File settingsFile() {
		return new File(home, "my-settings.json");
	}

	private JSONObject savedSettings() {
		try {
			JSONObject saved = settingsFile().isFile() ? json(settingsFile()) : null;
			if (saved != null && !saved.has("most_common")) { // from before there was this choice: the next run has it as usual
				saved.put("most_common", LearnSettings.USUAL.isMostCommon());
			}
			return saved;
		} catch (IOException e) {
			return null;
		} catch (JSONException e) {
			return null; // damaged
		}
	}

	private void save() throws IOException {
		if (lent == null) {
			write(choicesFile(), mine);
			if (!settings.equals(LearnSettings.USUAL)) {
				write(settingsFile(), settings.toJson());
			} else {
				Files.deleteIfExists(settingsFile().toPath());
			}
		}
	}

	private static void write(File file, JSONObject json) throws IOException {
		Files.createDirectories(file.getParentFile().toPath());
		File next = new File(file.getPath() + ".new");
		Files.write(next.toPath(), json.toString(2).getBytes(StandardCharsets.UTF_8));
		Files.move(next.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
	}

	private static JSONObject json(File file) throws IOException {
		return new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
	}

	static List<JSONObject> objects(JSONArray array) {
		List<JSONObject> all = new ArrayList<JSONObject>();
		for (int i = 0; array != null && i < array.length(); i++) {
			all.add(array.getJSONObject(i));
		}
		return all;
	}

	static List<String> strings(JSONArray array) {
		List<String> all = new ArrayList<String>();
		for (int i = 0; array != null && i < array.length(); i++) {
			all.add(array.getString(i));
		}
		return all;
	}
}
