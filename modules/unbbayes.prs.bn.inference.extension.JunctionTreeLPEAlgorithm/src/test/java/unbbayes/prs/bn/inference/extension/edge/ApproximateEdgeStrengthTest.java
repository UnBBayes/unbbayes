package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Optional;
import java.util.Random;
import java.util.Set;
import java.util.TreeMap;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.option.extension.edge.BayesFactorEdgeStrengthOptionPanel;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.util.Debug;
import unbbayes.util.random.IRandomNetworkGenerator;
import unbbayes.util.random.RandomNetworkGenerator;

/**
 * Test of {@link BayesFactorEdgeStrengthAlgorithm} and
 * {@link MutualInfoEdgeStrengthAlgorithm} with approximate algorithms, such as
 * the {@link LikelihoodWeightingInference}.
 * 
 * @author Shou Matsumoto
 */
public class ApproximateEdgeStrengthTest {

	private static boolean debug;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debug = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debug);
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

	@Test
	public final void testApproximate() throws Exception {
		// whether to show the GUI or not
		boolean showGUI = Boolean.parseBoolean(System.getenv("eclipse_IDE"));

		// load the BN from file
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		int expectedNodeCount = 8;
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());

		int numEdges = net.getEdges().size();
		assertEquals(net.getEdges().toString(), 8, numEdges);

		// the object to test
		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
				// wrap likelihood weighting
				new LikelihoodWeightingInference(net, 1000));
		algorithm.setNetwork(net);

		// use LungCancer as the class variable
		Node mainVar = net.getNode("LungCancer");
		assertNotNull(mainVar);
		algorithm.setMainVariable(mainVar);
		assertEquals(mainVar, algorithm.getMainVariable());
		// force main state of main variable to be state 0
		algorithm.getMainStates().put(mainVar, 0);

		// make sure main states are set
		// default = last states
		Map<INode, Integer> mainStates = algorithm.getMainStates();
		assertNotNull(mainStates);
		assertEquals(net.getNodeCount(), mainStates.size());
		for (Entry<INode, Integer> entry : mainStates.entrySet()) {
			if (entry.getKey().equals(mainVar)) {
				assertEquals(entry.toString(), 0, entry.getValue().intValue());
			} else {
				assertEquals(entry.toString(), entry.getKey().getStatesSize() - 1, entry.getValue().intValue());
			}
		}

		// init algorithm
		algorithm.run();

		// add evidence to x-ray
		ProbabilisticNode xRayNode = (ProbabilisticNode) net.getNode("Xray");
		assertNotNull(xRayNode);
		int xRayEvidence = 2;
		xRayNode.addFinding(xRayEvidence);
		assertEquals(xRayEvidence, algorithm.getMainStates().get(xRayNode).intValue());

		// add evidence to asia
		ProbabilisticNode asiaNode = (ProbabilisticNode) net.getNode("Asia");
		assertNotNull(asiaNode);
		int asiaEvidence = 2;
		asiaNode.addFinding(asiaEvidence);
		assertEquals(asiaEvidence, algorithm.getMainStates().get(asiaNode).intValue());

		// make sure the main var was not changed
		assertEquals(mainVar, algorithm.getMainVariable());

		// make sure main states are set
		// default = last states or evidence state
		mainStates = algorithm.getMainStates();
		assertNotNull(mainStates);
		assertEquals(net.getNodeCount(), mainStates.size());
		for (Entry<INode, Integer> entry : mainStates.entrySet()) {
			if (entry.getKey().equals(xRayNode)) {
				assertEquals(entry.toString(), xRayEvidence, entry.getValue().intValue());
			} else if (entry.getKey().equals(asiaNode)) {
				assertEquals(entry.toString(), asiaEvidence, entry.getValue().intValue());
			} else if (entry.getKey().equals(mainVar)) {
				assertEquals(entry.toString(), 0, entry.getValue().intValue());
			} else {
				assertEquals(entry.toString(), entry.getKey().getStatesSize() - 1, entry.getValue().intValue());
			}
		}

		// populate the arc strength
		algorithm.propagate();

		// make sure the arc strength were created
		// to path: Xray -> TuberculosisOrCancer -> LungCancer
		Set<Edge> edgesWithStrength = new HashSet<Edge>();
		assertNotNull(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		edgesWithStrength.add(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		assertTrue(algorithm.getStrength(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer"))) > 0.01f);

		assertNotNull(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		edgesWithStrength.add(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		assertTrue(algorithm.getStrength(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar)) < -0.01f);

		assertNotNull(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis")));
		edgesWithStrength.add(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis")));
		assertTrue(algorithm.getStrength(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis"))) > 0.01f);

		assertNotNull(net.getEdge(net.getNode("Tuberculosis"), mainVar));
		edgesWithStrength.add(net.getEdge(net.getNode("Tuberculosis"), mainVar));
		assertTrue(algorithm.getStrength(net.getEdge(net.getNode("Tuberculosis"), mainVar)) > 0.01f);

		for (Edge edge : net.getEdges()) {
			Float strength = algorithm.getStrength(edge);
			if (edgesWithStrength.contains(edge)) {
				assertNotNull(edge.toString(), strength);
				assertFalse(edge.toString(), strength.isNaN());
			} else {
				assertTrue("Edge = " + edge + ", strength = " + strength,
						strength == null || Math.abs(strength) < 0.001);
			}
		}

		// algorithm may add new edges
		assertTrue(net.getEdges().size() >= numEdges);

		// Test if we can access GUI programatically
		// to generate PNG image of the canvas
		File tempFile = File.createTempFile(net.getName(), ".png");
		tempFile.deleteOnExit();
		// the window, for the interactive popup when showGUI is on
		NetworkWindow[] shown = new NetworkWindow[1];
		if (tempFile.canWrite()) {
			// build, switch and paint the window on the event thread, where Swing rebuilds its panes (#1603)
			OnEdt.run(() -> {

				// generate window with canvas to draw the BN
				NetworkWindow window = new NetworkWindow(net);
				shown[0] = window;
				// tell the controller that this is the algorithm we chose
				window.getController().setInferenceAlgorithm(algorithm);

				// set up GUI of algorithm
				BayesFactorEdgeStrengthOptionPanel options = new BayesFactorEdgeStrengthOptionPanel(algorithm);
				options.setMediator(window.getController());

				// flush changes to option panel
				options.commitChanges();

				// switch to compilation pane
				// to access viewport of compiled BN
				window.changeToPNCompilationPane();

				Rectangle canvasSize = window.getController().calculateNetRectangle();
				BufferedImage bufferedImage = new BufferedImage(canvasSize.width, canvasSize.height,
						BufferedImage.TYPE_INT_ARGB);

				Graphics2D graphic = bufferedImage.createGraphics();
				window.getGraphPane().getGraphViewport().paint(graphic);
				graphic.dispose();

				// save image to temporary file
				ImageIO.write(bufferedImage, "png", tempFile);
				assertTrue(tempFile.exists());
				assertTrue(tempFile.isFile());

				// return to normal mode
				window.changeToPNEditionPane();
			});
		}

		// remove automatic arcs
		// on the event thread: with a window attached, the restore resizes its shapes (GraphPane.resizeAllToFitText, #1603)
		OnEdt.run(() -> algorithm.restoreNetBackup(true));

		// arcs should be equal to the ones before we ran the algorithm
		assertEquals(net.getEdges().toString(), numEdges, net.getEdges().size());

		if (showGUI) {

			// reuse GUI methods instead
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image", true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);

			// show interactive popup
			assertNotNull(shown[0]);
			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
			frame.getContentPane().add(shown[0]);
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);
		}

		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		assertTrue(net.getEdges().toString(), net.getEdges().size() >= numEdges);

		// just to make sure the temp file is deleted
		tempFile.delete();
	}
	

	/**
	 * <ol>
	 * <li>Starts up the algorithm with {@link IEdgeStrengthAlgorithm#run()},</li>
	 * <li>insert evidence to the provided node,</li>
	 * <li>runs {@link IEdgeStrengthAlgorithm#propagate()}</li>
	 * <li>{@link IEdgeStrengthAlgorithm#reset()} will be executed at the end to
	 * reset the probabilities and arc strengths.</li>
	 * </ol>
	 * 
	 * 
	 * @param algorithm     : the algorithm to run
	 * @param net           : the Bayes net
	 * @param evidenceNodeName  : node to add evidence
	 * @param evidenceState : state of evidence
	 * 
	 * @return map containing the edge strength of all edges at
	 *         {@link ProbabilisticNetwork#getEdges()} plus potential
	 *         moralization arcs.
	 */
	public Map<Edge, Optional<Float>> calculateEdgeStrength(IEdgeStrengthAlgorithm algorithm, ProbabilisticNetwork net,
			String evidenceNodeName, int evidenceState) {

		// set up
		algorithm.setNetwork(net);
		algorithm.run();

		// add evidence and propagate
		ProbabilisticNode evidenceNode = ((ProbabilisticNode)net.getNode(evidenceNodeName));
		evidenceNode.addFinding(evidenceState);
		algorithm.propagate();

		// store edge strength
		Map<Edge, Optional<Float>> ret = new TreeMap<>(
				(edge1, edge2) -> edge1.toString().compareToIgnoreCase(edge2.toString()));
		for (Edge edge : net.getEdges()) {
			ret.put(edge, Optional.ofNullable(algorithm.getStrength(edge)));
		}

		// clear edge strength
		evidenceNode.resetEvidence();
		algorithm.reset();
		algorithm.clearStrength();

		return ret;
	}

	/**
	 * Compares the Bayes factor arc strengths on randomly generated net(s)
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testCompareBayesFactorEdgeStrengthRandomNet() throws Exception {
		// how many times to run the experiment
		int numIterations = 10; //50;
		// how many samples to generate for approximate inference
		int numSamplesLikelihoodWeighting = 1000;

		long seed = System.currentTimeMillis();
		Debug.println("Seed = " + seed);

		// randomizer also to randomly pick a pair of variables
		Random rand = new Random(seed);

		// the random network builder
		IRandomNetworkGenerator generator = RandomNetworkGenerator.getInstance(
				// number of nodes
				10, //30,
				// min, max number of states
				3, 3,
				// Max 5 parents per node
				5,
				// we can use known seed (in case we need reproducibility)
				rand,
				// null == default builder
				null);

		// Mean absolute error (MAE) is this sum / total num arcs analyzed
		// MAE of exact prob inference + approximate arc strength
		// junction tree algorithm
		double sumAbsoluteErrorJT = 0; 
		double sumSquareErrorJT = 0; 
		// MAE of approximate prob inference + approximate arc strength
		// likelihood weighting
		double sumAbsoluteErrorLW = 0; 
		double sumSquareErrorLW = 0; 
		// Total number of arcs analyzed (to estimate mean absolute error)
		int totalNumArcsAnalyzed = 0;
		// run the experiments
		for (int iteration = 0; iteration < numIterations; iteration++) {

			// build random network
			ProbabilisticNetwork net = (ProbabilisticNetwork) generator.generateRandomNet();

			// pick a main class variable
			ProbabilisticNode main = (ProbabilisticNode) net.getNodeAt(rand.nextInt(net.getNodeCount()));

			// pick a variable for evidence
			ProbabilisticNode evidence;
			do {
				evidence = (ProbabilisticNode) net.getNodeAt(rand.nextInt(net.getNodeCount()));
				// do not add evidence to main variable
			} while (main.equals(evidence));

			// pick a state for evidence
			int evidenceState = rand.nextInt(evidence.getStatesSize());

			// Run exact prob inference with exact edge strength algorithms.
			// This will be our baseline (ground truth)
			Map<Edge, Optional<Float>> edgeStrengthGroundTruth = null;
			{
				BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
						// exact prob inference
						new JunctionTreeAlgorithm());
				// exact edge strength
				algorithm.setUseCliquePotentials(true);
				algorithm.setMainVariable(main);
				edgeStrengthGroundTruth = calculateEdgeStrength(algorithm, net, evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth);
			// edge strength may also consider inter causal dependency as arcs,
			// so the number of results will be larger than number of .
			assertTrue("Seed = " + seed + ", iteration " + iteration,
					net.getEdges().size() <= edgeStrengthGroundTruth.size());

			// run exact prob inference with approximate edge strength algorithms
			Map<Edge, Optional<Float>> edgeStrengthJTApprox = null;
			{
				BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
						// exact prob inference
						new JunctionTreeAlgorithm());
				// approximate edge strength
				algorithm.setUseCliquePotentials(false);
				algorithm.setMainVariable(main);
				edgeStrengthJTApprox = calculateEdgeStrength(algorithm, net, evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthJTApprox);
			assertEquals("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth.size(),
					edgeStrengthJTApprox.size());

			// mean absolute error is additive
			for (Edge edge : edgeStrengthGroundTruth.keySet()) {
				float expected = edgeStrengthGroundTruth.get(edge).orElse(0f);
				float obtained = edgeStrengthJTApprox.get(edge).orElse(0f);
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isInfinite(expected));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isNaN(expected));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isInfinite(obtained));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isNaN(obtained));
				sumAbsoluteErrorJT += Math.abs(expected - obtained);
				sumSquareErrorJT += (expected - obtained) * (expected - obtained);
			}

			// run approximate prob inference with approximate edge strength algorithms
			Map<Edge, Optional<Float>> edgeStrengthLW = null;
			{
				BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
						// approximate prob inference
						new LikelihoodWeightingInference(net, numSamplesLikelihoodWeighting));
				// approximate edge strength
				algorithm.setUseCliquePotentials(false);
				algorithm.setMainVariable(main);
				edgeStrengthLW = calculateEdgeStrength(algorithm, net, evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthLW);
			assertEquals("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth.size(),
					edgeStrengthLW.size());

			// mean absolute error is additive
			for (Edge edge : edgeStrengthGroundTruth.keySet()) {
				float expected = edgeStrengthGroundTruth.get(edge).orElse(0f);
				float obtained = edgeStrengthLW.get(edge).orElse(0f);
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isInfinite(expected));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isNaN(expected));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isInfinite(obtained));
				assertFalse("Seed = " + seed + ", iteration = " + iteration + ", edge = " + edge, Float.isNaN(obtained));
				sumAbsoluteErrorLW += Math.abs(expected - obtained);
				sumSquareErrorLW += (expected - obtained) * (expected - obtained);
			}

			totalNumArcsAnalyzed += edgeStrengthGroundTruth.size();

		}

		// each iteration must have analyzed at least 1 arc
		assertTrue(totalNumArcsAnalyzed >= numIterations);

		System.out.println("Arcs analyzed = " + totalNumArcsAnalyzed);
		System.out.println("MAE(Junction Tree) = " + (sumAbsoluteErrorJT / totalNumArcsAnalyzed));
		System.out.println("MAE(Likelihood Weighting) = " + (sumAbsoluteErrorLW / totalNumArcsAnalyzed));
		System.out.println("MSE(Junction Tree) = " + (sumSquareErrorJT / totalNumArcsAnalyzed));
		System.out.println("MSE(Likelihood Weighting) = " + (sumSquareErrorLW / totalNumArcsAnalyzed));

	}
	
	/**
	 * Compares the mutual information arc strengths on randomly generated net(s)
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testCompareMutualInfoEdgeStrengthRandomNet() throws Exception {
		// how many times to run the experiment
		int numIterations = 10; //50;
		// how many samples to generate for approximate inference
		int numSamplesLikelihoodWeighting = 1000;

		long seed = System.currentTimeMillis();
		Debug.println("Seed = " + seed);

		// randomizer also to randomly pick a pair of variables
		Random rand = new Random(seed);

		// the random network builder
		IRandomNetworkGenerator generator = RandomNetworkGenerator.getInstance(
				// number of nodes
				10, //30,
				// min, max number of states
				3, 3,
				// Max 5 parents per node
				5,
				// we can use known seed (in case we need reproducibility)
				rand,
				// null == default builder
				null);

		// Mean absolute error (MAE) is this sum / total num arcs analyzed
		// MAE of exact prob inference + approximate arc strength
		// junction tree algorithm
		double sumAbsoluteErrorJT = 0;
		double sumSquareErrorJT = 0;
		// MAE of approximate prob inference + approximate arc strength
		// likelihood weighting
		double sumAbsoluteErrorLW = 0;
		double sumSquareErrorLW = 0;
		// Total number of arcs analyzed (to estimate mean absolute error)
		int totalNumArcsAnalyzed = 0;
		// run the experiments
		for (int iteration = 0; iteration < numIterations; iteration++) {

			// build random network
			ProbabilisticNetwork net = (ProbabilisticNetwork) generator.generateRandomNet();

			// pick a variable & state for evidence
			ProbabilisticNode evidence = (ProbabilisticNode) net.getNodeAt(rand.nextInt(net.getNodeCount()));
			int evidenceState = rand.nextInt(evidence.getStatesSize());

			// Run exact prob inference with exact edge strength algorithms.
			// This will be our baseline (ground truth)
			Map<Edge, Optional<Float>> edgeStrengthGroundTruth = null;
			{
				MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(
						// exact prob inference and mutual info calculation
						new JunctionTreeAlgorithm());
				edgeStrengthGroundTruth = calculateEdgeStrength(algorithm, 
						// use a clone to avoid changes to original network
						algorithm.new ProbabilisticNetworkClone(net), 
						evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth);
			// edge strength may also consider inter causal dependency as arcs,
			// so the number of results will be larger than number of .
			assertTrue("Seed = " + seed + ", iteration " + iteration,
					net.getEdges().size() <= edgeStrengthGroundTruth.size());

			// run exact prob inference with approximate edge strength algorithms
			Map<Edge, Optional<Float>> edgeStrengthJTApprox = null;
			{
				MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(
						// approximate mutual info calculation
						new ApproximateMutualInformationAlgorithmWrapper(
								// exact prob inference
								new JunctionTreeAlgorithm()));
				edgeStrengthJTApprox = calculateEdgeStrength(algorithm, 
						// use a clone to avoid changes to original network
						algorithm.new ProbabilisticNetworkClone(net),  
						evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthJTApprox);
			assertEquals("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth.size(),
					edgeStrengthJTApprox.size());

			// mean absolute error is additive
			for (Edge edge : edgeStrengthGroundTruth.keySet()) {
				float expected = edgeStrengthGroundTruth.get(edge).orElse(0f);
				float obtained = edgeStrengthJTApprox.get(edge).orElse(0f);
				if (!Float.isInfinite(expected - obtained) && !Float.isNaN(expected - obtained)) {
					sumAbsoluteErrorJT += Math.abs(expected - obtained);
					sumSquareErrorJT += (expected - obtained) * (expected - obtained);
				} // else TODO use some penalty factor
			}

			// run approximate prob inference with approximate edge strength algorithms
			Map<Edge, Optional<Float>> edgeStrengthLW = null;
			{
				MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(
						// approximate mutual info calculation
						new ApproximateMutualInformationAlgorithmWrapper(
								// approximate prob inference
								new LikelihoodWeightingInference(
										// it's OK to use the original net 
										// because this is the last algorithm to analyze
										net, numSamplesLikelihoodWeighting)));
				edgeStrengthLW = calculateEdgeStrength(algorithm, 
						// it's OK to use the original net 
						// because this is the last algorithm to analyze
						net, 
						evidence.getName(), evidenceState);
			}
			assertNotNull("Seed = " + seed + ", iteration " + iteration, edgeStrengthLW);
			assertEquals("Seed = " + seed + ", iteration " + iteration, edgeStrengthGroundTruth.size(),
					edgeStrengthLW.size());

			// mean absolute error is additive
			for (Edge edge : edgeStrengthGroundTruth.keySet()) {
				float expected = edgeStrengthGroundTruth.get(edge).orElse(0f);
				float obtained = edgeStrengthLW.get(edge).orElse(0f);
				if (!Float.isInfinite(expected - obtained) && !Float.isNaN(expected - obtained)) {
					sumAbsoluteErrorLW += Math.abs(expected - obtained);
					sumSquareErrorLW += (expected - obtained) * (expected - obtained);
				}  // else TODO use some penalty factor
			}

			totalNumArcsAnalyzed += edgeStrengthGroundTruth.size();

		}

		// each iteration must have analyzed at least 1 arc
		assertTrue(totalNumArcsAnalyzed >= numIterations);

		System.out.println("Arcs analyzed = " + totalNumArcsAnalyzed);
		System.out.println("MAE(Junction Tree) = " + (sumAbsoluteErrorJT / totalNumArcsAnalyzed));
		System.out.println("MAE(Likelihood Weighting) = " + (sumAbsoluteErrorLW / totalNumArcsAnalyzed));
		System.out.println("MSE(Junction Tree) = " + (sumSquareErrorJT / totalNumArcsAnalyzed));
		System.out.println("MSE(Likelihood Weighting) = " + (sumSquareErrorLW / totalNumArcsAnalyzed));

	}


}
