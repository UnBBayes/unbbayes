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
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.util.Debug;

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
		NetworkWindow window = null;
		if (tempFile.canWrite()) {

			// generate window with canvas to draw the BN
			window = new NetworkWindow(net);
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
		}

		// remove automatic arcs
		algorithm.restoreNetBackup(true);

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
			assertNotNull(window);
			frame = new JDialog(JOptionPane.getRootFrame(), "Interactive GUI", true);
			frame.getContentPane().add(window);
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);
		}

		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		assertTrue(net.getEdges().toString(), net.getEdges().size() >= numEdges);

		// just to make sure the temp file is deleted
		tempFile.delete();
	}

}
