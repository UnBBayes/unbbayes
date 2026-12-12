package unbbayes.learning.bench;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of the benchmark runner and the plug-in learners' adapter, on the core's Asia network
 * (no download) (issue #828).
 */
public class LearningBenchmarkTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final PrintStream QUIET = new PrintStream(new java.io.ByteArrayOutputStream());

	private static LearningTask asiaTask(int size, long seed) throws Exception {
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(DiscreteBayesNetTest.asia());
		Dataset data = truth.sample(size, new Random(seed));
		return new LearningTask("asia", data, seed, truth.getDag().topologicalOrder(),
				LearningBenchmark.presentationOrder(data.getVariableCount(), seed));
	}

	@Test
	public void k2WithTheTrueOrderFindsAsia() throws Exception {
		LearningTask task = asiaTask(10000, 1);
		Dag truth = DiscreteBayesNet.fromNetwork(DiscreteBayesNetTest.asia()).getDag();
		Dag learned = UnBBayesLearner.k2TrueOrder().learn(task);
		assertTrue(learned.isAcyclic());
		// A->T is weak (P(A) = 0.01); everything else is found
		assertTrue(learned.toString(), StructureMetrics.shd(truth, learned) <= 1);
	}

	/** PC-stable is in the benchmark (issue #1080), under its own key, and finds Asia's skeleton. */
	@Test
	public void pcStableIsBenchmarkedAndFindsAsia() throws Exception {
		assertTrue(LearningBenchmark.defaultLearners().containsKey("pc-stable"));
		LearningTask task = asiaTask(10000, 1);
		Dag truth = DiscreteBayesNet.fromNetwork(DiscreteBayesNetTest.asia()).getDag();
		Dag learned = UnBBayesLearner.pcStable().learn(task);
		// A-T is weak (P(A) = 0.01) and E is a deterministic OR, so allow a few pairs off the true equivalence class
		assertTrue(learned.toString(), StructureMetrics.shdCpdag(truth, learned) <= 4);
	}

	@Test
	public void everyPlugInLearnerRunsInAShuffledOrder() throws Exception {
		// CBL-A and CBL-B failed when the list order and the data columns differed; the adapter
		// permutes the columns with the list
		LearningTask task = asiaTask(2000, 3);
		for (StructureLearner learner : LearningBenchmark.defaultLearners().values()) {
			Dag learned = learner.learn(task);
			assertEquals(Arrays.asList(task.getData().getNames()), Arrays.asList(learned.getNames()));
			assertTrue(learner.getName() + " " + learned, StructureMetrics.adjacencyCount(learned) > 3);
		}
	}

	@Test
	public void runScoresLearnersReferencesAndExternalResultsAndWritesTables() throws Exception {
		File work = folder.newFolder("work");
		// an external result for asia, n=200, seed 1: the true arcs, one reversed, one undirected
		File external = new File(work, "external/tool");
		external.mkdirs();
		try (PrintWriter out = new PrintWriter(new File(external, "r.txt"), "UTF-8")) {
			out.println("learner=Tool X");
			out.println("network=asia");
			out.println("size=200");
			out.println("seed=1");
			out.println("status=ok");
			out.println("seconds=0.5");
			for (String arc : new String[] { "T,A", "S,L", "S,B", "T,E", "L,E", "E,X", "B,D", "E,D", "D,B" }) {
				out.println("arc=" + arc);
			}
		}
		StructureLearner failing = new StructureLearner() {
			public String getName() {
				return "Failing";
			}

			public Dag learn(LearningTask task) {
				throw new IllegalStateException("boom");
			}
		};
		StructureLearner slow = new StructureLearner() {
			public String getName() {
				return "Slow";
			}

			public Dag learn(LearningTask task) throws Exception {
				Thread.sleep(5000);
				return new Dag(task.getData().getNames());
			}
		};
		StructureLearner cyclic = new StructureLearner() {
			public String getName() {
				return "Cyclic";
			}

			public Dag learn(LearningTask task) {
				return new Dag(task.getData().getNames()).addArc("A", "T").addArc("T", "E").addArc("E", "A");
			}
		};
		LearningBenchmark bench = new LearningBenchmark().setWork(work).setLog(QUIET)
				.addNetwork("asia", DiscreteBayesNetTest.asia()).setNetworks(Arrays.asList("asia"))
				.setSizes(Arrays.asList(200, 100)).setSeeds(Arrays.asList(1L, 2L)).setTimeoutSeconds(1)
				.addLearner(UnBBayesLearner.k2TrueOrder()).addLearner(failing).addLearner(slow).addLearner(cyclic);
		bench.sample();
		assertTrue(LearningBenchmark.trainFile(work, "asia", 100, 2).isFile());
		assertTrue(new File(work, "data/asia/test.csv").isFile());

		List<LearningBenchmark.Result> results = bench.run();
		// 2 sizes x 2 seeds x (3 references + 4 learners) + 1 external
		assertEquals(29, results.size());
		LearningBenchmark.Result truth = find(results, LearningBenchmark.TRUE_STRUCTURE, 200, 1);
		assertEquals(0, truth.shd);
		assertEquals(0, truth.shdCpdag);
		assertEquals(8, truth.arcs);
		LearningBenchmark.Result trueNet = find(results, LearningBenchmark.TRUE_NETWORK, 200, 1);
		assertTrue(trueNet.testLogLikelihood > truth.testLogLikelihood);
		LearningBenchmark.Result empty = find(results, LearningBenchmark.EMPTY_GRAPH, 200, 1);
		assertEquals(8, empty.shd);
		assertTrue(truth.testLogLikelihood > empty.testLogLikelihood);

		LearningBenchmark.Result tool = find(results, "Tool X", 200, 1);
		assertEquals("ok", tool.status);
		assertEquals(0.5, tool.seconds, 0);
		assertEquals(8, tool.arcs);
		assertEquals(2, tool.shd); // T->A reversed, B-D undirected
		assertFalse(Double.isNaN(tool.testLogLikelihood));

		assertEquals("error", find(results, "Failing", 100, 1).status);
		assertTrue(find(results, "Failing", 100, 1).message.contains("boom"));
		assertEquals("cyclic", find(results, "Cyclic", 100, 1).status);
		assertEquals("timeout", find(results, "Slow", 100, 1).status);
		// after a time-out, larger samples of the same network are skipped
		assertEquals("skipped", find(results, "Slow", 200, 2).status);
		assertEquals("ok", find(results, UnBBayesLearner.k2TrueOrder().getName(), 200, 2).status);

		File csv = new File(work, "out/results.csv");
		File md = new File(work, "out/results.md");
		LearningBenchmark.writeCsv(results, csv);
		bench.writeMarkdown(results, md, "Test run.");
		List<String> lines = Files.readAllLines(csv.toPath(), StandardCharsets.UTF_8);
		assertEquals(30, lines.size());
		assertTrue(lines.get(0).startsWith("network,size,seed,learner,status"));
		String page = new String(Files.readAllBytes(md.toPath()), StandardCharsets.UTF_8);
		assertTrue(page, page.contains("## CPDAG SHD at 200 cases"));
		assertTrue(page, page.contains("| Tool X | 200 | 1/1 |"));
		assertTrue(page, page.contains("| Slow | 100 | 0/2 (timeout, skipped) |"));
	}

	private static LearningBenchmark.Result find(List<LearningBenchmark.Result> results, String learner, int size,
			long seed) {
		for (LearningBenchmark.Result r : results) {
			if (r.learner.equals(learner) && r.size == size && r.seed == seed) {
				return r;
			}
		}
		throw new AssertionError("no row for " + learner + " " + size + " " + seed);
	}
}
