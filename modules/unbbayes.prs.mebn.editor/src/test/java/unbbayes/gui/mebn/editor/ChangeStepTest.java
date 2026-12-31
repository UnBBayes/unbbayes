package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.util.clipboard.InternalClipboard;
import java.lang.reflect.Field;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.TreeSet;
import java.util.Arrays;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractButton;
import javax.swing.JMenuItem;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.draw.UShape;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.gui.util.Shortcuts;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;

/** A change of a name, a description or a colour is one step of <i>Undo</i> and <i>Redo</i> (#4820). */
public class ChangeStepTest {

	private static final File EXAMPLES = new File("../unbbayes.prs.mebn/examples/mebn");

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;
	private final List<String> told = new ArrayList<>();

	private interface Step {
		void run() throws Exception;
	}

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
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
		if (failed[0] instanceof Error) {
			throw (Error) failed[0];
		}
		if (failed[0] != null) {
			throw (Exception) failed[0];
		}
		SwingUtilities.invokeAndWait(() -> { }); // what the step left for later
	}

	private void open(File file) throws Exception {
		model = new UbfIO().loadMebn(file);
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setSize(1280, 780);
			editor.setWarn(told::add); // a dialog would stay open for the tests that come after
		});
	}

	/** What a file has, and the names, descriptions, colours and tables of the objects. */
	private String content() throws Exception {
		File file = new File(folder.getRoot(), "same.ubf");
		new UbfIO().saveMebn(file, model);
		// a new node counts up the next name, which Undo leaves: no name is given twice
		StringBuilder all = new StringBuilder(String.join("\n", Files.readAllLines(file.toPath(), StandardCharsets.UTF_8))
				.replaceAll("(?m)^(Next\\w+)=\\d+", "$1="));
		all.append('\n').append(NodeStepTest.facts(new File(folder.getRoot(), "same.owl")));
		all.append('\n').append(model.getName()).append(model.getDescription());
		// the named states and the names in use, which a new state adds to
		model.getCategoricalStatesEntityContainer().getListEntity()
				.forEach(state -> all.append(' ').append(state.getName()).append(System.identityHashCode(state)));
		all.append(new TreeSet<>(model.getNamesUsed()));
		for (MFrag mfrag : model.getDomainMFragList()) {
			all.append('\n').append(System.identityHashCode(mfrag)).append(mfrag.getName()).append(mfrag.getDescription());
			for (Node node : mfrag.getNodes()) {
				all.append('\n').append(System.identityHashCode(node)).append(node.getName()).append(node.getDescription())
						.append(node.getColor());
				if (node instanceof ResidentNode) {
					ResidentNode resident = (ResidentNode) node;
					all.append(resident.getTableFunction());
					resident.getPossibleValueLinkList().forEach(link -> all.append(' ').append(System.identityHashCode(link))
							.append(link.isGloballyExclusive()).append(link.getState().isPossibleValueOf(resident)));
					resident.getRandomVariableFindingList().forEach(one -> all.append(' ').append(System.identityHashCode(one)));
				}
			}
		}
		return all.toString();
	}

	/** Does a change that must be one step, takes it back and makes it again. */
	/** What the last step left, so that the next one needn't save the model again; null after anything else. */
	private String left;

	private void oneStep(Step change) throws Exception {
		String before = left != null ? left : content();
		on(change);
		String after = content();
		assertFalse("nothing changed", before.equals(after));
		on(() -> editor.getCanvas().undo());
		assertEquals("undone", before, content());
		on(() -> editor.getCanvas().redo());
		left = content();
		assertEquals("redone", after, left);
	}

	private void show(MFrag mfrag) {
		model.setCurrentMFrag(mfrag);
		editor.getCanvas().resetGraph();
	}

	private String said() {
		return editor.getStatus().getText();
	}

	private void rename(Object element, String name) {
		assertNull(editor.getModelTree().getCommands().rename(element, name));
	}

	private void describe(Object element, String text) {
		editor.getPartHost().describe(element, text);
		editor.getPartHost().described();
	}

	@Test(timeout = 600000)
	public void everyStepOnEveryExample() throws Exception {
		List<File> files = new ArrayList<>();
		for (File model : EXAMPLES.listFiles()) {
			Collections.addAll(files, model.listFiles((folder, name) -> name.endsWith(".ubf")));
		}
		Collections.sort(files);
		assertTrue(files.toString(), files.size() > 5);
		for (File file : files) {
			try {
				everyStep(file);
			} catch (Exception | AssertionError e) {
				throw new AssertionError(file.getName() + ": " + e, e);
			}
		}
	}

	private void everyStep(File file) throws Exception {
		open(file);
		left = null;
		ResidentNode valued = withStates(editor.getController().residents());
		List<ObjectEntityInstance> about = entitiesFor(valued); // not a step, so before the first one
		String start = content();
		MFrag mfrag = model.getDomainMFragList().get(0);
		List<ResidentNode> residents = editor.getController().residents();
		List<OrdinaryVariable> variables = new ArrayList<>();
		model.getDomainMFragList().forEach(one -> variables.addAll(one.getOrdinaryVariableList()));

		oneStep(() -> editor.getPartHost().setColour(Collections.singletonList(residents.get(0)), Color.PINK));
		oneStep(() -> editor.getPartHost().setColour(new ArrayList<Node>(mfrag.getNodes()), Color.ORANGE));
		oneStep(() -> describe(residents.get(0), "what a node is"));
		oneStep(() -> describe(mfrag, "what an MFrag is"));
		oneStep(() -> describe(model, "what a model is"));
		statesSteps(valued, about);
		// one node and one variable of each model: a rename saves the whole model twice, too slow for all of them
		ResidentNode named = mostUsed(residents);
		oneStep(() -> rename(named, named.getName() + "X"));
		OrdinaryVariable variable = variables.get(0);
		oneStep(() -> rename(variable, variable.getName() + "x"));
		oneStep(() -> rename(mfrag, mfrag.getName() + "X"));
		oneStep(() -> rename(model, model.getName() + "X"));
		oneStep(() -> editor.getModelTree().getCommands().addNode(Part.RESIDENT, editor.getController().getCurrentMFrag()));
		conditionAndInputSteps();
		editor.getController().residents().stream().filter(one -> one.getOrdinaryVariableList().size() > 1).findFirst()
				.ifPresent(node -> {
					try {
						oneStep(() -> editor.getPartHost().editKept(node, "stepArguments", () -> node.moveArgument(0, 1), "moved"));
					} catch (Exception e) {
						throw new IllegalStateException(e);
					}
				});
		editor.setConfirm(question -> true);
		oneStep(() -> editor.getModelTree().getCommands().addMFrag());
		// the one with the most nodes, of those that no formula needs: a model with a broken formula is not saved
		MFrag fullest = model.getDomainMFragList().stream().filter(one -> unbbayes.gui.mebn.FormulaQuestion.about(Collections.singleton(one)) == null)
				.max(Comparator.comparingInt(one -> one.getNodes().size())).get();
		oneStep(() -> editor.getModelTree().getCommands().delete(fullest));
		ResidentNode deleted = mostUsed(editor.getController().residents()); // the one with the most to bring back
		editor.setConfirm(question -> true);
		oneStep(() -> editor.getModelTree().getCommands().delete(deleted));

		String end = content();
		while (editor.getCanvas().canUndo()) {
			on(() -> editor.getCanvas().undo());
		}
		assertEquals("all undone", start, content());
		while (editor.getCanvas().canRedo()) {
			on(() -> editor.getCanvas().redo());
		}
		assertEquals("all redone", end, content());
	}

	/** The condition of one context node, and what one input node stands for, where the model has such nodes. */
	private void conditionAndInputSteps() throws Exception {
		PartHost host = editor.getPartHost();
		Conditions conditions = editor.getNodeEdits().getConditions();
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (!mfrag.getContextNodeList().isEmpty() && !mfrag.getOrdinaryVariableList().isEmpty()) {
				ContextNode context = mfrag.getContextNodeList().get(0);
				String variable = mfrag.getOrdinaryVariableList().get(0).getName();
				Conditions.Checked checked = conditions.check("(" + variable + " = " + variable + ")", mfrag);
				if (checked.isCondition() && !conditions.isSame(context, checked)) {
					oneStep(() -> host.editKept(context, "stepCondition", () -> conditions.set(context, checked), "changed"));
					break;
				}
			}
		}
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (InputNode input : mfrag.getInputNodeList()) {
				ResidentNode other = editor.getController().residents().stream()
						.filter(one -> one != input.getInputInstanceOf() && one.getMFrag() != mfrag).findFirst().orElse(null);
				if (other != null && input.getChildren().isEmpty()) {
					oneStep(() -> host.editKept(input, "stepInput", () -> editor.getNodeEdits().setCopied(input, other), "changed"));
					return;
				}
			}
		}
	}

	/** An observation put and taken back, the changes of the page <i>States</i> and a table applied, all to one node. */
	private void statesSteps(ResidentNode node, List<ObjectEntityInstance> about) throws Exception {
		PartHost host = editor.getPartHost();
		NodeEdits edits = editor.getNodeEdits();
		if (node.getRandomVariableFindingList().stream().noneMatch(one -> Arrays.asList(one.getArguments()).equals(about))) {
			oneStep(() -> assertNull(editor.getEvidenceCommands().add(node, about, node.getPossibleValueList().get(0))));
		}
		oneStep(() -> editor.getEvidenceCommands().remove(node.getRandomVariableFindingList().get(0)));
		if (NodeEdits.valuesOf(node) != NodeEdits.Values.ENTITIES) {
			oneStep(() -> host.editStates(node, null, null, () -> assertNull(edits.addState(node, "StateOfUndo")), () -> null));
			oneStep(() -> host.editStates(node, null, null,
					() -> node.getPossibleValueLinkList().get(0).setGloballyExclusive(true), () -> null));
			oneStep(() -> host.editStates(node, null, null,
					() -> edits.removeState(node, node.getPossibleValueLinkList().get(0)), () -> null));
		}
		NodeEdits.Values other = NodeEdits.valuesOf(node) == NodeEdits.Values.TRUE_FALSE ? NodeEdits.Values.LIST
				: NodeEdits.Values.TRUE_FALSE;
		oneStep(() -> host.editStates(node, null, null, () -> edits.setValues(node, other, null), () -> null));
		oneStep(() -> {
			editor.openTable(node);
			javax.swing.text.Document text = editor.getDock().getTable().getScript().getDocument();
			insert(text, "\nnot a table yet");
			editor.getDock().getTable().keep();
		});
	}

	private static void insert(javax.swing.text.Document text, String typed) {
		try {
			text.insertString(text.getLength(), typed, null);
		} catch (javax.swing.text.BadLocationException e) {
			throw new AssertionError(e);
		}
	}

	/** What <i>Undo</i> takes out counts as removed by the user, and what it puts back doesn't (#4947). */
	@Test
	public void anObservationStepKeepsTheListOfRemovedOnes() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		List<ObjectEntityInstance> about = entitiesFor(node);
		RemovedObservations removed = RemovedObservations.of(model);

		on(() -> assertNull(editor.getEvidenceCommands().add(node, about, node.getPossibleValueList().get(0))));
		RandomVariableFinding added = node.getRandomVariableFindingList().get(node.getRandomVariableFindingList().size() - 1);
		on(() -> editor.getCanvas().undo());
		assertEquals(Collections.singletonList(added), removed.get());
		on(() -> editor.getCanvas().redo());
		assertTrue(removed.get().isEmpty());

		on(() -> editor.getEvidenceCommands().remove(added));
		assertEquals(1, removed.get().size());
		on(() -> editor.getCanvas().undo());
		assertTrue(removed.get().isEmpty());
	}

	/** A node goes and comes back with its observations, which count as removed only while it has none of them. */
	@Test
	public void deletingAndCuttingAreSteps() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		List<ObjectEntityInstance> about = entitiesFor(node);
		on(() -> assertNull(editor.getEvidenceCommands().add(node, about, node.getPossibleValueList().get(0))));
		List<RandomVariableFinding> observed = new ArrayList<>(node.getRandomVariableFindingList());
		editor.setConfirm(question -> true);
		String before = content();

		on(() -> editor.getModelTree().getCommands().delete(node));
		assertFalse(node.getMFrag().getResidentNodeList().contains(node));
		for (int turn = 0; turn < 2; turn++) {
			on(() -> editor.getCanvas().undo());
			assertEquals(before, content());
			assertEquals(observed, node.getRandomVariableFindingList());
			assertTrue(RemovedObservations.of(model).get().isEmpty());
			assertTrue(editor.getController().getSelectedNodes().contains(node));
			on(() -> editor.getCanvas().redo());
			assertFalse(node.getMFrag().getResidentNodeList().contains(node));
		}

		on(() -> editor.getCanvas().undo());
		on(() -> {
			editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
			editor.getCanvas().cutSelection();
		});
		assertTrue(said(), said().startsWith("Cut: "));
		on(() -> editor.getCanvas().undo());
		assertEquals(before, content());
	}

	/** What is typed in the table of a node that <i>Undo</i> or <i>Redo</i> takes away comes back with the node. */
	@Test
	public void typedTextGoesWithItsNode() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> editor.getModelTree().getCommands().addNode(Part.RESIDENT, mfrag));
		ResidentNode added = mfrag.getResidentNodeList().get(mfrag.getResidentNodeList().size() - 1);

		type(added, "typed first");
		on(() -> editor.getCanvas().undo()); // takes the node away
		on(() -> editor.getCanvas().redo());
		assertTrue(added.getTableFunction(), added.getTableFunction().contains("typed first"));

		editor.setConfirm(question -> true);
		on(() -> editor.getModelTree().getCommands().delete(added));
		on(() -> editor.getCanvas().undo());
		type(added, "typed again");
		on(() -> editor.getCanvas().redo()); // deletes it
		on(() -> editor.getCanvas().undo());
		assertTrue(added.getTableFunction(), added.getTableFunction().contains("typed again"));
	}

	/** Text typed in the table of a node that stays is left alone by the steps of an MFrag, and Redo stays. */
	@Test
	public void typedTextElsewhereKeepsRedo() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		MFrag mfrag = model.getDomainResidentNode("StarshipClass").getMFrag();
		ResidentNode other = model.getDomainResidentNode("DangerToOthers");
		editor.setConfirm(question -> true);
		on(() -> editor.getModelTree().getCommands().delete(mfrag));
		type(other, "typed elsewhere");

		on(() -> editor.getCanvas().undo());
		assertTrue(model.getDomainMFragList().contains(mfrag));
		assertTrue(editor.getCanvas().canRedo());
		assertFalse(editor.getCanvas().canUndo());
		assertTrue(editor.getDock().hasTyped());
		on(() -> editor.getCanvas().redo());
		assertFalse(model.getDomainMFragList().contains(mfrag));
	}

	private void type(ResidentNode node, String text) throws Exception {
		on(() -> {
			editor.openTable(node);
			insert(editor.getDock().getTable().getScript().getDocument(), text);
		});
		assertTrue(editor.getDock().hasTyped());
	}

	/** A paste is one step, with the variables that it had to add. */
	@Test
	public void aPasteIsOneStep() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		on(() -> editor.getController().insertDomainMFrag());
		on(() -> {
			show(node.getMFrag());
			editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
			editor.getCanvas().copySelection();
		});
		MFrag other = model.getDomainMFragList().get(model.getDomainMFragList().size() - 1);
		on(() -> show(other));
		on(() -> {
		});
		String before = content();

		on(() -> editor.getCanvas().pasteFromClipboard());
		assertEquals(1, other.getResidentNodeList().size());
		assertFalse("the variable it had to add", other.getOrdinaryVariableList().isEmpty());
		assertTrue(said(), said().startsWith("Pasted: "));
		String after = content();
		on(() -> editor.getCanvas().undo());
		assertTrue(other.getNodes().isEmpty());
		assertEquals(before, content());
		on(() -> editor.getCanvas().redo());
		assertEquals(after, content());

		// a second paste finds the variable there: its Undo leaves it
		List<OrdinaryVariable> variables = new ArrayList<>(other.getOrdinaryVariableList());
		on(() -> editor.getCanvas().pasteFromClipboard());
		assertEquals(2, other.getResidentNodeList().size());
		on(() -> editor.getCanvas().undo());
		assertEquals(variables, other.getOrdinaryVariableList());
		assertEquals(after, content());
	}

	/** A question about formulas or arguments ends in Undo too, once. */
	@Test
	public void theQuestionAboutFormulasEndsInUndo() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		List<String> asked = new ArrayList<>();
		editor.setConfirm(question -> {
			asked.add(question);
			return false;
		});
		for (MFrag mfrag : model.getDomainMFragList()) {
			on(() -> show(mfrag));
			for (ResidentNode node : new ArrayList<>(mfrag.getResidentNodeList())) {
				on(() -> editor.getModelTree().getCommands().delete(node));
			}
			for (OrdinaryVariable variable : new ArrayList<>(mfrag.getOrdinaryVariableList())) {
				on(() -> editor.getModelTree().getCommands().delete(variable));
			}
		}
		assertTrue(asked.stream().anyMatch(question -> question.contains("context nodes have")));
		assertTrue(asked.stream().anyMatch(question -> question.contains("lose that argument")));
		for (String question : asked) {
			assertFalse(question, question.contains("Delete anyway?"));
			assertTrue("it still asks: " + question, question.startsWith("Delete ") && question.split("\n")[0].endsWith("?"));
			assertTrue(question, question.indexOf("brings everything back.") >= 0);
			assertEquals(question, question.indexOf("brings everything back."), question.lastIndexOf("brings everything back."));
		}
	}

	/** A paste that fails half way leaves what it made so far, so no older step is offered. */
	@Test
	public void aPasteThatFailsEmptiesTheList() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		on(() -> {
			show(node.getMFrag());
			editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
			editor.getCanvas().getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
			editor.getCanvas().copySelection();
			editor.getModelTree().getCommands().addNode(Part.RESIDENT, node.getMFrag());
		});
		assertTrue(editor.getCanvas().canUndo());

		// spoil what was copied, so that the paste fails after it made the node
		Object held = InternalClipboard.getInstance().getFromClipboard();
		Object copy = ((List<?>) field(held, "copies")).get(0);
		@SuppressWarnings("unchecked")
		List<Object> states = (List<Object>) field(copy, "states");
		states.add(null);
		int nodes = node.getMFrag().getResidentNodeList().size();
		on(() -> editor.getCanvas().pasteFromClipboard());

		assertEquals("made before it failed", nodes + 1, node.getMFrag().getResidentNodeList().size());
		on(() -> {
		});
		assertFalse(editor.getCanvas().canUndo());
	}

	private static Object field(Object of, String name) throws Exception {
		Field field = of.getClass().getDeclaredField(name);
		field.setAccessible(true);
		return field.get(of);
	}

	/** Deleting an MFrag asks first and says that Undo brings it back, which it does, with what formulas elsewhere use. */
	@Test
	public void aDeletedMFragComesBack() throws Exception {
		open(new File(EXAMPLES, "StarTrek/StarTrek.ubf"));
		String start = content();
		MFrag mfrag = model.getDomainResidentNode("StarshipClass").getMFrag();
		int place = model.getDomainMFragList().indexOf(mfrag);
		List<String> asked = new ArrayList<>();
		editor.setConfirm(question -> asked.add(question));
		on(() -> editor.getModelTree().getCommands().delete(mfrag));

		assertTrue(asked.toString(), asked.get(0).contains("Undo brings everything back."));
		assertFalse(asked.toString(), asked.get(0).contains("can't be undone"));
		assertFalse(model.getDomainMFragList().contains(mfrag));
		on(() -> editor.getCanvas().undo());
		assertSame(mfrag, model.getDomainMFragList().get(place));
		assertSame(mfrag, model.getCurrentMFrag());
		assertEquals(start, content());
		on(() -> editor.getCanvas().redo());
		assertFalse(model.getDomainMFragList().contains(mfrag));
		assertNotNull(model.getCurrentMFrag());
	}

	@Test
	public void anArcIsAStep() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		ResidentNode parent = editor.getController().residents().get(0);
		on(() -> editor.getModelTree().getCommands().addNode(Part.RESIDENT, parent.getMFrag()));
		ResidentNode child = parent.getMFrag().getResidentNodeList().get(parent.getMFrag().getResidentNodeList().size() - 1);
		String before = content();

		on(() -> editor.getPartHost().addParent(parent, child));
		assertTrue(child.getResidentNodeFatherList().contains(parent));
		on(() -> editor.getCanvas().undo());
		assertFalse(child.getResidentNodeFatherList().contains(parent));
		assertEquals(before, content());
		on(() -> editor.getCanvas().redo());
		assertTrue(child.getResidentNodeFatherList().contains(parent));
	}

	/** A plug-in's node can't be put back: it asks even when nothing else is lost. */
	@Test
	public void aPlugInNodeAlwaysAsks() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		ResidentNode plugin = new DecisionModelOpensInClassicEditorTest.ClassicOnlyNode("Go", mfrag);
		List<String> asked = new ArrayList<>();
		on(() -> {
			mfrag.addResidentNode(plugin);
			editor.setConfirm(question -> !asked.add(question)); // Cancel: the stand-in can't be drawn
			editor.getModelTree().getCommands().delete(plugin);
		});
		assertTrue(asked.toString(), asked.get(0).endsWith("This can't be undone, because Go() is a plug-in's node.")
				|| asked.get(0).endsWith("This can't be undone, because Go is a plug-in's node."));
		assertTrue(mfrag.getResidentNodeList().contains(plugin));
	}

	/** A step that fails half way leaves a model that no other step fits. */
	@Test
	public void aStepThatFailsEmptiesTheList() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> editor.setWarn(warning -> { }));
		on(() -> editor.elementStep(mfrag, Collections.emptyList(), "step", "said", () -> {
			throw new IllegalStateException("half way");
		}, () -> { }));
		on(() -> editor.getCanvas().undo());
		on(() -> {
		});
		assertFalse(editor.getCanvas().canUndo() || editor.getCanvas().canRedo());
		assertTrue(said(), said().startsWith("The change was only partly undone or redone"));
	}

	/** A node with states, one with named states where there is one. */
	private ResidentNode withStates(List<ResidentNode> residents) {
		List<ResidentNode> found = new ArrayList<>(residents);
		// an ordered entity is made with its place in the order, which the test leaves alone
		found.removeIf(one -> NodeEdits.isNumber(one) || one.getPossibleValueList().isEmpty()
				|| one.getOrdinaryVariableList().stream()
						.anyMatch(argument -> model.getObjectEntityContainer().getObjectEntityByType(argument.getValueType()).isOrdereable()));
		return found.stream().filter(one -> NodeEdits.valuesOf(one) == NodeEdits.Values.LIST).findFirst().orElse(found.get(0));
	}

	/** Entities that an observation of the node can be about, created where the model has none. */
	private List<ObjectEntityInstance> entitiesFor(ResidentNode node) throws Exception {
		List<ObjectEntityInstance> found = new ArrayList<>();
		for (OrdinaryVariable argument : node.getOrdinaryVariableList()) {
			ObjectEntity type = model.getObjectEntityContainer().getObjectEntityByType(argument.getValueType());
			String name = "entityOfUndo" + found.size();
			on(() -> editor.getController().getModelController().createEntityInstance(type, name));
			found.add(model.getObjectEntityContainer().getEntityInstanceByName(name));
		}
		return found;
	}

	/** The node that the most tables name: its rename has the most to take back. */
	private static ResidentNode mostUsed(List<ResidentNode> residents) {
		return Collections.max(residents, Comparator.comparingLong(node -> residents.stream()
				.filter(other -> other.getTableFunction() != null && other.getTableFunction().contains(node.getName()))
				.count()));
	}

	/** A description that's still being typed goes into the list before the step that comes after it. */
	@Test
	public void typingAndThenMovingAreTwoSteps() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			editor.getModelTree().getCommands().open(mfrag);
			editor.getPartHost().describe(mfrag, "half a sent");
			for (java.awt.Component item : editor.getCanvas().menuOfEmptyPlace().getComponents()) {
				((JMenuItem) item).doClick();
			}
		});
		assertEquals("Undo nodes arranged", "Undo Arrange", editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertEquals("half a sent", mfrag.getDescription());
		assertEquals("Undo description of " + mfrag.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertFalse("half a sent".equals(mfrag.getDescription()));
		assertFalse(editor.getCanvas().canUndo());
	}

	@Test
	public void theStepIsNamedFromTheFirstLetterAndNoOlderOfferStays() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		ResidentNode node = mfrag.getResidentNodeList().get(0);
		on(() -> {
			editor.getModelTree().getCommands().open(node);
			editor.getPartHost().setColour(Collections.<Node>singletonList(node), Color.PINK);
		});
		assertEquals(1, offers((Container) find(editor, "statusLine")));
		String before = node.getDescription();
		on(() -> editor.getPartHost().describe(node, "a"));
		assertEquals("Undo description of " + node.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		assertEquals(0, offers((Container) find(editor, "statusLine")));
		on(() -> { // typed away again: no step
			editor.getPartHost().describe(node, "");
			editor.getPartHost().described();
		});
		assertEquals(before, node.getDescription());
		assertEquals("Undo colour of " + node.getName(), editor.getCanvas().getUndoManager().getUndoPresentationName());
		on(() -> editor.getCanvas().undo());
		assertFalse(editor.getCanvas().canUndo());
	}

	/** A step that came to nothing stays at the end of the list, unseen: a change without <i>Undo</i> still empties it. */
	@Test
	public void aDroppedStepDoesntKeepTheListFromEmptying() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			editor.getPartHost().setColour(Collections.<Node>singletonList(mfrag.getResidentNodeList().get(0)), Color.PINK);
			editor.getPartHost().describe(mfrag, "a");
			editor.getPartHost().describe(mfrag, "");
			editor.getPartHost().described();
		});
		on(() -> editor.getCanvas().undo());
		on(() -> editor.getCanvas().redo());
		assertTrue(editor.getCanvas().canUndo());
		on(() -> editor.getController().insertDomainMFrag());
		assertFalse(editor.getCanvas().canUndo() || editor.getCanvas().canRedo());
	}

	@Test
	public void theKeysInTheFieldTakeBackTheTyping() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> editor.getModelTree().getCommands().open(mfrag));
		String before = EditorController.getDescription(mfrag);
		JTextArea field = (JTextArea) find(editor, "description");
		on(() -> field.insert("typed ", 0));
		on(() -> {
			KeyStroke undo = KeyStroke.getKeyStroke(KeyEvent.VK_Z, Shortcuts.menuMask());
			field.getActionMap().get(field.getInputMap().get(undo)).actionPerformed(new ActionEvent(field, 0, "undo"));
		});
		assertEquals(before, field.getText());
		assertEquals(before, EditorController.getDescription(mfrag));
	}

	/** A plug-in node has a panel of its own, which stays when the model changes: its field follows <i>Undo</i> too. */
	@Test
	public void undoShowsInTheFieldOfAPluginNode() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		MFrag mfrag = model.getDomainMFragList().get(0);
		on(() -> {
			IdentityNode identity = new IdentityNode("Mirror", mfrag);
			mfrag.addResidentNode(identity);
			editor.getController().editedElsewhere();
		});
		ResidentNode node = mfrag.getResidentNodeList().get(mfrag.getResidentNodeList().size() - 1);
		on(() -> editor.getModelTree().getCommands().open(node));
		JTextArea field = (JTextArea) find(editor, "description");
		String before = field.getText();
		on(() -> field.insert("plug text", 0));
		on(() -> editor.getPartHost().described());
		on(() -> editor.getCanvas().undo());
		assertEquals(before, ((JTextArea) find(editor, "description")).getText());
	}

	private static Component find(Container parent, String name) {
		for (Component child : parent.getComponents()) {
			Component found = name.equals(child.getName()) ? child
					: child instanceof Container ? find((Container) child, name) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return how many <i>Undo</i> buttons the status line shows */
	private static int offers(Container line) {
		int offers = 0;
		for (Component part : line.getComponents()) {
			if (part instanceof AbstractButton && part.isVisible() && "Undo".equals(((AbstractButton) part).getText())) {
				offers++;
			}
		}
		return offers;
	}

	/** What is typed in a table and can't be read yet keeps a name, after <i>Undo</i> as after a rename by hand. */
	@Test
	public void undoOfARenameSaysWhichTypedTextKeepsTheName() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		List<ResidentNode> residents = editor.getController().residents();
		ResidentNode user = null, used = null;
		for (ResidentNode one : residents) {
			for (ResidentNode other : residents) {
				if (one != other && one.getTableFunction() != null && one.getTableFunction().contains(other.getName())) {
					user = one;
					used = other;
				}
			}
		}
		ResidentNode table = user, renamed = used;
		on(() -> rename(renamed, "Renamed"));
		on(() -> {
			editor.openTable(table);
			javax.swing.text.Document text = editor.getDock().getTable().getScript().getDocument();
			text.insertString(text.getLength(), "\nif any x have (Renamed = ", null);
		});
		told.clear();
		on(() -> editor.getCanvas().undo());
		assertEquals(told.toString(), 1, told.size());
		assertTrue(told.get(0), told.get(0).contains(table.getName()));
	}

	/** A file can have a name that nobody may give: <i>Undo</i> of its rename says so, and nothing fails. */
	@Test
	public void anOldNameThatIsNotAllowedDoesntComeBack() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		ResidentNode node = editor.getController().residents().get(0);
		on(() -> node.setName("exists")); // a reserved word, as a file can have
		on(() -> rename(node, "Renamed"));
		on(() -> editor.getCanvas().undo());
		on(() -> {
		});
		assertEquals("Renamed", node.getName());
		assertFalse(editor.getCanvas().canUndo() || editor.getCanvas().canRedo());
		assertEquals("The name stays Renamed: exists is a reserved word. There is nothing left to undo.", said());
	}

	/** With polymorphism, a name another node has makes an alias, which isn't a step. */
	@Test
	public void aRenameThatMakesAnAliasIsNoStep() throws Exception {
		open(new File(EXAMPLES, "ServerRoom/ServerRoom.ubf"));
		List<ResidentNode> residents = editor.getController().residents();
		ResidentNode node = residents.get(0), other = residents.get(1);
		on(() -> editor.getController().getModelController().setPolymorphismEnabled(true));
		on(() -> editor.getPartHost().setColour(Collections.<Node>singletonList(other), Color.PINK));
		on(() -> rename(node, other.getName()));
		assertTrue(node.getName(), node.getName().endsWith(other.getName()) && !node.getName().equals(other.getName()));
		assertFalse(editor.getCanvas().canUndo());
	}

	@Test
	public void aLongNameIsCutInTheMenuAndWholeInTheStatus() {
		ChangeStep step = new ChangeStep("rename of AVeryLongNameOfANode to AnotherVeryLongName", null, null, null, null, null);
		assertEquals(40, step.getPresentationName().length());
		assertTrue(step.getPresentationName().endsWith("\u2026"));
		assertTrue(step.getWholeName().endsWith("AnotherVeryLongName"));
	}
}
