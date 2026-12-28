package unbbayes.gui.mebn.editor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import unbbayes.gui.mebn.editor.NodeEdits.Values;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;

/** What the inspector changes in a node (#2878), without a window. */
public class NodeEditsTest {

	private final Words words = new Words(Locale.ENGLISH);
	private MultiEntityBayesianNetwork model;
	private Entities entities;
	private NodeEdits edits;
	private ResidentNode danger, harm;

	@Before
	public void open() throws Exception {
		model = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf"));
		ModelController commands = new ModelController(model);
		entities = new Entities(commands, words);
		edits = new NodeEdits(commands, entities, words);
		danger = model.getDomainResidentNode("DangerToSelf");
		harm = model.getDomainResidentNode("HarmPotential");
	}

	private static List<String> names(List<? extends Node> nodes) {
		return nodes.stream().map(Node::getName).collect(Collectors.toList());
	}

	private static List<String> states(ResidentNode node) {
		return node.getPossibleValueList().stream().map(Entity::getName).collect(Collectors.toList());
	}

	private static StateLink state(ResidentNode node, String name) {
		return node.getPossibleValueLinkList().stream().filter(one -> one.getState().getName().equals(name)).findFirst().get();
	}

	private static OrdinaryVariable variable(Node inMFragOf, String name) {
		return ((ResidentNode) inMFragOf).getMFrag().getOrdinaryVariableByName(name);
	}

	/** Observes DangerToSelf(ship, time) to be a state. */
	private void observe(String state) {
		ObjectEntityInstance ship = entity("Starship", "Ship1"), time = entity("TimeStep", "Time1");
		danger.addRandomVariableFinding(new RandomVariableFinding(danger, new ObjectEntityInstance[] {ship, time},
				state(danger, state).getState(), model));
	}

	private ObjectEntityInstance entity(String type, String name) {
		ObjectEntity of = model.getObjectEntityContainer().getObjectEntityByName(type);
		if (entities.entitiesOf(of).stream().noneMatch(one -> one.getName().equals(name))) {
			assertNull(entities.addEntity(of, name));
		}
		return entities.entitiesOf(of).stream().filter(one -> one.getName().equals(name)).findFirst().get();
	}

	@Test
	public void anArgumentIsAddedAndRemoved() {
		assertEquals(Arrays.asList("s", "t"), names(danger.getOrdinaryVariableList()));
		assertEquals(Collections.singletonList("st"), names(edits.variablesLeft(danger)));
		OrdinaryVariable st = variable(danger, "st");
		assertNull("nothing is lost", edits.questionBeforeAdding(danger, st));
		edits.addArgument(danger, st);
		assertEquals(Arrays.asList("s", "t", "st"), names(danger.getOrdinaryVariableList()));
		assertTrue(edits.variablesLeft(danger).isEmpty());
		edits.removeArgument(danger, st);
		assertEquals(Arrays.asList("s", "t"), names(danger.getOrdinaryVariableList()));
		assertNotNull("it stays in the MFrag", variable(danger, "st"));
	}

	/** In this old file some nodes have another MFrag's variable as an argument, and the model takes no second one that equals it. */
	@Test
	public void everyOfferedVariableCanBeAdded() throws Exception {
		MultiEntityBayesianNetwork old = new UbfIO().loadMebn(new File("examples/mebn/StarTrek/StarTrek_Simple_TwoSTs.ubf"));
		ModelController commands = new ModelController(old);
		NodeEdits oldEdits = new NodeEdits(commands, new Entities(commands, words), words);
		boolean foreign = false;
		for (MFrag mfrag : old.getDomainMFragList()) {
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				foreign |= node.getOrdinaryVariableList().stream().anyMatch(one -> one.getMFrag() != mfrag);
				for (OrdinaryVariable variable : oldEdits.variablesLeft(node)) {
					oldEdits.addArgument(node, variable);
				}
				assertTrue(node.getName(), oldEdits.variablesLeft(node).isEmpty());
			}
		}
		assertTrue("the file has such a node", foreign);
	}

	@Test
	public void observationsGoWithAnotherNumberOfArguments() {
		observe("Hi");
		OrdinaryVariable st = variable(danger, "st"), s = variable(danger, "s");
		assertEquals("Add the argument st to DangerToSelf? Its observations have no entity for it.\n1 observation will be deleted too.",
				edits.questionBeforeAdding(danger, st));
		assertTrue(edits.questionBeforeRemoving(danger, s).contains("\n1 observation will be deleted too."));
		edits.addArgument(danger, st);
		assertTrue(danger.getRandomVariableFindingList().isEmpty());
	}

	@Test
	public void aStateIsAddedOnce() {
		assertEquals("DangerToSelf has the state Hi already.", edits.addState(danger, "Hi"));
		assertEquals(words.get("nameDigit"), edits.addState(danger, "9lives"));
		assertNull(edits.addState(danger, "Extreme"));
		assertTrue(states(danger).contains("Extreme"));
		assertNull("another node's state is used again", edits.addState(harm, "Extreme"));
		assertSame(state(danger, "Extreme").getState(), state(harm, "Extreme").getState());
	}

	@Test
	public void statesOfOtherNodesAreOffered() {
		List<String> offered = edits.statesElsewhere(danger).stream().map(Entity::getName).collect(Collectors.toList());
		assertFalse(offered.isEmpty());
		assertTrue(Collections.disjoint(offered, states(danger)));
		edits.addState(danger, edits.statesElsewhere(danger).get(0));
		assertTrue(states(danger).contains(offered.get(0)));
	}

	@Test
	public void aStateThatIsUsedAsksAndNamesTheTables() {
		assertTrue(edits.tablesWith(danger, Collections.singleton(state(danger, "Hi").getState())).contains(danger));
		observe("Hi");
		observe("Low");
		String question = edits.questionBeforeRemoving(danger, state(danger, "Hi"));
		assertTrue(question, question.startsWith("Remove the state Hi from DangerToSelf?\n"
				+ "Used in the table of DangerToSelf, in DangerToSelf_MFrag."));
		assertTrue(question, question.endsWith("\n1 observation will be deleted too."));

		edits.removeState(danger, state(danger, "Hi"));
		assertFalse(states(danger).contains("Hi"));
		assertEquals(1, danger.getRandomVariableFindingList().size());
		assertEquals("Low", danger.getRandomVariableFindingList().get(0).getState().getName());
	}

	@Test
	public void aNewStateGoesWithoutAQuestion() {
		assertNull(edits.addState(danger, "Extreme"));
		assertNull(edits.questionBeforeRemoving(danger, state(danger, "Extreme")));
	}

	/** A child's table names the state only where it compares the node with it, not where another node has the same state. */
	@Test
	public void aChildsTableCountsOnlyWhenItComparesTheNode() {
		OrdinaryVariable t = variable(danger, "t");
		ResidentNode child = new ResidentNode("Child", danger.getMFrag());
		danger.getMFrag().addResidentNode(child);
		assertNull(edits.addState(child, "Hi"));
		assertNull(edits.addState(child, "Odd"));
		edits.addArgument(child, t);
		List<Node> parents = edits.parentsFor(child);
		assertTrue(names(parents).contains("DangerToSelf"));
		try {
			danger.getMFrag().addEdge(new unbbayes.prs.Edge(danger, child));
		} catch (Exception e) {
			throw new AssertionError(e);
		}
		List<Entity> low = Collections.singletonList(state(danger, "Low").getState());
		List<Entity> hi = Collections.singletonList(state(danger, "Hi").getState());
		child.setTableFunction("if any s have ( DangerToSelf = Low ) [ Hi = 1, Odd = 0 ] else [ Hi = 0, Odd = 1 ]");
		assertTrue(edits.tablesWith(danger, low).contains(child));
		assertFalse("Hi is the child's own state there", edits.tablesWith(danger, hi).contains(child));
		child.setTableFunction("if any s have ( DangerToSelf = Low [ this isn't a table");
		assertTrue("nobody can tell", edits.tablesWith(danger, low).contains(child));
		child.setTableFunction("lpd2 case { any { s : DangerToSelf(s, t) = Low } -> Hi; else -> Odd }");
		assertTrue("LPD 2", edits.tablesWith(danger, low).contains(child));
		assertFalse(edits.tablesWith(danger, hi).contains(child));
		child.setTableFunction("lpd2 case { any { s : DangerToSelf(s, t) = Low");
		assertTrue(edits.tablesWith(danger, low).contains(child));
	}

	@Test
	public void theKindOfValuesChanges() {
		observe("Hi");
		assertSame(Values.LIST, NodeEdits.valuesOf(danger));
		String question = edits.questionBeforeChanging(danger);
		assertTrue(question, question.startsWith("Give DangerToSelf other values?") && question.contains("1 observation will be deleted too"));
		edits.setValues(danger, Values.TRUE_FALSE, null);
		assertSame(Values.TRUE_FALSE, NodeEdits.valuesOf(danger));
		assertTrue(states(danger).containsAll(Arrays.asList("true", "false")));
		assertTrue(danger.getRandomVariableFindingList().isEmpty());

		ObjectEntity zone = model.getObjectEntityContainer().getObjectEntityByName("Zone");
		edits.setValues(danger, Values.ENTITIES, zone);
		assertSame(zone, NodeEdits.entityTypeOf(danger));
		assertEquals(1, danger.getPossibleValueLinkList().size());
		edits.setValues(danger, Values.LIST, null);
		assertTrue(states(danger).isEmpty());
		assertNull("nothing to lose", edits.questionBeforeChanging(danger));
	}

	@Test
	public void aListOfStatesIsNotLostSilently() {
		danger.setTableFunction("");
		assertNotNull(edits.questionBeforeChanging(danger));
	}

	@Test
	public void casesAreCounted() {
		danger.setTableFunction(null);
		assertEquals(0, NodeEdits.casesOf(danger));
		danger.setTableFunction("[ Hi = .5, Low = .5 ]");
		assertEquals(1, NodeEdits.casesOf(danger));
		danger.setTableFunction("if any st have ( HarmPotential = true ) [ Hi = 1 ] else if any st have ( HarmPotential = false ) "
				+ "[ if any st have ( OperatorSpecies = Klingon ) [ Hi = 1 ] else [ Low = 1 ] ] else [ Un = 1 ]");
		assertEquals(4, NodeEdits.casesOf(danger));
		danger.setTableFunction("if any");
		assertEquals(-1, NodeEdits.casesOf(danger));
		danger.setTableFunction("lpd2 { rest }");
		assertEquals("LPD 2", 1, NodeEdits.casesOf(danger));
		danger.setTableFunction("lpd2 case { any { st : HarmPotential(st, t) } -> case { parent_count > 2 -> Un; else -> Hi }; else -> Low }");
		assertEquals(3, NodeEdits.casesOf(danger));
		danger.setTableFunction("lpd2 case {");
		assertEquals(-1, NodeEdits.casesOf(danger));
	}

	/** An argument gets a variable when only one fits; the user chooses among two. */
	@Test
	public void anInputNodeCopiesAnotherNode() {
		InputNode input = danger.getMFrag().getInputNodeList().stream().filter(one -> one.getInputInstanceOf() == harm).findFirst()
				.get();
		assertSame(harm, input.getInputInstanceOf());
		ResidentNode species = model.getDomainResidentNode("OperatorSpecies");
		edits.setCopied(input, species);
		assertSame(species, input.getInputInstanceOf());
		assertEquals("OperatorSpecies(_)", Part.label(input, words));
		assertEquals(Arrays.asList("s", "st"), names(edits.variablesFor(input, 0)));
		edits.setArgument(input, 0, variable(danger, "s"));
		assertEquals("OperatorSpecies(s)", Part.label(input, words));
		edits.setCopied(input, harm);
		assertEquals("HarmPotential(_, t)", Part.label(input, words));
	}

	@Test
	public void anotherTypeForAVariableTakesTheObservations() {
		OrdinaryVariable s = variable(danger, "s");
		ObjectEntity zone = model.getObjectEntityContainer().getObjectEntityByName("Zone");
		assertNull(edits.questionBeforeChanging(s));
		observe("Hi");
		assertEquals("Change the type of s? The observations of DangerToSelf name entities of the type it has now.\n"
				+ "1 observation will be deleted too.", edits.questionBeforeChanging(s));
		edits.setType(s, zone);
		assertSame(zone.getType(), s.getValueType());
		assertTrue(danger.getRandomVariableFindingList().isEmpty());
	}

	@Test
	public void onlyNodesWithAnArcToItCanBecomeParents() {
		assertTrue("both inputs are parents already", edits.parentsFor(danger).isEmpty());
		ResidentNode other = model.getDomainResidentNode("StarshipClass");
		List<Node> offered = edits.parentsFor(other);
		assertTrue(offered.stream().noneMatch(one -> one == other));
		assertTrue(offered.stream().allMatch(one -> Arcs.problem(one, other, other.getMFrag(), words) == null));
	}

	@Test
	public void onlyNodesWithAsManyArgumentsCanBeAliases() {
		List<ResidentNode> offered = edits.aliasesFor(danger);
		assertTrue(offered.contains(harm));
		assertFalse(offered.contains(danger));
		assertTrue(offered.stream().allMatch(one -> one.getOrdinaryVariableList().size() == 2));
		danger.addEquivalentNode(harm);
		assertEquals(Collections.singletonList(harm), NodeEdits.aliasesOf(danger));
		assertFalse(edits.aliasesFor(danger).contains(harm));
	}
}
