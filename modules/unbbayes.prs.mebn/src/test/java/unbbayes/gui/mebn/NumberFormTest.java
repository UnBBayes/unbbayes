package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeFalse;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import javax.swing.AbstractButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.finding.FindingArgumentPane;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** A node becomes a number, and gets a finding, in the editor (#2595). Nothing is opened on the screen. */
public class NumberFormTest {

	private interface Work {
		void run() throws Exception;
	}

	private final Locale before = Locale.getDefault();
	private MultiEntityBayesianNetwork mebn;
	private MEBNController controller;
	private ResidentNode node;
	private PossibleValuesEditionPane pane;
	private final List<NumberWords.Question> asked = new ArrayList<NumberWords.Question>();
	private boolean answer = true;

	@Before
	public void english() {
		Locale.setDefault(Locale.ENGLISH);
	}

	@After
	public void localeOfBefore() {
		Locale.setDefault(before);
	}

	private void onEventThread(Work work) throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		Throwable[] thrown = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				mebn = new MultiEntityBayesianNetwork("Rooms");
				controller = (MEBNController) new MEBNNetworkWindow(mebn).getController();
				controller.getModelController().insertMFrag();
				node = controller.getModelController().insertResidentNode(10, 20);
				controller.getModelController().renameResidentNode(node, "Temperature");
				work.run();
			} catch (Throwable e) {
				thrown[0] = e;
			}
		});
		if (thrown[0] instanceof Error) {
			throw (Error) thrown[0];
		} else if (thrown[0] != null) {
			throw (Exception) thrown[0];
		}
	}

	private void open() {
		pane = new PossibleValuesEditionPane(controller, node);
		pane.setAsk(question -> {
			asked.add(question);
			return answer;
		});
	}

	private static <T extends Component> T find(Container in, Class<T> kind, String name) {
		for (Component each : in.getComponents()) {
			if (kind.isInstance(each) && name.equals(each.getName())) {
				return kind.cast(each);
			}
			T inside = each instanceof Container ? find((Container) each, kind, name) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private void type(String field, String text) {
		find(pane, JTextField.class, field).setText(text);
	}

	private void press() {
		find(pane, AbstractButton.class, "numberButton").doClick();
	}

	private String says() {
		JTextArea says = find(pane, JTextArea.class, "numberSays");
		return says.isVisible() ? says.getText() : null;
	}

	private void observe(double value) {
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[0], NumberEntity.of(value), mebn));
	}

	private static NodeNumber number(String type, String unit) {
		return new NodeNumber(NumericType.parse(type).withUnit(unit));
	}

	@Test
	public void aNewNodeBecomesANumberWithoutAQuestion() throws Exception {
		onEventThread(() -> {
			open();
			find(pane, AbstractButton.class, "numberType").doClick();
			assertEquals("0", find(pane, JTextField.class, "numberLowest").getText());
			assertEquals("100", find(pane, JTextField.class, "numberHighest").getText());
			assertEquals("32", find(pane, JTextField.class, "numberSteps").getText());
			type("numberLowest", "-50");
			type("numberHighest", "150");
			type("numberUnit", " \u00b0C ");
			press();
			assertEquals(number("Real[-50..150]", "\u00b0C"), node.getNumber());
			assertTrue(asked.isEmpty());
			AbstractButton button = find(pane, AbstractButton.class, "numberButton");
			assertEquals("Change", button.getText());
			assertFalse("nothing differs", button.isEnabled());
			type("numberHighest", "");
			assertTrue(button.isEnabled());
			press();
			assertEquals(number("Real[-50..inf]", "\u00b0C").getType().getHigh(), node.getNumber().getType().getHigh(), 0);
		});
	}

	@Test
	public void aWrongFieldSaysWhyAndChangesNothing() throws Exception {
		onEventThread(() -> {
			open();
			String[][] wrong = { {"numberLowest", "low", "Type a number."}, {"numberHighest", "1,000", "Type the number without a sign for thousands."},
					{"numberHighest", "-3", "The lowest value must be below the highest."}, {"numberSteps", "0", "Type a whole number from 1 to 1,000."},
					{"numberSteps", "1001", "Type a whole number from 1 to 1,000."}, {"numberSteps", "2.5", "Type a whole number from 1 to 1,000."} };
			for (String[] each : wrong) {
				open();
				type(each[0], each[1]);
				press();
				assertEquals(each[2], says());
				assertEquals("the text stays", each[1], find(pane, JTextField.class, each[0]).getText());
				assertEquals("error", find(pane, JTextField.class, each[0]).getClientProperty("JComponent.outline"));
				assertNull(node.getNumber());
				type(each[0], "7");
				assertNull("typing takes the message away", says());
			}
		});
	}

	@Test
	public void theUserIsAskedBeforeStatesGoAway() throws Exception {
		onEventThread(() -> {
			node.removeAllPossibleValues();
			for (String state : new String[] {"low", "medium", "high"}) {
				controller.addPossibleValue(node, state);
			}
			node.setTableFunction("[ high = 1 ]");
			open();
			answer = false;
			press();
			assertNull(node.getNumber());
			assertEquals(3, node.getPossibleValueLinkList().size());
			assertEquals("Make Temperature a number?", asked.get(0).title);
			assertEquals("Its 3 states go away: ", asked.get(0).lines.get(0).substring(0, 22));
			assertEquals(Arrays.asList("The table stays as it is and must be written for a number.", "This can't be undone."),
					asked.get(0).lines.subList(1, 3));
			answer = true;
			press();
			assertEquals(number("Real[0..100]", null), node.getNumber());
			assertTrue(node.getPossibleValueLinkList().isEmpty());
		});
	}

	@Test
	public void findingsThatDoNotFitAreNamed() throws Exception {
		onEventThread(() -> {
			controller.getModelController().makeNumber(node, number("Real[0..100]", "\u00b0C"));
			observe(28.5);
			open();
			type("numberHighest", "20");
			answer = false;
			press();
			assertEquals("Change Temperature?", asked.get(0).title);
			assertEquals(Arrays.asList("1 finding goes away: Temperature = 28.5.", "This can't be undone."), asked.get(0).lines);
			assertEquals("Change and remove it", asked.get(0).change);
			assertEquals(1, node.getRandomVariableFindingList().size());
			type("numberHighest", "200");
			press();
			assertEquals("28.5 fits, so there is nothing to ask", 1, asked.size());
			assertEquals(200, node.getNumber().getType().getHigh(), 0);
		});
	}

	@Test
	public void aNumberGetsStatesAgain() throws Exception {
		onEventThread(() -> {
			controller.getModelController().makeNumber(node, number("Real[0..100]", null));
			open();
			Set<String> names = new HashSet<String>(mebn.getNamesUsed());
			answer = false;
			JTextField name = nameOfState(pane);
			name.setText("high");
			enter(name);
			assertEquals("Give Temperature states?", asked.get(0).title);
			assertEquals(names, mebn.getNamesUsed());
			assertTrue(node.getNumber() != null);
			answer = true;
			name.setText("high");
			enter(name);
			assertNull(node.getNumber());
			assertEquals("high", node.getPossibleValueLinkList().get(0).getState().getName());
		});
	}

	/** The first field for a name in the page; it has no name of its own. */
	private static JTextField nameOfState(Container in) {
		for (Component each : in.getComponents()) {
			if (each instanceof JTextField && each.getName() == null) {
				return (JTextField) each;
			}
			JTextField inside = each instanceof Container ? nameOfState((Container) each) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private static void enter(JTextField field) {
		for (java.awt.event.KeyListener each : field.getKeyListeners()) {
			each.keyPressed(new java.awt.event.KeyEvent(field, java.awt.event.KeyEvent.KEY_PRESSED, 0, 0, java.awt.event.KeyEvent.VK_ENTER, '\n'));
		}
	}

	@Test
	public void aFindingIsTypedAndRefusedBesideItsField() throws Exception {
		onEventThread(() -> {
			controller.getModelController().makeNumber(node, number("Real[-50..150]", "\u00b0C"));
			FindingArgumentPane finding = new FindingArgumentPane(node, controller);
			JLabel limits = find(finding, JLabel.class, "findingLimits");
			assertEquals("-50 to 150 \u00b0C", limits.getText());
			finding.getNumberField().setText("280");
			assertFalse(finding.isNumberRight());
			assertEquals("<html>Temperature goes from -50 to 150 \u00b0C.</html>", limits.getText());
			finding.getNumberField().setText("28.4");
			assertEquals("-50 to 150 \u00b0C", limits.getText());
			assertTrue(finding.isNumberRight());
			assertEquals(NumberEntity.of(28.4), finding.getState());
			Locale.setDefault(new Locale("pt", "BR"));
			finding.getNumberField().setText("28,4");
			assertTrue(finding.isNumberRight());
			assertEquals(NumberEntity.of(28.4), finding.getState());
		});
	}

	@Test
	public void oneLimitAndLongLists() {
		ResidentNode one = new ResidentNode("Temperature", new unbbayes.prs.mebn.MFrag("Sensor", new MultiEntityBayesianNetwork("Rooms")));
		one.setNumber(number("Real[-50..inf]", "\u00b0C"));
		assertEquals("-50 \u00b0C or more", NumberWords.limits(one.getNumber().getType()));
		assertEquals("", NumberWords.limits(NumericType.REAL));
		assertTrue(NumberWords.refusal(one, "-51").endsWith(" has no value below -50 \u00b0C."));
		assertNull(NumberWords.refusal(one, "-50"));
		assertEquals("a, b, c, d, e and 2 more", NumberWords.list(Arrays.asList("a", "b", "c", "d", "e", "f", "g"), ", "));
	}
}
