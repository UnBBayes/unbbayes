package unbbayes.learning;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Ignore;
import org.junit.Test;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class TextModeLearningToolkitTest {

	private static final String PARADIGMALGORITHMMETRICPARAMSGREEDY[] = {
			// paradigm of algorithm
			AlgorithmController.PARADIGMS.Scoring.name(),
			// algorithm in paradigm to use
			AlgorithmController.SCORING_ALGORITHMS.K2.name(),
			// metric
			AlgorithmController.METRICS.GH.name(),
			// special parameter used in algorithm
			"-1.5" };

	// IC cannot handle missing values...
//	private static final String PARADIGMALGORITHMMETRICPARAMSCI[] = {
//		AlgorithmController.PARADIGMS.IC.name(),			// paradigm of algorithm
//		AlgorithmController.INDEPENDENCE_ALGORITHM_CBLA,	// algorithm in paradigm to use
//		"",													// metric is not required
//		"0.01"												// special parameter used in algorithm
//	};

	private static boolean debugMode;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	@Ignore("Slow (about 70 s): K2 on data_freq50.txt. Passes; run it by hand after changing the learning code (issue #375).")
	public final void testLearnNetAddArc() throws URISyntaxException, IOException, InvalidParentException {

		URL url = getClass().getResource("data_freq50.txt");
//		url = getClass().getResource("Chest_Clinic_3state.txt");

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedNetWithExtraArcsDataFreq50_", ".net");

		String prefixNodeFrom = "w1";
		String prefixNodeTo = "w2";
//		prefixNodeFrom = "Asia";
//		prefixNodeTo = "Bronquite";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		// add extra arcs
		Set<Edge> newEdges = new HashSet<Edge>();
		for (Node node : learnedNet.getNodes()) {
			if (node.getName().startsWith(prefixNodeFrom)) {
				// obtain respective node which differs only by prefix
				String targetNodeName = node.getName().replaceFirst(prefixNodeFrom, prefixNodeTo);
				Node targetNode = learnedNet.getNode(targetNodeName);
				assertNotNull(targetNodeName, targetNode);
				Edge edge = new Edge(node, targetNode);
				learnedNet.addEdge(edge);
				newEdges.add(edge);
			}
		}

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertTrue(learnedNet.getEdges().size() >= newEdges.size());

		for (Edge edge : newEdges) {
			Node originInNet = learnedNet.getNode(edge.getOriginNode().getName());
			Node destinationInNet = learnedNet.getNode(edge.getDestinationNode().getName());

			assertTrue(edge.toString(), learnedNet.hasEdge(originInNet, destinationInNet) >= 0);

		}

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());
	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	public final void testLearnNetAddArcRange() throws URISyntaxException, IOException, InvalidParentException {

		URL url = getClass().getResource("data_range50.txt");

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedNetWithExtraArcsDataRange50_", ".net");

		String prefixNodeFrom = "w1";
		String prefixNodeTo = "w2";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// checking the data size
		assertEquals(48, controller.getVariablesList().size());
		assertEquals(3582, controller.getMatrix().length);
		assertEquals(controller.getVariablesList().size(), controller.getMatrix()[0].length);
		assertEquals(controller.getMatrix().length, controller.getCaseNumber());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		// add extra arcs
		Set<Edge> newEdges = new HashSet<Edge>();
		for (Node node : learnedNet.getNodes()) {
			if (node.getName().startsWith(prefixNodeFrom)) {
				// obtain respective node which differs only by prefix
				String targetNodeName = node.getName().replaceFirst(prefixNodeFrom, prefixNodeTo);
				Node targetNode = learnedNet.getNode(targetNodeName);
				assertNotNull(targetNodeName, targetNode);
				Edge edge = new Edge(node, targetNode);
				learnedNet.addEdge(edge);
				newEdges.add(edge);
			}
		}

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertTrue(learnedNet.getEdges().size() >= newEdges.size());

		for (Edge edge : newEdges) {
			Node originInNet = learnedNet.getNode(edge.getOriginNode().getName());
			Node destinationInNet = learnedNet.getNode(edge.getDestinationNode().getName());

			assertTrue(edge.toString(), learnedNet.hasEdge(originInNet, destinationInNet) >= 0);

		}

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());
	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit}.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 */
	@Test
	public final void testLearnNet() throws IOException {

		File inputFile = new File("examples/Chest_Clinic.txt");
		File outputFile = File.createTempFile("learnedNet_", ".net");

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// checking the data size
		assertEquals(8, controller.getVariablesList().size());
		assertEquals(1000, controller.getMatrix().length);
		assertEquals(controller.getVariablesList().size(), controller.getMatrix()[0].length);
		assertEquals(controller.getMatrix().length, controller.getCaseNumber());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertFalse(learnedNet.getEdges().isEmpty()); // make sure at least 1 arc was created

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	@Ignore("Runs out of memory (OutOfMemoryError with a 3.4 GB heap) on data_freq50_2.txt. Run it by hand with a larger -Xmx (issue #375).")
	public final void testLearnNetAddArc2Greedy() throws URISyntaxException, IOException, InvalidParentException {

		URL url = getClass().getResource("data_freq50_2.txt");

		assertNotNull(url);
		File inputFile = new File(url.toURI());

//		File tempFile = new File("tempNetFreq50_2_Greedy.net");
		File outputFile = File.createTempFile("learnedDBNFreq50_2_Greedy_", ".net");
//		File extentedFile = new File("learnedDBNExtraArcsFreq50_2_Greedy.net");

		String prefixNodeFrom = "wPrev_";
		String prefixNodeTo = "wNext_";

		// map of regex of names of nodes to add arc. Key is regex of node of origins,
		// values are regex of destination nodes
//		Map<String, Collection<String>> mapExtraArcsRegex = new HashMap<String, Collection<String>>();
//		// include mapping from static nodes to dynamic nodes
//		List<String> destinationRegexList = new ArrayList<String>(2);
//		destinationRegexList.add("wPrev\\_.+");
//		destinationRegexList.add("wNext\\_.+");
//		mapExtraArcsRegex.put("Division", destinationRegexList);
//		mapExtraArcsRegex.put("Age", destinationRegexList);
//		mapExtraArcsRegex.put("Gender", destinationRegexList);
//		mapExtraArcsRegex.put("impul", destinationRegexList);
//		mapExtraArcsRegex.put("consc", destinationRegexList);
//		mapExtraArcsRegex.put("emo", destinationRegexList);
//		mapExtraArcsRegex.put("agree", destinationRegexList);
//		mapExtraArcsRegex.put("stress", destinationRegexList);
//		mapExtraArcsRegex.put("checklink", destinationRegexList);
//		mapExtraArcsRegex.put("privacysetting", destinationRegexList);
//		mapExtraArcsRegex.put("checkhttps", destinationRegexList);
//		mapExtraArcsRegex.put("clickwocheck", destinationRegexList);
//		mapExtraArcsRegex.put("phishbefore", destinationRegexList);
//		mapExtraArcsRegex.put("phishinlast", destinationRegexList);
//		mapExtraArcsRegex.put("loseinfo", destinationRegexList);
//		mapExtraArcsRegex.put("dlmalware", destinationRegexList);

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		assertTrue(learnedNet.getEdges().size() > 0);
		System.out.println("Number of learned arcs: " + learnedNet.getEdges().size());

		// save network
//		tempFile.delete();	// delete old file
//		new CountCompatibleNetIO().save(tempFile, learnedNet);
//		assertTrue(tempFile.exists());

		// add DBN arcs
		Set<Edge> newEdges = new HashSet<Edge>();
		for (Node node : learnedNet.getNodes()) {
			if (node.getName().startsWith(prefixNodeFrom)) {
				// obtain respective node which differs only by prefix
				String targetNodeName = node.getName().replaceFirst(prefixNodeFrom, prefixNodeTo);
				Node targetNode = learnedNet.getNode(targetNodeName);
				assertNotNull(targetNodeName, targetNode);
				Edge edge = new Edge(node, targetNode);
				learnedNet.addEdge(edge);
				newEdges.add(edge);
			}
		}

		System.out.println("Number of arcs added as DBN: " + newEdges.size());

		// add arcs from static nodes to dynamic nodes
		// I'm assuming the learning supposedly assumed some ordering of nodes in which
		// static nodes come before dynamic nodes (so that adding arcs from static to
		// dynamic won't cause cycles).
//		for (Entry<String, Collection<String>> entry : mapExtraArcsRegex.entrySet()) {
//			for (int i = 0; i < learnedNet.getNodeCount(); i++) {
//				// find origin node matching with regex of key
//				Node nodeFrom = learnedNet.getNodeAt(i);
//				if (!nodeFrom.getName().matches(entry.getKey())) {
//					continue;
//				}
//				// find destination nodes matching with regex of values
//				for (String destinationRegex : entry.getValue()) {
//					for (int j = 0; j < learnedNet.getNodeCount(); j++) {
//						Node nodeTo = learnedNet.getNodeAt(j);
//						if (!nodeTo.getName().matches(destinationRegex)) {
//							continue;
//						}
//						
//						if (nodeTo.getParentNodes().contains(nodeFrom)
//								|| nodeFrom.getParentNodes().contains(nodeTo)) {
//							// nodes are connected already. Do not connect again
//							continue;
//						}
//						
//						System.out.println("Number of parents of " + nodeTo + " before adding " + nodeFrom + " as parent: " + nodeTo.getParentNodes().size());
//						
//						Edge edge = new Edge(nodeFrom, nodeTo);
//						learnedNet.addEdge(edge);
//						newEdges.add(edge);
//						
//					}
//				}
//			}
//		}
//
//		System.out.println("Number of arcs added after static to dynamic node connection: " + newEdges.size());

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertTrue(learnedNet.getEdges().size() >= newEdges.size());

		for (Edge edge : newEdges) {
			Node originInNet = learnedNet.getNode(edge.getOriginNode().getName());
			Node destinationInNet = learnedNet.getNode(edge.getDestinationNode().getName());

			assertTrue(edge.toString(), learnedNet.hasEdge(originInNet, destinationInNet) >= 0);

		}

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());
	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	@Ignore("Runs out of memory (OutOfMemoryError with a 3.4 GB heap) on data_freq50_3a.txt. Run it by hand with a larger -Xmx (issue #375).")
	public final void testLearnNetAddArc3AGreedy() throws Exception {

		URL url = getClass().getResource("data_freq50_3a.txt");

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedDBNFreq50_3a_Greedy_", ".net");

		String prefixNodeFrom = "wPrev_";
		String prefixNodeTo = "wNext_";

		// variable with this name will be handled in special way
		String nameClassPrev = "wPrev_TB";
		// variable with this name will be handled in special way
		String nameClassNext = "wNext_TB";
		// variable nameClassPrev will have arcs to nodes matching this regex
		String classPrevArcFilter = "wPrev_.+|Division|Age|Gender|impul|consc|emo|agree|stress|checklink|privacysetting|checkhttps|clickwocheck|phishbefore|phishinlast|loseinfo|dlmalware";
		String classNextArcFilter = "wNext_.+";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter. This parameter supports EM
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		assertTrue(learnedNet.getEdges().size() > 0);
		System.out.println("Number of learned arcs: " + learnedNet.getEdges().size());

		// add DBN arcs
		Set<Edge> newEdges = new HashSet<Edge>();
		for (Node node : learnedNet.getNodes()) {
			if (node.getName().startsWith(prefixNodeFrom)) {
				// obtain respective node which differs only by prefix
				String targetNodeName = node.getName().replaceFirst(prefixNodeFrom, prefixNodeTo);
				Node targetNode = learnedNet.getNode(targetNodeName);
				assertNotNull(targetNodeName, targetNode);
				Edge edge = new Edge(node, targetNode);
				learnedNet.addEdge(edge);
				newEdges.add(edge);
			}
		}

		System.out.println("Number of arcs added as DBN: " + newEdges.size());

		// add arcs from classvariable
		Node classNodePrev = learnedNet.getNode(nameClassPrev);
		assertNotNull(classNodePrev);
		Node classNodeNext = learnedNet.getNode(nameClassNext);
		assertNotNull(classNodeNext);
		for (Node nodeTo : learnedNet.getNodes()) {
			assertNotNull(nodeTo);
			if (!nodeTo.equals(classNodePrev)) {
				if (nodeTo.getName().matches(classPrevArcFilter)) {
					Edge edge = new Edge(classNodePrev, nodeTo);
					learnedNet.addEdge(edge);
					newEdges.add(edge);
				}
			}
			if (!nodeTo.equals(classNodeNext)) {
				if (nodeTo.getName().matches(classNextArcFilter)) {
					Edge edge = new Edge(classNodeNext, nodeTo);
					learnedNet.addEdge(edge);
					newEdges.add(edge);
				}
			}
		}

		System.out.println("Number of new arcs added after class variables (including new arcs previously added): "
				+ newEdges.size());

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertTrue(learnedNet.getEdges().size() >= newEdges.size());

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

		for (Edge edge : newEdges) {
			Node originInNet = learnedNet.getNode(edge.getOriginNode().getName());
			Node destinationInNet = learnedNet.getNode(edge.getDestinationNode().getName());

			assertTrue(edge.toString(), learnedNet.hasEdge(originInNet, destinationInNet) >= 0);

		}

	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	public final void testLearnNaiveBayes3A() throws Exception {

		URL url = getClass().getResource("data_freq100_3a.txt");
		int numNodes = 36;

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedNaiveFreq100_3a_", ".net");

		// variable with this name will be handled in special way
		String nameClass = "wNext_tb";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// checking the data size
		assertEquals(36, controller.getVariablesList().size());
		assertEquals(7164, controller.getMatrix().length);
		assertEquals(controller.getVariablesList().size(), controller.getMatrix()[0].length);
		assertEquals(controller.getMatrix().length, controller.getCaseNumber());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter. This parameter supports EM
//		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// do not perform structure learning
		learningKit.buildNet(false);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		// add arcs from classvariable
		Node classNode = learnedNet.getNode(nameClass);
		assertNotNull(classNode);
		for (Node nodeTo : learnedNet.getNodes()) {
			assertNotNull(nodeTo);
			if (!nodeTo.equals(classNode)) {
				Edge edge = new Edge(classNode, nodeTo);
				learnedNet.addEdge(edge);
			}
		}

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertEquals(numNodes, learnedNet.getNodeCount()); // make sure nodes are present
		assertEquals(numNodes - 1, learnedNet.getEdges().size());

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	public final void testLearnNaiveBayes3B() throws Exception {

		URL url = getClass().getResource("data_freq100_3b.txt");
		int numNodes = 37;

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedNaiveFreq100_3b_", ".net");

		// variable with this name will be handled in special way
		String nameClass = "w3_tb";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// checking the data size
		assertEquals(37, controller.getVariablesList().size());
		assertEquals(3582, controller.getMatrix().length);
		assertEquals(controller.getVariablesList().size(), controller.getMatrix()[0].length);
		assertEquals(controller.getMatrix().length, controller.getCaseNumber());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter. This parameter supports EM
//		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// do not perform structure learning
		learningKit.buildNet(false);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		// add arcs from classvariable
		Node classNode = learnedNet.getNode(nameClass);
		assertNotNull(classNode);
		for (Node nodeTo : learnedNet.getNodes()) {
			assertNotNull(nodeTo);
			if (!nodeTo.equals(classNode)) {
				Edge edge = new Edge(classNode, nodeTo);
				learnedNet.addEdge(edge);
			}
		}

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertEquals(numNodes, learnedNet.getNodeCount()); // make sure nodes are present
		assertEquals(numNodes - 1, learnedNet.getEdges().size());

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

	}

	/**
	 * Test method for {@link unbbayes.learning.LearningToolkit} with arcs added
	 * programatically before parameter learning.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws InvalidParentException
	 */
	@Test
	@Ignore("Slow (about 8 minutes) on data_freq50_3b.txt. Passes; run it by hand after changing the learning code (issue #375).")
	public final void testLearnNetAddArc3BGreedy() throws Exception {

		URL url = getClass().getResource("data_freq50_3b.txt");

		assertNotNull(url);
		File inputFile = new File(url.toURI());

		File outputFile = File.createTempFile("learnedDBNFreq50_3b_Greedy_", ".net");

		// variable with this name will be handled in special way
		String nameClass = "w3_tb";
		// variable nameClassPrev will have arcs to nodes matching this regex
		String classArcFilter = "w3_.+|w2_lp|Division|Age|Gender|impul|consc|emo|agree|stress|checklink|privacysetting|checkhttps|clickwocheck|phishbefore|phishinlast|loseinfo|dlmalware";

		assertTrue(inputFile.exists());

		// intantiate controller and learning toolkit
		TextModeConstructionController controller = new TextModeConstructionController(inputFile, null);
		TextModeLearningToolkit learningKit = new TextModeLearningToolkit(null, controller.getVariablesList());

		// initialize data in learning toolkit
		learningKit.setData(controller.getVariablesList(), controller.getMatrix(), controller.getRepeatingRows(),
				controller.getCaseNumber(), controller.isCompacted());

		// set structure learning parameter. This parameter supports EM
		learningKit.setParadigmAlgorithmMetricParam(PARADIGMALGORITHMMETRICPARAMSGREEDY);

		// perform structure learning
		learningKit.buildNet(true);

		// retrieve the learned model
		ProbabilisticNetwork learnedNet = learningKit.getLearnedNet();

		assertTrue(learnedNet.getEdges().size() > 0);
		System.out.println("Number of learned arcs: " + learnedNet.getEdges().size());

		// add arcs from classvariable
		Set<Edge> newEdges = new HashSet<Edge>();
		Node classNode = learnedNet.getNode(nameClass);
		assertNotNull(classNode);
		for (Node nodeTo : learnedNet.getNodes()) {
			assertNotNull(nodeTo);
			if (!nodeTo.equals(classNode)) {
				if (nodeTo.getName().matches(classArcFilter)) {
					Edge edge = new Edge(classNode, nodeTo);
					learnedNet.addEdge(edge);
					newEdges.add(edge);
				}
			}
		}

		System.out.println("Number of new arcs added after class variable: " + newEdges.size());

		// perform parameter learning
		learningKit.runParameterLearning(controller.getVariablesList(), controller.getMatrix(),
				controller.getRepeatingRows(), controller.getCaseNumber());

		// retrieve the learned model again
		learnedNet = learningKit.getLearnedNet();
		assertNotNull(learnedNet);
		assertTrue(learnedNet.getNodeCount() > 0); // make sure nodes are present
		assertTrue(learnedNet.getEdges().size() >= newEdges.size());

		// save network
		outputFile.delete(); // delete old file
		new CountCompatibleNetIO().save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

		for (Edge edge : newEdges) {
			Node originInNet = learnedNet.getNode(edge.getOriginNode().getName());
			Node destinationInNet = learnedNet.getNode(edge.getDestinationNode().getName());

			assertTrue(edge.toString(), learnedNet.hasEdge(originInNet, destinationInNet) >= 0);

		}
	}

	/**
	 * This is a test method that performs parameter learning without overriding
	 * certainties (0% or 100% probabilities) specified in
	 * {@link TextModeLearningToolkit#getEmptyNet()}
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testParameterLearningHardConstraint() throws Exception {
		long seed = System.currentTimeMillis();
		Debug.println(getClass(), "Seed = " + seed);

		// create a template network E<-D->F with 2 states each
		int numStates = 2;
		ProbabilisticNetwork templateNet = new ProbabilisticNetwork("DEFNet");

		// create the node D
		ProbabilisticNode node = new ProbabilisticNode();
		// node must have a name (which is an ID)
		node.setName("D");
		// initialize the states
		while (node.getStatesSize() < numStates) {
			node.appendState("state" + node.getStatesSize());
		}
		// initialize the CPT
		node.getProbabilityFunction().addVariable(node);
		// add it to net
		templateNet.addNode(node);
		// create the node E
		node = new ProbabilisticNode();
		// node must have a name (which is an ID)
		node.setName("E");
		// initialize the states
		while (node.getStatesSize() < numStates) {
			node.appendState("state" + node.getStatesSize());
		}
		// initialize the CPT
		node.getProbabilityFunction().addVariable(node);
		// add it to net
		templateNet.addNode(node);
		// create the node F
		node = new ProbabilisticNode();
		// node must have a name (which is an ID)
		node.setName("F");
		// initialize the states
		while (node.getStatesSize() < numStates) {
			node.appendState("state" + node.getStatesSize());
		}
		// initialize the CPT
		node.getProbabilityFunction().addVariable(node);
		// add it to net
		templateNet.addNode(node);

		// network must have 3 nodes now
		assertEquals(3, templateNet.getNodeCount());
		assertNotNull(templateNet.getNode("D"));
		assertNotNull(templateNet.getNode("E"));
		assertNotNull(templateNet.getNode("F"));

		// all nodes must have 2 states
		for (Node templateNode : templateNet.getNodes()) {
			assertEquals("Node = " + templateNode, numStates, templateNode.getStatesSize());
		}

		// create the arc D->E
		templateNet.addEdge(new Edge(templateNet.getNode("D"), templateNet.getNode("E")));
		// create the arc D->F
		templateNet.addEdge(new Edge(templateNet.getNode("D"), templateNet.getNode("F")));

		// network must have 2 arcs now
		assertEquals(2, templateNet.getEdges().size());
		assertNotNull(templateNet.getEdge(templateNet.getNode("D"), templateNet.getNode("E")));
		assertNotNull(templateNet.getEdge(templateNet.getNode("D"), templateNet.getNode("F")));

		// initialize CPTs with uniform distribution
		for (Node n : templateNet.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) n).getProbabilityFunction();
			table.fillTable(1f / ((float) n.getStatesSize()));
		}

		// add hard constraints (0%) to some CPTs

		// Set P(D = state0) = 0%
		node = (ProbabilisticNode) templateNet.getNode("D");
		node.getProbabilityFunction().setValue(0, 0f);
		node.getProbabilityFunction().setValue(1, 1f);

		// Set P(F = state0 | D = state1) = 0%
		node = (ProbabilisticNode) templateNet.getNode("F");
		node.getProbabilityFunction().setValue(
				// node.getStatesSize() is the 1st cell of 2nd column in CPT
				node.getStatesSize(), 0f);
		node.getProbabilityFunction().setValue(
				// set the next cell of same column to 100%
				node.getStatesSize() + 1, 1f);

		// instantiate the learning toolkit (the object to test)
		TextModeLearningToolkit kit = new TextModeLearningToolkit(
				// this will initialize the learning variables
				// with the same nodes in the template net
				templateNet);

		// force the toolkit to support hard constraints
		// (i.e., 0% probabilities will not be overwritten by data)
		kit.setSupportHardConstraints(true);

		// checking the number of learning variables that were generated
		assertEquals(3, kit.getVariables().size());
		

		// keep track of count(E|D) so that we can compare later
		PotentialTable countEGivenD = new ProbabilisticTable();
		countEGivenD.addVariable(templateNet.getNode("E"));
		countEGivenD.addVariable(templateNet.getNode("D"));
		countEGivenD.fillTable(0f);

		// initialize data in learning toolkit
		// 10 rows, and 1 column for each node in the template net
		int[][] data = new int[30][templateNet.getNodeCount()];

		// randomly populate the data
		Random rand = new Random(seed);
		for (int row = 0; row < data.length; row++) {
			
			// The coordinate (E = someStateOfE, D = someStateOfD)
			int[] coordED = new int[countEGivenD.variableCount()];
			// initialize with invalid states
			Arrays.fill(coordED, Integer.MIN_VALUE);
			
			for (int column = 0; column < data[row].length; column++) {
				
				// the nodes have 2 states
				int state = rand.nextInt(numStates);
				data[row][column] = state;

				// Update the coordinate with the state we just picked.
				// Get the position/index associated with current node.
				// index = 0 -> E, index = 1 -> D, index = -1 -> F.
				int indexInCoord = countEGivenD.getVariableIndex(templateNet.getNodeAt(column));
				// if the coordinate has this variable (i.e., variable is E or D),
				// then update the coordinate
				if (indexInCoord >= 0) {
					coordED[indexInCoord] = state;
				}
			}

			// increment the count in the current coordinate
			// (i.e., increment the count associated with the data we just generated)
			countEGivenD.setValue(coordED, countEGivenD.getValue(coordED) + 1);
		}

		// initialize the output network structure
		ProbabilisticNetwork learnedNet = kit.buildNet(
				// actually, disable structure learning
				false);
		assertNotNull(learnedNet);
		// output network must have the same structure of the template
		// check nodes
		assertEquals(templateNet.getNodeCount(), learnedNet.getNodeCount());
		for (Node templateNode : templateNet.getNodes()) {
			// output net must have the nodes with same name
			Node learnedNode = learnedNet.getNode(templateNode.getName());
			assertNotNull("Node = " + templateNode, learnedNode);
			// nodes must have same states
			assertEquals("Node = " + templateNode, templateNode.getStatesSize(), learnedNode.getStatesSize());
			for (int state = 0; state < templateNode.getStatesSize(); state++) {
				assertEquals("Node = " + templateNode + ", state = " + state, templateNode.getStateAt(state),
						learnedNode.getStateAt(state));
			}
		}
		// check arcs
		assertEquals(templateNet.getEdges().size(), learnedNet.getEdges().size());
		for (Edge templateEdge : templateNet.getEdges()) {
			assertNotNull(learnedNet.getEdge(learnedNet.getNode(templateEdge.getOriginNode().getName()),
					learnedNet.getNode(templateEdge.getDestinationNode().getName())));
		}

		// add data to learning toolkit
		// and perform parameter learning
		kit.runParameterLearning(
				// the variables to learn
				kit.getVariables(),
				// the input data (matrix[row][var] = stateIndex)
				data,
				// no repetitions in the data (data is not compressed)
				null,
				// number of data entries (rows)
				data.length);

		// retrieve the output network (learned model) again
		learnedNet = kit.getLearnedNet();
		assertNotNull(learnedNet);

		// again, the output network must have the same structure of the template
		assertEquals(templateNet.getNodeCount(), learnedNet.getNodeCount());
		for (Node templateNode : templateNet.getNodes()) {
			// output net must have the nodes with same name
			Node learnedNode = learnedNet.getNode(templateNode.getName());
			assertNotNull("Node = " + templateNode, learnedNode);
			// nodes must have same states
			assertEquals("Node = " + templateNode, templateNode.getStatesSize(), learnedNode.getStatesSize());
			for (int state = 0; state < templateNode.getStatesSize(); state++) {
				assertEquals("Node = " + templateNode + ", state = " + state, templateNode.getStateAt(state),
						learnedNode.getStateAt(state));
			}
		}
		assertEquals(templateNet.getEdges().size(), learnedNet.getEdges().size());
		for (Edge templateEdge : templateNet.getEdges()) {
			assertNotNull(learnedNet.getEdge(learnedNet.getNode(templateEdge.getOriginNode().getName()),
					learnedNet.getNode(templateEdge.getDestinationNode().getName())));
		}

		// make sure the hard constraints were not overwritten

		// Check that count(D = state0) = 0%
		node = (ProbabilisticNode) learnedNet.getNode("D");
		assertNotNull(node);
		PotentialTable countTable = kit.getCountTable(learnedNet, node);
		assertNotNull(countTable);
		assertEquals("Seed = " + seed, 0f, countTable.getValue(0), 0.00005f);

		// Check that count(F = state0 | D = state1) = 0%
		node = (ProbabilisticNode) learnedNet.getNode("F");
		assertNotNull(node);
		countTable = kit.getCountTable(learnedNet, node);
		assertNotNull(countTable);
		assertEquals("Seed = " + seed, 0f, countTable.getValue(
				// node.getStatesSize() is the 1st cell of 2nd column in CPT
				node.getStatesSize()), 0.00005f);

		// count(E|D) must match
		node = (ProbabilisticNode) learnedNet.getNode("E");
		assertNotNull(node);
		countTable = kit.getCountTable(learnedNet, node);
		assertNotNull(countTable);
		assertEquals(countEGivenD.tableSize(), countTable.tableSize());
		for (int cell = 0; cell < countEGivenD.tableSize(); cell++) {
			assertEquals("Seed = " + seed, countEGivenD.getValue(cell), countTable.getValue(cell), 0.00005f);
		}

		// save the output network
		CountCompatibleNetIO io = new CountCompatibleNetIO();
		File outputFile = File.createTempFile(getClass() + ".testParameterLearningHardConstraint", ".net");
		outputFile.deleteOnExit();
		io.save(outputFile, learnedNet);
		assertTrue(outputFile.exists());

		// load network again
		Network loadedNet = (Network) io.load(outputFile);
		assertNotNull(loadedNet);
		// make sure the structure is still the same
		assertEquals(templateNet.getNodeCount(), loadedNet.getNodeCount());
		for (Node templateNode : templateNet.getNodes()) {
			// net must have the nodes with same name
			Node loadedNode = loadedNet.getNode(templateNode.getName());
			assertNotNull("Node = " + templateNode, loadedNode);
			// nodes must have same states
			assertEquals("Node = " + templateNode, templateNode.getStatesSize(), loadedNode.getStatesSize());
			for (int state = 0; state < templateNode.getStatesSize(); state++) {
				assertEquals("Node = " + templateNode + ", state = " + state, templateNode.getStateAt(state),
						loadedNode.getStateAt(state));
			}
		}
		assertEquals(templateNet.getEdges().size(), loadedNet.getEdges().size());
		for (Edge templateEdge : templateNet.getEdges()) {
			assertNotNull(loadedNet.getEdge(loadedNet.getNode(templateEdge.getOriginNode().getName()),
					loadedNet.getNode(templateEdge.getDestinationNode().getName())));
		}

		// make sure the count tables are the same
		for (Node learnedNode : learnedNet.getNodes()) {
			PotentialTable learnedTable = kit.getCountTable(learnedNet, learnedNode);
			assertNotNull(learnedTable);
			PotentialTable loadedTable = kit.getCountTable(loadedNet, loadedNet.getNode(learnedNode.getName()));
			assertNotNull(loadedTable);
			assertEquals(learnedTable.variableCount(), loadedTable.variableCount());
			assertEquals(learnedTable.tableSize(), loadedTable.tableSize());
			for (int tableIndex = 0; tableIndex < learnedTable.tableSize(); tableIndex++) {
				float learnedValue = learnedTable.getValue(tableIndex);
				int indexInLoadedTable = loadedTable.translateTableIndex(learnedTable, tableIndex);
				assertFalse("Could not translate index " + tableIndex + " of learned table " + learnedTable
						+ " to loaded table " + loadedTable, indexInLoadedTable < 0);
				float loadedValue = loadedTable.getValue(indexInLoadedTable);
				assertEquals("Counts did not match at index " + tableIndex + " of learned table " + learnedTable
						+ ". Loaded table = " + loadedTable, learnedValue, loadedValue, 0.00005f);
			}
		}

		// make sure to delete the temp file
		// (i.e., assert that resources are released)
		// Files.delete will throw exception if failed
		Files.delete(outputFile.toPath());
	}

}
