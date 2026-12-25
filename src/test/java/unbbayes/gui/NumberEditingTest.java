package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JTextField;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.CaseLines.Shape;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UShape;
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
		System.setProperty(NumberEditing.ENABLED_PROPERTY, "true");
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
		System.clearProperty(NumberEditing.ENABLED_PROPERTY);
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
		return found instanceof JTextField ? ((JTextField) found).getText() : ((JLabel) found).getText();
	}

	private void assertNothingAsked() {
		assertEquals(Collections.emptyList(), questions);
		assertEquals(Collections.emptyList(), messages);
	}

	@Test
	public void valuesShowsOnlyWithTheSetting() {
		assertFalse("no node is selected yet", numbers().getValues().isVisible());
		select("Hot");
		assertTrue(numbers().getValues().isVisible());
		System.clearProperty(NumberEditing.ENABLED_PROPERTY);
		select("Alarm");
		assertFalse(numbers().getValues().isVisible());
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
		assertTrue(text("distributionStarting").startsWith("These are starting numbers."));
		type("HIGHEST", "200");
		assertEquals("Real[0..200] truncate(normal(mean: 100, sd: 40), 0, 200)", type(added));
		type("HIGHEST", "abc");
		type("HIGHEST", "50");
		assertEquals("also after a mistake", "Real[0..50] truncate(normal(mean: 25, sd: 10), 0, 50)", type(added));
		type("FIRST", "30");
		assertEquals(" ", text("distributionStarting"));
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
		assertEquals("Your text stays here, but it isn't used yet. Compiling waits until it is right.", text("distributionStarting"));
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

	@Test
	public void aNodeThatADistributionUsesStays() {
		ProbabilisticNode alarm = (ProbabilisticNode) net.getNode("Alarm");
		ParentTypes types = ParentTypes.of(Collections.<String, NumericType>emptyMap(),
				Collections.singletonMap("Hot", Arrays.asList("yes", "no")));
		alarm.setNumericPart(NumericPart.discrete(
				NumericParser.discrete("case { Hot = yes -> on; else -> off }", Arrays.asList("on", "off"), types)));
		NumericEdit.update(net, "Build", null);
		assertRefused("Hot can't change: the distribution of Alarm uses it.");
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

	/** Several lines come with the next piece; until then such a number is shown as its table, and can still get states. */
	@Test
	public void aDistributionWithCasesIsShownAsATable() throws Exception {
		ProbabilisticNode load = (ProbabilisticNode) add(new ProbabilisticNode(), "Load", "a");
		net.addEdge(new Edge(net.getNode("Hot"), load));
		ParentTypes types = ParentTypes.of(Collections.<String, NumericType>emptyMap(),
				Collections.singletonMap("Hot", Arrays.asList("yes", "no")));
		load.setNumericPart(NumericPart.numeric(NumericType.REAL,
				NumericParser.numeric("case { Hot = yes -> normal(1, 1); else -> normal(0, 1) }", NumericType.REAL, types),
				Collections.<Double>emptyList(), 4));
		NumericEdit.update(net, "Build", null);
		pane.update();
		select("Load");
		assertNull(find("FIRST"));
		assertNotNull(find("calculatedLine"));
		assertEquals(1, numbers().getValues().getSelectedIndex());
		choose(0);
		assertEquals(1, questions.size());
		assertEquals("states", type(load));
		assertEquals("a column for each state of Hot", 4, table(load).tableSize());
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
}
