package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;

/**
 * A node without children is removed from a compiled network, and the same {@link IncrementalJunctionTreeAlgorithm} compiles
 * again. It finds the node gone from the tree already and keeps the tree, so the tree has to be right for the next finding:
 * the core's saved copies of the tables kept the removed node (#4464).
 */
public class RemovedNodeRecompileTest {

	/** 8 nodes, yes/no each; the tests run in the module's folder. */
	private static final File ASIA = new File("../../examples/bn/net/asia.net");

	@Test
	public void aFindingAfterTheSecondCompileIsRight() throws Exception {
		for (String removed : new String[] { "X", "D" }) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(ASIA);
			IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
			algorithm.setDynamicJunctionTreeNetSizeThreshold(2); // so that these 8 nodes count as a large network
			algorithm.setNetwork(net);
			algorithm.run();
			net.removeNode(net.getNode(removed));
			algorithm.setNetwork(net);
			algorithm.run();

			ProbabilisticNetwork whole = (ProbabilisticNetwork) new NetIO().load(ASIA);
			JunctionTreeAlgorithm expected = new JunctionTreeAlgorithm(whole);
			expected.run();
			String found = removed.equals("X") ? "D" : "X";
			((ProbabilisticNode) net.getNode(found)).addFinding(0);
			((ProbabilisticNode) whole.getNode(found)).addFinding(0);
			algorithm.propagate();
			expected.propagate();
			for (Node node : net.getNodes()) {
				assertEquals("without " + removed + ", " + node.getName(), ((TreeVariable) whole.getNode(node.getName())).getMarginalAt(0),
						((TreeVariable) node).getMarginalAt(0), 1e-5f);
			}
		}
	}

	/** A, B and C in a row, and E to D: B and C are removed. The next compilation ends the refusal of the tree (#4482). */
	@Test
	public void aCompilationEndsTheRefusal() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("removed parents");
		for (String name : new String[] { "A", "B", "C", "D", "E" }) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName(name);
			node.appendState("yes");
			node.appendState("no");
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
		}
		for (String arc : new String[] { "AB", "BC", "ED" }) {
			net.addEdge(new Edge(net.getNode(arc.substring(0, 1)), net.getNode(arc.substring(1))));
		}
		for (Node node : net.getNodes()) {
			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, i % 4 == 0 || i % 4 == 3 ? .8f : .2f);
			}
		}
		IncrementalJunctionTreeAlgorithm algorithm = new IncrementalJunctionTreeAlgorithm();
		algorithm.setDynamicJunctionTreeNetSizeThreshold(0);
		algorithm.setNetwork(net);
		algorithm.run();
		net.removeNode(net.getNode("B"));
		net.removeNode(net.getNode("C"));
		algorithm.run();
		algorithm.propagate();
		algorithm.run();
		algorithm.propagate();
		((ProbabilisticNode) net.getNode("E")).addFinding(0);
		algorithm.propagate();
		assertEquals(.8f, ((TreeVariable) net.getNode("D")).getMarginalAt(0), 1e-5f);
	}
}
