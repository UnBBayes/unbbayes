package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.AWTEvent;
import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.ActionListener;
import java.awt.event.HierarchyEvent;
import java.awt.event.KeyEvent;
import java.awt.event.KeyListener;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.IntStream;
import javax.swing.JList;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JSplitPane;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.CaseLines;
import unbbayes.actions.CaseLines.Shape;
import unbbayes.actions.NumericNodes;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
import unbbayes.draw.UShapeLine;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.DistributionLine.Relation;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericParser;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.bn.numeric.ParentTypes;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * <i>Values</i> in the network window (issue #2804): a node becomes a number and back, the question comes only when typed numbers
 * would go away, and Undo brings the network back exactly. The network is Hot (yes, no; 0.3, 0.7) → Alarm (on, off), a table that
 * somebody typed.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class NumberEditingTest {

	private NetworkWindow window;
	private GraphPane pane;
	private ProbabilisticNetwork net;
	private final List<String> messages = new ArrayList<String>();
	private final List<String> questions = new ArrayList<String>();
	private boolean answer = true;

	@Before
	public void build() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				FlatLightLaf.setup();
				net = new ProbabilisticNetwork("Numbers");
				Node hot = add(new ProbabilisticNode(), "Hot", "yes", "no");
				fill(hot, 0.3f, 0.7f);
				Node alarm = add(new ProbabilisticNode(), "Alarm", "on", "off");
				net.addEdge(new Edge(hot, alarm));
				fill(alarm, 0.9f, 0.1f, 0.2f, 0.8f);
				window = new NetworkWindow(net);
				pane = window.getGraphPane();
				pane.update();
				pane.setRefusalHandler((title, message) -> messages.add(title + ": " + message));
				numbers().setQuestion((title, message, keep, change) -> {
					questions.add(title + "\n" + message + "\n[" + keep + "] [" + change + "]");
					return answer;
				});
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		EdtTestSupport.disposeAndSettle(window);
	}

	private NumberEditing numbers() {
		return window.getNetWindowEdition().getNumbers();
	}

	private Node add(Node node, String name, String... states) throws Exception {
		node.setName(name);
		node.setPosition(100 + 150 * net.getNodes().size(), 100);
		for (String state : states) {
			node.appendState(state);
		}
		if (node instanceof ProbabilisticNode) {
			((ProbabilisticNode) node).getProbabilityFunction().addVariable(node);
		} else if (node instanceof UtilityNode) {
			((UtilityNode) node).getProbabilityFunction().addVariable(node);
		}
		net.addNode(node);
		return node;
	}

	private static void fill(Node node, float... values) {
		for (int i = 0; i < values.length; i++) {
			table(node).setValue(i, values[i]);
		}
	}

	private static PotentialTable table(Node node) {
		return ((ProbabilisticNode) node).getProbabilityFunction();
	}

	/** each node with its states, numeric part and table */
	private String all() {
		StringBuilder all = new StringBuilder();
		for (Node node : net.getNodes()) {
			all.append(node.getName());
			for (int i = 0; i < node.getStatesSize(); i++) {
				all.append(' ').append(node.getStateAt(i));
			}
			if (node instanceof ProbabilisticNode) {
				NumericPart part = ((ProbabilisticNode) node).getNumericPart();
				all.append(part == null ? "" : " " + part.getType() + " " + part.getDistribution())
						.append(Arrays.toString(Arrays.copyOf(table(node).getValues(), table(node).tableSize())));
			}
			all.append('\n');
		}
		return all.toString();
	}

	private Node select(String name) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		Node node = net.getNode(name);
		pane.getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		pane.onSelectionChanged();
		pane.showCPT(node);
		return node;
	}

	/** Adds a node with the tool, as a click on the canvas does. */
	private Node click() {
		pane.setAction(GraphAction.CREATE_PROBABILISTIC_NODE);
		pane.mouseClicked(new java.awt.event.MouseEvent(pane, java.awt.event.MouseEvent.MOUSE_CLICKED, 0,
				java.awt.event.InputEvent.BUTTON1_DOWN_MASK, 300, 300, 1, false, java.awt.event.MouseEvent.BUTTON1));
		pane.setAction(GraphAction.NONE);
		Node added = net.getNodes().get(net.getNodes().size() - 1);
		select(added.getName());
		return added;
	}

	private void choose(int index) {
		numbers().getValues().setSelectedIndex(index);
	}

	private String type(Node node) {
		NumericPart part = ((ProbabilisticNode) node).getNumericPart();
		return part == null ? "states" : part.getType() + " " + part.getDistribution();
	}

	private Component find(String name) {
		return find(window.getNetWindowEdition(), name);
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child : child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private void type(String field, String text) {
		JTextField typed = (JTextField) find(field);
		typed.setText(text);
		typed.postActionEvent(); // Enter
	}

	private String text(String name) {
		Component found = find(name);
		return found instanceof JTextComponent ? ((JTextComponent) found).getText() : ((JLabel) found).getText();
	}

	private void assertNothingAsked() {
		assertEquals(Collections.emptyList(), questions);
		assertEquals(Collections.emptyList(), messages);
	}

	@Test
	public void valuesShowsForEachChanceNode() {
		assertFalse("no node is selected yet", numbers().getValues().isVisible());
		select("Hot");
		assertTrue(numbers().getValues().isVisible());
		select("Alarm");
		assertTrue(numbers().getValues().isVisible());
	}

	/** The panel of an old continuous node doesn't come with a table, but the choice of the node before has to go too. */
	@Test
	public void anOldContinuousNodeHasNoValues() throws Exception {
		add(new ContinuousNode(), "Old");
		pane.update();
		Node added = click();
		choose(1);
		((JTextField) find("FIRST")).setText("60");
		select("Old");
		assertFalse(numbers().getValues().isVisible());
		assertTrue("what was typed is applied to its own node", type(added).contains("mean: 60"));
	}

	@Test
	public void aNewNodeBecomesANumberAndBackWithoutAQuestion() {
		Node added = click();
		String before = all();
		choose(1);
		assertEquals("Real[0..100] truncate(normal(mean: 50, sd: 20), 0, 100)", type(added));
		assertEquals("50", text("FIRST"));
		assertEquals("\u2713 Kept between 0 and 100", text("distributionTitle"));
		assertEquals("Std. dev. 20: about 2 in 3 values fall between 30 and 70.", text("distributionSentence"));
		assertFalse(window.getNetWindowEdition().getBtnAddState().isVisible());
		String number = all();
		pane.undo();
		assertEquals(before, all());
		assertEquals(0, numbers().getValues().getSelectedIndex());
		assertTrue(window.getNetWindowEdition().getBtnAddState().isVisible());
		pane.redo();
		assertEquals(number, all());
		assertEquals(1, numbers().getValues().getSelectedIndex());
		choose(0);
		assertEquals("the states and the table of a new node", before, all());
		assertNothingAsked();
	}

	/** The words of the design page, and nothing changes when the user keeps the states. */
	@Test
	public void typedNumbersAreNamedBeforeTheyGo() {
		select("Hot");
		String before = all();
		answer = false;
		choose(1);
		assertEquals(Arrays.asList("Make Hot a number?\nThis takes away:\n\u2022 its states, yes and no\n\u2022 the numbers in its table\n"
				+ "\u2022 in Alarm, the different numbers for each value of Hot: their average stays\n\nUndo brings everything back.\n"
				+ "[Keep the states] [Make it a number]"), questions);
		assertEquals(before, all());
		assertEquals("the choice goes back", 0, numbers().getValues().getSelectedIndex());
		assertFalse(pane.canUndo());

		answer = true;
		choose(1);
		assertEquals(2, questions.size());
		PotentialTable alarm = table(net.getNode("Alarm"));
		assertEquals("one average for all steps", 0.55f, alarm.getValue(0), 1e-6);
		assertEquals(0.55f, alarm.getValue(alarm.tableSize() - 2), 1e-6);
		assertNull("every table is up to date", NumericEdit.update(net, "Again", null));
		pane.undo();
		assertEquals("exactly", before, all());
		assertFalse("one step", pane.canUndo());
	}

	/** Found in the review: the average is over this node alone, wherever it stands among the parents, there and back. */
	@Test
	public void whatTheOtherParentsDoStays() throws Exception {
		Node night = add(new ProbabilisticNode(), "Night", "yes", "no", "dusk");
		fill(night, 0.5f, 0.25f, 0.25f);
		Node hot = net.getNode("Hot");
		Node first = add(new ProbabilisticNode(), "First", "on", "off");
		net.addEdge(new Edge(hot, first));
		net.addEdge(new Edge(night, first));
		Node last = add(new ProbabilisticNode(), "Last", "on", "off");
		net.addEdge(new Edge(night, last));
		net.addEdge(new Edge(hot, last));
		// the chance of "on" by night and by hot
		float[][] on = { { 0.9f, 0.8f }, { 0.3f, 0.2f }, { 0.6f, 0.1f } };
		for (int n = 0; n < 3; n++) {
			for (int h = 0; h < 2; h++) {
				table(first).setValue(2 * (h + 2 * n), on[n][h]);
				table(first).setValue(2 * (h + 2 * n) + 1, 1 - on[n][h]);
				table(last).setValue(2 * (n + 3 * h), on[n][h]);
				table(last).setValue(2 * (n + 3 * h) + 1, 1 - on[n][h]);
			}
		}
		pane.update();
		select("Hot");
		String before = all();
		choose(1);
		assertAverages(on, first, last, hot.getStatesSize());
		String number = all();

		// each step gets its own numbers, as in a table of one's own: the first ones as above, the others with "on" impossible
		int steps = hot.getStatesSize();
		float[][] own = new float[3][steps];
		for (int n = 0; n < 3; n++) {
			own[n][0] = on[n][0];
			for (int h = 0; h < steps; h++) {
				table(first).setValue(2 * (h + steps * n), own[n][h]);
				table(first).setValue(2 * (h + steps * n) + 1, 1 - own[n][h]);
				table(last).setValue(2 * (n + 3 * h), own[n][h]);
				table(last).setValue(2 * (n + 3 * h) + 1, 1 - own[n][h]);
			}
		}
		String typed = all();
		choose(0);
		assertAverages(own, first, last, 2);
		pane.undo();
		assertEquals(typed, all());
		assertFalse(number.equals(typed));
		pane.undo();
		assertEquals(2, hot.getStatesSize());
		assertEquals(before, all());
	}

	private static void assertAverages(float[][] on, Node first, Node last, int states) {
		for (int n = 0; n < on.length; n++) {
			double sum = 0;
			for (float each : on[n]) {
				sum += each;
			}
			for (int h = 0; h < states; h++) {
				assertEquals("first", sum / on[n].length, table(first).getValue(2 * (h + states * n)), 1e-6);
				assertEquals("last", sum / on[n].length, table(last).getValue(2 * (n + on.length * h)), 1e-6);
			}
		}
	}

	@Test
	public void aTypedNumberIsNamedBeforeItGoes() {
		Node added = click();
		choose(1);
		type("FIRST", "60");
		String before = all();
		choose(0);
		assertEquals(Arrays.asList("Give " + added.getName() + " states?\nThis takes away:\n\u2022 its scale and its distribution\n\n"
				+ "Undo brings everything back.\n[Keep the number] [Give it states]"), questions);
		assertEquals("states", type(added));
		pane.undo();
		assertEquals(before, all());
	}

	@Test
	public void aLongQuestionNamesFiveChildren() throws Exception {
		for (int i = 1; i <= 7; i++) {
			Node child = add(new ProbabilisticNode(), "Child" + i, "on", "off");
			net.addEdge(new Edge(net.getNode("Hot"), child));
			fill(child, 0.9f, 0.1f, 0.2f, 0.8f);
		}
		pane.update();
		select("Hot");
		answer = false;
		choose(1);
		assertTrue(questions.get(0), questions.get(0).contains("in Child4,") && questions.get(0).contains("\nAnd 3 more.\n"));
		assertFalse(questions.get(0).contains("Child5"));
	}

	/** Else the table is pushed together when the first node is selected. */
	@Test
	public void theBarKeepsItsHeight() {
		int before = numbers().getValues().getParent().getPreferredSize().height;
		select("Hot");
		assertEquals(before, numbers().getValues().getParent().getPreferredSize().height);
		assertTrue(before >= numbers().getValues().getPreferredSize().height);
	}

	/** Only the numbers in the table count: with a typed table the question comes, also for a node that was added here. */
	@Test
	public void aNewNodeWithATypedTableAsks() {
		Node added = click();
		fill(added, 0.4f, 0.6f);
		choose(1);
		assertEquals(1, questions.size());
	}

	@Test
	public void theStartingNumbersFollowUntilOneIsTyped() {
		Node added = click();
		choose(1);
		assertTrue(text("distributionHint").startsWith("These are starting numbers."));
		type("HIGHEST", "200");
		assertEquals("Real[0..200] truncate(normal(mean: 100, sd: 40), 0, 200)", type(added));
		type("HIGHEST", "abc");
		type("HIGHEST", "50");
		assertEquals("also after a mistake", "Real[0..50] truncate(normal(mean: 25, sd: 10), 0, 50)", type(added));
		type("FIRST", "30");
		assertEquals(" ", text("distributionHint"));
		type("HIGHEST", "100");
		assertEquals("Real[0..100] truncate(normal(mean: 30, sd: 10), 0, 100)", type(added));
		for (int i = 0; i < 4; i++) {
			pane.undo();
		}
		assertEquals("each field was one step", "Real[0..100] truncate(normal(mean: 50, sd: 20), 0, 100)", type(added));
		assertNothingAsked();
	}

	@Test
	public void numbersTypedLikeTheStartingOnesStay() {
		Node added = click();
		choose(1);
		type("FIRST", "51");
		type("FIRST", "50");
		type("HIGHEST", "200");
		assertEquals("Real[0..200] truncate(normal(mean: 50, sd: 20), 0, 200)", type(added));
	}

	@Test
	public void wrongTextStaysAndTheNetworkKeepsTheLastNumbers() {
		Node added = click();
		choose(1);
		String before = all();
		type("SECOND", "-3");
		assertEquals("! The standard deviation must be above 0.", text("distributionTitle"));
		assertEquals("Your text stays here, but it isn't used yet. Compiling waits until it is right.", text("distributionSentence"));
		assertEquals(CanvasPalette.current().warning(), ((JTextField) find("SECOND")).getClientProperty("JComponent.outline"));
		assertEquals(before, all());
		select("Hot");
		assertNull(find("SECOND"));
		assertTrue("it can't be calculated yet", numbers().showsUnfinished());
		assertEquals("and the node is shown again, with its text", "-3", text("SECOND"));
		type("SECOND", "3");
		assertNull(((JTextField) find("SECOND")).getClientProperty("JComponent.outline"));
		assertTrue(type(added).contains("sd: 3"));
		assertFalse(numbers().showsUnfinished());
	}

	@Test
	public void undoTakesWrongTextAway() {
		click();
		choose(1);
		type("FIRST", "60");
		type("SECOND", "x");
		pane.undo();
		assertEquals("50", text("FIRST"));
		assertEquals("20", text("SECOND"));
		assertFalse(numbers().showsUnfinished());
	}

	/** The buttons of the toolbar don't take the focus, so the text of the field has to be applied by itself. */
	@Test
	public void typedTextIsAppliedBeforeAnythingElseHappens() {
		Node added = click();
		choose(1);
		((JTextField) find("FIRST")).setText("60");
		assertFalse(numbers().showsUnfinished());
		assertTrue(type(added).contains("mean: 60"));
		((JTextField) find("FIRST")).setText("70");
		select("Hot");
		assertTrue(type(added).contains("mean: 70"));
		assertEquals("states", type(net.getNode("Hot")));
		select(added.getName());
		((JTextField) find("FIRST")).setText("80");
		pane.undo();
		assertTrue("undo takes back what was typed last", type(added).contains("mean: 70"));
		((JTextField) find("FIRST")).setText("90");
		window.applyTypedText(); // as before a file is written
		assertTrue(type(added).contains("mean: 90"));
	}

	@Test
	@SuppressWarnings("unchecked")
	public void theShapeAndWholeNumbers() {
		Node added = click();
		choose(1);
		JCheckBox whole = (JCheckBox) find("numberWhole");
		JComboBox<Shape> shape = (JComboBox<Shape>) find("distributionShape");
		assertFalse("a normal gives decimals", whole.isEnabled());
		shape.setSelectedItem(Shape.UNIFORM);
		assertEquals("Real[0..100] uniform(low: 0, high: 100)", type(added));
		whole.doClick();
		assertEquals("Int[0..100] uniform(low: 0, high: 100)", type(added));
		shape.setSelectedItem(Shape.NORMAL);
		assertEquals("grey, so it goes back", Shape.UNIFORM, shape.getSelectedItem());
		type("FIRST", "2.5");
		assertEquals("! Type a whole number.", text("distributionTitle"));
		type("FIRST", "3");
		type("UNIT", "kg");
		assertEquals("\u2713 Kept between 0 and 100 kg", text("distributionTitle"));
		assertEquals("kg", ((ProbabilisticNode) added).getNumericPart().getType().getUnit());
	}

	@Test
	public void aDecisionOrAUtilityNodeBelowRefuses() throws Exception {
		Node hot = net.getNode("Hot");
		Node decision = add(new DecisionNode(), "Cool", "go", "wait");
		Edge arc = new Edge(hot, decision);
		net.addEdge(arc);
		assertRefused("A decision can't use a number yet. Put a node with states between them.");
		net.removeEdge(arc);
		net.addEdge(new Edge(hot, add(new UtilityNode(), "Cost")));
		assertRefused("A utility node can't use a number yet. Put a node with states between them.");
	}

	/** Until piece 3 this was refused, because only the lines of a number could be marked. */
	@Test
	public void theLinesOfANodeWithStatesAreMarkedToo() {
		ProbabilisticNode alarm = (ProbabilisticNode) net.getNode("Alarm");
		ParentTypes types = ParentTypes.of(Collections.<String, NumericType>emptyMap(),
				Collections.singletonMap("Hot", Arrays.asList("yes", "no")));
		alarm.setNumericPart(NumericPart.discrete(
				NumericParser.discrete("case { Hot = yes -> on; else -> off }", Arrays.asList("on", "off"), types)));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Hot");
		String before = all();
		choose(1);
		assertEquals(1, questions.size());
		assertEquals(Collections.emptyList(), messages);
		assertTrue(numbers().showsUnfinished());
		select("Alarm");
		assertEquals("! The values of Hot have changed. Choose its condition again.", text("distributionTitle"));
		pane.undo();
		assertEquals(before, all());
		assertFalse(numbers().showsUnfinished());
	}

	private void assertRefused(String why) {
		pane.update();
		select("Hot");
		String before = all();
		choose(1);
		assertEquals(Arrays.asList("Nothing was changed: " + why), messages);
		assertEquals(Collections.emptyList(), questions);
		assertEquals(before, all());
		assertEquals(0, numbers().getValues().getSelectedIndex());
		assertFalse(pane.canUndo());
		messages.clear();
	}

	/** Load, below Hot, with this distribution on a scale without ends. */
	private ProbabilisticNode load(String text) throws Exception {
		ProbabilisticNode load = (ProbabilisticNode) add(new ProbabilisticNode(), "Load", "a");
		net.addEdge(new Edge(net.getNode("Hot"), load));
		ParentTypes types = ParentTypes.of(Collections.<String, NumericType>emptyMap(),
				Collections.singletonMap("Hot", Arrays.asList("yes", "no")));
		load.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text, NumericType.REAL, types),
				Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Load");
		return load;
	}

	private JTextArea area() {
		return (JTextArea) find("TEXT");
	}

	private void typeText(String text) {
		area().setText(text);
		area().getActionMap().get("apply").actionPerformed(null);
	}

	/** Until there were texts, such a number had its table here. */
	@Test
	public void aDistributionThatLinesCannotShowIsAText() throws Exception {
		ProbabilisticNode load = load("case { Hot = yes or Hot = no -> normal(1, 1); else -> normal(0, 1) }");
		assertNull(find("FIRST"));
		assertNull(find("calculatedLine"));
		assertEquals("case {\n  Hot = yes or Hot = no -> normal(mean: 1, sd: 1);\n  else -> normal(mean: 0, sd: 1)\n}", area().getText());
		assertFalse(find("asLines").isEnabled());
		assertEquals("The lines are off, because they can't show \u201cor\u201d.", text("distributionHint"));
		typeText(area().getText().replace(" or Hot = no", ""));
		assertEquals("Real case { Hot = yes -> normal(mean: 1, sd: 1); else -> normal(mean: 0, sd: 1) }", type(load));
		assertEquals(" ", text("distributionHint"));
		press("asLines");
		assertEquals("1", text("FIRST"));
		assertEquals("0", text("FIRST1"));
		choose(0);
		assertEquals(1, questions.size());
		assertEquals("states", type(load));
		assertEquals("a column for each state of Hot", 4, table(load).tableSize());
	}

	/** Looking at the other side changes nothing, and the choice stays with the node. */
	@Test
	public void theTextIsTheSameDistribution() throws Exception {
		ProbabilisticNode load = load("case { Hot = yes -> normal(1, 1); else -> normal(0, 1) }");
		String before = all();
		boolean undo = pane.canUndo();
		press("asText");
		assertNull(find("FIRST"));
		assertEquals(before, all());
		assertEquals("no step to undo", undo, pane.canUndo());
		typeText("normal(3, 2)");
		assertEquals("Real normal(mean: 3, sd: 2)", type(load));
		assertEquals("normal(mean: 3, sd: 2)", area().getText());
		select("Hot");
		select("Load");
		assertEquals("normal(mean: 3, sd: 2)", area().getText());
		pane.undo();
		assertEquals(before, all());
		assertTrue(area().getText().startsWith("case {\n  Hot = yes"));
		press("asLines");
		assertEquals("1", text("FIRST"));
		assertNothingAsked();
	}

	/** The text stays with its node while the network keeps the last good numbers. */
	@Test
	public void aWrongTextStaysAndSaysWhere() throws Exception {
		ProbabilisticNode load = load("normal(1, 1)");
		String before = type(load);
		press("asText");
		typeText("case { Hot = yse -> normal(1, 1); else -> normal(0, 1) }");
		assertEquals("! Hot has no state called yse.", text("distributionTitle"));
		assertEquals(before, type(load));
		assertFalse(find("asLines").isEnabled());
		assertNotNull(((JComponent) SwingUtilities.getAncestorOfClass(JScrollPane.class, area())).getClientProperty("JComponent.outline"));
		select("Hot");
		select("Load");
		assertTrue(area().getText().contains("yse"));
		assertTrue(numbers().showsUnfinished());
		assertEquals("the caret is at the word", 13, area().getCaretPosition());
		press("distributionCorrect");
		assertTrue(type(load).contains("Hot = yes -> normal(mean: 1, sd: 1)"));
		assertTrue(find("asLines").isEnabled());
		typeText("normal(1, 1");
		assertEquals("! Something is missing at the end of the text.", text("distributionTitle"));
		typeText("normal(Hto, 1)");
		assertEquals("Hto isn't a node that Load depends on. The text can use: Hot. Compiling waits until it is right.", text("distributionSentence"));
	}

	private int[] underlined() {
		return Arrays.stream(area().getHighlighter().getHighlights()).flatMapToInt(each -> IntStream.of(each.getStartOffset(), each.getEndOffset()))
				.toArray();
	}

	/** What ⌘Z or Ctrl+Z does while the text has the focus: null if it isn't the text's own key now. */
	private ActionListener inText(EditMenu.Command command) {
		return area().getActionForKeyStroke(command.getAccelerator());
	}

	@Test
	public void theWrongPartOfTheTextIsUnderlined() throws Exception {
		load("normal(1, 1)");
		press("asText");
		assertArrayEquals(new int[0], underlined());
		typeText("case { Hot = yse -> normal(1, 1); else -> normal(0, 1) }");
		assertArrayEquals(new int[] {13, 16}, underlined());
		typeText("normal(1) + ) 1\n+ 2");
		assertEquals("to the end of the line", 15, underlined()[1]);
		typeText("\n  normal(1, 1");
		assertArrayEquals("the last word, also after empty space", new int[] {13, 14}, underlined());
		typeText("normal(1, 1)");
		assertArrayEquals(new int[0], underlined());
	}

	@Test
	public void typingInTheTextIsTakenBackBeforeTheNetwork() throws Exception {
		ProbabilisticNode load = load("normal(1, 1)");
		press("asText");
		typeText("normal(2, 1)");
		assertNull("a text that is used has no steps; the key is the network's", inText(EditMenu.Command.UNDO));
		String used = area().getText();
		area().setCaretPosition(used.length());
		write(area(), " one two");
		inText(EditMenu.Command.UNDO).actionPerformed(null);
		assertEquals("a word at once", used + " one ", area().getText());
		assertNull("nobody typed, so no names", names());
		area().getActionMap().get("apply").actionPerformed(null);
		assertEquals("it can't be read, and stays", used + " one ", area().getText());
		assertTrue(type(load).contains("mean: 2"));
		inText(EditMenu.Command.UNDO).actionPerformed(null);
		inText(EditMenu.Command.UNDO).actionPerformed(null);
		assertEquals("also after it was said to be wrong", used, area().getText());
		assertNull(inText(EditMenu.Command.UNDO));
		for (int i = 0; i < 3; i++) {
			inText(EditMenu.Command.REDO).actionPerformed(null);
		}
		assertEquals(used + " one two", area().getText());
		assertNull(inText(EditMenu.Command.REDO));
		area().select(0, area().getText().length());
		write(area(), "xy");
		inText(EditMenu.Command.UNDO).actionPerformed(null);
		assertEquals("what is replaced comes back in one step", used + " one two", area().getText());
		assertTrue("the network didn't change", type(load).contains("mean: 2"));
	}

	@Test
	public void thePanelFollowsTheCaret() throws Exception {
		load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		press("asText");
		JViewport seen = (JViewport) SwingUtilities.getAncestorOfClass(JViewport.class,
				SwingUtilities.getAncestorOfClass(JScrollPane.class, area()));
		JComponent inside = (JComponent) seen.getView();
		seen.getParent().setSize(700, 120); // lower than the text
		layOut(seen.getParent());
		layOut(seen.getParent());
		area().setCaretPosition(0);
		area().setCaretPosition(area().getText().length());
		Rectangle caret = SwingUtilities.convertRectangle(area(), area().modelToView(area().getCaretPosition()), inside);
		assertTrue(seen.getViewRect() + " " + caret, seen.getViewRect().y > 0
				&& caret.y >= seen.getViewRect().y && caret.y + caret.height <= seen.getViewRect().y + seen.getViewRect().height);
	}

	private JList<?> names() {
		return (JList<?>) find(window.getRootPane().getLayeredPane(), "names");
	}

	/** Types each letter, as the keyboard does. */
	private static void write(JTextComponent field, String text) {
		for (String letter : text.split("")) {
			field.replaceSelection(letter);
		}
	}

	private static boolean key(Component field, int code) {
		KeyEvent event = new KeyEvent(field, KeyEvent.KEY_PRESSED, 0, 0, code, KeyEvent.CHAR_UNDEFINED);
		for (KeyListener each : field.getKeyListeners()) {
			each.keyPressed(event);
		}
		return event.isConsumed();
	}

	@Test
	public void namesAreOfferedInTheWindow() throws Exception {
		ProbabilisticNode load = load("normal(1, 1)");
		press("asText");
		area().setText("");
		assertNull("only typing opens it", names());
		write(area(), "case { h");
		assertEquals(1, names().getModel().getSize());
		assertEquals("a screen reader hears it from the field", "Names that fit: Hot, 1 of 1", area().getAccessibleContext().getAccessibleDescription());
		assertTrue("Enter puts the name in", key(area(), KeyEvent.VK_ENTER));
		assertNull(names());
		assertEquals("case { Hot", area().getText());
		write(area(), " = ");
		write(area(), "y");
		assertFalse("Swing leaves Tab to the list", area().getFocusTraversalKeysEnabled());
		assertTrue("Tab too", key(area(), KeyEvent.VK_TAB));
		assertEquals("case { Hot = yes", area().getText());
		assertTrue(area().getFocusTraversalKeysEnabled());
		assertFalse("without a list the keys do what they always do", key(area(), KeyEvent.VK_TAB));
		write(area(), " -> normal(1, 1); else -> normal(5, 1) } // n");
		assertNull("nothing begins like that", names());
		area().setText("case { ");
		write(area(), "h");
		assertTrue(key(area(), KeyEvent.VK_ESCAPE));
		assertNull(names());
		assertEquals("case { h", area().getText());
		write(area(), "o");
		assertNotNull("the next letter opens it again", names());
		area().setCaretPosition(0);
		assertNull("the caret went elsewhere", names());
		area().setText("case { ");
		write(area(), "hot");
		typeText("case { Hot = yes -> normal(1, 1); else -> normal(5, 1) }");
		assertTrue(type(load).contains("mean: 5"));
	}

	@Test
	public void theListGoesAwayWithoutAKey() {
		CaseLines lines = CaseLines.starting(Locale.ENGLISH).withParents(Arrays.asList(CaseLines.Parent.number("Load", null, NumericType.REAL),
				CaseLines.Parent.number("Load_2", null, NumericType.REAL)));
		JRootPane root = new JRootPane();
		JTextArea field = new JTextArea();
		root.getContentPane().add(field);
		NamesList.offer(field, (typed, caret) -> lines.getNames(CaseLines.Field.TEXT, typed, caret));
		write(field, "loa");
		assertTrue(key(field, KeyEvent.VK_ENTER));
		assertEquals("Load", field.getText());
		field.setText("");
		write(field, "Load");
		assertNotNull("Load_2 fits too", find(root.getLayeredPane(), "names"));
		assertFalse("the first one is there, so Enter starts a new line at once", key(field, KeyEvent.VK_ENTER));
		assertNull(find(root.getLayeredPane(), "names"));
		write(field, " + l");
		Component list = find(root.getLayeredPane(), "names");
		click(list);
		assertNotNull("a click on the list itself isn't one elsewhere", find(root.getLayeredPane(), "names"));
		click(root.getContentPane());
		assertNull("an empty place", find(root.getLayeredPane(), "names"));
	}

	/** Swing's own listeners for the whole program hear of it, as of a real click; the component doesn't. */
	private static void click(Component at) {
		MouseEvent press = new MouseEvent(at, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false);
		for (AWTEventListener each : Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.MOUSE_EVENT_MASK)) {
			each.eventDispatched(press);
		}
	}

	private void press(String button) {
		((AbstractButton) find(button)).doClick();
	}

	@SuppressWarnings("unchecked")
	private void pick(String list, Object value) {
		((JComboBox<Object>) find(window.getRootPane().getLayeredPane(), list)).setSelectedItem(value);
	}

	private void pressInList(String button) {
		((AbstractButton) find(window.getRootPane().getLayeredPane(), button)).doClick();
	}

	@Test
	public void eachCaseHasALine() throws Exception {
		ProbabilisticNode load = load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		assertEquals("Hot = yes", ((JButton) find("lineWhen")).getText());
		assertEquals("95 10 70 5", text("FIRST") + " " + text("SECOND") + " " + text("FIRST1") + " " + text("SECOND1"));
		assertEquals("1 case, 1 case", text("lineUsed") + ", " + text("lineUsed1"));
		assertTrue(text("distributionHint").startsWith("The first line that matches is used."));
		type("FIRST1", "72");
		assertEquals("Real case { Hot = yes -> normal(mean: 95, sd: 10); else -> normal(mean: 72, sd: 5) }", type(load));
		pane.undo();
		assertEquals("70", text("FIRST1"));
		press("removeLine");
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		assertNull("one line needs no conditions", find("lineWhen"));
		pane.undo();
		assertEquals("Hot = yes", ((JButton) find("lineWhen")).getText());
		assertNothingAsked();
	}

	@Test
	public void aNewLineIsMadeAndMoved() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		float[] before = table(load).getValues().clone();
		press("addCase");
		assertArrayEquals("nothing changes yet", before, table(load).getValues(), 0);
		press("addCase");
		assertEquals("Hot = yes, Hot = no", ((JButton) find("lineWhen")).getText() + ", " + ((JButton) find("lineWhen1")).getText());
		assertEquals("never used", text("lineUsed2"));
		type("FIRST1", "90");
		DistributionPanel panel = (DistributionPanel) SwingUtilities.getAncestorOfClass(DistributionPanel.class, find("FIRST1"));
		for (java.awt.event.FocusListener each : find("FIRST1").getFocusListeners()) {
			each.focusGained(new java.awt.event.FocusEvent(find("FIRST1"), java.awt.event.FocusEvent.FOCUS_GAINED));
		}
		panel.getActionMap().get(panel.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
				.get(KeyStroke.getKeyStroke("alt UP"))).actionPerformed(null);
		assertEquals("Real case { Hot = no -> normal(mean: 90, sd: 5); Hot = yes -> normal(mean: 70, sd: 5); else -> normal(mean: 70, sd: 5) }",
				type(load));
		assertEquals("90", text("FIRST"));
		for (int i = 0; i < 4; i++) {
			pane.undo();
		}
		assertEquals("each was one step", "Real normal(mean: 70, sd: 5)", type(load));
	}

	@Test
	public void theListChangesTheConditions() throws Exception {
		ProbabilisticNode load = load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		net.addEdge(new Edge(load, heat));
		pane.update();
		press("lineWhen");
		pick("conditionState0", "no");
		pressInList("conditionDone");
		assertTrue(type(load), type(load).startsWith("Real case { Hot = no ->"));
		assertNull("it closes", find(window.getRootPane().getLayeredPane(), "conditions"));
		press("lineWhen");
		pick("conditionTest0", Relation.IS_NOT);
		pressInList("conditionAnd");
		pressInList("conditionRemove1");
		pressInList("conditionDone");
		assertEquals("Hot \u2260 no", ((JButton) find("lineWhen")).getText());

		select("Heat");
		choose(1);
		press("addCase");
		assertEquals("Load below 0", ((JButton) find("lineWhen")).getText());
		press("lineWhen");
		pick("conditionTest0", Relation.BETWEEN);
		assertEquals("the number goes along, to its own end", "0",
				((JTextField) find(window.getRootPane().getLayeredPane(), "conditionHigh0")).getText());
		assertEquals("", ((JTextField) find(window.getRootPane().getLayeredPane(), "conditionLow0")).getText());
		((JTextField) find(window.getRootPane().getLayeredPane(), "conditionLow0")).setText("80");
		((JTextField) find(window.getRootPane().getLayeredPane(), "conditionHigh0")).setText("90");
		assertFalse("what is typed there counts too", numbers().showsUnfinished());
		assertEquals("Load between 80 and 90", ((JButton) find("lineWhen")).getText());
		assertTrue(type(heat), type(heat).contains("case { Load >= 80 and Load < 90 ->"));
		assertEquals("part of 1 case", text("lineUsed"));
		press("lineWhen");
		pick("conditionTest0", Relation.BELOW);
		((JTextField) find(window.getRootPane().getLayeredPane(), "conditionHigh0")).setText("x");
		pressInList("conditionDone");
		assertEquals("! Type a number.", text("distributionTitle"));
		assertNotNull(((JButton) find("lineWhen")).getClientProperty("JComponent.outline"));
		assertTrue("the network keeps the last one", type(heat).contains("case { Load >= 80 and Load < 90 ->"));
	}

	/** Count below 2.5 has a meaning for whole numbers too: such a file isn't wrong, and its other lines can be changed. */
	@Test
	public void aConditionOnWholeNumbersCanLieBetweenTwo() throws Exception {
		ProbabilisticNode count = load("uniform(0, 5)");
		NumericType whole = NumericType.parse("Int[0..5]");
		count.setNumericPart(NumericPart.numeric(whole, NumericParser.numeric("uniform(0, 5)", whole,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap())),
				Collections.<Double>emptyList(), 6));
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on");
		net.addEdge(new Edge(count, heat));
		ParentTypes types = ParentTypes.of(Collections.singletonMap("Load", whole), Collections.<String, List<String>>emptyMap());
		heat.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(
				"case { Load < 2.5 -> normal(1, 1); else -> normal(9, 1) }", NumericType.REAL, types), Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Heat");
		assertEquals("Load below 2.5", ((JButton) find("lineWhen")).getText());
		assertFalse(text("distributionTitle"), text("distributionTitle").startsWith("!"));
		type("FIRST1", "8");
		assertTrue(type(heat), type(heat).contains("else -> normal(mean: 8, sd: 1)"));
		assertFalse(numbers().showsUnfinished());
	}

	@Test
	public void aSentenceHasTheNewNameOfTheNode() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		net.addEdge(new Edge(load, heat));
		pane.update();
		select("Heat");
		choose(1);
		type("FIRST", "2 * Laod");
		assertTrue(text("distributionSentence"), text("distributionSentence").contains("Heat depends on"));
		heat.setName("Warmth");
		numbers().nameChanged();
		assertTrue(text("distributionSentence"), text("distributionSentence").contains("Warmth depends on"));
	}

	private static final String THREE = "case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }";

	/** A node that comes back with Undo is the last one of the network. */
	private static String inOrder(String all) {
		return Arrays.stream(all.split("\n")).sorted().collect(java.util.stream.Collectors.joining("\n"));
	}

	/** Hot goes away: its line stays for the user, and the network goes on with the other one. */
	@Test
	public void linesStayMarkedWhenANodeAboveIsDeleted() throws Exception {
		ProbabilisticNode load = load(THREE);
		String before = inOrder(all());
		select("Hot");
		pane.deleteSelection();
		assertNothingAsked();
		assertNull(net.getNode("Hot"));
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		select("Load");
		assertEquals("95 70", text("FIRST") + " " + text("FIRST1"));
		assertEquals("! A line names Hot, but this node doesn't depend on it.", text("distributionTitle"));
		assertEquals("The network goes on without the marked lines. Compiling waits until they are right.", text("distributionSentence"));
		assertEquals("Removes the line \u201cHot = yes\u201d.", ((JButton) find("distributionCorrect")).getToolTipText());
		assertEquals("Removes the line \u201cHot = yes\u201d.",
				((JButton) find("distributionCorrect")).getAccessibleContext().getAccessibleDescription());
		assertTrue("the line that is left has its picture", find("curves").isVisible());
		assertTrue("Compile waits", numbers().showsUnfinished());
		String after = inOrder(all());

		pane.undo();
		assertEquals(before, inOrder(all()));
		select("Load");
		assertFalse(numbers().showsUnfinished());
		assertFalse(text("distributionTitle"), text("distributionTitle").startsWith("!"));
		pane.redo();
		assertEquals(after, inOrder(all()));
		select("Load");
		assertTrue("the marks come back", numbers().showsUnfinished());

		assertEquals("Remove this line", ((JButton) find("distributionCorrect")).getText());
		press("distributionCorrect");
		assertFalse(numbers().showsUnfinished());
		assertNull(find("FIRST1"));
		assertEquals("70", text("FIRST"));
		pane.undo();
		assertEquals("undo brings the node and the line back", before, inOrder(all()));
		select("Load");
		assertFalse(numbers().showsUnfinished());
	}

	/** Draws an arc with the tool, as a drag on the canvas does. */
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

	private boolean isOutlined(String name) {
		return ((JComponent) find(window.getRootPane().getLayeredPane(), name)).getClientProperty("JComponent.outline") != null;
	}

	/** Nothing in the panel of Alarm shows that Load needs something, so the status line does. */
	@Test
	public void theStatusLineOffersTheMarkedLines() throws Exception {
		load(THREE);
		JButton show = (JButton) find("statusOffer");
		assertFalse(show.isVisible());
		select("Hot");
		pane.deleteSelection();
		select("Alarm");
		assertTrue(show.isVisible());
		assertEquals("The distribution of Load needs correcting now.", show.getAccessibleContext().getAccessibleDescription());
		show.doClick();
		assertEquals("Load", window.getTableOwner().getName());
		press("distributionCorrect");
		assertFalse("done", show.isVisible());
		pane.undo();
		assertFalse(show.isVisible());
		pane.redo();
		assertTrue(show.isVisible());
		pane.undo();
		assertFalse("the node is back", show.isVisible());
	}

	/** The step that makes states of a number takes its marked lines along, so Undo has to bring them back. */
	@Test
	public void undoOfStatesBringsTheMarkedLinesBack() throws Exception {
		ProbabilisticNode load = load(THREE);
		select("Hot");
		pane.deleteSelection();
		select("Load");
		String marked = text("distributionTitle");
		assertTrue(marked, marked.startsWith("! "));
		answer = true;
		choose(0);
		assertFalse(NumericNodes.isNumber(load));
		assertFalse("states have no lines", ((JButton) find("statusOffer")).isVisible());
		pane.undo();
		assertTrue(NumericNodes.isNumber(load));
		select("Load");
		assertEquals(marked, text("distributionTitle"));
		assertTrue(((JButton) find("statusOffer")).isVisible());
		assertTrue("Compile waits", numbers().showsUnfinished());
		pane.redo();
		assertFalse(numbers().showsUnfinished());
		assertFalse(((JButton) find("statusOffer")).isVisible());
		pane.undo();
		pane.undo();
		assertFalse("Hot is back", numbers().showsUnfinished());
	}

	/** The status line never names a node that is gone, or a name from before. */
	@Test
	public void theStatusLineFollowsTheMarkedNode() throws Exception {
		load(THREE);
		JButton show = (JButton) find("statusOffer");
		select("Hot");
		pane.deleteSelection();
		assertTrue(show.isVisible());
		select("Load");
		pane.deleteSelection();
		assertFalse("the marked node is gone", show.isVisible());
		pane.undo();
		assertTrue(show.isVisible());
		select("Load");
		pane.recordingNodeEdit(net.getNode("Load"), "renameEdit", () -> net.getNode("Load").setName("Weight"));
		assertEquals("The distribution of Weight needs correcting now.", show.getAccessibleContext().getAccessibleDescription());
		pane.undo();
		assertEquals("The distribution of Load needs correcting now.", show.getAccessibleContext().getAccessibleDescription());
		pane.redo();
		assertEquals("The distribution of Weight needs correcting now.", show.getAccessibleContext().getAccessibleDescription());
	}

	/** A condition whose node went away can be chosen again, or be taken out alone. */
	@Test
	public void theConditionThatIsWrongIsOutlined() throws Exception {
		ProbabilisticNode load = load(THREE);
		add(new ProbabilisticNode(), "Cold", "yes", "no");
		net.addEdge(new Edge(net.getNode("Cold"), load));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Load");
		press("lineWhen");
		pressInList("conditionAnd");
		pressInList("conditionDone");
		assertTrue(type(load), type(load).contains("Hot = yes and Cold = yes"));
		select("Hot");
		answer = true;
		choose(1);
		select("Load");
		press("lineWhen");
		assertTrue("Hot is a number now", isOutlined("conditionHigh0"));
		assertFalse(isOutlined("conditionState1"));
		pressInList("conditionDone");
		assertEquals("nothing was chosen", "! The values of Hot have changed. Choose its condition again.", text("distributionTitle"));
		pane.undo();
		select("Hot");
		pane.deleteSelection();
		select("Load");
		press("lineWhen");
		assertTrue(isOutlined("conditionNode0"));
		pressInList("conditionRemove0");
		pressInList("conditionDone");
		assertEquals("Real case { Cold = yes -> normal(mean: 95, sd: 10); else -> normal(mean: 70, sd: 5) }", type(load));
		assertFalse(numbers().showsUnfinished());
	}

	/** The marks and the status line say enough, and Undo is there. */
	@Test
	public void noQuestionWhereOnlyLinesAreMarked() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		Node added = click();
		net.addEdge(new Edge(added, load));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Load");
		press("addCase");
		press("lineWhen");
		pick("conditionNode0", added.getName());
		pressInList("conditionDone");
		assertTrue(type(load), type(load).contains(added.getName() + " = "));
		select(added.getName());
		choose(1);
		assertNothingAsked();
		assertTrue(NumericNodes.isNumber(added));
		assertTrue(((JButton) find("statusOffer")).isVisible());
	}

	private Edge arcToLoad() {
		return net.getEdges().stream().filter(each -> each.getDestinationNode().getName().equals("Load")).findFirst().get();
	}

	/** Without the arc the line is marked, and with it again it is right and used, without a click in the panel. */
	@Test
	public void theLinesOfAnArcThatIsDeletedAndDrawnAgain() throws Exception {
		ProbabilisticNode load = load(THREE);
		String lines = type(load);
		String before = all();
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		Edge arc = arcToLoad();
		for (Component each : pane.getComponents()) {
			if (each instanceof UShapeLine && ((UShapeLine) each).getEdge() == arc) {
				((UShapeLine) each).setState(UShape.STATE_SELECTED, null);
			}
		}
		pane.deleteSelection();
		assertEquals(Collections.emptyList(), messages);
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		assertTrue(numbers().showsUnfinished());
		String without = all();
		draw("Hot", "Load");
		assertEquals(lines, type(load));
		assertFalse(numbers().showsUnfinished());
		assertEquals(before, all());
		pane.undo();
		assertEquals(without, all());
		assertTrue(numbers().showsUnfinished());
		pane.undo();
		assertEquals(before, all());
		assertFalse(numbers().showsUnfinished());
	}

	@Test
	public void theLinesOfAnArcThatIsTurned() throws Exception {
		ProbabilisticNode load = load(THREE);
		String before = all();
		pane.turnArc(arcToLoad());
		assertEquals(Collections.emptyList(), messages);
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		assertTrue(numbers().showsUnfinished());
		pane.undo();
		assertEquals(before, all());
		assertFalse(numbers().showsUnfinished());
	}

	@Test
	public void theLinesOfANodeThatIsCut() throws Exception {
		ProbabilisticNode load = load(THREE);
		String before = inOrder(all());
		select("Hot");
		pane.cutSelection();
		assertEquals(Collections.emptyList(), messages);
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		assertTrue(numbers().showsUnfinished());
		assertEquals("Load", window.getTableOwner().getName());
		pane.undo();
		assertEquals(before, inOrder(all()));
		assertFalse(numbers().showsUnfinished());
	}

	/** A correction that changes the network is a step of its own, and undoing it brings the marks back. */
	@Test
	public void undoOfACorrectionBringsTheMarksBack() throws Exception {
		ProbabilisticNode load = load(THREE);
		pane.recordingNodeEdit(net.getNode("Hot"), "removeStateEdit", () -> net.getNode("Hot").removeLastState());
		assertEquals("yes is still there", "Real case { Hot = yes -> normal(mean: 95, sd: 10); else -> normal(mean: 70, sd: 5) }", type(load));
		pane.undo();
		load.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric("case { Hot = no -> normal(95, 10); else -> normal(70, 5) }",
				NumericType.REAL, ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.singletonMap("Hot", Arrays.asList("yes", "no")))),
				Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.recordingNodeEdit(net.getNode("Hot"), "removeStateEdit", () -> net.getNode("Hot").removeLastState());
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		select("Load");
		assertEquals("! A line names the state no, but Hot doesn't have it.", text("distributionTitle"));
		press("lineWhen");
		assertTrue("this is what is wrong", isOutlined("conditionState0"));
		pick("conditionState0", "yes");
		assertFalse(isOutlined("conditionState0"));
		pressInList("conditionDone");
		assertEquals("Real case { Hot = yes -> normal(mean: 95, sd: 10); else -> normal(mean: 70, sd: 5) }", type(load));
		assertFalse(numbers().showsUnfinished());
		pane.undo();
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		assertTrue(numbers().showsUnfinished());
		assertEquals("! A line names the state no, but Hot doesn't have it.", text("distributionTitle"));
	}

	@Test
	public void linesStayMarkedWhenStatesBecomeANumber() throws Exception {
		ProbabilisticNode load = load(THREE);
		String before = all();
		select("Hot");
		answer = true;
		choose(1);
		assertTrue(questions.toString(), questions.toString().contains("\nThe lines of Load that use Hot stay, marked, until you correct them.\n"));
		assertEquals("Real normal(mean: 70, sd: 5)", type(load));
		select("Load");
		assertEquals("! The values of Hot have changed. Choose its condition again.", text("distributionTitle"));
		pane.undo();
		assertEquals(before, all());
		select("Load");
		assertFalse(numbers().showsUnfinished());
	}

	/** The last line can't go away, so its formula is the user's to correct. A text has no lines to take away. */
	@Test
	public void theLastLineAndATextGetStartingNumbers() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		Edge arc = new Edge(load, heat);
		net.addEdge(arc);
		pane.update();
		select("Heat");
		choose(1);
		type("FIRST", "2 * Load");
		String before = inOrder(all());
		select("Load");
		pane.deleteSelection();
		assertEquals(Collections.emptyList(), messages);
		assertEquals("Real[0..100] truncate(normal(mean: 50, sd: 20), 0, 100)", type(heat));
		select("Heat");
		assertEquals("2 * Load", text("FIRST"));
		assertEquals("! A name in the formula isn't known.", text("distributionTitle"));
		assertEquals("Load isn't a node that Heat depends on. Compiling waits until this is right.", text("distributionSentence"));
		assertFalse("nothing to take away", find("distributionCorrect").isVisible());
		assertEquals("as wide as before, for its formula", 14, ((JTextField) find("FIRST")).getColumns());
		assertFalse("no picture of numbers that stand in for the user's", find("curves").isVisible());
		pane.undo();
		assertEquals(before, inOrder(all()));
		select("Heat");
		press("asText");
		select("Load");
		pane.deleteSelection();
		select("Heat");
		assertTrue(area().getText(), area().getText().contains("2 * Load"));
		assertTrue(numbers().showsUnfinished());
	}

	/** An arc to a number changes nothing by itself; the panel says so until a line or a formula uses the node. */
	@Test
	public void aNewNodeAboveIsNotUsedYet() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		assertEquals("Hot isn't used yet.", text("distributionHint"));
		add(new ProbabilisticNode(), "Cold", "yes", "no");
		net.addEdge(new Edge(net.getNode("Cold"), load));
		pane.update();
		select("Load");
		assertEquals("Not used yet: Hot, Cold.", text("distributionHint"));
		press("asText");
		assertTrue(text("distributionHint"), text("distributionHint").startsWith("Not used yet: Hot, Cold."));
		press("asLines");
		press("addCase");
		assertEquals("Cold isn't used yet. The first line that matches is used. Drag a line to move it.", text("distributionHint"));
	}

	/** Undo of an edit elsewhere has nothing to do with a text that was corrected since. */
	@Test
	public void aCorrectedTextDoesNotComeBackWithAnotherEdit() throws Exception {
		ProbabilisticNode load = load(THREE);
		String before = all();
		type("FIRST1", "x");
		pane.recordingNodeEdit(net.getNode("Alarm"), "renameEdit", () -> net.getNode("Alarm").setName("Bell"));
		assertTrue(numbers().showsUnfinished());
		assertEquals("x", text("FIRST1"));
		type("FIRST1", "60");
		assertTrue(type(load).contains("mean: 60"));
		pane.undo();
		pane.undo();
		assertEquals(before, all());
		assertFalse(numbers().showsUnfinished());
		select("Load");
		assertEquals("70", text("FIRST1"));
	}

	/** A name changes in an unfinished text too, and the text doesn't get lost. */
	@Test
	public void unfinishedTextFollowsANewName() throws Exception {
		ProbabilisticNode load = load(THREE);
		type("FIRST1", "x");
		pane.recordingNodeEdit(net.getNode("Hot"), "renameEdit", () -> net.getNode("Hot").setName("Warm"));
		select("Load");
		assertEquals("x", text("FIRST1"));
		assertEquals("Warm = yes", ((JButton) find("lineWhen")).getText());
		assertTrue(numbers().showsUnfinished());
		assertTrue(type(load).contains("Warm = yes"));
		pane.undo();
		select("Load");
		assertEquals("x Hot = yes", text("FIRST1") + " " + ((JButton) find("lineWhen")).getText());
		assertTrue(numbers().showsUnfinished());
		pane.redo();
		select("Load");
		assertEquals("x Warm = yes", text("FIRST1") + " " + ((JButton) find("lineWhen")).getText());
		type("FIRST1", "60");
		assertFalse(numbers().showsUnfinished());
		press("asText");
		typeText("case { Warm = yes -> normal(1, 1; else -> normal(0, 1) }");
		pane.recordingNodeEdit(net.getNode("Warm"), "renameStateEdit", () -> net.getNode("Warm").setStateAt("very much", 0));
		select("Load");
		assertEquals("case { Warm = `very much` -> normal(1, 1; else -> normal(0, 1) }", area().getText());
		assertTrue(numbers().showsUnfinished());
	}

	/** A label doesn't take the focus, and the list doesn't move along with the lines. */
	@Test
	public void aClickElsewhereOrAMoveClosesTheList() throws Exception {
		ProbabilisticNode load = load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		press("lineWhen");
		pick("conditionState0", "no");
		mousePressed(find(window.getRootPane().getLayeredPane(), "conditionDone"));
		assertNotNull("not for a click inside", find(window.getRootPane().getLayeredPane(), "conditions"));
		mousePressed(find("distributionTitle"));
		assertNull(find(window.getRootPane().getLayeredPane(), "conditions"));
		assertTrue("it applies: " + type(load), type(load).startsWith("Real case { Hot = no ->"));

		press("lineWhen");
		pick("conditionState0", "yes");
		Component when = find("lineWhen");
		when.setLocation(when.getX(), when.getY() - 5);
		when.dispatchEvent(new HierarchyEvent(when, HierarchyEvent.ANCESTOR_MOVED, when.getParent(), when.getParent().getParent()));
		handleWaiting();
		assertNull(find(window.getRootPane().getLayeredPane(), "conditions"));
		assertTrue(type(load), type(load).startsWith("Real case { Hot = yes ->"));
	}

	private static void mousePressed(Component on) {
		on.dispatchEvent(new MouseEvent(on, MouseEvent.MOUSE_PRESSED, 0, 0, 1, 1, 1, false, MouseEvent.BUTTON1));
		handleWaiting(); // it closes after the click
	}

	/** Handles what waits in the queue, in this thread. */
	private static void handleWaiting() {
		SecondaryLoop loop = Toolkit.getDefaultToolkit().getSystemEventQueue().createSecondaryLoop();
		SwingUtilities.invokeLater(loop::exit);
		loop.enter();
	}

	/** The picture shows what the network uses, and stays while a text is wrong. */
	@Test
	public void thePictureFollowsTheNetwork() throws Exception {
		load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		assertEquals("Hot = yes: average 95; Otherwise: average 70", heard("curves"));
		assertFalse("no formula", find("curvesAt").isVisible());
		type("FIRST1", "80");
		assertEquals("Hot = yes: average 95; Otherwise: average 80", heard("curves"));
		type("FIRST1", "x");
		assertEquals("Hot = yes: average 95; Otherwise: average 80", heard("curves"));
		pane.undo();
		assertEquals("Hot = yes: average 95; Otherwise: average 70", heard("curves"));
	}

	/** In Portuguese, the button for a comma puts in a number that is accepted, and the network has the number that was meant. */
	@Test
	public void theButtonForACommaIsAccepted() throws Exception {
		Locale before = Locale.getDefault();
		Locale.setDefault(new Locale("pt", "BR"));
		try {
			ProbabilisticNode load = load("normal(70, 5)");
			type("FIRST", "14,125 * 2");
			press("distributionCorrect");
			assertEquals("Real normal(mean: 14.125 * 2, sd: 5)", type(load));
			type("FIRST", "1,000 + 2");
			press("distributionCorrect");
			assertEquals("Real normal(mean: 1 + 2, sd: 5)", type(load));
			assertFalse(find("distributionCorrect").isVisible());
			type("FIRST", "14.125 * 2");
			assertEquals("refused", "Real normal(mean: 1 + 2, sd: 5)", type(load));
			assertFalse("both readings are possible", find("distributionCorrect").isVisible());
			type("FIRST", "14.1250 * 2");
			assertEquals("Real normal(mean: 14.125 * 2, sd: 5)", type(load));
		} finally {
			Locale.setDefault(before);
		}
	}

	/** With more lines than curves, the line that gets the focus has its curve, and its numbers move it. */
	@Test
	public void theLineThatTheUserIsInHasItsCurve() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		net.addEdge(new Edge(load, heat));
		StringBuilder text = new StringBuilder("case { ");
		for (int i = 1; i < 6; i++) {
			text.append("Load < ").append(10 * i).append(" -> normal(").append(i).append(", 1); ");
		}
		ParentTypes types = ParentTypes.of(Collections.singletonMap("Load", NumericType.REAL), Collections.<String, List<String>>emptyMap());
		heat.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(text + "else -> normal(9, 1) }",
				NumericType.REAL, types), Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Heat");
		assertEquals("average 1, average 2, average 3, average 9", averages());
		focus("FIRST4");
		assertEquals("average 1, average 2, average 5, average 9", averages());
		type("FIRST4", "6");
		assertEquals("average 1, average 2, average 6, average 9", averages());
		focus("FIRST5");
		assertEquals("average 1, average 2, average 3, average 9", averages());
	}

	private String averages() {
		return heard("curves").replaceAll("[^;:]*: ", "").replace(";", ", ").replace(",  ", ", ");
	}

	/** A window of a test never has the focus. */
	private void focus(String name) {
		Component part = find(name);
		for (java.awt.event.FocusListener each : part.getFocusListeners()) {
			if (each.getClass().getName().startsWith(DistributionPanel.class.getName())) {
				each.focusGained(new java.awt.event.FocusEvent(part, java.awt.event.FocusEvent.FOCUS_GAINED));
			}
		}
	}

	@Test
	public void aNarrowWindowHasTheScaleAboveTheLinesAndThePictureBelow() throws Exception {
		load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		DistributionPanel panel = (DistributionPanel) SwingUtilities.getAncestorOfClass(DistributionPanel.class, find("FIRST"));
		for (int width : new int[] { 1600, 1000, 700 }) {
			panel.setSize(width, 600);
			layOut(panel);
			layOut(panel); // the places are found when the width is known
			int lines = y("FIRST", panel);
			assertEquals("the scale at " + width, width < 1600, y("LOWEST", panel) < y("distributionShape", panel) - 10 && y("LOWEST", panel) < lines);
			assertEquals("the picture at " + width, width == 700, y("curves", panel) > lines);
			assertEquals("the names beside the picture at " + width, width == 700, find("curves").getPreferredSize().width > 300);
			assertEquals("the sentence, or its tooltip, at " + width, width < 1600 ? "Leave one empty if there is no limit." : null,
					((JComponent) find("LOWEST")).getToolTipText());
		}
	}

	private static void layOut(Container all) {
		all.doLayout();
		for (Component each : all.getComponents()) {
			if (each instanceof javax.swing.JScrollPane) { // the event of a window that is on a screen
				each.dispatchEvent(new java.awt.event.ComponentEvent(each, java.awt.event.ComponentEvent.COMPONENT_RESIZED));
			}
			if (each instanceof Container) {
				layOut((Container) each);
			}
		}
	}

	private int y(String name, Component in) {
		return SwingUtilities.convertPoint(find(name), 0, 0, in).y;
	}

	private String heard(String name) {
		return find(name).getAccessibleContext().getAccessibleDescription();
	}

	@Test
	public void aScreenReaderHearsThePlaceOfALine() throws Exception {
		load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		assertEquals("Line 1 of 2, used for 1 case", find("lineWhen").getAccessibleContext().getAccessibleDescription());
		assertEquals("Line 2 of 2, used for 1 case", find("distributionShape1").getAccessibleContext().getAccessibleDescription());
	}

	@Test
	public void theTitleLineCorrectsAName() throws Exception {
		ProbabilisticNode load = load("normal(70, 5)");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		net.addEdge(new Edge(load, heat));
		pane.update();
		select("Heat");
		choose(1);
		assertFalse(find("distributionCorrect").isVisible());
		type("FIRST", "40 + 0.5 * Laod");
		assertEquals("! A name in the formula isn't known.", text("distributionTitle"));
		assertEquals("Laod isn't a node that Heat depends on. A formula can use: Load. Compiling waits until it is right.", text("distributionSentence"));
		assertEquals("Use Load", ((JButton) find("distributionCorrect")).getText());
		press("distributionCorrect");
		assertEquals("40 + 0.5 * Load", text("FIRST"));
		assertFalse(find("distributionCorrect").isVisible());
		assertTrue(type(heat), type(heat).contains("mean: 40 + 0.5 * Load"));
	}

	/** An undo builds the panel again; it stays as high as its lines need. */
	@Test
	public void undoKeepsThePanelHigh() throws Exception {
		window.setSize(1100, 700);
		window.doLayout();
		load("case { Hot = yes -> normal(95, 10); else -> normal(70, 5) }");
		javax.swing.JSplitPane split = (javax.swing.JSplitPane) SwingUtilities.getAncestorOfClass(javax.swing.JSplitPane.class, find("FIRST"));
		int height = split.getDividerLocation();
		assertTrue("at " + height, height > 150);
		press("addCase");
		pane.undo();
		assertTrue(split.getDividerLocation() >= height);
	}

	/** A new line pushed the links and the picture's sentence out of view, and so did fields that found their places late. */
	@Test
	public void thePanelMakesRoomForItsFields() throws Exception {
		for (int width : new int[] { 1600, 1100, 800 }) {
			window.setSize(width, 900);
			layOut(window);
			load("normal(70, 5)");
			JSplitPane split = (JSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, find("FIRST"));
			split.setDividerLocation(50);
			for (int lines = 1; lines < 4; lines++) {
				press("addCase");
				layOut(window);
				handleWaiting();
				int wanted = split.getTopComponent().getPreferredSize().height;
				assertTrue(wanted + " at " + width, wanted > 100 && wanted < 450);
				assertTrue(lines + " more at " + width, split.getDividerLocation() >= wanted);
			}
			split.setDividerLocation(440);
			press("removeLine");
			handleWaiting();
			assertEquals("the network doesn't jump up", 440, split.getDividerLocation());
			net.removeNode(net.getNode("Load"));
		}
	}

	/** A sentence that appeared while somebody typed was half out of view (#4086). */
	@Test
	public void thePanelMakesRoomForASentence() throws Exception {
		JSplitPane split = heatWithTwoLines();
		int before = split.getDividerLocation();
		assertFalse(find("curvesPart").isVisible());

		type("FIRST", "40 + 0.5 * Load"); // the picture has a sentence more
		settle();
		assertTrue(find("curvesPart").isVisible());
		assertTrue(before + " to " + split.getDividerLocation(), split.getDividerLocation() > before);
		assertInView(split);

		type("FIRST", "40 + 0.5 * Laod"); // the line at the top says more
		settle();
		assertTrue(text("distributionTitle").startsWith("!"));
		assertInView(split);
		int most = split.getDividerLocation();

		type("FIRST", "9"); // all is well again, and the network doesn't jump
		settle();
		assertFalse(find("curvesPart").isVisible());
		assertEquals(most, split.getDividerLocation());
	}

	/** Who drags the divider up wants to see the network, so it stays there until the panel is taller than it was then. */
	@Test
	public void aDividerThatWasDraggedUpStays() throws Exception {
		JSplitPane split = heatWithTwoLines();
		type("FIRST", "94"); // the picture has a sentence
		settle();
		split.setDividerLocation(80);
		for (String average : new String[] { "9", "94", "94.5", "9" }) { // the sentence goes away and comes back
			type("FIRST", average);
			settle();
			assertEquals(average, 80, split.getDividerLocation());
		}

		split.setDividerLocation(90); // now without the sentence
		type("FIRST", "40 + 0.5 * Load");
		settle();
		assertInView(split);
	}

	/** Shows a number that depends on <i>Load</i> and has two lines. */
	private JSplitPane heatWithTwoLines() throws Exception {
		window.setSize(1100, 900);
		layOut(window);
		ProbabilisticNode load = load("normal(70, 5)");
		ProbabilisticNode heat = (ProbabilisticNode) add(new ProbabilisticNode(), "Heat", "on", "off");
		net.addEdge(new Edge(load, heat));
		pane.update();
		select("Heat");
		choose(1);
		type("FIRST", "95");
		type("SECOND", "5");
		press("addCase");
		type("FIRST", "9"); // the picture shows the whole scale
		settle();
		JSplitPane split = (JSplitPane) SwingUtilities.getAncestorOfClass(JSplitPane.class, find("FIRST"));
		assertInView(split);
		return split;
	}

	/** Lets the window find its places, and what waits for them happen; twice, because a sentence gets its lines from its width. */
	private void settle() {
		for (int i = 0; i < 2; i++) {
			layOut(window);
			handleWaiting();
		}
	}

	private static void assertInView(JSplitPane split) {
		int wanted = split.getTopComponent().getPreferredSize().height;
		assertTrue(wanted + " fits in half of the window", wanted < 450);
		assertTrue(wanted + " in " + split.getDividerLocation(), split.getDividerLocation() >= wanted);
	}

	/** The panel said only that a table couldn't be calculated (#4095). The other reasons are in NotCalculatedTest. */
	@Test
	public void theReasonOfARefusalIsSaid() throws Exception {
		load("normal(70, 5)");
		type("LOWEST", "0");
		type("HIGHEST", "100");
		press("asText");
		typeText("bins { 0..50: 0.3, 50..100: 0.9 }");
		assertEquals("! The probabilities of the intervals of Load must add up to 1.", text("distributionTitle"));
		assertEquals("Now they add up to 1.2. Your text stays here, but it isn't used yet. Compiling waits until it is right.",
				text("distributionSentence"));
		typeText("bins { 0..50: 0.3, 50..100: 0.7 }");
		assertFalse(text("distributionTitle"), text("distributionTitle").startsWith("!"));
		assertFalse(text("distributionSentence"), text("distributionSentence").contains("add up"));
	}

	/** Such as a node of the plug-in <i>Most likely combination</i>. */
	private static final class NodeOfAPlugin extends ProbabilisticNode implements IPluginNode {
		private static final long serialVersionUID = 1L;

		@Override
		public Node getNode() {
			return this;
		}
	}

	/** Its panel knows nothing of a distribution, so as a number it couldn't be edited any more. */
	@Test
	public void aNodeOfAPluginKeepsItsStates() throws Exception {
		add(new ProbabilisticNode(), "Own", "a", "b");
		pane.update();
		select("Own");
		assertTrue(window.getNetWindowEdition().getNumbers().getValues().isVisible());
		load("normal(70, 5)");
		Node plugin = add(new NodeOfAPlugin(), "Plugged", "a", "b"); // the canvas draws it only if its plug-in is registered
		window.getNetWindowEdition().setTableOwner(plugin);
		assertFalse(window.getNetWindowEdition().getNumbers().getValues().isVisible());
		net.addEdge(new Edge(net.getNode("Load"), plugin));
		NumericEdit.update(net, "Build", null);
		assertFalse("its table stays, also below a number", window.getNetWindowEdition().getNumbers().isEditable(plugin));
	}

	/** One text comes from the window, the other one from the calculation. */
	@Test
	public void theStatusLineHasOneWordForReady() {
		for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			assertEquals(ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), language).getString("statusReadyLabel"),
					ResourceBundle.getBundle(unbbayes.controller.resources.ControllerResources.class.getName(), language).getString("statusReady"));
		}
		assertEquals("in the user's language (#3446)", "Pronto",
				ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), new Locale("pt")).getString("statusReadyLabel"));
	}

	/** The panel of a node that is shown learns about a new arc. */
	@Test
	public void aNewArcGivesTheLinesANode() throws Exception {
		Node added = click();
		choose(1);
		assertFalse("nothing to depend on", find("addCase").isVisible());
		net.addEdge(new Edge(net.getNode("Hot"), added));
		pane.update();
		select(added.getName());
		assertTrue(find("addCase").isVisible());
	}

	/** A number may stand below any chance node, and below a decision. */
	@Test
	public void aNodeWithParentsBecomesANumber() {
		Node alarm = select("Alarm");
		String before = all();
		choose(1);
		assertEquals(64, table(alarm).tableSize());
		choose(0);
		pane.undo();
		pane.undo();
		assertEquals(before, all());
	}

	// ---- what a file gets while something is marked (#4031)

	private static final String FOUR = "case { Type = press and Hot = yes -> normal(80, 5); Type = press -> normal(60, 5); "
			+ "Hot = no -> normal(40, 5); else -> normal(20, 5) }";

	/** Load, below Hot and Type, with four lines, of which two name Hot; then Hot goes away. */
	private ProbabilisticNode loadWithoutHot(Runnable before) throws Exception {
		ProbabilisticNode load = load("normal(1, 1)");
		Node type = add(new ProbabilisticNode(), "Type", "press", "lathe");
		fill(type, 0.5f, 0.5f);
		net.addEdge(new Edge(type, load));
		java.util.Map<String, List<String>> above = new java.util.HashMap<String, List<String>>();
		above.put("Hot", Arrays.asList("yes", "no"));
		above.put("Type", Arrays.asList("press", "lathe"));
		load.setNumericPart(NumericPart.numeric(NumericType.REAL, NumericParser.numeric(FOUR, NumericType.REAL,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), above)), Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Load");
		before.run();
		select("Hot");
		pane.deleteSelection();
		select("Load");
		return load;
	}

	/** @return what the question before saving says, and what is then in the file */
	private String saved() throws Exception {
		assertEquals(1, window.getMarkedLines().size());
		java.io.File file = java.io.File.createTempFile("marked", ".net");
		try {
			new unbbayes.io.NetIO().save(file, net);
			return window.getMarkedLines().get(0).getWhatIsSaved() + " | "
					+ type(((ProbabilisticNetwork) new unbbayes.io.NetIO().load(file)).getNode("Load"));
		} finally {
			file.delete();
		}
	}

	private static final String LEFT = "Real case { Type = press -> normal(mean: 60, sd: 5); else -> normal(mean: 20, sd: 5) }";
	private static final String LAST = "Load: the last numbers that the network could use | ";

	/** While something is marked, no other change reaches the network: the count of lines alone would hide that. */
	@Test
	public void aFileDoesNotGetWhatWasTypedNextToMarkedLines() throws Exception {
		loadWithoutHot(() -> { });
		assertEquals("Load: without 2 of its 4 lines | " + LEFT, saved());
		type("FIRST1", "65");
		assertEquals(LAST + LEFT, saved());
		type("FIRST1", "60");
		assertEquals("Load: without 2 of its 4 lines | " + LEFT, saved());
		type("UNIT", "kg");
		assertEquals(LAST + LEFT, saved());
		type("UNIT", "");
		press("removeLine1");
		assertEquals("the line is still in the network", LAST + LEFT, saved());
	}

	@Test
	public void aLineThatWasWrongBeforeIsNotCounted() throws Exception {
		loadWithoutHot(() -> type("SECOND1", "-5"));
		assertEquals(LAST + LEFT, saved());
	}

	/** Lines that are only shown as a text leave the user's own numbers in the network. */
	@Test
	public void linesShownAsATextAreNotStartingNumbers() throws Exception {
		loadWithoutHot(() -> press("asText"));
		assertNotNull(area());
		assertEquals(LAST + LEFT, saved());
	}

	/** A text that lines can't show can't be left out in part. */
	@Test
	public void aTextHasStartingNumbers() throws Exception {
		loadWithoutHot(() -> {
			press("asText");
			typeText("case { Hot = yes or Type = press -> normal(80, 5); else -> normal(20, 5) }");
		});
		assertNotNull(area());
		assertTrue(saved(), saved().startsWith("Load: starting numbers, not yours | Real normal("));
	}
}
