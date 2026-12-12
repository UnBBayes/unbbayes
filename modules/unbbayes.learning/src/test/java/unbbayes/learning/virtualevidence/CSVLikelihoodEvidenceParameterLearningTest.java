package unbbayes.learning.virtualevidence;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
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
		// P(E=true|D=state0) should be near 90%.
		// Index of (E=true,D=state0) = 1*1 + 2*0 = 1
		// (because true is index 1 and state0 is index 0)
		assertEquals(.9f, table.getValue(1), .1f);
		// P(E=true|D=state1) should be near 45%.
		// Index of (E=true,D=state1) = 1*1 + 2*1 = 3
		// (because true is index 1 and state1 is index 1)
		assertEquals(.45f, table.getValue(3), .1f);
		// P(E=true|D=state2) should be near 10%.
		// Index of (E=true,D=state2) = 1*1 + 2*2 = 5
		// (because true is index 1 and state2 is index 2)
		assertEquals(.1f, table.getValue(5), .1f);

		// probabilities of F should have changed
		table = ((ProbabilisticNode) net.getNode("F")).getProbabilityFunction();
		assertEquals(3 * 2, table.tableSize());
		// P(F=T|D=state0) should be near 10%.
		// Index of (F=T,D=state0) = 1*0 + 2*0 = 0
		// (because T is index 0 and state0 is index 0)
		assertEquals(.1f, table.getValue(0), .1f);
		// P(F=T|D=state1) should be near 50%.
		// Index of (F=T,D=state1) = 1*0 + 2*1 = 2
		// (because T is index 0 and state1 is index 1)
		assertEquals(.5f, table.getValue(2), .1f);
		// P(F=T|D=state2) should be near 90%.
		// Index of (F=T,D=state2) = 1*0 + 2*2 = 4
		// (because T is index 0 and state2 is index 2)
		assertEquals(.9f, table.getValue(4), .1f);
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
}
