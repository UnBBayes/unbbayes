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
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.web.network.NetworkService;

/**
 * Phase 1's "done when" (issue #754, #715): the service gives the desktop app's posteriors.
 * <p>
 * The networks of the concurrency test of #712 are imported through the REST API and queried
 * with evidence sets picked with a fixed seed. Each answer is checked against the desktop app's
 * own path through the core: the file read with {@link NetIO}, compiled with
 * {@link JunctionTreeAlgorithm}, findings entered on the nodes and propagated, with neither the
 * action layer nor the service in between. The service sends each probability as the shortest
 * decimal of the core's float, so the check is exact: the same float, not a tolerance.
 * <p>
 * The same holds after the networks are closed and reloaded from their op logs, and when every
 * network is queried at once by several clients.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class DesktopParityTest {

	private static final File EXAMPLES = new File("../../examples/bn/net");
	private static final String[] NETWORKS = { "asia.net", "alarm.net", "Cardio7Final4.net", "Football.net" };
	/** Evidence sets per network, besides no evidence at all. */
	private static final int EVIDENCE_SETS = 8;
	private static final long SEED = 754;

	@Autowired
	private Environment environment;

	@Autowired
	private NetworkService networks;

	private final HttpClient http = HttpClient.newHttpClient();

	/** One network file and one evidence set, with the desktop path's posteriors. */
	private record Scenario(String file, Map<String, String> evidence, Map<String, float[]> expected) {
		@Override
		public String toString() {
			return file + " " + evidence;
		}
	}

	private final List<Scenario> scenarios = new ArrayList<>();
	/** The service's network id for each file. */
	private final Map<String, String> ids = new LinkedHashMap<>();

	// ------------------------------------------------------------------------------------
	// the desktop path

	/**
	 * Posteriors of every chance and decision node as the desktop app computes them, or null if
	 * the evidence is impossible.
	 */
	static Map<String, float[]> desktop(File file, Map<String, String> evidence) throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		for (Map.Entry<String, String> finding : evidence.entrySet()) {
			TreeVariable node = (TreeVariable) net.getNode(finding.getKey());
			int state = -1;
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (node.getStateAt(i).equals(finding.getValue())) {
					state = i;
				}
			}
			node.addFinding(state);
		}
		try {
			algorithm.propagate();
		} catch (RuntimeException impossible) {
			return null;
		}
		Map<String, float[]> posteriors = new LinkedHashMap<>();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable variable) {
				float[] values = new float[variable.getStatesSize()];
				for (int i = 0; i < values.length; i++) {
					values[i] = variable.getMarginalAt(i);
					if (Float.isNaN(values[i])) {
						return null;
					}
				}
				posteriors.put(node.getName(), values);
			}
		}
		return posteriors;
	}

	/**
	 * No evidence, then evidence sets of one to three nodes, each set to a state with a prior above
	 * 0.05; sets that turn out impossible are left out.
	 */
	@BeforeAll
	void pickScenarios() throws Exception {
		Random random = new Random(SEED);
		for (String name : NETWORKS) {
			File file = new File(EXAMPLES, name);
			Map<String, float[]> priors = desktop(file, Map.of());
			scenarios.add(new Scenario(name, Map.of(), priors));
			List<String> nodes = new ArrayList<>(priors.keySet());
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
			int added = 0;
			for (int attempt = 0; added < EVIDENCE_SETS && attempt < 200; attempt++) {
				Map<String, String> evidence = new LinkedHashMap<>();
				int size = 1 + random.nextInt(3);
				while (evidence.size() < size) {
					String node = nodes.get(random.nextInt(nodes.size()));
					float[] prior = priors.get(node);
					int state = random.nextInt(prior.length);
					if (prior[state] > 0.05f) {
						evidence.put(node, net.getNode(node).getStateAt(state));
					}
				}
				Map<String, float[]> expected = desktop(file, evidence);
				if (expected != null) {
					scenarios.add(new Scenario(name, evidence, expected));
					added++;
				}
			}
			assertEquals(EVIDENCE_SETS, added, "too few possible evidence sets for " + name);
		}
	}

	// ------------------------------------------------------------------------------------
	// the service, over HTTP

	private URI uri(String path) {
		return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
	}

	private String importNetwork(String name) throws Exception {
		byte[] content = Files.readAllBytes(new File(EXAMPLES, name).toPath());
		String boundary = "----unbbayes-parity";
		byte[] head = ("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + name
				+ "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] body = new byte[head.length + content.length + tail.length];
		System.arraycopy(head, 0, body, 0, head.length);
		System.arraycopy(content, 0, body, head.length, content.length);
		System.arraycopy(tail, 0, body, head.length + content.length, tail.length);
		HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/networks/import"))
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(201, response.statusCode(), name + ": " + response.body());
		return new JSONObject(response.body()).getString("id");
	}

	private String id(String name) throws Exception {
		String id = ids.get(name);
		if (id == null) {
			id = importNetwork(name);
			ids.put(name, id);
		}
		return id;
	}

	/** The service's posteriors for a scenario. */
	private Map<String, float[]> service(Scenario scenario) throws Exception {
		JSONObject request = new JSONObject().put("evidence", new JSONObject(scenario.evidence()));
		HttpResponse<String> response = http.send(
				HttpRequest.newBuilder(uri("/api/networks/" + ids.get(scenario.file()) + "/query"))
						.header("Content-Type", "application/json")
						.POST(HttpRequest.BodyPublishers.ofString(request.toString())).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode(), scenario + ": " + response.body());
		JSONArray posteriors = new JSONObject(response.body()).getJSONObject("data").getJSONArray("posteriors");
		Map<String, float[]> ret = new LinkedHashMap<>();
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			JSONArray probabilities = posterior.getJSONArray("probabilities");
			float[] values = new float[probabilities.length()];
			for (int s = 0; s < values.length; s++) {
				values[s] = (float) probabilities.getDouble(s);
			}
			ret.put(posterior.getString("node"), values);
		}
		return ret;
	}

	/** The same nodes, and for each the same floats. */
	private static void assertSame(Scenario scenario, Map<String, float[]> actual) {
		assertEquals(scenario.expected().keySet(), actual.keySet(), scenario.toString());
		for (Map.Entry<String, float[]> entry : scenario.expected().entrySet()) {
			float[] expected = entry.getValue();
			float[] got = actual.get(entry.getKey());
			assertEquals(expected.length, got.length, scenario + " " + entry.getKey());
			for (int s = 0; s < expected.length; s++) {
				assertEquals(Float.floatToIntBits(expected[s]), Float.floatToIntBits(got[s]),
						scenario + " " + entry.getKey() + "[" + s + "]: desktop " + expected[s] + ", service "
								+ got[s]);
			}
		}
	}

	private void importAll() throws Exception {
		for (String name : NETWORKS) {
			id(name);
		}
	}

	// ------------------------------------------------------------------------------------
	// tests

	@Test
	void everyPosteriorMatchesTheDesktopApp() throws Exception {
		importAll();
		assertEquals(NETWORKS.length * (EVIDENCE_SETS + 1), scenarios.size());
		for (Scenario scenario : scenarios) {
			assertSame(scenario, service(scenario));
		}
	}

	@Test
	void networksReloadedFromTheirLogMatchTheDesktopApp() throws Exception {
		importAll();
		for (String id : ids.values()) {
			networks.close(id);
			assertFalse(networks.isOpen(id));
		}
		for (Scenario scenario : scenarios) {
			assertSame(scenario, service(scenario));
		}
		for (String id : ids.values()) {
			assertTrue(networks.isOpen(id));
		}
	}

	/** Several clients query every network at once: each network's executor runs in parallel. */
	@Test
	void concurrentQueriesOnAllNetworksMatchTheDesktopApp() throws Exception {
		importAll();
		List<Scenario> jobs = new ArrayList<>();
		for (int i = 0; i < 3; i++) {
			jobs.addAll(scenarios);
		}
		Collections.shuffle(jobs, new Random(SEED + 1));
		ExecutorService clients = Executors.newFixedThreadPool(8);
		try {
			List<Future<Map<String, float[]>>> answers = new ArrayList<>();
			for (Scenario job : jobs) {
				answers.add(clients.submit(() -> service(job)));
			}
			for (int i = 0; i < jobs.size(); i++) {
				assertSame(jobs.get(i), answers.get(i).get(120, TimeUnit.SECONDS));
			}
		} finally {
			clients.shutdownNow();
		}
	}
}
