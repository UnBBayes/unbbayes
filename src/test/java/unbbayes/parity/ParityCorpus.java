package unbbayes.parity;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.CanonicalJson;
import unbbayes.actions.NetworkSession;

/**
 * The shared parity corpus (issue #1321, REST v1 ADR #1329 §6): networks, steps and expected
 * results in {@code testdata/parity/}, which the Java engine (here), the REST API and the Python
 * package (#1355) all run and must agree on. The format is described in
 * {@code testdata/parity/README.md}.
 * <p>
 * A case opens its network, runs its {@code ops} as one {@code batch} call (the body of REST v1's
 * batch call and of MCP's {@code batch} tool), then runs each {@code expect} entry's action and
 * compares the result with the entry's recorded numbers. Everything goes through the actions
 * layer in process ({@link ActionRegistry#standard()}), the code under REST and MCP, so a
 * REST-layer bug can't be recorded as truth.
 * <p>
 * Mathematically, with tolerance {@code t} from the entry (default {@value #DEFAULT_TOLERANCE}),
 * an actual number {@code a} matches the expected number {@code e} when
 * {@code |a - e| <= t * max(1, |e|)}: absolute for probabilities (which lie in [0, 1]) and
 * relative for large expected utilities.
 * <p>
 * Locations: the corpus folder is the system property {@code parity.dir} (the POM sets it to
 * {@code ${project.basedir}/testdata/parity}) or the environment variable
 * {@code UNBBAYES_PARITY_DIR}; case paths are relative to the repository root, the property
 * {@code parity.root} (the POM's {@code ${project.basedir}}). Both default to the working
 * directory, which is the repository root when Maven runs the core module.
 */
public final class ParityCorpus {

	/** The corpus format this runner reads; a case with another {@code format} is refused. */
	public static final int FORMAT = 1;

	/** The tolerance of an {@code expect} entry that gives none. */
	public static final double DEFAULT_TOLERANCE = 1e-9;

	/** Where the recorded numbers came from (README, "source"). */
	public static final Set<String> SOURCES = new HashSet<String>(Arrays.asList("engine", "hand"));

	/** The only top-level keys a case may have, so that a misspelt key is an error, not ignored. */
	static final Set<String> KEYS = new HashSet<String>(Arrays.asList("format", "id", "description", "network",
			"ops", "expect", "source", "checked"));

	/** The keys of an {@code ops} step: exactly a batch call's entry. */
	static final Set<String> OP_KEYS = new HashSet<String>(Arrays.asList("action", "args"));

	/**
	 * Actions an {@code ops} step may not use: {@code ops} change the session only (README).
	 * {@code save_network} writes a file; {@code open_network}, {@code new_network} and
	 * {@code create_network} replace the network the case opened; {@code undo} and {@code redo}
	 * step outside the batch (the batch call refuses them, and open and new, anyway); {@code batch} does not nest ({@code ops} is already one batch). Every other
	 * action is in {@link #SESSION_ONLY}, so a new action must be classified before a case can use
	 * it (checked by {@code ParityCorpusFormatTest}).
	 */
	static final Set<String> REFUSED_OPS = new HashSet<String>(
			Arrays.asList("save_network", "open_network", "new_network", "create_network", "undo", "redo", "batch"));

	/**
	 * The registered actions known to change only the in-memory session, never a file: the ones
	 * an {@code ops} step may use.
	 */
	static final Set<String> SESSION_ONLY = new HashSet<String>(Arrays.asList("add_edge", "add_node", "bounds",
			"check_network", "clear_evidence", "compile", "d_separated", "describe_network",
			"evaluate", "evidence_impact", "expected_utilities", "get_cpt", "junction_tree", "layout_network", "move_node", "query",
			"query_scenarios", "remove_edge", "remove_node", "rename_network", "rename_node", "set_cpt",
			"set_cpt_from_counts", "set_cpt_noisy_or", "set_distribution", "set_evidence", "set_explanation", "set_hierarchy",
			"set_node_color", "set_states", "suggest_cpt"));

	/** The keys every {@code expect} entry may have besides its results. */
	static final Set<String> EXPECT_KEYS = new HashSet<String>(Arrays.asList("action", "args", "tolerance"));

	/**
	 * The actions an {@code expect} entry may check in format 1, each with the result keys it
	 * records; the first key is the one an entry must have.
	 */
	static final Map<String, List<String>> RESULTS = new LinkedHashMap<String, List<String>>();
	static {
		RESULTS.put("expected_utilities", Arrays.asList("expectedUtilities"));
		RESULTS.put("query", Arrays.asList("beliefs", "probabilityOfEvidence"));
	}

	private ParityCorpus() {
	}

	/**
	 * The corpus folder: the system property {@code parity.dir}, else the environment variable
	 * {@code UNBBAYES_PARITY_DIR} (the override the REST and Python runners also read), else
	 * {@code testdata/parity} under the working directory.
	 */
	public static File directory() {
		String dir = System.getProperty("parity.dir");
		if (dir == null || dir.isEmpty()) {
			dir = System.getenv("UNBBAYES_PARITY_DIR");
		}
		return new File(dir == null || dir.isEmpty() ? "testdata/parity" : dir).getAbsoluteFile();
	}

	/** The folder that case paths are relative to: {@code parity.root}, else the working directory. */
	public static File root() {
		return new File(System.getProperty("parity.root", System.getProperty("user.dir"))).getAbsoluteFile();
	}

	/**
	 * Every case file, {@code cases/*.json}, sorted by name so runs are repeatable.
	 *
	 * @throws IllegalStateException if the folder is missing, so a wrong path fails loudly
	 *                               instead of running no cases
	 */
	public static List<File> caseFiles() {
		File cases = new File(directory(), "cases");
		File[] files = cases.listFiles((dir, name) -> name.endsWith(".json"));
		if (files == null) {
			throw new IllegalStateException("no parity corpus at " + cases + " (set -Dparity.dir)");
		}
		List<File> ret = new ArrayList<File>(Arrays.asList(files));
		Collections.sort(ret);
		return ret;
	}

	/**
	 * Reads and checks one case file, recorded numbers included.
	 *
	 * @throws IllegalArgumentException naming the file and the problem when the case does not
	 *                                  follow the format
	 * @see #read(File, boolean)
	 */
	public static JSONObject read(File file) throws IOException {
		return read(file, true);
	}

	/**
	 * Reads and checks one case file.
	 *
	 * @param needResults false only when regenerating: a new engine case may then list its
	 *                    {@code expect} entries with only {@code action} and {@code args}, and the
	 *                    runner records the numbers
	 * @throws IllegalArgumentException naming the file and the problem when the case does not
	 *                                  follow the format
	 */
	public static JSONObject read(File file, boolean needResults) throws IOException {
		JSONObject spec = new JSONObject(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8));
		String where = file.getName() + ": ";
		for (String key : spec.keySet()) {
			require(KEYS.contains(key), where + "unknown key \"" + key + "\"");
		}
		require(spec.optInt("format", -1) == FORMAT, where + "\"format\" must be " + FORMAT);
		String id = file.getName().substring(0, file.getName().length() - ".json".length());
		require(id.equals(spec.optString("id")), where + "\"id\" must be the file name, " + id);
		require(spec.optString("network").length() > 0, where + "\"network\" is required");
		require(new File(root(), spec.getString("network")).isFile(),
				where + "no network file " + spec.getString("network") + " under " + root());
		require(SOURCES.contains(spec.optString("source")), where + "\"source\" must be one of " + SOURCES);
		if (spec.has("ops")) {
			require(spec.get("ops") instanceof JSONArray, where + "\"ops\" must be an array of {action, args}");
			JSONArray ops = spec.getJSONArray("ops");
			for (int i = 0; i < ops.length(); i++) {
				String at = where + "ops[" + i + "]: ";
				require(ops.get(i) instanceof JSONObject, at + "a step is an object {action, args}");
				JSONObject op = ops.getJSONObject(i);
				for (String key : op.keySet()) {
					require(OP_KEYS.contains(key), at + "unknown key \"" + key + "\"");
				}
				require(op.optString("action").length() > 0, at + "\"action\" is required");
				require(!REFUSED_OPS.contains(op.getString("action")),
						at + op.getString("action") + " is not allowed: ops change the session only");
				require(SESSION_ONLY.contains(op.getString("action")), at + "unknown action " + op.getString("action"));
				require(!op.has("args") || op.get("args") instanceof JSONObject, at + "\"args\" must be an object");
			}
		}
		require(spec.has("expect"), where + "\"expect\" is required");
		Object expect = spec.get("expect");
		require(expect instanceof JSONObject || expect instanceof JSONArray && ((JSONArray) expect).length() > 0,
				where + "\"expect\" must be an entry or a non-empty array of entries");
		if (expect instanceof JSONArray) {
			for (int i = 0; i < ((JSONArray) expect).length(); i++) {
				require(((JSONArray) expect).get(i) instanceof JSONObject, where + "expect[" + i + "] must be an object");
			}
		}
		List<JSONObject> entries = expects(spec);
		for (int i = 0; i < entries.size(); i++) {
			JSONObject entry = entries.get(i);
			String at = where + "expect" + (expect instanceof JSONArray ? "[" + i + "]" : "") + ": ";
			List<String> results = RESULTS.get(entry.optString("action"));
			require(results != null, at + "\"action\" must be one of " + RESULTS.keySet());
			for (String key : entry.keySet()) {
				require(EXPECT_KEYS.contains(key) || results.contains(key),
						at + "unknown key \"" + key + "\" for " + entry.getString("action"));
			}
			require(!entry.has("args") || entry.get("args") instanceof JSONObject, at + "\"args\" must be an object");
			require(tolerance(entry) > 0, at + "\"tolerance\" must be a positive number");
			JSONObject main = entry.optJSONObject(results.get(0));
			require(!needResults || main != null && main.length() > 0,
					at + "\"" + results.get(0) + "\" needs at least one entry");
		}
		return spec;
	}

	/** The {@code expect} entries of a case: the one object, or each element of the array. */
	public static List<JSONObject> expects(JSONObject spec) {
		Object expect = spec.get("expect");
		List<JSONObject> ret = new ArrayList<JSONObject>();
		if (expect instanceof JSONArray) {
			JSONArray array = (JSONArray) expect;
			for (int i = 0; i < array.length(); i++) {
				ret.add(array.getJSONObject(i));
			}
		} else {
			ret.add((JSONObject) expect);
		}
		return ret;
	}

	/** An entry's tolerance, or {@link #DEFAULT_TOLERANCE}. */
	public static double tolerance(JSONObject entry) {
		return entry.optDouble("tolerance", DEFAULT_TOLERANCE);
	}

	/** An entry's recorded numbers: the entry without {@code action}, {@code args} and {@code tolerance}. */
	public static JSONObject recorded(JSONObject entry) {
		JSONObject ret = new JSONObject();
		for (String key : entry.keySet()) {
			if (!EXPECT_KEYS.contains(key)) {
				ret.put(key, entry.get(key));
			}
		}
		return ret;
	}

	/**
	 * Runs a case on the engine through the actions layer: opens the network, runs {@code ops} as
	 * one {@code batch}, then each {@code expect} entry's action.
	 *
	 * @return one result per {@code expect} entry, in order, in the entry's shape: for
	 *         {@code query} the {@code beliefs} of every target ({@code {node: {state: p}}}) and
	 *         {@code probabilityOfEvidence}; for {@code expected_utilities} the
	 *         {@code expectedUtilities} ({@code {decision: {option: eu}}})
	 */
	public static List<JSONObject> run(JSONObject spec) {
		ActionRegistry registry = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		String path = new File(root(), spec.getString("network")).getPath();
		data(registry.run(session, "open_network", new JSONObject().put("path", path)));
		JSONArray ops = spec.optJSONArray("ops");
		if (ops != null && ops.length() > 0) {
			data(registry.run(session, "batch", new JSONObject().put("actions", ops)));
		}
		List<JSONObject> ret = new ArrayList<JSONObject>();
		for (JSONObject entry : expects(spec)) {
			String action = entry.getString("action");
			JSONObject data = data(registry.run(session, action, entry.optJSONObject("args")));
			ret.add("query".equals(action) ? fromQuery(data) : fromExpectedUtilities(data));
		}
		return ret;
	}

	private static JSONObject fromQuery(JSONObject data) {
		JSONObject beliefs = new JSONObject();
		JSONArray posteriors = data.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			beliefs.put(posterior.getString("node"),
					byName(posterior.getJSONArray("states"), posterior.getJSONArray("probabilities")));
		}
		return new JSONObject().put("beliefs", beliefs).put("probabilityOfEvidence", data.getDouble("probabilityOfEvidence"));
	}

	private static JSONObject fromExpectedUtilities(JSONObject data) {
		JSONObject utilities = new JSONObject();
		JSONArray decisions = data.getJSONArray("decisions");
		for (int i = 0; i < decisions.length(); i++) {
			JSONObject decision = decisions.getJSONObject(i);
			utilities.put(decision.getString("node"),
					byName(decision.getJSONArray("options"), decision.getJSONArray("expectedUtilities")));
		}
		return new JSONObject().put("expectedUtilities", utilities);
	}

	/**
	 * Compares {@code actual} with {@code expected}, walking {@code expected}: every key it has must
	 * be in {@code actual}, and every number must match within {@code tolerance} (class comment).
	 * Keys only in {@code actual} are not checked, so a hand-made case may check a few nodes.
	 *
	 * @return one line per difference, empty when they agree
	 */
	public static List<String> compare(JSONObject expected, JSONObject actual, double tolerance) {
		List<String> problems = new ArrayList<String>();
		compare("", expected, actual, tolerance, problems);
		return problems;
	}

	private static void compare(String path, Object expected, Object actual, double tolerance, List<String> problems) {
		if (expected instanceof JSONObject) {
			if (!(actual instanceof JSONObject)) {
				problems.add(path + ": expected an object, got " + describe(actual));
				return;
			}
			JSONObject e = (JSONObject) expected;
			JSONObject a = (JSONObject) actual;
			List<String> keys = new ArrayList<String>(e.keySet());
			Collections.sort(keys); // report differences in a stable order
			for (String key : keys) {
				String child = path.isEmpty() ? key : path + "." + key;
				if (!a.has(key)) {
					problems.add(child + ": missing");
				} else {
					compare(child, e.get(key), a.get(key), tolerance, problems);
				}
			}
		} else if (expected instanceof Number) {
			if (!(actual instanceof Number)) {
				problems.add(path + ": expected a number, got " + describe(actual));
				return;
			}
			double e = ((Number) expected).doubleValue();
			double a = ((Number) actual).doubleValue();
			if (!(Math.abs(a - e) <= tolerance * Math.max(1.0, Math.abs(e)))) { // also catches NaN
				problems.add(path + ": expected " + CanonicalJson.of(e) + ", got " + CanonicalJson.of(a)
						+ " (difference " + Math.abs(a - e) + ", tolerance " + tolerance + ")");
			}
		} else if (!String.valueOf(expected).equals(String.valueOf(actual))) {
			problems.add(path + ": expected " + describe(expected) + ", got " + describe(actual));
		}
	}

	/**
	 * The case with each {@code expect} entry's numbers replaced by the matching result, as a
	 * file's text: used by {@code -Dparity.regenerate=true} for {@code "source": "engine"} cases.
	 * {@code action}, {@code args}, {@code tolerance} and the single-entry or array form are kept.
	 */
	public static String withResults(JSONObject spec, List<JSONObject> results) {
		JSONObject copy = new JSONObject(spec.toString());
		List<JSONObject> entries = expects(copy);
		for (int i = 0; i < entries.size(); i++) {
			JSONObject entry = entries.get(i);
			for (String key : new ArrayList<String>(entry.keySet())) {
				if (!EXPECT_KEYS.contains(key)) {
					entry.remove(key);
				}
			}
			for (String key : results.get(i).keySet()) {
				entry.put(key, results.get(i).get(key));
			}
		}
		return pretty(copy, "") + "\n";
	}

	/**
	 * Canonical JSON (keys sorted, numbers and strings as {@link CanonicalJson} writes them) with
	 * one key or element per line and a tab per level, so the files diff well and any parser,
	 * pytest's included, reads exactly the numbers the engine wrote.
	 */
	static String pretty(Object value, String indent) {
		String inner = indent + "\t";
		if (value instanceof JSONObject && ((JSONObject) value).length() > 0) {
			JSONObject object = (JSONObject) value;
			List<String> keys = new ArrayList<String>(object.keySet());
			Collections.sort(keys);
			StringBuilder out = new StringBuilder("{\n");
			for (int i = 0; i < keys.size(); i++) {
				out.append(inner).append(CanonicalJson.of(keys.get(i))).append(": ")
						.append(pretty(object.get(keys.get(i)), inner)).append(i + 1 < keys.size() ? ",\n" : "\n");
			}
			return out.append(indent).append('}').toString();
		}
		if (value instanceof JSONArray && ((JSONArray) value).length() > 0) {
			JSONArray array = (JSONArray) value;
			StringBuilder out = new StringBuilder("[\n");
			for (int i = 0; i < array.length(); i++) {
				out.append(inner).append(pretty(array.get(i), inner)).append(i + 1 < array.length() ? ",\n" : "\n");
			}
			return out.append(indent).append(']').toString();
		}
		return CanonicalJson.of(value);
	}

	/** {name: value} from parallel arrays of names and values. */
	private static JSONObject byName(JSONArray names, JSONArray values) {
		JSONObject ret = new JSONObject();
		for (int i = 0; i < names.length(); i++) {
			ret.put(names.getString(i), values.getDouble(i));
		}
		return ret;
	}

	/** The data of a successful action, or an error carrying the action's own message. */
	private static JSONObject data(ActionResult result) {
		if (!result.isOk()) {
			throw new IllegalStateException(result.toString());
		}
		return result.getData();
	}

	private static String describe(Object value) {
		return value instanceof JSONObject || value instanceof JSONArray ? value.getClass().getSimpleName()
				: CanonicalJson.of(value);
	}

	private static void require(boolean condition, String message) {
		if (!condition) {
			throw new IllegalArgumentException(message);
		}
	}
}
