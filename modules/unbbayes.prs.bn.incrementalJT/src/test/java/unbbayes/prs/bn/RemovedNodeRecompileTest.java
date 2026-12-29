package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;

import java.io.File;

import org.junit.Test;

import unbbayes.io.NetIO;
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
}
