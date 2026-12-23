package unbbayes.learning.bootstrap;

import java.util.Random;

import unbbayes.learning.CancelFlag;
import unbbayes.learning.LearningBudget;
import unbbayes.learning.LearningCancelledException;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.LearningTask;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bench.StructureMetrics;

/**
 * Bootstrap arc strength and model averaging (issue #833): learns a structure from each of many
 * resamples of the data, then counts how often each arc appears and in which direction. The counts
 * say how sure the data are about each arc, and the arcs seen in most resamples make the averaged
 * network ({@link ArcStrengths#averagedNetwork(double)}). This is the nonparametric bootstrap of
 * Friedman, Goldszmidt and Wyner (1999), as in bnlearn's {@code boot.strength}.
 * <p>
 * Any structure learner works: the Learning plug-in's (through
 * {@link unbbayes.learning.bench.UnBBayesLearner}, e.g. {@code UnBBayesLearner.tabuBic()}) or one of
 * your own that implements {@link StructureLearner}.
 *
 * <pre>
 * Dataset data = Dataset.fromLearningData(reader.getVariablesList(), reader.getMatrix(),
 *         reader.getRepeatingRows(), reader.isCompacted());
 * ArcStrengths s = new BootstrapArcStrength(UnBBayesLearner.b(), data).setReplicates(200).setSeed(1).run();
 * for (ArcStrength arc : s.list()) System.out.println(arc);
 * Dag averaged = s.averagedNetwork(0.5);
 * </pre>
 * <p>
 * <b>Resampling.</b> Each resample draws {@code m} cases (by default as many as the data have) with
 * replacement. One {@link Random} seeded with {@link #setSeed(long)} draws all of them, so the same
 * seed, data and learner give the same result.
 * <p>
 * <b>Equivalence classes.</b> By default, as bnlearn does, each learned network is replaced by its
 * equivalence class (CPDAG) before counting: an arc whose direction the data cannot decide then
 * counts half for each direction instead of following whatever the search happened to choose. A
 * learner that returns undirected edges (two opposite arcs, as PC or CBL-B) is extended to a DAG
 * first. Networks whose arcs form a cycle are left out and counted in
 * {@link ArcStrengths#getFailed()}, as are resamples where the learner throws.
 * <p>
 * <b>Variable order.</b> The learner is given the variables in the data's column order (both as the
 * "presentation" and as the "true" order of the {@link LearningTask}), so an order-based learner
 * such as K2 uses the order of the data file, as in the learning window. {@link #setOrder(int[])}
 * changes it.
 * <p>
 * <b>Progress and cancel.</b> {@link #setProgress(Progress)} is told after each resample, and
 * {@link #setCancelFlag(CancelFlag)} stops the run (issue #1863): the flag, or an interrupt of the
 * thread that runs it, is checked before each resample, and a learner that stops itself with
 * {@link LearningCancelledException} (the Learning plug-in's score-based searches, #1687) ends the
 * run at once instead of counting as a failed resample. A cancelled run throws
 * {@link LearningCancelledException} and returns no strengths.
 */
public class BootstrapArcStrength {

	/** The default number of resamples, bnlearn's default. */
	public static final int DEFAULT_REPLICATES = 200;

	private final StructureLearner learner;
	private final Dataset data;
	private int replicates = DEFAULT_REPLICATES;
	private long seed = 1;
	private int sampleSize;
	private boolean cpdag = true;
	private int[] order;
	private CancelFlag cancelFlag;
	private LearningBudget budget = LearningBudget.unlimited();
	private Progress progress;

	/**
	 * Told how far a run is (issue #1863), on the thread that runs it, so a window must hand the
	 * numbers to its own thread (e.g. with {@code SwingWorker.publish}).
	 */
	public interface Progress {
		/**
		 * Called after each resample, whether its network was counted or not.
		 *
		 * @param done  the resamples finished so far, 1 to {@code total}.
		 * @param total the resamples of the run.
		 */
		void resampleDone(int done, int total);
	}

	/**
	 * @param learner the structure learner to run on each resample.
	 * @param data    complete discrete data.
	 */
	public BootstrapArcStrength(StructureLearner learner, Dataset data) {
		if (learner == null || data == null) {
			throw new IllegalArgumentException("the learner and the data are required");
		}
		if (data.size() == 0) {
			throw new IllegalArgumentException("the data have no cases");
		}
		this.learner = learner;
		this.data = data;
		this.sampleSize = data.size();
		this.order = new int[data.getVariableCount()];
		for (int i = 0; i < order.length; i++) {
			order[i] = i;
		}
	}

	/** Sets the number of resamples (default {@value #DEFAULT_REPLICATES}). */
	public BootstrapArcStrength setReplicates(int replicates) {
		if (replicates < 1) {
			throw new IllegalArgumentException("at least one resample is needed, not " + replicates);
		}
		this.replicates = replicates;
		return this;
	}

	/** Sets the seed of the random numbers that draw the resamples (default 1). */
	public BootstrapArcStrength setSeed(long seed) {
		this.seed = seed;
		return this;
	}

	/** Sets the number of cases in each resample (default: the number of cases in the data). */
	public BootstrapArcStrength setSampleSize(int m) {
		if (m < 1) {
			throw new IllegalArgumentException("a resample needs at least one case, not " + m);
		}
		this.sampleSize = m;
		return this;
	}

	/**
	 * Sets whether each learned network is reduced to its equivalence class before counting (default
	 * true, as bnlearn). With false, the arcs are counted as the learner returned them.
	 */
	public BootstrapArcStrength setCpdag(boolean cpdag) {
		this.cpdag = cpdag;
		return this;
	}

	/**
	 * Sets the variable order given to the learner (for order-based learners such as K2): the column
	 * indexes of the data, first to last. Default: the data's column order.
	 */
	public BootstrapArcStrength setOrder(int[] order) {
		if (order.length != data.getVariableCount()) {
			throw new IllegalArgumentException("the order has " + order.length + " variables, the data "
					+ data.getVariableCount());
		}
		boolean[] seen = new boolean[order.length];
		for (int i : order) {
			if (i < 0 || i >= order.length || seen[i]) {
				throw new IllegalArgumentException("the order must list each column once");
			}
			seen[i] = true;
		}
		this.order = order.clone();
		return this;
	}

	/**
	 * Sets the flag that stops the run (issue #1863); null for none. Interrupting the thread that runs
	 * {@link #run()} stops it either way.
	 */
	public BootstrapArcStrength setCancelFlag(CancelFlag cancelFlag) {
		this.cancelFlag = cancelFlag;
		return this;
	}

	/**
	 * Sets a time budget (issue #1090), checked before every resample after the first: when its
	 * deadline has passed, the run stops and the strengths are over the resamples finished by then
	 * ({@link ArcStrengths#isStoppedEarly()}). The first resample always runs, so there is something to
	 * count; a learner given the same budget ends it early. The budget's {@link CancelFlag} cancels the
	 * run as {@link #setCancelFlag} does.
	 *
	 * @param budget the budget; null for unlimited.
	 * @return this
	 */
	public BootstrapArcStrength setBudget(LearningBudget budget) {
		this.budget = budget == null ? LearningBudget.unlimited() : budget;
		return this;
	}

	/** Sets who is told after each resample (issue #1863); null for nobody. */
	public BootstrapArcStrength setProgress(Progress progress) {
		this.progress = progress;
		return this;
	}

	/**
	 * Learns a structure from each resample and counts the arcs.
	 * 
	 * @return the arc strengths and directions.
	 * @throws IllegalStateException if learning failed on every resample (the message gives the
	 *                               first reason).
	 * @throws LearningCancelledException if the run was cancelled through the {@link CancelFlag}, by
	 *                                    interrupting the thread, or by the learner itself.
	 */
	public ArcStrengths run() {
		int n = data.getVariableCount();
		double[][] weight = new double[n][n];
		Random random = new Random(seed);
		int counted = 0;
		int failed = 0;
		String firstFailure = null;
		String[][] states = new String[n][];
		for (int i = 0; i < n; i++) {
			states[i] = data.getStates(i);
		}
		int[][] rows = data.getRows();
		boolean stoppedEarly = false;
		for (int r = 0; r < replicates; r++) {
			checkCancelled();
			if (r > 0 && budget.shouldStop()) {
				stoppedEarly = true;
				break;
			}
			int[][] resample = new int[sampleSize][];
			for (int k = 0; k < sampleSize; k++) {
				resample[k] = rows[random.nextInt(rows.length)];
			}
			Dataset sample = new Dataset(data.getNames(), states, resample);
			String failure;
			try {
				Dag learned = learner.learn(new LearningTask("bootstrap", sample, seed + r + 1, order, order));
				failure = count(learned, weight);
			} catch (LearningCancelledException e) {
				throw e; // a cancel, not a failed resample
			} catch (Exception e) {
				failure = e.toString();
			}
			if (failure == null) {
				counted++;
			} else {
				failed++;
				if (firstFailure == null) {
					firstFailure = "resample " + (r + 1) + ": " + failure;
				}
			}
			if (progress != null) {
				progress.resampleDone(r + 1, replicates);
			}
		}
		// a cancel during the last resample's progress report still returns nothing
		checkCancelled();
		if (counted == 0) {
			throw new IllegalStateException(learner.getName() + " failed on all " + (counted + failed) + " resamples; "
					+ firstFailure);
		}
		return new ArcStrengths(data.getNames(), weight, counted, failed, firstFailure, stoppedEarly);
	}

	/**
	 * @throws LearningCancelledException if the flag was set or the running thread was interrupted
	 *                                    (its interrupt status is left as it is).
	 */
	private void checkCancelled() {
		if ((cancelFlag != null && cancelFlag.isCancelled()) || Thread.currentThread().isInterrupted()) {
			throw new LearningCancelledException();
		}
		budget.checkCancelled(); // the budget's own flag (#1090)
	}

	/**
	 * Adds the arcs of one learned graph to {@code weight}.
	 * 
	 * @return null, or why the graph cannot be counted (then nothing is added).
	 */
	String count(Dag learned, double[][] weight) {
		int n = weight.length;
		if (learned.size() != n) {
			return "the learner returned " + learned.size() + " variables, expected " + n;
		}
		StructureMetrics.Pdag graph;
		if (cpdag) {
			Dag dag = learned;
			if (learned.hasUndirectedEdges()) {
				StructureMetrics.Extension extension = StructureMetrics.extend(learned);
				if (extension == null) {
					return "the learned arcs form a cycle";
				}
				dag = extension.dag;
			} else if (!learned.isAcyclic()) {
				return "the learned arcs form a cycle";
			}
			graph = StructureMetrics.cpdag(dag);
		} else {
			graph = StructureMetrics.asPdag(learned);
		}
		for (int a = 0; a < n; a++) {
			for (int b = a + 1; b < n; b++) {
				if (graph.hasEdge(a, b)) {
					weight[a][b] += 0.5;
					weight[b][a] += 0.5;
				} else if (graph.hasArc(a, b)) {
					weight[a][b] += 1;
				} else if (graph.hasArc(b, a)) {
					weight[b][a] += 1;
				}
			}
		}
		return null;
	}
}
