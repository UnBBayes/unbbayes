package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.actions.CaseLines;
import unbbayes.draw.UShape;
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

/** The tab <i>Accuracy</i> of a number (issue #2804): Temperature with 8 steps, and Alarm (on, off) below it. */
@RunWith(EdtTestSupport.OnEdt.class)
public class AccuracyPanelTest {

	private static final String RULER = "UnBBayes calculates with numbers in steps, like a ruler. With more steps, the answers are closer and take longer.";

	private NetworkWindow window;
	private GraphPane pane;
	private ProbabilisticNetwork net;
	private ProbabilisticNode temperature;
	private ProbabilisticNode alarm;
	private String limitBefore;

	@Before
	public void build() throws Throwable {
		limitBefore = System.getProperty(NumericTables.MAX_CELLS_PROPERTY);
		System.setProperty(NumberEditing.ENABLED_PROPERTY, "true");
		EdtTestSupport.runOnEdt(() -> {
			FlatLightLaf.setup();
			net = new ProbabilisticNetwork("Accuracy");
			temperature = add("Temperature", "a", "b");
			alarm = add("Alarm", "on", "off");
			change(temperature, NumericType.real(0, 200).withUnit("\u00b0C"), "truncate(normal(70, 15), 0, 200)", 8);
			net.addEdge(new Edge(temperature, alarm));
			table().setValue(0, 0.2f);
			for (int i = 0; i < table().tableSize(); i++) {
				table().setValue(i, i % 2 == 0 ? 0.2f : 0.8f);
			}
			window = new NetworkWindow(net);
			pane = window.getGraphPane();
			pane.update();
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		System.clearProperty(NumberEditing.ENABLED_PROPERTY);
		if (limitBefore == null) {
			System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
		} else {
			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, limitBefore);
		}
		EdtTestSupport.disposeAndSettle(window);
	}

	private ProbabilisticNode add(String name, String... states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setPosition(100 + 150 * net.getNodes().size(), 100);
		for (String state : states) {
			node.appendState(state);
		}
		node.getProbabilityFunction().addVariable(node);
		for (int i = 0; i < states.length; i++) {
			node.getProbabilityFunction().setValue(i, 1f / states.length);
		}
		net.addNode(node);
		return node;
	}

	private void change(ProbabilisticNode node, NumericType type, String distribution, int steps) {
		NumericEdit.change(net, Collections.singletonMap(node, NumericPart.numeric(type, NumericParser.numeric(distribution, type,
				ParentTypes.of(Collections.<String, NumericType>emptyMap(), Collections.<String, List<String>>emptyMap())),
				Collections.<Double>emptyList(), steps)), "", null);
	}

	private PotentialTable table() {
		return alarm.getProbabilityFunction();
	}

	private void select(Node node) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		pane.getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		pane.onSelectionChanged();
		pane.showCPT(node);
	}

	private void openAccuracy() {
		select(temperature);
		tabs().setSelectedIndex(1);
	}

	private JTabbedPane tabs() {
		return find(window.getNetWindowEdition(), null, JTabbedPane.class);
	}

	private Component find(String name) {
		return find(window.getNetWindowEdition(), name, Component.class);
	}

	private static <T extends Component> T find(Container parent, String name, Class<T> type) {
		for (Component child : parent.getComponents()) {
			T found = type.isInstance(child) && (name == null || name.equals(child.getName())) ? type.cast(child)
					: child instanceof Container ? find((Container) child, name, type) : null;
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

	@Test
	public void otherStepsAndBack() {
		select(temperature);
		assertEquals("Distribution", tabs().getTitleAt(tabs().getSelectedIndex()));
		tabs().setSelectedIndex(1);
		assertEquals("Accuracy", tabs().getTitleAt(tabs().getSelectedIndex()));
		assertEquals("8 numbers to calculate", text("accuracyTitle"));
		assertEquals("8", text("steps"));
		assertEquals(RULER, text("accuracySentence"));
		type("steps", "12");
		assertEquals(12, temperature.getStatesSize());
		assertEquals("the table below has a column for each", 24, table().tableSize());
		assertEquals("12 numbers to calculate", text("accuracyTitle"));
		pane.undo();
		assertEquals(8, temperature.getStatesSize());
		assertEquals("the same tab", 1, tabs().getSelectedIndex());
		assertEquals("8", text("steps"));
		pane.redo();
		assertEquals("12", text("steps"));
		assertEquals("12 numbers to calculate", text("accuracyTitle"));
		select(alarm);
		select(temperature);
		assertEquals("nobody has to see it", 0, tabs().getSelectedIndex());
	}

	/** What is typed counts also when the user goes to the other tab or compiles. */
	@Test
	public void withoutEnter() {
		openAccuracy();
		((JTextField) find("steps")).setText("10");
		tabs().setSelectedIndex(0);
		assertEquals(10, temperature.getStatesSize());
		tabs().setSelectedIndex(1);
		((JTextField) find("steps")).setText("11");
		assertFalse(window.getNetWindowEdition().getNumbers().showsUnfinished());
		assertEquals(11, temperature.getStatesSize());
	}

	@Test
	public void whatIsNoNumberOfSteps() {
		openAccuracy();
		for (String wrong : new String[] { "", "0", "-3", "2.5", "many", "1001", "99999999999" }) {
			type("steps", wrong);
			assertEquals("! Type a whole number from 1 to 1000.", text("accuracyTitle"));
			assertEquals("Temperature still has 8 steps.", text("accuracySentence"));
			assertEquals(wrong, text("steps"));
			assertNotNull(((JComponent) find("steps")).getClientProperty("JComponent.outline"));
			assertEquals(8, temperature.getStatesSize());
		}
		type("steps", "8");
		assertEquals("8 numbers to calculate", text("accuracyTitle"));
		assertNull(((JComponent) find("steps")).getClientProperty("JComponent.outline"));
	}

	/** The node that is too large needn't be this one. */
	@Test
	public void tooLarge() {
		System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "100");
		openAccuracy();
		type("steps", "101");
		assertEquals("! Temperature is too large to calculate: 101 numbers. The limit is 100.", text("accuracyTitle"));
		assertEquals("Temperature still has 8 steps. Up to 50 fit.", text("accuracySentence"));
		assertEquals(8, temperature.getStatesSize());
		type("steps", "100");
		assertEquals("! Alarm is too large to calculate: 200 numbers. The limit is 100.", text("accuracyTitle"));
		type("steps", "50");
		assertEquals(50, temperature.getStatesSize());
		assertEquals(RULER, text("accuracySentence"));
	}

	@Test
	public void anotherTableHoldsTheSteps() {
		table().setValue(0, 1);
		table().setValue(1, 0);
		openAccuracy();
		assertFalse(find("steps").isEnabled());
		assertEquals("Alarm has its own table with a column for each step, so the steps can't change. They can if you choose By limits in Alarm.",
				text("accuracySentence"));
		table().setValue(1, 0.5f); // more than 1 in this column, so there are no lines for it
		openAccuracy();
		assertEquals("Alarm has its own table with a column for each step, so the steps can't change.", text("accuracySentence"));
	}

	@Test
	public void moreOrFewerThanWanted() {
		change(temperature, NumericType.whole(0, 10), "uniform(0, 10)", 32);
		openAccuracy();
		assertEquals("32", text("steps"));
		assertEquals("11 numbers to calculate", text("accuracyTitle"));
		assertEquals(RULER + " Temperature has 11 steps now. There are no more to make.", text("accuracySentence"));
		select(alarm);
		((javax.swing.AbstractButton) find("addLimit")).doClick();
		type("limit0", "4");
		openAccuracy();
		type("steps", "1");
		assertEquals(2, temperature.getStatesSize());
		assertEquals(RULER + " Temperature has 2 steps now, because a step must also end at each limit that is used.", text("accuracySentence"));
	}

	@Test
	public void sharesHaveTheirOwnSteps() {
		change(temperature, NumericType.real(0, 200), "bins { 0..50: 0.25, 50..200: 0.75 }", 32);
		openAccuracy();
		assertEquals("2", text("steps"));
		assertFalse(find("steps").isEnabled());
		assertEquals("Temperature has steps of its own, each with its chance, so their number can't change here.", text("accuracySentence"));
	}

	/** Compile goes to what is wrong, which stands in the other tab. */
	@Test
	public void whatIsUnfinishedStandsInTheOtherTab() {
		select(temperature);
		type("SECOND", "0");
		tabs().setSelectedIndex(1);
		type("steps", "9");
		assertEquals("the scale and the distribution that the network has get 9 steps", 9, temperature.getStatesSize());
		assertTrue(window.getNetWindowEdition().getNumbers().showsUnfinished());
		assertEquals(0, tabs().getSelectedIndex());
		assertEquals("0", text("SECOND"));
	}

	@Test
	public void shortNamesForTheSteps() {
		List<String> names = StepNames.of(temperature);
		assertEquals("[0 to 53, 53 to 60, 60 to 65, 65 to 70, 70 to 75, 75 to 80, 80 to 87, 87 to 200]", names.toString());
		change(temperature, NumericType.real(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY), "normal(0, 0.001)", 3);
		names = StepNames.of(temperature);
		assertEquals("[below -0.0004, -0.0004 to 0.0004, from 0.0004 up]", names.toString());
		change(temperature, NumericType.whole(0, 10), "uniform(0, 10)", 32);
		assertEquals("[0, 1, 2]", StepNames.of(temperature).subList(0, 3).toString());
		change(temperature, NumericType.whole(0, 10), "uniform(0, 10)", 2);
		assertEquals(2, StepNames.of(temperature).size());
		assertTrue(StepNames.of(temperature).toString(), StepNames.of(temperature).get(0).startsWith("0 to "));
		assertEquals(Arrays.asList("on", "off"), StepNames.of(alarm));
	}

	/** What somebody typed stays, and an end without another beside it, where there is no step to measure with. */
	@Test
	public void endsThatAreNotRounded() {
		change(temperature, NumericType.real(Double.NEGATIVE_INFINITY, Double.POSITIVE_INFINITY), "normal(0.0198765, 0.0338)", 2);
		double end = temperature.getNumericPart().getEdges().getEdge(1);
		assertEquals("not 0", 0.0198765, end, 0.001);
		String exact = CaseLines.write(end, Locale.getDefault());
		assertEquals(Arrays.asList("below " + exact, "from " + exact + " up"), StepNames.of(temperature));
		change(temperature, NumericType.real(900.125, 1100.375), "truncate(normal(1013, 10), 900.125, 1100.375)", 8);
		select(alarm);
		((javax.swing.AbstractButton) find("addLimit")).doClick();
		type("limit0", "1013.25");
		String names = StepNames.of(temperature).toString();
		assertTrue(names, names.contains(" to 1013.25, 1013.25 to "));
		assertTrue(names, names.startsWith("[900.125 to ") && names.endsWith(" to 1100.375]"));
	}

	@Test
	public void oneStep() {
		openAccuracy();
		type("steps", "1");
		assertEquals("1 number to calculate", text("accuracyTitle"));
	}

	@Test
	public void theHeadingsOfOnesOwnTable() {
		table().setValue(0, 1);
		table().setValue(1, 0);
		select(alarm);
		JTable cells = window.getNetWindowEdition().getTable().getTable();
		assertEquals("0 to 53", cells.getColumnModel().getColumn(1).getHeaderValue());
		assertEquals("87 to 200", cells.getColumnModel().getColumn(8).getHeaderValue());
		int width = cells.getFontMetrics(cells.getTableHeader().getFont()).stringWidth("87 to 200");
		assertTrue("the heading isn't cut", cells.getColumnModel().getColumn(1).getPreferredWidth() > width);
		java.awt.Font bold = cells.getTableHeader().getFont().deriveFont(java.awt.Font.BOLD);
		assertTrue("nor the name of the node above",
				cells.getColumnModel().getColumn(0).getPreferredWidth() > cells.getFontMetrics(bold).stringWidth("Temperature"));
		assertEquals("the names of the states stay", "0..", temperature.getStateAt(0).substring(0, 3));
	}
}
