package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.DataLearner;
import unbbayes.actions.DataTable;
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

	/**
	 * Every search, out of time at once, keeps the start: the required arc, with tables (#1090). Called on
	 * the learner itself, since the action's time_limit_seconds also bounds the whole call.
	 */
	@Test
	public void aSearchOutOfTimeStillGivesANetwork() throws Exception {
		assumeSearchLimit();
		JSONObject weather = weather(2000, false);
		List<String> columns = new ArrayList<String>();
		for (int c = 0; c < weather.getJSONArray("columns").length(); c++) {
			columns.add(weather.getJSONArray("columns").getString(c));
		}
		List<String[]> rows = new ArrayList<String[]>();
		for (int r = 0; r < weather.getJSONArray("rows").length(); r++) {
			JSONArray row = weather.getJSONArray("rows").getJSONArray(r);
			rows.add(new String[] { row.getString(0), row.getString(1), row.getString(2) });
		}
		DataTable data = new DataTable("weather", columns, rows);
		List<String[]> required = new ArrayList<String[]>();
		required.add(new String[] { "Rain", "Wet" });
		for (String algorithm : EngineDataLearner.ALGORITHMS) {
			DataLearner.Learned learned = new EngineDataLearner().learn(data,
					timedRequest(algorithm, required, 1e-9), () -> false);
			assertTrue(algorithm + ": " + learned.getReport(), learned.getReport().getBoolean("stoppedEarly"));
			ProbabilisticNetwork net = learned.getNetwork();
			assertEquals(algorithm + ": " + learned.getReport(), 1, net.getEdges().size());
			assertEquals("Rain", net.getEdges().get(0).getOriginNode().getName());
			assertEquals("Wet", net.getEdges().get(0).getDestinationNode().getName());
		}
	}

	/** With time to spare, a time limit changes nothing (#1090). */
	@Test
	public void aSearchWithTimeToSpareGivesTheSameNetwork() {
		assumeSearchLimit();
		for (String algorithm : EngineDataLearner.ALGORITHMS) {
			ok("load_data", weather(2000, false));
			JSONObject free = ok("learn_network", json("{'algorithm': '" + algorithm + "'}"));
			JSONObject timed = ok("learn_network", json("{'algorithm': '" + algorithm + "', 'time_limit_seconds': 20}"));
			assertFalse(timed.getBoolean("stopped_early"));
			assertEquals(algorithm, free.getJSONArray("arcs").toString(), timed.getJSONArray("arcs").toString());
			assertEquals(16, timed.getJSONObject("report").getDouble("searchTimeLimitSeconds"), 1e-9);
		}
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

	/** A small Rain -&gt; Wet network with uniform tables, and data with a row Wet never shows. */
	private void rainWetWithAGap() {
		ok("new_network", json("{'name': 'Smoothing'}"));
		ok("add_node", json("{'name': 'Rain', 'states': ['yes', 'no']}"));
		ok("add_node", json("{'name': 'Wet', 'states': ['wet', 'dry', 'flooded']}"));
		ok("add_edge", json("{'from': 'Rain', 'to': 'Wet'}"));
		// Rain: 3 yes, 1 no; Wet | yes: 2 wet, 1 dry, 0 flooded; Wet | no: 1 dry
		ok("load_data", json("{'columns': ['Rain', 'Wet'], 'rows': [['yes', 'wet'], ['yes', 'wet'], "
				+ "['yes', 'dry'], ['no', 'dry']]}"));
	}

	/**
	 * Issue #2451: fit_cpts' pseudocount c gives (n[k] + c) / (n + states * c) in every cell, and
	 * names the value it used.
	 */
	@Test
	public void aPseudocountIsAddedToEveryCell() {
		rainWetWithAGap();
		double c = 1e-6;
		JSONObject fitted = ok("fit_cpts", new JSONObject().put("pseudocount", c));
		assertEquals(c, fitted.getDouble("pseudocount"), 0);
		assertTrue(fitted.toString(), fitted.getString("prior").contains("0.000001 cases per cell"));
		ProbabilisticNetwork net = session.getNetwork();
		assertEquals((3 + c) / (4 + 2 * c), p(net, "Rain", 0), 1e-7);
		assertEquals((2 + c) / (3 + 3 * c), p(net, "Wet", 0), 1e-7);
		assertEquals((1 + c) / (3 + 3 * c), p(net, "Wet", 1), 1e-7);
		assertEquals(c / (3 + 3 * c), p(net, "Wet", 2), 1e-7);
		assertTrue("an unseen cell stays above 0", p(net, "Wet", 2) > 0);
		assertEquals((1 + c) / (1 + 3 * c), p(net, "Wet", 4), 1e-7);

		ok("undo", null);
		ok("fit_cpts", new JSONObject().put("pseudocount", 2.5));
		assertEquals((2 + 2.5) / (3 + 3 * 2.5), p(net, "Wet", 0), 1e-7);
	}

	/** Without the argument, fit_cpts is still add-one, as before #2451 and as Tools &gt; Learning. */
	@Test
	public void theDefaultIsStillAddOne() {
		rainWetWithAGap();
		JSONObject fitted = ok("fit_cpts", null);
		assertEquals(1, fitted.getDouble("pseudocount"), 0);
		assertEquals("add-one (one case per cell)", fitted.getString("prior"));
		ProbabilisticNetwork net = session.getNetwork();
		assertEquals(4.0 / 6, p(net, "Rain", 0), 1e-7);
		assertEquals(3.0 / 6, p(net, "Wet", 0), 1e-7);
		assertEquals(1.0 / 6, p(net, "Wet", 2), 1e-7);
		// pseudocount 1, given, is the same fit
		ok("undo", null);
		ok("fit_cpts", json("{'pseudocount': 1}"));
		assertEquals(3.0 / 6, p(net, "Wet", 0), 1e-7);
	}

	/** The learner itself refuses 0, a negative or an infinite pseudocount. */
	@Test
	public void theLearnerRefusesAPseudocountOfZeroOrLess() throws Exception {
		EngineDataLearner learner = new EngineDataLearner();
		ProbabilisticNetwork net = new ProbabilisticNetwork("x");
		for (double bad : new double[] { 0, -1, Double.NaN, Double.POSITIVE_INFINITY }) {
			try {
				learner.fit(net, null, 0, bad, () -> false);
				org.junit.Assert.fail("pseudocount " + bad + " was taken");
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("above 0"));
			}
		}
	}

	/**
	 * A Request with a search time limit. Its five-argument constructor is new in core 4.51.0, and these tests are
	 * also compiled against core 4.50.0, the core Learning 1.17.0's release build pins (#2650), so it is called
	 * through reflection here. The tests run on main's core, which has it. Remove with #2656.
	 */
	static DataLearner.Request timedRequest(String algorithm, List<String[]> required, double seconds) throws Exception {
		return DataLearner.Request.class.getConstructor(String.class, List.class, List.class, List.class, double.class)
				.newInstance(algorithm, required, null, null, seconds);
	}

	/** On a core with {@code Request.getSearchSeconds} (main's core), the limit is read as given (#2650). */
	@Test
	public void theSearchLimitIsReadOnACoreThatHasIt() throws Exception {
		assumeSearchLimit();
		assertTrue(EngineDataLearner.SEARCH_SECONDS.present());
		assertEquals(4, EngineDataLearner.SEARCH_SECONDS.read(timedRequest("GES", null, 4)), 0);
		assertEquals(0, EngineDataLearner.SEARCH_SECONDS.read(new DataLearner.Request("GES", null, null, null)), 0);
	}

	/**
	 * The property the build sets (#2811): true on main, false only in the release profile, which builds on core
	 * 4.50.0. Run outside Maven, it is true.
	 */
	static final boolean EXPECT_SEARCH_SECONDS = !"false".equals(System.getProperty("unbbayes.core.expectSearchSeconds"));

	/** Skips a test of #2481's time limit when the build says the core has none (core 4.50.0, #2811). */
	static void assumeSearchLimit() {
		assumeTrue("the search time limit needs core 4.51.0 or later (#2481); this build is on a core without it (#2811)",
				EngineDataLearner.SEARCH_SECONDS.present());
	}

	/**
	 * The time-limit tests above skip only where the build expects a core without the limit (#2811, Uber TL): on
	 * main's core a missing getSearchSeconds fails here instead of skipping three tests quietly, and in the release
	 * build the core really is one without it.
	 */
	@Test
	public void theCoreHasTheSearchLimitWhenTheBuildExpectsIt() {
		assertEquals("DataLearner.Request.getSearchSeconds present (unbbayes.core.expectSearchSeconds="
				+ EXPECT_SEARCH_SECONDS + ")", EXPECT_SEARCH_SECONDS, EngineDataLearner.SEARCH_SECONDS.present());
	}

	/** Core 4.50.0's Request, which has no getSearchSeconds. */
	public static final class RequestOfCore450 {
	}

	/** A Request whose getter fails. */
	public static final class FailingRequest {
		public double getSearchSeconds() {
			throw new IllegalStateException("broken getter");
		}
	}

	/** A Request whose getter has the wrong type. */
	public static final class LongRequest {
		public long getSearchSeconds() {
			return 4;
		}
	}

	/** A getter that does not return double is an error naming the type, never a quiet "no limit" (#2650). */
	@Test
	public void aGetterOfTheWrongTypeIsAnError() {
		EngineDataLearner.SearchSecondsBridge bridge = new EngineDataLearner.SearchSecondsBridge(LongRequest.class);
		try {
			bridge.read(new LongRequest());
			fail("a getter returning long must not read as no limit");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("returns long, not double"));
		}
	}

	/**
	 * On core 4.50.0 (no getSearchSeconds) the search has no deadline, and the first read says once that the
	 * limit needs core 4.51.0 or later (#2650): never silent.
	 */
	@Test
	public void aCoreWithoutTheSearchLimitGivesNoDeadlineAndSaysSo() {
		java.util.logging.Logger logger = java.util.logging.Logger.getLogger(EngineDataLearner.class.getName());
		final List<String> messages = new ArrayList<String>();
		java.util.logging.Handler handler = new java.util.logging.Handler() {
			@Override
			public void publish(java.util.logging.LogRecord record) {
				messages.add(record.getMessage());
			}

			@Override
			public void flush() {
			}

			@Override
			public void close() {
			}
		};
		logger.addHandler(handler);
		try {
			EngineDataLearner.SearchSecondsBridge bridge = new EngineDataLearner.SearchSecondsBridge(RequestOfCore450.class);
			assertFalse(bridge.present());
			assertEquals(0, bridge.read(new RequestOfCore450()), 0);
			assertEquals(0, bridge.read(new RequestOfCore450()), 0);
			assertEquals("logged once", 1, messages.size());
			assertTrue(messages.get(0), messages.get(0).contains("needs UnBBayes core 4.51.0 or later"));
		} finally {
			logger.removeHandler(handler);
		}
	}

	/** A getter that throws is an error, never a quiet "no limit" (#2650). */
	@Test
	public void aFailingGetterIsAnError() {
		EngineDataLearner.SearchSecondsBridge bridge = new EngineDataLearner.SearchSecondsBridge(FailingRequest.class);
		assertTrue(bridge.present());
		try {
			bridge.read(new FailingRequest());
			fail("a broken getter must not read as no limit");
		} catch (IllegalStateException e) {
			assertEquals("broken getter", e.getMessage());
		}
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
