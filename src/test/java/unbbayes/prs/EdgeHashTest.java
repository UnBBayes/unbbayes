package unbbayes.prs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.HashSet;
import java.util.Set;

import org.junit.Test;

import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/** #37: the hash of an {@link Edge} fits its {@code equals}. */
public class EdgeHashTest {

	private static ProbabilisticNode node(String name) {
		ProbabilisticNode ret = new ProbabilisticNode();
		ret.setName(name);
		ret.appendState("yes");
		ret.appendState("no");
		return ret;
	}

	@Test
	public void equalEdgesHaveTheSameHash() {
		ProbabilisticNode a = node("A");
		ProbabilisticNode b = node("B");
		assertEquals(new Edge(a, b), new Edge(a, b));
		assertEquals(new Edge(a, b).hashCode(), new Edge(a, b).hashCode());
		Edge one = new Edge(a, b);
		Edge other = new Edge(b, a);
		one.setDirection(false);
		other.setDirection(false);
		assertEquals(one, other);
		assertEquals(one.hashCode(), other.hashCode());
	}

	@Test
	public void anEdgeIsStillInItsSetAfterItChangesDirection() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		ProbabilisticNode a = node("A");
		ProbabilisticNode b = node("B");
		net.addNode(a);
		net.addNode(b);
		Edge edge = new Edge(a, b);
		net.addEdge(edge);
		Set<Edge> set = new HashSet<Edge>();
		set.add(edge);
		edge.changeDirection();
		assertEquals(b, edge.getOriginNode());
		assertTrue(set.contains(edge));
	}
}
