package unbbayes.io.xmlbif.version5;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests that the XMLBIF 0.5 loader orders {@code Node.getParents()} like the CPT variables
 * (UnBBayes/unbbayes#21).
 * <p>
 * Covers {@link XMLBIFIO#alignParentsWithTable} directly (reorder, and the cases where the
 * list must be left alone) and end to end through {@link XMLBIFIO#loadXML} with example
 * files whose {@code <parents>} element is in table order and in reverse table order.
 */
public class XMLBIFIOParentOrderTest {

	private ProbabilisticNetwork net;
	private ProbabilisticNode a;
	private ProbabilisticNode b;
	private ProbabilisticNode c;
	private ProbabilisticNode child;
	private PotentialTable table;

	/**
	 * Builds a network where {@code child} has parents {@code [A, B, C]} and table variables
	 * {@code [Child, A, B, C]}, both from the edge order.
	 */
	@Before
	public void buildNetwork() throws Exception {
		net = new ProbabilisticNetwork("parentOrder");
		a = node("A");
		b = node("B");
		c = node("C");
		child = node("Child");
		net.addEdge(new Edge(a, child));
		net.addEdge(new Edge(b, child));
		net.addEdge(new Edge(c, child));
		table = child.getProbabilityFunction();
		assertEquals(list("A", "B", "C"), names(child.getParents()));
		assertEquals(list("Child", "A", "B", "C"), tableVariables(table));
	}

	/** Proves the parent list is reordered to follow the table, in place. */
	@Test
	public void alignFollowsTableOrder() {
		// Reverse the table's parents, as loadXML does.
		table.setVariableAt(1, c);
		table.setVariableAt(3, a);
		List<Node> before = child.getParents();
		assertTrue(XMLBIFIO.alignParentsWithTable(child, table));
		assertEquals(list("C", "B", "A"), names(child.getParents()));
		assertSame("list must be changed in place", before, child.getParents());
		assertEquals("table must not change", list("Child", "C", "B", "A"), tableVariables(table));
	}

	/** Proves a table already in parent order leaves the list as it was. */
	@Test
	public void alignKeepsMatchingOrder() {
		assertTrue(XMLBIFIO.alignParentsWithTable(child, table));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves a table whose variables are not the node's parents leaves the list unchanged. */
	@Test
	public void alignRejectsMismatchedTable() {
		// A parent the table does not have: sizes differ.
		ProbabilisticNode d = node("D");
		child.getParents().add(d);
		assertFalse(XMLBIFIO.alignParentsWithTable(child, table));
		assertEquals(list("A", "B", "C", "D"), names(child.getParents()));
		child.getParents().remove(d);

		// Same size, but a variable repeated in place of a parent.
		table.setVariableAt(3, a);
		assertFalse(XMLBIFIO.alignParentsWithTable(child, table));
		assertEquals(list("A", "B", "C"), names(child.getParents()));

		// Same size, but a variable that is not a parent.
		table.setVariableAt(3, d);
		assertFalse(XMLBIFIO.alignParentsWithTable(child, table));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/**
	 * Proves the 0.5 loader orders parents like the CPT when {@code <parents>} is the reverse
	 * of the table order: in {@code WetGrass_XMLBIF5.xml}, node {@code Wet} has
	 * {@code <parents>} {@code [Springler, Rain]} but its table is read as
	 * {@code [Wet, Rain, Springler]}.
	 */
	@Test
	public void loadXmlOrdersParentsLikeTableWhenParentsElementDiffers() throws Exception {
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("WetGrass");
		XMLBIFIO.loadXML(new File("examples/bn/xml-bif/WetGrass_XMLBIF5.xml"), loaded);
		Node wet = loaded.getNode("Wet");
		assertEquals(list("Rain", "Springler"), names(wet.getParents()));
		assertParentsMatchTable(wet);
	}

	/**
	 * Proves the 0.5 loader keeps the {@code <parents>} order when it already matches the
	 * table: node {@code D} of {@code asia_XMLBIF5.xml} stays {@code [E, B]}, the order
	 * reported in #21.
	 */
	@Test
	public void loadXmlKeepsParentsElementOrderWhenItMatchesTable() throws Exception {
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("asia");
		XMLBIFIO.loadXML(new File("examples/bn/xml-bif/asia_XMLBIF5.xml"), loaded);
		Node d = loaded.getNode("D");
		assertEquals(list("E", "B"), names(d.getParents()));
		assertParentsMatchTable(d);
	}

	private static void assertParentsMatchTable(Node node) {
		List<String> vars = tableVariables((PotentialTable) ((IRandomVariable) node).getProbabilityFunction());
		assertEquals(node.getName() + ": parents vs CPT variables", vars.subList(1, vars.size()), names(node.getParents()));
	}

	private ProbabilisticNode node(String name) {
		ProbabilisticNode n = new ProbabilisticNode();
		n.setName(name);
		n.appendState("yes");
		n.appendState("no");
		n.getProbabilityFunction().addVariable(n);
		net.addNode(n);
		return n;
	}

	private static List<String> tableVariables(PotentialTable t) {
		List<String> s = new ArrayList<String>();
		for (int i = 0; i < t.variableCount(); i++) {
			s.add(t.getVariableAt(i).getName());
		}
		return s;
	}

	private static List<String> names(List<? extends INode> nodes) {
		List<String> s = new ArrayList<String>();
		for (INode n : nodes) {
			s.add(n.getName());
		}
		return s;
	}

	private static List<String> list(String... values) {
		List<String> s = new ArrayList<String>();
		for (String v : values) {
			s.add(v);
		}
		return s;
	}
}
