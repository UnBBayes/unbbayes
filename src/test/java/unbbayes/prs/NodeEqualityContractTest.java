package unbbayes.prs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Pins the equality contract documented on {@link Node} (issue #37): a node is equal only to itself, and its hash code
 * stays when it is renamed.
 */
public class NodeEqualityContractTest {

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		return node;
	}

	@Test
	public void testANodeIsEqualOnlyToItself() {
		Node a = node("A");
		Node b = node("A");
		assertEquals(a, a);
		assertNotEquals(a, b);
		assertTrue(SameName.same(a, b));
	}

	/** Some code takes the first node of a hashed set, so the order is the same whenever the same nodes are made again. */
	@Test
	public void testAHashSetOfNodesIsWalkedInTheSameOrderInEveryRun() {
		List<String> first = walk("R1", "R2", "R3", "R4");
		for (int i = 0; i < 20; i++) {
			assertEquals(first, walk("R1", "R2", "R3", "R4"));
		}
	}

	private static List<String> walk(String... names) {
		Set<Node> nodes = new HashSet<Node>();
		for (String name : names) {
			nodes.add(node(name));
		}
		List<String> walked = new ArrayList<String>();
		for (Node each : nodes) {
			walked.add(each.getName());
		}
		return walked;
	}

	/** A node renamed inside a HashSet is still found there. */
	@Test
	public void testRenamedNodeIsStillFoundByHashSet() {
		Node a = node("A");
		Set<Node> hashed = new HashSet<Node>();
		hashed.add(a);
		int hash = a.hashCode();
		a.setName("Renamed");
		assertEquals(hash, a.hashCode());
		assertTrue(hashed.contains(a));
	}

	/** The network's own name index follows renames (through the name-changed listener). */
	@Test
	public void testNetworkNameIndexFollowsRename() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		Node a = node("A");
		net.addNode(a);
		a.setName("B");
		assertSame(a, net.getNode("B"));
		assertEquals(null, net.getNode("A"));
	}
}
