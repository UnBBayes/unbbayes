package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.TypeContainer;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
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
}
