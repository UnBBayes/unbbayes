package unbbayes.prs.id;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * A decision resizes its children's tables when it gains or loses an option (#908), as a chance
 * node does; the desktop's state buttons and the action layer's set_states both rely on it.
 */
public class DecisionNodeStatesTest {

	@Test
	public void addingAndRemovingOptionsResizesChildTables() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("N");
		DecisionNode d = new DecisionNode();
		d.setName("D");
		d.appendState("go");
		d.appendState("stay");
		UtilityNode u = new UtilityNode();
		u.setName("U");
		u.getProbabilityFunction().addVariable(u);
		ProbabilisticNode a = new ProbabilisticNode();
		a.setName("A");
		a.appendState("a1");
		a.appendState("a2");
		a.getProbabilityFunction().addVariable(a);
		ProbabilisticNode c = new ProbabilisticNode();
		c.setName("C");
		c.appendState("c1");
		c.appendState("c2");
		c.getProbabilityFunction().addVariable(c);
		net.addNode(d);
		net.addNode(u);
		net.addNode(a);
		net.addNode(c);
		net.addEdge(new Edge(d, u));
		net.addEdge(new Edge(d, c));
		net.addEdge(new Edge(a, c)); // D is a middle variable of C's table: C, D, A
		PotentialTable ut = (PotentialTable) u.getProbabilityFunction();
		PotentialTable ct = (PotentialTable) c.getProbabilityFunction();
		assertEquals(2, ut.tableSize());
		assertEquals(8, ct.tableSize());

		d.appendState("wait");
		assertEquals(3, ut.tableSize());
		assertEquals(12, ct.tableSize());
		assertEquals(d, ct.getVariableAt(1));
		assertEquals(a, ct.getVariableAt(2));

		d.removeLastState();
		assertEquals(2, ut.tableSize());
		assertEquals(8, ct.tableSize());
		d.removeLastState();
		d.removeLastState(); // never below one option
		assertEquals(1, d.getStatesSize());
		assertEquals(1, ut.tableSize());
	}
}
