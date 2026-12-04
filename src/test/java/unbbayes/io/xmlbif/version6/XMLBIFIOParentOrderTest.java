package unbbayes.io.xmlbif.version6;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.io.xmlbif.version6.xmlclasses.ObjectFactory;
import unbbayes.io.xmlbif.version6.xmlclasses.XMLBIFType.NetworkType.ConditionalDistributionSetType.ConditionalDistributionType.ParentsType.ParentType;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests that the XMLBIF 0.6 loader orders {@code Node.getParents()} by the {@code <parents>}
 * element, not by the {@code <edge>} elements (UnBBayes/unbbayes#21).
 * <p>
 * Covers {@link XMLBIFIO#reorderParents} directly (reorder, and every case where the list must
 * be left alone) and end to end through {@link XMLBIFIO#loadXML} and
 * {@link unbbayes.io.XMLBIFIO} with example files whose edge order differs from their
 * parent order.
 */
public class XMLBIFIOParentOrderTest {

	/** Holds files saved by the round-trip test; deleted after each test. */
	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private ObjectFactory factory;
	private ProbabilisticNetwork net;
	private ProbabilisticNode a;
	private ProbabilisticNode b;
	private ProbabilisticNode c;
	private ProbabilisticNode child;

	/**
	 * Builds a network where {@code child} has parents {@code [A, B, C]}, added in that edge
	 * order.
	 */
	@Before
	public void buildNetwork() throws Exception {
		factory = new ObjectFactory();
		net = new ProbabilisticNetwork("parentOrder");
		a = node("A");
		b = node("B");
		c = node("C");
		child = node("Child");
		net.addEdge(new Edge(a, child));
		net.addEdge(new Edge(b, child));
		net.addEdge(new Edge(c, child));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves the parent list is reordered to follow the declared indexes. */
	@Test
	public void reorderParentsFollowsDeclaredIndexes() throws Exception {
		List<Node> before = child.getParents();
		// Given out of index order on purpose: the index attribute decides, not list position.
		assertTrue(XMLBIFIO.reorderParents(child, parents("0=C", "2=B", "1=A"), net));
		assertEquals(list("C", "A", "B"), names(child.getParents()));
		assertSame("list must be changed in place", before, child.getParents());
	}

	/** Proves a {@code <parents>} element already in edge order leaves the list as it was. */
	@Test
	public void reorderParentsKeepsMatchingOrder() throws Exception {
		assertTrue(XMLBIFIO.reorderParents(child, parents("0=A", "1=B", "2=C"), net));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves a {@code <parents>} element with a parent missing leaves the edge order. */
	@Test
	public void reorderParentsRejectsTooFewParents() throws Exception {
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "1=B"), net));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves a {@code <parents>} element naming a node that is not a parent leaves the edge order. */
	@Test
	public void reorderParentsRejectsUnknownParent() throws Exception {
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "1=Child", "2=A"), net));
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "1=NoSuchNode", "2=A"), net));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves a {@code <parents>} element naming the same parent twice leaves the edge order. */
	@Test
	public void reorderParentsRejectsRepeatedParent() throws Exception {
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "1=C", "2=A"), net));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/** Proves repeated or out-of-range indexes leave the edge order. */
	@Test
	public void reorderParentsRejectsBadIndexes() throws Exception {
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "0=B", "1=A"), net));
		assertFalse(XMLBIFIO.reorderParents(child, parents("0=C", "1=B", "3=A"), net));
		assertFalse(XMLBIFIO.reorderParents(child, parents("-1=C", "1=B", "2=A"), net));
		assertEquals(list("A", "B", "C"), names(child.getParents()));
	}

	/**
	 * Proves the 0.6 loader follows {@code <parents>}: in {@code WetGrass_XMLBIF6.xml}, node
	 * {@code Wet} has edges from {@code Sprinkler} then {@code Rain}, but
	 * {@code <parents>} lists {@code Rain} (index 0) then {@code Sprinkler} (index 1).
	 */
	@Test
	public void loadXmlOrdersParentsByParentsElement() throws Exception {
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("WetGrass");
		XMLBIFIO.loadXML(new File("examples/bn/xml-bif/WetGrass_XMLBIF6.xml"), loaded);
		Node wet = loaded.getNode("Wet");
		assertEquals(list("Rain", "Sprinkler"), names(wet.getParents()));
		assertParentsMatchTable(wet);
	}

	/**
	 * The reproduction from issue #21: {@code asia_XMLBIF5.xml} (0.5) loaded, saved (0.6) and
	 * reloaded keeps node {@code D}'s parents as {@code [E, B]}, in CPT variable order.
	 */
	@Test
	public void roundTripKeepsParentOrderFromXmlbif5() throws Exception {
		unbbayes.io.XMLBIFIO io = new unbbayes.io.XMLBIFIO();
		ProbabilisticNetwork original = (ProbabilisticNetwork) io.load(new File("examples/bn/xml-bif/asia_XMLBIF5.xml"));
		File copy = tmp.newFile("asia.xml");
		io.save(copy, original);
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) io.load(copy);
		assertEquals(list("E", "B"), names(original.getNode("D").getParents()));
		assertEquals(list("E", "B"), names(reloaded.getNode("D").getParents()));
		assertParentsMatchTable(reloaded.getNode("D"));
	}

	/**
	 * Asserts that {@code getParents().get(i)} is the CPT variable {@code i + 1} (variable 0 is
	 * the node itself), the invariant #21 broke.
	 */
	private static void assertParentsMatchTable(Node node) {
		PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
		List<String> tableParents = new ArrayList<String>();
		for (int i = 1; i < table.variableCount(); i++) {
			tableParents.add(table.getVariableAt(i).getName());
		}
		assertEquals(node.getName() + ": parents vs CPT variables", tableParents, names(node.getParents()));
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

	/**
	 * @param specs {@code "index=name"} pairs, in the order the elements appear in the file
	 * @return {@code <parent>} elements as the JAXB unmarshaller would build them
	 */
	private List<ParentType> parents(String... specs) throws Exception {
		List<ParentType> result = new ArrayList<ParentType>();
		for (String spec : specs) {
			String[] parts = spec.split("=", 2);
			ParentType p = factory.createXMLBIFTypeNetworkTypeConditionalDistributionSetTypeConditionalDistributionTypeParentsTypeParentType();
			p.setIndex(Integer.parseInt(parts[0]));
			p.setName(parts[1]);
			result.add(p);
		}
		return result;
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
