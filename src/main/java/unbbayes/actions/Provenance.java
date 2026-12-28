package unbbayes.actions;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import unbbayes.io.LearnedFromFileIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Where the numbers of a chance node's table came from (issue #735): a {@code source}
 * ({@code data}, {@code literature}, {@code llm} or {@code user}), an optional
 * {@code reference} (a query, a citation, a URL) and an optional {@code range}, for the whole
 * table and, where they differ, per row. {@code set_cpt_from_counts} also records the counts
 * behind each row.
 * <p>
 * <b>Entries.</b> An entry is a JSON object:
 * <pre>
 * {"source": "literature", "reference": "doi:10.1000/182", "range": [0.85, 0.95]}
 * {"source": "data", "reference": "SELECT ...", "counts": {"yes": 12, "no": 88}, "total": 100}
 * </pre>
 * {@code range} is either {@code [low, high]}, the plausible interval of the probability of the
 * node's <em>first</em> state (the usual case: a source quotes one rate for a yes/no variable),
 * or one {@code [low, high]} pair per state.
 * <p>
 * <b>Rows.</b> A row without its own entry has the table's. A row can also be marked as having
 * no source although the table has one (a row {@code set_cpt_from_counts} found no counts for
 * and that had no source before); {@code get_cpt} shows it as {@code "provenance": null}.
 * <p>
 * <b>Validity.</b> Provenance belongs to one layout of the table: the node's state count and
 * its parents with their state counts. Adding or removing an arc, or changing the number of
 * states, makes the rows mean something else, so the provenance is then not reported or saved
 * ({@link #fits(CptLayout)}). It is kept in the session, though, so undoing that change brings
 * it back with the numbers it describes. When the bins of a numeric parent move, under a table that is the same for all of
 * them, the table's source stays ({@link #withoutStatesOf}).
 * <p>
 * <b>Persistence</b> is a side file next to the network file, {@code <file>.provenance.json}
 * (e.g. {@code asia.net.provenance.json}), written by {@code save_network} and read by
 * {@code open_network}. The network file itself is unchanged, so other tools and older versions
 * of UnBBayes read it as before. Rows are keyed there by their parents' states, not by position,
 * and each table's numbers are saved with it, so rows another program changed since lose their
 * source on open instead of keeping a wrong one. The side file must be a regular file inside the
 * session's allowed folders, never a symbolic link ({@link #checkedSideFile}).
 * <p>
 * Instances are immutable; the session swaps whole objects, which is what undo needs.
 */
final class Provenance {

	/** Counts from data, e.g. a SQL {@code GROUP BY}. */
	static final String DATA = "data";
	/** Published research. */
	static final String LITERATURE = "literature";
	/** The language model's own judgement. */
	static final String LLM = "llm";
	/** The user's own numbers. */
	static final String USER = "user";
	/** The allowed sources, in the order the documentation lists them. */
	static final List<String> SOURCES = Collections.unmodifiableList(Arrays.asList(DATA, LITERATURE, LLM, USER));

	/** The side file's list of the tables nobody has set yet (#1522). */
	static final String DEFAULT_TABLES = "defaultTables";
	/** The side file's {@code format} field. */
	static final String FORMAT = LearnedFromFileIO.SIDE_FILE_FORMAT;
	/** The side file's {@code version} field. */
	static final int VERSION = LearnedFromFileIO.SIDE_FILE_VERSION;
	/** The longest reference accepted, in characters (a SQL query fits; a whole paper does not). */
	static final int MAX_REFERENCE_LENGTH = 4000;
	/** A number may lie this far outside its range (tables hold floats). */
	static final double RANGE_TOLERANCE = CptLayout.SUM_TOLERANCE;

	/** The marker, by identity, of a row with no source in a table that has one. */
	private static final JSONObject UNSOURCED = new JSONObject();

	private final JSONObject table;
	private final JSONObject[] rows;
	private final int stateCount;
	private final Node[] parents;
	private final int[] parentSizes;

	/**
	 * @param layout the table's layout now; the provenance belongs to it
	 * @param table  the table's entry; null if the table as a whole has no source
	 * @param rows   one per row: null for "as the table", {@link #unsourced()} for "no source",
	 *               or the row's own entry; null for no row entries
	 */
	Provenance(CptLayout layout, JSONObject table, JSONObject[] rows) {
		this.table = table == null ? null : copy(table);
		this.rows = new JSONObject[layout.getRowCount()];
		if (rows != null) {
			for (int r = 0; r < this.rows.length; r++) {
				this.rows[r] = rows[r] == null || rows[r] == UNSOURCED ? rows[r] : copy(rows[r]);
			}
		}
		this.stateCount = layout.getStateCount();
		List<Node> listed = layout.getParents();
		this.parents = listed.toArray(new Node[listed.size()]);
		this.parentSizes = new int[parents.length];
		for (int i = 0; i < parents.length; i++) {
			parentSizes[i] = parents[i].getStatesSize();
		}
	}

	/** The marker to pass in a row of the constructor for a row with no source. */
	static JSONObject unsourced() {
		return UNSOURCED;
	}

	/** True if this provenance was recorded for the table as it is laid out now. */
	boolean fits(CptLayout layout) {
		if (layout.getStateCount() != stateCount || layout.getParents().size() != parents.length
				|| layout.getRowCount() != rows.length) {
			return false;
		}
		for (int i = 0; i < parents.length; i++) {
			// by identity: a renamed parent is still the same variable
			if (layout.getParents().get(i) != parents[i] || parents[i].getStatesSize() != parentSizes[i]) {
				return false;
			}
		}
		return true;
	}

	/**
	 * The provenance after the states of some parents changed, under a table that is the same for all of them (#2803): the table's
	 * entry stays, and so does a row's own entry that is the same for all of their states. Other rows then have no source.
	 *
	 * @param now   the table as it is laid out now, with the same parents
	 * @param moved the parents whose states changed
	 * @param lost  run if a row's own entry doesn't stay; at most once
	 * @return the provenance for the new layout; null if nothing is left
	 */
	Provenance withoutStatesOf(CptLayout now, Collection<Node> moved, Runnable lost) {
		int others = 1; // combinations of the parents that didn't change
		for (int i = 0; i < parents.length; i++) {
			others *= moved.contains(parents[i]) ? 1 : parentSizes[i];
		}
		JSONObject[] kept = new JSONObject[others];
		boolean[] seen = new boolean[others];
		boolean differs = false;
		for (int r = 0; r < rows.length; r++) {
			int other = withoutStatesOf(r, parentSizes, moved);
			if (!seen[other]) {
				seen[other] = true;
				kept[other] = rows[r];
			} else if (kept[other] != rows[r] && (kept[other] == null || rows[r] == null || kept[other] == UNSOURCED
					|| rows[r] == UNSOURCED || !kept[other].similar(rows[r]))) {
				differs |= kept[other] != UNSOURCED || rows[r] != null;
				kept[other] = UNSOURCED;
			}
		}
		if (differs) {
			lost.run();
		}
		int[] sizes = new int[parents.length];
		for (int i = 0; i < sizes.length; i++) {
			sizes[i] = parents[i].getStatesSize();
		}
		JSONObject[] after = new JSONObject[now.getRowCount()];
		boolean any = table != null;
		for (int r = 0; r < after.length; r++) {
			after[r] = kept[withoutStatesOf(r, sizes, moved)];
			any |= after[r] != null && after[r] != UNSOURCED;
		}
		return any ? new Provenance(now, table, after) : null;
	}

	/** The row's index if the table had only the parents that aren't in {@code moved}; the last parent varies fastest. */
	private int withoutStatesOf(int row, int[] sizes, Collection<Node> moved) {
		int index = 0;
		int stride = 1;
		for (int i = parents.length - 1; i >= 0; i--) {
			if (!moved.contains(parents[i])) {
				index += row % sizes[i] * stride;
				stride *= sizes[i];
			}
			row /= sizes[i];
		}
		return index;
	}

	/** The table's entry (a copy), or null. */
	JSONObject table() {
		return table == null ? null : copy(table);
	}

	/** True if row {@code r} has its own entry or is marked as having no source. */
	boolean hasOwn(int r) {
		return rows[r] != null;
	}

	/** The row's own entry (a copy); null if it has none or is marked as having no source. */
	JSONObject own(int r) {
		return rows[r] == null || rows[r] == UNSOURCED ? null : copy(rows[r]);
	}

	/** The entry that applies to row {@code r} (a copy): its own, else the table's; null if none. */
	JSONObject effective(int r) {
		if (rows[r] == UNSOURCED) {
			return null;
		}
		return rows[r] != null ? copy(rows[r]) : table();
	}

	/** The source of row {@code r}, or null if it has none. */
	String sourceOf(int r) {
		JSONObject entry = rows[r] == null ? table : rows[r] == UNSOURCED ? null : rows[r];
		return entry == null ? null : entry.optString("source", null);
	}

	/**
	 * How many rows have each source, for describe_network: {@code {"data": 3, "llm": 1}}, with
	 * {@code "none"} for rows without a source.
	 */
	JSONObject summary() {
		Map<String, Integer> count = new LinkedHashMap<String, Integer>();
		for (int r = 0; r < rows.length; r++) {
			String source = sourceOf(r);
			String key = source == null ? "none" : source;
			Integer before = count.get(key);
			count.put(key, before == null ? 1 : before + 1);
		}
		JSONObject ret = new JSONObject();
		for (Map.Entry<String, Integer> entry : count.entrySet()) {
			ret.put(entry.getKey(), entry.getValue().intValue());
		}
		return ret;
	}

	// ------------------------------------------------------------------------------------
	// reading entries from arguments

	/**
	 * Reads an entry from arguments, on top of {@code base} (the table's entry, for a row).
	 *
	 * @param where     for messages: "set_cpt" or "rows[2]"
	 * @param source    the {@code source} given, or null
	 * @param reference the {@code reference} given, or null
	 * @param range     the {@code range} given, or null
	 * @param base      the entry the given fields override; null for none
	 * @param layout    the table, to check the range's shape
	 * @return the entry; {@code base} itself if nothing was given; null if neither
	 * @throws ActionException {@link ActionException#INVALID_ARGUMENTS} for an unknown source,
	 *                         a reference or range without any source, or a malformed range
	 */
	static JSONObject entry(String where, Object source, Object reference, Object range, JSONObject base,
			CptLayout layout) throws ActionException {
		source = source == JSONObject.NULL ? null : source;
		reference = reference == JSONObject.NULL ? null : reference;
		range = range == JSONObject.NULL ? null : range;
		if (source == null && reference == null && range == null) {
			return base;
		}
		JSONObject ret = base == null ? new JSONObject() : copy(base);
		if (source != null) {
			if (!(source instanceof String) || !SOURCES.contains(source)) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						where + ": 'source' must be one of " + SOURCES + ", not " + source,
						"Use data for counts or rates from the user's data, literature for published research, "
								+ "llm for your own judgement and user for numbers the user gave.");
			}
			ret.put("source", source);
		}
		if (reference != null) {
			String text = String.valueOf(reference);
			if (text.length() > MAX_REFERENCE_LENGTH) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS,
						where + ": 'reference' has " + text.length() + " characters; the limit is " + MAX_REFERENCE_LENGTH,
						"Give the query, the citation or the URL, not the whole text.");
			}
			ret.put("reference", text);
		}
		if (range != null) {
			ret.put("range", checkRangeShape(where, range, layout));
		}
		if (!ret.has("source")) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					where + ": 'reference' and 'range' need a 'source'",
					"Add source: data, literature, llm or user.");
		}
		return ret;
	}

	/** Checks a range is [low, high] or one [low, high] per state, with 0 <= low <= high <= 1. */
	private static JSONArray checkRangeShape(String where, Object range, CptLayout layout) throws ActionException {
		String hint = "Give [low, high] for the probability of " + layout.getNode().getName() + "="
				+ layout.getNode().getStateAt(0) + ", or one [low, high] per state in this order: "
				+ NetworkSession.states(layout.getNode()) + ".";
		if (!(range instanceof JSONArray)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, where + ": 'range' must be a list", hint);
		}
		JSONArray list = (JSONArray) range;
		if (list.length() > 0 && list.get(0) instanceof JSONArray) {
			if (list.length() != layout.getStateCount()) {
				throw new ActionException(ActionException.INVALID_ARGUMENTS, where + ": 'range' has "
						+ list.length() + " pairs; " + layout.getNode().getName() + " has " + layout.getStateCount()
						+ " states", hint);
			}
			JSONArray ret = new JSONArray();
			for (int s = 0; s < list.length(); s++) {
				ret.put(pair(where + ".range[" + s + "]", list.get(s), hint));
			}
			return ret;
		}
		return pair(where + ".range", list, hint);
	}

	/** One [low, high] pair. */
	private static JSONArray pair(String where, Object value, String hint) throws ActionException {
		if (!(value instanceof JSONArray) || ((JSONArray) value).length() != 2) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " must be [low, high]", hint);
		}
		JSONArray pair = (JSONArray) value;
		double low = Args.number(pair.get(0), where + "[0]");
		double high = Args.number(pair.get(1), where + "[1]");
		if (!(low >= 0 && low <= high && high <= 1)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS,
					where + " is [" + low + ", " + high + "]; it needs 0 <= low <= high <= 1", hint);
		}
		return new JSONArray().put(low).put(high);
	}

	/**
	 * Checks that the numbers of a row lie inside the entry's range, if it has one.
	 *
	 * @throws ActionException {@link ActionException#INVALID_TABLE} if one is outside
	 */
	static void checkInRange(JSONObject entry, CptLayout layout, int row, double[] values) throws ActionException {
		JSONArray range = entry == null ? null : entry.optJSONArray("range");
		if (range == null) {
			return;
		}
		boolean perState = range.length() > 0 && range.get(0) instanceof JSONArray;
		int checked = perState ? values.length : 1;
		for (int s = 0; s < checked; s++) {
			JSONArray pair = perState ? range.getJSONArray(s) : range;
			double low = pair.getDouble(0);
			double high = pair.getDouble(1);
			if (values[s] < low - RANGE_TOLERANCE || values[s] > high + RANGE_TOLERANCE) {
				throw new ActionException(ActionException.INVALID_TABLE,
						"the probability of " + layout.getNode().getName() + "=" + layout.getNode().getStateAt(s)
								+ " in " + layout.describeRow(row) + " is " + NetworkSession.round(values[s])
								+ ", outside its range [" + low + ", " + high + "]",
						"A range is the interval the number is believed to lie in, so it must contain the "
								+ "number. Fix the number or the range.");
			}
		}
	}

	// ------------------------------------------------------------------------------------
	// the side file

	/** The largest side file open_network reads, in bytes, a guard like the network size limit. */
	static final long MAX_SIDE_FILE_BYTES = 8L * 1024 * 1024;
	/** A saved row whose numbers differ from the table's by more than this has changed since. */
	static final double DRIFT_TOLERANCE = 1e-4;

	/** The side file of a network file: {@code <file>.provenance.json}. */
	static File sideFile(File networkFile) {
		return LearnedFromFileIO.sideFile(networkFile);
	}

	/**
	 * The side file of {@code networkFile}, checked like the network file itself: it must be
	 * inside the session's allowed folders ({@link FileAccess#resolve}, which resolves links),
	 * and it must not be a symbolic link at all. Otherwise a link planted next to a network
	 * (by an archive or a cloned repository) would make save_network overwrite, or
	 * open_network read, a file outside the folders (review of #735).
	 *
	 * @param mustExist as in {@link FileAccess#resolve}
	 * @throws ActionException {@link ActionException#PATH_NOT_ALLOWED} for a link or a path
	 *                         outside the folders
	 */
	static File checkedSideFile(NetworkSession session, File networkFile, boolean mustExist) throws ActionException {
		File side = sideFile(networkFile);
		if (Files.isSymbolicLink(side.toPath())) {
			throw new ActionException(ActionException.PATH_NOT_ALLOWED,
					side.getName() + " is a symbolic link; provenance is only kept in a regular file",
					"Remove the link, or save the network under another name.");
		}
		return session.getFileAccess().resolve(side.getPath(), mustExist);
	}

	/** What {@link #write} did. */
	static final class Saved {
		/** The side file written; null if none was (no table has provenance). */
		final File file;
		/**
		 * Nodes whose provenance was not saved because it no longer fits their table (an arc or
		 * a state was added or removed since it was recorded).
		 */
		final List<String> notSaved;

		Saved(File file, List<String> notSaved) {
			this.file = file;
			this.notSaved = notSaved;
		}
	}

	/**
	 * Writes the provenance of the session's network next to {@code networkFile}, with each
	 * table's numbers, so open_network can tell rows changed since by another program. If no
	 * table has provenance, removes a side file left from an earlier save instead, because it
	 * would describe numbers that may have changed. The side file is checked with
	 * {@link #checkedSideFile} and written without following links.
	 *
	 * @return the file written, if any, and the nodes whose provenance was left out
	 * @throws IOException     if it cannot be written or the stale one removed
	 * @throws ActionException if the side file is a link or outside the allowed folders
	 */
	static Saved write(NetworkSession session, File networkFile) throws IOException, ActionException {
		ProbabilisticNetwork net = session.getNetwork();
		JSONObject nodes = new JSONObject();
		List<String> notSaved = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			CptLayout layout = layoutOrNull(node);
			Provenance provenance = layout == null ? null : session.provenance(layout);
			if (provenance == null) {
				if (layout != null && session.getProvenance(node) != null) {
					notSaved.add(node.getName());
				}
				continue;
			}
			JSONObject entry = new JSONObject();
			entry.put("provenance", provenance.table == null ? JSONObject.NULL : provenance.table());
			JSONArray rows = new JSONArray();
			JSONArray probabilities = new JSONArray();
			for (int r = 0; r < layout.getRowCount(); r++) {
				if (provenance.hasOwn(r)) {
					JSONObject own = provenance.own(r);
					rows.put(new JSONObject().put("given", layout.configuration(r))
							.put("provenance", own == null ? JSONObject.NULL : own));
				}
				JSONArray values = new JSONArray();
				for (int s = 0; s < layout.getStateCount(); s++) {
					values.put(NetworkSession.decimal(layout.get(r, s)));
				}
				probabilities.put(values);
			}
			entry.put("rows", rows);
			entry.put("probabilities", probabilities);
			nodes.put(node.getName(), entry);
		}
		File side = checkedSideFile(session, networkFile, false);
		// the file format cannot say which tables nobody has filled in: the side file does, so the
		// network does not come back as "every table is set" (#1522)
		List<String> defaults = session.nodesWithDefaultTables();
		if (nodes.length() == 0 && defaults.isEmpty()) {
			Files.deleteIfExists(side.toPath());
			return new Saved(null, notSaved);
		}
		JSONObject doc = new JSONObject().put("format", FORMAT).put("version", VERSION).put("network", net.getName())
				.put("nodes", nodes);
		if (!defaults.isEmpty()) {
			doc.put(DEFAULT_TABLES, new JSONArray(defaults));
		}
		Files.write(side.toPath(), (doc.toString(2) + "\n").getBytes(StandardCharsets.UTF_8),
				StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE,
				LinkOption.NOFOLLOW_LINKS);
		return new Saved(side, notSaved);
	}

	/** True if {@code networkFile} has a side file: a regular file, not a link. */
	static boolean hasSideFile(File networkFile) {
		return Files.isRegularFile(sideFile(networkFile).toPath(), LinkOption.NOFOLLOW_LINKS);
	}

	/**
	 * Reads the side file of {@code networkFile}, if there is one, into the session's network.
	 * Nothing in it stops the network from opening: a side file that is a link, outside the
	 * allowed folders or larger than {@link #MAX_SIDE_FILE_BYTES} is not read, and parts that do
	 * not fit (an unknown node, a row naming states the node's parents do not have, a malformed
	 * entry, rows whose numbers changed since the save) are skipped. Each is reported.
	 *
	 * @return the problems found, one sentence each; empty if none or if there is no side file
	 */
	static List<String> read(NetworkSession session, File networkFile) {
		List<String> warnings = new ArrayList<String>();
		File side = sideFile(networkFile);
		if (!Files.exists(side.toPath(), LinkOption.NOFOLLOW_LINKS)) {
			return warnings;
		}
		File checked;
		try {
			checked = checkedSideFile(session, networkFile, true);
		} catch (ActionException e) {
			warnings.add("did not read " + side.getName() + ": " + e.getMessage());
			return warnings;
		}
		JSONObject doc;
		try {
			if (!Files.isRegularFile(checked.toPath(), LinkOption.NOFOLLOW_LINKS)) {
				warnings.add("did not read " + side.getName() + ": it is not a regular file");
				return warnings;
			}
			long size = Files.size(checked.toPath());
			if (size > MAX_SIDE_FILE_BYTES) {
				warnings.add("did not read " + side.getName() + ": it has " + size + " bytes; the limit is "
						+ MAX_SIDE_FILE_BYTES);
				return warnings;
			}
			doc = new JSONObject(new String(Files.readAllBytes(checked.toPath()), StandardCharsets.UTF_8));
		} catch (IOException e) {
			warnings.add("could not read " + side.getName() + ": " + NetworkSession.describe(e));
			return warnings;
		} catch (JSONException e) {
			warnings.add(side.getName() + " is not valid JSON: " + NetworkSession.describe(e));
			return warnings;
		}
		if (!FORMAT.equals(doc.optString("format")) || doc.optInt("version", -1) > VERSION) {
			warnings.add(side.getName() + " is not a provenance file this version of UnBBayes reads");
			return warnings;
		}
		readDefaultTables(session, doc.optJSONArray(DEFAULT_TABLES));
		JSONObject nodes = doc.optJSONObject("nodes");
		if (nodes == null) {
			return warnings;
		}
		for (Iterator<String> names = nodes.keys(); names.hasNext();) {
			String name = names.next();
			try {
				readNode(session, name, nodes.getJSONObject(name), warnings);
			} catch (ActionException e) {
				warnings.add("provenance of " + name + " skipped: " + e.getMessage());
			} catch (JSONException e) {
				warnings.add("provenance of " + name + " skipped: " + NetworkSession.describe(e));
			}
		}
		return warnings;
	}

	/**
	 * Marks the tables the side file lists as still at their defaults (#1522), but only where the
	 * table in the network still looks like one: a name that is not in the network, or a table
	 * that was edited since the save, is skipped quietly (the side file may be older than the file).
	 */
	private static void readDefaultTables(NetworkSession session, JSONArray listed) {
		for (int i = 0; listed != null && i < listed.length(); i++) {
			Node node = session.getNetwork().getNode(listed.optString(i));
			CptLayout layout = node == null ? null : layoutOrNullForTable(node);
			if (layout != null && layout.looksLikeDefault()) {
				session.markDefaultTable(node);
			}
		}
	}

	/** The layout of a chance or utility node's table; null for any other node. */
	private static CptLayout layoutOrNullForTable(Node node) {
		try {
			return new CptLayout(node);
		} catch (ActionException e) {
			return null;
		}
	}

	/** Reads one node's entry of the side file. */
	private static void readNode(NetworkSession session, String name, JSONObject entry, List<String> warnings)
			throws ActionException {
		Node node = session.getNetwork().getNode(name);
		CptLayout layout = node == null ? null : layoutOrNull(node);
		if (layout == null) {
			warnings.add("provenance of " + name + " skipped: the network has no chance node named " + name);
			return;
		}
		JSONArray saved = entry.optJSONArray("probabilities");
		if (saved != null && saved.length() != layout.getRowCount()) {
			warnings.add("provenance of " + name + " skipped: it was saved for a table of " + saved.length()
					+ " rows; the table now has " + layout.getRowCount());
			return;
		}
		JSONObject table = stored(name, entry.opt("provenance"), null, layout);
		JSONObject[] rows = new JSONObject[layout.getRowCount()];
		JSONArray listed = entry.optJSONArray("rows");
		for (int i = 0; listed != null && i < listed.length(); i++) {
			JSONObject row = listed.getJSONObject(i);
			Map<String, String> given = new HashMap<String, String>();
			JSONObject configuration = row.optJSONObject("given");
			if (configuration != null) {
				for (Iterator<String> keys = configuration.keys(); keys.hasNext();) {
					String parent = keys.next();
					given.put(parent, String.valueOf(configuration.get(parent)));
				}
			}
			int index;
			try {
				index = layout.rowOf(given);
			} catch (ActionException e) {
				warnings.add("provenance of " + name + ", row " + i + " skipped: " + e.getMessage());
				continue;
			}
			Object value = row.opt("provenance");
			rows[index] = value == null || value == JSONObject.NULL ? UNSOURCED
					: stored(name + ".rows[" + i + "]", value, null, layout);
		}
		// rows another program changed since the save: a wrong record is worse than none
		List<String> changed = new ArrayList<String>();
		for (int r = 0; saved != null && r < rows.length; r++) {
			if (drifted(layout, r, saved.optJSONArray(r))) {
				rows[r] = UNSOURCED;
				changed.add(layout.describeRow(r));
			}
		}
		if (!changed.isEmpty()) {
			warnings.add("provenance of " + name + ": " + changed.size() + " of " + rows.length + " row"
					+ (rows.length == 1 ? "" : "s") + " changed since it was saved, so their source was dropped ("
					+ String.join("; ", changed) + ")");
		}
		Provenance read = new Provenance(layout, table, rows);
		boolean any = false;
		for (int r = 0; r < rows.length; r++) {
			any |= read.sourceOf(r) != null;
		}
		if (any) {
			session.putProvenance(node, read);
		}
	}

	/** True if row {@code r} of the table differs from the numbers saved with its provenance. */
	private static boolean drifted(CptLayout layout, int r, JSONArray saved) {
		if (saved == null || saved.length() != layout.getStateCount()) {
			return true;
		}
		for (int s = 0; s < layout.getStateCount(); s++) {
			double value = saved.optDouble(s, Double.NaN);
			if (!(Math.abs(value - layout.get(r, s)) <= DRIFT_TOLERANCE)) {
				return true;
			}
		}
		return false;
	}

	/** An entry as stored in the side file, checked like arguments; counts are kept as they are. */
	private static JSONObject stored(String where, Object value, JSONObject base, CptLayout layout)
			throws ActionException {
		if (value == null || value == JSONObject.NULL) {
			return null;
		}
		if (!(value instanceof JSONObject)) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " must be an object");
		}
		JSONObject json = (JSONObject) value;
		JSONObject ret = entry(where, json.opt("source"), json.opt("reference"), json.opt("range"), base, layout);
		if (ret == null) {
			throw new ActionException(ActionException.INVALID_ARGUMENTS, where + " has no source");
		}
		for (String key : new String[] { "counts", "total", "priorWeight", "priorSource" }) {
			if (json.has(key)) {
				ret.put(key, json.get(key));
			}
		}
		return ret;
	}

	/** The layout of a chance node's table; null for any other node. */
	static CptLayout layoutOrNull(Node node) {
		if (!"chance".equals(NetworkSession.typeOf(node))) {
			return null;
		}
		try {
			return new CptLayout(node);
		} catch (ActionException e) {
			return null;
		}
	}

	/** A shallow copy, so callers cannot change an immutable instance. */
	private static JSONObject copy(JSONObject json) {
		return new JSONObject(json.toString());
	}

	// ------------------------------------------------------------------------------------
	// undo

	/**
	 * Swaps a node's provenance on undo and redo. Recorded together with the edit of the table
	 * itself, as one undo step ({@link TableActions}).
	 */
	static final class Edit extends AbstractUndoableEdit {

		private static final long serialVersionUID = 1L;

		private final transient NetworkSession session;
		private final transient Node node;
		private final transient Provenance before;
		private final transient Provenance after;
		private final String name;

		/**
		 * @param session where the provenance is kept
		 * @param node    the node whose provenance changed
		 * @param before  its provenance before; null for none
		 * @param after   its provenance after; null for none
		 * @param name    the presentation name, e.g. "Edit Table"
		 */
		Edit(NetworkSession session, Node node, Provenance before, Provenance after, String name) {
			this.session = session;
			this.node = node;
			this.before = before;
			this.after = after;
			this.name = name;
		}

		@Override
		public void undo() throws CannotUndoException {
			super.undo();
			session.putProvenance(node, before);
		}

		@Override
		public void redo() throws CannotRedoException {
			super.redo();
			session.putProvenance(node, after);
		}

		@Override
		public String getPresentationName() {
			return name;
		}
	}
}
