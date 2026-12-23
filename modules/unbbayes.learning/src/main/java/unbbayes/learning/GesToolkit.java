package unbbayes.learning;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

import unbbayes.learning.constraint.PCStable;
import unbbayes.learning.constraint.Pdag;
import unbbayes.learning.search.GreedyEquivalenceSearch;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Runs greedy equivalence search ({@link GreedyEquivalenceSearch}, issue #830) on the variables and
 * data of the learning window and of {@link TextModeLearningToolkit}: the algorithms {@code GES} and
 * {@code GES_DAG} of {@link AlgorithmController.SCORING_ALGORITHMS}.
 * <p>
 * Every metric of {@link AlgorithmController.METRICS} works, scored as {@link ScoringToolkit} scores
 * it (MDL, BDEU, BIC and AIC are score equivalent, as GES assumes). The variables' current
 * parents, such as arcs set with the learning window's Relations button, become required arcs, added
 * to any {@link StructureConstraints}; GES starts from them. Each variable's
 * {@link LearningNode#getNumMaxParents()} limits its parents.
 * <p>
 * {@code GES} returns the equivalence class: an undirected edge becomes a pair of mutual parents,
 * the way CBL-B and PC-stable return them. {@code GES_DAG} returns one DAG of the class. If that
 * DAG cannot keep the class (only possible with constraints), a warning is logged.
 * <p>
 * The parameter may set {@code maxMoves=N}, a limit on the Insert, Delete and Turn steps, and
 * {@code turning=0} for Chickering's two phases without the turning phase (#1091; on by default);
 * empty or a lone number (the old default "1") means no limit and the turning phase.
 */
public class GesToolkit {

	private static final Logger LOGGER = Logger.getLogger(GesToolkit.class.getName());

	private final GreedyEquivalenceSearch.Result result;
	private final Pdag graph;

	/**
	 * Runs GES and stores the result in the variables' parent lists.
	 *
	 * @param extendToDag true for one DAG of the class, false for the class (undirected edges as
	 *        mutual parents).
	 * @param variables the variables; their parent lists receive the result.
	 * @param dataBase the data, one row per case.
	 * @param vector how many times each row repeats, if compacted.
	 * @param caseNumber number of cases.
	 * @param metric a {@link AlgorithmController.METRICS} name, e.g. "BIC" or "BDEU:10".
	 * @param param {@code maxMoves=N} and {@code turning=0|1}, separated as {@link LocalSearchToolkit#parseOptions}
	 *        takes them, or empty.
	 * @param compacted whether {@code vector} holds row counts.
	 * @param constraints required and forbidden arcs and an order; null for none.
	 * @throws IllegalArgumentException if the parameter or the constraints are invalid.
	 */
	public GesToolkit(boolean extendToDag, List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted, StructureConstraints constraints) {
		this(extendToDag, variables, dataBase, vector, caseNumber, metric, param, compacted, constraints, null);
	}

	/**
	 * Runs GES with a time budget (issue #1090): when its deadline passes, GES keeps the class its last
	 * finished step left ({@code getResult().isStoppedEarly()}).
	 *
	 * @param budget the time budget and cancel switch; null for unlimited.
	 * @see #GesToolkit(boolean, List, int[][], int[], long, String, String, boolean, StructureConstraints)
	 */
	public GesToolkit(boolean extendToDag, List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted, StructureConstraints constraints, LearningBudget budget) {
		Boolean turning = turningOption(param);
		Map<String, Long> options = LocalSearchToolkit.parseOptions(withoutTurning(param));
		for (String key : options.keySet()) {
			if (!"maxmoves".equals(key)) {
				throw new IllegalArgumentException("GES takes only the options maxMoves=N and turning=0|1, not " + key);
			}
		}
		LocalSearchToolkit.ToolkitScore score = new LocalSearchToolkit.ToolkitScore(variables, dataBase, vector,
				caseNumber, metric, compacted);
		GreedyEquivalenceSearch ges = new GreedyEquivalenceSearch(score)
				.setConstraints(withCurrentParents(variables, constraints)).setBudget(budget);
		if (options.containsKey("maxmoves")) {
			ges.setMaxSteps(options.get("maxmoves").intValue());
		}
		if (turning != null) {
			ges.setTurning(turning);
		}
		for (int i = 0; i < variables.size(); i++) {
			ges.setMaxParents(i, Math.max(0, ((LearningNode) variables.get(i)).getNumMaxParents()));
		}
		result = ges.search();
		Pdag learned = result.getCpdag();
		if (extendToDag) {
			Pdag.DagExtension extension = learned.toDag();
			if (!extension.isConsistent()) {
				LOGGER.log(Level.WARNING, "GES_DAG: the learned graph has no consistent DAG extension: {0}",
						extension.getWarnings());
			}
			learned = extension.getDag();
		}
		graph = learned;
		for (Node variable : variables) {
			variable.getParents().clear();
		}
		PCStable.applyTo(learned, variables);
	}

	/** The separators between options, as {@link LocalSearchToolkit#parseOptions} splits them. */
	private static final String OPTION_SEPARATORS = "[,;\\s]+";

	/**
	 * Reads GES's own option, {@code turning=0} or {@code turning=1} (#1091). It is read here and
	 * not by {@link LocalSearchToolkit#parseOptions}, whose keys belong to hill climbing and tabu.
	 *
	 * @return false or true when the parameter sets it, null when it does not
	 * @throws IllegalArgumentException if its value is not 0 or 1
	 */
	static Boolean turningOption(String param) {
		Boolean found = null;
		if (param == null) {
			return null;
		}
		for (String option : param.trim().split(OPTION_SEPARATORS)) {
			int equals = option.indexOf('=');
			if (equals > 0 && "turning".equals(option.substring(0, equals).trim().toLowerCase(Locale.ROOT))) {
				String value = option.substring(equals + 1).trim();
				if (!"0".equals(value) && !"1".equals(value)) {
					throw new IllegalArgumentException("turning must be 0 or 1, not " + value);
				}
				found = "1".equals(value);
			}
		}
		return found;
	}

	/** @return the parameter without its turning option, for {@link LocalSearchToolkit#parseOptions} */
	static String withoutTurning(String param) {
		if (param == null) {
			return null;
		}
		StringBuilder rest = new StringBuilder();
		for (String option : param.trim().split(OPTION_SEPARATORS)) {
			int equals = option.indexOf('=');
			boolean isTurning = equals > 0
					&& "turning".equals(option.substring(0, equals).trim().toLowerCase(Locale.ROOT));
			if (!isTurning && !option.isEmpty()) {
				rest.append(rest.length() == 0 ? "" : ",").append(option);
			}
		}
		return rest.toString();
	}

	/**
	 * @return the constraints plus one required arc for each current parent, or the constraints
	 *         themselves when no variable has parents
	 */
	static StructureConstraints withCurrentParents(List<Node> variables, StructureConstraints constraints) {
		boolean anyParent = false;
		for (Node variable : variables) {
			anyParent |= !variable.getParents().isEmpty();
		}
		if (!anyParent) {
			return constraints;
		}
		StructureConstraints merged = new StructureConstraints();
		if (constraints != null) {
			for (String[] arc : constraints.getRequiredArcs()) {
				merged.require(arc[0], arc[1]);
			}
			for (String[] arc : constraints.getForbiddenArcs()) {
				merged.forbid(arc[0], arc[1]);
			}
			for (List<String> tier : constraints.getTiers()) {
				merged.addTier(tier);
			}
		}
		for (Node variable : variables) {
			for (Node parent : variable.getParents()) {
				merged.require(parent.getName(), variable.getName());
			}
		}
		return merged;
	}

	/** @return what the search found, with its score trace. */
	public GreedyEquivalenceSearch.Result getResult() {
		return result;
	}

	/** @return the graph written to the variables: the CPDAG, or its DAG extension. */
	public Pdag getGraph() {
		return graph;
	}
}
