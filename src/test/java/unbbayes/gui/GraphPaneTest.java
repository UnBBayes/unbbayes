package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.ImageIcon;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.gui.GraphPane.SearchNodeKeyManager;
import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * These are some tests related to the visual rendering of BNs with
 * {@link GraphPane}, such as drawing the BN in PNG images or programmatically
 * changing the visual configuration.
 * 
 * @author cardialfly
 */
public class GraphPaneTest {
	
	private NetworkWindow window;
	private SearchNodeKeyManager searchNodeKeyManager;
	private ProbabilisticNetwork net;
	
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
		setUpForFilterNodeFunctionality();
	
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
	
	/**
	 * This method tests filter node functionality by selecting all the nodes
	 * expected value of newly added edge is zero as all nodes are selected so no new edges are added
	 * @throws Exception
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	@Test
	public void testFilterNode_FilterAllNodes() throws Exception {
		this.window.getGraphPane().getNodeTable().setRowSelectionInterval(0, 7);
		List<Component> addedComponents = new ArrayList<>();
		searchNodeKeyManager.keyAndMouseEventsForFilterNodes(this.window.getGraphPane().getNodeTable(), addedComponents);
		assertEquals(0, addedComponents.size());
		checkFilteredImage();
	}
	
	/**
	 * This Method tests filter node functionality by selecting two disconnected nodes
	 * @throws Exception
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	@Test
	public void testFilterNode_FilterDisconnected2Nodes() throws Exception {
		this.window.getGraphPane().getNodeTable().setRowSelectionInterval(0, 1);
		List<Component> addedComponents = new ArrayList<>();
		searchNodeKeyManager.keyAndMouseEventsForFilterNodes(this.window.getGraphPane().getNodeTable(), addedComponents);
		assertEquals(0, addedComponents.size());
		checkFilteredImage();
	}
	
	/**
	 * This Method tests filter node functionality by selecting 2 directly connected nodes and one disconnected node
	 * @throws Exception
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	@Test
	public void testFilterNode_Filter2DirectlyConnectedNode_1DisconnectedNode() throws Exception {
		this.window.getGraphPane().getNodeTable().setRowSelectionInterval(0, 2);
		List<Component> addedComponents = new ArrayList<>();
		searchNodeKeyManager.keyAndMouseEventsForFilterNodes(this.window.getGraphPane().getNodeTable(), addedComponents);
		assertEquals(0, addedComponents.size());
		checkFilteredImage();
	}
	
	/**
	 * This Method tests filter node functionality in generic case
	 * @throws Exception
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	@Test
	public void testFilterNode_FilterNodes() throws Exception {
		this.window.getGraphPane().getNodeTable().setRowSelectionInterval(0, 5);
		List<Component> addedComponents = new ArrayList<>();
		searchNodeKeyManager.keyAndMouseEventsForFilterNodes(this.window.getGraphPane().getNodeTable(), addedComponents);
		assertEquals(4, addedComponents.size());
		checkFilteredImage();
	}
	
	/**
	 * This method helps to setup network and window for filter node functionality
	 * @throws Exception
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	private void setUpForFilterNodeFunctionality() throws Exception {
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		assertTrue(input.exists());
		assertTrue(input.isFile());
		this.net = (ProbabilisticNetwork) new NetIO().load(input);
		assertNotNull(net);
		assertEquals(net.getNodes().size(), net.getNodeCount());

		int expectedNodeCount = 8;
		assertEquals(net.getEdges().toString(), expectedNodeCount, net.getNodeCount());
		int numEdges = net.getEdges().size();
		assertEquals(net.getEdges().toString(), 8, numEdges);
		this.window = new NetworkWindow(net);
		this.window.getGraphPane().update();
		
		this.searchNodeKeyManager = this.window.getGraphPane().new SearchNodeKeyManager();
		
		List<Node> nodes = net.getNodes();
		String[] columnNames = {"nodeName","labelLabel","descriptionLabel"};
		if (nodes != null) {
			String[][] data = new String[nodes.size()][3];
			for (int nodeIndex = 0; nodeIndex < data.length; nodeIndex++) {
				data[nodeIndex][0] = nodes.get(nodeIndex).getName();
				data[nodeIndex][1] = nodes.get(nodeIndex).getLabel();
				data[nodeIndex][2] = nodes.get(nodeIndex).getDescription();
			}
		
			DefaultTableModel model = new DefaultTableModel(data, columnNames) {
				private static final long serialVersionUID = 1L;

				@Override
				public boolean isCellEditable(int row, int column) {
					return false;
				}
			};
			this.window.getGraphPane().setNodeTable(new JTable(model));
		}
	}
	
	/**
	 * This method generates the filtered node image in the eclipse environment
	 * @throws IOException
	 * @author Nikita Patil (npatil4@c4i.gmu.edu)
	 */
	private void checkFilteredImage() throws IOException {
		Rectangle canvasSize = window.getController().calculateNetRectangle();
		BufferedImage bufferedImage = new BufferedImage(canvasSize.width,
				canvasSize.height, BufferedImage.TYPE_INT_ARGB);
		Graphics2D graphic = bufferedImage.createGraphics();
		window.getGraphPane().getGraphViewport().paint(graphic);
		graphic.dispose();

		// save image to temporary file
		File tempFile = File.createTempFile(this.net.toString(), ".png");
		tempFile.deleteOnExit();
		ImageIO.write(bufferedImage, "png", tempFile);
		assertTrue(tempFile.exists());
		assertTrue(tempFile.isFile());

		// show popup if environment variable is set
		if (Boolean.parseBoolean(System.getenv("eclipse_IDE"))) {
			JDialog frame = new JDialog(JOptionPane.getRootFrame(), "Filtered Node image",
					true);
			ImageIcon image = new ImageIcon(tempFile.toURI().toURL());
			frame.getContentPane().add(new JScrollPane(new JLabel(image)));
			frame.setPreferredSize(new Dimension(800, 600));
			frame.pack();
			frame.setVisible(true);
		}

		tempFile.delete();
		assertFalse(tempFile.exists());
	}

	/**
	 * Copy and paste on the canvas must use the platform's menu shortcut key
	 * (⌘ on macOS, Ctrl elsewhere): issue #4. Copies one node and pastes it.
	 */
	@Test
	public void testCopyPasteWithMenuShortcutKey() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		Node original = net.getNodes().get(0);
		pane.getNodeUShape(original).setState(unbbayes.draw.UShape.STATE_SELECTED, null);

		GraphPane.CopyPasteKeyManager keys = pane.new CopyPasteKeyManager();
		int mask = unbbayes.gui.util.Shortcuts.menuMask();
		keys.keyPressed(new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L, mask,
				java.awt.event.KeyEvent.VK_C, java.awt.event.KeyEvent.CHAR_UNDEFINED));
		keys.keyPressed(new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L, mask,
				java.awt.event.KeyEvent.VK_V, java.awt.event.KeyEvent.CHAR_UNDEFINED));

		assertEquals("one node should have been pasted", before + 1, net.getNodeCount());
	}

	/** Without the menu shortcut key, C and V are plain typing and must not paste. */
	@Test
	public void testPlainKeysDoNotPaste() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);

		GraphPane.CopyPasteKeyManager keys = pane.new CopyPasteKeyManager();
		keys.keyPressed(new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L, 0,
				java.awt.event.KeyEvent.VK_C, 'c'));
		keys.keyPressed(new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L, 0,
				java.awt.event.KeyEvent.VK_V, 'v'));

		assertEquals(before, net.getNodeCount());
	}

	/** selectAllNodes selects every node; copy + paste then duplicates all of them. */
	@Test
	public void testSelectAllCopyPasteDuplicatesEveryNode() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		pane.selectAllNodes();
		assertEquals(before, pane.getSelectedGroup().size());
		pane.copySelection();
		pane.pasteFromClipboard();
		assertEquals(2 * before, net.getNodeCount());
	}

	/** Cut removes the selected node; paste brings back a copy. */
	@Test
	public void testCutThenPaste() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		assertTrue(pane.hasSelectedNodes());
		pane.cutSelection();
		assertEquals(before - 1, net.getNodeCount());
		pane.pasteFromClipboard();
		assertEquals(before, net.getNodeCount());
	}

	/** Edit commands with nothing selected are harmless no-ops. */
	@Test
	public void testEditCommandsWithoutSelectionDoNothing() {
		GraphPane pane = this.window.getGraphPane();
		unbbayes.util.clipboard.InternalClipboard.getInstance().putToClipboard(null);
		int before = net.getNodeCount();
		assertFalse(pane.hasSelectedNodes());
		pane.copySelection();
		pane.cutSelection();
		pane.deleteSelection();
		pane.pasteFromClipboard();
		assertEquals(before, net.getNodeCount());
	}

	/** deleteSelection removes only the selected node. */
	@Test
	public void testDeleteSelection() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		pane.getNodeUShape(net.getNodes().get(0)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		pane.deleteSelection();
		assertEquals(before - 1, net.getNodeCount());
	}

	/** The canvas key listener consumes ⌘V/Ctrl+V so the Edit menu does not paste again. */
	@Test
	public void testShortcutIsConsumedByCanvas() {
		GraphPane pane = this.window.getGraphPane();
		java.awt.event.KeyEvent paste = new java.awt.event.KeyEvent(pane, java.awt.event.KeyEvent.KEY_PRESSED, 0L,
				unbbayes.gui.util.Shortcuts.menuMask(), java.awt.event.KeyEvent.VK_V, java.awt.event.KeyEvent.CHAR_UNDEFINED);
		pane.new CopyPasteKeyManager().keyPressed(paste);
		assertTrue(paste.isConsumed());
	}
}
