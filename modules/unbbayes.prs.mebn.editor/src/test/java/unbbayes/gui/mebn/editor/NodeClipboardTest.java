package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.draw.UShape;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.EnumType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.util.clipboard.InternalClipboard;

/** Copying, cutting and pasting nodes on the new editor's canvas (#2878), with the StarTrek model. */
public class NodeClipboardTest {

	private static final File STAR_TREK = new File("examples/mebn/StarTrek/StarTrek.ubf");

	private interface Step {
		void run() throws Exception;
	}

	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;
	private MEBNEditor editor;

	private static void on(Step step) throws Exception {
		Throwable[] failed = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				step.run();
			} catch (Throwable e) {
				failed[0] = e;
			}
		});
		if (failed[0] != null) {
			throw new AssertionError(failed[0].getMessage(), failed[0]);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	@Before
	public void open() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		InternalClipboard.getInstance().putToClipboard(null);
		model = new UbfIO().loadMebn(STAR_TREK);
		on(() -> {
			editor = new MEBNEditor(model, null, Locale.ENGLISH);
			editor.setSize(1280, 700);
			editor.setConfirm(question -> true);
		});
	}

	@After
	public void emptyTheClipboard() {
		InternalClipboard.getInstance().putToClipboard(null);
	}

	private MFrag show(String name) {
		for (MFrag mfrag : model.getDomainMFragList()) {
			if (mfrag.getName().equals(name)) {
				editor.getController().setCurrentMFrag(mfrag);
				editor.getCanvas().resetGraph();
				return mfrag;
			}
		}
		throw new AssertionError(name);
	}

	private void select(Node... nodes) {
		editor.getCanvas().setShapeStateAll(UShape.STATE_NONE, null);
		for (Node node : nodes) {
			editor.getCanvas().getNodeUShape(node).setState(UShape.STATE_SELECTED, null);
		}
	}

	private void copy(Node... nodes) {
		select(nodes);
		editor.getCanvas().copySelection();
	}

	/** @return the nodes that a paste added */
	private List<Node> paste() {
		List<Node> before = new ArrayList<>(editor.getController().getCurrentMFrag().getNodes());
		editor.getCanvas().pasteFromClipboard();
		List<Node> added = new ArrayList<>(editor.getController().getCurrentMFrag().getNodes());
		added.removeIf(node -> before.stream().anyMatch(one -> one == node));
		return added;
	}

	private String said() {
		return editor.getStatus().getText();
	}

	private static Node[] all(MFrag mfrag) {
		return mfrag.getNodes().toArray(new Node[0]);
	}

	private static Node named(List<Node> nodes, String name) {
		return nodes.stream().filter(node -> node.getName().equals(name)).findFirst()
				.orElseThrow(() -> new AssertionError(name + " in " + nodes));
	}

	/** @return all that the nodes of an MFrag say, sorted; the names of input and context nodes are only numbers */
	private static List<String> says(MFrag mfrag) {
		List<String> said = new ArrayList<>();
		for (Node node : mfrag.getNodes()) {
			String text = Part.of(node) + " " + Part.label(node, new Words(Locale.ENGLISH)) + " " + node.getColor();
			if (node instanceof ResidentNode) {
				ResidentNode resident = (ResidentNode) node;
				text += " " + resident.getTypeOfStates() + " " + resident.getOrdinaryVariableList() + " " + resident.getTableFunction()
						+ " " + resident.getArgumentList().size() + " " + resident.getDescription();
				for (StateLink state : resident.getPossibleValueLinkList()) {
					text += " " + state + state.isGloballyExclusive();
				}
			} else if (node instanceof InputNode) {
				text += " " + ((InputNode) node).getInputInstanceOf();
			}
			said.add(text);
		}
		for (Edge arc : mfrag.getEdges()) {
			said.add(Part.label((Node) arc.getOriginNode(), new Words(Locale.ENGLISH)) + " -> "
					+ Part.label((Node) arc.getDestinationNode(), new Words(Locale.ENGLISH)));
		}
		Collections.sort(said);
		return said;
	}

	private static List<INode> parents(MFrag mfrag, Node child) {
		List<INode> parents = new ArrayList<>();
		for (Edge arc : mfrag.getEdges()) {
			if (arc.getDestinationNode() == child) {
				parents.add(arc.getOriginNode());
			}
		}
		return parents;
	}

	private MultiEntityBayesianNetwork saveAndOpen() throws Exception {
		// a Mac's temporary folder is behind a link, and a model saved through a link can't be opened
		File file = new File(folder.getRoot().getCanonicalFile(), "pasted.ubf");
		new UbfIO().saveMebn(file, model);
		return new UbfIO().loadMebn(file);
	}

	@Test
	public void everyMFragSaysTheSameAfterACutAndAPaste() throws Exception {
		on(() -> {
			for (MFrag mfrag : new ArrayList<>(model.getDomainMFragList())) {
				show(mfrag.getName());
				List<String> before = says(mfrag);
				select(all(mfrag));
				editor.getCanvas().cutSelection();
				assertEquals(mfrag + ": " + said(), 0, mfrag.getNodes().size());
				editor.getCanvas().pasteFromClipboard();
				assertEquals(mfrag.getName(), String.join("\n", before), String.join("\n", says(mfrag)));
			}
		});
		assertEquals(model.getDomainMFragList().size(), saveAndOpen().getDomainMFragList().size());
	}

	/** A node that stands for a number (#2595) stays one when it is copied, and in the file. */
	@Test
	public void aNumberKeepsItsType() throws Exception {
		NodeNumber number = new NodeNumber(NumericType.parse("Real[-50..150]").withUnit("\u00b0C"), 24, Collections.singletonList(30.0));
		String[] name = new String[1];
		on(() -> {
			show("DangerToSelf_MFrag");
			ResidentNode danger = model.getDomainResidentNode("DangerToSelf");
			danger.removeAllPossibleValues();
			danger.setNumber(number);
			copy(danger);
			danger.setNumber(null);
			danger.setNumberWithoutType(true); // what was copied counts, not what it is now
			ResidentNode pasted = (ResidentNode) paste().stream().filter(node -> node instanceof ResidentNode).findFirst().get();
			assertEquals(number, pasted.getNumber());
			name[0] = pasted.getName();
			copy(danger);
			ResidentNode second = (ResidentNode) paste().stream().filter(node -> node instanceof ResidentNode).findFirst().get();
			assertTrue(second.isNumberWithoutType());
		});
		assertEquals(number, saveAndOpen().getDomainResidentNode(name[0]).getNumber());
	}

	/** Input and context nodes keep their arguments also when they are older than the resident node that they name. */
	@Test
	public void theOrderOfTheNodesDoesNotMatter() throws Exception {
		on(() -> {
			MFrag mfrag = show("Starship_MFrag");
			ResidentNode resident = model.getDomainResidentNode("DistFromOwn");
			InputNode input = mfrag.getInputNodeList().stream()
					.filter(node -> node.getInputInstanceOf() == resident).findFirst().get();
			ContextNode condition = mfrag.getContextNodeList().get(0);
			ResidentNodePointer pointer = new ResidentNodePointer(resident, condition);
			for (int i = 0; i < resident.getOrdinaryVariableList().size(); i++) {
				pointer.addOrdinaryVariable(resident.getOrdinaryVariableList().get(i), i);
			}
			condition.setFormulaTree(new NodeFormulaTree(resident.getName(), EnumType.OPERAND, EnumSubType.NODE, pointer));
			mfrag.getNodes().sort(Comparator.comparing(node -> node instanceof ResidentNode)); // the residents last
			assertTrue(mfrag.getNodes().indexOf(input) < mfrag.getNodes().indexOf(resident));
			editor.getCanvas().resetGraph();
			copy(all(mfrag));
			ResidentNode copied = (ResidentNode) named(paste(), "DistFromOwn_1");
			assertEquals("nothing is without its arguments", 0, says(mfrag).stream().filter(text -> text.contains("(_")).count());
			List<ResidentNodePointer> pointers = new ArrayList<>();
			for (Node node : mfrag.getNodes()) {
				Object use = node instanceof InputNode ? ((InputNode) node).getResidentNodePointer()
						: node instanceof ContextNode ? ((ContextNode) node).getFormulaTree().getNodeVariable() : null;
				if (use instanceof ResidentNodePointer && ((ResidentNodePointer) use).getResidentNode() == copied) {
					pointers.add((ResidentNodePointer) use);
				}
			}
			assertEquals("the copies of the input and the condition", 2, pointers.size());
			for (ResidentNodePointer use : pointers) {
				assertEquals(copied.getOrdinaryVariableList().size(), use.getOrdinaryVariableList().size());
				assertFalse(use.getOrdinaryVariableList().contains(null));
			}

			select(all(mfrag));
			List<String> before = says(mfrag);
			editor.getCanvas().cutSelection();
			editor.getCanvas().pasteFromClipboard();
			assertEquals("a cut and a paste", String.join("\n", before), String.join("\n", says(mfrag)));
		});
	}

	@Test
	public void aCopiedGroupRefersToItsOwnNodesAndTheModelCanBeSaved() throws Exception {
		on(() -> {
			MFrag mfrag = show("DangerToSelf_MFrag");
			List<String> before = says(mfrag);
			Node[] originals = all(mfrag);
			copy(originals);
			assertEquals("Copied " + originals.length + " nodes.", said());
			List<Node> pasted = paste();
			assertEquals(originals.length, pasted.size());
			assertEquals("the copies are selected", originals.length, editor.getController().getSelectedNodes().size());
			ResidentNode copy = (ResidentNode) named(pasted, "DangerToSelf_1");
			for (OrdinaryVariable argument : copy.getOrdinaryVariableList()) {
				assertTrue(argument + " is a copy", pasted.stream().anyMatch(node -> node == argument));
			}
			for (INode parent : parents(mfrag, copy)) {
				assertTrue(parent + " is a copy", pasted.stream().anyMatch(node -> node == parent));
			}
			assertEquals(parents(mfrag, mfrag.getResidentNodeList().stream()
					.filter(node -> node.getName().equals("DangerToSelf")).findFirst().get()).size(), parents(mfrag, copy).size());
			for (Node node : pasted) {
				if (node instanceof ContextNode) {
					for (Node inFormula : ((ContextNode) node).getFormulaTree().getNamedNodes()) {
						assertTrue(inFormula + " in " + node, !(inFormula instanceof OrdinaryVariable)
								|| pasted.stream().anyMatch(one -> one == inFormula));
					}
				}
			}
			assertTrue("the originals say what they said", says(mfrag).containsAll(before));
			List<Rectangle> places = new ArrayList<>();
			for (Node node : mfrag.getNodes()) {
				Rectangle body = ((MFragNodeShape) editor.getCanvas().getNodeUShape(node)).getBody();
				assertTrue("on another node: " + node, places.stream().noneMatch(body::intersects));
				places.add(body);
			}
		});
		MultiEntityBayesianNetwork again = saveAndOpen();
		assertEquals(model.getDomainResidentNode("DangerToSelf_1").getTableFunction(),
				again.getDomainResidentNode("DangerToSelf_1").getTableFunction());
		assertEquals(model.getDomainResidentNode("DangerToSelf_1").getPossibleValueLinkList().size(),
				again.getDomainResidentNode("DangerToSelf_1").getPossibleValueLinkList().size());
	}

	@Test
	public void aChangeOfTheCopyLeavesTheOriginalAsItWas() throws Exception {
		on(() -> {
			MFrag mfrag = show("DangerToSelf_MFrag");
			ResidentNode original = model.getDomainResidentNode("DangerToSelf");
			original.setColor(Color.RED);
			ContextNode condition = mfrag.getContextNodeList().get(0);
			String formula = condition.getFormulaTree().getFormulaViewText();
			int states = original.getPossibleValueLinkList().size();
			copy(original, condition);
			List<Node> pasted = paste();
			ResidentNode copy = (ResidentNode) named(pasted, "DangerToSelf_1");
			assertEquals(Color.RED, copy.getColor());
			assertEquals("the same variables: they weren't copied", original.getOrdinaryVariableList(), copy.getOrdinaryVariableList());
			assertSame(original.getOrdinaryVariableList().get(0), copy.getOrdinaryVariableList().get(0));
			assertEquals("the same parents: they weren't copied", parents(mfrag, original), parents(mfrag, copy));
			copy.getPossibleValueLinkList().get(0).setGloballyExclusive(true);
			copy.removeAllPossibleValues();
			assertEquals(states, original.getPossibleValueLinkList().size());
			assertFalse(original.getPossibleValueLinkList().get(0).isGloballyExclusive());
			ContextNode copied = (ContextNode) pasted.get(pasted.get(0) == copy ? 1 : 0);
			assertNotSame(condition.getFormulaTree(), copied.getFormulaTree());
			assertEquals(formula, copied.getFormulaTree().getFormulaViewText());
			copied.getFormulaTree().removeAllChildren();
			assertEquals(formula, condition.getFormulaTree().getFormulaViewText());
			assertNotNull("a second paste isn't the first one's", named(paste(), "DangerToSelf_2"));
			assertEquals(states, model.getDomainResidentNode("DangerToSelf_2").getPossibleValueLinkList().size());
		});
	}

	@Test
	public void aTableNamesTheCopiesOfTheParents() throws Exception {
		on(() -> {
			MFrag mfrag = show("DangerToSelf_MFrag");
			ResidentNode child = (ResidentNode) editor.getController().insertResidentNode(10, 10);
			ResidentNode parent = (ResidentNode) editor.getController().insertResidentNode(10, 200);
			editor.getController().rename(parent, "Mother");
			editor.getController().rename(child, "Child");
			editor.getController().insertEdge(new Edge(parent, child));
			child.setTableFunction("if any s have (Mother = true) [true = 1] else [true = 0] // GrandMother");
			editor.getCanvas().update();
			copy(child, parent);
			paste();
			assertEquals("if any s have (Mother_1 = true) [true = 1] else [true = 0] // GrandMother",
					model.getDomainResidentNode("Child_1").getTableFunction());
			copy(child);
			paste();
			assertEquals("its parent is still the first one", child.getTableFunction(),
					model.getDomainResidentNode("Child_2").getTableFunction());
			assertSame(parent, parents(mfrag, model.getDomainResidentNode("Child_2")).get(0));
		});
	}

	/** Another MFrag gets the variables that it doesn't have, once for all the nodes that name them, and no arcs from outside. */
	@Test
	public void anotherMFragGetsTheVariablesThatAreMissing() throws Exception {
		on(() -> {
			show("DangerToSelf_MFrag");
			ResidentNode original = model.getDomainResidentNode("DangerToSelf");
			copy(original);
			editor.getController().insertDomainMFrag();
			MFrag mfrag = editor.getController().getCurrentMFrag();
			editor.getCanvas().resetGraph();
			paste();
			ResidentNode copy = model.getDomainResidentNode("DangerToSelf_1");
			assertSame(mfrag, copy.getMFrag());
			assertEquals(original.getOrdinaryVariableList().size(), mfrag.getOrdinaryVariableList().size());
			for (int i = 0; i < copy.getOrdinaryVariableList().size(); i++) {
				OrdinaryVariable was = original.getOrdinaryVariableList().get(i), is = copy.getOrdinaryVariableList().get(i);
				assertNotSame(was, is);
				assertSame(mfrag, is.getMFrag());
				assertEquals(was.getName(), is.getName());
				assertSame(was.getValueType(), is.getValueType());
			}
			assertEquals(0, mfrag.getEdges().size());
			paste();
			assertEquals("the second paste finds them", original.getOrdinaryVariableList().size(),
					mfrag.getOrdinaryVariableList().size());
		});
		assertNotNull(saveAndOpen().getDomainResidentNode("DangerToSelf_2"));
	}

	/** The observations go with their node, and a paste doesn't bring them back: the user is told. */
	@Test
	public void aCutAndADeletionSayHowManyObservationsWent() throws Exception {
		on(() -> {
			MFrag mfrag = show("Starship_MFrag");
			ResidentNode resident = model.getDomainResidentNode("CloakMode");
			Entity value = resident.getPossibleValueLinkList().get(0).getState();
			ObjectEntityInstance[] nobody = new ObjectEntityInstance[0];
			resident.addRandomVariableFinding(new RandomVariableFinding(resident, nobody, value, model));
			copy(resident);
			assertEquals("a copy takes nothing away", "Copied: CloakMode(st).", said());
			editor.getCanvas().cutSelection();
			assertEquals("Cut: CloakMode(st). 1 observation was deleted too.", said());
			paste();
			ResidentNode pasted = model.getDomainResidentNode("CloakMode");
			assertEquals(0, pasted.getRandomVariableFindingList().size());

			pasted.addRandomVariableFinding(new RandomVariableFinding(pasted, nobody, value, model));
			pasted.addRandomVariableFinding(new RandomVariableFinding(pasted, nobody, pasted.getPossibleValueLinkList().get(1).getState(), model));
			select(pasted);
			editor.getCanvas().DeleteSelectedShape();
			assertEquals("Deleted CloakMode(st). 2 observations were deleted too.", said());

			ResidentNode other = model.getDomainResidentNode("HarmPotential");
			other.addRandomVariableFinding(new RandomVariableFinding(other, nobody, value, model));
			editor.getModelTree().getCommands().delete(mfrag);
			assertEquals("Deleted Starship_MFrag. 1 observation was deleted too.", said());
		});
	}

	/** A table still names the parents that the other MFrag doesn't have, so the user has to know which they are. */
	@Test
	public void aPasteSaysWhichParentsAreMissing() throws Exception {
		on(() -> {
			show("DangerToSelf_MFrag");
			ResidentNode original = model.getDomainResidentNode("DangerToSelf");
			copy(original);
			paste();
			assertEquals("they are here", "Pasted: DangerToSelf_1(s, t).", said());
			copy(all(original.getMFrag()));
			editor.getController().insertDomainMFrag();
			editor.getCanvas().resetGraph();
			paste();
			assertTrue("they came too: " + said(), said().endsWith("."));
			assertFalse(said(), said().contains("Without"));

			show("DangerToSelf_MFrag");
			copy(original);
			editor.getController().insertDomainMFrag();
			editor.getCanvas().resetGraph();
			paste();
			assertTrue(said(), said().startsWith("Pasted: DangerToSelf_"));
			assertTrue(said(), said().endsWith(" Arcs are missing, because these parents aren\u2019t in this MFrag: HarmPotential(st, t), OperatorSpecies(st)."));
		});
	}

	@Test
	public void theStatusLineSaysWhyNothingHappens() throws Exception {
		on(() -> {
			MFrag mfrag = show("DangerToSelf_MFrag");
			int nodes = mfrag.getNodes().size();
			editor.getCanvas().pasteFromClipboard();
			assertEquals("There are no copied nodes to paste.", said());
			copy();
			assertEquals("Select a node to copy it.", said());
			assertNull(InternalClipboard.getInstance().getFromClipboard());

			ResidentNode resident = model.getDomainResidentNode("DangerToSelf");
			copy(resident);
			Object held = InternalClipboard.getInstance().getFromClipboard();
			editor.setEditingPaused(true);
			select(resident);
			editor.getCanvas().cutSelection();
			editor.getCanvas().pasteFromClipboard();
			assertEquals("You can change the model when the question ends.", said());
			editor.setEditingPaused(false);
			assertSame("the clipboard keeps what it had", held, InternalClipboard.getInstance().getFromClipboard());
			assertEquals(nodes, mfrag.getNodes().size());

			MultiEntityBayesianNetwork other = new MultiEntityBayesianNetwork("Other");
			editor = new MEBNEditor(other, null, Locale.ENGLISH);
			editor.getController().insertDomainMFrag();
			editor.getCanvas().resetGraph();
			editor.getCanvas().pasteFromClipboard();
			assertEquals("Nodes can only be pasted into the model they were copied from.", said());
			assertEquals(0, editor.getController().getCurrentMFrag().getNodes().size());
		});
	}

	@Test
	public void aCutThatIsRefusedOrOfAPlugInsNodeDeletesNothing() throws Exception {
		on(() -> {
			show("StarshipData_MFrag");
			ResidentNode zone = model.getDomainResidentNode("StarshipZone"); // a formula of Starship_MFrag names it
			editor.setConfirm(question -> false);
			select(zone);
			editor.getCanvas().cutSelection();
			assertSame(zone, model.getDomainResidentNode("StarshipZone"));
			assertNull(InternalClipboard.getInstance().getFromClipboard());

			Node identity = new IdentityNode("Mirror", editor.getController().getCurrentMFrag());
			assertFalse(NodeClipboard.canCopy(identity));
			assertTrue(NodeClipboard.canCopy(zone));
		});
	}
}
