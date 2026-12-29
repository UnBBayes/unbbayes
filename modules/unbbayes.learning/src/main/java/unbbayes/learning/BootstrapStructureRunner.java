package unbbayes.learning;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bench.StructureMetrics;
import unbbayes.learning.bench.UnBBayesLearner;
import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.AveragedNetworkLearner;
import unbbayes.learning.bootstrap.BootstrapArcStrength;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * Bootstrap averaging for the learning window (issue #1863): the one place where the window's
 * "Average over bootstrap resamples" option turns into a run of {@link BootstrapArcStrength}, and
 * where its result goes back onto the window's variables.
 * <p>
 * A run learns a structure with the chosen score-based search (Tabu or HillClimbing, with the chosen
 * metric and parameter) on each of {@code resamples} resamples of the data, drawn with {@code seed},
 * and keeps the connections found in more than {@code threshold} of them
 * ({@link ArcStrengths#averagedNetwork(double)}). It gives the same network as
 * {@link AveragedNetworkLearner} over {@link UnBBayesLearner} with the same options. The defaults,
 * 50 resamples and threshold 0.5, are the learning benchmark's (tabu with BIC, 12 December 2026, #1080),
 * and seed 1 is {@link BootstrapArcStrength}'s.
 * <p>
 * The steps, in the order the window takes them:
 * <ol>
 * <li>{@link #parse(String, String, String)} reads and checks the options as typed;</li>
 * <li>{@link #countedDataset(List, int[][], int[], long, boolean)} makes the data, each compacted row
 * with its count;</li>
 * <li>{@link #baseLearner(String[], List)} takes the variables' options (maximum parents, arcs set
 * with Relations) on the window's thread;</li>
 * <li>{@link #learn(StructureLearner, Dataset, CancelFlag, BootstrapArcStrength.Progress)} runs the
 * resamples, on a worker thread;</li>
 * <li>{@link #applyTo(Dag, List)} sets the averaged network as the variables' parents, so the rest of
 * the flow (the structure step, parameter learning) is unchanged.</li>
 * </ol>
 */
public class BootstrapStructureRunner {

	/** The default number of resamples: the learning benchmark's (#1080). */
	public static final int DEFAULT_RESAMPLES = 50;

	/** The default arc-strength threshold: keep the connections found in more than half of the networks. */
	public static final double DEFAULT_THRESHOLD = 0.5;

	/** The default seed of the resampling, {@link BootstrapArcStrength}'s. */
	public static final long DEFAULT_SEED = 1;

	private final int resamples;
	private final double threshold;
	private final long seed;

	/** Bootstrap averaging with the defaults: 50 resamples, threshold 0.5, seed 1. */
	public BootstrapStructureRunner() {
		this(DEFAULT_RESAMPLES, DEFAULT_THRESHOLD, DEFAULT_SEED);
	}

	/**
	 * @param resamples the number of resamples, at least 1.
	 * @param threshold the strength a connection needs to be kept, in [0, 1).
	 * @param seed      the seed of the random numbers that draw the resamples.
	 * @throws IllegalArgumentException if an option is out of range; the message is the window's, in the
	 *                                  interface's language.
	 */
	public BootstrapStructureRunner(int resamples, double threshold, long seed) {
		if (resamples < 1) {
			throw new IllegalArgumentException(LearningWindows.text("bootstrapResamplesError"));
		}
		if (!(threshold >= 0 && threshold < 1)) { // also refuses NaN
			throw new IllegalArgumentException(LearningWindows.text("bootstrapThresholdError"));
		}
		this.resamples = resamples;
		this.threshold = threshold;
		this.seed = seed;
	}

	/**
	 * Reads the options as typed in the window. A blank field takes the default; the threshold may use a
	 * comma as the decimal separator (0,5), as Portuguese writes it.
	 *
	 * @param resamples the number of resamples, a whole number of at least 1.
	 * @param threshold the arc-strength threshold, in [0, 1).
	 * @param seed      the seed, a whole number.
	 * @return the runner with those options.
	 * @throws IllegalArgumentException if a field is not valid; the message says which, in the
	 *                                  interface's language, and is what the window shows.
	 */
	public static BootstrapStructureRunner parse(String resamples, String threshold, String seed) {
		int r = DEFAULT_RESAMPLES;
		double t = DEFAULT_THRESHOLD;
		long s = DEFAULT_SEED;
		if (!isBlank(resamples)) {
			try {
				r = Integer.parseInt(resamples.trim());
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException(LearningWindows.text("bootstrapResamplesError"));
			}
		}
		if (!isBlank(threshold)) {
			try {
				t = Double.parseDouble(threshold.trim().replace(',', '.'));
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException(LearningWindows.text("bootstrapThresholdError"));
			}
		}
		if (!isBlank(seed)) {
			try {
				s = Long.parseLong(seed.trim());
			} catch (NumberFormatException e) {
				throw new IllegalArgumentException(LearningWindows.text("bootstrapSeedError"));
			}
		}
		return new BootstrapStructureRunner(r, t, s);
	}

	private static boolean isBlank(String text) {
		return text == null || text.trim().isEmpty();
	}

	/** @return the number of resamples. */
	public int getResamples() {
		return resamples;
	}

	/** @return the strength a connection needs to be kept. */
	public double getThreshold() {
		return threshold;
	}

	/** @return the seed of the resampling. */
	public long getSeed() {
		return seed;
	}

	/**
	 * @param paradigm  the window's paradigm, e.g. {@code "Scoring"}.
	 * @param algorithm the window's algorithm, e.g. {@code "Tabu"}.
	 * @return whether bootstrap averaging is offered for them: the score-based searches Tabu and
	 *         HillClimbing. K2 depends on the order, GES and the IC algorithms return equivalence classes,
	 *         B and MMHC were not benchmarked with it, so the window leaves them out.
	 */
	public static boolean supports(String paradigm, String algorithm) {
		return AlgorithmController.PARADIGMS.Scoring.name().equalsIgnoreCase(paradigm)
				&& (AlgorithmController.SCORING_ALGORITHMS.Tabu.name().equalsIgnoreCase(algorithm)
						|| AlgorithmController.SCORING_ALGORITHMS.HillClimbing.name().equalsIgnoreCase(algorithm));
	}

	/**
	 * Makes the data set to resample from the window's data, its columns in the order of
	 * {@code variables}. A compacted row is repeated as many times as its count, so a case that occurs
	 * three times can be drawn three times, as in the file written out in full.
	 *
	 * @param variables  the variables, in the window's order; {@code getPos()} is each one's column.
	 * @param matrix     the state indexes, one row per (distinct) case; may have more rows than cases.
	 * @param vector     how many times each row occurs, used only if {@code compacted}.
	 * @param caseNumber the number of rows read; the rows after it are ignored.
	 * @param compacted  whether the rows carry a count.
	 * @return the cases, written out in full.
	 * @throws IllegalArgumentException if a value is missing: bootstrap averaging needs complete data.
	 *                                  The message is the window's, in the interface's language.
	 */
	public static Dataset dataset(List<? extends Node> variables, int[][] matrix, int[] vector, long caseNumber,
			boolean compacted) {
		List<LearningNode> nodes = new ArrayList<LearningNode>();
		for (Node node : variables) {
			nodes.add((LearningNode) node);
		}
		// the matrix is sized from the file's line count, header included, so it can have unused rows
		int rows = (int) Math.min(caseNumber, matrix.length);
		int[] counts = vector == null ? null : Arrays.copyOf(vector, rows);
		try {
			return Dataset.fromLearningData(nodes, Arrays.copyOf(matrix, rows), counts, compacted);
		} catch (IllegalArgumentException e) {
			throw new IllegalArgumentException(
					MessageFormat.format(LearningWindows.text("bootstrapCompleteDataError"), e.getMessage()), e);
		}
	}

	/**
	 * Makes the data set of {@link #dataset}, but a compacted row keeps its count
	 * ({@link Dataset#getCounts()}) instead of being written out, so a large count takes no memory (#3131).
	 * The same seed gives the same resamples for both, up to ten million cases.
	 *
	 * @param variables  the variables, in the window's order; {@code getPos()} is each one's column.
	 * @param matrix     the state indexes, one row per (distinct) case; may have more rows than cases.
	 * @param vector     how many times each row occurs, used only if {@code compacted}.
	 * @param caseNumber the number of rows read; the rows after it are ignored.
	 * @param compacted  whether the rows carry a count.
	 * @return the cases, with their counts if {@code compacted}.
	 * @throws IllegalArgumentException if a value is missing, or the counts add up to more than
	 *                                  {@link Integer#MAX_VALUE}. The message is the window's, in the
	 *                                  interface's language.
	 */
	public static Dataset countedDataset(List<? extends Node> variables, int[][] matrix, int[] vector,
			long caseNumber, boolean compacted) {
		Dataset rows = dataset(variables, matrix, null, caseNumber, false);
		if (!compacted || vector == null) {
			return rows;
		}
		String[][] states = new String[rows.getVariableCount()][];
		for (int i = 0; i < states.length; i++) {
			states[i] = rows.getStates(i);
		}
		Dataset data = new Dataset(rows.getNames(), states, rows.getRows(), Arrays.copyOf(vector, rows.size()));
		if (data.getCaseCount() > Integer.MAX_VALUE) {
			throw new IllegalArgumentException(MessageFormat.format(LearningWindows.text("bootstrapCaseLimitError"),
					data.getCaseCount(), Integer.MAX_VALUE));
		}
		return data;
	}

	/**
	 * Makes the learner run on each resample: the window's search, as {@link AlgorithmController} runs
	 * it, with the variables' options taken now. Call it on the window's thread, before the run.
	 *
	 * @param pamp      paradigm, algorithm, metric and parameter, as {@link AlgorithmController} reads them.
	 * @param variables the window's variables: each one's maximum number of parents and its parents so far
	 *                  (arcs set with Relations, where the search starts) are given to every resample.
	 * @return the base learner.
	 */
	public static StructureLearner baseLearner(String[] pamp, List<? extends Node> variables) {
		return new WindowLearner(pamp, variables);
	}

	/**
	 * Runs the resamples and builds the averaged network. Call it off the window's thread: it costs about
	 * {@code resamples} times one run of the base learner.
	 *
	 * @param base     the learner, from {@link #baseLearner(String[], List)}.
	 * @param data     the data, from {@link #countedDataset(List, int[][], int[], long, boolean)}.
	 * @param cancel   stops the run when set; null for none. Interrupting the thread stops it too.
	 * @param progress told after each resample; null for nobody.
	 * @return the averaged network; an undirected edge is two opposite arcs, as in {@link Dag}.
	 * @throws LearningCancelledException if the run was cancelled; no network is returned.
	 * @throws IllegalStateException      if the search failed on every resample.
	 */
	public Dag learn(StructureLearner base, Dataset data, CancelFlag cancel, BootstrapArcStrength.Progress progress) {
		return new BootstrapArcStrength(base, data).setReplicates(resamples).setSeed(seed).setCancelFlag(cancel)
				.setProgress(progress).run().averagedNetwork(threshold);
	}

	/**
	 * Sets an averaged network as the variables' parents, replacing the parents they had. An undirected
	 * edge (a connection whose direction the resamples did not decide) is oriented first, without a new
	 * v-structure where that is possible ({@link StructureMetrics#extend(Dag)}); the structure step that
	 * follows can still reverse it.
	 *
	 * @param averaged  the network from {@link #learn}.
	 * @param variables the window's variables; matched to the network by name.
	 * @throws IllegalArgumentException if a variable of the network is not in {@code variables}.
	 */
	public static void applyTo(Dag averaged, List<? extends Node> variables) {
		Dag dag = averaged;
		if (dag.hasUndirectedEdges()) {
			StructureMetrics.Extension extension = StructureMetrics.extend(dag);
			if (extension == null) { // averagedNetwork keeps its arcs acyclic, so this is a bug
				throw new IllegalStateException("the averaged network's arcs form a cycle");
			}
			dag = extension.dag;
		}
		Map<String, Node> byName = new HashMap<String, Node>();
		for (Node node : variables) {
			byName.put(node.getName(), node);
		}
		for (int i = 0; i < dag.size(); i++) {
			if (!byName.containsKey(dag.getName(i))) {
				throw new IllegalArgumentException(dag.getName(i) + " is not a variable of the window");
			}
		}
		for (Node node : variables) {
			node.getParents().clear();
		}
		for (int i = 0; i < dag.size(); i++) {
			List<Node> parents = byName.get(dag.getName(i)).getParents();
			for (int parent : dag.parents(i)) {
				parents.add(byName.get(dag.getName(parent)));
			}
		}
	}

	/**
	 * {@link UnBBayesLearner} with the window's per-variable options: each resample's variables get the
	 * maximum number of parents and the starting parents of the window's variables of the same name.
	 * With the options as they come (10 parents, no starting arcs) it learns what
	 * {@link UnBBayesLearner} learns.
	 */
	private static final class WindowLearner extends UnBBayesLearner {

		/** Maximum parents, by name; a copy, so the run does not read the window's nodes. */
		private final Map<String, Integer> maxParents = new HashMap<String, Integer>();
		/** Parents to start from, by name. */
		private final Map<String, List<String>> startParents = new HashMap<String, List<String>>();

		WindowLearner(String[] pamp, List<? extends Node> variables) {
			super("UnBBayes " + pamp[1] + " (" + pamp[2] + ")", pamp, false);
			for (Node node : variables) {
				maxParents.put(node.getName(), ((LearningNode) node).getNumMaxParents());
				List<String> names = new ArrayList<String>();
				for (Node parent : node.getParents()) {
					names.add(parent.getName());
				}
				startParents.put(node.getName(), names);
			}
		}

		@Override
		protected void beforeSearch(List<Node> variables) {
			Map<String, Node> byName = new HashMap<String, Node>();
			for (Node node : variables) {
				byName.put(node.getName(), node);
			}
			for (Node node : variables) {
				Integer max = maxParents.get(node.getName());
				if (max != null) {
					((LearningNode) node).setNumMaxParents(max);
				}
				List<String> parents = startParents.get(node.getName());
				if (parents != null) {
					for (String parent : parents) {
						if (byName.containsKey(parent)) {
							node.getParents().add(byName.get(parent));
						}
					}
				}
			}
		}
	}
}
