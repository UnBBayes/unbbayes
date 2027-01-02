package unbbayes.learning.virtualevidence;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import unbbayes.util.ResourceController;
import java.util.Locale;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.UniformTableFunction;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * This is the default unit test for
 * {@link CSVLikelihoodEvidenceParameterLearning}
 * 
 * @author Shou Matsumoto
 */
public class CSVLikelihoodEvidenceParameterLearningTest {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		// enable debug just temporarily for this class
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning#run()}.
	 */
	@Test
//	@Ignore("Still under adjustment")
	public final void test() throws Exception {

		// build simple DEF network and training data
		ProbabilisticNetwork net = buildTestNet();
		InputStream csvStream = buildTrainingDataStream();

		// network should contain the nodes {D,E,F}
		int numNodesBefore = net.getNodeCount();
		assertEquals(3, numNodesBefore);

		// the CPTs should be uniform
		for (Node node : net.getNodes()) {

			assertTrue(node instanceof ProbabilisticNode);

			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int cell = 0; cell < table.tableSize(); cell++) {
				assertEquals(node.toString(), 1f / node.getStatesSize(), table.getValue(cell), 0.000005f);
			}
		}

		// the object to test
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, csvStream);
		assertNotNull(learner);

		// run parameter learning
		learner.run();

		// make sure the number of nodes in the net did not change
		// (virtual nodes should be absorbed)
		assertEquals(numNodesBefore, net.getNodeCount());

		// Probability of class variable should remain uniform
		PotentialTable table = ((ProbabilisticNode) net.getNode("D")).getProbabilityFunction();
		assertEquals(3, table.tableSize());
		for (int cell = 0; cell < table.tableSize(); cell++) {
			assertEquals(1f / 3f, table.getValue(cell), 0.00005f);
		}

		// probabilities of E should have changed
		table = ((ProbabilisticNode) net.getNode("E")).getProbabilityFunction();
		assertEquals(3 * 2, table.tableSize());
		// P(E=true|D=state0) = (1 + 0.9 + 0.85) / (2 + 2), see #4238
		// Index of (E=true,D=state0) = 1*1 + 2*0 = 1
		// (because true is index 1 and state0 is index 0)
		assertEquals(.6875f, table.getValue(1), .000005f);
		// P(E=true|D=state1) = (1 + 0.4445 + 0.5) / 4
		// Index of (E=true,D=state1) = 1*1 + 2*1 = 3
		// (because true is index 1 and state1 is index 1)
		assertEquals(.486125f, table.getValue(3), .000005f);
		// P(E=true|D=state2) = (1 + 0.15 + 0.1) / 4
		// Index of (E=true,D=state2) = 1*1 + 2*2 = 5
		// (because true is index 1 and state2 is index 2)
		assertEquals(.3125f, table.getValue(5), .000005f);

		// probabilities of F should have changed
		table = ((ProbabilisticNode) net.getNode("F")).getProbabilityFunction();
		assertEquals(3 * 2, table.tableSize());
		// P(F=T|D=state0) = (1 + 0.2 + 0.1) / 4
		// Index of (F=T,D=state0) = 1*0 + 2*0 = 0
		// (because T is index 0 and state0 is index 0)
		assertEquals(.325f, table.getValue(0), .000005f);
		// P(F=T|D=state1) = (1 + 0.55 + 0.45) / 4
		// Index of (F=T,D=state1) = 1*0 + 2*1 = 2
		// (because T is index 0 and state1 is index 1)
		assertEquals(.5f, table.getValue(2), .000005f);
		// P(F=T|D=state2) = (1 + 0.9 + 0.95) / 4
		// Index of (F=T,D=state2) = 1*0 + 2*2 = 4
		// (because T is index 0 and state2 is index 2)
		assertEquals(.7125f, table.getValue(4), .000005f);
	}

	/**
	 * @return the "E<-D->F" network. D will have 3 states; E and F will be booleans
	 *         . The name of the states of D will be {"state0", "state1", "state2").
	 *         All CPTs will be uniform. "D" will be the 1st node in the
	 *         {@link ProbabilisticNetwork#getNodes()}. The states of "E" will be
	 *         {false, true}. The states of F will be {T, F}
	 * @throws InvalidParentException
	 */
	private ProbabilisticNetwork buildTestNet() throws InvalidParentException {

		// create the network
		ProbabilisticNetwork net = new ProbabilisticNetwork("DEFTestNet");

		// create the nodes
		ProbabilisticNode nodeD = new ProbabilisticNode();
		nodeD.setName("D");
		nodeD.appendState("state0");
		nodeD.appendState("state1");
		nodeD.appendState("state2");
		nodeD.getProbabilityFunction().addVariable(nodeD);
		net.addNode(nodeD);

		ProbabilisticNode nodeE = new ProbabilisticNode();
		nodeE.setName("E");
		nodeE.appendState("false");
		nodeE.appendState("true");
		nodeE.getProbabilityFunction().addVariable(nodeE);
		net.addNode(nodeE);

		ProbabilisticNode nodeF = new ProbabilisticNode();
		nodeF.setName("F");
		nodeF.appendState("T");
		nodeF.appendState("F");
		nodeF.getProbabilityFunction().addVariable(nodeF);
		net.addNode(nodeF);

		// add arc D->E
		net.addEdge(new Edge(nodeD, nodeE));
		// add arc D->F
		net.addEdge(new Edge(nodeD, nodeF));

		// fill CPTs with uniform distribution
		UniformTableFunction tableFunction = new UniformTableFunction();
		tableFunction.applyFunction(nodeD.getProbabilityFunction());
		tableFunction.applyFunction(nodeE.getProbabilityFunction());
		tableFunction.applyFunction(nodeF.getProbabilityFunction());

		return net;
	}

	/**
	 * Generates a likelihood evidence training data in the following format (but
	 * without the tabs):
	 * 
	 * <pre>
	 * D,	E,	F
	 * state1, 0.4445, 0.55
	 * state0, 0.9, 0.2
	 * state2, 0.15, 0.9
	 * state0, 0.85, 0.1
	 * state1, 0.5, 0.45
	 * state2, 0.1, 0.95
	 * </pre>
	 * 
	 * @param net  : the network generated with {@link #buildTestNet()}
	 * @param seed : the random seed to use
	 * 
	 * @return an input stream for this data.
	 */
	private InputStream buildTrainingDataStream() {

		// Use a string to generate data.

		// Generate header D,E,F
		StringBuilder builder = new StringBuilder("D,E,F\n");

		// the data
		builder.append("state1,0.4445,0.55\n");
		builder.append("state0,0.9,0.2\n");
		builder.append("state2,0.15,0.9\n");
		builder.append("state0,0.85,0.1\n");
		builder.append("state1,0.5,0.45\n");
		builder.append("state2,0.1,0.95\n");

		// convert the string to input stream
		return new ByteArrayInputStream(builder.toString().getBytes());
	}

	/**
	 * Test method for
	 * {@link unbbayes.learning.virtualevidence.CSVLikelihoodEvidenceParameterLearning#run()}
	 * with Vehicle identification model.
	 */
	@Test
	public final void testVehicleData() throws Exception {

		// load the vehicle identification BN
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(getClass().getResource("Vehicle.net").toURI()));

		// load the vehicle CSV data
		InputStream csvStream = new FileInputStream(new File(getClass().getResource("Vehicle_Data.csv").toURI()));

		// network should contain the nodes {Vehicle_Type, Fast, Large, CO2}
		int numNodesBefore = net.getNodeCount();
		assertEquals(4, numNodesBefore);

		// the CPTs should be uniform
		for (Node node : net.getNodes()) {

			assertTrue(node instanceof ProbabilisticNode);

			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int cell = 0; cell < table.tableSize(); cell++) {
				assertEquals(node.toString(), 1f / node.getStatesSize(), table.getValue(cell), 0.000005f);
			}
		}

		// the object to test
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, csvStream);
		assertNotNull(learner);

		// run parameter learning
		learner.run();

		// make sure the number of nodes in the net did not change
		// (virtual nodes should be absorbed)
		assertEquals(numNodesBefore, net.getNodeCount());

		// Check probabilities
		for (Node node : net.getNodes()) {

			assertTrue(node instanceof ProbabilisticNode);

			// check if this is the class variable
			if (node.getName().equalsIgnoreCase("Vehicle_Type")) {
				// CPT of class variable should remain uniform
				// (because there are 20 rows for each vehicle type)
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				assertEquals(3, table.tableSize());
				for (int cell = 0; cell < table.tableSize(); cell++) {
					assertEquals(1f / 3f, table.getValue(cell), 0.00005f);
				}
			} else {
				// CPT of non-class variables should have changed to non-uniform.
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();

				boolean isUniform = true;
				for (int cell = 0; cell < table.tableSize(); cell++) {
					if (Math.abs(table.getValue(cell) - (1f / node.getStatesSize())) >= 0.00005f) {
						isUniform = false;
						break;
					}
				}
				assertFalse(node.toString(), isUniform);
			}
		}
	}

	/**
	 * Cells that are not a likelihood are reported with their row and column, and the rest of
	 * their row is still used (issue #374).
	 */
	@Test
	public final void testReportsSkippedCells() throws Exception {
		ProbabilisticNetwork net = buildTestNet();
		String data = "D,E,F\n" //
				+ "state1,0.4445,0.55\n" //
				+ "state0,abc,0.2\n" // row 2, column 2 (E): not a number
				+ "state2,0.15,1.5\n" // row 3, column 3 (F): not in [0,1]
				+ "state0,0.85,0.1\n";
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, new ByteArrayInputStream(data.getBytes("UTF-8")));
		learner.run();

		assertEquals(learner.getSkippedCells().toString(), 2, learner.getSkippedCells().size());
		String first = learner.getSkippedCells().get(0);
		assertTrue(first, first.startsWith("row 2, column 2 (E): \"abc\""));
		String second = learner.getSkippedCells().get(1);
		assertTrue(second, second.startsWith("row 3, column 3 (F): \"1.5\""));

		// a clean run clears the report
		learner.setNet(buildTestNet());
		learner.setData(buildTrainingDataStream());
		learner.run();
		assertTrue(learner.getSkippedCells().toString(), learner.getSkippedCells().isEmpty());
	}

	/** Each record is a case of its own, so P(clue = true | class) is (1 + sum of its numbers) / (2 + number of records) (#4238). */
	@Test
	public final void eachRecordIsACaseOfItsOwn() throws Exception {
		assertLearned((1 + 0.6f) / 3, times(1, "yes,0.6")); // 0.533
		assertLearned((1 + 60f) / 102, times(100, "yes,0.6")); // 0.598
		assertLearned((1 + 54f + 4f) / 102, times(60, "yes,0.9"), times(40, "yes,0.1")); // 0.578
		assertLearned(0.5f, "yes,1\n", "yes,0\n"); // they contradict each other
		assertLearned(100f / 102, times(99, "yes,1"), "yes,0\n"); // 0.980
		assertLearned((1 + 1f + 0f + 0.9f) / 5, "yes,1\n", "yes,0\n", "yes,0.9\n"); // 0.58
	}

	/** The columns of the other class state and the class itself, by hand; and the same file twice gives the same tables. */
	@Test
	public final void theTablesBeforeDoNotCount() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		String data = "D,E\nyes,0.9\nyes,0.7\nno,0.2\nyes,0.5\nno,0.1\n";
		for (int run = 0; run < 2; run++) {
			learn(net, data);
			assertTable(net, "D", 3f / 7, 4f / 7);
			assertTable(net, "E", 1 - 1.3f / 4, 1.3f / 4, 1 - 3.1f / 5, 3.1f / 5);
		}
	}

	/** After the training, the same algorithm answers from the learned tables, and a finding doesn't put the old ones back (#4238). */
	@Test
	public final void aFindingAfterTheTrainingUsesTheLearnedTables() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		CSVLikelihoodEvidenceParameterLearning learner = learn(net, "D,E\nyes,0.9\nyes,0.9\nyes,0.9\nno,0.1\n");
		ProbabilisticNode kind = (ProbabilisticNode) net.getNode("D"), clue = (ProbabilisticNode) net.getNode("E");
		float no = 1.1f / 3, yes = 3.7f / 5;
		assertEquals(4f / 6, kind.getMarginalAt(1), 0.00001f);
		assertEquals((2 * no + 4 * yes) / 6, clue.getMarginalAt(1), 0.00001f);

		kind.addFinding(1);
		learner.getAlgorithm().propagate();
		assertEquals(yes, clue.getMarginalAt(1), 0.00001f);
		// the tables stay as learned (#4282)
		assertEquals(yes, clue.getProbabilityFunction().getValue(3), 0.00001f);
	}

	/** A finding after the training, taken back with reset, leaves the learned tables as they were (#4282). */
	@Test
	public final void aFindingAfterTheTrainingLeavesTheLearnedTables() throws Exception {
		// X stands apart, so the network is disconnected
		ProbabilisticNetwork net = net("D", "E", "X", "D>E");
		CSVLikelihoodEvidenceParameterLearning learner = learn(net, "D,E\nyes,0.9\nyes,0.9\nyes,0.9\nno,0.1\n");
		ProbabilisticNode kind = (ProbabilisticNode) net.getNode("D"), clue = (ProbabilisticNode) net.getNode("E");
		float no = 1.1f / 3, yes = 3.7f / 5;

		for (int state = 0; state < 2; state++) {
			kind.addFinding(state);
			learner.getAlgorithm().propagate();
			learner.getAlgorithm().reset();

			assertTable(net, "D", 2f / 6, 4f / 6);
			assertTable(net, "E", 1 - no, no, 1 - yes, yes);
			assertEquals(4f / 6, kind.getMarginalAt(1), 0.00001f);
			assertEquals((2 * no + 4 * yes) / 6, clue.getMarginalAt(1), 0.00001f);
			assertEquals(0.5f, ((ProbabilisticNode) net.getNode("X")).getMarginalAt(1), 0.00001f);
		}
	}

	/** One tested record changes nothing for the next one, nor the tables (#4282). */
	@Test
	public final void eachTestedRecordGetsTheSameAnswer() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		learn(net, "D,E\nyes,0.9\nyes,0.9\nyes,0.9\nno,0.1\n");
		float no = 1.1f / 3, yes = 3.7f / 5;
		final java.util.List<Float> answers = new java.util.ArrayList<Float>();
		CSVLikelihoodEvidenceTesting testing = new CSVLikelihoodEvidenceTesting() {
			@Override
			public void saveEvidence(File file, Graph graph) {
				answers.add(((ProbabilisticNode) net.getNode("D")).getMarginalAt(1));
			}
		};
		testing.setNet(net);
		testing.setData(new ByteArrayInputStream("D,E\nyes,0.9\nyes,0.9\n".getBytes("UTF-8")));

		testing.run();

		assertEquals(answers.toString(), 2, answers.size());
		assertEquals(answers.toString(), answers.get(0), answers.get(1), 0.00001f);
		assertTable(net, "D", 2f / 6, 4f / 6);
		assertTable(net, "E", 1 - no, no, 1 - yes, yes);
	}

	/** With its own output the result has the header and one line of probabilities for each record (#3810). */
	@Test
	public final void theResultHasTheHeaderAndOneLineForEachRecord() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		learn(net, "D,E\nyes,0.9\nyes,0.9\nyes,0.9\nno,0.1\n");
		java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
		CSVLikelihoodEvidenceTesting.getInstance(net,
				new ByteArrayInputStream("D,E\nyes,0.9\nno,0.1\n".getBytes("UTF-8")), output).run();

		String[] lines = output.toString("UTF-8").split("\n");
		assertEquals(Arrays.toString(lines), 3, lines.length);
		assertEquals("no,yes", lines[0]);
		// from P(D = yes) = 4/6, and P(E = yes | D) = 1.1/3 for no and 3.7/5 for yes
		float[] likelihoods = { 0.9f, 0.1f };
		for (int row = 0; row < likelihoods.length; row++) {
			float l = likelihoods[row];
			float no = 2f / 6 * (l * 1.1f / 3 + (1 - l) * (1 - 1.1f / 3));
			float yes = 4f / 6 * (l * 3.7f / 5 + (1 - l) * (1 - 3.7f / 5));
			String[] cells = lines[row + 1].split(",");
			assertEquals(lines[row + 1], 2, cells.length);
			assertEquals(no / (no + yes), Float.parseFloat(cells[0]), 0.00001f);
			assertEquals(yes / (no + yes), Float.parseFloat(cells[1]), 0.00001f);
		}
	}

	/** Runs at the same time don't write into each other's result (#3810). */
	@Test
	public final void runsAtTheSameTimeKeepTheirOwnRows() throws Exception {
		java.util.concurrent.ExecutorService threads = java.util.concurrent.Executors.newFixedThreadPool(4);
		try {
			java.util.List<java.util.concurrent.Callable<Void>> tasks = new java.util.ArrayList<java.util.concurrent.Callable<Void>>();
			for (int thread = 0; thread < 4; thread++) {
				final ProbabilisticNetwork net = net("D", "E", "D>E");
				tasks.add(() -> {
					for (int run = 0; run < 25; run++) {
						java.io.ByteArrayOutputStream output = new java.io.ByteArrayOutputStream();
						CSVLikelihoodEvidenceTesting.getInstance(net,
								new ByteArrayInputStream("D,E\nyes,0.9\nno,0.1\n".getBytes("UTF-8")), output).run();
						String result = output.toString("UTF-8");
						assertEquals(result, 3, result.split("\n").length);
					}
					return null;
				});
			}
			for (java.util.concurrent.Future<Void> task : threads.invokeAll(tasks)) {
				task.get();
			}
		} finally {
			threads.shutdown();
		}
	}

	/** A run that stops at a later row leaves no temporary file behind (#3810). */
	@Test
	public final void aFailedRunLeavesNoTemporaryFile() throws Exception {
		final java.util.List<File> written = new java.util.ArrayList<File>();
		CSVLikelihoodEvidenceTesting testing = new CSVLikelihoodEvidenceTesting() {
			@Override
			public void saveEvidence(File file, Graph graph) throws java.io.IOException {
				if (!written.isEmpty()) {
					throw new java.io.IOException("the second row fails");
				}
				super.saveEvidence(file, graph);
				written.add(file);
			}
		};
		testing.setNet(net("D", "E", "D>E"));
		testing.setData(new ByteArrayInputStream("D,E\nyes,0.9\nno,0.1\n".getBytes("UTF-8")));
		testing.setOutput(new java.io.ByteArrayOutputStream());

		try {
			testing.run();
			fail();
		} catch (java.io.UncheckedIOException e) {
			assertEquals("the second row fails", e.getCause().getMessage());
		}

		assertEquals(1, written.size());
		assertFalse(written.get(0).toString(), written.get(0).exists());
	}

	/** A cell without a number is no finding, not the number of the record before (#4282). */
	@Test
	public final void anEmptyCellKeepsNoNumberFromTheRecordBefore() throws Exception {
		for (String record : new String[] { "yes,,0.2", "yes,," }) {
			assertEquals(record, tested(record).get(0), tested("yes,0.9,0.95", record).get(1), 0.00001f);
		}
	}

	/** P(D = yes) for each record, on the same network. */
	private static java.util.List<Float> tested(String... records) throws Exception {
		final ProbabilisticNetwork net = net("D", "E", "F", "D>E", "D>F");
		learn(net, "D,E,F\nyes,0.9,0.8\nyes,0.9,0.7\nyes,0.9,0.9\nno,0.1,0.2\n");
		final java.util.List<Float> answers = new java.util.ArrayList<Float>();
		CSVLikelihoodEvidenceTesting testing = new CSVLikelihoodEvidenceTesting() {
			@Override
			public void saveEvidence(File file, Graph graph) {
				answers.add(((ProbabilisticNode) net.getNode("D")).getMarginalAt(1));
			}
		};
		testing.setNet(net);
		testing.setData(new ByteArrayInputStream(("D,E,F\n" + String.join("\n", records) + "\n").getBytes("UTF-8")));
		testing.run();
		assertEquals(answers.toString(), records.length, answers.size());
		return answers;
	}

	/** A skipped cell counts neither in the sum nor in the number of records of its clue; NaN is no number from 0 to 1. */
	@Test
	public final void aSkippedCellDoesNotCount() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "F", "D>E", "D>F");
		CSVLikelihoodEvidenceParameterLearning learner = learn(net, "D,E,F\nyes,0.9,0.4\nyes,NaN,0.4\nyes,,0.4\nyes,1.5,0.4\nyes,-0.1,0.4\n");
		assertEquals(learner.getSkippedCells().toString(), 4, learner.getSkippedCells().size());
		assertTable(net, "D", 1f / 7, 6f / 7);
		assertTable(net, "E", 0.5f, 0.5f, 1 - 1.9f / 3, 1.9f / 3);
		assertTable(net, "F", 0.5f, 0.5f, 1 - 3f / 7, 3f / 7);
	}

	@Test
	public final void aClassStateWithoutRecordsIsNamed() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		assertEquals(Arrays.asList("no"), learn(net, "D,E\nyes,0.9\n").getClassStatesWithoutRecords());
		assertTable(net, "E", 0.5f, 0.5f, 1 - 1.9f / 3, 1.9f / 3);
		assertEquals(Collections.emptyList(), learn(net, "D,E\nyes,0.9\nno,0.9\n").getClassStatesWithoutRecords());
	}

	/** The states that aren't "true" share the rest equally: (1 + sum) / (3 + n), and (1 + (n - sum) / 2) / (3 + n) for each other one. */
	@Test
	public final void aClueWithThreeStates() throws Exception {
		ProbabilisticNetwork net = net("D", "E:a/yes/b", "D>E");
		learn(net, "D,E\nyes,0.9\nyes,0.7\n");
		assertTable(net, "E", 1f / 3, 1f / 3, 1f / 3, 1.2f / 5, 2.6f / 5, 1.2f / 5);
	}

	/** The file says nothing about X: the tables are the same for each of its states. */
	@Test
	public final void otherParentsOfAClueOrOfTheClass() throws Exception {
		String data = "D,E\nyes,0.9\nyes,0.8\nno,0.3\n";
		float no = 1.3f / 3, yes = 2.7f / 4;
		ProbabilisticNetwork net = net("D", "E", "X", "D>E", "X>E");
		learn(net, data);
		assertTable(net, "E", 1 - no, no, 1 - yes, yes, 1 - no, no, 1 - yes, yes);
		assertTable(net, "X", 0.5f, 0.5f);

		net = net("D", "E", "X", "X>E", "D>E");
		learn(net, data);
		assertTable(net, "E", 1 - no, no, 1 - no, no, 1 - yes, yes, 1 - yes, yes);

		net = net("D", "E", "X", "X>D", "D>E");
		learn(net, data);
		assertTable(net, "D", 0.4f, 0.6f, 0.4f, 0.6f);
		assertTable(net, "E", 1 - no, no, 1 - yes, yes);
	}

	/** Without an arc from the class to the clue there is no table to learn. No table changes, and the message names the clue. */
	@Test
	public final void aClueThatIsNoChildOfTheClassStopsTheRun() throws Exception {
		for (String[] arcs : new String[][] { { "D", "E", "X", "D>X" }, { "D", "E", "X", "D>X", "X>E" }, { "D", "E", "X", "D>X", "E>D" } }) {
			ProbabilisticNetwork net = net(arcs);
			try {
				learn(net, "D,X,E\nyes,0.9,0.9\n");
				fail(Arrays.toString(arcs));
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("E") && e.getMessage().contains("D"));
			}
			assertTable(net, "X", 0.5f, 0.5f, 0.5f, 0.5f);
			for (Node node : net.getNodes()) {
				assertEquals(node.toString(), 0.5f, ((ProbabilisticNode) node).getProbabilityFunction().getValue(0), 0f);
			}
		}
	}

	/** Findings that can't all be true gave a row of zeros. */
	@Test
	public final void testingRefusesFindingsThatCannotAllBeTrue() throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		PotentialTable table = ((ProbabilisticNode) net.getNode("E")).getProbabilityFunction();
		for (int cell = 0; cell < 4; cell++) {
			table.setValue(cell, 1 - cell % 2); // E is never true
		}
		final int[] saved = new int[1];
		CSVLikelihoodEvidenceTesting testing = new CSVLikelihoodEvidenceTesting() {
			@Override
			public void saveEvidence(File file, Graph graph) {
				saved[0]++;
			}
		};
		testing.setNet(net);
		testing.setData(new ByteArrayInputStream("D,E\nyes,0.5\nyes,1\n".getBytes("UTF-8")));
		try {
			testing.run();
			fail("E can't be true");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("record 2") && e.getMessage().contains("can't all be true"));
		}
		assertEquals("only the first record has an answer", 1, saved[0]);
	}

	private static String times(int n, String row) {
		StringBuilder rows = new StringBuilder();
		for (int i = 0; i < n; i++) {
			rows.append(row).append('\n');
		}
		return rows.toString();
	}

	/** Learns E from records of the class state yes, and compares P(E = yes | D = yes) with the calculation by hand. */
	private static void assertLearned(float expected, String... rows) throws Exception {
		ProbabilisticNetwork net = net("D", "E", "D>E");
		StringBuilder data = new StringBuilder("D,E\n");
		for (String row : rows) {
			data.append(row);
		}
		learn(net, data.toString());
		assertTable(net, "E", 0.5f, 0.5f, 1 - expected, expected);
	}

	private static CSVLikelihoodEvidenceParameterLearning learn(ProbabilisticNetwork net, String data) throws Exception {
		CSVLikelihoodEvidenceParameterLearning learner = (CSVLikelihoodEvidenceParameterLearning) CSVLikelihoodEvidenceParameterLearning
				.getInstance(net, new ByteArrayInputStream(data.getBytes("UTF-8")));
		learner.run();
		return learner;
	}

	private static void assertTable(ProbabilisticNetwork net, String name, float... expected) {
		PotentialTable table = ((ProbabilisticNode) net.getNode(name)).getProbabilityFunction();
		float[] values = new float[table.tableSize()];
		for (int cell = 0; cell < values.length; cell++) {
			values[cell] = table.getValue(cell);
		}
		assertArrayEquals(name + ": " + Arrays.toString(values), expected, values, 0.000005f);
	}

	/** Nodes such as "D" (no, yes) or "E:a/yes/b", then arcs such as "D>E"; every table is uniform. */
	private static ProbabilisticNetwork net(String... parts) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		for (String part : parts) {
			if (part.contains(">")) {
				net.addEdge(new Edge(net.getNode(part.substring(0, 1)), net.getNode(part.substring(2))));
				continue;
			}
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(part.substring(0, 1));
			for (String state : (part.contains(":") ? part.substring(2) : "no/yes").split("/")) {
				node.appendState(state);
			}
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
		}
		for (Node node : net.getNodes()) {
			new UniformTableFunction().applyFunction(((ProbabilisticNode) node).getProbabilityFunction());
		}
		return net;
	}

	/** A state is surely true only by its whole name, and only if no other state of the node has such a name (#4532). */
	@Test
	public final void theSureTrueState() {
		for (String name : CSVLikelihoodEvidenceParameterLearning.TRUE_STATE_NAMES) {
			if (name.equals("1") || name.equals("t")) {
				continue;
			}
			assertEquals(name, 0, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue(name, "other")));
			assertEquals(name, 1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("other", " " + name.toUpperCase() + " ")));
		}
		assertEquals(1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("untrue", "true")));
		assertEquals(1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("low", "present", "high")));
		assertEquals(-1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("yes", "true")));
		assertEquals(-1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("low", "high")));
		assertEquals(-1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("absent", "trueish")));
	}

	/** 1 and t are sure only beside 0 and f: elsewhere they can be a level or a letter. */
	@Test
	public final void oneAndTNeedTheirOpposite() {
		assertEquals(1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("0", "1")));
		assertEquals(0, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("1", "0")));
		assertEquals(0, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("T", "F")));
		assertEquals(1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(clue("f", "t")));
		String[][] unsure = { { "0", "1", "2" }, { "1", "2" }, { "A", "C", "G", "T" } };
		int[] suggested = { 2, 1, 3 };
		for (int i = 0; i < unsure.length; i++) {
			ProbabilisticNode node = clue(unsure[i]);
			assertEquals(-1, CSVLikelihoodEvidenceParameterLearning.getSureTrueState(node));
			assertEquals(suggested[i], new CSVLikelihoodEvidenceParameterLearning().getTrueState(node));
		}
	}

	/** present/absent and sim/nao count for the first state, which the last-state rule got wrong (#4532). */
	@Test
	public final void theNumbersCountForTheStateWithTheName() throws Exception {
		for (String[] states : new String[][] { { "present", "absent" }, { "sim", "nao" } }) {
			ProbabilisticNetwork net = twoNodes(states);
			CSVLikelihoodEvidenceParameterLearning learner = learn(net, "D,E\nyes,0.9\nno,0.2\n");
			assertTrue(learner.getGuessedTrueStates().toString(), learner.getGuessedTrueStates().isEmpty());
			// P(first state | no) = (1 + 0.2) / 3, P(first state | yes) = (1 + 0.9) / 3
			assertTable(net, "E", 1.2f / 3, 1 - 1.2f / 3, 1.9f / 3, 1 - 1.9f / 3);
		}
	}

	/** A program gets the guess named, and its tables stay as before; it can also name the state, without a warning. */
	@Test
	public final void aProgramSeesAndCanReplaceTheGuess() throws Exception {
		ProbabilisticNetwork net = twoNodes("low", "high");
		CSVLikelihoodEvidenceParameterLearning learner = learn(net, "D,E\nyes,0.9\n");
		assertEquals(Collections.singletonMap("E", "high"), learner.getGuessedTrueStates());
		assertTable(net, "E", 0.5f, 0.5f, 1 - 1.9f / 3, 1.9f / 3);

		learner.setTrueState("e", "low");
		learner.setData(new ByteArrayInputStream("D,E\nyes,0.9\n".getBytes("UTF-8")));
		learner.run();
		assertTrue(learner.getGuessedTrueStates().isEmpty());
		assertTable(net, "E", 0.5f, 0.5f, 1.9f / 3, 1 - 1.9f / 3);

		learner.setTrueState("E", "middle");
		learner.setData(new ByteArrayInputStream("D,E\nyes,0.9\n".getBytes("UTF-8")));
		try {
			learner.run();
			fail("there is no state with that name");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("middle"));
		}
	}

	/** An empty cell says that it is empty, and the reasons follow the interface's language (#4532). */
	@Test
	public final void theReasonsForSkippedCellsAreTranslated() throws Exception {
		ResourceController controller = ResourceController.newInstance();
		Locale original = controller.getDefaultLocale();
		try {
			controller.setDefaultLocale(Locale.ENGLISH);
			String data = "D,E\nyes,\nyes,abc\nyes,1.5\n";
			assertEquals(Arrays.asList("row 1, column 2 (E): \"\": the cell is empty",
					"row 2, column 2 (E): \"abc\": not a number",
					"row 3, column 2 (E): \"1.5\": not a number from 0 to 1"), learn(twoNodes("no", "yes"), data).getSkippedCells());
			controller.setDefaultLocale(new Locale("pt"));
			assertEquals("linha 1, coluna 2 (E): \"\": a c\u00e9lula est\u00e1 vazia",
					learn(twoNodes("no", "yes"), data).getSkippedCells().get(0));
		} finally {
			controller.setDefaultLocale(original);
		}
	}

	private static ProbabilisticNode clue(String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("E");
		for (String state : states) {
			node.appendState(state);
		}
		return node;
	}

	/** D (no, yes) with the clue E that has the given states, all tables uniform. */
	private static ProbabilisticNetwork twoNodes(String... states) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode kind = clue("no", "yes");
		kind.setName("D");
		ProbabilisticNode evidence = clue(states);
		for (ProbabilisticNode node : new ProbabilisticNode[] { kind, evidence }) {
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
		}
		net.addEdge(new Edge(kind, evidence));
		for (Node node : net.getNodes()) {
			new UniformTableFunction().applyFunction(((ProbabilisticNode) node).getProbabilityFunction());
		}
		return net;
	}
}
