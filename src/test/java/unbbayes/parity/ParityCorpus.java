package unbbayes.parity;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.CanonicalJson;
import unbbayes.actions.NetworkSession;

/**
 * The shared parity corpus (issue #1321): networks, evidence and expected beliefs in
 * {@code testdata/parity/}, which the Java engine (here), the REST API and the Python package
 * (#1355) all run and must agree on. The format is described in
 * {@code testdata/parity/README.md}; this class reads it, runs a case through the same actions
 * the REST API and the MCP server call ({@code open_network}, {@code set_evidence},
 * {@code query}, {@code expected_utilities}), and compares the result with the case's
 * {@code expected} block.
 * <p>
 * Mathematically, with tolerance {@code t} from the case (default {@value #DEFAULT_TOLERANCE}),
 * an actual number {@code a} matches the expected number {@code e} when
 * {@code |a - e| <= t * max(1, |e|)}: absolute for probabilities (which lie in [0, 1]) and
 * relative for large expected utilities.
 * <p>
 * Locations: the corpus folder is the system property {@code parity.dir} (the POM sets it to
 * {@code ${project.basedir}/testdata/parity}) or the environment variable
 * {@code UNBBAYES_PARITY_DIR}; case paths are relative to the repository root,
 * the property {@code parity.root} (the POM's {@code ${project.basedir}}). Both default to the
 * working directory, which is the repository root when Maven runs the core module.
 */
public final class ParityCorpus {

	/** The corpus format this runner reads; a case with another {@code format} is refused. */
	public static final int FORMAT = 1;

	/** The tolerance of a case that gives none. */
	public static final double DEFAULT_TOLERANCE = 1e-9;

	/** Where the {@code expected} numbers came from (README, "source"). */
	public static final Set<String> SOURCES = new HashSet<String>(Arrays.asList("engine", "hand"));

	/** The only top-level keys a case may have, so that a misspelt key is an error, not ignored. */
	private static final Set<String> KEYS = new HashSet<String>(Arrays.asList("format", "id", "description",
			"network", "evidence", "tolerance", "source", "checked", "expected"));

	/** The only keys of the {@code expected} block. */
	private static final Set<String> EXPECTED_KEYS = new HashSet<String>(
			Arrays.asList("beliefs", "probabilityOfEvidence", "expectedUtilities"));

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
	 * Reads and checks one case file.
	 *
	 * @see #read(File, boolean)
	 * @throws IllegalArgumentException naming the file and the problem when the case does not
	 *                                  follow the format
	 */
	public static JSONObject read(File file) throws IOException {
		return read(file, true);
	}

	/**
	 * Reads and checks one case file.
	 *
	 * @param needExpected false only when regenerating: a new engine case may then start with
	 *                     {@code "expected": {}} and the runner fills it in
	 * @throws IllegalArgumentException naming the file and the problem when the case does not
	 *                                  follow the format
	 */
	public static JSONObject read(File file, boolean needExpected) throws IOException {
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
		require(!spec.has("evidence") || spec.get("evidence") instanceof JSONObject, where + "\"evidence\" must be an object");
		require(tolerance(spec) > 0, where + "\"tolerance\" must be a positive number");
		require(SOURCES.contains(spec.optString("source")), where + "\"source\" must be one of " + SOURCES);
		JSONObject expected = spec.optJSONObject("expected");
		require(expected != null, where + "\"expected\" is required");
		for (String key : expected.keySet()) {
			require(EXPECTED_KEYS.contains(key), where + "unknown key \"expected." + key + "\"");
		}
		JSONObject beliefs = expected.optJSONObject("beliefs");
		require(!needExpected || beliefs != null && beliefs.length() > 0, where + "\"expected.beliefs\" needs at least one node");
		return spec;
	}

	/** The case's tolerance, or {@link #DEFAULT_TOLERANCE}. */
	public static double tolerance(JSONObject spec) {
		return spec.optDouble("tolerance", DEFAULT_TOLERANCE);
	}

	/**
	 * Runs a case on the engine through the actions layer and returns what it computed, in the
	 * shape of the {@code expected} block: {@code beliefs} for every chance node,
	 * {@code probabilityOfEvidence}, and {@code expectedUtilities} when the network has decisions.
	 */
	public static JSONObject run(JSONObject spec) {
		ActionRegistry registry = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		String path = new File(root(), spec.getString("network")).getPath();
		data(registry.run(session, "open_network", new JSONObject().put("path", path)));
		JSONObject evidence = spec.optJSONObject("evidence");
		if (evidence != null && evidence.length() > 0) {
			data(registry.run(session, "set_evidence", new JSONObject().put("evidence", evidence)));
		}
		JSONObject query = data(registry.run(session, "query", new JSONObject()));
		JSONObject beliefs = new JSONObject();
		JSONArray posteriors = query.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			beliefs.put(posterior.getString("node"),
					byName(posterior.getJSONArray("states"), posterior.getJSONArray("probabilities")));
		}
		JSONObject actual = new JSONObject().put("beliefs", beliefs)
				.put("probabilityOfEvidence", query.getDouble("probabilityOfEvidence"));
		// only influence diagrams have expected utilities; the action fails on a plain network
		ActionResult eu = registry.run(session, "expected_utilities", new JSONObject());
		if (eu.isOk()) {
			JSONObject utilities = new JSONObject();
			JSONArray decisions = eu.getData().getJSONArray("decisions");
			for (int i = 0; i < decisions.length(); i++) {
				JSONObject decision = decisions.getJSONObject(i);
				utilities.put(decision.getString("node"),
						byName(decision.getJSONArray("options"), decision.getJSONArray("expectedUtilities")));
			}
			if (utilities.length() > 0) {
				actual.put("expectedUtilities", utilities);
			}
		}
		return actual;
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
	 * The case with its {@code expected} block replaced by {@code actual}, as a file's text: used
	 * by {@code -Dparity.regenerate=true} for {@code "source": "engine"} cases.
	 */
	public static String withExpected(JSONObject spec, JSONObject actual) {
		JSONObject copy = new JSONObject(spec.toString());
		copy.put("expected", actual);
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

	/** {state: value} from parallel arrays of state names and values. */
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
