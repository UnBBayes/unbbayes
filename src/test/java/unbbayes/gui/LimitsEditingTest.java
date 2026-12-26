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

import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTextField;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatLightLaf;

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

/**
 * <i>By limits</i> and <i>My own table</i> in the network window (issue #2804): Alarm (on, off) below the number Temperature, with
 * Test (yes, no) as a second node above where a test links it.
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class LimitsEditingTest {

	private NetworkWindow window;
	private GraphPane pane;
	private ProbabilisticNetwork net;
	private ProbabilisticNode alarm;
	private ProbabilisticNode temperature;
	private ProbabilisticNode test;
	private final List<String> messages = new ArrayList<String>();
	private final List<String> questions = new ArrayList<String>();
	private boolean answer = true;

	@Before
	public void build() throws Throwable {
		System.setProperty(NumberEditing.ENABLED_PROPERTY, "true");
		EdtTestSupport.runOnEdt(() -> {
			FlatLightLaf.setup();
			net = new ProbabilisticNetwork("Limits");
			test = add("Test", "yes", "no");
			temperature = add("Temperature", "a", "b");
			alarm = add("Alarm", "on", "off");
			NumericType degrees = NumericType.real(0, 200).withUnit("\u00b0C");
			NumericEdit.change(net, Collections.singletonMap(temperature, NumericPart.numeric(degrees,
					NumericParser.numeric("truncate(normal(70, 15), 0, 200)", degrees, ParentTypes.of(Collections.<String, NumericType>emptyMap(),
							Collections.<String, List<String>>emptyMap())), Collections.<Double>emptyList(), 8)), "", null);
			net.addEdge(new Edge(temperature, alarm));
			for (int i = 0; i < table().tableSize(); i++) {
				table().setValue(i, i % 2 == 0 ? 0.2f : 0.8f);
			}
			open();
		});
		EdtTestSupport.settle();
	}

	private void open() {
		window = new NetworkWindow(net);
		pane = window.getGraphPane();
		pane.update();
		pane.setRefusalHandler((title, message) -> messages.add(title + ": " + message));
		numbers().setQuestion((title, message, keep, change) -> {
			questions.add(title);
			return answer;
		});
	}

	@After
	public void close() throws Throwable {
		System.clearProperty(NumberEditing.ENABLED_PROPERTY);
		EdtTestSupport.disposeAndSettle(window);
	}

	private NumberEditing numbers() {
		return window.getNetWindowEdition().getNumbers();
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

	private PotentialTable table() {
		return alarm.getProbabilityFunction();
	}

	private void select(Node node) {
		pane.setShapeStateAll(UShape.STATE_NONE, null);
		pane.getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		pane.onSelectionChanged();
		pane.showCPT(node);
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

	private void press(String button) {
		((AbstractButton) find(button)).doClick();
	}

	private String text(String name) {
		Component found = find(name);
		return found instanceof JTextComponent ? ((JTextComponent) found).getText() : ((JLabel) found).getText();
	}

	private String distribution() {
		return alarm.getNumericPart() == null ? "table" : alarm.getNumericPart().getDistribution().toString();
	}

	private String all() {
		StringBuilder all = new StringBuilder(distribution());
		for (int i = 0; i < alarm.getStatesSize(); i++) {
			all.append(' ').append(alarm.getStateAt(i));
		}
		return all.append(temperature.getStatesSize()).append(Arrays.toString(Arrays.copyOf(table().getValues(), table().tableSize()))).toString();
	}

	private ViewSwitch ways() {
		return (ViewSwitch) find("ways");
	}

	private void limitAt90() {
		select(alarm);
		press("addLimit");
		type("limit0", "90");
		type("chance0.0", "0");
		type("chance1.0", "100");
	}

	@Test
	public void aLimitAndItsChances() {
		select(alarm);
		assertEquals(0, ways().getSelectedIndex());
		assertEquals("20%", text("chance0.0"));
		assertEquals("The chances change at a value of Temperature.", text("distributionSentence"));
		assertEquals("\u2713 Every line adds up to 100%", text("distributionTitle"));
		assertTrue("states can still be added", window.getNetWindowEdition().getBtnAddState().isVisible());
		String first = all();
		press("addLimit");
		assertEquals("the same chances on both sides", "20% 80% 20% 80%",
				text("chance0.0") + " " + text("chance0.1") + " " + text("chance1.0") + " " + text("chance1.1"));
		type("limit0", "90");
		type("chance0.0", "0");
		type("chance1.0", "100%");
		assertEquals("the other state gets the rest", "100% 0%", text("chance0.1") + " " + text("chance1.1"));
		assertEquals("case { Temperature < 90 -> categorical([0, 1]); else -> categorical([1, 0]) }", distribution());
		type("chance1.0", "100");
		assertEquals("the same number, with its sign again", "100%", text("chance1.0"));
		String last = all();
		for (int i = 0; i < 4; i++) {
			pane.undo();
		}
		assertEquals(first, all());
		for (int i = 0; i < 4; i++) {
			pane.redo();
		}
		assertEquals(last, all());
		assertEquals(Collections.emptyList(), messages);
	}

	@Test
	public void aMistakeStaysAndCompilingWaits() {
		limitAt90();
		String before = all();
		type("chance0.0", "120");
		assertEquals("! A chance is from 0% to 100%.", text("distributionTitle"));
		assertNotNull(((JComponent) find("chance0.0")).getClientProperty("JComponent.outline"));
		assertEquals(before, all());
		assertTrue(numbers().showsUnfinished());
		type("chance0.0", "5");
		type("limit0", "300");
		assertEquals("Temperature goes from 0 to 200 \u00b0C, so the limit 300 changes nothing.", text("distributionSentence"));
		assertEquals("nobody is in a line, so the last one that can happen", "below 300 \u00b0C: off is most likely", text("curvesAt"));
		assertFalse("only a remark", numbers().showsUnfinished());
		assertTrue(distribution(), distribution().contains("Temperature < 300"));
		type("limit0", "0,5,5");
		assertTrue(numbers().showsUnfinished());
		type("limit0", "80");
		assertFalse(numbers().showsUnfinished());
		assertNull(((JComponent) find("limit0")).getClientProperty("JComponent.outline"));
	}

	@Test
	public void myOwnTableAndBack() {
		limitAt90();
		String limits = all();
		int steps = temperature.getStatesSize();
		ways().setSelectedIndex(1);
		assertEquals("table", distribution());
		assertEquals("the table keeps its numbers", limits.substring(limits.indexOf(" on off")), all().substring(all().indexOf(" on off")));
		assertEquals("Temperature keeps these " + steps + " steps while this table is here.", text("ownTableKeeps"));
		assertEquals(1, ways().getSelectedIndex());
		ways().setSelectedIndex(0);
		assertEquals("and back", limits, all());
		assertEquals("90", text("limit0"));
		pane.undo();
		assertEquals("table", distribution());
		assertEquals(1, ways().getSelectedIndex());
		pane.undo();
		assertEquals(limits, all());
		assertEquals(0, ways().getSelectedIndex());
		assertEquals(Collections.emptyList(), questions);
	}

	/** A table that is the same for all values can be looked at in both ways, and nothing is recorded. */
	@Test
	public void lookingAtTheTableChangesNothing() {
		select(alarm);
		String before = all();
		ways().setSelectedIndex(1);
		select(test);
		select(alarm);
		assertEquals("it stays as it was chosen", 1, ways().getSelectedIndex());
		ways().setSelectedIndex(0);
		assertNotNull(find("chance0.0"));
		assertEquals(before, all());
		assertFalse(pane.canUndo());
	}

	@Test
	public void aTableThatLinesCannotShowSaysWhy() {
		table().setValue(0, 0.5f);
		select(alarm);
		assertEquals(1, ways().getSelectedIndex());
		assertFalse(ways().isEnabledAt(0));
		assertEquals("Each column must add up to 1 first.", ways().getButton(0).getToolTipText());
	}

	@Test
	public void aFormulaIsAskedAboutBeforeItGoes() {
		String formula = "categorical(softmax([0.2 * Temperature - 19, 0]))";
		NumericEdit.change(net, Collections.singletonMap(alarm, NumericPart.discrete(NumericParser.discrete(formula, Arrays.asList("on", "off"),
				ParentTypes.of(Collections.singletonMap("Temperature", temperature.getNumericPart().getType()),
						Collections.<String, List<String>>emptyMap())))), "", null);
		select(alarm);
		assertEquals(formula, text("TEXT"));
		assertEquals("The lines are off, because they can't show a formula for the chances.", text("distributionHint"));
		assertEquals("it is neither", -1, ways().getSelectedIndex());
		assertFalse(ways().isEnabledAt(0));
		assertEquals("Lines can't show a formula for the chances.", ways().getButton(0).getToolTipText());
		String before = all();
		answer = false;
		ways().setSelectedIndex(1);
		assertEquals(before, all());
		assertEquals(-1, ways().getSelectedIndex());
		answer = true;
		ways().setSelectedIndex(1);
		assertEquals("table", distribution());
		assertEquals(2, questions.size());
		pane.undo();
		assertEquals(before, all());
	}

	@Test
	public void casesOfAnotherNodeAbove() throws Exception {
		net.addEdge(new Edge(test, alarm));
		pane.update();
		limitAt90();
		press("addCase");
		assertEquals("Test = yes", ((AbstractButton) find("caseWhen0")).getText());
		press("removeLimit0");
		type("chance0.0", "0");
		assertEquals("case { Test = yes -> categorical([0, 1]); Temperature < 90 -> categorical([0, 1]); else -> categorical([1, 0]) }",
				distribution());
		assertEquals("1 case", text("caseUsed0"));
		assertEquals("Used for", text("usedHeader"));
		press("removeCase0");
		assertEquals("case { Temperature < 90 -> categorical([0, 1]); else -> categorical([1, 0]) }", distribution());
	}

	@Test
	public void whatGoesAwayAboveIsMarked() throws Exception {
		net.addEdge(new Edge(test, alarm));
		pane.update();
		limitAt90();
		press("addCase");
		type("chance0.0", "50");
		String before = all();
		select(temperature);
		pane.deleteSelection();
		select(alarm);
		assertEquals("! A line names Temperature, but this node doesn't depend on it.", text("distributionTitle"));
		assertTrue(numbers().showsUnfinished());
		assertEquals("nothing is counted", "  ", text("usedHeader") + text("caseUsed0"));
		press("distributionCorrect");
		press("distributionCorrect");
		assertFalse(numbers().showsUnfinished());
		assertEquals("case { Test = yes -> categorical([1, 0]); else -> categorical([1, 0]) }", distribution());
		while (pane.canUndo() && !all().equals(before)) {
			pane.undo();
		}
		assertEquals(before, all());
		assertEquals(Collections.emptyList(), messages);
	}

	@Test
	public void statesAreAddedRemovedAndRenamed() {
		limitAt90();
		type("stateName0", "siren");
		assertEquals("siren", alarm.getStateAt(0));
		select(alarm);
		String two = all();
		window.getNetWindowEdition().getBtnAddState().doClick();
		assertEquals("case { Temperature < 90 -> categorical([0, 1, 0]); else -> categorical([1, 0, 0]) }", distribution());
		select(alarm);
		assertEquals("0%", text("chance0.2"));
		type("chance0.1", "70");
		assertEquals("! This line adds up to 70%, not 100%.", text("distributionTitle"));
		type("chance0.2", "30");
		assertFalse(numbers().showsUnfinished());
		String three = all();
		window.getNetWindowEdition().getBtnRemoveState().doClick();
		select(alarm);
		assertEquals("the user says where the chance goes", "! This line adds up to 70%, not 100%.", text("distributionTitle"));
		assertTrue(numbers().showsUnfinished());
		pane.undo();
		assertEquals(three, all());
		select(alarm);
		assertFalse(numbers().showsUnfinished());
		pane.undo();
		pane.undo();
		assertEquals(two, all());
		assertEquals(Collections.emptyList(), messages);
	}

	/** The question names what goes away, and Undo brings the limits back. */
	@Test
	public void limitsGoWhenTheNodeBecomesANumber() {
		limitAt90();
		String before = all();
		answer = false;
		numbers().getValues().setSelectedIndex(1);
		assertEquals(1, questions.size());
		assertEquals(before, all());
		assertEquals(0, numbers().getValues().getSelectedIndex());
		answer = true;
		numbers().getValues().setSelectedIndex(1);
		assertTrue(distribution(), distribution().contains("normal"));
		assertNull(find("ways"));
		pane.undo();
		assertEquals(before, all());
		assertEquals("90", text("limit0"));
	}

	/** A table that was typed stays as it is until the lines are right. */
	@Test
	public void aMistakeInTheFirstLineOfATypedTable() {
		select(alarm);
		String typed = all();
		type("chance0.0", "x");
		assertEquals(typed, all());
		assertTrue(numbers().showsUnfinished());
		select(test);
		select(alarm);
		assertEquals("it is still there", "x", text("chance0.0"));
		type("chance0.0", "20");
		assertFalse(numbers().showsUnfinished());
		assertEquals(0.2f, table().getValue(0), 1e-6);
	}

	/** What is marked isn't in the table, so the switch waits. */
	@Test
	public void noTableWhileSomethingIsMarked() {
		limitAt90();
		String before = all();
		type("chance0.0", "120");
		ways().setSelectedIndex(1);
		assertEquals(before, all());
		assertEquals(0, ways().getSelectedIndex());
		assertEquals("120", text("chance0.0").replace("%", ""));
		type("chance0.0", "0");
		ways().setSelectedIndex(1);
		assertEquals("table", distribution());
	}

	/** The name is taken over with the focus still in the field, and a name that is taken is refused. */
	@Test
	public void aNameThatIsTaken() {
		limitAt90();
		String before = all();
		type("stateName0", "off");
		assertEquals(before, all());
		assertEquals("on", text("stateName0"));
		assertEquals(1, messages.size());
		assertTrue(messages.get(0), messages.get(0).contains("can't have the same name"));
	}

	/** Design review of E2: the switch says what the text is, while it is typed. */
	@Test
	public void theSwitchFollowsTheText() {
		limitAt90();
		press("asText");
		assertEquals("lines can show it", 0, ways().getSelectedIndex());
		assertTrue(ways().isEnabledAt(0));
		apply("categorical(softmax([0.2 * Temperature - 19, 0]))");
		assertEquals(-1, ways().getSelectedIndex());
		apply("categorical([0.5, ");
		assertEquals(-1, ways().getSelectedIndex());
		assertEquals("Correct what is marked first.", ways().getButton(0).getToolTipText());
		apply("case { Temperature < 80 -> categorical([0, 1]); else -> categorical([1, 0]) }");
		assertEquals(0, ways().getSelectedIndex());
		assertNull(ways().getButton(0).getToolTipText());
		assertTrue(distribution(), distribution().contains("Temperature < 80"));
	}

	private void apply(String text) {
		((JTextComponent) find("TEXT")).setText(text);
		window.applyTypedText();
	}

	/** Tab goes on from the field, because the panel isn't built again. */
	@Test
	public void theFieldsStayAfterANewName() {
		limitAt90();
		Component next = find("stateName1");
		Component chance = find("chance0.0");
		type("stateName0", "siren");
		assertEquals("siren", alarm.getStateAt(0));
		assertTrue(next == find("stateName1") && chance == find("chance0.0"));
		assertEquals("siren", text("stateName0"));
		type("stateName0", "");
		assertEquals("siren", text("stateName0"));
		type("chance0.0", "30");
		assertEquals("the lines have the new name", "70%", text("chance0.1"));
		assertTrue(distribution(), distribution().contains("[0.3, 0.7]"));
	}

	/** It looks like a field with the focus, and nothing moves. */
	@Test
	public void aStateNameLooksLikeAFieldWhenItIsUsed() {
		select(alarm);
		JTextField name = (JTextField) find("stateName0");
		java.awt.Dimension size = name.getPreferredSize();
		assertFalse(name.isOpaque());
		tellFocus(name, java.awt.event.FocusEvent.FOCUS_GAINED);
		assertTrue(name.isOpaque());
		assertEquals(javax.swing.UIManager.getBorder("TextField.border").getClass(), name.getBorder().getClass());
		assertEquals(size, name.getPreferredSize());
		tellFocus(name, java.awt.event.FocusEvent.FOCUS_LOST);
		assertFalse(name.isOpaque());
	}

	/** A window of a test never has the focus. */
	private static void tellFocus(Component part, int what) {
		java.awt.event.FocusEvent event = new java.awt.event.FocusEvent(part, what);
		for (java.awt.event.FocusListener each : part.getFocusListeners()) {
			if (what == java.awt.event.FocusEvent.FOCUS_GAINED) {
				each.focusGained(event);
			} else {
				each.focusLost(event);
			}
		}
	}

	/** What the picture says, also for a screen reader, and a limit that is outside of it. */
	@Test
	public void theSentenceBelowThePicture() throws Exception {
		net.addEdge(new Edge(test, alarm));
		pane.update();
		limitAt90();
		LimitPicture picture = (LimitPicture) find("limits");
		assertEquals("from 90 \u00b0C up: on is most likely", text("curvesAt"));
		assertEquals("from 90 \u00b0C up: on is most likely. 90", picture.getAccessibleContext().getAccessibleDescription());
		assertEquals("Temperature, below", find("limit0").getAccessibleContext().getAccessibleName());
		type("chance1.0", "50");
		assertEquals("both are", "from 90 \u00b0C up", text("curvesAt"));
		press("addCase");
		assertEquals("Otherwise, from 90 \u00b0C up", text("curvesAt"));
		press("removeCase0");
		assertEquals("", picture.getOutside(true) + picture.getOutside(false));
		press("addLimit");
		type("limit1", "190");
		assertEquals("190", picture.getOutside(false));
		type("limit0", "1");
		assertEquals("1", picture.getOutside(true));
	}

	/** Found in the review: such a limit was marked, and then no state and no chance could be changed. */
	@Test
	public void theNumberAboveGetsAnotherScale() {
		limitAt90();
		select(temperature);
		type("LOWEST", "95");
		type("FIRST", "120");
		assertFalse(numbers().showsUnfinished());
		select(alarm);
		assertEquals("\u2713 Every line adds up to 100%", text("distributionTitle"));
		assertEquals("Temperature goes from 95 to 200 \u00b0C, so the limit 90 changes nothing.", text("distributionSentence"));
		assertTrue(find("asText").isEnabled());
		type("chance1.0", "60");
		assertTrue(distribution(), distribution().contains("[0.6, 0.4]"));
		window.getNetWindowEdition().getBtnAddState().doClick();
		assertEquals(3, alarm.getStatesSize());
		assertEquals(Collections.emptyList(), messages);
		press("removeLimit0");
		assertEquals("categorical([0.6, 0.4, 0])", distribution());
	}

	@Test
	public void noMoreLimitsThanValues() {
		limitAt90();
		assertTrue(find("addLimit").isEnabled());
		type("limit0", "200");
		assertFalse(find("addLimit").isEnabled());
		assertEquals("No value is left for another limit here.", ((JComponent) find("addLimit")).getToolTipText());
		type("limit0", "90");
		assertTrue(find("addLimit").isEnabled());
	}
}
