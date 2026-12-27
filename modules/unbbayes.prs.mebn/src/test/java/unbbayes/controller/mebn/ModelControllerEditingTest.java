package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericType;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeAlreadyExistsException;
import unbbayes.prs.mebn.exception.DuplicatedNameException;
import unbbayes.prs.mebn.exception.MFragDoesNotExistException;
import unbbayes.prs.mebn.exception.ReservedWordException;

/** The commands that edit a model, with no window and no display (#2959). */
public class ModelControllerEditingTest {

	private final MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("Shop");
	private final ModelController controller = new ModelController(model);

	@Test
	public void aNodeNeedsAnMFrag() {
		Set<String> names = new HashSet<>(model.getNamesUsed());
		try {
			controller.insertResidentNode(1, 2);
			fail("there is no MFrag to put it in");
		} catch (MFragDoesNotExistException expected) {
			assertEquals("no name was taken", names, model.getNamesUsed());
		}
	}

	/** The names stayed taken, and nobody could find what had them (#3620). */
	@Test
	public void deletingAnMFragFreesTheNamesOfItsNodes() throws Exception {
		MFrag mfrag = controller.insertMFrag();
		String mfragName = mfrag.getName();
		controller.renameResidentNode(controller.insertResidentNode(10, 20), "IsLate");
		controller.renameResidentNode(controller.insertResidentNode(30, 40), "IsPaid");
		String input = controller.insertInputNode(50, 60).getName();
		String context = controller.insertContextNode(70, 80).getName();
		controller.removeMFrag(mfrag);
		for (String name : new String[] {mfragName, "IsLate", "IsPaid", input, context}) {
			assertFalse(name, model.getNamesUsed().contains(name));
		}
		controller.insertMFrag();
		controller.renameResidentNode(controller.insertResidentNode(10, 20), "IsLate");
		ObjectEntity order = controller.createObjectEntity(null);
		assertTrue(controller.renameObjectEntity(order, "IsPaid"));
	}

	/** Two MFrags can each have an input node called IX1 in a file; an entity can have a node's name in an old one (#3596). */
	@Test
	public void aNameThatSomethingElseStillHasStaysTaken() throws Exception {
		MFrag first = controller.insertMFrag();
		ResidentNode node = controller.insertResidentNode(10, 20);
		InputNode input = controller.insertInputNode(50, 60);
		MFrag second = controller.insertMFrag();
		controller.insertInputNode(50, 60).setName(input.getName());
		controller.createObjectEntity(null).setName(node.getName());
		controller.removeMFrag(first);
		assertTrue("the other MFrag has it", model.getNamesUsed().contains(input.getName()));
		assertTrue("an entity has it", model.getNamesUsed().contains(node.getName()));
		controller.removeMFrag(second);
		assertFalse("nothing has it any more", model.getNamesUsed().contains(input.getName()));
	}

	/** The new editor deletes an MFrag's nodes one by one. A variable's name was never one of the model's. */
	@Test
	public void deletingANodeOrAVariableLeavesTheNameOfSomethingElseTaken() throws Exception {
		controller.insertMFrag();
		ResidentNode node = controller.insertResidentNode(10, 20);
		OrdinaryVariable variable = controller.addOrdinaryVariable();
		ObjectEntity entity = controller.createObjectEntity(null);
		variable.setName(entity.getName());
		controller.delete(variable);
		assertTrue("the entity has it", model.getNamesUsed().contains(entity.getName()));
		entity.setName(node.getName());
		controller.delete(node);
		assertTrue("the entity has it", model.getNamesUsed().contains(node.getName()));
	}

	/** A state is the model's: another node can use it, so it isn't deleted with the MFrag. */
	@Test
	public void theStatesOfADeletedMFragKeepTheirNames() throws Exception {
		MFrag mfrag = controller.insertMFrag();
		controller.addPossibleValue(controller.insertResidentNode(10, 20), "Late");
		controller.removeMFrag(mfrag);
		assertTrue(controller.existsPossibleValue("Late"));
		assertTrue(model.getNamesUsed().contains("Late"));
	}

	@Test
	public void theNamesOfEachMFragOfStarTrekAreFreeAfterItIsDeleted() throws Exception {
		File file = new File("examples/mebn/StarTrek/StarTrek.ubf");
		int mfrags = UbfIO.getInstance().loadMebn(file).getDomainMFragList().size();
		for (int i = 0; i < mfrags; i++) {
			ModelController opened = new ModelController(UbfIO.getInstance().loadMebn(file));
			MFrag mfrag = opened.getModel().getDomainMFragList().get(i);
			List<String> names = new ArrayList<String>();
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				names.add(node.getName());
			}
			assertTrue(opened.getModel().getNamesUsed().containsAll(names));
			opened.removeMFrag(mfrag);
			for (String name : names) {
				assertFalse(name, opened.getModel().getNamesUsed().contains(name));
			}
		}
	}

	@Test
	public void newNodesGetFreeNamesAndDeletingFreesThem() throws Exception {
		MFrag mfrag = controller.insertMFrag();
		ResidentNode first = controller.insertResidentNode(10, 20);
		ResidentNode second = controller.insertResidentNode(30, 40);
		assertFalse(first.getName().equals(second.getName()));
		assertEquals(3, first.getPossibleValueLinkList().size());
		assertEquals(30, second.getPosition().getX(), 0);
		InputNode input = controller.insertInputNode(50, 60);
		ContextNode context = controller.insertContextNode(70, 80);
		OrdinaryVariable variable = controller.insertOrdinaryVariable(90, 100);
		assertEquals(5, mfrag.getNodes().size());

		Edge edge = new Edge(input, first);
		assertTrue(controller.insertEdge(edge));
		controller.delete(edge);
		assertTrue(mfrag.getEdges().isEmpty());
		for (Object node : Arrays.asList(first, second, input, context, variable)) {
			controller.delete(node);
		}
		assertTrue(mfrag.getNodes().isEmpty());
		assertFalse(model.getNamesUsed().contains(first.getName()));
		assertFalse(model.getNamesUsed().contains(context.getName()));
	}

	/** A node that a plug-in made (#2877) keeps its name and description, and is refused before anything changes. */
	@Test
	public void aNodeMadeElsewhereIsAddedUnlessItsNameIsTaken() throws Exception {
		MFrag mfrag = controller.insertMFrag();
		ResidentNode node = new ResidentNode("hasSpeed", mfrag);
		node.setDescription("From an ontology");
		controller.addNode(node, 10, 20);
		assertSame(node, model.getDomainResidentNode("hasSpeed"));
		assertEquals("From an ontology", node.getDescription());
		assertEquals(20, node.getPosition().getY(), 0);
		OrdinaryVariable variable = new OrdinaryVariable("v", TypeContainer.getDefaultType(), mfrag);
		controller.addNode(variable, 0, 0);
		assertSame(variable, mfrag.getOrdinaryVariableByName("v"));

		for (Node taken : new Node[] {new ResidentNode("hasSpeed", mfrag),
				new OrdinaryVariable("v", TypeContainer.getDefaultType(), mfrag)}) {
			try {
				controller.addNode(taken, 0, 0);
				fail(taken + " is taken");
			} catch (DuplicatedNameException expected) {
				assertEquals(2, mfrag.getNodes().size());
			}
		}
		MFrag other = controller.insertMFrag();
		try {
			controller.addNode(new ResidentNode("elsewhere", mfrag), 0, 0);
			fail("it was made for the MFrag that isn't the current one");
		} catch (IllegalArgumentException expected) {
			assertTrue(other.getNodes().isEmpty());
			assertFalse(model.getNamesUsed().contains("elsewhere"));
		}
	}

	/** Fails after it was put in the lists, as a plug-in's own code may. */
	private static class FailingNode extends IdentityNode {
		@Override
		public void onAddToMFrag(MFrag mfrag) throws MFragDoesNotExistException {
			super.onAddToMFrag(mfrag);
			if (getName().startsWith("Id")) {
				setName("IsLate"); // now it equals the node that has this name
			}
			throw new IllegalStateException("on purpose");
		}
	}

	/** The model is as it was, also when the node has the name of another one by then. */
	@Test
	public void nothingStaysOfAPluginNodeThatFails() throws Exception {
		MFrag mfrag = controller.insertMFrag();
		ResidentNode late = new ResidentNode("IsLate", mfrag);
		controller.addNode(late, 0, 0);
		Set<String> names = new HashSet<>(model.getNamesUsed());
		try {
			controller.addNode(new FailingNode(), 0, 0);
			fail("it throws");
		} catch (IllegalStateException expected) {
			assertEquals(Arrays.asList(late), mfrag.getNodes());
			assertSame(late, mfrag.getNodes().get(0));
			assertEquals(1, mfrag.getResidentNodeList().size());
			assertSame(late, mfrag.getResidentNodeList().get(0));
			assertSame(late, model.getDomainResidentNode("IsLate"));
			assertSame(late, model.getNode("IsLate"));
			assertEquals(names, model.getNamesUsed());
		}
	}

	/** MEBN's own plug-in node finds its argument's type without the classic editor (#2877). */
	@Test
	public void anIdentityNodeNeedsNoMediator() throws Exception {
		controller.insertMFrag();
		ObjectEntity ship = controller.createObjectEntity(null);
		IdentityNode node = new IdentityNode();
		controller.addNode(node, 0, 0);
		OrdinaryVariable variable = controller.addOrdinaryVariable();
		variable.setValueType(ship.getType());
		node.addArgument(variable, true);
		assertTrue(node.hasPossibleValue(ship));
	}

	@Test
	public void removingTheCurrentMFragMakesAnotherOneCurrent() {
		MFrag first = controller.insertMFrag();
		MFrag second = controller.insertMFrag();
		MFrag third = controller.insertMFrag();
		controller.removeMFrag(second);
		assertSame("it wasn't the current one", third, model.getCurrentMFrag());
		controller.removeMFrag(third);
		assertSame(first, model.getCurrentMFrag());
		controller.removeMFrag(first);
		assertNull(model.getCurrentMFrag());
	}

	@Test
	public void aNameInUseIsRefusedUnlessItMakesAnAlias() throws Exception {
		controller.insertMFrag();
		ResidentNode first = controller.insertResidentNode(0, 0);
		controller.renameResidentNode(first, "IsLate");
		MFrag other = controller.insertMFrag();
		ResidentNode second = controller.insertResidentNode(0, 0);
		String name = second.getName();
		try {
			controller.renameResidentNode(second, "IsLate");
			fail("the name is in use");
		} catch (DuplicatedNameException expected) {
			assertEquals(name, second.getName());
		}
		try {
			controller.addPossibleValue(second, "exists");
			fail("the knowledge base uses the word");
		} catch (ReservedWordException expected) {
			assertFalse(controller.existsPossibleValue("exists"));
		}
		controller.setPolymorphismEnabled(true);
		controller.renameResidentNode(second, "IsLate");
		assertEquals(other.getName() + ".IsLate", second.getName());
	}

	@Test
	public void variablesGetTheFirstTypeThatIsNotTheRoot() throws Exception {
		controller.insertMFrag();
		assertEquals(TypeContainer.getDefaultType(), controller.insertOrdinaryVariable(0, 0).getValueType());
		ObjectEntity order = controller.createObjectEntity(null);
		assertTrue(controller.renameObjectEntity(order, "Order"));
		assertEquals(order.getType(), controller.addOrdinaryVariable().getValueType());

		ObjectEntity duplicate = controller.createObjectEntity(null);
		assertFalse("it was removed: there is an Order", controller.renameObjectEntity(duplicate, "Order"));
		assertNull(model.getObjectEntityContainer().getObjectEntityByName(duplicate.getName()));
	}

	/** Tries the name for the entity: it is refused, and nothing in the model changes. */
	private static void refused(ModelController commands, ObjectEntity entity, String name) throws Exception {
		MultiEntityBayesianNetwork model = commands.getModel();
		String before = entity.getName();
		Set<String> names = new HashSet<>(model.getNamesUsed());
		String entities = model.getObjectEntityContainer().getListEntity().toString();
		try {
			commands.renameObjectEntity(entity, name);
			fail(name + " belongs to something else");
		} catch (TypeAlreadyExistsException expected) {
			assertEquals(before, entity.getName());
			assertEquals(before + "_label", entity.getType().getName());
			assertEquals(names, model.getNamesUsed());
			assertEquals(entities, model.getObjectEntityContainer().getListEntity().toString());
			assertSame(entity, model.getObjectEntityContainer().getObjectEntityByName(before));
		}
	}

	/** The model held the name twice, and a file saved from it as PR-OWL 2 froze the program (#3596). */
	@Test
	public void anEntityDoesNotGetTheNameOfSomethingElse() throws Exception {
		controller.renameMTheory("Store");
		controller.renameMFrag(controller.insertMFrag(), "Vehicle");
		controller.renameResidentNode(controller.insertResidentNode(10, 20), "IsLate");
		ObjectEntity order = controller.createObjectEntity(null);
		controller.renameObjectEntity(order, "Order");
		controller.createEntityInstance(order, "O1");
		for (String name : new String[] {"Vehicle", "IsLate", "O1", "Store"}) {
			refused(controller, order, name);
		}
		assertTrue(controller.renameObjectEntity(order, "Purchase"));
	}

	@Test
	public void norInAModelFromAFile() throws Exception {
		ModelController opened = new ModelController(UbfIO.getInstance().loadMebn(new File("examples/mebn/StarTrek/StarTrek.ubf")));
		ObjectEntity ship = opened.getModel().getObjectEntityContainer().getObjectEntityByName("Starship");
		for (MFrag mfrag : opened.getModel().getDomainMFragList()) {
			refused(opened, ship, mfrag.getName());
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				refused(opened, ship, node.getName());
			}
		}
	}

	@Test
	public void removingAnOrderedInstanceJoinsItsNeighbours() throws Exception {
		ObjectEntity step = controller.createObjectEntity(null);
		step.setOrdereable(true);
		ObjectEntityInstanceOrdereable previous = null;
		for (String name : new String[] {"T0", "T1", "T2"}) {
			controller.createOrderableEntityInstance(step, name, previous);
			previous = (ObjectEntityInstanceOrdereable) model.getObjectEntityContainer().getEntityInstanceByName(name);
		}
		ObjectEntityInstanceOrdereable middle = previous.getPrev();
		controller.removeOrderableEntityInstance(middle);
		assertEquals("T0", previous.getPrev().getName());
		assertSame(previous, previous.getPrev().getProc());
		assertFalse(model.getNamesUsed().contains("T1"));
	}

	/** Names of entities are compared without small and capital letters, so an entity finds itself (#2879). */
	@Test
	public void anEntityCanChangeTheCaseOfItsOwnNameButNotTakeAnothers() throws Exception {
		ObjectEntity ship = controller.createObjectEntity(null);
		controller.createEntityInstance(ship, "st1");
		controller.createEntityInstance(ship, "ST2");
		ObjectEntityInstance first = model.getObjectEntityContainer().getEntityInstanceByName("st1");
		controller.renameEntityInstance(first, "ST1");
		assertEquals("ST1", first.getName());
		assertFalse(model.getNamesUsed().contains("st1"));
		try {
			controller.renameEntityInstance(first, "st2");
			fail("ST2 has that name");
		} catch (EntityInstanceAlreadyExistsException expected) {
			assertEquals("ST1", first.getName());
		}
	}

	private static NodeNumber number(String type) {
		return new NodeNumber(NumericType.parse(type));
	}

	private void find(ResidentNode node, Entity value) {
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[0], value, model));
	}

	/** The name stayed taken, and nothing in the model had it (#2595). */
	@Test
	public void aStateThatANumberRefusesLeavesNoNameBehind() throws Exception {
		controller.insertMFrag();
		ResidentNode node = controller.insertResidentNode(10, 20);
		controller.makeNumber(node, number("Real[0..100]"));
		Set<String> names = new HashSet<>(model.getNamesUsed());
		try {
			controller.addPossibleValue(node, "high");
			fail("a number has no states");
		} catch (IllegalStateException expected) {
			assertEquals(names, model.getNamesUsed());
			assertFalse(controller.existsPossibleValue("high"));
		}
	}

	/** Its states and findings go away, and nothing else (#2595). */
	@Test
	public void aNodeWithStatesBecomesANumberAndGoesBack() throws Exception {
		controller.insertMFrag();
		ResidentNode node = controller.insertResidentNode(10, 20);
		node.setTableFunction("[ high = 1 ]");
		controller.addPossibleValue(node, "high");
		CategoricalStateEntity high = model.getCategoricalStatesEntityContainer().getCategoricalState("high");
		find(node, high);
		assertEquals(node.getRandomVariableFindingList(), NumberFindings.thatDoNotFit(node, number("Real")));

		controller.makeNumber(node, number("Real[0..100]"));
		assertEquals(number("Real[0..100]"), node.getNumber());
		assertTrue(node.getPossibleValueLinkList().isEmpty());
		assertTrue(node.getRandomVariableFindingList().isEmpty());
		assertFalse("the state no longer names the node", high.isPossibleValueOf(node));
		assertEquals("[ high = 1 ]", node.getTableFunction());

		find(node, NumberEntity.of(30));
		controller.makeNodeWithStates(node);
		assertNull(node.getNumber());
		assertTrue(node.getRandomVariableFindingList().isEmpty());
		controller.addPossibleValue(node, high);
		assertTrue(high.isPossibleValueOf(node));
	}

	/** With new limits, only the findings outside go away (#2595). */
	@Test
	public void aFindingOutsideTheNewLimitsGoesAway() throws Exception {
		controller.insertMFrag();
		ResidentNode node = controller.insertResidentNode(10, 20);
		controller.makeNumber(node, number("Real[0..100]"));
		find(node, NumberEntity.of(30));
		RandomVariableFinding outside = new RandomVariableFinding(node, new ObjectEntityInstance[0], NumberEntity.of(80.5), model);
		node.addRandomVariableFinding(outside);
		assertTrue(NumberFindings.thatDoNotFit(node, number("Real[0..200]")).isEmpty());
		assertEquals("80.5 isn't a whole number", Arrays.asList(outside), NumberFindings.thatDoNotFit(node, number("Int")));
		controller.makeNumber(node, number("Real[0..50]"));
		assertEquals(1, node.getRandomVariableFindingList().size());
		assertEquals("30", node.getRandomVariableFindingList().get(0).getState().getName());
	}
}
