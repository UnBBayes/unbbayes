package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoableEdit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.undo.NodeEdit;
import unbbayes.prs.undo.NodeGroupEdit;
import unbbayes.util.clipboard.InternalClipboard;

/**
 * Edits of the network window beside nodes whose table is calculated from a distribution (issue #3483): the tables and the names in
 * the distributions follow in the same undo step, or nothing changes and the user reads why. The network is Hot (yes, no) → Temp,
 * a number → Alarm (on, off), and Spare (yes, no), which no other node uses.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class NumericNodeEditsTest {

	private NetworkWindow window;
	private GraphPane pane;
	private ProbabilisticNetwork net;
	private final List<String> messages = new ArrayList<String>();

	@Before
	public void build() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				FlatLightLaf.setup();
				net = new ProbabilisticNetwork("Numbers");
				half(add(net, new ProbabilisticNode(), "Hot", "yes", "no"));
				number("Temp", "case { Hot = yes -> normal(10, 1); else -> normal(0, 1) }", net.getNode("Hot"));
				choice("Alarm", "case { Temp > 5 -> on; else -> off }", net.getNode("Temp"));
				half(add(net, new ProbabilisticNode(), "Spare", "yes", "no"));
				NumericEdit.update(net, "Build", null);
				window = new NetworkWindow(net);
				pane = window.getGraphPane();
				pane.update();
				pane.setRefusalHandler((title, message) -> messages.add(title + ": " + message));
				InternalClipboard.getInstance().putToClipboard(null);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
		EdtTestSupport.disposeAndSettle(window);
	}

	/**
	 * From here on the window has a canvas of another class, as for an OOBN class. It shows numbers and can't change them, so what
	 * a distribution uses is refused, where the window of an ordinary network marks the lines (NumberEditingTest).
	 */
	private void useACanvasThatOnlyShowsNumbers() {
		pane = new GraphPane(window.getController(), new JViewport()) {
			private static final long serialVersionUID = 1L;
		};
		pane.setNumbers(window.getNetWindowEdition().getNumbers());
		window.setGraphPane(pane);
		pane.update();
		pane.setRefusalHandler((title, message) -> messages.add(title + ": " + message));
	}

	private static void half(Node node) {
		table(node).setValue(0, 0.5f);
		table(node).setValue(1, 0.5f);
	}

	private static Node add(ProbabilisticNetwork network, Node node, String name, String... states) throws Exception {
		node.setName(name);
		node.setPosition(100 + 150 * network.getNodes().size(), 100); // side by side, so that an arc can be drawn to each
		for (String state : states) {
			node.appendState(state);
		}
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		}
		network.addNode(node);
		return node;
	}

	private void number(String name, String text, Node... parents) throws Exception {
		ProbabilisticNode node = (ProbabilisticNode) add(net, new ProbabilisticNode(), name, "a", "b");
		link(node, parents);
		node.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, types(parents)),
				Collections.<Double>emptyList(), 4));
	}

	private void choice(String name, String text, Node... parents) throws Exception {
		ProbabilisticNode node = (ProbabilisticNode) add(net, new ProbabilisticNode(), name, "on", "off");
		link(node, parents);
		node.setNumericPart(NumericPart.discrete(NumericParser.discrete(text, Arrays.asList("on", "off"), types(parents))));
	}

	private void link(Node child, Node... parents) throws Exception {
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, child));
		}
	}

	private static ParentTypes types(Node... parents) {
		Map<String, NumericType> numbers = new LinkedHashMap<String, NumericType>();
		Map<String, List<String>> states = new LinkedHashMap<String, List<String>>();
		for (Node parent : parents) {
			NumericPart part = ((ProbabilisticNode) parent).getNumericPart();
			if (part != null && part.isNumeric()) {
				numbers.put(parent.getName(), part.getType());
			} else {
				states.put(parent.getName(), states(parent));
			}
		}
		return ParentTypes.of(numbers, states);
	}

	private static List<String> states(Node node) {
		List<String> states = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			states.add(node.getStateAt(i));
		}
		return states;
	}

	private static PotentialTable table(Node node) {
		return ((ProbabilisticNode) node).getProbabilityFunction();
	}

	private static float[] cells(ProbabilisticNetwork network, String name) {
		PotentialTable table = table(network.getNode(name));
		return Arrays.copyOf(table.getValues(), table.tableSize());
	}

	private static String text(ProbabilisticNetwork network, String name) {
		return ((ProbabilisticNode) network.getNode(name)).getNumericPart().getDistribution().toString();
	}

	/** each node with its states, parents, numeric part and table */
	private static String all(ProbabilisticNetwork network) {
		Map<String, String> all = new TreeMap<String, String>();
		for (Node node : network.getNodes()) {
			Collection<String> parents = new ArrayList<String>();
			for (Node parent : node.getParents()) {
				parents.add(parent.getName());
			}
			all.put(node.getName(), states(node) + " " + parents + (node instanceof ProbabilisticNode
					? " " + (((ProbabilisticNode) node).getNumericPart() == null ? "" : text(network, node.getName()))
							+ Arrays.toString(cells(network, node.getName())) : ""));
		}
		return all.toString();
	}
	private Node select(String... names) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		for (String name : names) {
			pane.getNodeUShape(net.getNode(name)).setState(UShape.STATE_SELECTED, null);
		}
		pane.onSelectionChanged();
		Node last = net.getNode(names[names.length - 1]);
		pane.showCPT(last);
		return last;
	}

	private void selectArc(String from, String to) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		for (java.awt.Component component : pane.getComponents()) {
			if (component instanceof UShapeLine && ((UShapeLine) component).getEdge() == arc(from, to)) {
				((UShapeLine) component).setState(UShape.STATE_SELECTED, null);
			}
		}
	}

	private Edge arc(String from, String to) {
		for (Edge edge : net.getEdges()) {
			if (edge.getOriginNode().getName().equals(from) && edge.getDestinationNode().getName().equals(to)) {
				return edge;
			}
		}
		throw new AssertionError(from + " -> " + to);
	}

	private JTable shown() {
		return window.getNetWindowEdition().getTable().getTable();
	}

	/** One step: undo gives the network before the edit back, redo the one after it. */
	private void assertOneStep(String before) {
		assertEquals(Collections.emptyList(), messages);
		String after = all(net);
		assertNotEquals(before, after);
		assertNull("every calculated table is up to date", NumericEdit.update(net, "Again", null));
		pane.undo();
		assertEquals(before, all(net));
		assertFalse("one step", pane.canUndo());
		pane.redo();
		assertEquals(after, all(net));
	}

	private void assertRefused(String before, String... expected) {
		assertEquals(Arrays.asList(expected), messages);
		assertEquals(before, all(net));
		assertFalse("a refused edit leaves no step", pane.canUndo());
		messages.clear();
	}

	@Test
	public void aRenamedParentIsRenamedInTheDistribution() {
		String before = all(net);
		pane.recordingNodeEdit(net.getNode("Hot"), "renameEdit", () -> net.getNode("Hot").setName("Warm"));
		assertTrue(text(net, "Temp"), text(net, "Temp").contains("Warm = yes"));
		assertOneStep(before);
	}

	@Test
	public void anOrdinaryNodeIsPastedAfterAParentWasRenamed() {
		pane.recordingNodeEdit(net.getNode("Hot"), "renameEdit", () -> net.getNode("Hot").setName("Warm"));
		pasteSpare();
		assertNull(NumericEdit.update(net, "Again", null));
	}

	private void pasteSpare() {
		List<String> warnings = new ArrayList<String>();
		pane.setPasteWarningHandler(warnings::addAll);
		int nodes = net.getNodes().size();
		select("Spare");
		pane.copySelection();
		pane.pasteFromClipboard();
		assertEquals(Collections.emptyList(), warnings);
		assertEquals(nodes + 1, net.getNodes().size());
	}

	/** A plug-in renamed Hot without the distribution of Temp, so that its table can't be calculated any more. */
	@Test
	public void whatChangesNoTableIsNotRefusedBecauseOfOne() {
		net.getNode("Hot").setName("Warm");
		pasteSpare();
		pane.recordingNodeEdit(net.getNode("Spare"), "editDescriptionEdit", () -> net.getNode("Spare").setDescription("free"));
		assertEquals("free", net.getNode("Spare").getDescription());
		pane.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		pane.mouseClicked(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_CLICKED, 0L, 0, 700, 400, 1, false,
				java.awt.event.MouseEvent.BUTTON1));
		assertEquals(6, net.getNodes().size());
		assertEquals(Collections.emptyList(), messages);
	}

	@Test
	public void aRenamedStateIsRenamedInTheDistributions() {
		String before = all(net);
		select("Hot");
		shown().setValueAt("sure", 0, 0);
		assertTrue(text(net, "Temp"), text(net, "Temp").contains("Hot = sure"));
		assertOneStep(before);

		pane.undo();
		select("Alarm");
		shown().setValueAt("ring", 0, 0);
		assertTrue("its own states", text(net, "Alarm").contains("ring"));
		assertOneStep(before);
	}

	/** Else the next rename would give the condition of one state to the other. */
	@Test
	public void twoStatesWithOneNameAreRefusedWhereADistributionUsesThem() {
		String before = all(net);
		select("Hot");
		shown().setValueAt("no", 0, 0);
		assertRefused(before, "Nothing was changed: Two states of Hot can't have the same name, because the distribution of Temp names them.");
		select("Alarm");
		shown().setValueAt("off", 0, 0);
		assertRefused(before, "Nothing was changed: Two states of Alarm can't have the same name, because the distribution of Alarm names them.");
		select("Spare");
		shown().setValueAt("no", 0, 0);
		assertOneStep(before); // no distribution uses it: as before
	}

	@Test
	public void aNewStateOfAParentGetsAColumn() {
		String before = all(net);
		select("Hot");
		window.getNetWindowEdition().getBtnAddState().doClick();
		assertEquals(3 * net.getNode("Temp").getStatesSize(), cells(net, "Temp").length);
		assertOneStep(before);
	}

	@Test
	public void aStateThatADistributionNamesStays() throws Exception {
		useACanvasThatOnlyShowsNumbers();
		choice("Bell", "case { Spare = no -> on; else -> off }", net.getNode("Spare"));
		NumericEdit.update(net, "Build", null);
		pane.update();
		String before = all(net);
		select("Spare");
		window.getNetWindowEdition().getBtnRemoveState().doClick();
		assertRefused(before, "Nothing was changed: With this change, the table of Bell couldn't be calculated.");
	}

	/** The steps of Temp follow the probability of Hot, and the cells are still one step together. */
	@Test
	public void editedCellsAreOneStepWithTheTablesBelow() {
		String before = all(net);
		float[] temp = cells(net, "Temp");
		select("Hot");
		shown().setValueAt("0.9", 0, 1);
		shown().setValueAt("0.1", 1, 1);
		assertFalse("the steps moved", Arrays.equals(temp, cells(net, "Temp")));
		assertOneStep(before);
		pane.undo();
		shown().setValueAt("0.7", 0, 1);
		pane.undo();
		assertEquals("an edit after an undo is a step of its own", before, all(net));
	}

	@Test
	public void aTableThatIsCalculatedCannotBeEdited() {
		String before = all(net);
		String why = "The table of Alarm is calculated from its distribution, so it can't be changed by hand.";
		Node alarm = select("Alarm");
		assertFalse(shown().isCellEditable(0, 1));
		assertTrue("its states are its own", shown().isCellEditable(0, 0));
		assertEquals(why, shown().getToolTipText());
		assertTrue(window.getNetWindowEdition().getBtnAddState().isEnabled());
		List<JButton> off = new ArrayList<JButton>();
		for (JButton button : buttons(window.getNetWindowEdition().getCPTPane())) {
			if ("Apply".equals(button.getText()) && why.equals(button.getToolTipText()) && !button.isEnabled()) {
				off.add(button);
			}
		}
		assertEquals("the table functions", 1, off.size());
		// what doesn't go through these controls
		shown().setValueAt("0.3", 0, 1);
		assertRefused(before, "Nothing was changed: " + why);
		pane.recordingNodeEdit(alarm, "tableFunctionEdit", () -> table(alarm).setValue(0, 0.3f));
		assertRefused(before, "Nothing was changed: " + why);
	}

	private static List<JButton> buttons(java.awt.Container parent) {
		List<JButton> found = new ArrayList<JButton>();
		for (java.awt.Component child : parent.getComponents()) {
			if (child instanceof JButton) {
				found.add((JButton) child);
			} else if (child instanceof java.awt.Container) {
				found.addAll(buttons((java.awt.Container) child));
			}
		}
		return found;
	}

	@Test
	public void theStatesOfANumberCannotBeEdited() {
		String before = all(net);
		String why = "Temp is a number: its states are its calculation steps. They can't be added, removed or renamed.";
		Node temp = select("Temp");
		PNEditionPane panel = window.getNetWindowEdition();
		assertFalse(shown().isCellEditable(0, 0));
		assertFalse(shown().isCellEditable(0, 1));
		for (JButton button : Arrays.asList(panel.getBtnAddState(), panel.getBtnRemoveState())) {
			assertFalse(button.isEnabled());
			assertEquals(why, button.getToolTipText());
		}
		pane.recordingNodeEdit(temp, "removeStateEdit", temp::removeLastState);
		assertRefused(before, "Nothing was changed: " + why);
		shown().setValueAt("x", 0, 0);
		assertRefused(before, "Nothing was changed: " + why);

		select("Hot");
		assertTrue(shown().isCellEditable(0, 0) && shown().isCellEditable(0, 1));
		assertTrue(panel.getBtnAddState().isEnabled() && panel.getBtnRemoveState().isEnabled());
		assertEquals("Add state", panel.getBtnAddState().getToolTipText());
		assertNull(shown().getToolTipText());
	}

	/** The text of the line above the table, or null if there is none. */
	private static String line(java.awt.Container parent) {
		for (java.awt.Component child : parent.getComponents()) {
			if ("calculatedLine".equals(child.getName())) {
				return ((JLabel) child).getText();
			}
			String inside = child instanceof java.awt.Container ? line((java.awt.Container) child) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	@Test
	public void aCalculatedTableSaysThatItIsOnlyShown() {
		useACanvasThatOnlyShowsNumbers();
		PNEditionPane panel = window.getNetWindowEdition();
		select("Alarm");
		assertEquals("The table of Alarm is calculated from its distribution, so it can't be changed by hand.", line(panel));
		select("Temp");
		assertEquals("This node is a number. This version can show it but not change it.", line(panel));
		select("Hot");
		assertNull(line(panel));
		select("Temp");
		panel.clearTable();
		assertNull(line(panel));
	}

	/** The steps are told apart by their ends, so none of them is cut. */
	@Test
	public void theStepsOfANumberAreReadable() {
		select("Hot");
		assertEquals("as every other table", shown().getColumnModel().getColumn(1).getPreferredWidth(),
				shown().getColumnModel().getColumn(0).getPreferredWidth());
		select("Temp");
		assertNamesFit(shown(), shown().getColumnModel().getColumn(0).getPreferredWidth());
	}

	/** With the option <i>Freeze 1st column of CPT</i>, the names are in a table of their own, with another one above them. */
	@Test
	public void theStepsOfANumberAreReadableInAFrozenColumn() {
		window.getNetWindowEdition().setUseFloatingColumn(true);
		select("Hot");
		assertEquals("as before", 75, scroll().getRowHeader().getPreferredSize().width);
		select("Temp");
		int width = scroll().getRowHeader().getPreferredSize().width;
		assertNamesFit(frozen(), width);
		JTable corner = (JTable) scroll().getCorner(ScrollPaneConstants.UPPER_LEFT_CORNER);
		assertEquals("the header above them", width, corner.getColumnModel().getColumn(0).getPreferredWidth());
	}

	/** #4004: for every node, down to the end of a table that is scrolled. */
	@Test
	public void aFrozenNameStandsBesideItsNumbers() {
		window.getNetWindowEdition().setUseFloatingColumn(true);
		for (String name : new String[] { "Hot", "Temp" }) {
			select(name);
			assertEquals(name, shown().getRowHeight(), frozen().getRowHeight());
			assertEquals(name, shown().getPreferredSize().height, scroll().getRowHeader().getView().getPreferredSize().height);
		}
	}

	private JTable frozen() {
		return (JTable) ((JViewport) scroll().getRowHeader().getView()).getView();
	}

	private JScrollPane scroll() {
		return window.getNetWindowEdition().getTable().getTopComponent();
	}

	private static void assertNamesFit(JTable names, int width) {
		assertEquals(4, names.getRowCount());
		for (int row = 0; row < names.getRowCount(); row++) {
			int needed = names.prepareRenderer(names.getCellRenderer(row, 0), row, 0).getPreferredSize().width;
			assertTrue(names.getValueAt(row, 0) + " needs " + needed + " of " + width, needed <= width);
		}
	}

	/** Opening a file and looking at each node change nothing in what is saved. */
	@Test
	public void aFileWhoseNodesWereOnlyLookedAtIsSavedWithoutAChange() throws Throwable {
		for (BaseIO io : new BaseIO[] { new NetIO(), new XMLBIFIO() }) {
			File file = File.createTempFile("numbers", "." + io.getSupportedFileExtensions(false)[0]);
			File again = File.createTempFile("again", "." + io.getSupportedFileExtensions(false)[0]);
			NetworkWindow opened = null;
			try {
				io.save(file, net);
				ProbabilisticNetwork loaded = (ProbabilisticNetwork) io.load(file);
				opened = new NetworkWindow(loaded);
				opened.getGraphPane().update();
				for (Node node : loaded.getNodes()) {
					opened.getGraphPane().showCPT(node);
					assertNull("it can be changed here", line(opened.getNetWindowEdition()));
				}
				io.save(again, loaded);
				assertEquals(new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8),
						new String(Files.readAllBytes(again.toPath()), StandardCharsets.UTF_8));
			} finally {
				EdtTestSupport.disposeAndSettle(opened);
				file.delete();
				again.delete();
			}
		}
	}

	@Test
	public void aNodeThatADistributionUsesIsNotDeletedOrCut() throws Exception {
		useACanvasThatOnlyShowsNumbers();
		String before = all(net);
		select("Hot");
		pane.deleteSelection();
		assertRefused(before, "Nothing was deleted: Hot can't be deleted: the distribution of Temp uses it.");
		pane.cutSelection();
		assertRefused(before, "Nothing was deleted: Hot can't be deleted: the distribution of Temp uses it.");
		assertNull("and the clipboard keeps what it had", InternalClipboard.getInstance().getFromClipboard());

		choice("Bell", "case { Temp > 5 -> on; else -> off }", net.getNode("Temp"));
		NumericEdit.update(net, "Build", null);
		pane.update();
		before = all(net);
		select("Hot", "Temp");
		pane.deleteSelection();
		assertRefused(before, "Nothing was deleted: Temp can't be deleted: the distributions of these nodes use it: Alarm, Bell.");
	}

	@Test
	public void nodesGoTogetherWithAllThatUseThem() {
		String before = all(net);
		select("Hot", "Temp", "Alarm");
		pane.deleteSelection();
		assertEquals(1, net.getNodes().size());
		assertOneStep(before);
	}

	@Test
	public void aLongListOfUsedNodesIsCutShort() throws Exception {
		useACanvasThatOnlyShowsNumbers();
		String[] names = new String[10];
		for (int i = 0; i < names.length; i++) {
			names[i] = "P" + i;
			half(add(net, new ProbabilisticNode(), names[i], "yes", "no"));
			choice("C" + i, "case { P" + i + " = yes -> on; else -> off }", net.getNode(names[i]));
		}
		NumericEdit.update(net, "Build", null);
		pane.update();
		select(names);
		pane.deleteSelection();
		String[] lines = messages.get(0).split("\n");
		assertEquals(9, lines.length);
		assertEquals("And 2 more.", lines[8]);
	}

	@Test
	public void anArcThatADistributionUsesIsNotDeletedOrInverted() {
		useACanvasThatOnlyShowsNumbers();
		String before = all(net);
		selectArc("Hot", "Temp");
		pane.deleteSelection();
		assertRefused(before, "Arc not deleted: The arc from Hot to Temp can't be deleted: the distribution of Temp uses Hot.");
		pane.turnArc(arc("Hot", "Temp"));
		assertRefused(before, "Arc not inverted: The arc from Hot to Temp can't be inverted: the distribution of Temp uses Hot.");
	}

	/** An arc that no distribution uses comes and goes; the table has a column for each case and gives the same in all of them. */
	@Test
	public void anUnusedArcIsDrawnInvertedAndDeleted() {
		String before = all(net);
		int cells = cells(net, "Temp").length;
		draw("Spare", "Temp");
		assertEquals(2 * cells, cells(net, "Temp").length);
		assertOneStep(before);

		String drawn = all(net);
		pane.getUndoManager().discardAllEdits();
		pane.turnArc(arc("Spare", "Temp"));
		assertEquals(cells, cells(net, "Temp").length);
		assertOneStep(drawn);
		pane.undo();

		pane.getUndoManager().discardAllEdits();
		selectArc("Spare", "Temp");
		pane.deleteSelection();
		assertEquals(cells, cells(net, "Temp").length);
		assertOneStep(drawn);
	}

	/** Inverting or deleting an arc averages the table of its child, so the probability of Hot changes, and the steps of Temp with it. */
	@Test
	public void theTablesBelowAnInvertedOrDeletedArcFollow() throws Exception {
		net.addEdge(new Edge(net.getNode("Spare"), net.getNode("Hot")));
		float[] spare = { 0.9f, 0.1f };
		float[] hot = { 0.9f, 0.1f, 0.2f, 0.8f };
		for (int i = 0; i < hot.length; i++) {
			table(net.getNode("Spare")).setValue(i % 2, spare[i % 2]);
			table(net.getNode("Hot")).setValue(i, hot[i]);
		}
		NumericEdit.update(net, "Build", null);
		pane.update();
		String before = all(net);
		pane.turnArc(arc("Spare", "Hot"));
		assertOneStep(before);

		pane.undo();
		selectArc("Spare", "Hot");
		pane.deleteSelection();
		assertOneStep(before);
	}

	/** From an ordinary node, into a number, a calculated node with states and one further up; and from a number. */
	@Test
	public void everyAllowedArcLeavesTheTablesRight() {
		String before = all(net);
		for (String[] ends : new String[][] { { "Spare", "Temp" }, { "Spare", "Alarm" }, { "Spare", "Hot" }, { "Temp", "Spare" },
				{ "Alarm", "Spare" } }) {
			draw(ends[0], ends[1]);
			assertOneStep(before);
			pane.undo();
			pane.getUndoManager().discardAllEdits();
		}
	}

	/** With the size and the limit, and the arc is gone from the canvas too. */
	@Test
	public void anArcThatMakesATableTooLargeIsTakenOutAgain() {
		String before = all(net);
		String why = "Nothing was changed: Temp is too large to calculate: 16 numbers. The limit is 8.\nFewer steps make it"
				+ " smaller. Change Steps under Accuracy, in Temp, and try again.";
		int components = pane.getComponentCount();
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "8"); // Temp: 4 steps x 2 states of Hot
		draw("Spare", "Temp");
		assertRefused(before, why);
		assertEquals(components, pane.getComponentCount());

		useACanvasThatOnlyShowsNumbers(); // so it doesn't send anybody to Accuracy
		draw("Spare", "Temp");
		assertRefused(before, "Nothing was changed: Temp is too large to calculate: 16 numbers. The limit is 8.");
	}

	/** Alarm has states, and the arc that is refused comes from one of the numbers that count. */
	@Test
	public void theNumbersThatMakeATableTooLargeAreNamed() throws Exception {
		number("Load", "normal(0, 1)");
		NumericEdit.update(net, "Load", null);
		pane.update();
		String before = all(net);
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "16"); // Alarm: 2 states x 4 steps of Temp, and x 4 of Load
		draw("Load", "Alarm");
		assertRefused(before, "Nothing was changed: Alarm is too large to calculate: 32 numbers. The limit is 16.\nFewer steps make it"
				+ " smaller. Change Steps under Accuracy, in Temp or Load, and try again.");
	}

	/** Alarm's own table holds the steps of Temp, so there is no way to name. */
	@Test
	public void noNumberIsNamedIfItsStepsAreHeld() {
		ProbabilisticNode alarm = (ProbabilisticNode) net.getNode("Alarm");
		alarm.setNumericPart(null);
		for (int step = 0; step < 4; step++) {
			table(alarm).setValue(2 * step, step / 4f);
			table(alarm).setValue(2 * step + 1, 1 - step / 4f);
		}
		String before = all(net);
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "8");
		draw("Spare", "Temp");
		assertRefused(before, "Nothing was changed: Temp is too large to calculate: 16 numbers. The limit is 8.");
	}

	/** Without a node whose table is calculated, the history has the same edits as before, and cells join as before. */
	@Test
	public void anOrdinaryNetworkIsEditedAsBefore() {
		pane.setRefusalHandler(null);
		select("Hot", "Temp", "Alarm");
		pane.deleteSelection();
		pane.getUndoManager().discardAllEdits();
		String before = all(net);
		List<UndoableEdit> edits = new ArrayList<UndoableEdit>();
		pane.getUndoManager().addEdit(new AbstractUndoableEdit() {
			@Override
			public boolean addEdit(UndoableEdit next) {
				edits.add(next);
				return true;
			}
		});
		select("Spare");
		shown().setValueAt("0.9", 0, 1);
		shown().setValueAt("no", 0, 0);
		pane.deleteSelection();
		assertEquals(Arrays.asList(NodeEdit.class, NodeEdit.class, NodeGroupEdit.class),
				edits.stream().map(Object::getClass).collect(java.util.stream.Collectors.toList()));

		Collections.reverse(edits);
		edits.forEach(UndoableEdit::undo);
		assertEquals(before, all(net));
	}

	/** Releases the mouse over {@code to} with the arc tool, after pressing it on {@code from}. */
	private void draw(String from, String to) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		pane.getNodeUShape(net.getNode(from)).setState(UShape.STATE_SELECTED, null);
		UShape target = pane.getNodeUShape(net.getNode(to));
		pane.setState(unbbayes.draw.UCanvas.STATE_CONNECT_COMP);
		try {
			pane.onDrawConnectLineReleased(null, target.getX() + target.getWidth() / 2, target.getY() + target.getHeight() / 2);
		} finally {
			pane.setState(unbbayes.draw.UCanvas.STATE_NONE);
		}
	}

}
