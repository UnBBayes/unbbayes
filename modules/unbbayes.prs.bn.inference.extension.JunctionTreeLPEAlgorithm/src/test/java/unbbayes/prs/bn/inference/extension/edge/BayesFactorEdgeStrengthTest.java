package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashSet;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;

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
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.Debug;

/**
 * These are basic tests for {@link BayesFactorEdgeStrengthAlgorithm} and
 * {@link BayesFactorEdgeStrengthOptionPanel}.
 * 
 * @author cardialfly
 */
public class BayesFactorEdgeStrengthTest {

	private static boolean debugMode;

	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		// backup config
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		// restore to backup
		Debug.setDebug(debugMode);
	}

	@Before
	public void setUp() throws Exception {
	}

	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Basic tests of {@link BayesFactorEdgeStrengthAlgorithm}
	 * 
	 * @throws Exception
	 */
	@Test
	public void testUseCPTs() throws Exception {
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
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);
		// use CPTs instead of clique potentials
		algorithm.setUseCliquePotentials(false);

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
		if (tempFile.canWrite()) {
			// build, switch and paint the window on the event thread, where Swing rebuilds its panes (#1603)
			OnEdt.run(() -> {

				// generate window with canvas to draw the BN
				NetworkWindow window = new NetworkWindow(net);
				// tell the controller that this is the algorithm we chose
				window.getController().setInferenceAlgorithm(algorithm);

				// set up GUI of algorithm
				BayesFactorEdgeStrengthOptionPanel options = new BayesFactorEdgeStrengthOptionPanel(algorithm);
				options.setMediator(window.getController());

				// flush changes to option panel
				options.commitChanges();

				// init algorithm
	//			algorithm.run();
				// populate the arc strength
	//			algorithm.propagate();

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
//			assertNotNull(window);
//			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
//			frame.getContentPane().add(window);
//			frame.setPreferredSize(new Dimension(800, 600));
//			frame.pack();
//			frame.setVisible(true);
		}

		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		assertTrue(net.getEdges().toString(), net.getEdges().size() >= numEdges);

		// just to make sure the temp file is deleted
		tempFile.delete();
	}
	
	/**
	 * Compares the effect of {@link BayesFactorEdgeStrengthAlgorithm#setUseCliquePotentials(boolean)}
	 * 
	 * @throws Exception
	 */
	@Test
	public void testUseCliquePotentials() throws Exception {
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
		BayesFactorEdgeStrengthAlgorithm algorithm1 = new BayesFactorEdgeStrengthAlgorithm(
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm1.setUseCliquePotentials(true);
		algorithm1.setNetwork(net);
		
		// use LungCancer as the class variable
		Node mainVar = net.getNode("LungCancer");
		assertNotNull(mainVar);
		algorithm1.setMainVariable(mainVar);
		assertEquals(mainVar, algorithm1.getMainVariable());
		// force main state of main variable to be state 0
		algorithm1.getMainStates().put(mainVar, 0);
		
		// make sure main states are set
		// default = last states
		Map<INode, Integer> mainStates = algorithm1.getMainStates();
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
		algorithm1.run();
		
		// add evidence to x-ray
		ProbabilisticNode xRayNode = (ProbabilisticNode) net.getNode("Xray");
		assertNotNull(xRayNode);
		int xRayEvidence = 2;
		xRayNode.addFinding(xRayEvidence);
		assertEquals(xRayEvidence, algorithm1.getMainStates().get(xRayNode).intValue());
		
		// add evidence to asia
		ProbabilisticNode asiaNode = (ProbabilisticNode) net.getNode("Asia");
		assertNotNull(asiaNode);
		int asiaEvidence = 2;
		asiaNode.addFinding(asiaEvidence);
		assertEquals(asiaEvidence, algorithm1.getMainStates().get(asiaNode).intValue());
		
		// make sure the main var was not changed
		assertEquals(mainVar, algorithm1.getMainVariable());
		
		// make sure main states are set
		// default = last states or evidence state
		mainStates = algorithm1.getMainStates();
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
		algorithm1.propagate();
		
		// make sure the arc strength were created
		// to path: Xray -> TuberculosisOrCancer -> LungCancer
		Set<Edge> edgesWithStrength = new HashSet<Edge>();
		assertNotNull(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		edgesWithStrength.add(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		assertTrue(algorithm1.getStrength(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer"))) > 0.01f);
		
		assertNotNull(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		edgesWithStrength.add(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		assertTrue(algorithm1.getStrength(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar)) < -0.01f);
		
		assertNotNull(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis")));
		edgesWithStrength.add(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis")));
		assertTrue(algorithm1.getStrength(net.getEdge(net.getNode("Asia"), net.getNode("Tuberculosis"))) > 0.01f);
		
		assertNotNull(net.getEdge(net.getNode("Tuberculosis"), mainVar));
		edgesWithStrength.add(net.getEdge(net.getNode("Tuberculosis"), mainVar));
		assertTrue(algorithm1.getStrength(net.getEdge(net.getNode("Tuberculosis"), mainVar)) > 0.01f);
		
		for (Edge edge : net.getEdges()) {
			Float strength = algorithm1.getStrength(edge);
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
		if (tempFile.canWrite()) {
			// build, switch and paint the window on the event thread, where Swing rebuilds its panes (#1603)
			OnEdt.run(() -> {
			
				// generate window with canvas to draw the BN
				NetworkWindow window = new NetworkWindow(net);
				// tell the controller that this is the algorithm we chose
				window.getController().setInferenceAlgorithm(algorithm1);
			
				// set up GUI of algorithm
				BayesFactorEdgeStrengthOptionPanel options = new BayesFactorEdgeStrengthOptionPanel(algorithm1);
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
		OnEdt.run(() -> algorithm1.restoreNetBackup(true));
		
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
//			assertNotNull(window);
//			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
//			frame.getContentPane().add(window);
//			frame.setPreferredSize(new Dimension(800, 600));
//			frame.pack();
//			frame.setVisible(true);
		}
		
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		assertTrue(net.getEdges().toString(), net.getEdges().size() >= numEdges);
		
		// just to make sure the temp file is deleted
		tempFile.delete();
	}

	/**
	 * Tests of {@link BayesFactorEdgeStrengthAlgorithm} with
	 * {@link BayesFactorEdgeStrengthAlgorithm#MPE_ABDUCTION_ALGORITHM} as the
	 * algorithm to calculate the states at
	 * {@link BayesFactorEdgeStrengthAlgorithm#getMainStates()}
	 * 
	 * @throws Exception
	 */
	@Test
	public void testAbduction() throws Exception {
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
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);

		// calculate main states automatically with most-probable explanation algorithm
		algorithm.setAbductionAlgorithm(BayesFactorEdgeStrengthAlgorithm.MPE_ABDUCTION_ALGORITHM);

		// use LungCancer as the class variable
		Node mainVar = net.getNode("LungCancer");
		assertNotNull(mainVar);
		algorithm.setMainVariable(mainVar);
		assertEquals(mainVar, algorithm.getMainVariable());

		// init algorithm
		algorithm.run();

		// make sure main states are set to MPE
		Map<INode, Integer> mainStates = algorithm.getMainStates();
		assertNotNull(mainStates);
		assertEquals(net.getNodeCount(), mainStates.size());
		for (Entry<INode, Integer> entry : mainStates.entrySet()) {
			// the 1st state is the prior most probable explanation of this model
			assertEquals(entry.toString(), 0, entry.getValue().intValue());
		}

		// add evidence to x-ray
		ProbabilisticNode xRayNode = (ProbabilisticNode) net.getNode("Xray");
		assertNotNull(xRayNode);
		int xRayEvidence = 2;
		xRayNode.addFinding(xRayEvidence);
		assertEquals(xRayEvidence, algorithm.getMainStates().get(xRayNode).intValue());

		// make sure the main var was not changed
		assertEquals(mainVar, algorithm.getMainVariable());

		// populate the arc strength
		algorithm.propagate();

		// make sure main states are updated to new MPE
		mainStates = algorithm.getMainStates();
		assertNotNull(mainStates);
		assertEquals(net.getNodeCount(), mainStates.size());

		// MPE is last state for all nodes,
		// except asia and tuberculosis (MPE = 1st state)
		for (Entry<INode, Integer> entry : mainStates.entrySet()) {
			if (entry.getKey().getName().equals("Asia") || entry.getKey().getName().equals("Tuberculosis")) {
				assertEquals(entry.toString(), 0, entry.getValue().intValue());
			} else {
				assertEquals(entry.toString(), entry.getKey().getStatesSize() - 1, entry.getValue().intValue());
			}
		}

		// make sure the arc strength were created
		// to path: Xray -> TuberculosisOrCancer -> LungCancer
		Set<Edge> edgesWithStrength = new HashSet<Edge>();
		assertNotNull(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		edgesWithStrength.add(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer")));
		assertTrue(algorithm.getStrength(net.getEdge(xRayNode, net.getNode("TuberculosisOrCancer"))) > 0.01f);

		assertNotNull(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		edgesWithStrength.add(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar));
		assertTrue(algorithm.getStrength(net.getEdge(net.getNode("TuberculosisOrCancer"), mainVar)) > 0.01f);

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
		NetworkWindow window = null;
		BayesFactorEdgeStrengthOptionPanel options = new BayesFactorEdgeStrengthOptionPanel(algorithm);
		if (tempFile.canWrite()) {

			// generate window with canvas to draw the BN
			window = new NetworkWindow(net);
			// tell the controller that this is the algorithm we chose
			window.getController().setInferenceAlgorithm(algorithm);

			// set up GUI of algorithm
			options.setMediator(window.getController());

			// flush changes to option panel
			options.commitChanges();

			// init algorithm
//			algorithm.run();
			// populate the arc strength
//			algorithm.propagate();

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
//			assertNotNull(window);
//			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
//			frame.getContentPane().add(window);
//			frame.setPreferredSize(new Dimension(800, 600));
//			frame.pack();
//			frame.setVisible(true);
		}

		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		assertTrue(net.getEdges().toString(), net.getEdges().size() >= numEdges);

		// just to make sure the temp file is deleted
		tempFile.delete();
	}

	/**
	 * This is a regression test that happened when we have the following structure:
	 * 
	 * <pre>
	 * C1   C2(target)
	 *  \   /
	 *   v v
	 *    C3
	 * </pre>
	 * 
	 * If we simultaneously insert an evidence to C3 and C1 (or if we add evidence
	 * first to C3, propagate and then add evidence to C1), the inter-causal
	 * influence C1->C2 works. However, if we add an evidence to C1, propagate, and
	 * then add evidence to C4, the inter-causal influence C1->C2 does not work.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testExplainOutRegression() throws Exception {
		// whether to show the GUI or not
		boolean showGUI = Boolean.parseBoolean(System.getenv("eclipse_IDE"));

		// load the BN from file
		File input = new File(getClass().getResource("/ExplainOutRegressionTest.net").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		// the object to test
		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);

		// use C2 as the class variable
		Node mainVar = net.getNode("C2");
		assertNotNull(mainVar);
		algorithm.setMainVariable(mainVar);
		assertEquals(mainVar, algorithm.getMainVariable());

		// init algorithm
		algorithm.run();

		// add evidence to C1
		ProbabilisticNode c1 = (ProbabilisticNode) net.getNode("C1");
		assertNotNull(c1);
		int c1Evidence = 1;
		c1.addFinding(c1Evidence);
		assertEquals(c1Evidence, algorithm.getMainStates().get(c1).intValue());

		// populate the arc strength
		algorithm.propagate();

		// add evidence to C3
		ProbabilisticNode c3 = (ProbabilisticNode) net.getNode("C3");
		assertNotNull(c3);
		int c3Evidence = 1;
		c3.addFinding(c3Evidence);
		assertEquals(c3Evidence, algorithm.getMainStates().get(c3).intValue());

		// populate the arc strength
		algorithm.propagate();

		// make sure the algorithm has created a virtual inter-causal arc
		assertNotNull(net.getEdge(net.getNode("C1"), net.getNode("C2")));
		// the effect of evidence must be negative (explaining-out)
		assertTrue(algorithm.getStrength(net.getEdge(net.getNode("C1"), net.getNode("C2"))) < -0.01f);

		// Test if we can access GUI programatically
		// to generate PNG image of the canvas
		File tempFile = File.createTempFile(net.getName(), ".png");
		tempFile.deleteOnExit();
		NetworkWindow window = null;
		BayesFactorEdgeStrengthOptionPanel options = new BayesFactorEdgeStrengthOptionPanel(algorithm);
		if (tempFile.canWrite()) {

			// generate window with canvas to draw the BN
			window = new NetworkWindow(net);
			// tell the controller that this is the algorithm we chose
			window.getController().setInferenceAlgorithm(algorithm);

			// set up GUI of algorithm
			options.setMediator(window.getController());

			// flush changes to option panel
			options.commitChanges();

			// init algorithm
//			algorithm.run();
			// populate the arc strength
//			algorithm.propagate();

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
		}

		// remove automatic arcs
		// on the event thread: with a window attached, the restore resizes its shapes (GraphPane.resizeAllToFitText, #1603)
		OnEdt.run(() -> algorithm.restoreNetBackup(true));

		// arcs should be equal to the ones before we ran the algorithm
		assertEquals(net.getEdges().toString(), 2, net.getEdges().size());

		if (showGUI) {

			// reuse GUI methods instead
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image", true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);

			// show interactive popup
//			assertNotNull(window);
//			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
//			frame.getContentPane().add(window);
//			frame.setPreferredSize(new Dimension(800, 600));
//			frame.pack();
//			frame.setVisible(true);
		}

		assertEquals(net.getEdges().toString(), 3, net.getNodeCount());

		// just to make sure the temp file is deleted
		tempFile.delete();
	}
	
	/**
	 * <p>
	 * This is a test method for
	 * {@link BayesFactorEdgeStrengthAlgorithm#getGlobalQualitativeInfluenceDirection()}.
	 * </p>
	 * <p>
	 * The Bayes net is a chain of Boolean nodes:
	 * </p>
	 * 
	 * <pre>
	 * N0 -> N1 -> N2 -> N3 -> N4 -> N5
	 * </pre>
	 * 
	 * @throws Exception
	 */
	@Test
	public void testGetGlobalQualitativeInfluenceDirection() throws Exception {

		// whether to show the GUI or not
		boolean showGUI = Boolean.parseBoolean(System.getenv("eclipse_IDE"));

		// load the network "N0 -> N1 -> N2 -> N3 -> N4 -> N5" from file
		File input = new File(getClass().getResource("/simpleChain.net").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		// the object to test
		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);

		// use N2 as the class variable
		Node mainVar = net.getNode("N2");
		assertNotNull(mainVar);
		algorithm.setMainVariable(mainVar);
		assertEquals(mainVar, algorithm.getMainVariable());

		// init algorithm
		algorithm.run();

		// add evidence to N0 = true
		ProbabilisticNode n0 = (ProbabilisticNode) net.getNode("N0");
		assertNotNull(n0);
		int n0Evidence = 1;
		n0.addFinding(n0Evidence);
		assertEquals(n0Evidence, algorithm.getMainStates().get(n0).intValue());

		// add evidence to N4 = false
		ProbabilisticNode n4 = (ProbabilisticNode) net.getNode("N4");
		assertNotNull(n4);
		int n4Evidence = 0;
		n4.addFinding(n4Evidence);
		assertEquals(n4Evidence, algorithm.getMainStates().get(n4).intValue());

		// populate the arc strength
		algorithm.propagate();

		// the main variable & state should not change
		assertEquals(mainVar, algorithm.getMainVariable());
		assertEquals(1, algorithm.getMainStates().get(mainVar).intValue());

		// obtain the map of global influences
		Map<INode, Boolean> influences = algorithm.getGlobalQualitativeInfluenceDirection();

		// the map should contain the 2 evidence nodes
		assertEquals("Map = " + influences, 2, influences.size());
		// the keys are the network's own nodes, not those of the backup with the same names (issue #37)
		for (INode key : influences.keySet()) {
			assertSame(((ProbabilisticNetwork) algorithm.getNetwork()).getNode(key.getName()), key);
		}

		// Influence of N0 to main node should be positive
		assertNotNull("Map = " + influences, influences.get(n0));
		assertTrue(influences.get(n0));

		// Influence of N4 to main node should be negative
		assertNotNull("Map = " + influences, influences.get(n4));
		assertFalse(influences.get(n4));

		if (showGUI) {
			// generate window with canvas to draw the BN
			NetworkWindow window = new NetworkWindow(net);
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
			File tempFile = File.createTempFile(net.getName(), ".png");
			tempFile.deleteOnExit();
			ImageIO.write(bufferedImage, "png", tempFile);
			assertTrue(tempFile.exists());
			assertTrue(tempFile.isFile());

			// reuse GUI methods instead
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image", true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);

			tempFile.delete();
			options.setEnabled(false);
			window.setEnabled(false);
			window.dispose();
		}

		// change the main state of main node
		algorithm.getMainStates().put(mainVar, 0);

		// reset the evidence
		algorithm.reset();

		// add evidence to N0 = true
		n0.addFinding(n0Evidence);
		// add evidence to N4 = false
		n4.addFinding(n4Evidence);

		// add evidence to N5 = true
		ProbabilisticNode n5 = (ProbabilisticNode) net.getNode("N5");
		assertNotNull(n5);
		int n5Evidence = 1;
		n5.addFinding(n5Evidence);
		assertEquals(n5Evidence, algorithm.getMainStates().get(n5).intValue());

		// update the influence
		algorithm.propagate();

		// the main variable & state should not change
		assertEquals(mainVar, algorithm.getMainVariable());
		assertEquals(0, algorithm.getMainStates().get(mainVar).intValue());

		// obtain the map of global influences
		influences = algorithm.getGlobalQualitativeInfluenceDirection();

		// the map should contain the 3 evidence nodes
		assertEquals("Map = " + influences, 3, influences.size());

		// Influence of N0 to main node should be negative now
		assertNotNull("Map = " + influences, influences.get(n0));
		assertFalse(influences.get(n0));

		// Influence of N4 to main node should be positive now
		assertNotNull("Map = " + influences, influences.get(n4));
		assertTrue(influences.get(n4));

		// Influence of N5 to main node should be present but negligible
		assertTrue("Map = " + influences, influences.containsKey(n5));
		assertNull("Map = " + influences, influences.get(n5));

		if (showGUI) {
			// generate window with canvas to draw the BN
			NetworkWindow window = new NetworkWindow(net);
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
			File tempFile = File.createTempFile(net.getName(), ".png");
			tempFile.deleteOnExit();
			ImageIO.write(bufferedImage, "png", tempFile);
			assertTrue(tempFile.exists());
			assertTrue(tempFile.isFile());

			// reuse GUI methods instead
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image", true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);

			tempFile.delete();
			options.setEnabled(false);
			window.setEnabled(false);
			window.dispose();
		}
	}

	/**
	 * {@link BayesFactorEdgeStrengthAlgorithm#getGlobalQualitativeInfluenceDirection()} on arcs with no strength,
	 * as after {@link AbstractEdgeStrengthAlgorithm#restoreNetBackup(boolean)}. The GUI listener calls this method
	 * while the graph is repainted. Without a cached result, it used to add the moralization arcs back to the
	 * network and throw a NullPointerException on their missing strength, so the GUI tests of this class failed at
	 * random with "Could not find or set a shape for node" (#168).
	 * 
	 * @throws Exception
	 */
	@Test
	public void testGlobalQualitativeInfluenceDirectionWithoutStrength() throws Exception {
		File input = new File(getClass().getResource("/simpleChain.net").toURI());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
		assertNotNull(net);

		BayesFactorEdgeStrengthAlgorithm algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);
		Node mainVar = net.getNode("N2");
		algorithm.setMainVariable(mainVar);
		algorithm.run();

		int numEdges = net.getEdges().size();

		// no strength before propagating: the influence is unknown, and the network is not changed
		assertTrue(algorithm.getGlobalQualitativeInfluenceDirection().isEmpty());
		assertEquals(net.getEdges().toString(), numEdges, net.getEdges().size());

		// evidence on both sides of the main variable
		((ProbabilisticNode) net.getNode("N0")).addFinding(1);
		((ProbabilisticNode) net.getNode("N4")).addFinding(0);
		algorithm.propagate();
		Map<INode, Boolean> influences = algorithm.getGlobalQualitativeInfluenceDirection();
		assertEquals("Map = " + influences, 2, influences.size());
		// the keys are the network's own nodes, not those of the backup with the same names (issue #37)
		for (INode key : influences.keySet()) {
			assertSame(((ProbabilisticNetwork) algorithm.getNetwork()).getNode(key.getName()), key);
		}

		// restore the arcs and clear the strengths: the influence is unknown now. Asking for it must not fail
		// (it used to throw a NullPointerException) nor add arcs back to the restored network.
		// on the event thread: with a window attached, the restore resizes its shapes (GraphPane.resizeAllToFitText, #1603)
		OnEdt.run(() -> algorithm.restoreNetBackup(true));
		assertEquals(net.getEdges().toString(), numEdges, net.getEdges().size());
		influences = algorithm.getGlobalQualitativeInfluenceDirection();
		assertNotNull(influences);
		assertTrue("Map = " + influences, influences.isEmpty());
		assertEquals(net.getEdges().toString(), numEdges, net.getEdges().size());

		// propagating again computes the strengths and the influences again (nothing stale was cached)
		algorithm.propagate();
		influences = algorithm.getGlobalQualitativeInfluenceDirection();
		assertEquals("Map = " + influences, 2, influences.size());
		// the keys are the network's own nodes, not those of the backup with the same names (issue #37)
		for (INode key : influences.keySet()) {
			assertSame(((ProbabilisticNetwork) algorithm.getNetwork()).getNode(key.getName()), key);
		}
	}

}
