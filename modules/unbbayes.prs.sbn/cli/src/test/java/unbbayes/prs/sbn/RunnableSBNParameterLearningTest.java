package unbbayes.prs.sbn;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.nio.file.Files;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.JunctionTreeAlgorithm.ProbabilisticNetworkClone;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.prs.bn.cpt.impl.ProbabilisticTableFactory;
import unbbayes.prs.sbn.RunnableSBNParameterLearning.NetworkStructureDataTransferObject;
import unbbayes.prs.sbn.RunnableSBNParameterLearning.TrainingDataTransferObject;
import unbbayes.util.Debug;

/**
 * JUnit5 test unit for {@link RunnableSBNParameterLearning}
 * 
 * @author Shou Matsumoto
 *
 */
class RunnableSBNParameterLearningTest {

	/** Error margin for comparing probabilities */
	public static final float ERROR_MARGIN = 0.00005f;

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeAll
	static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	void tearDown() throws Exception {
	}

	/**
	 * Test method for {@link unbbayes.prs.sbn.RunnableSBNParameterLearning#run()}.
	 */
	@Test
	final void testRun() throws Exception {

		// load a network (uniform distribution) from file
		File netFile = new File(getClass().getResource("/DEF_Uniform.net").toURI());
		final Graph graph = new CountCompatibleNetIO().load(netFile);
		assertTrue(graph instanceof ProbabilisticNetwork);

		// load the training data from file
		final InputStream trainingData = new FileInputStream(
				new File(getClass().getResource("/DEF_TrainingData.txt").toURI()));

		// the object to test
		RunnableSBNParameterLearning toTest = RunnableSBNParameterLearning.getInstance(
				// provide the loaded network
				new NetworkStructureDataTransferObject() {
					@Override
					public Graph getNetwork() {
						return graph;
					}
				},
				// provide the training data input stream
				new TrainingDataTransferObject() {
					@Override
					public InputStream getData() {
						return trainingData;
					}
				});
		assertTrue(toTest.getNetStructure().getNetwork() instanceof ProbabilisticNetwork);
		assertEquals(graph, toTest.getNetStructure().getNetwork());

		// keep a clone of the network template
		// just in case the structure changes with the learning
		ProbabilisticNetworkClone structureClone = new JunctionTreeAlgorithm().new ProbabilisticNetworkClone(
				(ProbabilisticNetwork) graph);

		// run the parameter test
		toTest.run();

		// the trained network
		Graph trainedGraph = toTest.getTrainedNet();
		assertTrue(trainedGraph instanceof ProbabilisticNetwork);
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) trainedGraph;

		// object to handle count tables
//		OpinionTableBuilder countTableHandler = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// the trained network should have the same structure of the template/original
		assertEquals(structureClone.getNodes().size(), trainedNet.getNodes().size());
		assertEquals(structureClone.getNodeCount(), trainedNet.getNodeCount());
		assertEquals(structureClone.getEdges().size(), trainedNet.getEdges().size());
		for (Node node : structureClone.getNodes()) {

			// the same node must exist
			ProbabilisticNode trainedNode = (ProbabilisticNode) trainedNet.getNode(node.getName());
			assertNotNull(trainedNode, node.toString());

			// must have the same parents
			assertEquals(node.getParents().size(), trainedNode.getParents().size());

			// the CPT must not be uniform anymore after parameter learning
			PotentialTable table = ((ProbabilisticNode) trainedNet.getNode(node.getName())).getProbabilityFunction();
			boolean isAllUniform = true;
			for (int cell = 0; cell < table.tableSize(); cell++) {
				// if any cell is not 50%, then it is not uniform distribution
				if (Math.abs(.5f - table.getValue(cell)) > ERROR_MARGIN) {
					isAllUniform = false;
					break;
				}
			}
			assertFalse(isAllUniform, node.toString());

			// the count tables must exist
//			PotentialTable countTable = countTableHandler.getCountTable(trainedNet, trainedNode);
			PotentialTable countTable = this.getCountTable(trainedNet, trainedNode);
			assertNotNull(countTable, trainedNode.toString());
			assertEquals(table.tableSize(), countTable.tableSize(), trainedNode.toString());

			// the sum of counts must be 30 (number of rows in the training data)
			assertEquals(30, countTable.getSum(), node.toString());

			// the normalized count table + 1 should match cpt
			// add 1 to cells
			for (int cell = 0; cell < countTable.tableSize(); cell++) {
				countTable.setValue(cell, countTable.getValue(cell) + 1);
			}

			// normalize
			new NormalizeTableFunction().applyFunction(countTable);
			// compare with error margin
			for (int cell = 0; cell < countTable.tableSize(); cell++) {
				assertEquals(table.getValue(cell), countTable.getValue(cell), ERROR_MARGIN,
						"Node = " + node + ", cell = " + cell);
			}

		} // end of iteration on nodes

	} // end of testRun

	public PotentialTable getCountTable(Graph graph, INode owner) {
		return (PotentialTable) graph.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + owner.getName());
	}

	/**
	 * Test method for {@link unbbayes.prs.sbn.RunnableSBNParameterLearning#run()}
	 * for a regression test on a bug that was causing the 0-th state to start
	 * with 1 count.
	 */
	@Test
	final void testFalseCountRegression() throws Exception {
		int numData = 2000;
		String nodeName = "MyNode";
		
		// object to handle count tables
		OpinionTableBuilder countTableHandler = (OpinionTableBuilder) OpinionTableBuilder.getInstance();

		// enable proxy
		((ProbabilisticTableFactory)ProbabilisticTableFactory.getInstance()).setUseProxy(true);
		
		// create a network from scratch
		ProbabilisticNetwork net = new ProbabilisticNetwork("SingleNode");

		// the network will have only 1 node
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(nodeName);

		// it's a boolean node
		for (int i = 0; i < 2 && node.getStatesSize() < 2; i++) {
			node.appendState(Integer.toString(i));
		}
		assertEquals(2, node.getStatesSize());
		node.setStateAt("false", 0);
		node.setStateAt("true", 1);
		node.getProbabilityFunction().addVariable(node);

		net.addNode(node);

		// save the network as temporary file
		File tempFile = File.createTempFile(getClass().getSimpleName(), ".net");
		tempFile.deleteOnExit();
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		io.save(tempFile, net);

		// reload the network from temp file
		net = (ProbabilisticNetwork) io.load(tempFile);
		assertNotNull(net);
		node = (ProbabilisticNode) net.getNode(nodeName);
		assertNotNull(node);
		
		// access the count table before training
		countTableHandler.getCountTable(net, node);
		
		// save and load the network again
		io.save(tempFile, net);
		net = (ProbabilisticNetwork) io.load(tempFile);
		assertNotNull(net);
		node = (ProbabilisticNode) net.getNode(nodeName);
		assertNotNull(node);
		
		// access the count table again before training
		countTableHandler.getCountTable(net, node);

		// generate training data containing no false values
		StringBuilder dataContent = new StringBuilder();
		dataContent.append(node.getName());
		dataContent.append("\n");
		for (int row = 1; row <= numData; row++) {
			dataContent.append(node.getStateAt(1));
			dataContent.append("\n");
		}
		ByteArrayInputStream trainingData = new ByteArrayInputStream(dataContent.toString().getBytes());
		final Graph graph = net;

		// the object to test
		RunnableSBNParameterLearning toTest = RunnableSBNParameterLearning.getInstance(
				// provide the loaded network
				new NetworkStructureDataTransferObject() {
					@Override
					public Graph getNetwork() {
						return graph;
					}
				},
				// provide the training data input stream
				new TrainingDataTransferObject() {
					@Override
					public InputStream getData() {
						return trainingData;
					}
				});
		assertTrue(toTest.getNetStructure().getNetwork() instanceof ProbabilisticNetwork);
		assertEquals(net, toTest.getNetStructure().getNetwork());

		// run the parameter test
		toTest.run();

		// the trained network
		Graph trainedGraph = toTest.getTrainedNet();
		assertTrue(trainedGraph instanceof ProbabilisticNetwork);
		ProbabilisticNetwork trainedNet = (ProbabilisticNetwork) trainedGraph;
		
		// save the network as temporary file
		io.save(tempFile, trainedGraph);
		// reload the network from temp file
		trainedGraph = (ProbabilisticNetwork) io.load(tempFile);
		assertNotNull(trainedGraph);
		net = (ProbabilisticNetwork) trainedGraph;

		// the trained network should remain with 1 node
		assertEquals(1, trainedNet.getNodes().size());
		assertEquals(1, trainedNet.getNodeCount());
		assertEquals(0, trainedNet.getEdges().size());

		node = (ProbabilisticNode) trainedNet.getNode(nodeName);
		assertNotNull(node);

		// the CPT must not be uniform anymore after parameter learning
		PotentialTable table = node.getProbabilityFunction();
		boolean isAllUniform = true;
		for (int cell = 0; cell < table.tableSize(); cell++) {
			// if any cell is not 50%, then it is not uniform distribution
			if (Math.abs(.5f - table.getValue(cell)) > ERROR_MARGIN) {
				isAllUniform = false;
				break;
			}
		}
		assertFalse(isAllUniform, node.toString());

		// the count tables must exist
		PotentialTable countTable = countTableHandler.getCountTable(trainedNet, node);
		assertNotNull(countTable, node.toString());
		assertEquals(table.tableSize(), countTable.tableSize(), node.toString());

		// the count table should have zero entries for state "false"
		assertEquals(0f, countTable.getValue(0), 0.00005f);
		// full counts to the state "true"
		assertEquals((float) numData, countTable.getValue(1), 0.00005f);

		Files.delete(tempFile.toPath());
	} // end of testFalseCountRegression

}
