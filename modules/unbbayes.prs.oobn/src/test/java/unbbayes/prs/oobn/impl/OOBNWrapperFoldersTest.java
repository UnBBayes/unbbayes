package unbbayes.prs.oobn.impl;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import org.junit.Test;

import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** The wrapper that the compiler gets has the folders of the network it wraps (#54). */
public class OOBNWrapperFoldersTest {

	@Test
	public void theWrapperHasTheFoldersOfTheWrappedNetwork() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("A");
		node.setDescription("A");
		net.addNode(node);
		OOBNClassSingleEntityNetworkWrapper wrapper = OOBNClassSingleEntityNetworkWrapper.newInstance(net);

		assertSame(net.getNodeHierarchy(), wrapper.getNodeHierarchy());
		wrapper.updateNodeHierarchy();
		assertEquals(1, net.getNodeHierarchy().getRoot().getChildCount());

		NodeHierarchy other = new NodeHierarchy();
		wrapper.setNodeHierarchy(other);
		assertSame(other, net.getNodeHierarchy());
	}
}
