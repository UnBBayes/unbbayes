package unbbayes.web.parity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * The parity corpus's REST runner (ADR #1315 section 6, decision 19, #1467): every case in
 * {@code testdata/parity/cases} runs through REST v1, as a client would, and must give the numbers the
 * Java recorder wrote from the core.
 * <ol>
 * <li>Import the case's network: {@code POST /api/v1/networks/import}.</li>
 * <li>Run its {@code ops} as one call: {@code POST /api/v1/networks/{id}/actions/batch}.</li>
 * <li>Run each {@code expect} entry's action with its {@code args}: {@code POST .../actions/{action}}.</li>
 * <li>Compare as testdata/parity/README.md says: every recorded key must be present, and every number
 * within {@code tolerance * max(1, |expected|)}.</li>
 * </ol>
 * It reads the files itself, as the Python runner will: the Java runner's helpers are core test code.
 * It refuses a format it does not know. The corpus folder is found as the README says: the system
 * property {@code parity.dir}, then {@code UNBBAYES_PARITY_DIR}, then {@code testdata/parity} at the
 * repository root.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.limits.create-per-minute=1000", "unbbayes.web.limits.networks=1000" })
class ParityCorpusRestTest {

	/** The default tolerance (README "An expect entry"). */
	static final double DEFAULT_TOLERANCE = 1e-9;

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	static File directory() {
		String set = System.getProperty("parity.dir");
		if (set == null || set.isBlank()) {
			set = System.getenv("UNBBAYES_PARITY_DIR");
		}
		return set == null || set.isBlank() ? new File(root(), "testdata/parity") : new File(set);
	}

	/** The repository root: web/server's grandparent. */
	static File root() {
		return new File("../..").getAbsoluteFile().toPath().normalize().toFile();
	}

	static List<File> cases() {
		File[] files = new File(directory(), "cases").listFiles((dir, name) -> name.endsWith(".json"));
		List<File> list = new ArrayList<>(files == null ? List.of() : Arrays.asList(files));
		list.sort(null);
		return list;
	}

	@Test
	void theCorpusIsThere() {
		assertTrue(cases().size() >= 7, "no corpus at " + directory());
	}

	@TestFactory
	Stream<DynamicTest> everyCaseGivesTheRecordedNumbersThroughRest() {
		return cases().stream().map(file -> DynamicTest.dynamicTest(file.getName(), () -> run(file)));
	}

	private void run(File file) throws Exception {
		JSONObject spec = new JSONObject(Files.readString(file.toPath(), StandardCharsets.UTF_8));
		assertEquals(1, spec.getInt("format"), file + ": a format this runner does not know");
		String id = importNetwork(new File(root(), spec.getString("network")));
		JSONArray ops = spec.optJSONArray("ops");
		if (ops != null && ops.length() > 0) {
			ok(post(id, "batch", new JSONObject().put("actions", ops)), file + ": ops");
		}
		Object expect = spec.get("expect");
		JSONArray entries = expect instanceof JSONArray array ? array : new JSONArray().put(expect);
		for (int i = 0; i < entries.length(); i++) {
			JSONObject entry = entries.getJSONObject(i);
			String action = entry.getString("action");
			JSONObject args = entry.optJSONObject("args");
			JSONObject data = ok(post(id, action, args == null ? new JSONObject() : args), file + ": " + action)
					.getJSONObject("data");
			JSONObject actual = switch (action) {
			case "query" -> fromQuery(data);
			case "expected_utilities" -> fromExpectedUtilities(data);
			default -> throw new AssertionError(file + ": no comparison for " + action);
			};
			JSONObject recorded = new JSONObject(entry.toMap());
			recorded.remove("action");
			recorded.remove("args");
			recorded.remove("tolerance");
			assertFalse(recorded.isEmpty(), file + ": entry " + i + " records nothing (run the recorder)");
			List<String> problems = new ArrayList<>();
			compare("", recorded, actual, entry.optDouble("tolerance", DEFAULT_TOLERANCE), problems);
			assertTrue(problems.isEmpty(), file.getName() + " entry " + i + " (" + action + ") over REST: " + problems);
		}
	}

	private String base() {
		return "http://localhost:" + environment.getRequiredProperty("local.server.port");
	}

	private String importNetwork(File network) throws Exception {
		String boundary = "parity-" + UUID.randomUUID();
		byte[] content = Files.readAllBytes(network.toPath());
		byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + network.getName()
				+ "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] body = new byte[head.length + content.length + tail.length];
		System.arraycopy(head, 0, body, 0, head.length);
		System.arraycopy(content, 0, body, head.length, content.length);
		System.arraycopy(tail, 0, body, head.length + content.length, tail.length);
		HttpResponse<String> response = http.send(HttpRequest.newBuilder(URI.create(base() + "/api/v1/networks/import"))
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(201, response.statusCode(), network + ": " + response.body());
		return new JSONObject(response.body()).getString("id");
	}

	private HttpResponse<String> post(String id, String action, JSONObject args) throws Exception {
		return http.send(HttpRequest.newBuilder(URI.create(base() + "/api/v1/networks/" + id + "/actions/" + action))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(args.toString()))
				.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static JSONObject ok(HttpResponse<String> response, String what) {
		assertEquals(200, response.statusCode(), what + ": " + response.body());
		return new JSONObject(response.body());
	}

	/** {@code query}'s data as the corpus records it: {beliefs: {node: {state: p}}, probabilityOfEvidence}. */
	static JSONObject fromQuery(JSONObject data) {
		JSONObject beliefs = new JSONObject();
		JSONArray posteriors = data.getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			beliefs.put(posterior.getString("node"),
					byName(posterior.getJSONArray("states"), posterior.getJSONArray("probabilities")));
		}
		return new JSONObject().put("beliefs", beliefs).put("probabilityOfEvidence", data.getDouble("probabilityOfEvidence"));
	}

	/** {@code expected_utilities}'s data as the corpus records it: {expectedUtilities: {decision: {option: eu}}}. */
	static JSONObject fromExpectedUtilities(JSONObject data) {
		JSONObject utilities = new JSONObject();
		JSONArray decisions = data.getJSONArray("decisions");
		for (int i = 0; i < decisions.length(); i++) {
			JSONObject decision = decisions.getJSONObject(i);
			utilities.put(decision.getString("node"),
					byName(decision.getJSONArray("options"), decision.getJSONArray("expectedUtilities")));
		}
		return new JSONObject().put("expectedUtilities", utilities);
	}

	private static JSONObject byName(JSONArray names, JSONArray values) {
		JSONObject out = new JSONObject();
		for (int i = 0; i < names.length(); i++) {
			out.put(names.getString(i), values.getDouble(i));
		}
		return out;
	}

	/** README "Comparing": walk the recorded value; numbers within tolerance * max(1, |expected|). */
	static void compare(String path, Object expected, Object actual, double tolerance, List<String> problems) {
		if (expected instanceof JSONObject object) {
			if (!(actual instanceof JSONObject got)) {
				problems.add(path + ": expected an object, got " + actual);
				return;
			}
			for (String key : object.keySet()) {
				if (!got.has(key)) {
					problems.add(path + "/" + key + ": missing");
				} else {
					compare(path + "/" + key, object.get(key), got.get(key), tolerance, problems);
				}
			}
		} else if (expected instanceof Number number) {
			if (!(actual instanceof Number got)) {
				problems.add(path + ": expected " + expected + ", got " + actual);
				return;
			}
			double e = number.doubleValue();
			double a = got.doubleValue();
			if (Math.abs(a - e) > tolerance * Math.max(1, Math.abs(e))) {
				problems.add(path + ": expected " + e + ", got " + a);
			}
		} else if (!String.valueOf(expected).equals(String.valueOf(actual))) {
			problems.add(path + ": expected " + expected + ", got " + actual);
		}
	}
}
