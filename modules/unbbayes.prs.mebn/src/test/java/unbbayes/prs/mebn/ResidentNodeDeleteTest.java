package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;

/** Deleting a node takes all its arcs with it (#3425), and nothing of a node that is equal to it (#3513). */
public class ResidentNodeDeleteTest {

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		model = UbfIO.getInstance().loadMebn(new File("../../examples/mebn/StarTrek/StarTrek.ubf"));
	}

	private static InputNode input(MFrag mfrag, String of) {
		return mfrag.getInputNodeList().stream()
				.filter(node -> ((ResidentNode) node.getInputInstanceOf()).getName().equals(of)).findFirst().get();
	}

	/** Checks by identity: nodes with the same name are equal. */
	private static void assertNothingNames(Node gone, MFrag mfrag) {
		for (Edge arc : mfrag.getEdges()) {
			assertFalse(arc.toString(), arc.getOriginNode() == gone || arc.getDestinationNode() == gone);
		}
		for (Node node : mfrag.getNodes()) {
			List<Object> named = new ArrayList<>(node.getParents());
			named.addAll(node.getChildren());
			if (node instanceof InputNode) {
				named.addAll(((InputNode) node).getResidentNodeChildList());
			} else if (node instanceof ResidentNode) {
				named.addAll(((ResidentNode) node).getResidentNodeChildList());
				named.addAll(((ResidentNode) node).getResidentNodeFatherList());
				named.addAll(((ResidentNode) node).getParentInputNodesList());
			}
			assertTrue(node + " names " + gone, named.stream().noneMatch(one -> one == gone));
		}
	}

	@Test
	public void allArcsOfTheNodeGoAndNoOthers() throws Exception {
		MFrag mfrag = model.getMFragByName("Starship_MFrag");
		ResidentNode node = model.getDomainResidentNode("StarshipClass");
		mfrag.addEdge(new Edge(input(mfrag, "DistFromOwn"), node));
		assertFalse("a resident parent", node.getResidentNodeFatherList().isEmpty());
		assertFalse("a child", node.getResidentNodeChildList().isEmpty());
		assertEquals("an input parent", 1, node.getParentInputNodesList().size());
		List<Edge> others = mfrag.getEdges().stream()
				.filter(arc -> arc.getOriginNode() != node && arc.getDestinationNode() != node).collect(Collectors.toList());

		node.delete();
		assertEquals(others, mfrag.getEdges());
		assertNothingNames(node, mfrag);

		// the editors draw an arc into the node that is equal to its end
		ResidentNode again = new ResidentNode("StarshipClass", mfrag);
		mfrag.addResidentNode(again);
		assertTrue(mfrag.getEdges().stream()
				.noneMatch(arc -> arc.getOriginNode().equals(again) || arc.getDestinationNode().equals(again)));
	}

	/** @return a second input node that says the same as the one of DistFromOwn, also a parent of the resident node */
	private static InputNode addEqualInput(MFrag mfrag, ResidentNode child, boolean arcFirst) throws Exception {
		InputNode first = input(mfrag, "DistFromOwn"), second = new InputNode("Second", mfrag);
		mfrag.addInputNode(second);
		if (arcFirst) { // while the second one says nothing yet
			mfrag.addEdge(new Edge(second, child));
		}
		second.setInputInstanceOf((ResidentNode) first.getInputInstanceOf());
		for (int i = 0; i < first.getOrdinaryVariableList().size(); i++) {
			second.getResidentNodePointer().addOrdinaryVariable(first.getOrdinaryVariableList().get(i), i);
		}
		assertNotEquals("a node is equal only to itself (#37)", first, second);
		assertSame(first.getInputInstanceOf(), second.getInputInstanceOf());
		assertEquals(first.getOrdinaryVariableList(), second.getOrdinaryVariableList());
		if (!arcFirst) {
			mfrag.addEdge(new Edge(second, child));
		}
		return second;
	}

	private static boolean has(List<?> list, Object element) {
		return list.stream().anyMatch(one -> one == element);
	}

	/** Deleting one of two input nodes that say the same, or only its arc, leaves the other one as it was (#3513). */
	@Test
	public void theOtherOfTwoTwinInputNodesStays() throws Exception {
		for (int i = 0; i < 8; i++) {
			boolean second = (i & 1) != 0, onlyTheArc = (i & 2) != 0, arcFirst = (i & 4) != 0;
			open();
			MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
			ResidentNode node = model.getDomainResidentNode("DangerToOthers");
			InputNode one = input(mfrag, "DistFromOwn"), two = addEqualInput(mfrag, node, arcFirst);
			InputNode gone = second ? two : one, stays = second ? one : two;
			Edge itsArc = arcOf(mfrag, gone), otherArc = arcOf(mfrag, stays);
			int nodes = mfrag.getNodes().size(), inModel = model.getNodes().size();
			if (onlyTheArc) {
				mfrag.removeEdge(itsArc);
			} else {
				gone.delete();
			}
			String which = "the second: " + second + ", only the arc: " + onlyTheArc + ", twins after the arcs: " + arcFirst;
			assertEquals(which, onlyTheArc, has(mfrag.getInputNodeList(), gone));
			assertEquals(which, onlyTheArc, has(mfrag.getNodes(), gone));
			assertEquals(which, onlyTheArc, has(model.getNodes(), gone));
			assertEquals(which, onlyTheArc ? nodes : nodes - 1, mfrag.getNodes().size());
			assertEquals(which, onlyTheArc ? inModel : inModel - 1, model.getNodes().size());
			assertFalse(which, has(mfrag.getEdges(), itsArc));
			assertFalse(which, has(node.getParents(), gone));
			assertFalse(which, has(node.getParentInputNodesList(), gone));

			assertTrue(which, has(mfrag.getInputNodeList(), stays));
			assertTrue(which, has(mfrag.getNodes(), stays));
			assertTrue(which, has(model.getNodes(), stays));
			assertTrue(which, has(mfrag.getEdges(), otherArc));
			assertTrue(which, has(node.getParents(), stays));
			assertTrue(which, has(node.getParentInputNodesList(), stays));
			assertTrue(which, has(stays.getChildren(), node));
			assertTrue(which, has(stays.getResidentNodeChildList(), node));
		}
	}

	/** A plug-in's node can be a child that the input node has only in the graph. */
	@Test
	public void aChildOfAnotherKindLosesTheInputNodeToo() throws Exception {
		MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
		InputNode input = input(mfrag, "DistFromOwn");
		ContextNode child = new ContextNode("Other", mfrag);
		mfrag.addContextNode(child);
		input.addChild(child);
		child.addParent(input);
		input.delete();
		assertEquals(0, child.getParents().size());
	}

	private static Edge arcOf(MFrag mfrag, InputNode origin) {
		return mfrag.getEdges().stream().filter(arc -> arc.getOriginNode() == origin).findFirst().get();
	}

	/** Two input nodes say the same, and each has its arc. */
	@Test
	public void theArcsOfTwinInputNodesGo() throws Exception {
		MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
		ResidentNode node = model.getDomainResidentNode("DangerToOthers");
		addEqualInput(mfrag, node, false);
		assertEquals(2, node.getParentInputNodesList().size());

		node.delete();
		assertEquals(0, mfrag.getEdges().size());
		assertNothingNames(node, mfrag);
	}

	/** Several nodes at once, in both orders: the model in memory and the file agree. */
	@Test
	public void theNodeAndItsParentInBothOrders() throws Exception {
		for (boolean parentFirst : new boolean[] {false, true}) {
			open();
			MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
			ResidentNode node = model.getDomainResidentNode("DangerToOthers");
			InputNode parent = input(mfrag, "DistFromOwn");
			if (parentFirst) {
				parent.delete();
				node.delete();
			} else {
				node.delete();
				parent.delete();
			}
			assertEquals("the parent first: " + parentFirst, 0, mfrag.getEdges().size());
			assertNothingNames(node, mfrag);
			assertNothingNames(parent, mfrag);
			// a Mac's temporary folder is behind a link
			File file = new File(temporary.newFolder().getCanonicalFile(), "deleted.ubf");
			UbfIO.getInstance().save(file, model);
			MultiEntityBayesianNetwork saved = UbfIO.getInstance().loadMebn(file);
			assertEquals(null, saved.getDomainResidentNode("DangerToOthers"));
			for (MFrag here : model.getDomainMFragList()) {
				assertEquals(here.getName(), here.getEdges().size(), saved.getMFragByName(here.getName()).getEdges().size());
			}
		}
	}
}
