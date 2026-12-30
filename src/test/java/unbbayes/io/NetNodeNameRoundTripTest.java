package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static unbbayes.io.InfluenceDiagramRoundTripTest.assertSameDiagram;
import static unbbayes.io.InfluenceDiagramRoundTripTest.edges;
import static unbbayes.io.InfluenceDiagramRoundTripTest.names;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Node names that are not identifiers in .net files (issue #101).
 * <br/><br/>
 * MEBN situation-specific networks name their nodes after the instantiated random variable, e.g.
 * {@code HasToChangeCommittee(procurement2)} or {@code AreRelated(member3,person3)}. NetIO wrote
 * such names as they are, but could not read them back.
 * <br/><br/>
 * Fixtures (src/test/resources/testCases/net, see README.md there): copies of
 * {@code examples/mebn/CGU/FraudInPublicProcurement-SSBN.net} and {@code .xml}, the same SSBN
 * saved by UnBBayes in both formats.
 */
public class NetNodeNameRoundTripTest {

	static final String SSBN_NET = "/testCases/net/FraudInPublicProcurement-SSBN.net";
	static final String SSBN_XML = "/testCases/net/FraudInPublicProcurement-SSBN.xml";

	static ProbabilisticNetwork loadNet(File file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	static PotentialTable table(ProbabilisticNetwork net, String name) {
		return (PotentialTable) ((IRandomVariable) net.getNode(name)).getProbabilityFunction();
	}

	static ProbabilisticNetwork saveAndLoadNet(ProbabilisticNetwork net) throws Exception {
		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		return loadNet(saved);
	}

	/**
	 * The shipped example opens, with the names, arcs and tables of the same SSBN saved as XMLBIF.
	 */
	@Test
	public void testShippedSsbnExampleOpens() throws Exception {
		ProbabilisticNetwork net = loadNet(resource(SSBN_NET));
		assertEquals(16, net.getNodeCount());
		assertNotNull(net.getNode("HasToChangeCommittee(procurement2)"));
		assertNotNull(net.getNode("AreRelated(member3,person3)"));
		assertTrue(edges(net).contains("AreRelated(member3,person3)->HasToChangeCommittee(procurement2)"));
		assertTrue(edges(net).contains("LiveInSameAddress(member3,person3)->AreRelated(member3,person3)"));

		ProbabilisticNetwork xml = new XMLBIFIO().load(resource(SSBN_XML));
		assertEquals(names(xml.getNodes()), names(net.getNodes()));
		assertEquals(edges(xml), edges(net));
		PotentialTable table = table(net, "HasToChangeCommittee(procurement2)");
		PotentialTable xmlTable = table(xml, "HasToChangeCommittee(procurement2)");
		assertEquals(xmlTable.tableSize(), table.tableSize());
		for (int i = 0; i < table.tableSize(); i++) {
			assertEquals("cell " + i, xmlTable.getValue(i), table.getValue(i), 1e-6f);
		}
	}

	/**
	 * UnBBayes opens the .net file it has just written (XMLBIF -> NET -> NET), and the network is
	 * unchanged.
	 */
	@Test
	public void testSsbnRoundTripFromXmlbif() throws Exception {
		ProbabilisticNetwork xml = new XMLBIFIO().load(resource(SSBN_XML));
		ProbabilisticNetwork once = saveAndLoadNet(xml);
		assertSameDiagram(xml, once);
		ProbabilisticNetwork twice = saveAndLoadNet(once);
		assertSameDiagram(xml, twice);
	}

	/**
	 * The shipped .net example is unchanged by a round trip.
	 */
	@Test
	public void testSsbnRoundTripFromNet() throws Exception {
		ProbabilisticNetwork net = loadNet(resource(SSBN_NET));
		assertSameDiagram(net, saveAndLoadNet(net));
	}

	/**
	 * Names with parentheses in every place a name appears: node, decision and utility
	 * declarations, the node and the parents of a potential, with and without spaces inside the
	 * potential's own parentheses. Every node has a position: a node at (0, 0) is moved when loaded.
	 */
	@Test
	public void testNamesWithParenthesesInEveryPosition() throws Exception {
		String content = String.join("\n", Arrays.asList(
				"net",
				"{",
				"}",
				"node A(x)",
				"{",
				"     label = \"A of x\";",
				"     position = (10 20);",
				"     states = (\"yes\" \"no\");",
				"}",
				"node B(x,y)",
				"{",
				"     position = (30 40);",
				"     states = (\"yes\" \"no\");",
				"}",
				"decision D(x)",
				"{",
				"     position = (50 60);",
				"     states = (\"go\" \"stop\");",
				"}",
				"utility U(x,y)",
				"{",
				"     position = (70 80);",
				"}",
				"node Plain",
				"{",
				"     position = (90 100);",
				"     states = (\"yes\" \"no\");",
				"}",
				"potential (A(x))",
				"{",
				" data = ( 0.3 0.7 );",
				"}",
				"potential ( B(x,y) | A(x) Plain )",
				"{",
				" data = ((( 0.1 0.9 )( 0.2 0.8 ))(( 0.3 0.7 )( 0.4 0.6 )));",
				"}",
				"potential (D(x) | B(x,y))",
				"{",
				"}",
				"potential (U(x,y) | D(x) A(x))",
				"{",
				" data = (( 1 2 ) ( 3 4 ));",
				"}",
				"potential (Plain)",
				"{",
				" data = ( 0.5 0.5 );",
				"}",
				""));
		File file = tempFile(".net");
		Files.write(file.toPath(), content.getBytes(StandardCharsets.US_ASCII));

		ProbabilisticNetwork net = loadNet(file);
		assertEquals(Arrays.asList("A(x)", "B(x,y)", "D(x)", "Plain", "U(x,y)"), names(net.getNodes()));
		assertEquals(Arrays.asList("A(x)->B(x,y)", "A(x)->U(x,y)", "B(x,y)->D(x)", "D(x)->U(x,y)", "Plain->B(x,y)"),
				edges(net));
		assertEquals("A of x", net.getNode("A(x)").getDescription());
		assertEquals(8, table(net, "B(x,y)").tableSize());
		assertEquals(4, table(net, "U(x,y)").tableSize());

		assertSameDiagram(net, saveAndLoadNet(net));
	}

	/**
	 * A node of a question's network is named after its entities, which may have any sign in their names, such as the {@code #} of
	 * {@code ObjectType__a#7}: what is saved opens with the same names (#4424).
	 */
	@Test
	public void testNamesWithOtherSignsOpenAgain() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("signs");
		String[] signs = { "a#7", "#7", "a#", "a?b", "Who?", "a;b", "a|b", "a'b", "a&b", "a/b" };
		ProbabilisticNode last = null;
		for (String sign : signs) {
			ProbabilisticNode node = new ProbabilisticNode();
			node.setName("OT__" + sign);
			node.appendState("yes");
			node.appendState("no");
			node.setPosition(10 + net.getNodeCount() * 100, 20);
			node.getProbabilityFunction().addVariable(node);
			net.addNode(node);
			if (last != null) {
				net.addEdge(new Edge(last, node));
			}
			last = node;
		}
		for (unbbayes.prs.Node node : net.getNodes()) {
			PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, 0.5f);
			}
		}

		assertSameDiagram(net, saveAndLoadNet(net));
	}
}
