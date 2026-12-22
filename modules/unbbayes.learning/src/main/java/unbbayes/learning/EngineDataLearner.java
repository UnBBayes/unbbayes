package unbbayes.learning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.DataLearner;
import unbbayes.actions.DataTable;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;

/**
 * The Learning engine behind the core's learning actions, {@code load_data}, {@code learn_network}
 * and {@code fit_cpts} (issue #1088; design {@code docs/design/mcp-learning.md}). It is named in
 * {@code META-INF/services/unbbayes.actions.DataLearner}, so the core's
 * {@code ActionRegistry.standard()} finds it whenever this jar is on the class path. It uses no
 * window.
 * <ul>
 * <li><b>Structure:</b> one of the searches that take background knowledge
 * ({@link StructureConstraints}): GES (the default, as in Tools &gt; Learning since 1.15.0; run as
 * GES_DAG, so every edge of the equivalence class it finds is oriented), hill
 * climbing, tabu, MMHC or K2, each scored with BIC, on the rows that have no missing value.</li>
 * <li><b>Tables:</b> {@link ParameterFitter} on every row, with EM for the missing values and
 * add-one smoothing (one case per cell, as Tools &gt; Learning), so no probability is 0 for want of
 * a case.</li>
 * </ul>
 * The search gets a {@link LearningBudget} from {@link Request#getSearchSeconds()} (#1090): when it runs
 * out, every search keeps the best structure it has, and the report says {@code "stoppedEarly": true}.
 * The action's cancel comes with an interrupt of the thread, which stops the search with
 * {@link LearningCancelledException}. {@code getSearchSeconds} is new in core 4.51.0: on an older core
 * the search has no deadline (see {@link #searchSeconds(DoubleSupplier)}).
 */
public class EngineDataLearner implements DataLearner {

	/** The searches, the default first; each applies {@link StructureConstraints}. */
	static final List<String> ALGORITHMS = Collections.unmodifiableList(Arrays.asList(
			AlgorithmController.SCORING_ALGORITHMS.GES.name(), AlgorithmController.SCORING_ALGORITHMS.HillClimbing.name(),
			AlgorithmController.SCORING_ALGORITHMS.Tabu.name(), AlgorithmController.SCORING_ALGORITHMS.MMHC.name(),
			AlgorithmController.SCORING_ALGORITHMS.K2.name()));

	/** The score every search uses. */
	static final String METRIC = AlgorithmController.METRICS.BIC.name();

	public List<String> getAlgorithms() {
		return ALGORITHMS;
	}

	public Learned learn(DataTable data, Request request, BooleanSupplier cancelled) throws Exception {
		String algorithm = request.getAlgorithm() == null ? ALGORITHMS.get(0) : request.getAlgorithm();
		if (!ALGORITHMS.contains(algorithm)) {
			throw new IllegalArgumentException("no algorithm named " + algorithm + "; use one of " + ALGORITHMS);
		}
		List<String> columns = data.getColumns();
		List<Node> variables = new ArrayList<Node>();
		for (int c = 0; c < columns.size(); c++) {
			LearningNode node = new LearningNode(columns.get(c), c);
			node.setParticipa(true);
			node.removeStates();
			for (String state : data.getStates(c)) {
				node.appendState(state);
			}
			variables.add(node);
		}
		// the search counts complete rows; the tables below use every row
		List<String[]> complete = data.completeRows();
		int[][] matrix = new int[complete.size()][columns.size()];
		for (int r = 0; r < matrix.length; r++) {
			String[] row = complete.get(r);
			for (int c = 0; c < row.length; c++) {
				matrix[r][c] = data.getStates(c).indexOf(row[c]);
			}
		}
		int[] repetitions = new int[matrix.length];
		Arrays.fill(repetitions, 1);

		StructureConstraints constraints = new StructureConstraints();
		for (String[] arc : request.getRequiredArcs()) {
			constraints.require(arc[0], arc[1]);
		}
		for (String[] arc : request.getForbiddenArcs()) {
			constraints.forbid(arc[0], arc[1]);
		}
		if (!request.getOrder().isEmpty()) {
			constraints.setOrder(request.getOrder());
		}
		stopIfCancelled(cancelled);
		long start = System.nanoTime();
		// GES finds an equivalence class, whose undirected edges would read as two-way arcs: the
		// network needs every edge oriented, so GES runs as GES_DAG (#830)
		String search = AlgorithmController.SCORING_ALGORITHMS.GES.name().equals(algorithm)
				? AlgorithmController.SCORING_ALGORITHMS.GES_DAG.name()
				: algorithm;
		// the searches stop at the deadline with what they have; the action's cancel comes with an
		// interrupt of this thread, which cancels them (#1687)
		double limit = searchSeconds(() -> request.getSearchSeconds());
		LearningBudget budget = limit > 0 ? LearningBudget.ofSeconds(limit) : LearningBudget.unlimited();
		// throws IllegalArgumentException for constraints that contradict each other
		AlgorithmController run = new AlgorithmController(variables, matrix, repetitions, matrix.length,
				new String[] { AlgorithmController.PARADIGMS.Scoring.name(), search, METRIC, "" }, false, constraints,
				budget);
		double searchSeconds = (System.nanoTime() - start) / 1e9;
		stopIfCancelled(cancelled);

		ProbabilisticNetwork net = new ProbabilisticNetwork(data.getName());
		List<ProbabilisticNode> nodes = new ArrayList<ProbabilisticNode>();
		for (int c = 0; c < columns.size(); c++) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(columns.get(c));
			node.setDescription(columns.get(c));
			for (String state : data.getStates(c)) {
				node.appendState(state);
			}
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			nodes.add(node);
		}
		for (int c = 0; c < columns.size(); c++) {
			for (Node parent : variables.get(c).getParents()) {
				try {
					net.addEdge(new Edge(nodes.get(((LearningNode) parent).getPos()), nodes.get(c)));
				} catch (InvalidParentException e) {
					throw new IllegalStateException(e);
				}
			}
		}
		ParameterFitter.Report fitted = new ParameterFitter(net).fit(columns.toArray(new String[0]), data.getRows(),
				null);
		stopIfCancelled(cancelled);
		JSONObject report = new JSONObject().put("algorithm", algorithm).put("search", search).put("score", METRIC)
				.put("rowsForStructure", complete.size()).put("searchSeconds", Math.round(searchSeconds * 1000) / 1000.0)
				.put("searchTimeLimitSeconds", limit).put("stoppedEarly", run.isStoppedEarly())
				.put("prior", "add-one (one case per cell)");
		describe(fitted, report);
		return new Learned(net, report);
	}

	public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight, BooleanSupplier cancelled)
			throws Exception {
		return fit(network, data, priorWeight, 1, cancelled);
	}

	/**
	 * Fits with {@code pseudocount} cases per cell when there is no prior (issue #2451): 1 is
	 * add-one smoothing, as Tools &gt; Learning; {@code 1e-6} is near maximum likelihood, as the
	 * MCP eval's EvalKit fits. With a prior the pseudocount is not used.
	 */
	@Override
	public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight, double pseudocount,
			BooleanSupplier cancelled) throws Exception {
		if (!(pseudocount > 0) || Double.isInfinite(pseudocount)) {
			// 0 would leave a parent configuration the data never shows with no numbers at all
			throw new IllegalArgumentException("the pseudocount must be a number above 0, not " + pseudocount);
		}
		ParameterFitter fitter = new ParameterFitter(network);
		if (priorWeight > 0) {
			// the network's numbers are read before any is changed
			fitter.setPrior(network, priorWeight);
		} else {
			fitter.setUniformPrior(pseudocount);
		}
		stopIfCancelled(cancelled);
		ParameterFitter.Report fitted = fitter.fit(data.getColumns().toArray(new String[0]), data.getRows(), null);
		stopIfCancelled(cancelled);
		JSONObject report = new JSONObject();
		if (priorWeight > 0) {
			report.put("prior", "the current tables, worth " + priorWeight + " cases per row");
		} else {
			String exact = java.math.BigDecimal.valueOf(pseudocount).stripTrailingZeros().toPlainString();
			report.put("prior", pseudocount == 1 ? "add-one (one case per cell)"
					: "add-" + exact + " (" + exact + " cases per cell)");
			report.put("pseudocount", pseudocount);
		}
		describe(fitted, report);
		return report;
	}

	/** Copies what a fit did into {@code report}: fitted nodes, missing values, EM, prior notes. */
	private static void describe(ParameterFitter.Report fitted, JSONObject report) {
		report.put("fitted", new JSONArray(fitted.getFitted()))
				.put("rowsWithMissingValues", fitted.getRowsWithMissingValues());
		if (fitted.getRowsWithMissingValues() > 0) {
			report.put("emIterations", fitted.getEmIterations()).put("emConverged", fitted.isEmConverged());
		}
		if (!fitted.getPriorNotes().isEmpty()) {
			report.put("priorNotes", new JSONObject(fitted.getPriorNotes()));
		}
	}

	/**
	 * The search's time limit from the request, or 0 (no limit) on a core older than 4.51.0, whose
	 * {@code DataLearner.Request} has no {@code getSearchSeconds} (#1090): Learning 1.16.0 also runs on
	 * core 4.50.0, where the call would throw {@link NoSuchMethodError}. That core's
	 * {@code learn_network} takes no time limit, so no limit is lost.
	 *
	 * @param read reads the limit, as {@code () -> request.getSearchSeconds()}: a lambda, not a method
	 *            reference, so a missing method fails here when called and not where the lambda is made
	 */
	static double searchSeconds(DoubleSupplier read) {
		try {
			return read.getAsDouble();
		} catch (NoSuchMethodError e) {
			return 0;
		}
	}

	private static void stopIfCancelled(BooleanSupplier cancelled) {
		if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
			throw new LearningCancelledException();
		}
	}
}
