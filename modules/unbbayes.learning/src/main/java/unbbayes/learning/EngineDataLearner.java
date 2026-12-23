package unbbayes.learning;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.logging.Logger;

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
 * {@link LearningCancelledException}. {@code getSearchSeconds} is new in core 4.51.0, and Learning 1.17.0
 * builds and runs on core 4.50.0, so it is read through {@link SearchSecondsBridge} (#2650): on core
 * 4.50.0 the search has no deadline, as that core's {@code learn_network} takes no time limit.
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
		double limit = SEARCH_SECONDS.read(request);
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

	/** The search time limit of a request, on whichever core this runs (#2650). */
	static final SearchSecondsBridge SEARCH_SECONDS = new SearchSecondsBridge(DataLearner.Request.class);

	/**
	 * Reads {@code DataLearner.Request.getSearchSeconds()} by reflection, the one place in Learning that
	 * does (#2650). The method is new in core 4.51.0 (#1090, #2481), but Learning 1.17.0 pins core 4.50.0
	 * ({@code unbbayes.core.release}) and is compiled against it in its release build, where a direct call
	 * does not compile. The method is looked up once, when the class loads, and the answer is kept.
	 * <ul>
	 * <li>Present (core 4.51.0 or later): the request's limit, as given.</li>
	 * <li>Absent (core 4.50.0): no limit. That core cannot carry one: its {@code Request} has no time
	 * argument, and its only maker, the core's {@code learn_network}, takes no {@code time_limit_seconds}.
	 * The first such read logs once that the limit needs core 4.51.0 or later, so it is not silent.</li>
	 * <li>A getter that throws, cannot be called or does not return {@code double} is an error: never a quiet
	 * "no limit".</li>
	 * </ul>
	 * Remove this class, and call {@code request.getSearchSeconds()} directly, when Learning's core pin
	 * moves to a release that has it (#2656).
	 */
	static final class SearchSecondsBridge {

		/** What the log says when the core has no limit to give. */
		static final String NO_LIMIT_ON_THIS_CORE = "this UnBBayes core has no search time limit for learn_network: "
				+ "it needs UnBBayes core 4.51.0 or later, so the structure search runs with no deadline";

		private static final Logger LOGGER = Logger.getLogger(EngineDataLearner.class.getName());

		private final Method getter;
		/** Why the getter cannot be used although it exists (a wrong return type), or null. */
		private final String unusable;
		private final AtomicBoolean logged = new AtomicBoolean();

		/** @param requestClass {@code DataLearner.Request}, or a stand-in in tests */
		SearchSecondsBridge(Class<?> requestClass) {
			Method found;
			try {
				found = requestClass.getMethod("getSearchSeconds");
			} catch (NoSuchMethodException e) {
				found = null; // core 4.50.0: absent
			}
			getter = found;
			// a getter of another type is not core 4.50.0: an error when read, never "no limit" (not thrown
			// here, where it would break the class's loading and so every learning action)
			unusable = found != null && found.getReturnType() != double.class
					? requestClass.getName() + ".getSearchSeconds() returns " + found.getReturnType().getName()
							+ ", not double"
					: null;
		}

		/** @return whether this core's request has the limit (a getter of the wrong type counts as present) */
		boolean present() {
			return getter != null;
		}

		/**
		 * @param request the request ({@code DataLearner.Request}, or the stand-in class given above)
		 * @return its search time limit in seconds, 0 for none
		 */
		double read(Object request) {
			if (getter == null) {
				if (logged.compareAndSet(false, true)) {
					LOGGER.info(NO_LIMIT_ON_THIS_CORE);
				}
				return 0;
			}
			if (unusable != null) {
				throw new IllegalStateException(unusable);
			}
			try {
				return (Double) getter.invoke(request);
			} catch (InvocationTargetException e) {
				Throwable cause = e.getCause();
				if (cause instanceof RuntimeException) {
					throw (RuntimeException) cause;
				}
				if (cause instanceof Error) {
					throw (Error) cause;
				}
				throw new IllegalStateException("DataLearner.Request.getSearchSeconds() failed", cause);
			} catch (IllegalAccessException e) {
				throw new IllegalStateException("DataLearner.Request.getSearchSeconds() cannot be called", e);
			}
		}
	}

	private static void stopIfCancelled(BooleanSupplier cancelled) {
		if (cancelled.getAsBoolean() || Thread.currentThread().isInterrupted()) {
			throw new LearningCancelledException();
		}
	}
}
