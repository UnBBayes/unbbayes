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
import unbbayes.gui.option.extension.edge.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.likelihoodweighting.inference.LikelihoodWeightingInference;
import unbbayes.util.Debug;

/**
 * These are basic tests for {@link MutualInfoEdgeStrengthAlgorithm} and
 * {@link MutualInfoEdgeStrengthOptionPanel}.
 * 
 * @author cardialfly
 */
public class MutualInfoEdgeStrengthTest {

	private static boolean debugMode;
	private ProbabilisticNetwork net = null;
	private boolean showGUI = false;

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

		// load the BN from file
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		net = (ProbabilisticNetwork) new NetIO().load(input);

	}

	@After
	public void tearDown() throws Exception {
	}

	@Test
	public void test() throws Exception {
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		int expectedNodeCount = 8;
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());

		int numEdges = net.getEdges().size();
		assertEquals(net.getEdges().toString(), 8, numEdges);

		// the object to test
		MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(
				// wrap a junction tree algorithm
				new JunctionTreeAlgorithm());
		algorithm.setNetwork(net);

		// init algorithm
		algorithm.run();

		// populate the arc strength
		algorithm.propagate();

		// make sure the arc strength were created
		for (Edge edge : algorithm.getNetwork().getEdges()) {
			Float strength = algorithm.getStrength(edge);
			assertNotNull(edge.toString(), strength);
			assertFalse(edge.toString(), strength.isNaN());
			assertTrue(edge.toString(), strength >= 0);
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
				MutualInfoEdgeStrengthOptionPanel options = new MutualInfoEdgeStrengthOptionPanel(algorithm);
				options.setMediator(window.getController());

				// flush changes to option panel
				options.commitChanges();
			
				// init algorithm
	//			algorithm.run();
				// populate the arc strength
				algorithm.propagate();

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
//		algorithm.deleteMoralizationArcs();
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
	 * This is the same of {@link #test()}, but it will use
	 * {@link ApproximateMutualInformationAlgorithmWrapper}
	 * for approximate calculation of mutual information.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testApproximation() throws Exception {
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());
		
		int expectedNodeCount = 8;
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		
		int numEdges = net.getEdges().size();
		assertEquals(net.getEdges().toString(), 8, numEdges);
		
		// the object to test
		MutualInfoEdgeStrengthAlgorithm algorithm = new MutualInfoEdgeStrengthAlgorithm(
				// wrap a likelihood weighting approximate algorithm
				new ApproximateMutualInformationAlgorithmWrapper(
						new LikelihoodWeightingInference(net, 1000)));
		algorithm.setNetwork(net);
		
		// init algorithm
		algorithm.run();
		
		// populate the arc strength
		algorithm.propagate();
		
		// make sure the arc strength were created
		for (Edge edge : algorithm.getNetwork().getEdges()) {
			Float strength = algorithm.getStrength(edge);
			assertNotNull(edge.toString(), strength);
			assertFalse(edge.toString(), strength.isNaN());
			assertTrue(edge.toString(), strength >= 0);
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
				MutualInfoEdgeStrengthOptionPanel options = new MutualInfoEdgeStrengthOptionPanel(algorithm);
				options.setMediator(window.getController());
			
				// flush changes to option panel
				options.commitChanges();
			
				// populate the arc strength
				algorithm.propagate();
			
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
	 * @return the net
	 */
	public ProbabilisticNetwork getNet() {
		return net;
	}

	/**
	 * @param net the net to set
	 */
	public void setNet(ProbabilisticNetwork net) {
		this.net = net;
	}

	/**
	 * @return the showGUI
	 */
	public boolean isShowGUI() {
		return showGUI;
	}

	/**
	 * @param showGUI the showGUI to set
	 */
	public void setShowGUI(boolean showGUI) {
		this.showGUI = showGUI;
	}
}
