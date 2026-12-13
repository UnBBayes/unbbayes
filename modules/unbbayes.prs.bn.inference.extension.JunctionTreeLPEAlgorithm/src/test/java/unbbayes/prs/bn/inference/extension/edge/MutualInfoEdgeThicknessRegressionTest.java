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
import java.util.Optional;
import java.util.stream.Stream;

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

import unbbayes.draw.UShapeLine;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.option.extension.edge.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.io.GZIPNetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.Debug;

/**
 * This is a regression test to verify that the thickness of arcs in the
 * {@link MutualInfoEdgeStrengthAlgorithm} don't get too thick.
 * 
 * @author cardialfly
 */
public class MutualInfoEdgeThicknessRegressionTest {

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

	@Test
	public void test() throws Exception {

		// load a different BN from file
		File input = new File(getClass().getResource("/mutualInfoArcThicknessTest.net.gz").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		ProbabilisticNetwork net = (ProbabilisticNetwork) new GZIPNetIO().load(input);

		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		int expectedNodeCount = 99;
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());

		int numEdges = net.getEdges().size();
		assertEquals(net.getEdges().toString(), 113, numEdges);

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
		if (tempFile.canWrite()) {
			// build, switch and paint the window on the event thread, where Swing rebuilds its panes (#1603)
			OnEdt.run(() -> {

				// generate window with canvas to draw the BN
				NetworkWindow window = new NetworkWindow(net);
				window.setPreferredSize(new Dimension(1920,1080));
				window.pack();
			
				// tell the controller that this is the algorithm we chose
				window.getController().setInferenceAlgorithm(algorithm);

				// set up GUI of algorithm
				MutualInfoEdgeStrengthOptionPanel options = new MutualInfoEdgeStrengthOptionPanel(algorithm);
				options.setMediator(window.getController());

				// flush changes to option panel
				options.commitChanges();

				// switch to compilation pane
				// to access viewport of compiled BN
				window.changeToPNCompilationPane();
				window.setPreferredSize(new Dimension(1920,1080));
				window.pack();
			
				// populate the arc strength
				algorithm.propagate();
			
				// check for arc thickness
				Optional<Float> maxWidth = Stream.of(window.getGraphPane().getComponents())
						.filter(comp -> (comp instanceof UShapeLine)).map(comp -> (UShapeLine) comp)
						.map(line -> line.getStroke().getLineWidth()).reduce((width1, width2) -> Math.max(width1, width2));
				assertTrue(maxWidth.isPresent());
				assertTrue(maxWidth.toString(),
						maxWidth.get() <= MutualInfoEdgeStrengthOptionPanel.GuiEdgeListener.DEFAULT_MAX_WIDTH);
				assertTrue(
						maxWidth.toString(), maxWidth.get() >= MutualInfoEdgeStrengthOptionPanel.GuiEdgeListener.DEFAULT_MIN_WIDTH);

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
	//			window.changeToPNEditionPane();
			});
		}

		// remove automatic arcs
		// on the event thread: with a window attached, the restore resizes its shapes (GraphPane.resizeAllToFitText, #1603)
		OnEdt.run(() -> algorithm.restoreNetBackup(true));

		// arcs should be equal to the ones before we ran the algorithm
		assertEquals(net.getEdges().toString(), numEdges, net.getEdges().size());

		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {

			// reuse GUI methods instead
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image", true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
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
