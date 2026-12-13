package unbbayes.learning.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import org.junit.Assume;
import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.LearnerDefaults;

/**
 * Pins the CPDAG SHD of the dialog's default learner (GES with BIC, {@link LearnerDefaults}) on Asia and Sachs
 * (#1085). It guards the metric "default at or below pgmpy's best" between full benchmark runs, which take about 70
 * minutes.
 *
 * <p>The test runs the benchmark itself ({@link LearningBenchmark}) on the same samples as the published results:
 * Asia and Sachs at 100, 1,000 and 10,000 cases, seeds 1 to 3. It checks two things against
 * {@code docs/developer/learning-benchmark-results.csv}, the published numbers:
 * <ol>
 * <li>every run gives the published CPDAG SHD of "UnBBayes GES (BIC)", so a change to the learner, the scores or
 * the sampling that moves a result fails here, and the published page stays true;</li>
 * <li>at 10,000 cases, the default's mean CPDAG SHD is at or below the best pgmpy learner's on each network.
 * Smaller samples are not compared: on Sachs at 1,000 cases pgmpy's PC-stable is ahead (8.3 against 14), which
 * the benchmark page reports.</li>
 * </ol>
 *
 * <p>The networks come from the bnlearn repository, which the repository does not commit (its pages are CC BY-SA;
 * see {@code modules/unbbayes.learning/bench/README.md}). {@link BenchmarkNetworks} downloads them and checks their
 * SHA-256. Without a network connection the test is skipped, not failed; a file whose digest changed still fails.
 * Set {@code -Dbench.cache=<folder>} to keep the downloads between builds.
 */
public class DefaultLearnerShdTest {

	/** The learner name the benchmark and the published results give the default. */
	private static final String DEFAULT = "UnBBayes GES (BIC)";

	private static final List<String> NETWORKS = Arrays.asList("asia", "sachs");
	private static final List<Integer> SIZES = Arrays.asList(100, 1000, 10000);
	private static final List<Long> SEEDS = Arrays.asList(1L, 2L, 3L);

	@ClassRule
	public static final TemporaryFolder folder = new TemporaryFolder();

	/** "network/size/seed" to the CPDAG SHD this build's default learner gives. */
	private static final Map<String, Integer> measured = new TreeMap<String, Integer>();

	@BeforeClass
	public static void runTheBenchmark() throws Exception {
		File cache = new File(System.getProperty("bench.cache", "target/bench-networks"));
		for (String network : NETWORKS) {
			try {
				BenchmarkNetworks.load(network, cache);
			} catch (IOException e) {
				// no connection: skip. A digest mismatch is not a download problem, so it fails.
				Assume.assumeTrue("cannot download " + network + ": " + e, e.getMessage() != null
						&& e.getMessage().contains("SHA-256"));
				throw e;
			}
		}
		LearningBenchmark benchmark = new LearningBenchmark().addLearner(UnBBayesLearner.gesBic())
				.setNetworks(NETWORKS).setSizes(SIZES).setSeeds(SEEDS).setWork(folder.newFolder("work"))
				.setCache(cache).setTimeoutSeconds(300).setLog(new PrintStream(new java.io.ByteArrayOutputStream()));
		for (LearningBenchmark.Result row : benchmark.run()) {
			if (DEFAULT.equals(row.learner)) {
				assertEquals(row.network + " " + row.size + " " + row.seed + ": " + row.message, "ok", row.status);
				measured.put(key(row.network, row.size, row.seed), row.shdCpdag);
			}
		}
	}

	/** The default is the learner the benchmark calls "UnBBayes GES (BIC)". */
	@Test
	public void theBenchmarkRunsTheDialogsDefault() {
		assertEquals("GES", LearnerDefaults.ALGORITHM);
		assertEquals("BIC", LearnerDefaults.METRIC);
		assertEquals(DEFAULT, UnBBayesLearner.gesBic().getName());
		assertEquals(NETWORKS.size() * SIZES.size() * SEEDS.size(), measured.size());
	}

	/** Every run gives the CPDAG SHD the published results show. */
	@Test
	public void theDefaultGivesThePublishedShd() throws IOException {
		Map<String, Integer> published = new TreeMap<String, Integer>();
		for (String[] row : published()) {
			if (DEFAULT.equals(row[3]) && measured.containsKey(key(row[0], row[1], row[2]))) {
				published.put(key(row[0], row[1], row[2]), Integer.valueOf(row[8]));
			}
		}
		System.out.println("Default learner CPDAG SHD: " + measured);
		assertEquals(published, measured);
	}

	/** At 10,000 cases, the default's mean CPDAG SHD is at or below the best pgmpy learner's. */
	@Test
	public void theDefaultIsAtOrBelowPgmpysBestOnLargeSamples() throws IOException {
		for (String network : NETWORKS) {
			Map<String, List<Integer>> pgmpy = new LinkedHashMap<String, List<Integer>>();
			for (String[] row : published()) {
				if (row[0].equals(network) && row[1].equals("10000") && row[3].startsWith("pgmpy ")
						&& row[4].equals("ok")) {
					pgmpy.computeIfAbsent(row[3], k -> new ArrayList<Integer>()).add(Integer.valueOf(row[8]));
				}
			}
			assertTrue("no pgmpy results for " + network, !pgmpy.isEmpty());
			double best = Double.MAX_VALUE;
			String bestName = null;
			for (Map.Entry<String, List<Integer>> e : pgmpy.entrySet()) {
				if (mean(e.getValue()) < best) {
					best = mean(e.getValue());
					bestName = e.getKey();
				}
			}
			List<Integer> ours = new ArrayList<Integer>();
			for (long seed : SEEDS) {
				ours.add(measured.get(key(network, "10000", String.valueOf(seed))));
			}
			System.out.printf("%s, 10,000 cases: default %.2f, %s %.2f%n", network, mean(ours), bestName, best);
			assertTrue(network + ": default " + mean(ours) + " above " + bestName + " " + best, mean(ours) <= best);
		}
	}

	/** @return the rows of the published results, split on commas (no field there holds a comma). */
	private static List<String[]> published() throws IOException {
		File csv = new File("../../docs/developer/learning-benchmark-results.csv");
		List<String[]> rows = new ArrayList<String[]>();
		try (BufferedReader in = Files.newBufferedReader(csv.toPath(), StandardCharsets.UTF_8)) {
			in.readLine(); // header: network,size,seed,learner,status,seconds,arcs,shd,shd_cpdag,...
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				rows.add(line.split(",", -1));
			}
		}
		return rows;
	}

	private static String key(String network, Object size, Object seed) {
		return network + "/" + size + "/" + seed;
	}

	private static double mean(List<Integer> values) {
		double sum = 0;
		for (int v : values) {
			sum += v;
		}
		return sum / values.size();
	}
}
