import java.util.Random;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.SecondOrderLikelihoodWeighting;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.simulation.likelihoodweighting.sampling.LikelihoodWeightingSampling;
import unbbayes.simulation.montecarlo.sampling.AMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MapMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.MatrixMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.SampleGenerationListener;
import unbbayes.simulation.montecarlo.sampling.SecondOrderMonteCarloSampling;
import unbbayes.simulation.sampling.GibbsSampling;

/** The methods that draw samples. */
final class SamplerMethods {

	/** How often a method runs if its error can only be seen from its runs. */
	static final int RUNS = 20;
	/** The samples of one Gibbs run. It doesn't depend on how rare the findings are: its chains keep them. */
	static int gibbsSamples = 20000;

	private SamplerMethods() {
	}

	/** What the samplers have in common: there is nothing to compile. */
	abstract static class Sampler extends UnBBayesMethod {
		/** 0 if nothing ends early */
		protected long end;
		/** Whether the listener has asked the running calculation to end, and whether another sample came after that */
		private boolean isAskedToEnd;
		private boolean isIgnored;

		private Sampler(String name) {
			super(name);
		}

		@Override
		public void open(RandomCase newCase, Random newRandom) throws Exception {
			end = 0;
			super.open(newCase, newRandom);
		}

		@Override
		protected void compile() throws Exception {
		}

		@Override
		protected void compileAgain() throws Exception {
		}

		@Override
		public void clear() throws Exception {
			network.resetEvidences();
		}

		@Override
		public void stopAfter(long samples) {
			end = samples;
		}

		@Override
		public int rarest() {
			return 2000;
		}

		/** Ends the sampling after {@link #end} samples. */
		protected SampleGenerationListener stop() {
			return (sampler, number) -> {
				isIgnored |= isAskedToEnd;
				isAskedToEnd |= end > 0 && number + 1 >= end;
				return !isAskedToEnd;
			};
		}

		/** Before each run. */
		protected void start() {
			isAskedToEnd = false;
			isIgnored = false;
		}

		/** After each run: did it end where it was asked to? The number of samples can't tell, if a method doesn't keep them. */
		protected void checkEnd() {
			if (isAskedToEnd != end > 0 || isIgnored) {
				throw new IllegalArgumentException(isIgnored ? "went on after it was stopped" : "wasn't stopped after " + end + " samples");
			}
		}
	}

	/** Runs something {@link #RUNS} times, and takes the error from the runs. */
	abstract static class Repeated extends Sampler {
		protected Repeated(String name) {
			super(name);
		}

		protected abstract double[][] once(long samples) throws Refused, Exception;

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			double[][] sum = null;
			double[][] squares = null;
			for (int run = 0; run < RUNS; run++) {
				double[][] each = once(samples);
				sum = sum == null ? new double[each.length][] : sum;
				squares = squares == null ? new double[each.length][] : squares;
				for (int i = 0; i < sum.length; i++) {
					sum[i] = sum[i] == null ? new double[each[i].length] : sum[i];
					squares[i] = squares[i] == null ? new double[each[i].length] : squares[i];
					for (int s = 0; s < sum[i].length; s++) {
						sum[i][s] += each[i][s];
						squares[i][s] += each[i][s] * each[i][s];
					}
				}
			}
			for (int i = 0; i < sum.length; i++) {
				for (int s = 0; s < sum[i].length; s++) {
					sum[i][s] /= RUNS;
					squares[i][s] = Math.sqrt(Math.max(0, squares[i][s] / RUNS - sum[i][s] * sum[i][s]) / (RUNS - 1));
				}
			}
			return new Shown(sum, squares, 0);
		}
	}

	/** Forward sampling. It has no findings: a user keeps the samples that agree with them. */
	static final class Logic extends Sampler {
		private final boolean isMap;

		Logic(boolean isMap) {
			super(isMap ? "logic-sampling-map" : "logic-sampling");
			this.isMap = isMap;
		}

		@Override
		public boolean takes(Kind kind) {
			return false;
		}

		@Override
		public boolean has(Situation situation) {
			return situation == Situation.NOTHING || situation == Situation.EARLY && !isMap || situation == Situation.SAVED || situation == Situation.TABLE
					|| situation == Situation.ARC;
		}

		@Override
		public Shown calculate(long samples) throws Exception {
			AMonteCarloSampling sampler = isMap ? new MapMonteCarloSampling() : new MatrixMonteCarloSampling();
			sampler.setRandom(new Random(random.nextLong()));
			if (end > 0) {
				((MatrixMonteCarloSampling) sampler).addSampleGenerationListener(stop());
			}
			start();
			sampler.start(network, (int) samples, Long.MAX_VALUE);
			checkEnd();
			byte[][] rows = isMap ? sampler.getSampledStatesCompactMatrix() : sampler.getSampledStatesMatrix();
			int[] times = isMap ? sampler.getStatesSetTimesSampled() : null;
			double[][] ret = count(sampler, rows, times);
			long drawn = isMap ? java.util.Arrays.stream(times).asLongStream().sum() : rows.length;
			if (drawn != (end > 0 ? end : samples)) {
				throw new IllegalArgumentException(drawn + " samples, not " + (end > 0 ? end : samples));
			}
			return new Shown(ret, null, drawn);
		}
	}

	/** @return how often each node was in each state */
	private static double[][] count(IMonteCarloSampling sampler, byte[][] rows, int[] times) {
		int nodes = sampler.getSamplingNodeOrderQueue().size();
		double[][] ret = new double[nodes][];
		for (int column = 0; column < nodes; column++) {
			Node node = sampler.getSamplingNodeOrderQueue().get(column);
			double[] counts = new double[node.getStatesSize()];
			double total = 0;
			for (int row = 0; row < rows.length; row++) {
				int each = times == null ? 1 : times[row];
				counts[IMonteCarloSampling.stateIndex(rows[row][column])] += each;
				total += each;
			}
			for (int s = 0; s < counts.length; s++) {
				counts[s] /= total;
			}
			ret[Integer.parseInt(node.getName().substring(1))] = counts;
		}
		return ret;
	}

	/** Likelihood weighting, with the calls of the network window. */
	static final class LikelihoodWeighting extends Sampler {
		private LikelihoodWeightingInference algorithm;

		LikelihoodWeighting() {
			super("likelihood-weighting");
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		public boolean has(Situation situation) {
			return situation != Situation.NEW_PROBABILITIES;
		}

		@Override
		protected void compile() throws Exception {
			algorithm = new LikelihoodWeightingInference(network, 1000);
			LikelihoodWeightingSampling sampler = (LikelihoodWeightingSampling) algorithm.getLikelihoodWeightingSampler();
			sampler.setRandom(new Random(random.nextLong()));
			sampler.addSampleGenerationListener(stop());
			algorithm.setTimeMillis(Long.MAX_VALUE);
			algorithm.run();
		}

		@Override
		protected void compileAgain() throws Exception {
			algorithm.run();
		}

		@Override
		public void clear() throws Exception {
			algorithm.reset();
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			algorithm.setNTrials((int) samples);
			start();
			try {
				algorithm.propagate();
			} catch (IllegalStateException e) {
				throw new Refused(e);
			}
			checkEnd();
			long drawn = algorithm.getLikelihoodWeightingSampler().getSampledStatesMatrix().length;
			if (drawn != (end > 0 ? end : samples)) {
				throw new IllegalArgumentException(drawn + " samples, not " + (end > 0 ? end : samples));
			}
			return new Shown(marginals(), null, drawn);
		}

		@Override
		public Shown shown() {
			return new Shown(marginals(), null, algorithm.getLikelihoodWeightingSampler().getSampledStatesMatrix().length);
		}
	}

	/** Gibbs sampling, with several chains as in the window, or with the one chain of older versions. */
	static final class Gibbs extends Repeated {
		private final int chains;
		private GibbsSampling algorithm;

		Gibbs(int chains) {
			super(chains == 1 ? "gibbs-one-chain" : "gibbs");
			this.chains = chains;
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		public boolean has(Situation situation) {
			return situation != Situation.NEW_PROBABILITIES;
		}

		@Override
		protected void compile() throws Exception {
			algorithm = new GibbsSampling(network, 1000);
			algorithm.setChains(chains);
			if (chains == 1) {
				algorithm.setBurnIn(500);
			}
			algorithm.setTargetStandardError(0); // the number of samples decides, or a run ends when all nodes are exact
			algorithm.setWarningShown(false);
			algorithm.setRandom(new Random(random.nextLong()));
			algorithm.addSampleGenerationListener(stop());
			algorithm.run();
		}

		@Override
		protected void compileAgain() throws Exception {
			algorithm.run();
		}

		@Override
		public void clear() throws Exception {
			algorithm.reset();
		}

		/** Between a quarter and three quarters of a run. */
		@Override
		public long earlyEnd(double samplesForOne, Random newRandom) {
			return gibbsSamples / 4 + newRandom.nextInt(gibbsSamples / 2);
		}

		@Override
		protected double[][] once(long samples) throws Refused, Exception {
			algorithm.setSampleSize(gibbsSamples);
			start();
			try {
				algorithm.propagate();
			} catch (IllegalStateException e) {
				throw new Refused(e);
			}
			// nodes that don't depend on each other are exact at once, and then a run with several chains may end before the stop
			if (algorithm.getLargestStandardError() != 0) {
				checkEnd();
			}
			if (algorithm.getReliabilityWarning() != null) {
				throw new Unsure("not reliable, says Gibbs sampling");
			}
			return marginals();
		}
	}

	/** The networks with counts in place of probabilities. */
	private abstract static class Counted extends Repeated {
		protected final boolean isMany;
		private double[][] counts;
		private RandomCase countedFor;

		private Counted(String name, boolean isMany) {
			super(name + (isMany ? "" : "-few-counts"));
			this.isMany = isMany;
		}

		@Override
		public boolean has(Situation situation) {
			// with counts, nothing is impossible: each cell gets at least one. And with few counts there is no agreed right answer after a finding
			return isMany ? situation != Situation.NEW_PROBABILITIES && situation != Situation.CONTRADICTION && situation != Situation.EARLY
					: situation == Situation.NOTHING;
		}

		/** The counts belong to the case, so that everybody who asks gets the same. */
		private double[][] counts(RandomCase each) {
			if (countedFor != each) {
				countedFor = each;
				counts = new double[each.states.length][];
				Random fixed = new Random(java.util.Arrays.deepHashCode(each.tables));
				for (int i = 0; i < counts.length; i++) {
					counts[i] = new double[each.tables[i].length];
					for (int column = 0; column < counts[i].length; column += each.states[i]) {
						double all = isMany ? 1e6 : 2 + fixed.nextInt(20);
						for (int s = 0; s < each.states[i]; s++) {
							counts[i][column + s] = (float) (all * each.tables[i][column + s]);
						}
					}
				}
			}
			return counts;
		}

		@Override
		public RandomCase expected(RandomCase each) {
			return each.expectedFromCounts(counts(each));
		}

		protected void addCounts() {
			double[][] each = counts(of);
			for (int i = 0; i < of.states.length; i++) {
				PotentialTable table = (PotentialTable) node(i).getProbabilityFunction().clone();
				float[] values = new float[each[i].length];
				for (int c = 0; c < values.length; c++) {
					values[c] = (float) each[i][c];
				}
				fill(table, i, values);
				network.addProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + "N" + i, table);
			}
		}

		@Override
		protected void compile() throws Exception {
			addCounts();
		}

		@Override
		protected void compileAgain() throws Exception {
			addCounts();
		}

		/** The counts are written with {@link CountCompatibleNetIO}. */
		@Override
		public void saveAndOpen() throws Exception {
			java.io.File file = java.io.File.createTempFile("wrong-answers", ".net");
			try {
				new CountCompatibleNetIO().save(file, network);
				network = (unbbayes.prs.bn.ProbabilisticNetwork) new CountCompatibleNetIO().load(file);
			} finally {
				file.delete();
			}
			opened();
		}

		protected abstract void opened() throws Exception;

		@Override
		public int rarest() {
			return 10; // more would take too long
		}
	}

	/** Likelihood weighting that also draws the tables. */
	static final class SecondOrderWeighting extends Counted {
		private SecondOrderLikelihoodWeighting algorithm;

		SecondOrderWeighting(boolean isMany) {
			super("second-order-likelihood-weighting", isMany);
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		protected void compile() throws Exception {
			super.compile();
			opened();
		}

		@Override
		protected void opened() throws Exception {
			algorithm = (SecondOrderLikelihoodWeighting) SecondOrderLikelihoodWeighting.getAlgorithmInstance();
			algorithm.setNetwork(network);
			algorithm.setRandom(new Random(random.nextLong()));
			algorithm.setTimeMillis(Long.MAX_VALUE / 2);
			algorithm.setNTrials(1000);
			algorithm.setNumTrialsHyperParam(1);
			algorithm.run();
		}

		@Override
		protected void compileAgain() throws Exception {
			super.compileAgain();
			algorithm.run();
		}

		@Override
		public void clear() throws Exception {
			algorithm.reset();
		}

		@Override
		protected double[][] once(long samples) throws Refused, Exception {
			// each drawn table gives its own answer, and the average of them is only right if each comes from many samples
			int tables = isMany ? 2 : 100;
			algorithm.setNTrials((int) (samples / tables));
			algorithm.setNumTrialsHyperParam(tables);
			try {
				algorithm.propagate();
			} catch (IllegalStateException e) {
				throw new Refused(e);
			}
			double[][] ret = new double[of.states.length][];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = node(i).getMean().clone(); // what the window shows
			}
			return ret;
		}
	}

	/** Forward sampling that also draws the tables. A finding changes only the nodes below it, as its documentation says; so only without findings here. */
	static final class SecondOrderSampling extends Counted {

		SecondOrderSampling(boolean isMany) {
			super("second-order-monte-carlo", isMany);
		}

		@Override
		public boolean takes(Kind kind) {
			return false;
		}

		@Override
		public boolean has(Situation situation) {
			return super.has(situation) && (situation == Situation.NOTHING || situation == Situation.TABLE || situation == Situation.ARC || situation == Situation.SAVED);
		}

		@Override
		protected void opened() {
		}

		@Override
		protected double[][] once(long samples) throws Exception {
			SecondOrderMonteCarloSampling sampler = new SecondOrderMonteCarloSampling();
			sampler.setRandom(new Random(random.nextLong()));
			sampler.start(network, (int) (samples / 10), Long.MAX_VALUE);
			return count(sampler, sampler.getSampledStatesMatrix(), null);
		}
	}
}
