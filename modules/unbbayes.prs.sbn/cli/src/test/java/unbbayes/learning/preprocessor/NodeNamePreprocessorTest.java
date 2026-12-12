package unbbayes.learning.preprocessor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Arrays;
import java.util.Collection;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import unbbayes.io.BaseIO;
import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * JUnit test for {@link unbbayes.learning.preprocessor.NodeNamePreprocessor}
 * 
 * @author Shou Matsumoto
 */
public class NodeNamePreprocessorTest {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeAll
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterAll
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeEach
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterEach
	public void tearDown() throws Exception {
	}

	/**
	 * Creates the network:
	 * 
	 * <pre>
	 * (nodeNameFrom) ---> (nodeNameTo)
	 * </pre>
	 * 
	 * The network name will be '[nodeNameFrom]_[nodeNameTo]'
	 * 
	 * @param nodeNameFrom : name of the parent/root boolean node
	 * @param nodeNameTo   : name of the child/leaf boolean node
	 * 
	 * @return the generated network
	 * @throws InvalidParentException
	 */
	private ProbabilisticNetwork createTwoBooleanNodeNet(String nodeNameFrom, String nodeNameTo)
			throws InvalidParentException {

		ProbabilisticNetwork ret = new ProbabilisticNetwork(nodeNameFrom + "_" + nodeNameTo);

		// instantiate the root node
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(nodeNameFrom);

		// make sure the node has at least 2 states: {true,false}
		node.removeAllStates();
		for (int suffix = 1; node.getStatesSize() < 2; suffix++) {
			node.appendState("" + suffix);
		}
		node.setStateAt("false", 0);
		node.setStateAt("true", 1);

		// initialize CPT
		node.getProbabilityFunction().addVariable(node);

		// add the root node
		ret.addNode(node);

		// instantiate the leaf node
		node = new ProbabilisticNode();
		node.setName(nodeNameTo);

		// make sure the node has at least 2 states: {true,false}
		node.removeAllStates();
		for (int suffix = 1; node.getStatesSize() < 2; suffix++) {
			node.appendState("" + suffix);
		}
		node.setStateAt("false", 0);
		node.setStateAt("true", 1);

		// initialize CPT
		node.getProbabilityFunction().addVariable(node);

		// add the leaf node
		ret.addNode(node);

		// add the arc D->E
		ret.addEdge(new Edge(ret.getNode(nodeNameFrom), ret.getNode(nodeNameTo)));

		return ret;
	}

	/**
	 * Test method for
	 * {@link unbbayes.learning.preprocessor.NodeNamePreprocessor#process(java.nio.file.Path, java.nio.file.Path, java.nio.file.Path)}.
	 */
	@Test
	final void test() throws Exception {

		// make sure NodeNamePreprocessor can be instantiated via reflection
		DataPreprocessor processor = (DataPreprocessor) getClass().getClassLoader()
				.loadClass(NodeNamePreprocessor.class.getName()).getConstructor().newInstance();

		// test network D->E
		testTwoBooleanNodeNet(processor, createTwoBooleanNodeNet("D", "E"));

		// repeat with network D->F
		testTwoBooleanNodeNet(processor, createTwoBooleanNodeNet("D", "F"));

		// repeat with network E->F
		testTwoBooleanNodeNet(processor, createTwoBooleanNodeNet("E", "F"));

	}

	/**
	 * Auxiliary method for {@link #test()} for the network:
	 * 
	 * @param processor : the object to test
	 * @param net       : the network to test
	 * 
	 * @throws Exception
	 * 
	 * @see {@link #createTwoBooleanNodeNet(String, String)}
	 */
	private void testTwoBooleanNodeNet(DataPreprocessor processor, ProbabilisticNetwork net) throws Exception {

		// save the network
		File tempNetFile = Files.createTempFile("NodeNamePreprocessor_", ".net").toFile().getAbsoluteFile();
		BaseIO netIO = new CountCompatibleNetIO();
		netIO.save(tempNetFile, net);

		// the path to save the filtered output
		Path tempOutputPath = Files.createTempFile("NodeNamePreprocessor_", ".txt");

		// run the processor
		processor.process(
				// test with the network we just created
				tempNetFile.toPath(),
				// test with data containing additional node
				Paths.get(getClass().getResource("/DEF_TrainingData.txt").toURI()),
				// save the filtered output
				tempOutputPath);

		// the network file is not needed anymore
		Files.delete(tempNetFile.toPath());

		// open the filtered output and check its content
		String output = Files.readString(tempOutputPath);

		// extract attributes in 1st row
		Collection<String> attributes = Arrays.stream(output.split("\n")[0]
				// it's supposedly a tab-separated data file
				.split("\t")).collect(Collectors.toSet());

		// each and all nodes should be present in the data
		assertEquals(net.getNodeCount(), attributes.size());
		for (Node node : net.getNodes()) {
			assertTrue(attributes.contains(node.getName()), node.toString() + "; attributes = " + attributes);
		}

		// output is not needed anymore
		Files.delete(tempOutputPath);
	}

}
