package unbbayes.learning.bench;

import java.io.File;
import java.io.FileOutputStream;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import unbbayes.learning.bootstrap.ArcStrengths;
import unbbayes.learning.bootstrap.BootstrapArcStrength;

/**
 * Checks whether bootstrap arc strengths (issue #833) can be read as probabilities: on the learning
 * benchmark's networks and samples (#828), it computes the strength of every pair of variables and
 * counts, per strength band, how many of those pairs are really connected in the true network. If a
 * strength of 0.9 means "connected about 90% of the time", the strengths are calibrated.
 * <p>
 * Command line (the same class path as {@link LearningBenchmark}):
 *
 * <pre>
 * BootstrapCalibration --cache DIR [--networks asia,sachs,...] [--sizes 100,1000,10000] [--seeds 1,2,3]
 *                      [--learner tabu-bic] [--replicates 50] [--markdown FILE]
 *                      [--download true]
 * </pre>
 *
 * Sachs, Child and Insurance are bundled. Asia and Alarm need {@code --download true}: they are downloaded into the
 * --cache folder, unless {@code bench/run.sh} put them there before.
 */
public class BootstrapCalibration {

	/** Upper bounds of the strength bands; the first band is "never" (0), the last "always" (1). */
	static final double[] BANDS = { 0, 0.2, 0.5, 0.8, 1 - 1e-9, 1 };
	static final String[] BAND_NAMES = { "0 (never)", "(0, 0.2]", "(0.2, 0.5]", "(0.5, 0.8]", "(0.8, 1)", "1 (always)" };

	/** @return the band of a strength. */
	static int band(double strength) {
		for (int b = 0; b < BANDS.length; b++) {
			if (strength <= BANDS[b] + 1e-12) {
				return b;
			}
		}
		return BANDS.length - 1;
	}

	/**
	 * Adds one run to the tallies: for every pair of variables, its band in {@code pairs} and, if the
	 * truth connects them, in {@code connected}.
	 */
	static void tally(ArcStrengths strengths, Dag truth, long[] pairs, long[] connected) {
		for (int a = 0; a < truth.size(); a++) {
			for (int b = a + 1; b < truth.size(); b++) {
				int band = band(strengths.getStrength(a, b));
				pairs[band]++;
				if (truth.adjacent(a, b)) {
					connected[band]++;
				}
			}
		}
	}

	/** Runs the calibration; see the class comment for the options. */
	public static void main(String[] args) throws Exception {
		Map<String, String> options = new LinkedHashMap<String, String>();
		for (int i = 0; i + 1 < args.length; i += 2) {
			options.put(args[i].replaceFirst("^--", ""), args[i + 1]);
		}
		PrintStream err = System.err;
		System.setOut(new PrintStream(new java.io.OutputStream() {
			@Override
			public void write(int b) {
				// the learners print progress; keep only ours
			}
		}));
		List<String> networks = Arrays.asList(options.getOrDefault("networks", "asia,sachs,child,insurance,alarm").split(","));
		List<Integer> sizes = new ArrayList<Integer>();
		for (String s : options.getOrDefault("sizes", "100,1000,10000").split(",")) {
			sizes.add(Integer.valueOf(s.trim()));
		}
		List<Long> seeds = new ArrayList<Long>();
		for (String s : options.getOrDefault("seeds", "1,2,3").split(",")) {
			seeds.add(Long.valueOf(s.trim()));
		}
		String key = options.getOrDefault("learner", "tabu-bic");
		StructureLearner learner = LearningBenchmark.defaultLearners().get(key);
		if (learner == null) {
			throw new IllegalArgumentException("unknown learner " + key);
		}
		int replicates = Integer.parseInt(options.getOrDefault("replicates", "50"));
		LearningBenchmark bench = new LearningBenchmark().setSeeds(seeds)
				.setCache(new File(options.getOrDefault("cache", "bench-work/networks")))
				.setDownload(Boolean.parseBoolean(options.get("download")));
		long[][] pairs = new long[sizes.size()][BANDS.length];
		long[][] connected = new long[sizes.size()][BANDS.length];
		for (String name : networks) {
			LearningBenchmark.NetworkData data = bench.load(name);
			Dag truth = data.truth.getDag();
			for (int s = 0; s < sizes.size(); s++) {
				for (long seed : seeds) {
					long start = System.nanoTime();
					ArcStrengths strengths = new BootstrapArcStrength(learner, data.train.get(seed).head(sizes.get(s)))
							.setReplicates(replicates).setSeed(seed)
							.setOrder(LearningBenchmark.presentationOrder(truth.size(), seed)).run();
					tally(strengths, truth, pairs[s], connected[s]);
					err.printf(Locale.ROOT, "%s n=%d seed=%d: %.1f s, %d failed%n", name, sizes.get(s), seed,
							(System.nanoTime() - start) / 1e9, strengths.getFailed());
				}
			}
		}
		StringBuilder md = new StringBuilder();
		md.append("Pairs of variables by bootstrap strength (").append(learner.getName()).append(", ")
				.append(replicates).append(" resamples; ").append(String.join(", ", networks)).append("; seeds ")
				.append(seeds).append("), and the share of them that the true network connects.\n\n");
		md.append("| Strength |");
		for (int size : sizes) {
			md.append(String.format(Locale.ROOT, " %,d cases |", size));
		}
		md.append("\n|---|");
		for (int s = 0; s < sizes.size(); s++) {
			md.append("---:|");
		}
		md.append('\n');
		for (int b = 0; b < BANDS.length; b++) {
			md.append("| ").append(BAND_NAMES[b]).append(" |");
			for (int s = 0; s < sizes.size(); s++) {
				md.append(pairs[s][b] == 0 ? " - |"
						: String.format(Locale.ROOT, " %.0f%% of %,d |", 100.0 * connected[s][b] / pairs[s][b],
								pairs[s][b]));
			}
			md.append('\n');
		}
		err.print(md);
		if (options.containsKey("markdown")) {
			try (PrintWriter out = new PrintWriter(new OutputStreamWriter(
					new FileOutputStream(options.get("markdown")), StandardCharsets.UTF_8))) {
				out.print(md);
			}
		}
	}
}
