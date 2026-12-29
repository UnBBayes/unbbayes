package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.swing.AbstractButton;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.HeadlessMebn;

/** <i>Values</i> and <i>Accuracy</i> of a number in the inspector, and the questions before something goes away (#4151). */
public class NumberPagesTest {

	private static final File FOLDER = new File("../unbbayes.prs.mebn/examples/mebn/ServerRoom");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private ModelController commands;
	private ResidentNode reading, alarm, cooling;
	private final List<String> asked = new ArrayList<>();
	private boolean answer = true;
	/** The last question, with the spaces that keep an observation on one line. */
	private String askedAsIs;

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void openTheServerRoom() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		open(Locale.ENGLISH);
	}

	private void open(Locale language) throws Exception {
		model = new UbfIO().loadMebn(new File(FOLDER, "ServerRoom.ubf"));
		on(() -> {
			editor = new MEBNEditor(model, null, language);
			editor.setConfirm(question -> {
				asked.add(question.replace('\u00a0', ' '));
				askedAsIs = question;
				return answer;
			});
			editor.setSize(1280, 900);
		});
		commands = editor.getController().getModelController();
		reading = node("Reading");
		alarm = node("Alarm");
		cooling = node("Cooling");
		select(reading);
	}

	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Exception | Error e) {
				failed[0] = e;
			}
		});
		for (int i = 0; i < 3; i++) { // the redrawing tells the inspector again
			SwingUtilities.invokeAndWait(() -> { });
		}
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		}
		if (failed[0] != null) {
			throw (Exception) failed[0];
		}
	}

	private ResidentNode node(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				if (node.getName().equals(name)) {
					return node;
				}
			}
		}
		throw new AssertionError(name);
	}

	private void select(Object element) throws Exception {
		on(() -> editor.getModelTree().getCommands().open(element));
	}

	private void observe(ResidentNode node, String entity, Entity value) throws Exception {
		on(() -> {
			Entities entities = new Entities(commands, new Words(Locale.ENGLISH));
			if (model.getObjectEntityContainer().getEntityInstanceByName(entity) == null) {
				assertNull(entities.addEntity(model.getObjectEntityContainer()
						.getObjectEntityByType(node.getOrdinaryVariableList().get(0).getValueType()), entity));
			}
			commands.addFinding(node, new ObjectEntityInstance[] {model.getObjectEntityContainer().getEntityInstanceByName(entity)}, value);
			editor.getController().editedElsewhere();
		});
	}

	private static void addAll(Container in, String name, List<Component> found) {
		for (Component child : in.getComponents()) {
			if (name.equals(child.getName())) {
				found.add(child);
			}
			if (child instanceof Container) {
				addAll((Container) child, name, found);
			}
		}
	}

	private List<Component> all(String name) {
		List<Component> found = new ArrayList<>(), inspector = new ArrayList<>();
		addAll(editor, "inspector", inspector);
		addAll((Container) inspector.get(0), name, found);
		return found;
	}

	private Component find(String name) {
		List<Component> found = all(name);
		assertFalse(name + " isn't there", found.isEmpty());
		return found.get(0);
	}

	private String text(String name) {
		Component one = find(name);
		return one instanceof AbstractButton ? ((AbstractButton) one).getText() : one instanceof javax.swing.JLabel ? ((javax.swing.JLabel) one).getText()
				: ((JTextComponent) one).getText();
	}

	/** Shows a page, and clicks. */
	private void click(String name) throws Exception {
		on(() -> {
			AbstractButton button = (AbstractButton) find(name);
			assertTrue(name + " is on", button.isEnabled());
			button.doClick(0);
		});
	}

	private void type(String field, String text) throws Exception {
		on(() -> {
			NameField name = (NameField) SwingUtilities.getAncestorOfClass(NameField.class, find(field));
			name.getField().setText(text);
			name.commit();
		});
	}

	private String said() {
		return editor.getStatus().getText();
	}

	private String type() {
		NumericType type = reading.getNumber().getType();
		return type + (type.getUnit() == null ? "" : " " + type.getUnit());
	}

	private void undo() throws Exception {
		on(() -> {
			assertTrue(editor.getCanvas().canUndo());
			editor.getCanvas().undo();
		});
	}

	/** @return the average of a node for an entity, from the files as they are saved now */
	private double average(String node, String entity) throws Exception {
		File file = new File(folder.getRoot(), "asked.ubf");
		on(() -> new UbfIO().saveMebn(file, model));
		return HeadlessMebn.query(HeadlessMebn.load(file, new File(FOLDER, "ServerRoom.plm")), Collections.<HeadlessMebn.Finding>emptyList(),
				Collections.singletonList(new HeadlessMebn.Question(node, entity))).getAnswers().get(0).getAverage();
	}

	// ---- what the inspector and the canvas show ----

	@Test
	public void aNumberShowsItsRangeItsDistributionAndItsSteps() throws Exception {
		on(() -> {
			assertEquals("A number, -50 to 150 \u00b0C", text("statesNumber"));
			assertEquals("Normal", text("tableFacts"));
			assertEquals("Edit distribution", text("editTable"));
			assertEquals("32 calculation steps", text("accuracyFacts"));
		});
		select(node("Temperature"));
		on(() -> {
			assertEquals("A number, any value, in \u00b0C", text("statesNumber"));
			assertEquals("Normal, in 2 cases", text("tableFacts"));
			assertEquals("any value, in \u00b0C", ((MFragNodeShape) editor.getCanvas().getNodeUShape(node("Temperature"))).getDetail());
		});
		select(cooling);
		on(() -> {
			assertTrue("no accuracy without a number", all("editAccuracy").isEmpty());
			assertEquals("Edit table", text("editTable"));
		});
	}

	@Test
	public void aRangeInWords() {
		Words words = new Words(Locale.ENGLISH), portuguese = new Words(new Locale("pt"));
		double none = Double.POSITIVE_INFINITY;
		assertEquals("0 \u00b0C or more", NumberEdits.rangeOf(NumericType.real(0, none).withUnit("\u00b0C"), words));
		assertEquals("100 or less", NumberEdits.rangeOf(NumericType.whole(-none, 100), words));
		assertEquals("any value", NumberEdits.rangeOf(NumericType.REAL, words));
		assertEquals("0,5 a 1,25 kW", NumberEdits.rangeOf(NumericType.real(0.5, 1.25).withUnit("kW"), portuguese));
	}

	// ---- the limits ----

	@Test
	public void limitsAndUnitAreChangedOneByOne() throws Exception {
		String table = reading.getTableFunction();
		click("editStates");
		type("lowest", "-10,5"); // a comma is a decimal sign too
		assertEquals("Real[-10.5..150] \u00b0C", type());
		assertEquals("Reading goes from -10.5 to 150 \u00b0C now.", said());
		type("highest", "");
		assertEquals("Real[-10.5..inf] \u00b0C", type());
		assertEquals("The values of Reading now: -10.5 \u00b0C or more.", said());
		type("unit", "K");
		assertEquals("Real[-10.5..inf] K", type());
		assertEquals("The unit of Reading is K now.", said());
		type("unit", "");
		assertEquals("Reading has no unit now.", said());
		assertEquals("its own distribution stays", table, reading.getTableFunction());
		assertEquals("nobody was asked", Collections.emptyList(), asked);
		undo();
		undo();
		undo();
		undo();
		assertEquals("Real[-50..150] \u00b0C", type());
		on(() -> assertEquals("the fields show it", "-50", text("lowest")));
	}

	@Test
	public void whatIsNoLimitStaysWithItsReason() throws Exception {
		click("editStates");
		type("highest", "15o");
		on(() -> {
			assertEquals("Type a number. Until then the highest value stays 150.", text("limitReason"));
			assertEquals("15o", text("highest"));
			assertTrue(find("limitReason").isVisible());
		});
		type("highest", "1,000");
		on(() -> assertEquals("Type the number without a sign for thousands. Until then the highest value stays 150.", text("limitReason")));
		type("highest", "-60");
		on(() -> assertEquals("The lowest value must be below the highest. Until then the highest value stays 150.", text("limitReason")));
		assertEquals("Real[-50..150] \u00b0C", type());
		assertFalse(editor.getCanvas().canUndo());
		type("lowest", "-70"); // now the other one fits too
		assertEquals("Real[-70..-60] \u00b0C", type());
		on(() -> assertFalse(find("limitReason").isVisible()));
		type("highest", "");
		type("highest", "x");
		on(() -> assertEquals("Type a number. Until then there is no limit.", text("limitReason")));
	}

	@Test
	public void newLimitsAskOnlyIfAnObservationIsOutside() throws Exception {
		observe(reading, "S1", NumberEntity.of(28.4));
		observe(reading, "S2", NumberEntity.of(27.1));
		observe(reading, "S3", NumberEntity.of(20));
		click("editStates");
		type("highest", "100");
		assertEquals(Collections.emptyList(), asked);
		answer = false;
		type("highest", "25");
		assertEquals(Arrays.asList("Change Reading?\nReading has no value above 25 \u00b0C.\n"
				+ "2 observations go away too: Reading(S1) = 28.4 \u00b0C, Reading(S2) = 27.1 \u00b0C.\nUndo brings everything back."), asked);
		assertTrue(askedAsIs, askedAsIs.contains("Reading(S1)\u00a0=\u00a028.4\u00a0\u00b0C, Reading(S2)\u00a0="));
		assertEquals("Real[-50..100] \u00b0C", type());
		on(() -> assertEquals("the field shows what stayed", "100", text("highest")));
		answer = true;
		type("highest", "25");
		assertEquals(1, reading.getRandomVariableFindingList().size());
		undo();
		assertEquals(3, reading.getRandomVariableFindingList().size());
		on(() -> assertEquals("100", text("highest")));
	}

	@Test
	public void wholeNumbersNeedADistributionWithoutANormal() throws Exception {
		click("editStates");
		on(() -> {
			assertFalse(find("whole").isEnabled());
			assertEquals("Its distribution uses a normal, which gives numbers with decimals.", text("whyNotWhole"));
			reading.setTableFunction("lpd2 uniform(0, 10)");
			editor.getController().editedElsewhere();
		});
		observe(reading, "S1", NumberEntity.of(28.4));
		observe(reading, "S2", NumberEntity.of(28));
		type("lowest", "-0.5");
		click("whole");
		assertEquals(Arrays.asList("Change Reading?\nReading has only whole numbers.\n1 observation goes away too: Reading(S1) = 28.4 \u00b0C.\n"
				+ "Undo brings everything back."), asked);
		assertEquals("the whole numbers between the limits", "Int[0..150] \u00b0C", type());
		assertEquals("Reading has only whole numbers now.", said());
		type("highest", "99.5");
		on(() -> assertEquals("Type a whole number. Until then the highest value stays 150.", text("limitReason")));
		answer = false;
		click("whole"); // nothing goes away, so nobody is asked
		assertEquals("Real[0..150] \u00b0C", type());
	}

	// ---- another kind of values ----

	@Test
	public void aNodeWithStatesBecomesANumberThatCanAnswerAtOnce() throws Exception {
		observe(alarm, "R1", alarm.getPossibleValueLinkList().get(0).getState());
		select(alarm);
		List<String> states = alarm.getPossibleValueList().stream().map(Entity::getName).collect(Collectors.toList());
		String table = alarm.getTableFunction(), cases = NodeEdits.casesOf(alarm) + " cases";
		click("editStates");
		answer = false;
		click("valuesNUMBER");
		on(() -> assertTrue("nothing changed", ((AbstractButton) find("valuesTRUE_FALSE")).isSelected()));
		assertNull(alarm.getNumber());
		answer = true;
		click("valuesNUMBER");
		assertEquals("Make Alarm a number?\nIts 2 states go away: " + String.join(", ", states) + ".\nIts table goes away: a script with "
				+ cases + ".\n1 observation goes away too: Alarm(R1) = " + states.get(0) + ".\nUndo brings everything back.", asked.get(1));
		assertEquals("Alarm is a number now.", said());
		assertEquals("lpd2 truncate(normal(50, 20), 0, 100)", alarm.getTableFunction());
		assertEquals(new NodeNumber(NumericType.real(0, 100)), alarm.getNumber());
		assertFalse(TableCheck.of(alarm, alarm.getTableFunction(), new Words(Locale.ENGLISH)).isRefused());
		assertEquals(50, average("Alarm", "R1"), 0.5);

		type("highest", "200"); // the starting numbers follow
		assertEquals("lpd2 truncate(normal(100, 40), 0, 200)", alarm.getTableFunction());
		click("whole");
		assertEquals("lpd2 uniform(0, 200)", alarm.getTableFunction());
		assertEquals(100, average("Alarm", "R1"), 0.5);
		type("lowest", "0"); // the same
		type("unit", "%");
		assertEquals("lpd2 uniform(0, 200)", alarm.getTableFunction());
		for (int i = 0; i < 4; i++) {
			undo();
		}
		assertFalse(editor.getCanvas().canUndo());
		assertEquals(table, alarm.getTableFunction());
		assertEquals(states, alarm.getPossibleValueList().stream().map(Entity::getName).collect(Collectors.toList()));
		assertEquals(1, alarm.getRandomVariableFindingList().size());
	}

	/** Numbers that the user wrote stay, also if they are the same words as the starting ones. */
	@Test
	public void theUsersOwnDistributionDoesNotFollowTheLimits() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		on(() -> editor.openTable(alarm));
		on(() -> {
			editor.getDock().getTable().getScript().setScript("lpd2 truncate(normal(50, 20), 0, 100) ");
			editor.getDock().getTable().getScript().setScript("lpd2 truncate(normal(50, 10), 0, 100)");
			assertTrue(editor.getDock().getTable().apply());
			assertEquals("The distribution of Alarm(r) is in the model now.", said());
		});
		type("highest", "200");
		assertEquals("lpd2 truncate(normal(50, 10), 0, 100)", alarm.getTableFunction());
		undo();
		undo();
		assertEquals("lpd2 truncate(normal(50, 20), 0, 100)", alarm.getTableFunction());
		type("highest", ""); // without a middle they are the user's from now on
		type("highest", "300");
		assertEquals("lpd2 truncate(normal(50, 20), 0, 100)", alarm.getTableFunction());
	}

	/** An empty limit makes the text the user's, but Undo makes it the starting one again. */
	@Test
	public void afterUndoTheStartingDistributionFollowsTheLimitsAgain() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		type("highest", "");
		undo();
		type("highest", "200");
		assertEquals("lpd2 truncate(normal(100, 40), 0, 200)", alarm.getTableFunction());
	}

	/** Opening says nothing without a problem, because the status line may still offer Undo. */
	@Test
	public void openingTheDistributionKeepsTheOfferToUndo() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		on(() -> editor.openTable(alarm));
		on(() -> {
			editor.getDock().getTable().check();
			assertEquals("Alarm is a number now.", said());
			editor.getDock().getTable().getScript().setScript("lpd2 normal(");
			editor.getDock().getTable().check();
			assertEquals("Alarm(r): the distribution has a problem.", said());
			editor.getDock().getTable().getScript().setScript("lpd2 uniform(0, 5)");
			editor.getDock().getTable().check();
			assertEquals("Alarm(r): the distribution has no problems.", said());
		});
	}

	/** Undo gives the node states again. A field of <i>Accuracy</i> that is left after that has nothing to change. */
	@Test
	public void aFieldThatIsLeftAfterUndoChangesNothing() throws Exception {
		for (String field : new String[] {"steps", "newEnd"}) {
			select(alarm);
			click("editStates");
			click("valuesNUMBER");
			select(reading); // away from the page Values
			select(alarm);
			click("editAccuracy");
			NameField[] left = new NameField[1];
			on(() -> {
				left[0] = (NameField) SwingUtilities.getAncestorOfClass(NameField.class, find(field));
				left[0].getField().setText("64");
			});
			undo();
			on(left[0]::commit);
			assertNull(alarm.getNumber());
		}
	}

	@Test
	public void wholeNumbersNeedTwoOfThemBetweenTheLimits() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		type("highest", "0.8");
		on(() -> {
			assertFalse(find("whole").isEnabled());
			assertEquals("There are no two whole numbers between its limits.", text("whyNotWhole"));
		});
		type("highest", "1.5");
		on(() -> assertTrue(find("whole").isEnabled()));
	}

	/** What is typed for the distribution isn't taken away when the starting one follows the limits. */
	@Test
	public void textThatIsTypedStaysWhenTheStartingDistributionFollows() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		on(() -> editor.openTable(alarm));
		on(() -> editor.getDock().getTable().getScript().setScript("lpd2 uniform(0, 5)"));
		type("highest", "200");
		on(() -> assertEquals("lpd2 uniform(0, 5)", editor.getDock().getTable().getScript().getScript()));
		undo();
		on(() -> assertEquals("lpd2 uniform(0, 5)", editor.getDock().getTable().getScript().getScript()));
	}

	@Test
	public void aNumberAsksBeforeItGetsStates() throws Exception {
		observe(reading, "S1", NumberEntity.of(28.4));
		click("editStates");
		click("valuesTRUE_FALSE");
		assertEquals(Arrays.asList("Give Reading states?\nIts limits and its distribution go away.\n1 observation goes away too: Reading(S1) = 28.4 \u00b0C.\n"
				+ "These tables use it and need a look: Alarm.\nUndo brings everything back."), asked);
		assertNull(reading.getNumber());
		assertEquals("Reading is true or false now.", said());
		undo();
		assertEquals("Real[-50..150] \u00b0C", type());
		click("valuesENTITIES");
		on(() -> assertEquals("Until you choose a type, the node stays a number.", text("valuesTypeLine")));
		click("valuesNUMBER");
		on(() -> assertTrue("back to the fields", find("lowest").isShowing() || find("lowest").getParent().isVisible()));
		assertEquals(1, asked.size());
	}

	/** Nobody is asked about a node that nobody has filled in. */
	@Test
	public void aNewNodeIsChangedWithoutAQuestion() throws Exception {
		ResidentNode[] made = {null};
		on(() -> {
			model.setCurrentMFrag(reading.getMFrag());
			made[0] = commands.insertResidentNode(100, 100);
			editor.getController().editedElsewhere();
		});
		ResidentNode fresh = made[0];
		select(fresh);
		click("editStates");
		click("valuesNUMBER");
		click("valuesLIST");
		assertEquals(Collections.emptyList(), asked);
		assertNull(fresh.getNumber());
	}

	@Test
	public void aQuestionNamesFiveAndCountsTheOthers() {
		NodeEdits edits = new NodeEdits(commands, new Entities(commands, new Words(Locale.ENGLISH)), new Words(Locale.ENGLISH));
		for (int i = 1; i <= 6; i++) {
			assertNull(edits.addState(cooling, "more" + i));
		}
		String question = edits.getNumbers().questionBeforeNumber(cooling).text;
		assertTrue(question, question.contains("Its 8 states go away: "));
		assertTrue(question, question.contains(" and 3 more."));
		assertTrue(question, question.contains("These tables may use its states and need a look: Temperature."));
	}

	/** The button that keeps things is the main one: Enter and Esc press it. */
	@Test
	public void theDialogKeepsThingsUnlessTheUserSaysOtherwise() throws Exception {
		on(() -> {
			JOptionPane pane = editor.question(new Ask("Make <b>X a number?\n" + String.join(" ", Collections.nCopies(60, "word")) + "\nUndo brings everything back.",
					"Make it a number", "Keep the states"));
			assertEquals("Keep the states", pane.getInitialValue());
			Container message = (Container) pane.getMessage();
			assertEquals("Make <b>X a number?", ((JTextComponent) message.getComponent(0)).getText());
			assertTrue("a long line wraps", message.getPreferredSize().width < 600);
		});
	}

	// ---- a number without its type ----

	@Test
	public void aNumberWithoutItsTypeGetsOne() throws Exception {
		String table = reading.getTableFunction();
		on(() -> {
			reading.setNumber(null);
			reading.setNumberWithoutType(true);
			editor.getController().editedElsewhere();
		});
		on(() -> assertEquals("Number, its type is missing", editor.getModelTree().getCommands().problemOf(reading)));
		click("editStates");
		on(() -> {
			assertEquals("This file doesn't have the limits and the unit of Reading.", text("numberMissing"));
			assertEquals("", text("lowest"));
		});
		type("lowest", "0");
		type("highest", "x");
		click("useThese");
		assertTrue("not while a field is wrong", reading.isNumberWithoutType());
		type("highest", "");
		type("unit", "K");
		assertTrue("a field alone changes nothing", reading.isNumberWithoutType());
		click("useThese");
		assertEquals("empty limits are limits too", "Real[0..inf] K", type());
		assertEquals(table, reading.getTableFunction());
		on(() -> {
			assertFalse(find("useThese").isVisible());
			assertEquals("its table can still give a number below 0", "The table of this node has a problem.",
					editor.getModelTree().getCommands().problemOf(reading));
		});
		undo();
		assertTrue(reading.isNumberWithoutType());
	}

	// ---- the steps ----

	@Test
	public void theStepsAndTheirEnds() throws Exception {
		click("editAccuracy");
		on(() -> {
			assertEquals("32", text("steps"));
			assertTrue(find("stepsUsual").isVisible());
			assertEquals("the table of Alarm needs it", 1, all("end").size());
			assertEquals("for Alarm(r)", text("endFor"));
			assertEquals("30 stays while the table of Alarm(r) compares with it.", text("endStays"));
			assertTrue("so it can't be removed", all("removeEnd").isEmpty());
		});
		for (String wrong : new String[] {"0", "1001", "2.5", ""}) {
			type("steps", wrong);
			on(() -> assertEquals("Type a whole number from 1 to 1000.", text("stepsProblem")));
		}
		type("steps", "128");
		assertEquals(128, reading.getNumber().getWantedBins());
		assertEquals("Reading has 128 steps now.", said());
		on(() -> assertFalse(find("stepsUsual").isVisible()));
		type("newEnd", "25");
		assertEquals(Arrays.asList(25.0), reading.getNumber().getOwnEdges());
		assertEquals("A step of Reading always ends at 25 \u00b0C now.", said());
		on(() -> assertEquals("the field is ready for the next one", "", text("newEnd")));
		type("newEnd", "30");
		on(() -> assertEquals("30 is in the list already.", text("newEndProblem")));
		type("newEnd", "150");
		on(() -> assertEquals("Type a value inside the limits: -50 to 150 \u00b0C.", text("newEndProblem")));
		click("removeEnd");
		assertEquals(Collections.emptyList(), reading.getNumber().getOwnEdges());
		undo();
		on(() -> assertEquals(2, all("end").size()));
		undo();
		undo();
		assertEquals(32, reading.getNumber().getWantedBins());
		on(() -> assertEquals("32", text("steps")));
	}

	/** An end that the new limits leave outside goes, and comes back with Undo. */
	@Test
	public void anEndOutsideTheNewLimitsGoes() throws Exception {
		click("editAccuracy");
		type("newEnd", "25");
		type("newEnd", "120");
		click("back");
		click("editStates");
		type("highest", "100");
		assertEquals(Arrays.asList(25.0), reading.getNumber().getOwnEdges());
		undo();
		assertEquals(Arrays.asList(25.0, 120.0), reading.getNumber().getOwnEdges());
	}

	/** Every way in which a table can compare a number that needs an end of a step; a sum or an average has none. */
	@Test
	public void theEndsThatTablesNeed() throws Exception {
		NumberEdits numbers = new NumberEdits(commands, new Words(Locale.ENGLISH));
		String[][] tried = {
				{"any { s : Reading(s) > 30 }", "[30.0]"},
				{"any { s : -4.5 <= Reading(s) }", "[-4.5]"},
				{"max { s : Reading(s) } >= 31", "[31.0]"},
				{"count { s : Reading(s) < 12 } >= 2", "[12.0]"},
				{"mean { s : Reading(s) } > 30", "[]"},
				{"any { s : Reading(s) > 900 }", "[]"}};
		for (String[] one : tried) {
			alarm.setTableFunction("lpd2 case { " + one[0] + " -> { on: 1, off: 0 }; else -> { on: 0, off: 1 } }");
			assertEquals(one[0], one[1], numbers.endsForTables(reading).keySet().toString());
		}
		alarm.setTableFunction("lpd2 let hot = 33; let top = max { s : Reading(s) }; case { top > hot -> { on: 1, off: 0 }; else -> { on: 0, off: 1 } }");
		assertEquals("through names", "[33.0]", numbers.endsForTables(reading).keySet().toString());
		alarm.setTableFunction("lpd2 let a = b; let b = a; case { a > 3 -> { on: 1, off: 0 }; else -> { on: 0, off: 1 } }");
		assertEquals("a circle ends", "[]", numbers.endsForTables(reading).keySet().toString());
	}

	@Test
	public void sharesHaveTheirOwnSteps() throws Exception {
		on(() -> {
			reading.setTableFunction("lpd2 bins { 0..10: .3, 10..20: .7 }");
			editor.getController().editedElsewhere();
		});
		click("editAccuracy");
		on(() -> {
			assertFalse(find("steps").isEnabled());
			assertEquals("Reading has steps of its own, each with its chance, so their number can't change here.", text("stepsAbout"));
		});
	}

	/** The page has nothing to show for a node with states. */
	@Test
	public void accuracyGoesAwayWithTheNumber() throws Exception {
		select(alarm);
		click("editStates");
		click("valuesNUMBER");
		click("back");
		click("editAccuracy");
		undo();
		on(() -> {
			assertTrue(all("accuracyPage").isEmpty());
			assertFalse(all("stateChip").isEmpty());
		});
	}

	@Test
	public void itSpeaksPortuguese() throws Exception {
		open(new Locale("pt"));
		on(() -> assertEquals("Um n\u00famero, -50 a 150 \u00b0C", text("statesNumber")));
		click("editStates");
		type("highest", "99,5");
		assertEquals("Reading agora vai de -50 a 99,5 \u00b0C.", said());
		type("highest", "1.000");
		on(() -> assertEquals("Digite o n\u00famero sem separador de milhar. At\u00e9 l\u00e1, o m\u00e1ximo continua 99,5.", text("limitReason")));
	}
}
