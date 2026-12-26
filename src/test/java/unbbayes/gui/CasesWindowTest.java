package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.event.KeyEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;

/**
 * The table with all cases of a number (issue #2804): it shows the same lines in another way, and what is done in it is done in the
 * network as one step. The network is the workshop of the design page: Type, Age and Load → Temperature, 12 cases in four lines.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class CasesWindowTest {

	private NetworkWindow window;
	private GraphPane pane;
	private MDIDesktopPane desktop;
	private ProbabilisticNetwork net;
	private ProbabilisticNode temperature;
	private final List<String> messages = new ArrayList<String>();

	@Before
	public void build() throws Throwable {
		System.setProperty(NumberEditing.ENABLED_PROPERTY, "true");
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				FlatLightLaf.setup();
				build("case { Type = press and Age = old -> truncate(normal(90, 10), 0, 200); "
						+ "Type = press -> truncate(normal(50 + 0.5 * Load, 8), 0, 200); "
						+ "Age = old -> truncate(normal(45 + 0.5 * Load, 8), 0, 200); else -> truncate(normal(40 + 0.5 * Load, 5), 0, 200) }",
						new String[] { "press", "drill", "saw", "lathe" }, new String[] { "new", "used", "old" });
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		System.clearProperty(NumberEditing.ENABLED_PROPERTY);
		EdtTestSupport.disposeAndSettle(window);
	}

	private void build(String text, String[] types, String[] ages) throws Exception {
		net = new ProbabilisticNetwork("Workshop");
		Node type = add("Type", types);
		Node age = add("Age", ages);
		ProbabilisticNode load = add("Load", "a");
		temperature = add("Temperature", "a");
		for (Node each : Arrays.asList(type, age, load)) {
			net.addEdge(new Edge(each, temperature));
		}
		NumericType kilowatts = NumericType.real(0, 100).withUnit("kW");
		load.setNumericPart(NumericPart.numeric(kilowatts, NumericParser.numeric("truncate(normal(60, 15), 0, 100)", kilowatts,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap())),
				Collections.<Double>emptyList(), 8));
		Map<String, List<String>> states = new HashMap<String, List<String>>();
		states.put("Type", Arrays.asList(types));
		states.put("Age", Arrays.asList(ages));
		NumericType degrees = NumericType.real(0, 200).withUnit("\u00b0C");
		temperature.setNumericPart(NumericPart.numeric(degrees, NumericParser.numeric(text, degrees,
				ParentTypes.of(Collections.singletonMap("Load", kilowatts), states)), Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		window = new NetworkWindow(net);
		pane = window.getGraphPane();
		pane.setRefusalHandler((title, message) -> messages.add(title + ": " + message));
		desktop = new MDIDesktopPane();
		desktop.setSize(1200, 800);
		desktop.add(window);
		window.setBounds(0, 0, 1000, 700);
		window.setVisible(true);
		pane.update();
		pane.selectAndShow(temperature);
	}

	private ProbabilisticNode add(String name, String... states) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setPosition(100 + 150 * net.getNodes().size(), 100);
		for (String state : states) {
			node.appendState(state);
		}
		PotentialTable table = node.getProbabilityFunction();
		table.addVariable(node);
		for (int i = 0; i < table.tableSize(); i++) {
			table.setValue(i, 1f / states.length);
		}
		net.addNode(node);
		return node;
	}

	private String distribution() {
		return temperature.getNumericPart().getDistribution().toString();
	}

	private static Component find(Container parent, String name) {
		for (Component each : parent.getComponents()) {
			Component found = name.equals(each.getName()) ? each : each instanceof Container ? find((Container) each, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private CasesWindow cases() {
		return (CasesWindow) find(desktop, "casesWindow");
	}

	private Component find(String name) {
		return find(cases(), name);
	}

	private AbstractButton link() {
		return (AbstractButton) find(window, "allCases");
	}

	private JTable open() {
		link().doClick();
		return (JTable) find("cases");
	}

	private static String row(JTable table, int row) {
		StringBuilder text = new StringBuilder();
		for (int i = 0; i < table.getColumnCount() - 1; i++) {
			text.append(i == 0 ? "" : "|").append(table.getValueAt(row, i));
		}
		return text.toString();
	}

	private static void select(JTable table, int firstRow, int lastRow, int firstColumn, int lastColumn) {
		table.setRowSelectionInterval(firstRow, lastRow);
		table.setColumnSelectionInterval(firstColumn, lastColumn);
	}

	private String text(String name) {
		Component found = find(name);
		return found instanceof JTextArea ? ((JTextArea) found).getText() : ((JLabel) found).getText();
	}

	@Test
	public void allCasesAndBack() {
		String before = distribution();
		assertEquals("Show all 12 cases", link().getText());
		JTable table = open();
		assertEquals("Temperature [Workshop]", cases().getTitle());
		assertEquals("Distribution of Temperature", text("casesTitle"));
		assertEquals("12 cases, all filled in", text("casesState"));
		assertEquals(12, table.getRowCount());
		assertEquals("press|new|Normal|50 + 0.5 * Load|8", row(table, 0));
		assertEquals("press|old|Normal|90|10", row(table, 2));
		assertEquals("lathe|old|Normal|45 + 0.5 * Load|8", row(table, 11));
		assertEquals("[Type, Age, Shape, Average, Std. dev.]", Arrays.toString(IntStream.range(0, 5)
				.mapToObj(table::getColumnName).toArray()));
		assertTrue(table.getColumnName(5), table.getColumnName(5).startsWith("When Load is "));
		assertTrue(text("casesHint"), text("casesHint").matches(".* The curves show \\d+ to \\d+\u00a0\u00b0C\\."));
		CasesWindow first = cases();
		link().doClick();
		assertEquals("no second window", first, cases());
		((AbstractButton) find("casesJoin")).doClick();
		assertNull(cases());
		assertEquals("nobody changed anything", before, distribution());
		assertFalse(pane.canUndo());
	}

	@Test
	public void severalRowsChangeAsOneStep() {
		String before = distribution();
		JTable table = open();
		select(table, 3, 4, 3, 3);
		table.setValueAt("60", 3, 3);
		assertEquals("drill|new|Normal|60|5", row(table, 3));
		assertEquals("drill|used|Normal|60|5", row(table, 4));
		assertEquals("the others stay", "saw|new|Normal|40 + 0.5 * Load|5", row(table, 6));
		assertEquals("so more can be done with them", 2, table.getSelectedRowCount());
		assertTrue(distribution(), distribution().contains("Age != old"));
		pane.undo();
		assertEquals(before, distribution());
		assertEquals("drill|new|Normal|40 + 0.5 * Load|5", row(table, 3));
		assertFalse("one step", pane.canUndo());
		pane.redo();
		assertEquals("drill|used|Normal|60|5", row(table, 4));
		table.setValueAt("70", 0, 3);
		assertEquals("a row that isn't selected changes alone", "drill|used|Normal|60|5", row(table, 4));
		assertEquals("press|new|Normal|70|8", row(table, 0));
	}

	@Test
	public void aShapeFromTheList() {
		JTable table = open();
		select(table, 2, 2, 2, 2);
		table.setValueAt("Uniform", 2, 2);
		assertEquals("press|old|Uniform|0|200", row(table, 2));
		assertEquals("Average / From", table.getColumnModel().getColumn(3).getHeaderValue());
		assertTrue(distribution(), distribution().contains("uniform(low: 0, high: 200)"));
	}

	/** The panel under it may show another node, or nothing. */
	@Test
	public void itNeedsNoSelectedNode() {
		JTable table = open();
		pane.selectAndShow(net.getNode("Load"));
		table.setValueAt("95", 2, 3);
		assertTrue(distribution(), distribution().contains("normal(mean: 95, sd: 10)"));
		pane.selectAndShow(temperature);
		assertEquals("95", ((JTextField) find(window, "FIRST")).getText());
	}

	@Test
	public void aWrongTextStaysWithAnOutline() {
		String before = distribution();
		JTable table = open();
		table.setValueAt("Lod * 2", 5, 3);
		assertEquals("the network keeps the last right numbers", before, distribution());
		assertEquals("Lod * 2", table.getValueAt(5, 3));
		assertEquals("! A name in the formula isn't known.", text("casesState"));
		assertEquals(CanvasPalette.current().warningFill(), table.prepareRenderer(table.getCellRenderer(5, 3), 5, 3).getBackground());
		assertFalse(CanvasPalette.current().warningFill().equals(table.prepareRenderer(table.getCellRenderer(8, 3), 8, 3).getBackground()));
		assertTrue(text("casesHint"), text("casesHint").startsWith("Lod isn't a node that Temperature depends on. A formula can use: Load."));
		assertFalse("it can be seen", find("casesGoThere").isVisible());
		assertEquals("Use Load", ((AbstractButton) find("casesCorrect")).getText());
		((AbstractButton) find("casesCorrect")).doClick();
		assertFalse(find("casesCorrect").isVisible());
		assertEquals("12 cases, all filled in", text("casesState"));
		assertTrue(distribution(), distribution().contains("Load * 2"));
	}

	/** Found at the gate: the button first takes over what is being typed, and that may be right already. */
	@Test
	public void theButtonDoesNotReplaceWhatWasJustTyped() {
		JTable table = open();
		table.setValueAt("Lod * 2", 5, 3);
		AbstractButton use = (AbstractButton) find("casesCorrect");
		assertTrue(table.editCellAt(5, 3));
		((JTextField) table.getEditorComponent()).setText("Load * 3");
		use.doClick();
		assertEquals("Load * 3", table.getValueAt(5, 3));
		assertEquals("12 cases, all filled in", text("casesState"));
		assertTrue(distribution(), distribution().contains("Load * 3"));
	}

	/** With the mouse, the cell loses the focus before the click arrives. */
	@Test
	public void theButtonHasNothingToDoAfterTheTextIsRight() {
		JTable table = open();
		table.setValueAt("Lod * 2", 5, 3);
		AbstractButton use = (AbstractButton) find("casesCorrect");
		table.setValueAt("Load * 3", 5, 3);
		String right = distribution();
		for (java.awt.event.ActionListener each : use.getActionListeners()) {
			each.actionPerformed(new java.awt.event.ActionEvent(use, java.awt.event.ActionEvent.ACTION_PERFORMED, ""));
		}
		assertEquals(right, distribution());
	}

	/** Nothing in it is written wrong, but no spread can be below zero. */
	@Test
	public void whatTheNetworkRefusesIsSaid() {
		String before = distribution();
		JTable table = open();
		table.setValueAt("Load - 50", 2, 4);
		assertEquals(before, distribution());
		assertTrue(text("casesState"), text("casesState").startsWith("! "));
		table.setValueAt("11", 2, 4);
		assertEquals("12 cases, all filled in", text("casesState"));
	}

	@Test
	public void copyAndPasteAsInASpreadsheet() {
		JTable table = open();
		select(table, 2, 3, 0, 5);
		assertEquals("press\told\tNormal\t90\t10\ndrill\tnew\tNormal\t40 + 0.5 * Load\t5\n", cases().copied());
		cases().paste("press\told\tUniform\t80\t100\r\ndrill\tnew\tNormal\t41\t6\r\n");
		assertEquals("press|old|Uniform|80|100", row(table, 2));
		assertEquals("drill|new|Normal|41|6", row(table, 3));
		pane.undo();
		assertFalse("one step", pane.canUndo());
		select(table, 0, 11, 4, 4);
		cases().paste("7");
		assertEquals("one value for all", 12, IntStream.range(0, 12).filter(i -> table.getValueAt(i, 4).equals("7")).count());
		assertEquals(Collections.emptyList(), messages);
	}

	private void assertRefused(String why) {
		assertEquals(Arrays.asList("Nothing was pasted: " + why), messages);
		messages.clear();
	}

	/** Two copied cells, 5 and an empty one, aren't one 5 for all selected rows (review of #4034). */
	@Test
	public void anEmptyLastCellIsACell() {
		JTable table = open();
		select(table, 3, 4, 4, 4);
		cases().paste("6\r\n\r\n");
		assertEquals("6", table.getValueAt(3, 4));
		assertEquals("", table.getValueAt(4, 4));
		cases().paste("7\r\n");
		assertEquals("one cell goes into both", "7", table.getValueAt(4, 4));
	}

	/** The buttons beside a mistake stay whole in a narrow window: they go to a row of their own. */
	@Test
	public void theButtonsOfAMistakeAreNotCutOff() {
		JTable table = open();
		table.setValueAt("40 + Lod", 5, 3);
		for (int width : new int[] { 1100, 560 }) {
			cases().setSize(width, 500);
			layOut(cases()); // the first time tells the row its width
			layOut(cases());
			Component button = find("casesCorrect");
			assertTrue("" + width, button.getHeight() > 0 && button.getY() + button.getHeight() <= button.getParent().getHeight());
			assertTrue("" + width, button.getX() + button.getWidth() <= button.getParent().getWidth());
		}
	}

	private static void layOut(Container container) {
		container.doLayout();
		for (Component each : container.getComponents()) {
			if (each instanceof Container) {
				layOut((Container) each);
			}
		}
	}

	/** A number that gets to another case would be worse than none. */
	@Test
	public void whatDoesNotFitIsNotPasted() {
		String before = distribution();
		JTable table = open();
		select(table, 2, 3, 0, 4);
		cases().paste("press\told\tNormal\t1\t1\nsaw\tnew\tNormal\t1\t1");
		assertRefused("Row 2 has saw, but the table has drill there. Copy the cases in the order of the table.");
		cases().paste("press\told\tRound\t1\t1");
		assertRefused("Row 1 has Round, which isn't a shape here. Use Normal or Uniform.");
		cases().paste("press\told\tNormal\t1\t1\t1");
		assertRefused("You copied more columns than there are from the selected cell on.");
		select(table, 10, 11, 3, 3);
		cases().paste("1\n2\n3");
		assertRefused("You copied 3 rows, but there are only 2 from the selected cell on.");
		select(table, 11, 11, 3, 3);
		cases().paste("1\n2");
		assertRefused("You copied 2 rows, but there is only 1 from the selected cell on.");
		select(table, 0, 0, 0, 0);
		cases().paste("saw");
		assertRefused("Row 1 has saw, but the table has press there. Copy the cases in the order of the table.");
		assertEquals(before, distribution());
	}

	@Test
	public void theListsShowAPart() {
		JTable table = open();
		((JComboBox<?>) find("casesFilter1")).setSelectedItem("old");
		assertEquals(4, table.getRowCount());
		assertEquals("lathe|old|Normal|45 + 0.5 * Load|8", row(table, 3));
		assertEquals("4 of 12 cases", text("casesState"));
		select(table, 0, 3, 4, 4);
		table.setValueAt("9", 1, 4);
		assertEquals("and stay when something changes", 4, table.getRowCount());
		((JComboBox<?>) find("casesFilter1")).setSelectedIndex(0);
		assertEquals("press|new|Normal|50 + 0.5 * Load|8", row(table, 0));
		assertEquals("press|old|Normal|90|9", row(table, 2));
		assertEquals("lathe|old|Normal|45 + 0.5 * Load|9", row(table, 11));
	}

	@Test
	public void manyCasesComeInPages() throws Exception {
		String[] many = IntStream.range(0, 45).mapToObj(i -> "s" + i).toArray(String[]::new);
		window.dispose();
		build("truncate(normal(40, 5), 0, 200)", many, many);
		JTable table = open();
		assertEquals(CasesWindow.PAGE, table.getRowCount());
		assertEquals("Cases 1 to 200 of 2,025", text("casesPage").replace('.', ',').replace('\u00a0', ','));
		assertFalse(find("casesBefore").isEnabled());
		for (int i = 0; i < 10; i++) {
			((AbstractButton) find("casesAfter")).doClick();
		}
		assertEquals(25, table.getRowCount());
		assertFalse(find("casesAfter").isEnabled());
		assertEquals("s44|s44|Normal|40|5", row(table, 24));
		table.setValueAt("50", 24, 3);
		assertEquals("s44|s44|Normal|50|5", row(table, 24));
		assertEquals("no formula uses a number", "Curve", table.getColumnName(5));

		select(table, 24, 24, 3, 3);
		((AbstractButton) find("casesBefore")).doClick();
		select(table, 199, 199, 3, 3);
		StringBuilder copied = new StringBuilder();
		IntStream.range(0, 26).forEach(i -> copied.append(i).append('\n'));
		cases().paste(copied.toString());
		assertEquals("a paste goes on over the pages", Collections.emptyList(), messages);
		assertEquals("0", table.getValueAt(199, 3));
		((AbstractButton) find("casesAfter")).doClick();
		assertEquals("25", table.getValueAt(24, 3));

		table.setValueAt("Lod", 24, 3);
		((JComboBox<?>) find("casesFilter0")).setSelectedItem("s7");
		assertTrue("the lists hide it", find("casesGoThere").isVisible());
		((AbstractButton) find("casesGoThere")).doClick();
		assertEquals("Lod", table.getValueAt(table.getSelectedRow(), table.getSelectedColumn()));
		assertEquals(25, table.getRowCount());
		assertFalse(find("casesGoThere").isVisible());
		table.setValueAt("50", 24, 3);
		((JComboBox<?>) find("casesFilter0")).setSelectedItem("s7");
		assertEquals(45, table.getRowCount());
		assertFalse(find("casesPage").getParent().isVisible());
	}

	@Test
	public void aConditionOnANumberHasNoTable() throws Exception {
		JTable table = open();
		assertTrue(table.isShowing() || table.getParent() != null);
		window.dispose();
		assertNull("it goes with the network", cases());
		build("case { Load < 50 -> truncate(normal(40, 5), 0, 200); else -> truncate(normal(60, 5), 0, 200) }", new String[] { "a", "b" },
				new String[] { "c", "d" });
		assertEquals("Show all 4 cases", link().getText());
		assertFalse(link().isEnabled());
		assertEquals("A line has a condition on a number. A table can't show that.", link().getToolTipText());
	}

	@Test
	public void itFollowsTheNodesAbove() {
		JTable table = open();
		pane.recordingNodeEdit(net.getNode("Age"), "renameEdit", () -> net.getNode("Age").setName("Years"));
		assertEquals("Years", table.getColumnName(1));
	}

	/** A line that names a node that is gone needs correcting first; the table comes back with the node. */
	@Test
	public void aNodeAboveGoesAwayAndComesBack() {
		JTable table = open();
		pane.selectAndShow(net.getNode("Age"));
		pane.deleteSelection();
		assertEquals("Correct what is marked first.", text("casesNone"));
		assertEquals(0, table.getRowCount());
		assertEquals(0, table.getColumnCount());
		pane.undo();
		assertFalse(find("casesNone").isVisible());
		assertEquals("press|old|Normal|90|10", row(table, 2));
	}

	@Test
	public void itGoesWithItsNumber() throws Exception {
		open();
		pane.selectAndShow(temperature);
		pane.deleteSelection();
		assertNull(cases());
		pane.undo();
		pane.selectAndShow(temperature);
		open();
		assertNotNull(cases());
		window.changeToPNCompilationPane();
		assertNull("a compiled network isn't changed", cases());
	}

	private static Action action(JTable table, KeyStroke key) {
		Object name = table.getInputMap(JComponent.WHEN_FOCUSED).get(key);
		return name == null ? null : table.getActionMap().get(name);
	}

	@Test
	public void keysOfTheTable() {
		JTable table = open();
		table.setValueAt("95", 2, 3);
		action(table, Shortcuts.menuKey(KeyEvent.VK_Z)).actionPerformed(null);
		assertEquals("90", table.getValueAt(2, 3));
		select(table, 2, 2, 3, 3);
		KeyEvent shortcut = new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, Shortcuts.menuKey(KeyEvent.VK_S).getModifiers(), KeyEvent.VK_S, 's');
		assertFalse("a shortcut isn't text", table.editCellAt(2, 3, shortcut));
		assertTrue(table.editCellAt(2, 3, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_1, '1')));
		assertEquals("typing replaces", "", ((JTextField) table.getEditorComponent()).getText());
		((JTextField) table.getEditorComponent()).setText("91");
		window.applyTypedText();
		assertEquals("before a save, for example", "91", table.getValueAt(2, 3));
		assertTrue(distribution(), distribution().contains("normal(mean: 91, sd: 10)"));
		assertFalse("the state isn't typed", table.isCellEditable(0, 0));
	}

	/** The number that the clicked row has already is still typed for the other rows. */
	@Test
	public void theSameNumberForAllSelectedRows() {
		String before = distribution();
		JTable table = open();
		select(table, 0, 3, 4, 4);
		assertTrue(table.editCellAt(0, 4));
		assertTrue(table.getCellEditor().stopCellEditing());
		assertEquals("only looked at", before, distribution());
		assertTrue(table.editCellAt(0, 4, new KeyEvent(table, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_8, '8')));
		((JTextField) table.getEditorComponent()).setText("8");
		assertTrue(table.getCellEditor().stopCellEditing());
		assertEquals("press|old|Normal|90|8", row(table, 2));
		assertEquals("drill|new|Normal|40 + 0.5 * Load|8", row(table, 3));
		table.setValueAt("Uniform", 3, 2);
		select(table, 2, 3, 2, 2);
		assertTrue(table.editCellAt(2, 2));
		((JComboBox<?>) table.getEditorComponent()).setSelectedItem("Normal");
		assertEquals("Normal", table.getValueAt(3, 2));
	}

	/** Its own button closes it, and what is typed counts. */
	@Test
	public void closingKeepsWhatIsTyped() {
		JTable table = open();
		assertTrue(table.editCellAt(2, 3));
		((JTextField) table.getEditorComponent()).setText("92");
		cases().doDefaultCloseAction();
		assertNull(cases());
		assertTrue(distribution(), distribution().contains("normal(mean: 92, sd: 10)"));
	}
}
