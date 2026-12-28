package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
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
import java.util.Arrays;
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
import org.junit.runner.RunWith;

import unbbayes.gui.GraphPane.SearchNodeKeyManager;
import unbbayes.io.NetIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.LearnedFromFile;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * These are some tests related to the visual rendering of BNs with
 * {@link GraphPane}, such as drawing the BN in PNG images or programmatically
 * changing the visual configuration.
 * 
 * <p>
 * Each test runs on the event dispatch thread and the window is built there and let
 * settle before the test starts (issue #64), see {@link EdtTestSupport}.
 * 
 * @author cardialfly
 */
@RunWith(EdtTestSupport.OnEdt.class)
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
	public void setUp() throws Throwable {
		// build the window on the EDT, then let the layout it starts (scroll bars that
		// redraw the canvas, componentMoved of every shape) finish before the test (#64)
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				setUpForFilterNodeFunctionality();
			}
		});
		EdtTestSupport.settle();
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Throwable {
		// close the window, so its events do not run during later tests (#64)
		EdtTestSupport.disposeAndSettle(window);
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
		// let the GUI finish updating
		EdtTestSupport.settle();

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

	/**
	 * Scrolling the canvas redraws it (the scroll bars call update()); the selection must
	 * survive that. It used to shrink to one node, so Select All, scroll, Copy copied one
	 * node (#64).
	 */
	@Test
	public void testScrollingKeepsSelection() {
		GraphPane pane = this.window.getGraphPane();
		int before = net.getNodeCount();
		pane.selectAllNodes();
		JScrollPane scrollPane = (JScrollPane) javax.swing.SwingUtilities.getAncestorOfClass(JScrollPane.class, pane);
		scrollPane.getVerticalScrollBar().setValue(scrollPane.getVerticalScrollBar().getValue() + 1);
		scrollPane.getHorizontalScrollBar().setValue(scrollPane.getHorizontalScrollBar().getValue() + 1);
		EdtTestSupport.settle();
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

	// ---------------------------------------------------------------------------------
	// Issue #9 / #10: cut and paste keep arcs and tables.
	// ---------------------------------------------------------------------------------

	/** The values of a node's table, in table order. */
	private static float[] tableValues(Node node) {
		unbbayes.prs.bn.PotentialTable table = (unbbayes.prs.bn.PotentialTable)
				((unbbayes.prs.bn.IRandomVariable) node).getProbabilityFunction();
		float[] values = new float[table.tableSize()];
		for (int i = 0; i < values.length; i++) {
			values[i] = table.getValue(i);
		}
		return values;
	}

	/** Names of a node's parents, in the order its table lists them. */
	private static List<String> tableParentNames(Node node) {
		unbbayes.prs.bn.PotentialTable table = (unbbayes.prs.bn.PotentialTable)
				((unbbayes.prs.bn.IRandomVariable) node).getProbabilityFunction();
		List<String> names = new ArrayList<String>();
		for (int i = 1; i < table.variableCount(); i++) {
			names.add(table.getVariableAt(i).getName());
		}
		return names;
	}

	private void select(GraphPane pane, String... names) {
		for (Node node : net.getNodes()) {
			pane.getNodeUShape(node).setState(unbbayes.draw.UShape.STATE_NONE, null);
		}
		for (String name : names) {
			pane.getNodeUShape(net.getNode(name)).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		}
	}

	/**
	 * Issue #9: cutting Tuberculosis and TuberculosisOrCancer and pasting them back must
	 * restore the arc between them, the arcs from parents that stayed (Asia, LungCancer),
	 * the original names (now free again) and the exact tables.
	 */
	@Test
	public void testCutPasteKeepsArcsTablesAndNames() {
		GraphPane pane = this.window.getGraphPane();
		List<String> warnings = new ArrayList<String>();
		pane.setPasteWarningHandler(w -> warnings.addAll(w));
		float[] tb = tableValues(net.getNode("Tuberculosis"));
		float[] toc = tableValues(net.getNode("TuberculosisOrCancer"));
		List<String> tocParents = tableParentNames(net.getNode("TuberculosisOrCancer"));
		int nodes = net.getNodeCount();

		select(pane, "Tuberculosis", "TuberculosisOrCancer");
		pane.cutSelection();
		assertEquals(nodes - 2, net.getNodeCount());
		pane.pasteFromClipboard();

		assertEquals(nodes, net.getNodeCount());
		Node pastedTb = net.getNode("Tuberculosis");
		Node pastedToc = net.getNode("TuberculosisOrCancer");
		assertNotNull("cut + paste keeps the name", pastedTb);
		assertNotNull("cut + paste keeps the name", pastedToc);
		assertEquals(java.util.Collections.singletonList("Asia"), tableParentNames(pastedTb));
		assertEquals(tocParents, tableParentNames(pastedToc));
		assertTrue(pastedToc.getParents().contains(pastedTb));
		org.junit.Assert.assertArrayEquals(tb, tableValues(pastedTb), 1e-6f);
		org.junit.Assert.assertArrayEquals(toc, tableValues(pastedToc), 1e-6f);
		assertTrue("nothing to warn about: " + warnings, warnings.isEmpty());
	}

	/**
	 * Issue #10, same network: a copy of Dyspnoea keeps its links to the original parents
	 * (which were not copied), so its table is copied exactly.
	 */
	@Test
	public void testCopyPasteInSameNetworkLinksOriginalParents() {
		GraphPane pane = this.window.getGraphPane();
		List<String> warnings = new ArrayList<String>();
		pane.setPasteWarningHandler(w -> warnings.addAll(w));
		Node dyspnoea = net.getNode("Dyspnoea");
		select(pane, "Dyspnoea");
		pane.copySelection();
		pane.pasteFromClipboard();

		Node copy = net.getNode("Dyspnoea_1");
		assertNotNull(copy);
		assertEquals(tableParentNames(dyspnoea), tableParentNames(copy));
		assertTrue(copy.getParents().contains(net.getNode("Bronchitis")));
		org.junit.Assert.assertArrayEquals(tableValues(dyspnoea), tableValues(copy), 1e-6f);
		assertTrue(warnings.isEmpty());
	}

	/**
	 * Issue #10, other network: the parent is not there, so the copy has no parent, its
	 * table is the original averaged over the parent's states, and the user is warned.
	 */
	@Test
	public void testPasteIntoAnotherNetworkAveragesMissingParent() throws Exception {
		GraphPane pane = this.window.getGraphPane();
		Node xray = net.getNode("Xray");
		float[] original = tableValues(xray);
		float[] weights = unbbayes.prs.bn.SelectionSnapshot.parentWeights(net.getNode("TuberculosisOrCancer"));
		select(pane, "Xray");
		pane.copySelection();

		ProbabilisticNetwork other = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/ChestClinic2.net").toURI()));
		NetworkWindow otherWindow = new NetworkWindow(other);
		List<String> warnings = new ArrayList<String>();
		otherWindow.getGraphPane().setPasteWarningHandler(w -> warnings.addAll(w));
		otherWindow.getGraphPane().pasteFromClipboard();

		Node copy = other.getNode("Xray_1"); // other has its own Xray
		assertNotNull(copy);
		// other's TuberculosisOrCancer has the same name but is a different node: not linked
		assertTrue(copy.getParents().isEmpty());
		float[] values = tableValues(copy);
		int states = xray.getStatesSize();
		assertEquals(states, values.length);
		// Xray's table: Xray varies fastest, then TuberculosisOrCancer
		float sum = 0;
		for (int x = 0; x < states; x++) {
			float expected = 0;
			for (int p = 0; p < weights.length; p++) {
				expected += weights[p] * original[p * states + x];
			}
			assertEquals(expected, values[x], 1e-6f);
			sum += values[x];
		}
		assertEquals(1f, sum, 1e-5f);
		assertEquals(warnings.toString(), 1, warnings.size());
		assertTrue(warnings.get(0).contains("TuberculosisOrCancer"));
	}

	/**
	 * The clipboard is a snapshot: deleting the copied node's parent before pasting must
	 * not break the paste (the old code copied a table of the wrong size).
	 */
	@Test
	public void testPasteAfterParentWasDeleted() {
		GraphPane pane = this.window.getGraphPane();
		List<String> warnings = new ArrayList<String>();
		pane.setPasteWarningHandler(w -> warnings.addAll(w));
		select(pane, "Xray");
		pane.copySelection();
		select(pane, "TuberculosisOrCancer");
		pane.deleteSelection();
		pane.pasteFromClipboard();

		Node copy = net.getNode("Xray_1");
		assertNotNull(copy);
		assertTrue(copy.getParents().isEmpty());
		float[] values = tableValues(copy);
		assertEquals(copy.getStatesSize(), values.length);
		float sum = 0;
		for (float value : values) {
			sum += value;
		}
		assertEquals(1f, sum, 1e-5f);
		assertEquals(1, warnings.size());
	}

	/**
	 * CORE-10: in compiled (inference) mode, cut, paste and delete must not change the
	 * network; copy still works so nodes can be pasted into a network being edited.
	 */
	@Test
	public void testCompiledModeBlocksStructuralEdits() {
		GraphPane pane = this.window.getGraphPane();
		pane.setPasteWarningHandler(null);
		select(pane, "Xray");
		pane.copySelection(); // allowed: reads only
		Object clipboard = unbbayes.util.clipboard.InternalClipboard.getInstance().getFromClipboard();
		assertTrue(clipboard instanceof unbbayes.prs.bn.SelectionSnapshot);

		int nodes = net.getNodeCount();
		this.window.setBCompiled(true);
		try {
			assertFalse(pane.isStructureEditable());
			pane.cutSelection();
			pane.deleteSelection();
			pane.pasteFromClipboard();
			assertEquals(nodes, net.getNodeCount());
			assertNotNull(net.getNode("Xray"));
		} finally {
			this.window.setBCompiled(false);
		}
		assertTrue(pane.isStructureEditable());
		pane.pasteFromClipboard();
		assertEquals(nodes + 1, net.getNodeCount());
	}

	/** CORE-26: Select All tells the controller, as mouse selection does. */
	@Test
	public void testSelectAllUpdatesController() {
		GraphPane pane = this.window.getGraphPane();
		pane.getController().unselectAll();
		pane.selectAllNodes();
		assertNotNull(pane.getController().getSelectedNode());
	}

	// ---------------------------------------------------------------------------------
	// Issue #12: undo / redo of delete, cut and paste.
	// ---------------------------------------------------------------------------------

	private String signature() {
		return unbbayes.prs.bn.NodeGroupSnapshotTest.signature(net);
	}

	/** Delete a node, undo: the network and the canvas are back; redo deletes again. */
	@Test
	public void testUndoRedoDelete() {
		GraphPane pane = this.window.getGraphPane();
		String before = signature();
		Node bronchitis = net.getNode("Bronchitis");
		select(pane, "Bronchitis");
		pane.deleteSelection();
		String after = signature();
		assertTrue(pane.canUndo());
		assertTrue(pane.getUndoManager().getUndoPresentationName().endsWith("Delete")
				|| pane.getUndoManager().getUndoPresentationName().endsWith("Excluir"));

		pane.undo();
		assertEquals(before, signature());
		assertNotNull("the node is drawn again", pane.getNodeUShape(bronchitis));
		assertTrue(pane.canRedo());

		pane.redo();
		assertEquals(after, signature());
		pane.undo();
		assertEquals(before, signature());
	}

	/** Cut two nodes, paste them; undo twice gets back the original; redo twice the result. */
	@Test
	public void testUndoRedoCutAndPaste() {
		GraphPane pane = this.window.getGraphPane();
		pane.setPasteWarningHandler(null);
		String original = signature();
		select(pane, "Tuberculosis", "TuberculosisOrCancer");
		pane.cutSelection();
		String afterCut = signature();
		pane.pasteFromClipboard();
		String afterPaste = signature();

		pane.undo(); // paste
		assertEquals(afterCut, signature());
		pane.undo(); // cut
		assertEquals(original, signature());
		assertFalse(pane.canUndo());

		pane.redo(); // cut
		assertEquals(afterCut, signature());
		pane.redo(); // paste
		assertEquals(afterPaste, signature());
	}

	/** Copy + paste in the same network (links to original parents) undoes cleanly too. */
	@Test
	public void testUndoPasteOfCopy() {
		GraphPane pane = this.window.getGraphPane();
		pane.setPasteWarningHandler(null);
		String original = signature();
		select(pane, "Dyspnoea");
		pane.copySelection();
		pane.pasteFromClipboard();
		assertNotNull(net.getNode("Dyspnoea_1"));
		pane.undo();
		assertEquals(original, signature());
		pane.redo();
		assertNotNull(net.getNode("Dyspnoea_1"));
	}

	/** No undo or redo while the network is compiled. */
	@Test
	public void testNoUndoInCompiledMode() {
		GraphPane pane = this.window.getGraphPane();
		select(pane, "Asia");
		pane.deleteSelection();
		this.window.setBCompiled(true);
		try {
			assertFalse(pane.canUndo());
			pane.undo();
			assertNull(net.getNode("Asia"));
		} finally {
			this.window.setBCompiled(false);
		}
		assertTrue(pane.canUndo());
	}

	/**
	 * If undo cannot be done (here: a node not tracked by undo now has the deleted node's
	 * name), nothing throws, the history is cleared and the network is left as it was.
	 */
	@Test
	public void testFailedUndoClearsHistory() {
		GraphPane pane = this.window.getGraphPane();
		select(pane, "Asia");
		pane.deleteSelection();
		unbbayes.prs.bn.ProbabilisticNode other = new unbbayes.prs.bn.ProbabilisticNode();
		other.setName("Asia");
		net.addNode(other); // not recorded by undo
		int nodes = net.getNodeCount();
		pane.undo();
		assertFalse(pane.canUndo());
		assertFalse(pane.canRedo());
		assertEquals(nodes, net.getNodeCount());
		assertTrue(net.getNode("Asia") == other);
	}

	/** Clicks the canvas with the "add node" tool, as a user would. */
	private static void clickToAddNode(GraphPane pane, int x, int y) {
		pane.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		try {
			pane.mouseClicked(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_CLICKED,
					0L, 0, x, y, 1, false, java.awt.event.MouseEvent.BUTTON1));
		} finally {
			pane.setAction(GraphAction.NONE);
		}
	}

	/**
	 * Draws an arc from the selected node to {@code target}, the way releasing the mouse
	 * over a node does with the arc tool.
	 */
	private static void drawArcTo(GraphPane pane, Node target) {
		unbbayes.draw.UShape shape = pane.getNodeUShape(target);
		pane.setState(unbbayes.draw.UCanvas.STATE_CONNECT_COMP);
		try {
			pane.onDrawConnectLineReleased(null, shape.getX() + shape.getWidth() / 2,
					shape.getY() + shape.getHeight() / 2);
		} finally {
			pane.setState(unbbayes.draw.UCanvas.STATE_NONE);
		}
	}

	/** Add a node with the tool, undo removes it, redo puts the same node back. */
	@Test
	public void testUndoRedoAddNode() {
		GraphPane pane = this.window.getGraphPane();
		String before = signature();
		int count = net.getNodeCount();
		clickToAddNode(pane, 900, 900);
		assertEquals(count + 1, net.getNodeCount());
		Node added = net.getNodes().get(net.getNodeCount() - 1);
		String after = signature();
		String name = pane.getUndoManager().getUndoPresentationName();
		assertTrue(name, name.endsWith("Add Node") || name.endsWith("Adicionar Nó"));

		pane.undo();
		assertEquals(before, signature());
		assertNull("the shape is gone too", pane.getNodeUShape(added));
		pane.redo();
		assertEquals(after, signature());
		assertTrue(net.getNode(added.getName()) == added);
		assertNotNull(pane.getNodeUShape(added));
	}

	/**
	 * Draw an arc, edit the child's bigger table, undo: the arc is gone and the child's
	 * table is exactly the one from before (not an average). Redo gives the network as it
	 * was right after the arc was drawn: the table edit is not recorded yet (ADR-002 slice
	 * 5), so it is not redone.
	 */
	@Test
	public void testUndoRedoAddArc() {
		GraphPane pane = this.window.getGraphPane();
		String before = signature();
		int arcs = net.getEdges().size();
		Node dyspnoea = net.getNode("Dyspnoea");
		select(pane, "Asia");
		drawArcTo(pane, dyspnoea);
		assertEquals("the arc was drawn", arcs + 1, net.getEdges().size());
		assertTrue(dyspnoea.getParents().contains(net.getNode("Asia")));
		String name = pane.getUndoManager().getUndoPresentationName();
		assertTrue(name, name.endsWith("Add Arc") || name.endsWith("Adicionar Arco"));
		String afterAdd = signature();
		unbbayes.prs.bn.PotentialTable table =
				((unbbayes.prs.bn.ProbabilisticNode) dyspnoea).getProbabilityFunction();
		table.setValue(table.tableSize() - 1, 0.123f); // not recorded: a CPT edit

		pane.undo();
		assertEquals(before, signature());
		assertEquals(arcs, net.getEdges().size());
		pane.redo();
		assertEquals(afterAdd, signature());
	}

	/** Drawing an arc that is already there changes nothing, so there is nothing to undo. */
	@Test
	public void testRedrawingAnExistingArcRecordsNothing() {
		GraphPane pane = this.window.getGraphPane();
		String before = signature();
		select(pane, "Asia");
		drawArcTo(pane, net.getNode("Tuberculosis"));
		assertEquals(before, signature());
		assertFalse(pane.canUndo());
	}

	/**
	 * Runs everything already queued on the event thread (component-moved events, etc.).
	 * The test itself runs on that thread, so this dispatches them in place
	 * ({@link EdtTestSupport#settle()}).
	 */
	private static void flushEvents() {
		EdtTestSupport.settle();
	}

	private static java.awt.event.MouseEvent mouse(Component source, int id) {
		return new java.awt.event.MouseEvent(source, id, 0L, 0, 5, 5, 1, false,
				java.awt.event.MouseEvent.BUTTON1);
	}

	/**
	 * Press on a node, move it in 20 small steps, release: one "Move" step. Undo puts the
	 * node and its shape back; redo moves them again.
	 */
	@Test
	public void testUndoRedoMoveIsOneStep() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		unbbayes.draw.UShape shape = pane.getNodeUShape(asia);
		double x0 = asia.getPosition().x, y0 = asia.getPosition().y;
		int sx = shape.getX(), sy = shape.getY();

		shape.mousePressed(mouse(shape, java.awt.event.MouseEvent.MOUSE_PRESSED));
		for (int step = 1; step <= 20; step++) {
			shape.setLocation(sx + 3 * step, sy + 2 * step);
		}
		flushEvents(); // componentMoved writes the position into the node
		shape.mouseReleased(mouse(shape, java.awt.event.MouseEvent.MOUSE_RELEASED));
		assertEquals(x0 + 60, asia.getPosition().x, 0.5);

		String name = pane.getUndoManager().getUndoPresentationName();
		assertTrue(name, name.endsWith("Move") || name.endsWith("Mover"));
		pane.undo();
		assertFalse("the whole drag was one step", pane.canUndo());
		assertEquals(x0, asia.getPosition().x, 0.5);
		assertEquals(y0, asia.getPosition().y, 0.5);
		assertEquals("the shape is drawn where the node is", (int) x0, pane.getNodeUShape(asia).getX());
		pane.redo();
		assertEquals(x0 + 60, asia.getPosition().x, 0.5);
		assertEquals(y0 + 40, asia.getPosition().y, 0.5);
	}

	/**
	 * Drags {@code shape} by (dx, dy): press, five drag events, release, as the toolkit
	 * delivers them. The component-moved events that the drag's setLocation calls queue
	 * are run only after the release, as can happen with a real mouse.
	 */
	private static void postDrag(unbbayes.draw.UShape shape, int dx, int dy) {
		int cx = shape.getWidth() / 2, cy = shape.getHeight() / 2; // inside the rounded box
		shape.mousePressed(mouseAt(shape, java.awt.event.MouseEvent.MOUSE_PRESSED, cx, cy));
		for (int step = 1; step <= 5; step++) {
			// the shape moves under the mouse, so each event is relative to where it is now
			shape.mouseDragged(mouseAt(shape, java.awt.event.MouseEvent.MOUSE_DRAGGED,
					cx + dx / 5, cy + dy / 5));
		}
		shape.mouseReleased(mouseAt(shape, java.awt.event.MouseEvent.MOUSE_RELEASED, cx, cy));
		flushEvents(); // only now: the component-moved events come after the release
	}

	private static java.awt.event.MouseEvent mouseAt(Component source, int id, int x, int y) {
		return new java.awt.event.MouseEvent(source, id, System.currentTimeMillis(),
				id == java.awt.event.MouseEvent.MOUSE_RELEASED ? 0
						: java.awt.event.InputEvent.BUTTON1_DOWN_MASK,
				x, y, 1, false, java.awt.event.MouseEvent.BUTTON1);
	}

	/**
	 * Two separate drags of the same node are two undo steps (#483): the first undo puts
	 * the node where the first drag left it, the second where it started.
	 */
	@Test
	public void testTwoDragsOfTheSameNodeAreTwoSteps() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		unbbayes.draw.UShape shape = pane.getNodeUShape(asia);
		double x0 = asia.getPosition().x;

		postDrag(shape, 30, 0);
		double x1 = asia.getPosition().x;
		assertEquals("the first drag moved the node", x0 + 30, x1, 1.5);
		postDrag(pane.getNodeUShape(asia), 40, 0);
		assertEquals("the second drag moved the node", x1 + 40, asia.getPosition().x, 1.5);

		pane.undo();
		assertEquals("one undo takes back only the second drag", x1, asia.getPosition().x, 1.5);
		assertTrue(pane.canUndo());
		pane.undo();
		assertEquals(x0, asia.getPosition().x, 1.5);
	}

	/**
	 * Resizing with the handles is one undo step even when the component events that copy
	 * the new size into the node have not run yet at the release (#482).
	 */
	@Test
	public void testResizeRecordedBeforeComponentEventsRun() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		unbbayes.draw.UShape shape = pane.getNodeUShape(asia);
		flushEvents();
		int w0 = asia.getWidth();
		pane.onGestureStarted(shape);
		shape.setSize(shape.getWidth() + 40, shape.getHeight());
		pane.onGestureEnded(shape); // no flushEvents() before: the node is copied from the shape
		assertEquals(w0 + 40, asia.getWidth());
		assertTrue(pane.canUndo());
		pane.undo();
		assertEquals(w0, asia.getWidth());
		assertEquals(w0, pane.getNodeUShape(asia).getWidth());
	}

	/**
	 * "Resize to fit text" makes every selected node wide enough for its whole name, as
	 * the node card draws it (no ellipsis, #481), and is one undo step.
	 */
	@Test
	public void testResizeToFitTextShowsWholeNamesAndUndoes() {
		GraphPane pane = this.window.getGraphPane();
		java.util.Map<Node, Integer> widths = new java.util.IdentityHashMap<Node, Integer>();
		java.util.List<String> names = new java.util.ArrayList<String>();
		for (Node node : net.getNodes()) {
			widths.put(node, node.getWidth());
			names.add(node.getName());
		}
		select(pane, names.toArray(new String[0]));
		pane.onResizeToFitText();
		flushEvents();
		for (Node node : net.getNodes()) {
			unbbayes.draw.UShape shape = pane.getNodeUShape(node);
			String label = shape.getLabel() == null || shape.getLabel().isEmpty()
					? shape.getName() : shape.getLabel();
			int textWidth = shape.getTextRect(label).width; // in the label font, as painted
			java.awt.geom.Rectangle2D.Double body = unbbayes.draw.NodeStyle.body(shape.getWidth(),
					shape.getHeight());
			int room = (int) body.width - unbbayes.draw.NodeStyle.LABEL_INSET_LEFT
					- unbbayes.draw.NodeStyle.LABEL_INSET_RIGHT;
			assertTrue(node.getName() + " is drawn whole: " + textWidth + " <= " + room,
					textWidth <= room);
		}
		assertTrue(pane.canUndo());
		pane.undo();
		assertFalse("one step for all nodes", pane.canUndo());
		for (Node node : net.getNodes()) {
			assertEquals(node.getName(), (int) widths.get(node), node.getWidth());
		}
	}

	/** Applying a table function (here: uniform) to a node's table is one undo step (#484). */
	@Test
	public void testTableFunctionIsUndoable() throws Exception {
		GraphPane pane = this.window.getGraphPane();
		Node dyspnoea = net.getNode("Dyspnoea");
		unbbayes.prs.bn.ProbabilisticTable table = (unbbayes.prs.bn.ProbabilisticTable)
				((unbbayes.prs.bn.ProbabilisticNode) dyspnoea).getProbabilityFunction();
		float before = table.getValue(0);
		float uniform = 1f / table.getVariableAt(0).getStatesSize();
		assertTrue("the table is not uniform yet", Math.abs(before - uniform) > 1e-3);
		this.window.getController().createTable(dyspnoea);
		PNEditionPane edition = this.window.getNetWindowEdition();
		java.awt.Container cpt = edition.getCPTPane();
		javax.swing.JComboBox combo = find(cpt, javax.swing.JComboBox.class);
		for (int i = 0; i < combo.getItemCount(); i++) {
			if (combo.getItemAt(i) instanceof unbbayes.prs.bn.cpt.impl.UniformTableFunction) {
				combo.setSelectedIndex(i);
			}
		}
		assertTrue(combo.getSelectedItem() instanceof unbbayes.prs.bn.cpt.impl.UniformTableFunction);
		// the Apply button sits next to the combo box (the combo has an arrow button of its own)
		java.awt.Container functions = combo.getParent();
		javax.swing.JButton apply = null;
		for (Component c : functions.getComponents()) {
			if (c instanceof javax.swing.JButton) {
				apply = (javax.swing.JButton) c;
			}
		}
		assertNotNull(apply);
		apply.doClick();
		assertEquals("uniform over the states", uniform, table.getValue(0), 1e-6);
		assertTrue(pane.canUndo());
		pane.undo();
		assertEquals(before, table.getValue(0), 1e-6);
		pane.redo();
		assertEquals(uniform, table.getValue(0), 1e-6);
	}

	/** The first component of {@code type} under {@code root}, depth first. */
	private static <T> T find(java.awt.Container root, Class<T> type) {
		for (Component c : root.getComponents()) {
			if (type.isInstance(c)) {
				return type.cast(c);
			}
			if (c instanceof java.awt.Container) {
				T found = find((java.awt.Container) c, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Pressing and releasing on a node without moving it records nothing. */
	@Test
	public void testClickWithoutMovingRecordsNothing() {
		GraphPane pane = this.window.getGraphPane();
		unbbayes.draw.UShape shape = pane.getNodeUShape(net.getNode("Asia"));
		shape.mousePressed(mouse(shape, java.awt.event.MouseEvent.MOUSE_PRESSED));
		flushEvents();
		shape.mouseReleased(mouse(shape, java.awt.event.MouseEvent.MOUSE_RELEASED));
		assertFalse(pane.canUndo());
	}

	/** A gesture that changes a node's size is named "Resize" and undone in one step. */
	@Test
	public void testUndoResize() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		unbbayes.draw.UShape shape = pane.getNodeUShape(asia);
		int w0 = asia.getWidth();
		pane.onGestureStarted(shape);
		shape.setSize(shape.getWidth() + 40, shape.getHeight());
		flushEvents(); // componentResized writes the size into the node
		pane.onGestureEnded(shape);
		assertEquals(w0 + 40, asia.getWidth());
		String name = pane.getUndoManager().getUndoPresentationName();
		assertTrue(name, name.endsWith("Resize") || name.endsWith("Redimensionar"));
		pane.undo();
		assertEquals(w0, asia.getWidth());
	}

	/** No move is recorded in compiled mode. */
	@Test
	public void testNoMoveRecordedWhenCompiled() {
		GraphPane pane = this.window.getGraphPane();
		unbbayes.draw.UShape shape = pane.getNodeUShape(net.getNode("Asia"));
		this.window.setBCompiled(true);
		try {
			pane.onGestureStarted(shape);
			shape.setLocation(shape.getX() + 30, shape.getY());
			flushEvents();
			pane.onGestureEnded(shape);
		} finally {
			this.window.setBCompiled(false);
		}
		assertFalse(pane.canUndo());
	}

	// ---------------------------------------------------------------------------------
	// Issue #95: reading the selection does not change the controller's selection; the
	// controller is told where the selection actually changes.
	// ---------------------------------------------------------------------------------

	/**
	 * Highlights the shapes of {@code nodes} without telling the controller, so a test can
	 * see whether a later read of the selection tells it.
	 */
	private static void highlightOnly(GraphPane pane, Node... nodes) {
		pane.setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
		for (Node node : nodes) {
			pane.getNodeUShape(node).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
		}
	}

	/**
	 * getSelectedGroup() and hasSelectedNodes() only read: the controller keeps its node, and
	 * a redraw (which re-selects the controller's node) still shows that node (#95).
	 */
	@Test
	public void testGetSelectedGroupDoesNotChangeControllerSelection() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		pane.getController().selectNode(asia);
		highlightOnly(pane, net.getNode("Smoker"), net.getNode("LungCancer"));

		assertEquals(2, pane.getSelectedGroup().size());
		assertEquals("reading twice gives the same answer", 2, pane.getSelectedGroup().size());
		assertTrue(pane.hasSelectedNodes());
		assertTrue("reading must not change the controller's selection",
				asia == pane.getController().getSelectedNode());

		pane.update();
		assertEquals(Collections.singletonList(asia), pane.getSelectedGroup());
	}

	/** Copy reads the selection; it must not change the controller's selection either (#95). */
	@Test
	public void testCopyDoesNotChangeControllerSelection() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		pane.getController().selectNode(asia);
		highlightOnly(pane, net.getNode("Smoker"));
		pane.copySelection();
		assertTrue(asia == pane.getController().getSelectedNode());
	}

	/** A rubber-band selection tells the controller when the mouse is released (#95). */
	@Test
	public void testRubberBandSelectionUpdatesController() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		pane.getController().unselectAll();
		Rectangle band = pane.getNodeUShape(asia).getBounds();
		band.grow(5, 5);
		pane.mousePressed(band.x, band.y);
		pane.mouseDragged(band.x + band.width, band.y + band.height);
		pane.selectRect.setBounds(band); // normally computed when the band is painted
		pane.mouseReleased(band.x + band.width, band.y + band.height);

		// controller first: reading the group used to tell it (#95)
		assertTrue(asia == pane.getController().getSelectedNode());
		assertEquals(Collections.singletonList(asia), pane.getSelectedGroup());
	}

	/** Selecting a node from code (evidence tree, search, duplicate) tells the controller (#95). */
	@Test
	public void testSelectNodeUpdatesController() {
		GraphPane pane = this.window.getGraphPane();
		pane.getController().unselectAll();
		Node cancer = net.getNode("LungCancer");
		pane.selectNode(cancer);
		assertTrue(cancer == pane.getController().getSelectedNode());
	}

	/** A node added with the "add node" tool is selected, and the controller is told (#95). */
	@Test
	public void testAddedNodeUpdatesController() {
		GraphPane pane = this.window.getGraphPane();
		pane.getController().selectNode(net.getNode("Asia"));
		List<Node> before = new ArrayList<Node>(net.getNodes());
		pane.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		pane.mouseClicked(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_CLICKED,
				0L, java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 600, 600, 1, false,
				java.awt.event.MouseEvent.BUTTON1));
		pane.setAction(GraphAction.NONE);

		List<Node> added = new ArrayList<Node>(net.getNodes());
		added.removeAll(before);
		assertEquals(1, added.size());
		assertTrue(added.get(0) == pane.getController().getSelectedNode());
	}

	/**
	 * Deleting or cutting the selection clears the controller's selection, so it does not
	 * keep a node that is no longer in the network; undo leaves nothing selected (#95).
	 */
	@Test
	public void testDeleteAndCutClearControllerSelection() {
		GraphPane pane = this.window.getGraphPane();
		Node asia = net.getNode("Asia");
		highlightOnly(pane, asia);
		pane.onSelectionChanged();
		assertTrue(asia == pane.getController().getSelectedNode());

		pane.deleteSelection();
		assertFalse(net.getNodes().contains(asia));
		assertNull(pane.getController().getSelectedNode());

		pane.undo();
		assertNull(pane.getController().getSelectedNode());
		assertTrue(pane.getSelectedGroup().isEmpty());

		Node smoker = net.getNode("Smoker");
		highlightOnly(pane, smoker);
		pane.onSelectionChanged();
		pane.cutSelection();
		assertFalse(net.getNodes().contains(smoker));
		assertNull(pane.getController().getSelectedNode());
	}

	/** Issue #3408: pasted nodes bring the note that their network was learned from a file, and undo takes it away again. */
	@Test
	public void testPasteBringsTheNoteOfALearnedNetwork() throws Exception {
		LearnedFromFile.add(net, Arrays.asList("Xray", "Asia"));
		String theirs = LearnedFromFile.textOf(net);
		for (String copied : new String[] { theirs, "damaged" }) {
			LearnedFromFile.setText(net, copied);
			for (String[] columns : new String[][] { null, { "Age" } }) {
				ProbabilisticNetwork other = new ProbabilisticNetwork("other");
				if (columns != null) {
					LearnedFromFile.add(other, Arrays.asList(columns));
				}
				String before = LearnedFromFile.textOf(other);
				NetworkWindow otherWindow = new NetworkWindow(other);
				GraphPane pane = otherWindow.getGraphPane();
				pane.setPasteWarningHandler(null);
				select(this.window.getGraphPane(), "Xray");
				this.window.getGraphPane().copySelection();
				pane.pasteFromClipboard();
				String after = LearnedFromFile.textOf(other);
				if (copied == theirs) {
					assertEquals(columns == null ? Arrays.asList("Xray", "Asia") : Arrays.asList("Age", "Xray", "Asia"),
							LearnedFromFile.of(other).getColumns());
				} else {
					assertEquals("damaged", after);
				}
				pane.undo(); // one step
				assertEquals(0, other.getNodeCount());
				assertEquals(before, LearnedFromFile.textOf(other));
				pane.redo();
				assertEquals(1, other.getNodeCount());
				assertEquals(after, LearnedFromFile.textOf(other));
				otherWindow.dispose();
			}
		}
		// in its own network the note stays the same
		LearnedFromFile.setText(net, theirs);
		select(this.window.getGraphPane(), "Xray");
		this.window.getGraphPane().copySelection();
		this.window.getGraphPane().setPasteWarningHandler(null);
		this.window.getGraphPane().pasteFromClipboard();
		assertEquals(theirs, LearnedFromFile.textOf(net));
	}
}
