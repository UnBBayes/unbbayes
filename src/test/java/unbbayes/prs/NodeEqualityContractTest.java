package unbbayes.prs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Pins the equality contract documented on {@link Node} (issue #37): equality and hash
 * code follow the mutable name. If a later stage gives nodes a stable identity, these
 * expectations are the ones to revisit on purpose.
 */
public class NodeEqualityContractTest {

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		return node;
	}

	@Test
	public void testEqualityFollowsTheName() {
		Node a = node("A");
		Node b = node("A");
		assertEquals(a, b);
		assertEquals(a.hashCode(), b.hashCode());
		b.setName("B");
		assertNotEquals(a, b);
		assertEquals("B".hashCode(), b.hashCode());
	}

	/** The documented pitfall: a node renamed inside a HashSet is no longer found there. */
	@Test
	public void testRenamedNodeIsLostByHashSetButNotByIdentitySet() {
		Node a = node("A");
		Set<Node> hashed = new HashSet<Node>();
		Set<Node> identity = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		hashed.add(a);
		identity.add(a);
		a.setName("Renamed");
		assertFalse("HashSet looks in the bucket of the new name", hashed.contains(a));
		assertTrue(identity.contains(a));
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
