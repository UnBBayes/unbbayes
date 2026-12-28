package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.lang.reflect.Proxy;
import java.util.Collections;
import java.util.Locale;
import java.util.function.Function;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JRadioButton;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.junit.Test;

import unbbayes.actions.NumberAnswer;
import unbbayes.controller.SENController;
import unbbayes.draw.UShape;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.BinEdges;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.NumericSummary;
import unbbayes.prs.bn.numeric.NumericTables;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/** The small window about a number of a compiled network (#4031, part A2). */
public class KnownPanelTest extends NumbersInWindow {

	private ProbabilisticNode faulty;
	private ProbabilisticNode load;
	private ProbabilisticNode heat;
	private ProbabilisticNode alarm;

	private void machine() throws Throwable {
		faulty = yesNo("Faulty", 0.1);
		load = number("Load", NumericType.real(0, 100).withUnit("kW"), "truncate(normal(60, 15), 0, 100)", 32);
		heat = number("Temperature", NumericType.real(0, 200).withUnit("\u00b0C"), "case { Faulty = yes -> truncate(normal(40 + 0.9 * Load, 8),"
				+ " 0, 200); else -> truncate(normal(40 + 0.5 * Load, 5), 0, 200) }", 32, faulty, load);
		alarm = child("Alarm", "case { Temperature >= 90 -> yes; else -> no }", heat);
		open();
	}

	private <T> T onEdt(java.util.concurrent.Callable<T> what) throws Throwable {
		Object[] result = new Object[1];
		EdtTestSupport.runOnEdt(() -> result[0] = what.call());
		@SuppressWarnings("unchecked")
		T found = (T) result[0];
		return found;
	}

	private boolean see(Node node) throws Throwable {
		return onEdt(() -> window.openNumber(node));
	}

	private KnownPanel panel() {
		return window.getNumberWindow().getPanel();
	}

	private static Component find(Container in, Function<Component, Boolean> is) {
		for (Component each : in.getComponents()) {
			Component found = is.apply(each) ? each : each instanceof Container ? find((Container) each, is) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	@SuppressWarnings("unchecked")
	private <T extends Component> T part(String name) {
		Component found = find(panel(), each -> name.equals(each.getName()));
		assertNotNull(name, found);
		return (T) found;
	}

	/** @return the text of a part, with ordinary spaces; null if it isn't shown */
	private String text(String name) throws Throwable {
		return onEdt(() -> {
			Component part = part(name);
			String text = part instanceof JLabel ? ((JLabel) part).getText() : part instanceof JButton ? ((JButton) part).getText()
					: ((JTextComponent) part).getText();
			return part.isVisible() ? text.replace('\u00a0', ' ') : null;
		});
	}

	private void type(String field, String text) throws Throwable {
		EdtTestSupport.runOnEdt(() -> KnownPanelTest.this.<JTextField>part(field).setText(text));
	}

	private void enter(String field) throws Throwable {
		EdtTestSupport.runOnEdt(() -> KnownPanelTest.this.<JTextField>part(field).postActionEvent());
	}

	private void click(String button) throws Throwable {
		EdtTestSupport.runOnEdt(() -> KnownPanelTest.this.<javax.swing.AbstractButton>part(button).doClick(0));
	}

	private boolean isChosen(String choice) throws Throwable {
		return onEdt(() -> KnownPanelTest.this.<JRadioButton>part(choice).isSelected());
	}

	private void assertObserved(ProbabilisticNode node, double low, double high) {
		NumericFinding found = answer().getObserved(node);
		assertNotNull(found);
		assertEquals(low, found.getLow(), 0);
		assertEquals(high, found.getHigh(), 0);
	}

	@Test
	public void whatItSaysBeforeAndAfterEvidence() throws Throwable {
		machine();
		assertTrue(see(heat));
		assertEquals("Temperature", text("knownTitle"));
		assertEquals("The average is 72.3 \u00b0C. In 9 of 10 cases it is between 56 and 95 \u00b0C.", text("knownSentence"));
		assertEquals("The curve shows only 40 to 130 \u00b0C.", text("knownNote"));
		assertEquals("90", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownLimit").getText())); // the limit of Alarm
		assertEquals("6.9%", text("knownChanceIs"));
		assertEquals("that of the alarm", 0.069, alarm.getMarginalAt(0), 5e-4);
		assertEquals("\u2248 Close, not exact", text("knownCloseTitle"));
		assertEquals("Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps.", text("knownCloseWhy"));
		assertTrue(isChosen("knownNothingChoice"));

		type("knownFrom", "80");
		assertTrue("typing chooses the line", isChosen("knownFromChoice"));
		assertNull("not yet", answer().getObserved(heat));
		type("knownTo", "92");
		enter("knownTo");
		assertObserved(heat, 80, 92);
		assertEquals("Between 80 and 92 \u00b0C, the average is now 84.4 \u00b0C. It was 72.3 \u00b0C.", text("knownSentence"));
		assertEquals("before any evidence", text("knownNote"));
		assertEquals("why it is close comes first", "Temperature uses the value of Load in a formula. UnBBayes calculates it in 32 steps. "
				+ "For this answer, a calculation step also ends at 80 and at 92. Your network didn't change.", text("knownCloseWhy"));
		assertEquals("7.1%", text("knownChanceIs"));

		type("knownLimit", "85");
		enter("knownLimit");
		assertEquals("a question isn't evidence", 80, answer().getObserved(heat).getLow(), 0);
		String chance = text("knownChanceIs");
		assertTrue(chance, chance.matches("[34]\\d\\.\\d%"));

		type("knownIs", "88");
		enter("knownIs");
		assertTrue(answer().getObserved(heat).isValue());
		assertEquals("It is 88 \u00b0C. Before any evidence, the average was 72.3 \u00b0C.", text("knownSentence"));
		assertFalse("its chance is 0 or 100%", onEdt(() -> part("knownLimit").getParent().isVisible()));

		see(load);
		assertTrue(text("knownSentence"), text("knownSentence").startsWith("The average is now 75.2 kW. It was 59.8 kW. In 9 of 10 cases"));
		see(heat);
		click("knownNothingChoice");
		assertNull(answer().getObserved(heat));
		assertEquals("The average is 72.3 \u00b0C. In 9 of 10 cases it is between 56 and 95 \u00b0C.", text("knownSentence"));
		assertEquals("", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownIs").getText()));
	}

	@Test
	public void oneEndCanStayEmpty() throws Throwable {
		machine();
		see(heat);
		type("knownFrom", "90");
		enter("knownFrom");
		assertObserved(heat, 90, Double.POSITIVE_INFINITY);
		assertTrue(text("knownSentence"), text("knownSentence").startsWith("With 90 \u00b0C or more, the average is now"));
		assertEquals("", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownTo").getText()));

		type("knownFrom", "");
		enter("knownFrom");
		assertEquals("! Type a number.", text("knownRefusal"));
		assertObserved(heat, 90, Double.POSITIVE_INFINITY);

		type("knownFrom", "88");
		type("knownTo", "88");
		enter("knownTo");
		assertTrue("a real number from 88 to 88", answer().getObserved(heat).isValue());
	}

	/** The text stays in its field with the reason below it, and the evidence from before stays too. */
	@Test
	public void whatCannotBeUsed() throws Throwable {
		machine();
		see(heat);
		type("knownIs", "88");
		enter("knownIs");
		type("knownIs", "250");
		enter("knownIs");
		assertEquals("! This isn't used. Temperature goes from 0 to 200 \u00b0C.", text("knownRefusal"));
		assertEquals("250", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownIs").getText()));
		assertNotNull(onEdt(() -> KnownPanelTest.this.<JComponent>part("knownIs").getClientProperty("JComponent.outline")));
		assertObserved(heat, 88, 88);
		EdtTestSupport.runOnEdt(() -> window.refreshNumber()); // another answer about the same evidence
		assertEquals("250", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownIs").getText()));

		type("knownIs", "hot");
		enter("knownIs");
		assertNotNull(text("knownRefusal"));
		assertNull(text("knownSwap"));

		type("knownFrom", "92");
		type("knownTo", "80");
		enter("knownTo");
		assertEquals("! This isn't used. The first number must be the smaller one.", text("knownRefusal"));
		assertObserved(heat, 88, 88);
		assertEquals("Swap them", text("knownSwap"));
		click("knownSwap");
		assertObserved(heat, 80, 92);
		assertNull(text("knownRefusal"));
		assertNull(text("knownSwap"));
		assertNull(onEdt(() -> KnownPanelTest.this.<JComponent>part("knownFrom").getClientProperty("JComponent.outline")));
	}

	/** Enter tries a text again, and a reason that came from other evidence goes away with that evidence. */
	@Test
	public void afterARefusalItCanBeTriedAgain() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> alarm.addFinding(0));
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().propagate());
		see(heat);
		type("knownIs", "50");
		enter("knownIs");
		assertNotNull("the alarm is on from 90", text("knownRefusal"));
		assertNull(answer().getObserved(heat));

		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().initialize()); // takes all evidence back
		assertNull("it isn't true any more", text("knownRefusal"));
		assertEquals("50", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownIs").getText()));
		assertNull("only Enter or leaving the field uses it", answer().getObserved(heat));
		enter("knownIs");
		assertObserved(heat, 50, 50);

		type("knownIs", "250");
		enter("knownIs");
		String outside = text("knownRefusal");
		assertNotNull(outside);
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().propagate());
		assertEquals("that is true with any evidence", outside, text("knownRefusal"));
	}

	/** Java takes the focus away from a field that is removed, after the window was closed. */
	@Test
	public void closingUsesNothing() throws Throwable {
		machine();
		for (boolean isEdited : new boolean[] { false, true }) {
			see(heat);
			type("knownIs", "88");
			JTextField field = part("knownIs");
			KnownPanel closed = panel();
			EdtTestSupport.runOnEdt(() -> {
				if (isEdited) {
					window.changeToPNEditionPane();
				} else {
					closed.getActionMap().get("close").actionPerformed(null);
				}
				leave(field);
			});
			assertNull(panel());
			assertNull(answer().getObserved(heat));
		}
	}

	/** A click on another number uses what was typed, as leaving the field does. */
	@Test
	public void anotherNumberUsesWhatWasTyped() throws Throwable {
		machine();
		see(heat);
		type("knownIs", "88");
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectNode(load));
		assertSame(load, panel().getNode());
		assertObserved(heat, 88, 88);
		assertNull(answer().getObserved(load));
	}

	private static void leave(JTextField field) {
		for (FocusListener each : field.getFocusListeners()) {
			each.focusLost(new FocusEvent(field, FocusEvent.FOCUS_LOST));
		}
	}

	/** If other ends of the steps make a table too large, the ends that are there already can be used. */
	@Test
	public void theNearestEndsThatExist() throws Throwable {
		load = number("Load", NumericType.real(0, 100), "uniform(0, 100)", 4);
		heat = number("Heat", NumericType.real(0, 200), "truncate(normal(Load, 5), 0, 200)", 4, load);
		open();
		see(load);
		String limit = System.getProperty(NumericTables.MAX_CELLS_PROPERTY);
		try {
			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, "17");
			type("knownFrom", "30");
			type("knownTo", "60");
			enter("knownTo");
			assertEquals("! With ends at 30 and 60, Heat is too large to calculate.", text("knownRefusal"));
			assertNull(answer().getObserved(load));
			assertEquals("Use 25 to 75", text("knownWider"));
			click("knownWider");
			assertObserved(load, 25, 75);
			assertNull(text("knownWider"));
		} finally {
			if (limit == null) {
				System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
			} else {
				System.setProperty(NumericTables.MAX_CELLS_PROPERTY, limit);
			}
		}
	}

	/** A formula sees only the average of each step, so a reading far out gives an answer that can be far off. */
	@Test
	public void oneWideStep() throws Throwable {
		heat = number("Temperature", NumericType.real(0, 200).withUnit("\u00b0C"), "truncate(normal(80, 15), 0, 200)", 32);
		ProbabilisticNode reading = number("Reading", NumericType.REAL.withUnit("\u00b0C"), "normal(Temperature, 2)", 32, heat);
		open();
		see(heat);
		assertNull(text("knownFarOff"));
		see(reading);
		type("knownIs", "130");
		enter("knownIs");
		assertNull("it is known", text("knownFarOff"));
		see(heat);
		assertEquals("! This can be far off", text("knownFarOff"));
		String why = text("knownFarOffWhy");
		assertTrue(why, why.matches("Most of the answer is in one step, 1\\d\\d(\\.\\d)? to 200 \u00b0C\\. With more steps there it gets closer\\."));
		assertNull("that would say too little", text("knownCloseTitle"));
		assertTrue(rows("Temperature").toString(), rows("Temperature").get(0).startsWith("average: ! 11"));
		assertTrue(rows("Temperature").toString(), rows("Temperature").get(1).startsWith("9 of 10 cases: ! 1"));
		assertEquals("! one wide step", unbbayes.gui.NumberTexts.wideStep(answer().getNumber(heat)));

		see(reading);
		type("knownIs", "80");
		enter("knownIs");
		see(heat);
		assertNull(text("knownFarOff"));
		assertEquals("\u2248 Close, not exact", text("knownCloseTitle"));
	}

	/** A temperature around 80 and a reading of it, with evidence about something else too. */
	private ProbabilisticNode reading(double value) throws Throwable {
		faulty = yesNo("Faulty", 0.1);
		heat = number("Temperature", NumericType.real(0, 200).withUnit("\u00b0C"), "truncate(normal(80, 15), 0, 200)", 32);
		ProbabilisticNode reading = number("Reading", NumericType.REAL.withUnit("\u00b0C"), "normal(Temperature, 2)", 32, heat);
		open();
		EdtTestSupport.runOnEdt(() -> faulty.addFinding(1));
		propagate();
		observe(reading, value);
		see(heat);
		return reading;
	}

	private void observe(ProbabilisticNode node, double value) throws Throwable {
		assertNull(onEdt(() -> window.getController().getSENController().observe(node, NumericFinding.value(value))));
	}

	private void assertNineOfTen(double low, double high) {
		NumericSummary.End[] ends = answer().getNumber(heat).getNineOfTen();
		assertEquals(low, ends[0].getValue(), 0.4);
		assertEquals(high, ends[1].getValue(), 0.4);
	}

	/** The evidence stays, one Undo takes it all back, and other readings are as close as before. */
	@Test
	public void addStepsThere() throws Throwable {
		ProbabilisticNode reading = reading(130);
		NumericPart before = heat.getNumericPart();
		assertEquals("Add steps there", text("knownAddSteps"));
		assertStatusEnds(" \u00b7 ! can be far off");
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectNode(heat));
		assertSelected(heat);
		click("knownAddSteps");
		assertSelected(heat);
		assertStatusEnds(" \u00b7 \u2248 is close, not exact");
		assertNull(text("knownFarOff"));
		assertNull(text("knownAddSteps"));
		assertNull(text("knownRefusal"));
		assertNineOfTen(125.7, 132.4);
		assertObserved(reading, 130, 130);
		assertEquals(1, faulty.getEvidence());
		NumericPart after = heat.getNumericPart();
		assertEquals("Steps grow with the new ends", 32 + after.getUserEdges().size(), after.getWantedBins());
		assertTrue(after.getUserEdges().toString(), after.getUserEdges().size() >= 21);

		SENController evidence = window.getController().getSENController();
		EdtTestSupport.runOnEdt(evidence::undoEvidence);
		assertSelected(heat);
		assertStatusEnds(" \u00b7 ! can be far off");
		assertEquals(before, heat.getNumericPart());
		assertEquals("! This can be far off", text("knownFarOff"));
		assertEquals("Add steps there", text("knownAddSteps"));
		assertObserved(reading, 130, 130);
		assertEquals(1, faulty.getEvidence());
		EdtTestSupport.runOnEdt(evidence::redoEvidence);
		assertSelected(heat);
		assertStatusEnds(" \u00b7 \u2248 is close, not exact");
		assertEquals(after, heat.getNumericPart());
		assertNineOfTen(125.7, 132.4);

		observe(reading, 80);
		assertNineOfTen(76.7, 83.3);
		for (int i = 0; i < 3; i++) { // 80, the steps, 130
			EdtTestSupport.runOnEdt(evidence::undoEvidence);
		}
		assertEquals(before, heat.getNumericPart());
		assertNull(answer().getObserved(reading));
		assertEquals(1, faulty.getEvidence());
	}

	private void assertSelected(Node node) throws Throwable {
		assertEquals(Collections.singletonList(node), onEdt(() -> window.getGraphPane().getSelectedGroup()));
		assertSame(node, onEdt(() -> window.getController().getSelectedNode()));
	}

	/** The status line explains each sign once, and only those that are shown. */
	private void assertStatusEnds(String signs) throws Throwable {
		String status = onEdt(() -> window.getStatus().getText());
		assertTrue(status, status.endsWith(signs));
		assertEquals(status, status.length() - signs.length(), status.indexOf(" \u00b7 "));
	}

	/** In edit mode it is one step too, and if it was taken back before, there is nothing left to undo. */
	@Test
	public void addedStepsInEditMode() throws Throwable {
		reading(120);
		NumericPart before = heat.getNumericPart();
		click("knownAddSteps");
		assertNineOfTen(115.9, 122.6);
		NumericPart after = heat.getNumericPart();
		GraphPane canvas = window.getGraphPane();
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		assertTrue(canvas.canUndo());
		EdtTestSupport.runOnEdt(canvas::undo);
		assertEquals(before, heat.getNumericPart());
		assertFalse(canvas.canUndo());
		EdtTestSupport.runOnEdt(canvas::redo);
		assertEquals(after, heat.getNumericPart());
		EdtTestSupport.runOnEdt(canvas::undo);

		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		observe((ProbabilisticNode) network.getNode("Reading"), 120);
		see(heat);
		click("knownAddSteps");
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().undoEvidence());
		assertEquals(before, heat.getNumericPart());
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		assertFalse("the evidence's Undo took it back", canvas.canUndo());
		assertEquals(before, heat.getNumericPart());
	}

	/** The tab <i>Accuracy</i> shows the steps that the number has now. */
	@Test
	public void accuracyShowsTheAddedSteps() throws Throwable {
		reading(130);
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().showCPT(heat));
		assertEquals("32", accuracySteps());
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		observe((ProbabilisticNode) network.getNode("Reading"), 130);
		see(heat);
		click("knownAddSteps");
		int more = heat.getNumericPart().getWantedBins();
		assertTrue(more > 32);
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		assertEquals(String.valueOf(more), accuracySteps());

		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		observe((ProbabilisticNode) network.getNode("Reading"), 160);
		see(heat);
		click("knownAddSteps");
		assertTrue(heat.getNumericPart().getWantedBins() > more);
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().undoEvidence());
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		assertEquals(String.valueOf(more), accuracySteps());
	}

	private String accuracySteps() throws Throwable {
		return onEdt(() -> {
			Component steps = find(window.getNetWindowEdition(), each -> "steps".equals(each.getName()));
			assertNotNull(steps);
			return ((JTextField) steps).getText();
		});
	}

	/** As many rounds as fit; what was added before that stays. */
	@Test
	public void whenMoreStepsWouldBeTooMany() throws Throwable {
		String before = System.getProperty(NumericTables.MAX_CELLS_PROPERTY);
		try {
			ProbabilisticNode reading = reading(130);
			int cells = reading.getProbabilityFunction().tableSize();
			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, String.valueOf(cells + 100));
			EdtTestSupport.runOnEdt(() -> window.refreshNumber());
			assertEquals("! This can be far off", text("knownFarOff"));
			assertNull("not one round fits", text("knownAddSteps"));

			System.setProperty(NumericTables.MAX_CELLS_PROPERTY, String.valueOf(cells / 32 * 55));
			EdtTestSupport.runOnEdt(() -> window.refreshNumber());
			click("knownAddSteps");
			int steps = heat.getStatesSize();
			assertTrue("one round: " + steps, steps > 32 && steps <= 55);
			assertObserved(reading, 130, 130);
			assertEquals(1, faulty.getEvidence());
		} finally {
			if (before == null) {
				System.clearProperty(NumericTables.MAX_CELLS_PROPERTY);
			} else {
				System.setProperty(NumericTables.MAX_CELLS_PROPERTY, before);
			}
		}
	}

	/** What the first round added stays, and the window says so. */
	@Test
	public void canceledAfterTheFirstRound() throws Throwable {
		ProbabilisticNode reading = reading(130);
		NumericPart before = heat.getNumericPart();
		SENController evidence = window.getController().getSENController();
		int[] first = { 0 };
		EdtTestSupport.runOnEdt(() -> evidence.getInferenceAlgorithm().addInferencceAlgorithmListener(
				(IInferenceAlgorithmListener) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IInferenceAlgorithmListener.class },
						(proxy, method, arguments) -> {
							if (method.getName().equals("onBeforePropagate") && first[0] >= 0) {
								if (first[0] > 0 && heat.getStatesSize() > first[0]) {
									first[0] = -1;
									throw new java.util.concurrent.CancellationException();
								}
								first[0] = heat.getStatesSize();
							}
							return method.getName().equals("equals") ? proxy == arguments[0] : method.getName().equals("hashCode") ? 1 : null;
						})));
		click("knownAddSteps");
		assertEquals("it was canceled", -1, first[0]);
		assertEquals("Canceled. Some steps were added already. Undo takes them back.", text("knownSomeSteps"));
		assertNull("nothing went wrong", text("knownRefusal"));
		assertTrue(heat.getNumericPart().getWantedBins() > before.getWantedBins());
		assertObserved(reading, 130, 130);
		EdtTestSupport.runOnEdt(evidence::undoEvidence);
		assertEquals(before, heat.getNumericPart());
		assertNull("it is about the last answer only", text("knownSomeSteps"));
	}

	/** <i>Cancel</i> while the first round is calculated: nothing was added, so nothing stays and there is nothing to take back. */
	@Test
	public void canceledInTheFirstRound() throws Throwable {
		ProbabilisticNode reading = reading(130);
		NumericPart before = heat.getNumericPart();
		String average = rows("Temperature").get(0);
		SENController evidence = window.getController().getSENController();
		boolean undo = onEdt(() -> window.getGraphPane().getUndoManager().canUndo());
		boolean[] cancels = { true };
		EdtTestSupport.runOnEdt(() -> evidence.getInferenceAlgorithm().addInferencceAlgorithmListener(
				(IInferenceAlgorithmListener) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IInferenceAlgorithmListener.class },
						(proxy, method, arguments) -> {
							if (method.getName().equals("onBeforePropagate") && cancels[0]) {
								cancels[0] = false;
								throw new java.util.concurrent.CancellationException();
							}
							return method.getName().equals("equals") ? proxy == arguments[0] : method.getName().equals("hashCode") ? 1 : null;
						})));
		click("knownAddSteps");
		assertFalse("it was canceled", cancels[0]);
		assertEquals("! Canceled. Your evidence is as it was before.", text("knownRefusal"));
		assertNull("no steps were added", text("knownSomeSteps"));
		assertEquals(before, heat.getNumericPart());
		assertObserved(reading, 130, 130);
		assertEquals(1, faulty.getEvidence());
		assertEquals(average, rows("Temperature").get(0));
		assertEquals(undo, onEdt(() -> window.getGraphPane().getUndoManager().canUndo()));
		assertEquals("it can be tried again", "Add steps there", text("knownAddSteps"));
	}

	/** If a round fails, the network, the evidence and the answer are as before, and the window says why. */
	@Test
	public void aFailureChangesNothing() throws Throwable {
		ProbabilisticNode reading = reading(130);
		NumericPart before = heat.getNumericPart();
		String average = rows("Temperature").get(0);
		SENController evidence = window.getController().getSENController();
		boolean[] fails = { true };
		EdtTestSupport.runOnEdt(() -> evidence.getInferenceAlgorithm().addInferencceAlgorithmListener(
				(IInferenceAlgorithmListener) Proxy.newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IInferenceAlgorithmListener.class },
						(proxy, method, arguments) -> {
							if (method.getName().equals("onBeforePropagate") && fails[0]) {
								fails[0] = false;
								throw new NumericModelException("Temperature: a failure for the test");
							}
							return method.getName().equals("equals") ? proxy == arguments[0] : method.getName().equals("hashCode") ? 1 : null;
						})));
		click("knownAddSteps");
		assertFalse("it has failed", fails[0]);
		assertNotNull(text("knownRefusal"));
		assertEquals(before, heat.getNumericPart());
		assertObserved(reading, 130, 130);
		assertEquals(1, faulty.getEvidence());
		assertEquals(average, rows("Temperature").get(0));
		assertEquals("Add steps there", text("knownAddSteps"));

		click("knownAddSteps");
		NumericPart after = heat.getNumericPart();
		assertTrue(after.getWantedBins() > before.getWantedBins());
		fails[0] = true;
		EdtTestSupport.runOnEdt(() -> {
			try {
				evidence.undoEvidence();
				fail("the calculation failed");
			} catch (NumericModelException e) {
				assertEquals("Temperature: a failure for the test", e.getMessage());
			}
		});
		assertEquals("a failed Undo changes nothing either", after, heat.getNumericPart());
		assertObserved(reading, 130, 130);
		EdtTestSupport.runOnEdt(evidence::propagate);
		assertNineOfTen(125.7, 132.4);
	}

	/** A table that somebody filled in has a column for each step, so they can't change. */
	@Test
	public void noButtonIfTheStepsCannotChange() throws Throwable {
		heat = number("Temperature", NumericType.real(0, 200).withUnit("\u00b0C"), "truncate(normal(80, 15), 0, 200)", 32);
		ProbabilisticNode reading = number("Reading", NumericType.REAL.withUnit("\u00b0C"), "normal(Temperature, 2)", 32, heat);
		ProbabilisticNode own = add("Own", YES_NO, heat);
		NumericTables.compute(network);
		for (int i = 0; i < own.getProbabilityFunction().tableSize(); i++) {
			own.getProbabilityFunction().setValue(i, i % 4 == 0 || i % 4 == 3 ? 0.9f : 0.1f);
		}
		open();
		observe(reading, 130);
		see(heat);
		assertEquals("! This can be far off", text("knownFarOff"));
		assertNull(text("knownAddSteps"));
	}

	/** The picture has nothing below 250, and is even from there on. A step ends at 250 already, only to have enough of them. */
	@Test
	public void nothingIsDrawnOutsideTheRange() throws Throwable {
		ProbabilisticNode orders = number("Orders", NumericType.whole(0, 500), "uniform(100, 299)", 32);
		open();
		assertTrue(orders.getNumericPart().getEdges().getEdges(BinEdges.Origin.AUTOMATIC).contains(250.0));
		see(orders);
		type("knownFrom", "250");
		enter("knownFrom");
		NumberAnswer shown = answer().getNumber(orders);
		for (int i = 0; i < shown.getHeights().length; i++) {
			double at = shown.getValues()[i];
			assertEquals("from " + at, at >= 250 && at < 300 ? 1 : 0, shown.getHeights()[i], 1e-3);
		}
	}

	/** Nothing uses its value, so the answer is exact, and only the ends of the evidence are there to tell. */
	@Test
	public void anExactAnswerSaysOnlyWhereAStepEnds() throws Throwable {
		ProbabilisticNode alone = number("Alone", NumericType.real(0, 100), "truncate(normal(60, 15), 0, 100)", 32);
		open();
		see(alone);
		assertNull(text("knownCloseWhy"));
		type("knownFrom", "41.7");
		enter("knownFrom");
		assertNull(text("knownCloseTitle"));
		assertEquals("For this answer, a calculation step also ends at 41.7. Your network didn't change.", text("knownCloseWhy"));
	}

	/** For shares that were filled in, only ends of steps can be chosen. */
	@Test
	public void shares() throws Throwable {
		ProbabilisticNode age = number("Age", NumericType.REAL.withUnit("years"), "bins { 0..5: 0.3, 5..10: 0.4, 10..20: 0.3 }", 32);
		ProbabilisticNode whole = number("Whole", NumericType.whole(0, 99), "bins { 0..20: 0.1, 20..50: 0.2, 50..80: 0.3, 80..99: 0.4 }", 32);
		open();
		see(age);
		assertEquals("Most likely 5 to 10 years: 40.0%.", text("knownSentence"));
		assertEquals("There is no average, because you filled in the chance of each step and nothing inside it.", text("knownWhy"));
		assertEquals("A value counts as its whole step.", text("knownCounts"));
		assertEquals("0, 5, 10", items("knownFrom"));
		assertEquals("5, 10, 20", items("knownTo"));
		assertEquals("5, 10", items("knownLimit"));
		assertEquals("30.0%", text("knownChanceIs"));

		choose("knownTo", "5"); // from 0
		assertObserved(age, 0, 5);
		choose("knownFrom", "10");
		assertObserved(age, 10, 20);
		type("knownIs", "8.4");
		enter("knownIs");
		assertEquals("counts as 5 to 10 years", text("knownCounts"));
		assertNull(text("knownWhy"));

		see(whole);
		assertEquals("0, 20, 50, 80", items("knownFrom"));
		assertEquals("19, 49, 79, 99", items("knownTo"));
		choose("knownFrom", "20");
		choose("knownTo", "49");
		assertObserved(whole, 20, 49);
	}

	private String items(String list) throws Throwable {
		return onEdt(() -> {
			JComboBox<?> box = part(list);
			StringBuilder all = new StringBuilder();
			for (int i = 0; i < box.getItemCount(); i++) {
				all.append(i == 0 ? "" : ", ").append(box.getItemAt(i));
			}
			return all.toString();
		});
	}

	private void choose(String list, String item) throws Throwable {
		EdtTestSupport.runOnEdt(() -> KnownPanelTest.this.<JComboBox<?>>part(list).setSelectedItem(item));
	}

	@Test
	public void undoShowsInTheFieldsToo() throws Throwable {
		machine();
		see(heat);
		type("knownIs", "88");
		enter("knownIs");
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().undoEvidence());
		assertTrue(isChosen("knownNothingChoice"));
		assertTrue(text("knownSentence"), text("knownSentence").startsWith("The average is 72.3"));
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().redoEvidence());
		assertTrue(isChosen("knownValueChoice"));
		assertEquals("88", onEdt(() -> KnownPanelTest.this.<JTextField>part("knownIs").getText()));
	}

	@Test
	public void decimalCommas() throws Throwable {
		Locale.setDefault(new Locale("pt", "BR"));
		machine();
		see(heat);
		assertTrue(text("knownSentence"), text("knownSentence").contains("72,3"));
		assertEquals("6,9%", text("knownChanceIs"));
		type("knownIs", "88,5");
		enter("knownIs");
		assertObserved(heat, 88.5, 88.5);
	}

	/** A double-click or Enter opens it, on the card and in the list of nodes, whose row stays open. */
	@Test
	public void howItOpensAndCloses() throws Throwable {
		machine();
		assertFalse("states have no small window", see(faulty));
		assertNull(panel());

		UShape card = card(heat);
		doubleClick(card, card.getWidth() / 2, 12);
		assertSame(heat, panel().getNode());
		assertEquals("the name isn't edited", UShape.STATE_SELECTED, card.getState());
		EdtTestSupport.runOnEdt(() -> panel().getActionMap().get("close").actionPerformed(null));
		assertNull(panel());

		EvidenceTree tree = window.getEvidenceTree();
		TreePath row = onEdt(() -> {
			DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
			for (int i = 0; i < root.getChildCount(); i++) {
				if (root.getChildAt(i).toString().equals("Load")) {
					return new TreePath(((DefaultMutableTreeNode) root.getChildAt(i)).getPath());
				}
			}
			throw new AssertionError();
		});
		EdtTestSupport.runOnEdt(() -> tree.expandPath(row));
		Rectangle at = onEdt(() -> tree.getPathBounds(row));
		doubleClick(tree, at.x + 5, at.y + at.height / 2);
		assertSame(load, panel().getNode());
		assertTrue(onEdt(() -> tree.isExpanded(row)));

		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectNode(heat));
		assertSame("it goes to the number that is selected", heat, panel().getNode());
		EdtTestSupport.runOnEdt(() -> window.getGraphPane().selectNode(faulty));
		assertSame("states aren't a number", heat, panel().getNode());

		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		assertNull(panel());
		assertFalse("only a compiled network has answers", see(heat));
	}

	@Test
	public void enterOpensIt() throws Throwable {
		machine();
		KeyStroke enter = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);
		EdtTestSupport.runOnEdt(() -> {
			GraphPane canvas = window.getGraphPane();
			canvas.selectNode(heat);
			assertTrue(canvas.processKeyBinding(enter, new KeyEvent(canvas, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n'),
					JComponent.WHEN_FOCUSED, true));
			assertSame(heat, panel().getNode());
			window.getNumberWindow().close();
			EvidenceTree tree = window.getEvidenceTree();
			for (int i = 0; i < tree.getRowCount(); i++) {
				if (tree.getPathForRow(i).getLastPathComponent().toString().equals("Load")) {
					tree.setSelectionRow(i);
				}
			}
			assertTrue(tree.processKeyBinding(enter, new KeyEvent(tree, KeyEvent.KEY_PRESSED, 0, 0, KeyEvent.VK_ENTER, '\n'),
					JComponent.WHEN_FOCUSED, true));
			assertSame(load, panel().getNode());
		});
	}

	/** It never lies over the card of its own number, also after the window, the zoom or the canvas has changed. */
	@Test
	public void whereItIs() throws Throwable {
		machine();
		EdtTestSupport.runOnEdt(() -> {
			JFrame around = new JFrame();
			around.setContentPane(window);
			around.addNotify(); // laid out, but not on the screen
			around.setSize(1100, 700);
			around.validate();
			for (Node node : new Node[] { heat, load }) {
				for (double zoom : new double[] { 1, 0.6 }) {
					window.getGraphPane().setZoom(zoom);
					around.validate();
					assertTrue(window.openNumber(node));
					Component frame = SwingUtilities.getAncestorNamed("numberWindow", panel());
					UShape card = card(node);
					Rectangle its = card.getBounds();
					its.setRect(its.x * zoom, its.y * zoom, its.width * zoom, its.height * zoom);
					its = SwingUtilities.convertRectangle(window.getGraphPane(), its, frame.getParent());
					assertFalse(node + " at " + zoom + ": " + its + " under " + frame.getBounds(), its.intersects(frame.getBounds()));
					assertTrue(frame.getHeight() > 100);
				}
			}
			around.dispose();
		});
	}

	private void doubleClick(JComponent on, int x, int y) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (int clicks = 1; clicks <= 2; clicks++) {
				for (int id : new int[] { MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED }) {
					on.dispatchEvent(new MouseEvent(on, id, System.currentTimeMillis(),
							id == MouseEvent.MOUSE_PRESSED ? InputEvent.BUTTON1_DOWN_MASK : 0, x, y, clicks, false, MouseEvent.BUTTON1));
				}
			}
		});
	}
}
