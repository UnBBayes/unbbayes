package unbbayes.prs.bn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;

/**
 * {@link SingleEntityNetwork#isConnected()}, which the junction tree algorithm calls after every propagation. Its
 * depth-first search keeps the visited nodes in a set (#2692): with a list, every check was quadratic in the number of
 * nodes, and an EM fit of a network with 729 tables spent a quarter of its time there.
 */
public class SingleEntityNetworkConnectivityTest {

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("y");
		node.appendState("n");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void edge(ProbabilisticNetwork net, Node from, Node to) throws Exception {
		net.addEdge(new Edge(from, to));
	}

	@Test
	public void aNetworkWithOnePathBetweenEveryTwoNodesIsConnected() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("connected");
		ProbabilisticNode a = node(net, "A"), b = node(net, "B"), c = node(net, "C"), d = node(net, "D");
		edge(net, a, b);
		edge(net, c, b);      // a v-structure: A and C are connected through their child B
		edge(net, b, d);
		assertTrue(net.isConnected());
	}

	@Test
	public void twoComponentsAreNotConnected() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("two parts");
		ProbabilisticNode a = node(net, "A"), b = node(net, "B"), c = node(net, "C"), d = node(net, "D");
		edge(net, a, b);
		edge(net, c, d);
		assertFalse(net.isConnected());
	}

	@Test
	public void aSingleNodeIsConnected() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("one");
		node(net, "A");
		assertTrue(net.isConnected());
	}

	@Test
	public void theCheckLeavesNoAdjacencyListsBehind() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("clean");
		ProbabilisticNode a = node(net, "A"), b = node(net, "B");
		edge(net, a, b);
		assertTrue(net.isConnected());
		assertEquals(0, a.getAdjacents().size());
		assertEquals(0, b.getAdjacents().size());
	}

	@Test
	public void aLargeStarIsConnectedAndOneLooseNodeIsNot() throws Exception {
		// 2,000 children of one hub: every one of them is visited and looked up once per check
		ProbabilisticNetwork net = new ProbabilisticNetwork("star");
		ProbabilisticNode hub = node(net, "hub");
		for (int i = 0; i < 2000; i++) {
			edge(net, hub, node(net, "leaf" + i));
		}
		assertTrue(net.isConnected());
		node(net, "loose");
		assertFalse(net.isConnected());
	}
}
