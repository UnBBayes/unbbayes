package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import java.awt.event.FocusListener;
import java.awt.event.FocusEvent;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.awt.event.MouseEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import javax.swing.AbstractButton;
import javax.swing.JComboBox;
import javax.swing.JTextArea;
import javax.swing.JTree;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;

/** The inspector changes the MFrag or the node that is selected (#2878), through the controls that the user has. */
public class InspectorTest {

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private MFrag mfrag;
	private ResidentNode danger;
	private final List<String> asked = new ArrayList<>();
	private boolean answer = true;

	private static volatile Throwable uncaught;
	private Thread.UncaughtExceptionHandler before;

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void open() throws Exception {
		before = Thread.getDefaultUncaughtExceptionHandler();
		uncaught = null;
		Thread.setDefaultUncaughtExceptionHandler((thread, error) -> uncaught = error);
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		mfrag = model.getMFragByName("DangerToSelf_MFrag");
		danger = model.getDomainResidentNode("DangerToSelf");
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setConfirm(question -> {
				asked.add(question);
				return answer;
			});
			editor.setSize(1280, 900);
		});
		select(danger);
	}

	@After
	public void putTheHandlerBack() {
		Thread.setDefaultUncaughtExceptionHandler(before);
	}

	/** Runs a step on the interface thread, and then what the step left for later. */
	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		for (int i = 0; i < 3; i++) { // the redrawing tells the inspector again
			SwingUtilities.invokeAndWait(() -> { });
		}
		Throwable error = failed[0] != null ? failed[0] : uncaught;
		if (error instanceof Error) {
			throw (Error) error;
		}
		if (error != null) {
			throw new AssertionError("on the interface thread", error);
		}
	}

	private void select(Object element) throws Exception {
		on(() -> editor.getModelTree().getCommands().open(element));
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
		List<Component> found = new ArrayList<>();
		List<Component> inspector = new ArrayList<>();
		addAll(editor, "inspector", inspector);
		addAll((Container) inspector.get(0), name, found);
		return found;
	}

	private Component find(String name) {
		List<Component> found = all(name);
		assertFalse(name + " isn't there", found.isEmpty());
		return found.get(0);
	}

	private void click(String name) throws Exception {
		click(name, 0);
	}

	private void click(String name, int at) throws Exception {
		on(() -> ((AbstractButton) all(name).get(at)).doClick(0));
	}

	private void type(String field, String text) throws Exception {
		on(() -> {
			NameField name = (NameField) SwingUtilities.getAncestorOfClass(NameField.class, find(field));
			name.getField().setText(text);
			name.commit();
		});
	}

	private void choose(String list, String name) throws Exception {
		on(() -> {
			JComboBox<?> choice = (JComboBox<?>) find(list);
			for (int i = 0; i < choice.getItemCount(); i++) {
				Object one = choice.getItemAt(i);
				if ((one instanceof Entity ? ((Entity) one).getName() : ((Node) one).getName()).equals(name)) {
					choice.setSelectedIndex(i);
					return;
				}
			}
			throw new AssertionError(name + " isn't in " + list);
		});
	}

	private List<String> texts(String name) {
		return all(name).stream().map(one -> one instanceof AbstractButton ? ((AbstractButton) one).getText()
				: ((JTextComponent) one).getText()).collect(Collectors.toList());
	}

	private static List<String> names(List<? extends Node> nodes) {
		return nodes.stream().map(Node::getName).collect(Collectors.toList());
	}

	private String said() {
		return editor.getStatus().getText();
	}

	@Test
	public void aResidentNodeShowsWhatItHas() throws Exception {
		on(() -> {
			assertEquals(Arrays.asList("DangerToSelf"), texts("nodeName"));
			assertEquals(danger.getPossibleValueList().stream().map(Entity::getName).collect(Collectors.toList()), texts("stateChip"));
			assertEquals(danger.getParentNodes().size(), all("parent").size());
			assertTrue(texts("tableFacts").get(0), texts("tableFacts").get(0).matches("A script with \\d+ cases?"));
			assertEquals("a parent for each is there already", 0, all("addParent").size());
		});
	}

	@Test
	public void aNodeAVariableAndAnMFragAreRenamed() throws Exception {
		type("nodeName", "Danger");
		assertEquals("Danger", danger.getName());
		OrdinaryVariable s = mfrag.getOrdinaryVariableByName("s");
		select(s);
		type("nodeName", "ship");
		assertEquals("ship", s.getName());
		assertTrue(danger.getTableFunction(), said().startsWith("Renamed s to ship."));
		type("nodeName", "st");
		assertEquals("another variable has it", "ship", s.getName());
		on(() -> assertTrue(find("nodeNameProblem").isVisible()));
		select(mfrag);
		type("nodeName", "Danger_MFrag");
		assertEquals("Danger_MFrag", mfrag.getName());
	}

	@Test
	public void argumentsAreAddedMovedAndRemoved() throws Exception {
		click("editArguments");
		on(() -> assertEquals(2, all("argument").size()));
		click("moveDown", 0);
		assertEquals(Arrays.asList("t", "s"), names(danger.getOrdinaryVariableList()));
		assertEquals("s is now argument 2 of 2.", said());
		choose("addArgument", "st");
		assertEquals(Arrays.asList("t", "s", "st"), names(danger.getOrdinaryVariableList()));
		on(() -> assertFalse("no variable is left", find("addArgument").isEnabled()));
		click("removeArgument", 2);
		assertEquals(Arrays.asList("t", "s"), names(danger.getOrdinaryVariableList()));
		assertEquals("the page stays", 1, all("argumentsPage").size());

		// each of the three is a step of Undo (#5033)
		on(() -> editor.getCanvas().undo());
		assertEquals(Arrays.asList("t", "s", "st"), names(danger.getOrdinaryVariableList()));
		on(() -> editor.getCanvas().undo());
		assertEquals(Arrays.asList("t", "s"), names(danger.getOrdinaryVariableList()));
		on(() -> editor.getCanvas().undo());
		assertEquals(Arrays.asList("s", "t"), names(danger.getOrdinaryVariableList()));
		assertFalse(editor.getCanvas().canUndo());
		on(() -> editor.getCanvas().redo());
		assertEquals(Arrays.asList("t", "s"), names(danger.getOrdinaryVariableList()));
		on(() -> editor.getCanvas().redo());
		on(() -> editor.getCanvas().redo());
		assertEquals(Arrays.asList("t", "s"), names(danger.getOrdinaryVariableList()));
		click("back");
		assertEquals(1, all("nodePanel").size());
	}

	/** Adding and removing an alias are steps of <i>Undo</i> (#5033). */
	@Test
	public void anAliasIsAStep() throws Exception {
		click("editArguments");
		ResidentNode[] alias = new ResidentNode[1];
		on(() -> {
			JComboBox<?> choice = (JComboBox<?>) find("addAlias");
			int at = choice.getItemAt(0) == null ? 1 : 0;
			alias[0] = (ResidentNode) choice.getItemAt(at);
			choice.setSelectedIndex(at);
		});
		assertTrue(danger.hasEquivalentNode(alias[0]));
		on(() -> editor.getCanvas().undo());
		assertFalse(danger.hasEquivalentNode(alias[0]));
		on(() -> editor.getCanvas().redo());
		assertTrue(danger.hasEquivalentNode(alias[0]));

		click("removeAlias", 0);
		assertFalse(danger.hasEquivalentNode(alias[0]));
		on(() -> editor.getCanvas().undo());
		assertTrue(danger.hasEquivalentNode(alias[0]));
		on(() -> editor.getCanvas().redo());
		assertFalse(danger.hasEquivalentNode(alias[0]));
	}

	@Test
	public void statesAreAddedOpenedAndRemoved() throws Exception {
		click("editStates");
		type("newState", "Extreme");
		on(() -> {
			assertTrue(danger.existsPossibleValueByName("Extreme"));
			assertEquals("", ((JTextComponent) find("newState")).getText());
		});
		assertEquals("Added the state Extreme to DangerToSelf.", said());
		type("newState", "Extreme");
		on(() -> assertEquals(Arrays.asList("DangerToSelf has the state Extreme already."), texts("newStateProblem")));

		// the states are sorted by their names
		int at = danger.getPossibleValueLinkList().indexOf(danger.getPossibleValueLinkList().stream()
				.filter(one -> one.getState().getName().equals("Extreme")).findFirst().get());
		click("openState", at);
		click("exclusive");
		assertTrue(danger.getPossibleValueLinkList().get(at).isGloballyExclusive());
		on(() -> assertTrue("it stays open", ((AbstractButton) find("exclusive")).isSelected()));
		click("removeState", at);
		assertFalse(danger.existsPossibleValueByName("Extreme"));
		assertTrue("nothing uses it", asked.isEmpty());

		answer = false;
		String first = danger.getPossibleValueLinkList().get(0).getState().getName();
		click("removeState", 0);
		assertTrue(asked.toString(), asked.get(0).contains("Used in the table of DangerToSelf, in DangerToSelf_MFrag."));
		assertTrue(danger.existsPossibleValueByName(first));
		answer = true;
		click("removeState", 0);
		assertFalse(danger.existsPossibleValueByName(first));
	}

	@Test
	public void theKindOfValuesIsPutBackAfterANo() throws Exception {
		click("editStates");
		answer = false;
		click("valuesTRUE_FALSE");
		on(() -> assertTrue(((AbstractButton) find("valuesLIST")).isSelected()));
		assertEquals(1, asked.size());
		answer = true;
		click("valuesENTITIES");
		on(() -> {
			assertTrue("a type has to be chosen first", find("valuesType").isVisible());
			assertNotNull("the states below are still the old ones", find("valuesTypeLine"));
		});
		assertSame(NodeEdits.Values.LIST, NodeEdits.valuesOf(danger));
		choose("valuesType", "Zone");
		assertSame(NodeEdits.Values.ENTITIES, NodeEdits.valuesOf(danger));
		on(() -> assertFalse(find("newState").getParent().getParent().isVisible()));
		click("valuesTRUE_FALSE");
		assertSame(NodeEdits.Values.TRUE_FALSE, NodeEdits.valuesOf(danger));
	}

	/** What an input node stands for, and each argument, are steps of <i>Undo</i> (#4820). */
	@Test
	public void theCopiedNodeAndItsArgumentAreSteps() throws Exception {
		InputNode input = mfrag.getInputNodeList().get(0);
		Object before = input.getInputInstanceOf();
		select(input);
		click("chooseCopied");
		on(() -> ((JTextComponent) find("filterResidents")).setText("starshipcl"));
		click("useResident");
		Object after = input.getInputInstanceOf();
		on(() -> editor.getCanvas().undo());
		assertSame(before, input.getInputInstanceOf());
		on(() -> editor.getCanvas().redo());
		assertSame(after, input.getInputInstanceOf());
		assertSame(input, ((ResidentNode) after).getInputInstanceFromList().stream().filter(one -> one == input).findFirst().orElse(null));

		OrdinaryVariable chosen = input.getResidentNodePointer().getArgument(0);
		choose("inputArgument", "s");
		assertEquals("s", input.getResidentNodePointer().getArgument(0).getName());
		on(() -> editor.getCanvas().undo());
		assertSame(chosen, input.getResidentNodePointer().getArgument(0));
		on(() -> editor.getCanvas().redo());
		assertEquals("s", input.getResidentNodePointer().getArgument(0).getName());
	}

	/** Choosing the variable an argument has already adds no step, and <i>Redo</i> stays. */
	@Test
	public void theSameArgumentAgainIsNoStep() throws Exception {
		InputNode input = mfrag.getInputNodeList().get(0);
		select(input);
		OrdinaryVariable chosen = input.getResidentNodePointer().getArgument(0);
		choose("inputArgument", "s");
		on(() -> editor.getCanvas().undo());
		choose("inputArgument", chosen.getName());
		assertTrue(editor.getCanvas().canRedo());
		assertFalse(editor.getCanvas().canUndo());
	}

	/** One visit to the condition field is one step, whatever valid texts were typed on the way. */
	@Test
	public void aVisitToTheConditionIsOneStep() throws Exception {
		ContextNode context = mfrag.getContextNodeList().get(0);
		select(context);
		NodeFormulaTree before = context.getFormulaTree();
		typeCondition("(s = s)", "(st = st)");
		NodeFormulaTree after = context.getFormulaTree();
		assertTrue(after.getFormulaViewText(), after.getFormulaViewText().contains("st"));
		String said = editor.getStatus().getText();
		on(() -> editor.getCanvas().undo());
		assertSame(before, context.getFormulaTree());
		assertTrue(editor.getStatus().getText(), editor.getStatus().getText().contains(mfrag.getName()));
		assertFalse(editor.getCanvas().canUndo());
		on(() -> editor.getCanvas().redo());
		assertSame(after, context.getFormulaTree());
		assertEquals("what the last text made it say", said, editor.getStatus().getText());
	}

	/** Typing on and then back to what was there leaves no step. */
	@Test
	public void aConditionTypedBackIsNoStep() throws Exception {
		ContextNode context = mfrag.getContextNodeList().get(0);
		select(context);
		String text = ((JTextComponent) find("condition")).getText();
		String before = context.getFormulaTree().getFormulaViewText();
		typeCondition("(s = s)", text);
		assertEquals(before, context.getFormulaTree().getFormulaViewText());
		assertFalse(editor.getCanvas().canUndo());
	}

	private void typeCondition(String... texts) throws Exception {
		on(() -> {
			JTextComponent field = (JTextComponent) find("condition");
			for (String text : texts) {
				field.setText(text);
			}
			for (FocusListener listener : field.getFocusListeners()) {
				listener.focusLost(new FocusEvent(field, FocusEvent.FOCUS_LOST));
			}
		});
	}

	/** A condition is a step of <i>Undo</i> (#4820). */
	@Test
	public void aConditionIsAStep() throws Exception {
		ContextNode context = mfrag.getContextNodeList().get(0);
		select(context);
		NodeFormulaTree before = context.getFormulaTree();
		String text = before.getFormulaViewText();
		typeCondition("(s = s)");
		NodeFormulaTree after = context.getFormulaTree();
		assertNotSame(before, after);
		on(() -> editor.getCanvas().undo());
		assertSame(before, context.getFormulaTree());
		assertEquals(text, context.getFormulaTree().getFormulaViewText());
		on(() -> editor.getCanvas().redo());
		assertSame(after, context.getFormulaTree());
	}

	@Test
	public void anInputNodeCopiesTheNodeThatIsChosen() throws Exception {
		InputNode input = mfrag.getInputNodeList().get(0);
		select(input);
		click("chooseCopied");
		on(() -> {
			((JTextComponent) find("filterResidents")).setText("starshipcl");
			JTree list = (JTree) find("residents");
			assertEquals(1, list.getRowCount());
			assertEquals("the only one is selected", 0, list.getMinSelectionRow());
			assertTrue(find("useResident").isEnabled());
		});
		click("useResident");
		assertSame(model.getDomainResidentNode("StarshipClass"), input.getInputInstanceOf());
		assertEquals("back on the first page", 1, all("nodePanel").size());
		choose("inputArgument", "s");
		assertEquals("s", input.getResidentNodePointer().getArgument(0).getName());
		click("openHome");
		assertSame(model.getDomainResidentNode("StarshipClass").getMFrag(), model.getCurrentMFrag());
	}

	/** The list opens at the node that is copied, says each node's MFrag, and says so when nothing matches. */
	@Test
	public void theListOfNodesToCopy() throws Exception {
		InputNode input = mfrag.getInputNodeList().get(0);
		select(input);
		click("chooseCopied");
		on(() -> {
			RowTree list = (RowTree) find("residents");
			assertSame(input.getInputInstanceOf(), list.selected());
			assertFalse("it is copied already", find("useResident").isEnabled());
			assertEquals(((ResidentNode) input.getInputInstanceOf()).getMFrag().getName(), list.below(list.selected()));
			// the last row, so that the list has to scroll
			list.setSelectionRow(list.getRowCount() - 1);
			((JTextComponent) find("filterResidents")).setText(" "); // it fills the list again
			JViewport view = (JViewport) list.getParent();
			view.getParent().setSize(260, view.getParent().getPreferredSize().height); // no window lays it out here
			view.getParent().doLayout();
			view.doLayout();
			int top = view.getViewPosition().y;
			Rectangle row = list.getRowBounds(list.getMinSelectionRow());
			assertTrue("it scrolled", top > 0);
			assertEquals("the first row is whole", 0, top % list.getRowHeight());
			assertTrue("the selected row is whole", row.y >= top && row.y + row.height <= top + view.getHeight());
			((JTextComponent) find("filterResidents")).setText("zzz");
			assertTrue(find("filterNothing").isVisible());
			assertFalse(find("useResident").isEnabled());
			((JTextComponent) find("filterResidents")).setText("");
			assertTrue(find("residents").getParent().getParent().isVisible());
		});
	}

	@Test
	public void aVariableGetsAnotherType() throws Exception {
		ResidentNode observed = model.getDomainResidentNode("StarshipClass");
		OrdinaryVariable st = observed.getOrdinaryVariableList().get(0);
		select(st);
		Object before = st.getValueType();
		// an observation that names an entity of the type the variable has
		List<ObjectEntityInstance> about = new ArrayList<>();
		on(() -> {
			for (OrdinaryVariable argument : observed.getOrdinaryVariableList()) {
				String name = "entityOfUndo" + about.size();
				editor.getController().getModelController().createEntityInstance(
						model.getObjectEntityContainer().getObjectEntityByType(argument.getValueType()), name);
				about.add(model.getObjectEntityContainer().getEntityInstanceByName(name));
			}
			assertNull(editor.getEvidenceCommands().add(observed, about, observed.getPossibleValueList().get(0)));
		});
		List<RandomVariableFinding> findings = new ArrayList<>(observed.getRandomVariableFindingList());
		List<String> asked = new ArrayList<>();
		editor.setConfirm(question -> asked.add(question));
		choose("variableType", "Zone");
		assertTrue(asked.toString(), asked.get(0).contains("Undo brings everything back."));
		assertEquals("the observation goes", findings.size() - 1, observed.getRandomVariableFindingList().size());
		assertEquals("Zone", ((ObjectEntity) model.getObjectEntityContainer().getObjectEntityByType(st.getValueType())).getName());
		on(() -> editor.getCanvas().undo());
		assertSame(before, st.getValueType());
		assertEquals("the observation is back", findings, observed.getRandomVariableFindingList());
		on(() -> editor.getCanvas().redo());
		assertEquals("Zone", ((ObjectEntity) model.getObjectEntityContainer().getObjectEntityByType(st.getValueType())).getName());
	}

	@Test
	public void aParentIsAddedAndAClickGoesToIt() throws Exception {
		ResidentNode child = model.getDomainResidentNode("StarshipClass");
		select(child);
		int parents = child.getParentNodes().size();
		Node[] added = new Node[1];
		on(() -> {
			JComboBox<?> choice = (JComboBox<?>) find("addParent");
			added[0] = (Node) choice.getItemAt(0);
			choice.setSelectedIndex(0);
		});
		assertEquals(parents + 1, child.getParentNodes().size());
		on(() -> assertEquals(parents + 1, all("parent").size()));
		click("parent", parents);
		on(() -> assertEquals(Arrays.asList(added[0]), editor.getController().getSelectedNodes()));
	}

	/** The model has what is typed at once, and a name that nobody wrote isn't a description. */
	@Test
	public void theDescriptionIsKeptWhileItIsTyped() throws Exception {
		on(() -> {
			JTextComponent field = (JTextComponent) find("description");
			field.setText("How much danger");
			assertEquals("How much danger", danger.getDescription());
			field.setText("");
		});
		danger.setDescription("DangerToSelf");
		assertEquals("", EditorController.getDescription(danger));
		type("nodeName", "Danger");
		assertEquals("", EditorController.getDescription(danger));
	}

	@Test
	public void theColourIsOfEverySelectedNode() throws Exception {
		Node context = mfrag.getContextNodeList().get(0);
		click("colour");
		click("colourBlue");
		assertEquals(new Color(0xDCEBFF), danger.getColor());
		on(() -> {
			assertTrue("the colours stay open", ((AbstractButton) find("colourBlue")).isSelected());
			editor.getCanvas().setShapeStateAll(unbbayes.draw.UShape.STATE_NONE, null);
			editor.getController().unselectAll();
			for (Node node : Arrays.asList(danger, context)) {
				editor.getCanvas().getNodeUShape(node).setState(unbbayes.draw.UShape.STATE_SELECTED, null);
				editor.getController().selectNode(node);
			}
		});
		click("colour");
		click("colourRed");
		assertEquals(new Color(0xFDE2E1), danger.getColor());
		assertEquals(new Color(0xFDE2E1), context.getColor());
		assertEquals("both are still selected", 2, editor.getController().getSelectedNodes().size());
		click("colourOfKind");
		assertEquals("the classic editor's own", new Color(0xFEFA9E), danger.getColor());
		assertNull(NodeLook.ownColour(Part.CONTEXT, context));
		on(() -> editor.setColourChooser(now -> Color.PINK));
		click("anotherColour");
		assertEquals(Color.PINK, context.getColor());
	}

	@Test
	public void nothingChangesWhileEditingIsPaused() throws Exception {
		click("editArguments");
		on(() -> {
			editor.setEditingPaused(true);
			assertFalse("the page is off", find("moveDown").isEnabled());
			find("moveDown").setEnabled(true); // the command checks it too
		});
		click("moveDown", 0);
		assertEquals(Arrays.asList("s", "t"), names(danger.getOrdinaryVariableList()));
		assertNotNull(said());
	}

	@Test
	public void everyPageHasPortugueseWords() throws Exception {
		on(() -> {
			editor = new MEBNEditor(model, null, new Locale("pt"));
			editor.setSize(1280, 900);
		});
		for (MFrag one : model.getDomainMFragList()) {
			for (Node node : new ArrayList<>(one.getNodes())) {
				select(node); // a word that is missing throws
			}
		}
		select(danger);
		click("editStates");
		on(() -> assertEquals(Arrays.asList("Uma lista de estados"), texts("valuesLIST")));
	}

	/** A node that stands for a number (#2595) has its values and its distribution in the place of states, and no list of them (#4151). */
	@Test
	public void aNumberIsShownAndNotOfferedStates() throws Exception {
		danger.removeAllPossibleValues();
		danger.setTableFunction("");
		danger.setNumber(new NodeNumber(NumericType.parse("Real[-50..150]").withUnit("\u00b0C")));
		select(mfrag);
		select(danger);
		on(() -> {
			assertEquals(Arrays.asList("A number, -50 to 150 \u00b0C"), texts("statesNumber"));
			assertTrue(all("statesNone").isEmpty());
			assertEquals("a number has no states", Arrays.asList("No script yet."), texts("tableFacts"));
			editor.getCanvas().resetGraph();
			assertEquals("-50 to 150 \u00b0C", ((MFragNodeShape) editor.getCanvas().getNodeUShape(danger)).getDetail());
		});
		click("editStates");
		on(() -> {
			for (String name : new String[] {"valuesLIST", "valuesTRUE_FALSE", "valuesENTITIES", "valuesNUMBER", "lowest", "highest", "unit", "whole"}) {
				assertFalse(name, isHidden(find(name)));
			}
			assertTrue(((AbstractButton) find("valuesNUMBER")).isSelected());
			assertTrue(all("statesNone").isEmpty());
			for (String name : new String[] {"valuesType", "newState", "addState", "chooseExisting", "existingState", "useThese", "numberMissing"}) {
				for (Component one : all(name)) {
					assertTrue(name, isHidden(one));
				}
			}
		});
	}

	private static boolean isHidden(Component one) {
		boolean hidden = false;
		for (Component up = one; up != null && !"statesPage".equals(up.getName()); up = up.getParent()) {
			hidden |= !up.isVisible();
		}
		return hidden;
	}

	// ---- conditions ----

	/** Selects the context node that says that the two starships are others. */
	private ContextNode notTheSame() throws Exception {
		for (ContextNode node : mfrag.getContextNodeList()) {
			if (condition(node).contains("s = st")) {
				select(node);
				return node;
			}
		}
		throw new AssertionError("no such condition");
	}

	private static String condition(ContextNode node) {
		return Part.label(node, new Words(Locale.ENGLISH));
	}

	private JTextArea field() {
		return (JTextArea) find("condition");
	}

	@Test
	public void aConditionIsCheckedWhileItIsTyped() throws Exception {
		ContextNode node = notTheSame();
		on(() -> {
			assertEquals(condition(node), field().getText());
			assertEquals(Arrays.asList("\u2713 No problems"), texts("conditionAnswer"));
			field().setText("s = st & t");
		});
		on(() -> {
			assertEquals("the model keeps what was right", "\u00ac (s = st)", condition(node));
			assertEquals("what is typed stays", "s = st & t", field().getText());
			assertEquals(Arrays.asList("t alone isn\u2019t a condition. Compare it with something, using =."), texts("conditionAnswer"));
			assertTrue(find("conditionKept").isVisible());
			assertEquals("the wrong part is marked", 1, field().getHighlighter().getHighlights().length);
			field().append(" = t");
		});
		on(() -> {
			assertEquals("(s = st) \u2227 (t = t)", condition(node));
			assertEquals("the cursor isn't disturbed", "s = st & t = t", field().getText());
			assertFalse(find("conditionKept").isVisible());
			assertEquals(0, field().getHighlighter().getHighlights().length);
			field().getActionMap().get("tidy").actionPerformed(null); // Enter
			assertEquals("(s = st) \u2227 (t = t)", field().getText());
		});
		assertEquals("The condition is (s = st) \u2227 (t = t) now.", said());
	}

	@Test
	public void aConditionIsPutTogetherWithClicks() throws Exception {
		ContextNode node = notTheSame();
		on(() -> field().setText(""));
		on(() -> assertEquals(Arrays.asList(new Words(Locale.ENGLISH).get("conditionEmpty")), texts("conditionAnswer")));
		on(() -> {
			((JTextComponent) find("filterInsert")).setText("dangertoself");
			RowTree nodes = (RowTree) find("insertNodes");
			assertEquals(1, nodes.getRowCount());
			nodes.setSelectionRow(0);
			nodes.inspect(); // Enter
			assertEquals("s and st both fit the first argument, so the user chooses", "DangerToSelf(, t)", field().getText());
			assertEquals("DangerToSelf(".length(), field().getCaretPosition());
		});
		assertEquals(Arrays.asList("s", "st", "t"), texts("insertVariable"));
		click("insertVariable", 0);
		on(() -> field().setCaretPosition(field().getText().length()));
		List<String> states = danger.getPossibleValueList().stream().map(Entity::getName).collect(Collectors.toList());
		assertEquals("the states of the node before", states, texts("insertState"));
		click("insertState", 0);
		assertEquals("DangerToSelf(s, t) = " + states.get(0), condition(node));
		click("insertState", 1); // instead of the first
		assertEquals("DangerToSelf(s, t) = " + states.get(1), condition(node));
		on(() -> assertEquals("DangerToSelf(s, t) = " + states.get(1), field().getText()));
	}

	/** One can look at another node with half a condition in the field. */
	@Test
	public void whatWasTypedIsThereAgain() throws Exception {
		ContextNode node = notTheSame();
		on(() -> field().setText("s = other"));
		select(danger);
		select(node);
		on(() -> {
			assertEquals("s = other", field().getText());
			assertTrue(find("conditionKept").isVisible());
			assertEquals("\u00ac (s = st)", condition(node));
		});
		OrdinaryVariable t = mfrag.getOrdinaryVariableByName("st");
		on(() -> assertNull(editor.getModelTree().getCommands().rename(t, "other")));
		on(() -> { }); // the condition is right now, and the model gets it a step later
		on(() -> assertEquals("s = other", condition(node)));
		select(danger);
		select(node);
		on(() -> assertEquals("s = other", field().getText()));
	}

	/**
	 * While a question runs, nothing goes into the condition, and what was typed isn't lost: a draft that became right before the
	 * question is in the field, and the model gets it when the question has its answer.
	 */
	@Test
	public void aDraftWaitsForTheEndOfAQuestion() throws Exception {
		ContextNode node = notTheSame();
		on(() -> field().setText("s = other"));
		select(danger);
		on(() -> assertNull(editor.getModelTree().getCommands().rename(mfrag.getOrdinaryVariableByName("st"), "other")));
		on(() -> editor.setEditingPaused(true));
		for (int time = 0; time < 2; time++) { // it is still there when one comes back
			select(node);
			on(() -> { }); // a step later the panel would have changed the model
			on(() -> {
				assertEquals("s = other", field().getText());
				assertEquals("the engine reads the model", "\u00ac (s = other)", condition(node));
				for (String name : new String[] {"condition", "filterInsert", "insertOperator", "insertVariable"}) {
					assertFalse(name, find(name).isEnabled());
				}
				((RowTree) find("insertNodes")).setSelectionRow(0);
				((RowTree) find("insertNodes")).inspect(); // Enter
				assertEquals("s = other", field().getText());
				field().getActionMap().get("tidy").actionPerformed(null);
				assertEquals("s = other", field().getText());
			});
			select(danger);
		}
		select(node);
		on(() -> editor.setEditingPaused(false));
		on(() -> { });
		on(() -> {
			assertEquals("s = other", condition(node));
			assertTrue(field().isEnabled());
			assertTrue(find("insertOperator").isEnabled());
		});
	}

	@Test
	public void noVariableIsAddedDuringAQuestion() throws Exception {
		on(() -> {
			editor.setEditingPaused(true);
			assertFalse(addVariable().isEnabled());
			assertEquals(new Words(Locale.ENGLISH).get("whenReady"), addVariable().getToolTipText());
			assertTrue(((RowTree) editor.getVariableTree().getTree()).isPaused());
		});
		select(danger); // the tab reads the selection again
		on(() -> {
			assertFalse(addVariable().isEnabled());
			editor.setEditingPaused(false);
			assertTrue(addVariable().isEnabled());
			assertNull(addVariable().getToolTipText());
		});
	}

	private AbstractButton addVariable() {
		List<Component> found = new ArrayList<>();
		addAll(editor.getVariableTree(), "addVariable", found);
		return (AbstractButton) found.get(0);
	}

	/** A double click must not put the node in twice. */
	@Test
	public void aDoubleClickPutsOneNodeIn() throws Exception {
		notTheSame();
		on(() -> {
			field().setText("");
			RowTree nodes = (RowTree) find("insertNodes");
			nodes.setSize(240, 400);
			Rectangle row = nodes.getRowBounds(0);
			for (int count = 1; count <= 2; count++) {
				nodes.dispatchEvent(new MouseEvent(nodes, MouseEvent.MOUSE_CLICKED, 0, 0, row.x + 5, row.y + 5, count, false,
						MouseEvent.BUTTON1));
			}
			assertEquals("CloakMode()".length(), field().getText().length(), 2);
			assertTrue(field().getText(), field().getText().startsWith("CloakMode("));
		});
	}

	@Test
	public void aConditionFollowsANewName() throws Exception {
		ContextNode node = notTheSame();
		on(() -> editor.getModelTree().getCommands().rename(mfrag.getOrdinaryVariableByName("st"), "other"));
		on(() -> assertEquals(condition(node), field().getText()));
		assertEquals("\u00ac (s = other)", condition(node));
	}

	/** A node in the condition gets another argument: the condition is marked in the tree, and the inspector says what is missing. */
	@Test
	public void aConditionThatNoLongerFitsIsMarked() throws Exception {
		ContextNode node = notTheSame();
		RowTree tree = (RowTree) editor.getModelTree().getTree();
		on(() -> field().setText("DangerToSelf(s, t) = " + danger.getPossibleValueList().get(0).getName()));
		on(() -> assertNull(tree.problem(node)));
		select(danger);
		click("editArguments");
		choose("addArgument", "st");
		assertEquals("Argument 3 of DangerToSelf is missing: a variable of the type Starship.", tree.problem(node));
		on(() -> {
			assertNull("its own row says it", tree.problem(mfrag));
			tree.collapsePath(tree.getSelectionPath().getParentPath());
			assertEquals("A condition in this MFrag has a problem.", tree.problem(mfrag));
		});
		select(node);
		on(() -> assertEquals(Arrays.asList(tree.problem(node)), texts("conditionAnswer")));
	}

	// ---- the Variables tab ----

	@Test
	public void theVariablesOfTheMFragThatIsDrawn() throws Exception {
		RowTree tree = (RowTree) editor.getVariableTree().getTree();
		on(() -> {
			assertSame("a node selects its MFrag", mfrag, tree.selected());
			assertTrue("and it is open", tree.isExpanded(tree.getSelectionPath()));
			int row = tree.getSelectionRows()[0];
			assertEquals("s", tree.label(RowTree.elementOf(tree.getPathForRow(row + 1))));
			assertEquals("Starship", tree.count(RowTree.elementOf(tree.getPathForRow(row + 1))));
			tree.setSelectionRow(row + 1);
		});
		on(() -> assertEquals("the inspector is about it", Arrays.asList("s"), texts("nodeName")));
		on(() -> {
			editor.getVariableTree().getFilter().setText("timestep");
			for (int row = 0; row < tree.getRowCount(); row++) {
				Object element = RowTree.elementOf(tree.getPathForRow(row));
				assertTrue(!(element instanceof OrdinaryVariable) || tree.count(element).equals("TimeStep"));
			}
		});
	}

	@Test
	public void aVariableIsAddedAndNamedInItsRow() throws Exception {
		RowTree tree = (RowTree) editor.getVariableTree().getTree();
		int before = mfrag.getOrdinaryVariableList().size();
		on(() -> {
			List<Component> found = new ArrayList<>();
			addAll(editor.getVariableTree(), "addVariable", found);
			((AbstractButton) found.get(0)).doClick(0);
		});
		on(() -> {
			assertEquals(before + 1, mfrag.getOrdinaryVariableList().size());
			assertTrue("its name is ready to type", tree.isEditing());
			OrdinaryVariable added = (OrdinaryVariable) RowTree.elementOf(tree.getEditingPath());
			tree.cancelEditing();
			assertNull(editor.getVariableTree().getCommands().rename(added, "other"));
			assertSame(added, mfrag.getOrdinaryVariableByName("other"));
			editor.getVariableTree().getCommands().delete(added);
		});
		assertEquals(before, mfrag.getOrdinaryVariableList().size());
	}
}
