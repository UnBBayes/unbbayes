package unbbayes.gui;

import unbbayes.prs.bn.ProbabilisticNode;
import java.util.Collections;
import static org.junit.Assert.assertNotNull;
import java.util.ResourceBundle;
import java.text.MessageFormat;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.KeyEvent;
import java.io.File;

import javax.swing.JLabel;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.draw.UShape;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/** The panel of the selected node in the window of Core 5.0 (#2986). */
public class NodePanelTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private String style;
	private UnBBayesFrame frame;
	private NetworkWindow window;
	private ProbabilisticNetwork net;

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		style = System.setProperty(WindowStyle.PROPERTY, "new");
		EdtTestSupport.runOnEdt(() -> {
			frame = new unbbayes.controller.MainController().getScreen();
			net = (ProbabilisticNetwork) new NetIO().load(new File(getClass().getResource("/testCases/asia.net").toURI()));
			window = new NetworkWindow(net);
			frame.addWindow(window);
			frame.setSize(1300, 800);
			frame.setVisible(true);
			window.setVisible(true);
			frame.validate();
		});
		settle();
	}

	@After
	public void close() throws Throwable {
		if (frame != null) {
			EdtTestSupport.runOnEdt(() -> frame.dispose());
		}
		if (style == null) {
			System.clearProperty(WindowStyle.PROPERTY);
		} else {
			System.setProperty(WindowStyle.PROPERTY, style);
		}
	}

	@Test
	public void thePanelSaysWhatTheSelectedNodeIsOrElseTheNetwork() throws Throwable {
		Node node = net.getNodes().get(net.getNodes().size() - 1);
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("open from the start", columns().isPanelOpen());
			assertEquals("Network", columns().getNodePanel().getTitle());
			assertEquals("8 nodes \u00b7 8 arcs", ((JLabel) find(columns().getNodePanel(), "networkSize")).getText());
		});
		select(node);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("Chance node", columns().getNodePanel().getTitle());
			assertEquals(node.getDescription(), field("nodeName").getText());
			assertEquals(node.getName(), field("nodeShortName").getText());
		});
		select();
		EdtTestSupport.runOnEdt(() -> assertEquals("Network", columns().getNodePanel().getTitle()));
	}

	/** The row stays above the canvas for a network with a node the panel doesn't edit, such as a learned one (#5054). */
	@Test
	public void theRowTakesNoTypingWithoutOneNodeAndKeepsWhatWasTypedForItsNode() throws Throwable {
		Node first = net.getNodes().get(0), second = net.getNodes().get(1);
		JTextField description = typingInTheRow(first);
		EdtTestSupport.runOnEdt(() -> description.setText("Typed and not confirmed"));
		select(second);
		assertEquals("Typed and not confirmed", first.getDescription());
		assertEquals("what was clicked stays selected", Collections.singletonList(second), window.getGraphPane().getSelectedGroup());
		EdtTestSupport.runOnEdt(() -> assertEquals(second.getDescription(), description.getText()));
		EdtTestSupport.runOnEdt(() -> description.setText("Left for the empty canvas"));
		select();
		assertEquals("Left for the empty canvas", second.getDescription());
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("", description.getText());
			assertFalse(description.isEnabled());
			assertFalse(window.getNetWindowEdition().getTxtName().isEnabled());
		});
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().selectAllNodes();
			window.getGraphPane().onSelectionChanged();
		});
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("", window.getNetWindowEdition().getTxtName().getText());
			assertFalse(window.getNetWindowEdition().getTxtName().isEnabled());
		});
		select(first);
		JTextField name = window.getNetWindowEdition().getTxtName();
		takeKeyboard(name);
		EdtTestSupport.runOnEdt(() -> {
			name.setText("Renamed");
			window.applyTypedText(); // applied while the node stays selected
		});
		settle();
		EdtTestSupport.runOnEdt(() -> assertTrue("the panel shows the new name", showsText(window, "Renamed", name)));
	}

	/** Text confirmed with Enter is one step that Undo takes back, and Undo and Save take what is not confirmed yet (#5054). */
	@Test
	public void undoTakesBackWhatTheRowAppliedAndCountsWhatIsStillTyped() throws Throwable {
		Node node = net.getNodes().get(0);
		String before = node.getDescription();
		JTextField description = typingInTheRow(node);
		EdtTestSupport.runOnEdt(() -> {
			description.setText("Confirmed");
			description.dispatchEvent(new KeyEvent(description, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, KeyEvent.CHAR_UNDEFINED));
		});
		settle();
		assertEquals("Confirmed", node.getDescription());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(before, node.getDescription());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().redo());
		settle();
		assertEquals("Confirmed", node.getDescription());
		select(node); // the undone and redone canvas
		takeKeyboard(description);
		EdtTestSupport.runOnEdt(() -> {
			description.setText("Not confirmed");
			window.applyTypedText(); // what Undo, Redo and Save call first
		});
		assertEquals("Not confirmed", node.getDescription());
	}

	/** A name that another node has is refused with a message, whether the field was left or Save asked for it (#5054). */
	@Test
	public void aTakenNameTypedInTheRowChangesNothingAndIsSaid() throws Throwable {
		Node node = net.getNodes().get(0);
		String name = node.getName(), taken = net.getNodes().get(1).getName();
		typingInTheRow(node);
		JTextField field = window.getNetWindowEdition().getTxtName();
		takeKeyboard(field);
		EdtTestSupport.runOnEdt(() -> {
			field.setText(taken);
			window.applyTypedText();
			assertEquals("the node's name is back", name, field.getText());
		});
		assertEquals(name, node.getName());
		closeMessage();
	}

	/** @return whether a text field inside, other than the one given, holds the text */
	private static boolean showsText(java.awt.Container in, String text, JTextField besides) {
		for (java.awt.Component each : in.getComponents()) {
			if (each != besides && each instanceof javax.swing.text.JTextComponent && each.isVisible()
					&& text.equals(((javax.swing.text.JTextComponent) each).getText())) {
				return true;
			}
			if (each instanceof java.awt.Container && showsText((java.awt.Container) each, text, besides)) {
				return true;
			}
		}
		return false;
	}

	/** Waits for the message and closes it. */
	private void closeMessage() throws Throwable {
		long deadline = System.currentTimeMillis() + 10000;
		boolean[] closed = new boolean[1];
		while (!closed[0]) {
			assertTrue("a message says why", System.currentTimeMillis() < deadline);
			Thread.sleep(10);
			EdtTestSupport.runOnEdt(() -> {
				for (java.awt.Window each : java.awt.Window.getWindows()) {
					if (each instanceof javax.swing.JDialog && each.isShowing()) {
						each.dispose();
						closed[0] = true;
					}
				}
			});
		}
	}

	/** Shows the row, with a node the panel doesn't edit in the network, and puts the keyboard in its description. */
	private JTextField typingInTheRow(Node node) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			Node learned = new ProbabilisticNode() {
				private static final long serialVersionUID = 1L;
			};
			learned.setName("Learned");
			net.addNode(learned);
		});
		select(node);
		select(node);
		JTextField description = window.getNetWindowEdition().getTxtDescription();
		takeKeyboard(description);
		return description;
	}

	private void takeKeyboard(JTextField description) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			assertTrue("the row shows", description.isShowing());
			description.requestFocusInWindow();
		});
		long deadline = System.currentTimeMillis() + 10000;
		while (!description.isFocusOwner()) {
			assertTrue("the field takes the keyboard", System.currentTimeMillis() < deadline);
			Thread.sleep(10);
		}
	}

	@Test
	public void theNameAndTheShortNameAreChangedHereEachAsOneStep() throws Throwable {
		Node node = net.getNodes().get(0);
		String full = node.getDescription(), name = node.getName();
		select(node);
		type("nodeName", "Went to Asia last year?");
		assertEquals("Went to Asia last year?", node.getDescription());
		assertEquals("the short name stays", name, node.getName());
		type("nodeShortName", "Travel");
		assertEquals("Travel", node.getName());
		EdtTestSupport.runOnEdt(() -> assertTrue("the fields above the canvas follow",
				window.getNetWindowEdition().getTxtName().getText().equals("Travel")));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(name, node.getName());
		EdtTestSupport.runOnEdt(() -> assertEquals(name, field("nodeShortName").getText()));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(full, node.getDescription());
		assertFalse(window.getGraphPane().canUndo());
	}

	@Test
	public void aShortNameThatCannotBeSaysWhyAndChangesNothing() throws Throwable {
		Node node = net.getNodes().get(0);
		String name = node.getName();
		select(node);
		for (String wrong : new String[] {net.getNodes().get(1).getName(), "two words", ""}) {
			type("nodeShortName", wrong);
			assertEquals(name, node.getName());
			EdtTestSupport.runOnEdt(() -> assertTrue(wrong, find(columns().getNodePanel(), "nodeShortNameError").isVisible()));
		}
		assertFalse(window.getGraphPane().canUndo());
		EdtTestSupport.runOnEdt(() -> {
			JTextField text = field("nodeShortName");
			text.getActionMap().get(text.getInputMap().get(javax.swing.KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)))
					.actionPerformed(null);
			assertEquals(name, text.getText());
			assertNull(find(columns().getNodePanel(), "nodeShortNameError").isVisible() ? "shown" : null);
		});
	}

	/** Leaving the field, as a click elsewhere does: the old name comes back and the reason stays until the user types. */
	@Test
	public void aRefusedShortNameLeftBehindShowsTheOldOneAndWhy() throws Throwable {
		Node node = net.getNodes().get(0);
		String name = node.getName();
		select(node);
		EdtTestSupport.runOnEdt(() -> {
			JTextField text = field("nodeShortName");
			text.setText("");
			for (java.awt.event.FocusListener each : text.getFocusListeners()) {
				each.focusLost(new java.awt.event.FocusEvent(text, java.awt.event.FocusEvent.FOCUS_LOST));
			}
			assertEquals(name, text.getText());
			assertTrue(find(columns().getNodePanel(), "nodeShortNameError").isVisible());
			assertEquals("A node needs a short name.", text.getAccessibleContext().getAccessibleDescription());
			text.setText(name + "2");
			assertFalse(find(columns().getNodePanel(), "nodeShortNameError").isVisible());
			assertNull(text.getAccessibleContext().getAccessibleDescription());
		});
	}

	/** Ctrl+S doesn't leave the field, so Save takes what is typed there, and says why when it can't. */
	@Test
	public void saveTakesWhatIsTypedInThePanel() throws Throwable {
		Node node = net.getNodes().get(0);
		select(node);
		EdtTestSupport.runOnEdt(() -> {
			field("nodeName").setText("Been to Asia?");
			window.applyTypedText();
			assertEquals("Been to Asia?", node.getDescription());
			assertNull(window.getRefusedName());
			field("nodeShortName").setText("a b");
			window.applyTypedText();
			assertEquals("Use only letters from A to Z, numbers and _.", window.getRefusedName());
			assertTrue("a stopped Save says which node and that nothing was saved", window.explainRefusedName(false)
					.startsWith("Not saved: the short name of "));
			assertTrue(window.explainRefusedName(true).startsWith("The short name of "));
			assertEquals("the typed text stays to be corrected", "a b", field("nodeShortName").getText());
		});
	}

	/** A field shows a line break as a space; selecting and leaving such a node changes nothing. */
	@Test
	public void aNameWithALineBreakIsNotRewrittenByLookingAtIt() throws Throwable {
		Node node = net.getNodes().get(0);
		node.setDescription("Visit to\nAsia?");
		select(node);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("Visit to Asia?", field("nodeName").getText());
			window.applyTypedText();
		});
		select(net.getNodes().get(1));
		assertEquals("Visit to\nAsia?", node.getDescription());
	}

	/** <i>Edit…</i> opens the states: renaming, adding and removing are each one step of <i>Undo</i>. */
	@Test
	public void statesAreRenamedAddedAndRemovedInThePanel() throws Throwable {
		Node node = net.getNodes().get(0);
		select(node);
		press("editStates");
		type("state0", "no");
		assertEquals("two states can't have one name", "yes", node.getStateAt(0));
		EdtTestSupport.runOnEdt(() -> assertTrue(find(columns().getNodePanel(), "state0Error").isVisible()));
		type("state0", "often");
		assertEquals("often", node.getStateAt(0));
		press("addState");
		assertEquals(3, node.getStatesSize());
		press("removeState0");
		assertEquals(2, node.getStatesSize());
		assertEquals("no", node.getStateAt(0));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(3, node.getStatesSize());
		assertEquals("often", node.getStateAt(0));
		press("removeState2");
		press("removeState1");
		EdtTestSupport.runOnEdt(() -> assertFalse("the last state stays", find(columns().getNodePanel(), "removeState0").isEnabled()));
	}

	@Test
	public void aStateIsMovedByItsDotsOrWithAltAndAnArrowOneStepEach() throws Throwable {
		Node node = net.getNodes().get(0);
		select(node);
		press("editStates");
		float first = ((unbbayes.prs.bn.ProbabilisticNode) node).getProbabilityFunction().getValue(0);
		String keys = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("nodePanelMoveState");
		EdtTestSupport.runOnEdt(() -> assertEquals("a screen reader hears of the keys", keys,
				field("state0").getAccessibleContext().getAccessibleDescription()));
		type("state0", "no");
		EdtTestSupport.runOnEdt(() -> {
			String said = field("state0").getAccessibleContext().getAccessibleDescription();
			assertTrue(said, said.endsWith(" " + keys) && said.length() > keys.length() + 1);
		});
		type("state0", "yes");
		drag("moveState0", "state1");
		assertEquals("no", node.getStateAt(0));
		assertEquals("yes", node.getStateAt(1));
		assertEquals("the number went with its state", first,
				((unbbayes.prs.bn.ProbabilisticNode) node).getProbabilityFunction().getValue(1), 0);
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("no", field("state0").getText());
			assertEquals("yes", field("state1").getText());
			field("state1").getActionMap().get("move-1").actionPerformed(null);
		});
		settle();
		assertEquals("yes", node.getStateAt(0));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals("no", node.getStateAt(0));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals("yes", node.getStateAt(0));
		EdtTestSupport.runOnEdt(() -> assertEquals("yes", field("state0").getText()));
	}

	/** Drags the handle to the height of another part of the panel, with the events a mouse sends. */
	private void drag(String handle, String onto) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			java.awt.Component from = find(columns().getNodePanel(), handle);
			java.awt.Component to = find(columns().getNodePanel(), onto);
			java.awt.Point at = javax.swing.SwingUtilities.convertPoint(to, 1, to.getHeight() / 2, from);
			for (int id : new int[] { java.awt.event.MouseEvent.MOUSE_DRAGGED, java.awt.event.MouseEvent.MOUSE_RELEASED }) {
				from.dispatchEvent(new java.awt.event.MouseEvent(from, id, System.currentTimeMillis(),
						java.awt.event.InputEvent.BUTTON1_DOWN_MASK, at.x, at.y, 1, false, java.awt.event.MouseEvent.BUTTON1));
			}
		});
		settle();
	}

	@Test
	public void aMoveRenamesNothingInFormulasAndOneUndoTakesItBack() throws Throwable {
		ProbabilisticNode cause = (ProbabilisticNode) net.getNode("E");
		ProbabilisticNode result = (ProbabilisticNode) net.getNode("X");
		unbbayes.prs.bn.numeric.NumericPart part = unbbayes.prs.bn.numeric.NumericPart.discrete(
				unbbayes.prs.bn.numeric.NumericParser.discrete("case { E = yes -> yes; else -> no }",
						java.util.Arrays.asList("yes", "no"), unbbayes.prs.bn.numeric.ParentTypes.of(Collections.emptyMap(),
								Collections.singletonMap("E", java.util.Arrays.asList("yes", "no")))));
		EdtTestSupport.runOnEdt(() -> unbbayes.prs.bn.numeric.NumericEdit.change(net,
				Collections.singletonMap(result, part), "Formula", null));
		String formula = result.getNumericPart().getDistribution().toString();
		for (ProbabilisticNode moved : new ProbabilisticNode[] { cause, result }) {
			select(moved);
			press("editStates");
			drag("moveState0", "state1");
			assertEquals("no", moved.getStateAt(0));
			assertEquals(formula, result.getNumericPart().getDistribution().toString());
			assertFollowsTheFormula(result);
			EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
			settle();
			assertEquals("yes", moved.getStateAt(0));
			assertEquals(formula, result.getNumericPart().getDistribution().toString());
			assertFollowsTheFormula(result);
		}
	}

	/** The node is yes exactly when its parent is, however their states are ordered. */
	private static void assertFollowsTheFormula(ProbabilisticNode result) {
		unbbayes.prs.bn.PotentialTable table = result.getProbabilityFunction();
		for (int cell = 0; cell < table.tableSize(); cell++) {
			int[] place = table.getMultidimensionalCoord(cell);
			boolean same = result.getStateAt(place[0]).equals(table.getVariableAt(1).getStateAt(place[1]));
			assertEquals(same ? 1f : 0f, table.getValue(cell), 0);
		}
	}

	@Test
	public void theStatesKeepTheirOrderWhereAContinuousNodeDependsOnThem() throws Throwable {
		Node node = net.getNode("A");
		EdtTestSupport.runOnEdt(() -> {
			unbbayes.prs.hybridbn.ContinuousNode child = new unbbayes.prs.hybridbn.ContinuousNode();
			child.setName("height");
			net.addNode(child);
			net.addEdge(new unbbayes.prs.Edge(node, child));
		});
		select(node);
		press("editStates");
		EdtTestSupport.runOnEdt(() -> {
			assertNull(find(columns().getNodePanel(), "moveState0"));
			assertEquals(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName())
					.getString("nodePanelStateFixed"),
					((javax.swing.JTextArea) find(columns().getNodePanel(), "statesOrder")).getText());
		});
	}

	/** Its notes would not be saved (#4851). */
	@Test
	public void aContinuousNodeHasNoNotes() throws Throwable {
		unbbayes.prs.hybridbn.ContinuousNode height = new unbbayes.prs.hybridbn.ContinuousNode();
		EdtTestSupport.runOnEdt(() -> {
			height.setName("height");
			height.setPosition(200, 200);
			net.addNode(height);
			window.getGraphPane().update();
		});
		EdtTestSupport.settle();
		select(height);
		EdtTestSupport.runOnEdt(() -> assertFalse(javax.swing.SwingUtilities.getAncestorOfClass(NotesField.class, notes()).isVisible()));
		select(net.getNode("A"));
		EdtTestSupport.runOnEdt(() -> assertTrue(javax.swing.SwingUtilities.getAncestorOfClass(NotesField.class, notes()).isVisible()));
	}

	@Test
	public void theStatesKeepTheirOrderWhereAFormulaGivesTheProbabilitiesByPlace() throws Throwable {
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("X");
		unbbayes.prs.bn.numeric.NumericPart part = unbbayes.prs.bn.numeric.NumericPart.discrete(
				unbbayes.prs.bn.numeric.NumericParser.discrete("case { E = yes -> categorical([0.7, 0.3]); else -> no }",
						java.util.Arrays.asList("yes", "no"), unbbayes.prs.bn.numeric.ParentTypes.of(Collections.emptyMap(),
								Collections.singletonMap("E", java.util.Arrays.asList("yes", "no")))));
		EdtTestSupport.runOnEdt(() -> unbbayes.prs.bn.numeric.NumericEdit.change(net, Collections.singletonMap(node, part),
				"Formula", null));
		select(node);
		press("editStates");
		EdtTestSupport.runOnEdt(() -> {
			assertNull(find(columns().getNodePanel(), "moveState0"));
			assertEquals(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName())
					.getString("nodePanelStateFixedFormula"),
					((javax.swing.JTextArea) find(columns().getNodePanel(), "statesOrder")).getText());
		});
	}

	/** A plug-in's node, which this panel has no fields for, leaves the network's notes alone. */
	@Test
	public void theNetworksNotesAreNotOfferedForANodeWithoutFields() throws Throwable {
		Node plugin = new ProbabilisticNode() {
			private static final long serialVersionUID = 1L;
		};
		plugin.setName("Plugin");
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().getController().getGraph().addNode(plugin);
			window.getGraphPane().createNode(plugin);
		});
		select(plugin);
		settle();
		EdtTestSupport.runOnEdt(() -> assertFalse(javax.swing.SwingUtilities.getAncestorOfClass(NotesField.class, notes()).isVisible()));
	}

	/** A plug-in's node has the fields of any node, and a button for its own panel in the place of the table's line. */
	@Test
	public void aPluginNodeHasItsFields() throws Throwable {
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		NodePanel panel = window.getNetWindowEdition().getModelColumns().getNodeFields();
		PluginNode plugin = new PluginNode();
		plugin.setName("Plugin");
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(NodePanel.shows(plugin));
			panel.show(plugin);
			assertEquals(words.getString("nodePanelPlugin"), panel.titleOf(plugin));
			assertTrue(shows(panel, words.getString("nodePanelOpenPanel")));
			assertFalse("no states, so no States part", shows(panel, words.getString("nodePanelStates")));
			assertFalse(shows(panel, words.getString("nodePanelEditTable")));
			plugin.appendState("low");
			plugin.appendState("high");
			panel.show(null);
			panel.show(window.getGraphPane().getController().getGraph().getNodes().get(0));
			panel.show(plugin);
			assertFalse(shows(panel, words.getString("nodePanelAppearance")));
			assertTrue(shows(panel, words.getString("nodePanelStates")));
			assertFalse("its panel changes them", shows(panel, words.getString("nodePanelEdit")));
		});
	}

	/** True if a label or a button under {@code in} says {@code text}, with every part around it showing. */
	private static boolean shows(Container in, String text) {
		for (Component each : in.getComponents()) {
			if (each.isVisible() && (each instanceof javax.swing.JLabel && text.equals(((javax.swing.JLabel) each).getText())
					|| each instanceof javax.swing.AbstractButton && text.equals(((javax.swing.AbstractButton) each).getText())
					|| each instanceof Container && shows((Container) each, text))) {
				return true;
			}
		}
		return false;
	}

	/** A plug-in's node without states has a panel of its own, so nothing says that its numbers come from data. */
	@Test
	public void thePanelOfAPluginNodeWithoutStatesIsNotCalledData() throws Throwable {
		ModelTableDock dock = window.getNetWindowEdition().getTableDock();
		EdtTestSupport.runOnEdt(() -> {
			dock.show(new javax.swing.JPanel(), new PluginNode());
			assertFalse(said(dock.getPlace(), ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName())
					.getString("modelTableFromData")));
		});
	}

	/** The table in a plug-in's panel is the plug-in's: nothing of Core's table goes around it, and the sums are still checked. */
	@Test
	public void aPluginNodesTableHasNoFillTotalsOrPasteLine() throws Throwable {
		ModelTableDock dock = window.getNetWindowEdition().getTableDock();
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		PluginNode plugin = new PluginNode();
		plugin.appendState("low");
		plugin.appendState("high");
		plugin.getProbabilityFunction().addVariable(plugin);
		EdtTestSupport.runOnEdt(() -> {
			dock.show(new javax.swing.JScrollPane(new javax.swing.JTable(2, 2)), plugin);
			assertFalse(said(dock.getPlace(), words.getString("modelTablePasteWorks")));
			assertFalse(said(dock.getPlace(), words.getString("modelTableTotal")));
			assertFalse(shows(dock.getPlace(), words.getString("modelTableFill")));
			assertTrue("the sums", said(dock.getPlace(), "adds up to 0"));
		});
	}

	/** True if a label under {@code in} that shows says {@code text}. */
	private static boolean said(Container in, String text) {
		for (Component each : in.getComponents()) {
			if ((each.isVisible() && each instanceof javax.swing.JLabel && String.valueOf(((javax.swing.JLabel) each).getText()).contains(text)
					|| each instanceof Container && said((Container) each, text))) {
				return true;
			}
		}
		return false;
	}

	/** A node of a plug-in's own type. */
	private static final class PluginNode extends ProbabilisticNode implements unbbayes.prs.extension.IPluginNode {
		private static final long serialVersionUID = 1L;

		@Override
		public Node getNode() {
			return this;
		}
	}

	@Test
	public void theNotesOfANodeAndOfTheNetworkAreTakenInOneStepEach() throws Throwable {
		Node node = net.getNode("A");
		select(node);
		typeNotes("first\nsecond");
		assertEquals("first\nsecond", node.getExplanationDescription());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals("", node.getExplanationDescription());
		EdtTestSupport.runOnEdt(() -> assertEquals("", notes().getText()));

		select();
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName())
				.getString("nodePanelNetworkNotesEmpty"), notes().getAccessibleContext().getAccessibleDescription()));
		typeNotes("about the network");
		assertEquals("about the network", net.getProperty(unbbayes.io.NetIO.NOTES));
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.notesLeftOut(new java.io.File("model.xml")));
			assertFalse(window.notesLeftOut(new java.io.File("model.NET")));
			assertFalse(window.notesLeftOut(new java.io.File("model.net.gz")));
		});
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals("", net.getProperty(unbbayes.io.NetIO.NOTES));
	}

	@Test
	public void aPastedNodeBringsItsNotes() throws Throwable {
		select(net.getNode("A"));
		typeNotes("where it comes from");
		EdtTestSupport.runOnEdt(() -> {
			window.getGraphPane().copySelection();
			window.getGraphPane().pasteFromClipboard();
		});
		settle();
		assertEquals("where it comes from", net.getNode("A_1").getExplanationDescription());
	}

	private javax.swing.JTextArea notes() {
		return (javax.swing.JTextArea) find(columns().getNodePanel(), "notes");
	}

	private void typeNotes(String text) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			notes().setText(text);
			columns().getNodeFields().applyTypedText(); // as Save does
		});
		settle();
	}

	/** A click that makes a field refuse its text only shows why. The next click does its work. */
	@Test
	public void theClickThatRefusesANameDoesNothingElse() throws Throwable {
		Node node = net.getNodes().get(0);
		select(node);
		press("editStates");
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JTextField field = (javax.swing.JTextField) find(columns().getNodePanel(), "state0");
			javax.swing.JButton add = (javax.swing.JButton) find(columns().getNodePanel(), "addState");
			field.setText("no");
			add.getModel().setPressed(true); // as the mouse does, which takes the focus from the field
			for (java.awt.event.FocusListener listener : field.getFocusListeners()) {
				listener.focusLost(new java.awt.event.FocusEvent(field, java.awt.event.FocusEvent.FOCUS_LOST, false, add));
			}
			add.getModel().setArmed(true);
			add.getModel().setPressed(false);
		});
		settle();
		assertEquals(2, node.getStatesSize());
		EdtTestSupport.runOnEdt(() -> assertTrue(find(columns().getNodePanel(), "state0Error").isVisible()));
		press("addState");
		assertEquals(3, node.getStatesSize());
		EdtTestSupport.runOnEdt(() -> {
			javax.swing.JTextField added = (javax.swing.JTextField) find(columns().getNodePanel(), "state2");
			assertEquals("the new name is ready to type over", added.getText(), added.getSelectedText());
			assertEquals("State 3", added.getAccessibleContext().getAccessibleName());
		});
		type("state0", "often");
		EdtTestSupport.runOnEdt(() -> assertEquals("Remove often",
				((javax.swing.JButton) find(columns().getNodePanel(), "removeState0")).getToolTipText()));
	}

	/** More than ten states are counted on the closed section's line, not named. */
	@Test
	public void manyStatesAreCounted() throws Throwable {
		Node node = net.getNodes().get(0);
		for (int i = 0; i < 9; i++) {
			node.appendState("s" + i);
		}
		select(node);
		EdtTestSupport.runOnEdt(() -> assertEquals("11 states",
				((javax.swing.text.JTextComponent) find(columns().getNodePanel(), "stateNames")).getText()));
	}

	/** The six colours and Another colour, each one step of Undo; the first gives the node its kind's colour back. */
	@Test
	public void theColourIsChosenUnderAppearanceEachChoiceOneStep() throws Throwable {
		Node node = net.getNodes().get(0);
		int kind = node.getColor().getRGB();
		select(node);
		press("editAppearance");
		Component[] shape = new Component[1];
		EdtTestSupport.runOnEdt(() -> shape[0] = window.getGraphPane().getComponent(0));
		press("colour1");
		assertEquals(0xffdcebff, node.getColor().getRGB());
		EdtTestSupport.runOnEdt(() -> assertSame("the canvas isn't drawn again, which would take the keyboard's focus", shape[0],
				window.getGraphPane().getComponent(0)));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(kind, node.getColor().getRGB());
		press("colour2");
		EdtTestSupport.runOnEdt(() -> {
			Component first = find(columns().getNodePanel(), "colour0");
			Container root = first.getFocusCycleRootAncestor();
			assertEquals("Tab goes from one colour to the next", "colour1",
					root.getFocusTraversalPolicy().getComponentAfter(root, first).getName());
		});
		press("colour0");
		assertEquals(kind, node.getColor().getRGB());
		EdtTestSupport.runOnEdt(() -> ((NodeAppearance) find(columns().getNodePanel(), "appearance")).chooser = (about, now) -> java.awt.Color.PINK);
		press("anotherColour");
		assertEquals(java.awt.Color.PINK.getRGB(), node.getColor().getRGB());
		EdtTestSupport.runOnEdt(() -> assertFalse("another colour is none of the six",
				((javax.swing.AbstractButton) find(columns().getNodePanel(), "colour1")).isSelected()));
	}

	@Test
	public void colourInTheCanvasMenuIsOneStepOfUndoForAllSelectedNodes() throws Throwable {
		Node first = net.getNodes().get(0), second = net.getNodes().get(1);
		int kind = first.getColor().getRGB();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectAllNodes());
		settle();
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().onShapeColorChanged(java.awt.Color.PINK));
		assertEquals(java.awt.Color.PINK.getRGB(), first.getColor().getRGB());
		assertEquals(java.awt.Color.PINK.getRGB(), second.getColor().getRGB());
		settle();
		EdtTestSupport.runOnEdt(() -> assertEquals("the nodes stay selected", net.getNodes().size(),
				window.getGraphPane().getSelectedGroup().size()));
		select(first);
		press("editAppearance");
		press("colour1");
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().onShapeColorChanged(java.awt.Color.PINK));
		settle();
		EdtTestSupport.runOnEdt(() -> assertFalse("the panel follows the canvas menu",
				((javax.swing.AbstractButton) find(columns().getNodePanel(), "colour1")).isSelected()));
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals(kind, first.getColor().getRGB());
		assertEquals(kind, second.getColor().getRGB());
	}

	/** The panel is about no single node: it counts the selected ones, however they were selected. */
	@Test
	public void severalSelectedNodesAreCounted() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectAllNodes());
		settle();
		EdtTestSupport.runOnEdt(() -> {
			assertEquals("8 nodes selected", columns().getNodePanel().getTitle());
			assertFalse(find(columns().getNodePanel(), "networkSize").isVisible());
		});
		select();
		EdtTestSupport.runOnEdt(() -> assertEquals("Network", columns().getNodePanel().getTitle()));
	}

	@Test
	public void withoutArcsANodesPanelSaysHowToDrawOne() throws Throwable {
		Node node = net.getNodes().get(0);
		select(node);
		EdtTestSupport.runOnEdt(() -> assertNull(find(columns().getNodePanel(), "arcHint")));
		EdtTestSupport.runOnEdt(() -> {
			for (unbbayes.prs.Edge edge : new java.util.ArrayList<>(net.getEdges())) {
				net.removeEdge(edge);
			}
			window.getGraphPane().update();
		});
		select();
		select(node);
		EdtTestSupport.runOnEdt(() -> assertEquals("Draw an arc from what influences it.",
				((javax.swing.text.JTextComponent) find(columns().getNodePanel(), "arcHint")).getText()));
	}

	private void press(String button) throws Throwable {
		EdtTestSupport.runOnEdt(() -> ((javax.swing.AbstractButton) find(columns().getNodePanel(), button)).doClick(0));
		settle();
	}

	/** A new node named with one word takes it as both names, in one step. */
	@Test
	public void aNewNodeNamedWithOneWordTakesItAsBothNames() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window.getNetworkController().insertChanceNode(300, 300);
			window.getGraphPane().update();
		});
		Node node = net.getNodes().get(net.getNodes().size() - 1);
		String added = node.getName();
		String addedFull = node.getDescription();
		select(node);
		type("nodeName", "Rain");
		assertEquals("Rain", node.getName());
		assertEquals("Rain", node.getDescription());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().undo());
		settle();
		assertEquals("one step", added, node.getName());
		assertEquals(addedFull, node.getDescription());
	}

	@Test
	public void aNameTypedAndLeftForAnotherNodeGoesToItsOwnNode() throws Throwable {
		Node first = net.getNodes().get(0), second = net.getNodes().get(1);
		String untouched = second.getDescription();
		select(first);
		EdtTestSupport.runOnEdt(() -> field("nodeName").setText("Left without Enter"));
		select(second);
		assertEquals("Left without Enter", first.getDescription());
		assertEquals(untouched, second.getDescription());
		EdtTestSupport.runOnEdt(() -> assertEquals(untouched, field("nodeName").getText()));
	}

	@Test
	public void thePanelThatWasClosedStaysClosedUntilAnotherNodeIsSelected() throws Throwable {
		select(net.getNodes().get(0));
		EdtTestSupport.runOnEdt(() -> {
			columns().getNodePanel().getCloseButton().doClick();
			window.getGraphPane().update();
		});
		settle();
		assertFalse(columns().isPanelOpen());
		select(net.getNodes().get(1));
		assertTrue(columns().isPanelOpen());
	}

	@Test
	public void theTableLineSaysItsSizeAndWhatIsWrongAndOpensTheTable() throws Throwable {
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName());
		Node node = net.getNode("D");
		select(node);
		assertEquals(MessageFormat.format(words.getString("nodePanelSizeAddsUp"), 2,
				MessageFormat.format(words.getString("nodePanelCases"), 4)), label("tableSize").getText());
		assertFalse(label("tableProblem").isVisible());
		select(net.getNode("A")); // no parents: one column
		assertEquals(MessageFormat.format(words.getString("nodePanelSizeAddsUpOne"), 2, words.getString("nodePanelOneCase")),
				label("tableSize").getText());
		select(node);

		press("editTable");
		javax.swing.JTable[] table = new javax.swing.JTable[1];
		EdtTestSupport.runOnEdt(() -> table[0] = tableIn(window.getNetWindowEdition().getTableDock()));
		assertNotNull("the table opened under the network", table[0]);
		EdtTestSupport.runOnEdt(() -> table[0].setValueAt("0.5", table[0].getRowCount() - 1, 1));
		settle();
		assertTrue("the panel says it at once", label("tableProblem").isVisible());
		assertTrue(label("tableProblem").getText().startsWith("! "));
		assertEquals(MessageFormat.format(words.getString("nodePanelSize"), 2,
				MessageFormat.format(words.getString("nodePanelCases"), 4)), label("tableSize").getText());
	}

	private javax.swing.JTextArea label(String name) {
		return (javax.swing.JTextArea) find(columns().getAboutNode(), name);
	}

	private static javax.swing.JTable tableIn(Container in) {
		for (Component each : in.getComponents()) {
			if (each instanceof javax.swing.JTable && ((javax.swing.JTable) each).getRowCount() > 1) {
				return (javax.swing.JTable) each;
			}
			javax.swing.JTable found = each instanceof Container ? tableIn((Container) each) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private ModelColumns columns() {
		return window.getNetWindowEdition().getModelColumns();
	}

	private void select(Node... nodes) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			GraphPane pane = window.getGraphPane();
			pane.setShapeStateAll(UShape.STATE_NONE, null);
			for (Node node : nodes) {
				pane.showNode(node);
			}
			if (nodes.length == 0) { // as a click beside the nodes does
				pane.onSelectionChanged();
			}
		});
		settle();
	}

	private void type(String field, String text) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			field(field).setText(text);
			field(field).postActionEvent();
		});
		settle();
	}

	private JTextField field(String name) {
		return (JTextField) find(columns().getNodePanel(), name);
	}

	private static Component find(Container in, String name) {
		for (Component each : in.getComponents()) {
			if (name.equals(each.getName())) {
				return each;
			}
			Component found = each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static void settle() throws Throwable {
		EdtTestSupport.settle();
		EdtTestSupport.settle();
	}
}
