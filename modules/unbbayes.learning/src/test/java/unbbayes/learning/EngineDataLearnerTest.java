package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.LearningActions;
import unbbayes.actions.NetworkSession;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * load_data, learn_network and fit_cpts over the Learning engine (issue #1088): the core finds
 * {@link EngineDataLearner} through {@code META-INF/services}, learns the arcs the data shows,
 * honours background knowledge, and fits tables with smoothing, a prior and EM.
 */
public class EngineDataLearnerTest {

	private final ActionRegistry actions = ActionRegistry.standard();
	private final NetworkSession session = new NetworkSession();

	private JSONObject ok(String action, JSONObject args) {
		ActionResult result = actions.run(session, action, args);
		assertTrue(action + " failed: " + result, result.isOk());
		return result.getData();
	}

	private static JSONObject json(String singleQuoted) {
		return new JSONObject(singleQuoted.replace('\'', '"'));
	}

	/**
	 * Seeded rows of Rain -> Wet (P(wet | rain) = 0.9, P(wet | no rain) = 0.1) and an unrelated
	 * Coin; every tenth row misses Coin when {@code gaps} is set.
	 */
	private static JSONObject weather(int n, boolean gaps) {
		Random random = new Random(1088);
		JSONArray rows = new JSONArray();
		for (int i = 0; i < n; i++) {
			boolean rain = random.nextDouble() < 0.3;
			boolean wet = random.nextDouble() < (rain ? 0.9 : 0.1);
			boolean heads = random.nextDouble() < 0.5;
			rows.put(new JSONArray().put(rain ? "yes" : "no").put(wet ? "wet" : "dry")
					.put(gaps && i % 10 == 0 ? JSONObject.NULL : heads ? "heads" : "tails"));
		}
		return new JSONObject().put("name", "weather").put("columns", new JSONArray().put("Rain").put("Wet").put("Coin"))
				.put("rows", rows);
	}

	private static boolean hasArc(JSONObject learned, String from, String to) {
		JSONArray arcs = learned.getJSONArray("arcs");
		for (int i = 0; i < arcs.length(); i++) {
			if (arcs.getJSONArray(i).getString(0).equals(from) && arcs.getJSONArray(i).getString(1).equals(to)) {
				return true;
			}
		}
		return false;
	}

	private static double p(ProbabilisticNetwork net, String node, int cell) {
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction().getValue(cell);
	}

	@Test
	public void theCoreFindsTheEngine() {
		assertTrue(LearningActions.findLearner() instanceof EngineDataLearner);
		assertNotNull(actions.get("load_data"));
		assertNotNull(actions.get("learn_network"));
		assertNotNull(actions.get("fit_cpts"));
	}

	@Test
	public void learnsTheDependenceAndNothingElse() {
		ok("load_data", weather(2000, false));
		JSONObject learned = ok("learn_network", null);
		assertEquals("GES", learned.getJSONObject("report").getString("algorithm"));
		assertEquals(1, learned.getJSONArray("arcs").length());
		assertTrue(learned.toString(), hasArc(learned, "Rain", "Wet") || hasArc(learned, "Wet", "Rain"));
		ProbabilisticNetwork net = session.getNetwork();
		assertEquals(3, net.getNodeCount());
		// every table is filled in and sums to 1, so the network compiles and answers queries
		ok("query", null);
	}

	@Test
	public void honoursBackgroundKnowledge() {
		ok("load_data", weather(2000, false));
		JSONObject learned = ok("learn_network", json("{'algorithm': 'K2', 'order': ['Rain', 'Wet', 'Coin']}"));
		assertTrue(learned.toString(), hasArc(learned, "Rain", "Wet"));
		learned = ok("learn_network", json("{'forbidden_arcs': [['Rain', 'Wet'], ['Wet', 'Rain']]}"));
		assertFalse(hasArc(learned, "Rain", "Wet") || hasArc(learned, "Wet", "Rain"));
		learned = ok("learn_network", json("{'algorithm': 'HillClimbing', 'required_arcs': [['Coin', 'Wet']]}"));
		assertTrue(learned.toString(), hasArc(learned, "Coin", "Wet"));
		// a cycle of required arcs is the engine's refusal, passed on with its reason
		ActionResult refused = actions.run(session, "learn_network",
				json("{'required_arcs': [['Rain', 'Wet'], ['Wet', 'Rain']]}"));
		assertFalse(refused.isOk());
		assertEquals("invalid_arguments", refused.getError().getCode());
	}

	/** The structure comes from the model, the numbers from the data. */
	@Test
	public void fitsAModelsTables() {
		ok("new_network", json("{'name': 'Hybrid'}"));
		ok("add_node", json("{'name': 'Rain', 'states': ['yes', 'no']}"));
		ok("add_node", json("{'name': 'Wet', 'states': ['wet', 'dry']}"));
		ok("add_edge", json("{'from': 'Rain', 'to': 'Wet'}"));
		ok("load_data", weather(4000, false));
		JSONObject fitted = ok("fit_cpts", null);
		assertEquals(2, fitted.getJSONArray("fitted").length());
		assertEquals("Coin", fitted.getJSONArray("ignoredColumns").getString(0));
		ProbabilisticNetwork net = session.getNetwork();
		// P(Rain = yes) about 0.3; P(Wet = wet | Rain = yes) about 0.9 and | no about 0.1
		assertEquals(0.3, p(net, "Rain", 0), 0.03);
		assertEquals(0.9, p(net, "Wet", 0), 0.03);
		assertEquals(0.1, p(net, "Wet", 2), 0.03);

		// with the uniform model worth 100,000 cases a row, the data hardly moves it
		ok("undo", null);
		ok("fit_cpts", json("{'prior_weight': 100000}"));
		assertEquals(0.5, p(net, "Wet", 0), 0.02);
	}

	/** Missing values go to EM, and every row counts. */
	@Test
	public void missingValuesUseEm() {
		ok("load_data", weather(1000, true));
		JSONObject learned = ok("learn_network", null);
		JSONObject report = learned.getJSONObject("report");
		assertEquals(900, report.getInt("rowsForStructure"));
		assertEquals(100, report.getInt("rowsWithMissingValues"));
		assertTrue(report.has("emIterations"));
	}

	/** The learning API tutorial's data: the Chest Clinic sample, read as the tutorial reads it. */
	@Test
	public void chestClinic() throws Exception {
		List<String> lines = Files.readAllLines(new File("examples/Chest_Clinic.txt").toPath(), StandardCharsets.UTF_8);
		JSONArray rows = new JSONArray();
		for (String line : lines.subList(1, lines.size())) {
			if (!line.trim().isEmpty()) {
				rows.put(new JSONArray(line.trim().split("\\s+")));
			}
		}
		ok("load_data", new JSONObject().put("name", "chest").put("columns", new JSONArray(lines.get(0).trim().split("\\s+")))
				.put("rows", rows));
		JSONObject learned = ok("learn_network", null);
		assertEquals(8, session.getNetwork().getNodeCount());
		assertTrue(learned.getJSONArray("arcs").length() >= 4);
	}
}
