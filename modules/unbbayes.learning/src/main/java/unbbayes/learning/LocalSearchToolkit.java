package unbbayes.learning;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import unbbayes.learning.score.CachedDecomposableScore;
import unbbayes.learning.search.HillClimbingSearch;
import unbbayes.learning.search.LocalSearch;
import unbbayes.learning.search.SearchResult;
import unbbayes.learning.search.TabuSearch;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Runs the searches of {@link unbbayes.learning.search} (tabu search, and hill climbing with random
 * restarts) on the variables and data of the learning window and of {@link TextModeLearningToolkit}
 * (issue #829). Every metric of {@link AlgorithmController.METRICS} works, scored as
 * {@link ScoringToolkit} scores it (so missing values are handled the same way), with a cache per
 * family. Like the other algorithms, it starts from the variables' parent lists and writes the result
 * back into them; each variable's {@link LearningNode#getNumMaxParents()} limits its parents.
 * <p>
 * The algorithm's parameter is a list of {@code key=value} options separated by commas or spaces,
 * e.g. {@code "tabu=10, maxNoImprovement=20"} or {@code "restarts=10, perturb=3, seed=1"}:
 * <ul>
 * <li>{@code tabu}: the tabu list's length (tabu search; default 10);</li>
 * <li>{@code maxNoImprovement}: moves without a new best before tabu search stops (default 10);</li>
 * <li>{@code restarts}: random restarts of hill climbing (default 0);</li>
 * <li>{@code perturb}: random moves per restart (default 1);</li>
 * <li>{@code seed}: the random seed of the restarts (default 0);</li>
 * <li>{@code maxMoves}: a limit on the moves (default {@value LocalSearch#DEFAULT_MAX_MOVES}).</li>
 * </ul>
 */
public class LocalSearchToolkit {

	/** The option keys {@link #parseOptions(String)} accepts, in lower case. */
	static final List<String> OPTION_KEYS = Arrays.asList("tabu", "maxnoimprovement", "restarts", "perturb",
			"seed", "maxmoves");

	private final SearchResult result;

	/**
	 * Runs a search and stores the result in the variables' parent lists.
	 *
	 * @param tabu true for tabu search, false for hill climbing with restarts.
	 * @param variables the variables; their parent lists hold the start and receive the result.
	 * @param dataBase the data, one row per case.
	 * @param vector how many times each row repeats, if compacted.
	 * @param caseNumber number of cases.
	 * @param metric a {@link AlgorithmController.METRICS} name, e.g. "BIC" or "BDEU:10".
	 * @param param the options; null or empty for the defaults.
	 * @param compacted whether {@code vector} holds row counts.
	 * @param constraints required and forbidden arcs and an order; null for none.
	 * @throws IllegalArgumentException if an option or the constraints are invalid.
	 */
	public LocalSearchToolkit(boolean tabu, List<Node> variables, int[][] dataBase, int[] vector, long caseNumber,
			String metric, String param, boolean compacted, StructureConstraints constraints) {
		Map<String, Long> options = parseOptions(param);
		ToolkitScore score = new ToolkitScore(variables, dataBase, vector, caseNumber, metric, compacted);
		LocalSearch<?> search;
		if (tabu) {
			TabuSearch tabuSearch = new TabuSearch(score);
			if (options.containsKey("tabu")) {
				tabuSearch.setTabuSize(options.get("tabu").intValue());
			}
			if (options.containsKey("maxnoimprovement")) {
				tabuSearch.setMaxNoImprovement(options.get("maxnoimprovement").intValue());
			}
			search = tabuSearch;
		} else {
			HillClimbingSearch climb = new HillClimbingSearch(score);
			if (options.containsKey("restarts")) {
				climb.setRestarts(options.get("restarts").intValue());
			}
			if (options.containsKey("perturb")) {
				climb.setPerturbation(options.get("perturb").intValue());
			}
			if (options.containsKey("seed")) {
				climb.setSeed(options.get("seed"));
			}
			search = climb;
		}
		if (options.containsKey("maxmoves")) {
			search.setMaxMoves(options.get("maxmoves").intValue());
		}
		int[][] start = new int[variables.size()][];
		for (int i = 0; i < variables.size(); i++) {
			LearningNode variable = (LearningNode) variables.get(i);
			search.setMaxParents(i, Math.max(0, variable.getNumMaxParents()));
			List<Node> parents = variable.getParents();
			start[i] = new int[parents.size()];
			for (int p = 0; p < parents.size(); p++) {
				int index = variables.indexOf(parents.get(p));
				if (index < 0) {
					throw new IllegalArgumentException(parents.get(p).getName() + " is a parent of "
							+ variable.getName() + " but not a variable to learn");
				}
				start[i][p] = index;
			}
		}
		search.setStart(start).setConstraints(constraints);
		result = search.search();
		int[][] learned = result.getParents();
		for (int i = 0; i < variables.size(); i++) {
			ArrayList<Node> parents = variables.get(i).getParents();
			parents.clear();
			for (int parent : learned[i]) {
				parents.add(variables.get(parent));
			}
		}
	}

	/** @return what the search found, with its score trace. */
	public SearchResult getResult() {
		return result;
	}

	/**
	 * @param param {@code key=value} options separated by commas, semicolons or spaces; keys ignore
	 *        case. Null, empty, or a lone number (the old default parameter "1") mean no options.
	 * @return the options by lower-case key.
	 * @throws IllegalArgumentException for an unknown key or a value that is not a whole number.
	 */
	static Map<String, Long> parseOptions(String param) {
		Map<String, Long> options = new HashMap<String, Long>();
		if (param == null || param.trim().isEmpty() || param.trim().matches("[-+0-9.eE]+")) {
			return options;
		}
		for (String option : param.trim().split("[,;\\s]+")) {
			int equals = option.indexOf('=');
			String key = (equals < 0 ? option : option.substring(0, equals)).trim().toLowerCase(Locale.ROOT);
			if (equals < 0 || !OPTION_KEYS.contains(key)) {
				throw new IllegalArgumentException("Unknown search option " + option + "; use key=value with keys "
						+ "tabu, maxNoImprovement, restarts, perturb, seed, maxMoves");
			}
			try {
				options.put(key, Long.parseLong(option.substring(equals + 1).trim()));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException("Not a whole number in search option " + option, e);
			}
		}
		return options;
	}

	/**
	 * @param param an algorithm parameter.
	 * @return whether it holds {@code key=value} search options, so hill climbing should run here and
	 *         not in the old {@link HillClimbing} class.
	 */
	static boolean hasOptions(String param) {
		return !parseOptions(param).isEmpty();
	}

	/**
	 * The metrics of {@link ScoringToolkit} behind {@link unbbayes.learning.score.DecomposableScore},
	 * with the cache of {@link CachedDecomposableScore}.
	 */
	static final class ToolkitScore extends CachedDecomposableScore {

		private final Scorer scorer;
		private final List<Node> variables;
		private final String metric;

		ToolkitScore(List<Node> variables, int[][] dataBase, int[] vector, long caseNumber, String metric,
				boolean compacted) {
			this.variables = variables;
			this.metric = metric;
			this.scorer = new Scorer(dataBase, vector, caseNumber, metric, compacted);
		}

		@Override
		protected double computeFamilyScore(int child, int[] sortedParents) {
			ArrayList<Node> parents = new ArrayList<Node>(sortedParents.length);
			for (int parent : sortedParents) {
				parents.add(variables.get(parent));
			}
			return scorer.family((LearningNode) variables.get(child), parents);
		}

		@Override
		public int getVariableCount() {
			return variables.size();
		}

		@Override
		public String getVariableName(int variable) {
			return variables.get(variable).getName();
		}

		@Override
		public String getName() {
			return metric;
		}
	}

	/** Gives access to {@link ScoringToolkit#getG}. */
	private static final class Scorer extends ScoringToolkit {
		Scorer(int[][] dataBase, int[] vector, long caseNumber, String metric, boolean compacted) {
			this.dataBase = dataBase;
			this.vector = vector;
			this.caseNumber = caseNumber;
			this.compacted = compacted;
			setMetric(metric);
		}

		double family(LearningNode child, ArrayList<Node> parents) {
			return getG(child, parents);
		}
	}
}
