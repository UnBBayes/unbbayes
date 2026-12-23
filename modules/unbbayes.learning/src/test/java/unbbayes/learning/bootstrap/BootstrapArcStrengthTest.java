package unbbayes.learning.bootstrap;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.StringWriter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Random;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.Dataset;
import unbbayes.learning.bench.DiscreteBayesNet;
import unbbayes.learning.bench.LearningTask;
import unbbayes.learning.bench.StructureLearner;
import unbbayes.learning.bench.UnBBayesLearner;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** Tests of bootstrap arc strength and the averaged network (issue #833). */
public class BootstrapArcStrengthTest {

	private static final double EPS = 1e-12;

	/** A data set of {@code n} binary variables A, B, C, ... with {@code cases} random cases. */
	private static Dataset binary(int n, int cases) {
		String[] names = new String[n];
		String[][] states = new String[n][];
		for (int i = 0; i < n; i++) {
			names[i] = String.valueOf((char) ('A' + i));
			states[i] = new String[] { "no", "yes" };
		}
		Random random = new Random(3);
		int[][] rows = new int[cases][n];
		for (int[] row : rows) {
			for (int i = 0; i < n; i++) {
				row[i] = random.nextInt(2);
			}
		}
		return new Dataset(names, states, rows);
	}

	/** A learner that returns the given graphs (as arc lists "A>B", "A-B" undirected) in turn. */
	private static final class Scripted implements StructureLearner {
		private final String[][] graphs;
		private int call;
		final List<LearningTask> tasks = new ArrayList<LearningTask>();

		Scripted(String[]... graphs) {
			this.graphs = graphs;
		}

		@Override
		public String getName() {
			return "Scripted";
		}

		@Override
		public Dag learn(LearningTask task) {
			tasks.add(task);
			String[] arcs = graphs[call++ % graphs.length];
			if (arcs == null) {
				throw new IllegalStateException("scripted failure");
			}
			Dag dag = new Dag(task.getData().getNames());
			for (String arc : arcs) {
				int a = dag.indexOf(arc.substring(0, 1));
				int b = dag.indexOf(arc.substring(2, 3));
				if (arc.charAt(1) == '-') {
					dag.addEdge(a, b);
				} else {
					dag.addArc(a, b);
				}
			}
			return dag;
		}
	}

	/**
	 * Known answer: four scripted networks, counted as returned. A-B is in all four (A->B three times,
	 * B->A once), B-C in two (once undirected), A-C in one.
	 */
	/** A budget that has run out stops after the first resample, which always runs (#1090). */
	@Test
	public void anExpiredBudgetCountsOnlyTheFirstResample() {
		Scripted learner = new Scripted(new String[] { "A>B" }, new String[] { "B>C" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(4).setCpdag(false)
				.setBudget(unbbayes.learning.LearningBudget.ofMillis(0)).run();
		assertTrue(s.isStoppedEarly());
		assertEquals(1, s.getReplicates());
		assertEquals(1, learner.tasks.size());
		assertEquals(1.0, s.getStrength("A", "B"), EPS);
		assertEquals(0.0, s.getStrength("B", "C"), EPS);
	}

	/** A generous budget runs every resample, as no budget does (#1090). */
	@Test
	public void aGenerousBudgetRunsEveryResample() {
		Scripted learner = new Scripted(new String[] { "A>B" }, new String[] { "B>C" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(4).setCpdag(false)
				.setBudget(unbbayes.learning.LearningBudget.ofSeconds(600)).run();
		assertFalse(s.isStoppedEarly());
		assertEquals(4, s.getReplicates());
	}

	/** The budget's cancel flag cancels the run (#1090). */
	@Test
	public void theBudgetsFlagCancels() {
		unbbayes.learning.CancelFlag flag = new unbbayes.learning.CancelFlag();
		flag.cancel();
		try {
			new BootstrapArcStrength(new Scripted(new String[] { "A>B" }), binary(3, 20)).setReplicates(2)
					.setBudget(unbbayes.learning.LearningBudget.ofSeconds(600).withCancelFlag(flag)).run();
			fail("a cancelled bootstrap returned");
		} catch (unbbayes.learning.LearningCancelledException expected) {
			// cancelled
		}
	}

	@Test
	public void countsArcsAndDirectionsAsReturned() {
		Scripted learner = new Scripted(new String[] { "A>B", "B>C" }, new String[] { "A>B", "B-C" },
				new String[] { "A>B" }, new String[] { "B>A", "A>C" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(4).setCpdag(false).run();
		assertEquals(4, s.getReplicates());
		assertEquals(0, s.getFailed());
		assertEquals(1.0, s.getStrength("A", "B"), EPS);
		assertEquals(0.75, s.getDirection("A", "B"), EPS);
		assertEquals(0.25, s.getDirection("B", "A"), EPS);
		assertEquals(0.5, s.getStrength("B", "C"), EPS);
		assertEquals(0.75, s.getDirection("B", "C"), EPS); // 1 + 1/2 of 2
		assertEquals(0.25, s.getStrength("C", "A"), EPS);
		assertEquals(1.0, s.getDirection("A", "C"), EPS);
		assertEquals(0.0, s.getDirection("C", "A"), EPS);

		// ordered pairs seen at least once, strongest first
		List<String> listed = new ArrayList<String>();
		for (ArcStrength arc : s.list()) {
			listed.add(arc.getFrom() + ">" + arc.getTo());
		}
		assertEquals(Arrays.asList("A>B", "B>A", "B>C", "C>B", "A>C"), listed);

		// strength above 0.5: only A-B, oriented A->B; above 0.2: also B->C and A->C
		assertEquals("[A->B]", s.averagedNetwork(0.5).toString());
		assertEquals("[A->B, A->C, B->C]", s.averagedNetwork(0.2).toString());
		// A->B has direction 0.75: oriented only below a direction threshold of 0.75
		assertEquals("[A->B]", s.averagedNetwork(0.5, 0.7).toString());
		Dag cautious = s.averagedNetwork(0.5, 0.75);
		assertTrue(cautious.hasEdge(0, 1));
		assertEquals(2, cautious.arcCount());
	}

	/** With the default (equivalence classes), a lone arc has no direction: half each way. */
	@Test
	public void equivalenceClassesLeaveUndecidedArcsHalfAndHalf() {
		Scripted learner = new Scripted(new String[] { "A>B" }, new String[] { "A>C", "B>C" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(2).run();
		assertEquals(0.5, s.getStrength("A", "B"), EPS);
		assertEquals(0.5, s.getDirection("A", "B"), EPS); // A->B alone is not compelled
		assertEquals(0.5, s.getStrength("A", "C"), EPS);
		assertEquals(1.0, s.getDirection("A", "C"), EPS); // the v-structure A->C<-B is
		assertEquals(1.0, s.getDirection("B", "C"), EPS);
		// a tie gives an undirected edge (two opposite arcs)
		Dag averaged = s.averagedNetwork(0.4);
		assertTrue(averaged.hasEdge(0, 1));
		assertTrue(averaged.hasArc(0, 2) && !averaged.hasArc(2, 0));
	}

	/** Failures and cyclic graphs are left out and reported. */
	@Test
	public void leavesOutFailuresAndCycles() {
		Scripted learner = new Scripted(new String[] { "A>B" }, null, new String[] { "A>B", "B>C", "C>A" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(3).run();
		assertEquals(1, s.getReplicates());
		assertEquals(2, s.getFailed());
		assertTrue(s.getFirstFailure(), s.getFirstFailure().startsWith("resample 2: "));
		assertEquals(1.0, s.getStrength("A", "B"), EPS);

		try {
			new BootstrapArcStrength(new Scripted((String[]) null), binary(3, 20)).setReplicates(2).run();
			fail("all resamples failed");
		} catch (IllegalStateException expected) {
			assertTrue(expected.getMessage().contains("scripted failure"));
		}
	}

	/** Arcs that would close a cycle in the averaged network become undirected, weakest first. */
	@Test
	public void averagedNetworkBreaksCyclesWithUndirectedEdges() {
		// A->B in 4, B->C in 3, C->A in 2 of 4 resamples: all above 0.4, together a cycle
		Scripted learner = new Scripted(new String[] { "A>B", "B>C", "C>A" }, new String[] { "A>B", "B>C", "C>A" },
				new String[] { "A>B", "B>C" }, new String[] { "A>B" });
		ArcStrengths s = new BootstrapArcStrength(learner, binary(3, 20)).setReplicates(4).setCpdag(false).run();
		Dag averaged = s.averagedNetwork(0.4);
		assertTrue(averaged.hasArc(0, 1) && !averaged.hasArc(1, 0));
		assertTrue(averaged.hasArc(1, 2) && !averaged.hasArc(2, 1));
		assertTrue(averaged.hasEdge(0, 2)); // C->A would close the cycle
		try {
			s.averagedNetwork(1.0);
			fail("1 keeps nothing");
		} catch (IllegalArgumentException expected) {
			// a threshold must be below 1
		}
	}

	/** The resamples have the requested size, the data's variables and the given order; seeds repeat. */
	@Test
	public void resamplesAreSeededAndSized() throws Exception {
		Dataset data = binary(4, 50);
		Scripted first = new Scripted(new String[0]);
		new BootstrapArcStrength(first, data).setReplicates(3).setSampleSize(30).setSeed(9)
				.setOrder(new int[] { 3, 2, 1, 0 }).run();
		assertEquals(3, first.tasks.size());
		for (LearningTask task : first.tasks) {
			assertEquals(30, task.getData().size());
			assertTrue(Arrays.equals(new int[] { 3, 2, 1, 0 }, task.getPresentationOrder()));
		}
		Scripted second = new Scripted(new String[0]);
		new BootstrapArcStrength(second, data).setReplicates(3).setSampleSize(30).setSeed(9).run();
		for (int r = 0; r < 3; r++) {
			assertTrue(Arrays.deepEquals(first.tasks.get(r).getData().getRows(),
					second.tasks.get(r).getData().getRows()));
		}
		assertFalse(Arrays.deepEquals(first.tasks.get(0).getData().getRows(),
				first.tasks.get(1).getData().getRows()));
	}

	/**
	 * Asia with 5,000 cases and algorithm B: the six true arcs that the data show clearly are in
	 * every resample; D's second parent E, which the data hardly tell apart from L (tuberculosis is
	 * rare, so "either" is almost "lung cancer"), is in most, with the v-structure direction; Asia
	 * and X-ray are never joined. The averaged network keeps the seven true connections except
	 * A-T (11 visits to Asia in 1,000 patients are too few).
	 */
	@Test
	public void asiaStrongArcsAreSureAndVStructuresDirected() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File("src/test/resources/bench/asia.net"));
		DiscreteBayesNet truth = DiscreteBayesNet.fromNetwork(net);
		Dataset data = truth.sample(5000, new Random(7));
		ArcStrengths s = new BootstrapArcStrength(UnBBayesLearner.b(), data).setReplicates(20).setSeed(1).run();
		assertEquals(20, s.getReplicates());
		String[][] clear = { { "S", "B" }, { "S", "L" }, { "B", "D" }, { "E", "X" }, { "L", "E" }, { "T", "E" } };
		for (String[] pair : clear) {
			assertTrue(pair[0] + "-" + pair[1] + " " + s.getStrength(pair[0], pair[1]),
					s.getStrength(pair[0], pair[1]) >= 0.9);
		}
		assertTrue("E-D " + s.getStrength("E", "D"), s.getStrength("E", "D") >= 0.5);
		assertTrue("E->D " + s.getDirection("E", "D"), s.getDirection("E", "D") >= 0.7);
		assertTrue(s.getDirection("B", "D") > 0.5);
		assertEquals(0.0, s.getStrength("A", "X"), EPS);
		Dag averaged = s.averagedNetwork(0.5);
		for (String[] pair : clear) {
			assertTrue(averaged.toString(), averaged.adjacent(averaged.indexOf(pair[0]), averaged.indexOf(pair[1])));
		}
		assertTrue(averaged.toString(), averaged.hasArc(averaged.indexOf("E"), averaged.indexOf("D")));
		assertFalse(averaged.toString(), averaged.hasArc(averaged.indexOf("D"), averaged.indexOf("E")));
		StringWriter csv = new StringWriter();
		s.writeCsv(csv);
		assertTrue(csv.toString(), csv.toString().startsWith("from,to,strength,direction\n"));
	}

	/** The averaged-network learner plugs into the benchmark like any other learner. */
	@Test
	public void averagedNetworkLearnerReturnsTheAveragedNetwork() throws Exception {
		Scripted base = new Scripted(new String[] { "A>B" }, new String[] { "A>B" }, new String[] { "B>C" });
		AveragedNetworkLearner learner = new AveragedNetworkLearner(base, 3, 0.5);
		assertEquals("Scripted; bootstrap 3 > 0.5", learner.getName());
		assertEquals("Scripted; bootstrap 3 > 0.5; direction > 0.75",
				new AveragedNetworkLearner(base, 3, 0.5, 0.75).getName());
		Dataset data = binary(3, 20);
		Dag dag = learner.learn(new LearningTask("t", data, 4, new int[] { 0, 1, 2 }, new int[] { 2, 1, 0 }));
		assertTrue(dag.hasEdge(0, 1)); // A-B in 2 of 3, its direction undecided (CPDAG)
		assertEquals(2, dag.arcCount());
		assertTrue(Arrays.equals(new int[] { 2, 1, 0 }, base.tasks.get(0).getPresentationOrder()));
	}

	/** The Learning plug-in's data (variable list, matrix, repetitions) become a data set. */
	@Test
	public void datasetFromLearningData() {
		LearningNode a = node("A", 0, "x", "y");
		LearningNode skipped = node("Id", 1, "1", "2");
		skipped.setParticipa(false);
		LearningNode b = node("B", 2, "u", "v", "w");
		int[][] matrix = { { 0, 0, 2 }, { 1, 1, 0 } };
		Dataset data = Dataset.fromLearningData(Arrays.asList(a, skipped, b), matrix, new int[] { 2, 1 }, true);
		assertEquals(Arrays.asList("A", "B"), Arrays.asList(data.getNames()));
		assertEquals(3, data.size());
		assertTrue(Arrays.deepEquals(new int[][] { { 0, 2 }, { 0, 2 }, { 1, 0 } }, data.getRows()));
		assertEquals("w", data.getStates(1)[2]);
		assertEquals(2, Dataset.fromLearningData(Arrays.asList(a, b), matrix, null, false).size());
		matrix[1][2] = -1;
		try {
			Dataset.fromLearningData(Arrays.asList(a, b), matrix, null, false);
			fail("missing value");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("case 2"));
		}
	}

	private static LearningNode node(String name, int pos, String... states) {
		LearningNode node = new LearningNode(name, pos);
		node.setParticipa(true);
		node.removeStates();
		for (String state : states) {
			node.appendState(state);
		}
		return node;
	}
}
