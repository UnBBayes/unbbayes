package unbbayes.prs.mebn;

import static org.junit.Assert.assertEquals;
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

/** Deleting a resident node takes all its arcs with it: before, those from input nodes stayed in the MFrag (#3425). */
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

	/** Two input nodes that say the same are equal, and each has its arc. */
	@Test
	public void theArcsOfEqualInputNodesGo() throws Exception {
		MFrag mfrag = model.getMFragByName("DangerToOthers_MFrag");
		ResidentNode node = model.getDomainResidentNode("DangerToOthers");
		InputNode first = input(mfrag, "DistFromOwn"), second = new InputNode("Second", mfrag);
		mfrag.addInputNode(second);
		second.setInputInstanceOf((ResidentNode) first.getInputInstanceOf());
		for (int i = 0; i < first.getOrdinaryVariableList().size(); i++) {
			second.getResidentNodePointer().addOrdinaryVariable(first.getOrdinaryVariableList().get(i), i);
		}
		assertEquals(first, second);
		mfrag.addEdge(new Edge(second, node));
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
