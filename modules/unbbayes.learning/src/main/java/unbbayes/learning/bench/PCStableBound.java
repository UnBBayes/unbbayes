package unbbayes.learning.bench;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import unbbayes.io.NetIO;
import unbbayes.learning.constraint.ContingencyTest;
import unbbayes.learning.constraint.PCStable;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Measures PC-stable's cost bounds (#884): for each network, sample size and variant, the time,
 * the number of conditional tests, and the skeleton's precision and recall against the true
 * network. The numbers in docs/developer/learning-benchmark.md ("PC-stable's cost bound") come
 * from this class.
 * <p>
 * Each run samples 10,000 rows from the network with the seed and keeps the first {@code n}, then
 * runs PC-stable with a G-squared test at alpha 0.01. The variants are {@code none} (no bound),
 * {@code max3} (conditioning sets of at most 3 variables) and {@code rowsK} (a test needs K rows
 * per degree of freedom, {@link PCStable#setMinRowsPerDegreeOfFreedom}). Without a bound, large
 * networks can run for a long time: use the shell's {@code timeout} per configuration.
 * <p>
 * Command line (the same class path as {@link LearningBenchmark}), from the repository root:
 *
 * <pre>
 * PCStableBound [--networks sachs,child,insurance,hailfinder] [--sizes 100,1000,10000]
 *               [--variants none,max3,rows5,rows10] [--seeds 1,2,3] [--gallery examples/gallery/bnlearn]
 * </pre>
 *
 * It prints one tab-separated line per network, size and variant, with the means over the seeds:
 * network, n, variant, seconds, tests, precision, recall, learned edges.
 */
public class PCStableBound {

	/** The significance level of every run. */
	static final double ALPHA = 0.01;

	/** The rows sampled per seed; smaller sizes take the first rows of this sample. */
	static final int SAMPLE_ROWS = 10000;

	/** One run's numbers. */
	static final class Run {
		double seconds;
		long tests;
		int truePositives;
		int falsePositives;
		int falseNegatives;

		/** @return the share of learned edges that are true, 1 when nothing was learned */
		double precision() {
			int learned = truePositives + falsePositives;
			return learned == 0 ? 1 : truePositives / (double) learned;
		}

		/** @return the share of true edges that were learned, 1 when the truth has none */
		double recall() {
			int truth = truePositives + falseNegatives;
			return truth == 0 ? 1 : truePositives / (double) truth;
		}
	}

	/**
	 * @param variant {@code none}, {@code max3} or {@code rowsK}
	 * @return PC-stable on the test with that bound
	 * @throws IllegalArgumentException for an unknown variant
	 */
	static PCStable configure(PCStable pc, String variant) {
		if (variant.equals("none")) {
			return pc;
		}
		if (variant.startsWith("max")) {
			return pc.setMaxConditioningSize(Integer.parseInt(variant.substring(3)));
		}
		if (variant.startsWith("rows")) {
			return pc.setMinRowsPerDegreeOfFreedom(Double.parseDouble(variant.substring(4)));
		}
		throw new IllegalArgumentException("unknown variant " + variant + "; use none, maxK or rowsK");
	}

	/** Runs PC-stable once on the data and scores its skeleton against the truth. */
	static Run run(Dataset data, Dag truth, String variant) {
		int n = data.getVariableCount();
		int[] arities = new int[n];
		for (int i = 0; i < n; i++) {
			arities[i] = data.getArity(i);
		}
		ContingencyTest test = new ContingencyTest(data.getRows(), arities, null,
				ContingencyTest.Statistic.G_SQUARED);
		PCStable pc = configure(new PCStable(test, Arrays.asList(data.getNames())).setAlpha(ALPHA), variant);
		Run run = new Run();
		long start = System.nanoTime();
		Pdag graph = pc.learn();
		run.seconds = (System.nanoTime() - start) / 1e9;
		run.tests = test.getTestCount();
		for (int i = 0; i < n; i++) {
			for (int j = i + 1; j < n; j++) {
				boolean real = truth.adjacent(truth.indexOf(data.getName(i)), truth.indexOf(data.getName(j)));
				boolean learned = graph.isAdjacent(i, j);
				if (real && learned) {
					run.truePositives++;
				} else if (learned) {
					run.falsePositives++;
				} else if (real) {
					run.falseNegatives++;
				}
			}
		}
		return run;
	}

	/** Runs the measurement; see the class comment for the options. */
	public static void main(String[] args) throws Exception {
		Map<String, String> options = new LinkedHashMap<String, String>();
		for (int i = 0; i + 1 < args.length; i += 2) {
			options.put(args[i].replaceFirst("^--", ""), args[i + 1]);
		}
		String[] networks = options.getOrDefault("networks", "sachs,child,insurance,hailfinder").split(",");
		List<Integer> sizes = new ArrayList<Integer>();
		for (String s : options.getOrDefault("sizes", "100,1000,10000").split(",")) {
			sizes.add(Integer.valueOf(s.trim()));
		}
		String[] variants = options.getOrDefault("variants", "none,max3,rows5,rows10").split(",");
		List<Long> seeds = new ArrayList<Long>();
		for (String s : options.getOrDefault("seeds", "1,2,3").split(",")) {
			seeds.add(Long.valueOf(s.trim()));
		}
		File gallery = new File(options.getOrDefault("gallery", "examples/gallery/bnlearn"));

		System.out.println("network\tn\tvariant\tseconds\ttests\tprecision\trecall\tedges");
		for (String name : networks) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(new File(gallery, name.trim() + ".net"));
			DiscreteBayesNet bn = DiscreteBayesNet.fromNetwork(net);
			for (int size : sizes) {
				for (String variant : variants) {
					double seconds = 0, tests = 0, precision = 0, recall = 0, edges = 0;
					for (long seed : seeds) {
						Dataset data = bn.sample(SAMPLE_ROWS, new Random(seed)).head(size);
						Run run = run(data, bn.getDag(), variant.trim());
						seconds += run.seconds;
						tests += run.tests;
						precision += run.precision();
						recall += run.recall();
						edges += run.truePositives + run.falsePositives;
					}
					int k = seeds.size();
					System.out.printf(Locale.ROOT, "%s\t%d\t%s\t%.3f\t%.0f\t%.2f\t%.2f\t%.1f%n", name.trim(), size,
							variant.trim(), seconds / k, tests / k, precision / k, recall / k, edges / k);
					System.out.flush();
				}
			}
		}
	}
}
