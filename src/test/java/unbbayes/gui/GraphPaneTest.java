package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collections;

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

import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Network;
import unbbayes.prs.Node;

/**
 * These are some tests related to the visual rendering of BNs with
 * {@link GraphPane}, such as drawing the BN in PNG images or programmatically
 * changing the visual configuration.
 * 
 * @author cardialfly
 */
public class GraphPaneTest {

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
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
	 * This is a test related to {@link GraphPane#getLabelUpdaterChain()} and
	 * {@link GraphPane#setLabelUpdaterChain(java.util.List)}
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws LoadException
	 */
	@Test
	public void testLabelUpdaterChain() throws Exception {

		// load a BN
		Network net = (Network) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		assertNotNull(net);

		// init module to print the net image
		NetworkWindow window = new NetworkWindow(net);

		// force the GUI to show descriptions as labels of nodes in the canvas
		window.getGraphPane().setLabelUpdaterChain(Collections
				.singletonList(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION));
		// force update of GUI (required to update the labels)
		window.getGraphPane().update();

		// basic assertions
		assertEquals(1, window.getGraphPane().getLabelUpdaterChain().size());
		assertEquals(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION,
				window.getGraphPane().getLabelUpdaterChain().get(0));
		for (Node node : net.getNodes()) {
			assertEquals(node.getDescription(),
					window.getGraphPane().getNodeUShape(node).getLabel());
			assertEquals(node.getDescription(), node.getLabel());
		}

		// show popup if environment variable is set
		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {
			// pack to an actual frame/dialog
			final JDialog frame = new JDialog(JOptionPane.getRootFrame(),
					"This is a popup", true);
			frame.getContentPane().add(window);
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();

			// resize nodes to fit to size of description
			window.getGraphPane().resizeAllToFitText();

			// show frame
			frame.setVisible(true);
		}

	}

	/**
	 * This is the same of {@link #testLabelUpdaterChain()}, but a PNG image of
	 * the BN with label = description will be created.
	 * 
	 * @throws URISyntaxException
	 * @throws IOException
	 * @throws LoadException
	 */
	@Test
	public void testLabelUpdaterChainPNGImage() throws Exception {

		// load a BN
		Network net = (Network) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		assertNotNull(net);

		// init module to print the net image
		NetworkWindow window = new NetworkWindow(net);

		// force the GUI to show descriptions as labels of nodes in the canvas
		window.getGraphPane().setLabelUpdaterChain(Collections
				.singletonList(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION));
		// force update of GUI (required to update the labels)
		window.getGraphPane().update();

		// basic assertions
		assertEquals(1, window.getGraphPane().getLabelUpdaterChain().size());
		assertEquals(GraphPane.UPDATE_LABEL_WITH_DESCRIPTION,
				window.getGraphPane().getLabelUpdaterChain().get(0));
		for (Node node : net.getNodes()) {
			assertEquals(node.getDescription(),
					window.getGraphPane().getNodeUShape(node).getLabel());
			assertEquals(node.getDescription(), node.getLabel());
		}

		// resize nodes to fit to size of description
		// before generating PNG image
		window.getGraphPane().resizeAllToFitText();
		// keep time for the GUI to finish updating
		Thread.sleep(100);

		// print BN to image
		Rectangle canvasSize = window.getController().calculateNetRectangle();
		BufferedImage bufferedImage = new BufferedImage(canvasSize.width,
				canvasSize.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphic = bufferedImage.createGraphics();
		window.getGraphPane().getGraphViewport().paint(graphic);
		graphic.dispose();

		// save image to temporary file
		File tempFile = File.createTempFile(net.toString(), ".png");
		tempFile.deleteOnExit();
		ImageIO.write(bufferedImage, "png", tempFile);
		assertTrue(tempFile.exists());
		assertTrue(tempFile.isFile());

		// show popup if environment variable is set
		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {
			// pack to an actual frame/dialog
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "PNG image",
					true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);
		}

		// make sure the temporary file is not locked
		tempFile.delete();
		assertFalse(tempFile.exists());
	}

}
