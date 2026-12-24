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

import org.junit.BeforeClass;
import org.junit.ClassRule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.learning.LearnerDefaults;

/**
 * Pins the CPDAG SHD of the dialog's default learner (GES with BIC, {@link LearnerDefaults}) on Sachs and Child
 * (#1085; Asia until #1895). It guards the metric "default at or below pgmpy's best" between full benchmark runs, which take about 70
 * minutes.
 *
 * <p>The test runs the benchmark itself ({@link LearningBenchmark}) on the same samples as the published results:
 * Sachs and Child at 100, 1,000 and 10,000 cases, seeds 1 to 3. It checks two things against
 * {@code docs/developer/learning-benchmark-results.csv}, the published numbers:
 * <ol>
 * <li>every run gives the published CPDAG SHD of "UnBBayes GES (BIC)", so a change to the learner, the scores or
 * the sampling that moves a result fails here, and the published page stays true;</li>
 * <li>at 10,000 cases, the default's mean CPDAG SHD is at or below the best pgmpy learner's on each network.
 * Smaller samples are not compared: on Sachs at 1,000 cases pgmpy's PC-stable is ahead (8.3 against 14), which
 * the benchmark page reports.</li>
 * </ol>
 *
 * <p>Both networks are bundled in the plug-in ({@link BenchmarkNetworks#load(String)}, #1895), so the test needs no
 * network access. The published results were computed from bnlearn's downloaded files, so matching them also shows
 * that the bundled copies give the same samples.
 *
 * <p>One more row each guards tabu search and hill climbing, whose results once changed unnoticed (#3732).
 */
public class DefaultLearnerShdTest {

	/** The learner name the benchmark and the published results give the default. */
	private static final String DEFAULT = "UnBBayes GES (BIC)";

	private static final List<String> NETWORKS = Arrays.asList("sachs", "child");
	private static final List<Integer> SIZES = Arrays.asList(100, 1000, 10000);
	private static final List<Long> SEEDS = Arrays.asList(1L, 2L, 3L);

	@ClassRule
	public static final TemporaryFolder folder = new TemporaryFolder();

	/** "network/size/seed" to the CPDAG SHD this build's default learner gives. */
	private static final Map<String, Integer> measured = new TreeMap<String, Integer>();

	@BeforeClass
	public static void runTheBenchmark() throws Exception {
		LearningBenchmark benchmark = new LearningBenchmark().addLearner(UnBBayesLearner.gesBic())
				.setNetworks(NETWORKS).setSizes(SIZES).setSeeds(SEEDS).setWork(folder.newFolder("work"))
				.setTimeoutSeconds(300).setLog(new PrintStream(new java.io.ByteArrayOutputStream()));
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

	/**
	 * Sachs, 1,000 cases, seed 1: arcs, SHD and CPDAG SHD. If a change moves them on purpose, run the benchmark's small rows
	 * (100 and 1,000 cases) before and after it, show both in the pull request, and then put the new numbers here (#3732).
	 */
	@Test
	public void tabuAndHillClimbingFindTheSameNetworksAsBefore() throws Exception {
		LearningBenchmark benchmark = new LearningBenchmark().addLearner(UnBBayesLearner.tabuBic())
				.addLearner(UnBBayesLearner.hillClimbingBdeu()).setNetworks(Arrays.asList("sachs"))
				.setSizes(Arrays.asList(1000)).setSeeds(Arrays.asList(1L)).setWork(folder.newFolder("tabu"))
				.setTimeoutSeconds(300).setLog(new PrintStream(new java.io.ByteArrayOutputStream()));
		Map<String, String> found = new TreeMap<String, String>();
		for (LearningBenchmark.Result row : benchmark.run()) {
			if (row.learner.startsWith("UnBBayes")) {
				found.put(row.learner, row.status + " " + row.arcs + " " + row.shd + " " + row.shdCpdag);
			}
		}
		Map<String, String> expected = new TreeMap<String, String>();
		expected.put("UnBBayes Tabu (BIC)", "ok 16 7 1");
		expected.put("UnBBayes HC (BDeu 10)", "ok 17 8 0");
		assertEquals(expected, found);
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
