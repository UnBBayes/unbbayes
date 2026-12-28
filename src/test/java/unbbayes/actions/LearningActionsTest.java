package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.time.Duration;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.BooleanSupplier;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * The plumbing of load_data, learn_network and fit_cpts (issue #1088) over a stub learner: the
 * core has none. The Learning plug-in tests the real one (EngineDataLearnerTest).
 */
public class LearningActionsTest {

	/**
	 * A learner that learns no arcs but the required ones, with uniform tables, and fits every
	 * fitted table to 0.75 on the first state; it can be told to wait for cancellation.
	 */
	static final class StubLearner implements DataLearner {
		volatile boolean hang;
		volatile boolean ignoreCancel;
		final CountDownLatch stopped = new CountDownLatch(1);
		DataLearner.Request lastRequest;
		double lastWeight = -1;
		double lastPseudocount = -1;
		/** Runs while a table is fitted, for example to let time pass. */
		Runnable duringFit = () -> { };

		public List<String> getAlgorithms() {
			return Arrays.asList("Fast", "Slow");
		}

		private void maybeHang(BooleanSupplier cancelled) throws InterruptedException {
			if (!hang) {
				return;
			}
			try {
				while (ignoreCancel || !cancelled.getAsBoolean()) {
					try {
						Thread.sleep(20);
					} catch (InterruptedException e) {
						if (!ignoreCancel) {
							throw e;
						}
					}
				}
				throw new InterruptedException("cancelled");
			} finally {
				stopped.countDown();
			}
		}

		public Learned learn(DataTable data, Request request, BooleanSupplier cancelled) throws Exception {
			lastRequest = request;
			maybeHang(cancelled);
			if ("Slow".equals(request.getAlgorithm()) && request.getOrder().contains("B")) {
				throw new IllegalArgumentException("Slow cannot use an order");
			}
			ProbabilisticNetwork net = new ProbabilisticNetwork("x");
			for (int c = 0; c < data.getColumns().size(); c++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName(data.getColumns().get(c));
				for (String state : data.getStates(c)) {
					node.appendState(state);
				}
				node.getProbabilityFunction().addVariable(node);
				net.addNode(node);
			}
			for (String[] arc : request.getRequiredArcs()) {
				net.addEdge(new Edge(net.getNode(arc[0]), net.getNode(arc[1])));
			}
			for (Node node : net.getNodes()) {
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				for (int i = 0; i < table.tableSize(); i++) {
					table.setValue(i, 1f / node.getStatesSize());
				}
			}
			// as a learner with a time budget (#1090): a short search limit stops it early
			return new Learned(net, new JSONObject().put("algorithm", request.getAlgorithm())
					.put("stoppedEarly", request.getSearchSeconds() > 0 && request.getSearchSeconds() < 1));
		}

		@Override
		public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight, double pseudocount,
				BooleanSupplier cancelled) throws Exception {
			lastPseudocount = pseudocount;
			return fit(network, data, priorWeight, cancelled);
		}

		public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight,
				BooleanSupplier cancelled) throws Exception {
			lastWeight = priorWeight;
			duringFit.run();
			maybeHang(cancelled);
			JSONArray fitted = new JSONArray();
			for (String column : data.getColumns()) {
				Node node = network.getNode(column);
				if (node == null) {
					continue;
				}
				if (data.getStates(data.getColumns().indexOf(column)).contains("bad")) {
					throw new IllegalArgumentException(column + " has no state bad");
				}
				CptLayout layout = new CptLayout(node);
				for (int r = 0; r < layout.getRowCount(); r++) {
					for (int s = 0; s < layout.getStateCount(); s++) {
						layout.set(r, s, s == 0 ? 0.75f : 0.25f / (layout.getStateCount() - 1));
					}
				}
				fitted.put(column);
			}
			return new JSONObject().put("fitted", fitted);
		}
	}

	private final StubLearner learner = new StubLearner();
	private final ActionRegistry actions = registry(learner);
	private final NetworkSession session = new NetworkSession();

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static ActionRegistry registry(DataLearner learner) {
		ActionRegistry ret = new ActionRegistry();
		for (Action action : ActionRegistry.standard().getActions()) {
			if (!"batch".equals(action.getName())) {
				ret.register(action);
			}
		}
		for (Action action : LearningActions.all(learner)) {
			ret.register(action);
		}
		ret.register(new ActionRegistry.Batch(ret));
		return ret;
	}

	private static JSONObject json(String singleQuoted) {
		return new JSONObject(singleQuoted.replace('\'', '"'));
	}

	private JSONObject ok(String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertTrue(action + " failed: " + result, result.isOk());
		return result.getData();
	}

	private ActionResult okResult(String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertTrue(action + " failed: " + result, result.isOk());
		return result;
	}

	private ActionException fails(String code, String action, String args) {
		ActionResult result = actions.run(session, action, args == null ? null : json(args));
		assertFalse(action + " should have failed: " + result, result.isOk());
		assertEquals(result.toString(), code, result.getError().getCode());
		return result.getError();
	}

	private void loadSmokers() {
		ok("load_data", "{'name': 'visits', 'columns': ['A', 'B'], 'rows': ["
				+ "['yes', 'high'], ['no', 'low'], ['yes', null], ['no', '?'], [1, 'low']]}");
	}

	/** The core class path has no learner, so the standard registry lacks the three actions (D2). */
	@Test
	public void absentWithoutLearner() {
		assertNull(LearningActions.findLearner());
		ActionRegistry standard = ActionRegistry.standard();
		assertNull(standard.get("load_data"));
		assertNull(standard.get("learn_network"));
		assertNull(standard.get("fit_cpts"));
		// and with a learner, all three are there
		assertNotNull(actions.get("load_data"));
		assertNotNull(actions.get("learn_network"));
		assertNotNull(actions.get("fit_cpts"));
	}

	/**
	 * In a batch, the time that fit_cpts learns doesn't count for the soft evidence after it: the learner has a limit of its own.
	 * The fits before and after it still share their time (#3886).
	 */
	@Test
	public void theLearnersTimeIsNotTheSoftEvidences() {
		ok("new_network", "{'name': 'visits'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'B', 'states': ['high', 'low']}");
		ok("load_data", "{'name': 'visits', 'columns': ['A', 'B'], 'rows': [['yes', 'high'], ['no', 'low']]}");
		AtomicLong seconds = new AtomicLong(); // each look at the clock takes one second
		session.setClock(() -> Duration.ofSeconds(seconds.getAndIncrement()).toNanos());
		String soft = "{'action': 'set_evidence', 'args': {'evidence': {'A': {'soft': [0.3, 0.7]}, 'B': {'soft': [0.6, 0.4]}}}}";
		String fit = "{'action': 'fit_cpts', 'args': {}}";

		session.setSoftEvidenceLimit(Duration.ofDays(1));
		ok("batch", "{'actions': [" + fit + ", " + soft + "]}");
		long needed = seconds.get(); // no less than the evidence takes
		learner.duringFit = () -> seconds.addAndGet(100000);
		session.setSoftEvidenceLimit(Duration.ofSeconds(needed));
		ok("batch", "{'actions': [" + fit + ", " + soft + "]}");

		String many = String.join(", ", Collections.nCopies((int) needed, soft));
		fails(ActionException.TIMEOUT, "batch", "{'actions': [" + soft + ", " + fit + ", " + many + "]}");
	}

	/** All data sets together stay under the cell limit; replacing one by name frees its cells. */
	@Test
	public void dataSetsShareACellLimit() {
		session.setMaxDataCells(4);
		ok("load_data", "{'name': 'a', 'columns': ['A', 'B'], 'rows': [['x', 'y'], ['z', 'w']]}");
		ActionException e = fails(ActionException.TOO_LARGE, "load_data", "{'name': 'b', 'columns': ['A'], 'rows': [['x']]}");
		assertNotNull(e.getHint());
		ok("load_data", "{'name': 'a', 'columns': ['A'], 'rows': [['x'], ['y'], ['z']]}");
		ok("load_data", "{'name': 'b', 'columns': ['A'], 'rows': [['x']]}");
		assertEquals(2, session.getDatasets().size());
	}

	@Test
	public void loadDataKeepsStatesAndMissingValues() {
		loadSmokers();
		DataTable data = session.getDatasets().get("visits");
		assertEquals(5, data.size());
		assertEquals(Arrays.asList("yes", "no", "1"), data.getStates(0));
		assertEquals(Arrays.asList("high", "low"), data.getStates(1));
		assertEquals(2, data.getMissingCount());
		assertEquals(3, data.completeRows().size());
		// the network is untouched: there is none
		assertNull(session.getNetwork());
	}

	@Test
	public void loadDataReplacesByName() {
		loadSmokers();
		JSONObject data = ok("load_data", "{'name': 'visits', 'columns': ['A'], 'rows': [['x'], ['y']]}");
		assertEquals(2, data.getInt("rows"));
		assertEquals(1, session.getDatasets().size());
	}

	@Test
	public void loadDataRefusesBadShapes() {
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "load_data",
				"{'columns': ['A', 'B'], 'rows': [['yes', 'no'], ['secret']]}");
		// names the row, never quotes it (D4)
		assertTrue(e.getMessage(), e.getMessage().contains("row 2"));
		assertFalse(e.getMessage(), e.getMessage().contains("secret"));
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'columns': ['A', 'A'], 'rows': []}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'columns': ['A'], 'rows': [[['nested']]]}");
		session.setMaxDataRows(1);
		fails(ActionException.TOO_LARGE, "load_data", "{'columns': ['A'], 'rows': [['x'], ['y']]}");
		session.setMaxDataVariables(1);
		fails(ActionException.TOO_LARGE, "load_data", "{'columns': ['A', 'B'], 'rows': []}");
		assertTrue(session.getDatasets().isEmpty());
	}

	@Test
	public void learnNetworkNeedsData() {
		fails(ActionException.UNKNOWN_DATA, "learn_network", null);
		loadSmokers();
		fails(ActionException.UNKNOWN_DATA, "learn_network", "{'data': 'other'}");
	}

	/** The search gets 80% of the time limit, the session's by default (#1090). */
	@Test
	public void learnNetworkGivesTheSearchATimeLimit() {
		loadSmokers();
		JSONObject data = ok("learn_network", null);
		assertEquals(session.getLearnTimeoutSeconds() * 0.8, learner.lastRequest.getSearchSeconds(), 1e-9);
		assertFalse(data.getBoolean("stopped_early"));
		data = ok("learn_network", "{'time_limit_seconds': 10}");
		assertEquals(8, learner.lastRequest.getSearchSeconds(), 1e-9);
		assertFalse(data.getBoolean("stopped_early"));
	}

	/** A search that ran out of time still gives a network, and the result says so (#1090). */
	@Test
	public void learnNetworkReportsAnEarlyStop() {
		loadSmokers();
		ActionResult result = okResult("learn_network", "{'time_limit_seconds': 0.5}");
		assertEquals(0.4, learner.lastRequest.getSearchSeconds(), 1e-9);
		assertTrue(result.getData().getBoolean("stopped_early"));
		assertTrue(result.getSummary(), result.getSummary().contains("ran out of time"));
		assertEquals(2, session.getNetwork().getNodeCount());
	}

	/** time_limit_seconds bounds the whole call, not only the search: past it, timeout (#1090). */
	@Test(timeout = 20000)
	public void learnNetworkTimesOutAtItsOwnLimit() throws Exception {
		buildModel();
		ProbabilisticNetwork before = session.getNetwork();
		loadSmokers();
		session.setLearnTimeoutSeconds(60);
		learner.hang = true;
		long start = System.nanoTime();
		ActionException e = fails(ActionException.TIMEOUT, "learn_network", "{'time_limit_seconds': 0.5}");
		double took = (System.nanoTime() - start) / 1e9;
		assertTrue("took " + took + " s", took < 10);
		assertTrue(e.getMessage(), e.getMessage().contains("within 0.5 s"));
		assertTrue(learner.stopped.await(5, TimeUnit.SECONDS));
		assertSame(before, session.getNetwork());
	}

	/** time_limit_seconds must be above 0 and within the session's limit (#1090). */
	@Test
	public void learnNetworkRefusesABadTimeLimit() {
		loadSmokers();
		for (String bad : new String[] { "0", "-1", String.valueOf(session.getLearnTimeoutSeconds() + 1) }) {
			ActionException e = fails(ActionException.INVALID_ARGUMENTS, "learn_network",
					"{'time_limit_seconds': " + bad + "}");
			assertTrue(e.getMessage(), e.getMessage().contains("time_limit_seconds"));
		}
	}

	/** The four-argument request has no search limit, as before #1090. */
	@Test
	public void anOldRequestHasNoSearchLimit() {
		assertEquals(0, new DataLearner.Request(null, null, null, null).getSearchSeconds(), 0);
		assertEquals(0, new DataLearner.Request(null, null, null, null, -3).getSearchSeconds(), 0);
	}

	@Test
	public void learnNetworkReplacesTheNetwork() {
		ok("new_network", "{'name': 'Old'}");
		ok("add_node", "{'name': 'Z', 'states': ['a', 'b']}");
		loadSmokers();
		JSONObject data = ok("learn_network",
				"{'algorithm': 'Fast', 'required_arcs': [['A', 'B']], 'forbidden_arcs': [['B', 'A']], 'order': ['A']}");
		ProbabilisticNetwork net = session.getNetwork();
		assertEquals("visits", net.getName());
		assertEquals(2, net.getNodeCount());
		assertNull(net.getNode("Z"));
		assertEquals(1, data.getJSONArray("arcs").length());
		assertEquals("Fast", data.getJSONObject("report").getString("algorithm"));
		assertEquals("B", learner.lastRequest.getForbiddenArcs().get(0)[0]);
		assertEquals(Arrays.asList("A"), learner.lastRequest.getOrder());
		// the tables are recorded as coming from the data
		assertEquals(Provenance.DATA, session.getProvenance(net.getNode("B")).sourceOf(0));
		// like open_network: nothing to undo
		assertFalse(session.getUndoManager().canUndo());
	}

	@Test
	public void learnNetworkChecksArguments() {
		loadSmokers();
		fails(ActionException.INVALID_ARGUMENTS, "learn_network", "{'algorithm': 'Magic'}");
		fails(ActionException.UNKNOWN_NODE, "learn_network", "{'required_arcs': [['A', 'Nope']]}");
		fails(ActionException.UNKNOWN_NODE, "learn_network", "{'order': ['Nope']}");
		fails(ActionException.INVALID_ARGUMENTS, "learn_network", "{'required_arcs': [['A']]}");
		// the learner's own refusal comes back as invalid_arguments, with its message
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "learn_network",
				"{'algorithm': 'Slow', 'order': ['B']}");
		assertTrue(e.getMessage(), e.getMessage().contains("Slow cannot use an order"));
		ok("load_data", "{'name': 'flat', 'columns': ['A', 'C'], 'rows': [['x', 'same'], ['y', 'same']]}");
		fails(ActionException.INVALID_ARGUMENTS, "learn_network", "{'data': 'flat'}");
		assertNull(session.getNetwork());
	}

	private void buildModel() {
		ok("new_network", "{'name': 'Model'}");
		ok("add_node", "{'name': 'A', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'B', 'states': ['high', 'low']}");
		ok("add_edge", "{'from': 'A', 'to': 'B'}");
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.5, 0.5], 'source': 'llm'}");
	}

	private static float cell(ProbabilisticNetwork net, String node, int index) {
		return ((ProbabilisticNode) net.getNode(node)).getProbabilityFunction().getValue(index);
	}

	@Test
	public void fitCptsIsOneUndoStep() {
		buildModel();
		ok("load_data", "{'columns': ['A', 'B', 'Extra'], 'rows': [['yes', 'high', 'q']]}");
		ActionResult result = okResult("fit_cpts", "{'prior_weight': 2, 'reference': 'survey 2026'}");
		assertTrue(result.isUndoable());
		assertTrue(result.getSummary(), result.getSummary().contains("worth 2 cases per row"));
		JSONObject data = result.getData();
		assertEquals(2, data.getJSONArray("fitted").length());
		assertEquals("Extra", data.getJSONArray("ignoredColumns").getString(0));
		assertEquals(2.0, learner.lastWeight, 0);
		ProbabilisticNetwork net = session.getNetwork();
		assertEquals(0.75f, cell(net, "A", 0), 1e-6);
		assertEquals(0.75f, cell(net, "B", 0), 1e-6);
		assertEquals(0.75f, cell(net, "B", 2), 1e-6);
		assertEquals(Provenance.DATA, session.getProvenance(net.getNode("A")).sourceOf(0));
		ok("undo", null);
		assertEquals(0.5f, cell(net, "A", 0), 1e-6);
		assertEquals("llm", session.getProvenance(net.getNode("A")).sourceOf(0));
		assertEquals(0.5f, cell(net, "B", 0), 1e-6);
	}

	/** A network with a calculated table is refused before the fit starts (#2803). */
	@Test
	public void fitCptsRefusesACalculatedTable() {
		buildModel();
		ok("load_data", "{'columns': ['A'], 'rows': [['yes']]}");
		((ProbabilisticNode) session.getNetwork().getNode("B")).setNumericPart(NumericPart.numeric(
				NumericType.REAL, NumericParser.numeric("normal(0, 1)",
						NumericType.REAL, ParentTypes.of(Collections.<String, NumericType>emptyMap(),
						Collections.<String, List<String>>emptyMap())),
				Collections.<Double>emptyList(), 4));
		learner.lastWeight = -1;
		ActionException e = fails(ActionException.UNSUPPORTED_NODE, "fit_cpts", null);
		assertTrue(e.getMessage(), e.getMessage().contains("the table of B is calculated"));
		assertEquals("the learner didn't run", -1, learner.lastWeight, 0);
	}

	@Test
	public void fitCptsChecksItsInput() {
		fails(ActionException.NO_NETWORK, "fit_cpts", null);
		buildModel();
		fails(ActionException.UNKNOWN_DATA, "fit_cpts", null);
		ok("load_data", "{'columns': ['Q'], 'rows': [['x']]}");
		fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", null);
		fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", "{'prior_weight': -1}");
		ok("load_data", "{'columns': ['A'], 'rows': [['bad']]}");
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", null);
		assertTrue(e.getMessage(), e.getMessage().contains("no state bad"));
		assertEquals(0.5f, cell(session.getNetwork(), "A", 0), 1e-6);
	}

	/** fit_cpts' pseudocount (#2451) reaches the learner, and the result names the value used. */
	@Test
	public void fitCptsPassesThePseudocount() {
		buildModel();
		ok("load_data", "{'columns': ['A', 'B'], 'rows': [['yes', 'high']]}");
		ActionResult result = okResult("fit_cpts", "{'pseudocount': 0.000001}");
		assertEquals(1e-6, learner.lastPseudocount, 0);
		assertEquals(0.0, learner.lastWeight, 0);
		assertEquals(1e-6, result.getData().getDouble("pseudocount"), 0);
		assertTrue(result.getSummary(), result.getSummary().contains("0.000001 cases per cell of smoothing"));
		ok("undo", null);
		// without it, 1: add-one, as before
		result = okResult("fit_cpts", null);
		assertEquals(1, learner.lastPseudocount, 0);
		assertEquals(1, result.getData().getDouble("pseudocount"), 0);
		assertTrue(result.getSummary(), result.getSummary().contains("1 case per cell of smoothing"));
		// with a prior it is not used, and the result does not name one
		ok("undo", null);
		result = okResult("fit_cpts", "{'prior_weight': 2}");
		assertFalse(result.getData().has("pseudocount"));
	}

	/** 0 or less, or a pseudocount next to a prior, is refused before the learner runs. */
	@Test
	public void fitCptsRefusesABadPseudocount() {
		buildModel();
		ok("load_data", "{'columns': ['A', 'B'], 'rows': [['yes', 'high']]}");
		fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", "{'pseudocount': 0}");
		fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", "{'pseudocount': -1}");
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "fit_cpts", "{'pseudocount': 0.5, 'prior_weight': 2}");
		assertTrue(e.getMessage(), e.getMessage().contains("prior_weight 0"));
		assertEquals(-1, learner.lastPseudocount, 0);
		assertEquals(0.5f, cell(session.getNetwork(), "A", 0), 1e-6);
	}

	/**
	 * A learner written before #2451 (only the four-argument fit) keeps working with the default
	 * pseudocount and refuses another one, so the caller is told rather than smoothed silently.
	 */
	@Test
	public void anOlderLearnerTakesOnlyAddOne() throws Exception {
		final double[] weight = { -1 };
		DataLearner older = new DataLearner() {
			public List<String> getAlgorithms() {
				return Arrays.asList("Only");
			}

			public Learned learn(DataTable data, Request request, BooleanSupplier cancelled) {
				throw new UnsupportedOperationException();
			}

			public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight,
					BooleanSupplier cancelled) {
				weight[0] = priorWeight;
				return new JSONObject().put("fitted", new JSONArray());
			}
		};
		BooleanSupplier never = () -> false;
		older.fit(null, null, 0, 1, never);
		assertEquals(0, weight[0], 0);
		older.fit(null, null, 3, 1e-6, never); // a prior: the pseudocount is not used
		assertEquals(3, weight[0], 0);
		try {
			older.fit(null, null, 0, 1e-6, never);
			fail("an older learner smoothed with 1e-6");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("one case per cell"));
		}
	}

	/** Inside a batch, fit_cpts joins the batch's undo step. */
	@Test
	public void fitCptsInsideBatch() {
		buildModel();
		ok("load_data", "{'columns': ['A'], 'rows': [['yes']]}");
		ok("batch", "{'actions': [{'action': 'fit_cpts'}, {'action': 'set_cpt', 'args': {'node': 'A', "
				+ "'probabilities': [0.1, 0.9]}}]}");
		assertEquals(0.1f, cell(session.getNetwork(), "A", 0), 1e-6);
		ok("undo", null);
		assertEquals(0.5f, cell(session.getNetwork(), "A", 0), 1e-6);
	}

	/** Past the limit: timeout, the session unchanged, busy until the learner ends (D3). */
	@Test(timeout = 20000)
	public void timeoutThenBusy() throws Exception {
		buildModel();
		ok("load_data", "{'columns': ['A', 'B'], 'rows': [['yes', 'high'], ['no', 'low']]}");
		session.setLearnTimeoutSeconds(1);
		learner.hang = true;
		learner.ignoreCancel = true;
		long start = System.nanoTime();
		ActionException e = fails(ActionException.TIMEOUT, "fit_cpts", null);
		assertTrue((System.nanoTime() - start) / 1e9 < 10);
		assertNotNull(e.getHint());
		assertEquals(0.5f, cell(session.getNetwork(), "A", 0), 1e-6);
		// the abandoned learner still runs: learning calls wait, the others work
		fails(ActionException.BUSY, "learn_network", null);
		ok("query", null);
		learner.ignoreCancel = false;
		assertTrue(learner.stopped.await(5, TimeUnit.SECONDS));
		Thread.sleep(200);
		learner.hang = false;
		ok("fit_cpts", null);
		assertEquals(0.75f, cell(session.getNetwork(), "A", 0), 1e-6);
	}

	/** A learner that honours the flag stops, and the network is the one before the call. */
	@Test(timeout = 20000)
	public void timeoutCancelsLearnNetwork() throws Exception {
		buildModel();
		ProbabilisticNetwork before = session.getNetwork();
		loadSmokers();
		session.setLearnTimeoutSeconds(1);
		learner.hang = true;
		fails(ActionException.TIMEOUT, "learn_network", null);
		assertTrue(learner.stopped.await(5, TimeUnit.SECONDS));
		assertSame(before, session.getNetwork());
	}

	/** The copy fit_cpts gives the learner lines up cell by cell with the original. */
	@Test
	public void copyKeepsTables() {
		buildModel();
		ok("set_cpt", "{'node': 'B', 'rows': [{'given': {'A': 'yes'}, 'probabilities': [0.2, 0.8]},"
				+ "{'given': {'A': 'no'}, 'probabilities': [0.6, 0.4]}]}");
		ProbabilisticNetwork net = session.getNetwork();
		Map<Node, Node> copyOf = new IdentityHashMap<Node, Node>();
		ProbabilisticNetwork copy = LearningActions.copy(net, copyOf);
		assertEquals(net.getNodeCount(), copy.getNodeCount());
		assertEquals(1, copy.getEdges().size());
		for (int i = 0; i < 4; i++) {
			assertEquals(cell(net, "B", i), cell(copy, "B", i), 0);
		}
		// changing the copy leaves the original alone
		((ProbabilisticNode) copy.getNode("B")).getProbabilityFunction().setValue(0, 0.99f);
		assertEquals(0.2f, cell(net, "B", 0), 1e-6);
	}

	// ---------------------------------------------------------------- load_data from a file (#1089)

	private File allowed;

	/** An allowed folder for this session, with the given files (name, then UTF-8 text). */
	private File allow(String... namesAndTexts) throws Exception {
		allowed = folder.newFolder("allowed");
		session.setFileAccess(FileAccess.within(Collections.singletonList(allowed)));
		for (int i = 0; i < namesAndTexts.length; i += 2) {
			write(namesAndTexts[i], namesAndTexts[i + 1].getBytes(StandardCharsets.UTF_8));
		}
		return allowed;
	}

	private File write(String name, byte[] bytes) throws Exception {
		File file = new File(allowed, name);
		Files.write(file.toPath(), bytes);
		return file;
	}

	/** A .csv file is RFC 4180 with a header row; other files are UnBBayes' whitespace text format. */
	@Test
	public void loadDataReadsCsvAndTextFiles() throws Exception {
		allow("visits.csv", "\uFEFFA, Place\r\nyes,\"Rio, RJ\"\r\n\r\nno,\r\n?,Bras\u00edlia\r\n",
				"chest.txt", "% the learning plug-in's format\nAsia   Smoker\tXRay\nvisit  yes\tabnormal % a case\n"
						+ "no_visit\t no normal\n\n");
		JSONObject csv = ok("load_data", "{'path': 'visits.csv'}");
		DataTable visits = session.getDatasets().get("data");
		assertEquals(Arrays.asList("A", "Place"), visits.getColumns());
		assertEquals(3, visits.size());
		assertEquals(Arrays.asList("Rio, RJ", "Bras\u00edlia"), visits.getStates(1));
		assertEquals(2, csv.getInt("missing"));
		assertEquals(new File(allowed, "visits.csv").getCanonicalPath(), new File(csv.getString("path")).getCanonicalPath());

		ActionResult text = okResult("load_data", "{'path': 'chest.txt', 'name': 'chest'}");
		DataTable chest = session.getDatasets().get("chest");
		assertEquals(Arrays.asList("Asia", "Smoker", "XRay"), chest.getColumns());
		assertEquals(2, chest.size());
		assertEquals(Arrays.asList("abnormal", "normal"), chest.getStates(2));
		assertTrue(text.getSummary(), text.getSummary().startsWith("Loaded chest from chest.txt: 2 rows of 3 variables"));
	}

	/** Extra missing-value markers, for inline rows and files alike. */
	@Test
	public void loadDataMissingMarkers() throws Exception {
		allow("m.csv", "A,B\n-99,x\nNA,y\nz,-99\n");
		ok("load_data", "{'path': 'm.csv', 'missing': ['-99', 'NA']}");
		DataTable data = session.getDatasets().get("data");
		assertEquals(Collections.singletonList("z"), data.getStates(0));
		assertEquals(3, data.getMissingCount());
		ok("load_data", "{'columns': ['A'], 'rows': [['NA'], ['b'], [-99]], 'missing': ['-99', 'NA']}");
		assertEquals(2, session.getDatasets().get("data").getMissingCount());
	}

	/** Exactly one of rows and path; columns only with rows; files only in the allowed folders. */
	@Test
	public void loadDataFromAFileChecksItsArguments() throws Exception {
		File outside = folder.newFolder("outside");
		Files.write(new File(outside, "d.csv").toPath(), "A\nx\n".getBytes(StandardCharsets.UTF_8));
		allow("d.csv", "A\nx\n");
		fails(ActionException.PATH_NOT_ALLOWED, "load_data", "{'path': '" + new File(outside, "d.csv").getPath() + "'}");
		fails(ActionException.PATH_NOT_ALLOWED, "load_data", "{'path': '../outside/d.csv'}");
		fails(ActionException.IO_ERROR, "load_data", "{'path': 'missing.csv'}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'd.csv', 'columns': ['A'], 'rows': [['x']]}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'd.csv', 'columns': ['A']}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'rows': [['x']]}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'name': 'x'}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'file': 'd.csv'}");
		assertTrue(session.getDatasets().isEmpty());
		ok("load_data", "{'path': 'd.csv'}");
	}

	/** A file that is not what its format says fails with a typed error naming the line, not a value. */
	@Test
	public void loadDataRefusesBadFiles() throws Exception {
		allow("short.csv", "A,B\nx,y\nsecret\n", "open.csv", "A,B\nx,\"y\n", "short.txt", "A B\nx y\n\nsecret\n",
				"empty.csv", "\n\n", "dup.csv", "A,A\nx,y\n");
		write("latin1.csv", new byte[] { 'A', '\n', (byte) 0xe9, '\n' });
		ActionException e = fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'short.csv'}");
		assertTrue(e.getMessage(), e.getMessage().contains("line 3") && !e.getMessage().contains("secret"));
		e = fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'short.txt'}");
		assertTrue(e.getMessage(), e.getMessage().contains("line 4") && !e.getMessage().contains("secret"));
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'open.csv'}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'empty.csv'}");
		fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'dup.csv'}");
		e = fails(ActionException.INVALID_ARGUMENTS, "load_data", "{'path': 'latin1.csv'}");
		assertNotNull(e.getHint());
		assertTrue(session.getDatasets().isEmpty());
	}

	/** The file size, rows and columns limits hold for files, checked while reading. */
	@Test
	public void loadDataFileLimits() throws Exception {
		allow("d.csv", "A,B,C\nx,y,z\nx,y,z\nx,y,z\n");
		session.setMaxDataFileBytes(10);
		fails(ActionException.TOO_LARGE, "load_data", "{'path': 'd.csv'}");
		session.setMaxDataFileBytes(NetworkSession.DEFAULT_MAX_DATA_FILE_BYTES);
		session.setMaxDataRows(2);
		fails(ActionException.TOO_LARGE, "load_data", "{'path': 'd.csv'}");
		session.setMaxDataRows(3);
		session.setMaxDataVariables(2);
		fails(ActionException.TOO_LARGE, "load_data", "{'path': 'd.csv'}");
		session.setMaxDataVariables(3);
		session.setMaxDataCells(8);
		fails(ActionException.TOO_LARGE, "load_data", "{'path': 'd.csv'}");
		session.setMaxDataCells(9);
		assertEquals(3, ok("load_data", "{'path': 'd.csv'}").getInt("rows"));
	}
}
