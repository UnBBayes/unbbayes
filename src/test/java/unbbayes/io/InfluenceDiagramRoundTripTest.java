package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.ArrayMap;

/**
 * Round-trip tests of influence diagrams (decision nodes, utility nodes and their tables,
 * information arcs) and explanation nodes in .net and XMLBIF 0.6, 0.5 and 0.4 (issue #76).
 * <br/><br/>
 * The fixture, src/test/resources/testCases/id/oil-wildcatter.net, is the oil wildcatter
 * problem (Jensen, "Bayesian Networks and Decision Graphs"):
 * <ul>
 * <li>Oil (chance, 3 states), which is also an explanation node with a description and one
 * phrase of each evidence type;</li>
 * <li>Test (decision), Seismic (chance, parents Oil and Test), Drill (decision with the
 * information arcs Seismic and Test);</li>
 * <li>Cost (utility of Test) and Payoff (utility of Drill and Oil, a 2 x 3 table).</li>
 * </ul>
 * Its expected utilities are known: 22.5 for testing, 20 for not testing.
 */
public class InfluenceDiagramRoundTripTest {

	static final String FIXTURE = "/testCases/id/oil-wildcatter.net";

	static File resource(String name) throws Exception {
		return new File(InfluenceDiagramRoundTripTest.class.getResource(name).toURI());
	}

	static File tempFile(String suffix) throws Exception {
		File file = File.createTempFile("InfluenceDiagramRoundTripTest", suffix);
		file.deleteOnExit();
		return file;
	}

	static ProbabilisticNetwork loadFixture() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(resource(FIXTURE));
	}

	static List<String> names(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		Collections.sort(names);
		return names;
	}

	static List<String> edges(SingleEntityNetwork net) {
		List<String> edges = new ArrayList<String>();
		for (Edge edge : net.getEdges()) {
			edges.add(edge.getOriginNode().getName() + "->" + edge.getDestinationNode().getName());
		}
		Collections.sort(edges);
		return edges;
	}

	/** @return the explanation phrases of a node as "node/type/phrase", in the order of the map */
	static List<String> phrases(Node node) {
		List<String> phrases = new ArrayList<String>();
		ArrayMap<String, ExplanationPhrase> map = node.getPhrasesMap();
		for (Object key : map.getKeys()) {
			ExplanationPhrase phrase = map.get(key);
			phrases.add(phrase.getNode() + "/" + phrase.getEvidenceType() + "/" + phrase.getPhrase());
		}
		return phrases;
	}

	/**
	 * Checks that two networks have the same nodes (kind, description, states, position), arcs,
	 * tables (variable order included) and explanations, the explanation phrases in the same order.
	 */
	static void assertSameDiagram(SingleEntityNetwork expected, SingleEntityNetwork actual) {
		assertSameDiagram(expected, actual, true);
	}

	/**
	 * Checks that two networks have the same nodes (kind, description, states, position), arcs,
	 * tables (variable order included) and explanations.
	 *
	 * @param samePhraseOrder whether the explanation phrases must be in the same order
	 */
	static void assertSameDiagram(SingleEntityNetwork expected, SingleEntityNetwork actual, boolean samePhraseOrder) {
		assertEquals(names(expected.getNodes()), names(actual.getNodes()));
		assertEquals(edges(expected), edges(actual));
		for (Node node : expected.getNodes()) {
			String name = node.getName();
			Node other = actual.getNode(name);
			assertNotNull(name, other);
			assertEquals(name, node.getClass(), other.getClass());
			assertEquals(name, node.getType(), other.getType());
			assertEquals(name, node.getDescription(), other.getDescription());
			assertEquals(name, node.getStatesSize(), other.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				assertEquals(name, node.getStateAt(i), other.getStateAt(i));
			}
			assertEquals(name, (int) node.getPosition().getX(), (int) other.getPosition().getX());
			assertEquals(name, (int) node.getPosition().getY(), (int) other.getPosition().getY());
			assertEquals(name, names(node.getParents()), names(other.getParents()));

			assertEquals(name, node.getInformationType(), other.getInformationType());
			if (node.getInformationType() == Node.EXPLANATION_TYPE) {
				assertEquals(name, node.getExplanationDescription(), other.getExplanationDescription());
				List<String> phrases = phrases(node);
				List<String> otherPhrases = phrases(other);
				if (!samePhraseOrder) {
					Collections.sort(phrases);
					Collections.sort(otherPhrases);
				}
				assertEquals(name, phrases, otherPhrases);
			}

			if (node instanceof IRandomVariable) {
				PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
				PotentialTable otherTable = (PotentialTable) ((IRandomVariable) other).getProbabilityFunction();
				assertEquals(name, table.variableCount(), otherTable.variableCount());
				for (int i = 0; i < table.variableCount(); i++) {
					assertEquals(name, table.getVariableAt(i).getName(), otherTable.getVariableAt(i).getName());
				}
				assertEquals(name, table.tableSize(), otherTable.tableSize());
				for (int i = 0; i < table.tableSize(); i++) {
					assertEquals(name + "[" + i + "]", table.getValue(i), otherTable.getValue(i), 1e-6f);
				}
			}
		}
	}

	/**
	 * Compiles the diagram and returns the expected utilities of the decision Test (yes, no) and
	 * the marginal of Oil.
	 */
	static float[] compileAndPropagate(ProbabilisticNetwork net) throws Exception {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		algorithm.run();
		TreeVariable test = (TreeVariable) net.getNode("Test");
		TreeVariable oil = (TreeVariable) net.getNode("Oil");
		return new float[] { test.getMarginalAt(0), test.getMarginalAt(1),
				oil.getMarginalAt(0), oil.getMarginalAt(1), oil.getMarginalAt(2) };
	}

	static void assertCompilesWithKnownUtilities(ProbabilisticNetwork net) throws Exception {
		float[] values = compileAndPropagate(net);
		assertEquals("EU(Test = yes)", 22.5f, values[0], 1e-3f);
		assertEquals("EU(Test = no)", 20f, values[1], 1e-3f);
		assertEquals(0.5f, values[2], 1e-5f);
		assertEquals(0.3f, values[3], 1e-5f);
		assertEquals(0.2f, values[4], 1e-5f);
	}

	/** The fixture is read as expected, and its expected utilities are the textbook ones. */
	@Test
	public void testFixture() throws Exception {
		ProbabilisticNetwork net = loadFixture();
		assertEquals(6, net.getNodeCount());
		assertTrue(net.getNode("Test") instanceof DecisionNode);
		assertTrue(net.getNode("Drill") instanceof DecisionNode);
		assertTrue(net.getNode("Cost") instanceof UtilityNode);
		assertTrue(net.getNode("Payoff") instanceof UtilityNode);
		assertEquals("[Seismic, Test]", names(net.getNode("Drill").getParents()).toString());
		assertEquals("[Drill, Oil]", names(net.getNode("Payoff").getParents()).toString());
		assertEquals(6, ((UtilityNode) net.getNode("Payoff")).getProbabilityFunction().tableSize());
		assertEquals(Node.EXPLANATION_TYPE, net.getNode("Oil").getInformationType());
		assertEquals("[Seismic/0/A closed structure triggers the oil hypothesis, Test/1/The test is necessary, "
				+ "Drill/2/Drilling complements the evidence, Cost/3/The cost excludes it, Payoff/4/]",
				phrases(net.getNode("Oil")).toString());
		assertCompilesWithKnownUtilities(net);
	}

	/** .net: the diagram and the explanation are saved and loaded back unchanged. */
	@Test
	public void testNetRoundTrip() throws Exception {
		ProbabilisticNetwork net = loadFixture();
		ProbabilisticNetwork reloaded = roundTrip(net, "net");
		assertSameDiagram(net, reloaded);
		assertCompilesWithKnownUtilities(reloaded);
	}

	/**
	 * XMLBIF 0.6 (what {@link XMLBIFIO} saves). Before #76 the reader loaded a "complementary"
	 * explanation phrase as "N/A" (the same in 0.5).
	 */
	@Test
	public void testXmlbif06RoundTrip() throws Exception {
		ProbabilisticNetwork net = loadFixture();
		File xml = tempFile(".xml");
		new XMLBIFIO().save(xml, net);
		ProbabilisticNetwork reloaded = new ProbabilisticNetwork("reloaded");
		unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(xml, reloaded);
		assertSameDiagram(net, reloaded);
		assertCompilesWithKnownUtilities(reloaded);
		// the generic reader gives the same network
		assertSameDiagram(net, new XMLBIFIO().load(xml));
	}

	/** XMLBIF 0.5. */
	@Test
	public void testXmlbif05RoundTrip() throws Exception {
		ProbabilisticNetwork net = loadFixture();
		ProbabilisticNetwork reloaded = roundTrip(net, "0.5");
		assertSameDiagram(net, reloaded);
		assertCompilesWithKnownUtilities(reloaded);
	}

	/**
	 * XMLBIF 0.4. Format limitation: the 0.4 schema has one element per evidence type
	 * (TRIGGER, ESSENCIAL, COMPLEMENTARY, EXCLUDENT, NA), so the explanation phrases come back
	 * grouped by type, not in the order they were added. The phrases are a map keyed by node, so
	 * only the order in which they are listed changes. The 0.4 reader also adds the chance nodes
	 * first, then the utility nodes, then the decision nodes, so the order of the nodes changes.
	 */
	@Test
	public void testXmlbif04RoundTrip() throws Exception {
		ProbabilisticNetwork net = loadFixture();
		ProbabilisticNetwork reloaded = roundTrip(net, "0.4");
		assertSameDiagram(net, reloaded, false);
		assertCompilesWithKnownUtilities(reloaded);
	}

	/** @return the network saved in the given format ("net", "0.6", "0.5" or "0.4") and loaded back */
	static ProbabilisticNetwork roundTrip(ProbabilisticNetwork net, String format) throws Exception {
		if ("net".equals(format)) {
			File saved = tempFile(".net");
			new NetIO().save(saved, net);
			return (ProbabilisticNetwork) new NetIO().load(saved);
		}
		File xml = tempFile(".xml");
		FileWriter writer = new FileWriter(xml, StandardCharsets.US_ASCII);
		ProbabilisticNetwork reloaded = new ProbabilisticNetwork("reloaded");
		try {
			if ("0.6".equals(format)) {
				unbbayes.io.xmlbif.version6.XMLBIFIO.saveXML(writer, net);
			} else if ("0.5".equals(format)) {
				unbbayes.io.xmlbif.version5.XMLBIFIO.saveXML(writer, net);
			} else {
				unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(writer, net);
			}
		} finally {
			writer.close();
		}
		if ("0.6".equals(format)) {
			unbbayes.io.xmlbif.version6.XMLBIFIO.loadXML(xml, reloaded);
		} else if ("0.5".equals(format)) {
			unbbayes.io.xmlbif.version5.XMLBIFIO.loadXML(xml, reloaded);
		} else {
			unbbayes.io.xmlbif.version4.XMLBIFIO.loadXML(xml, reloaded);
		}
		return reloaded;
	}

	/** @return the marginals (expected utilities for decisions) of all decision and chance nodes after compiling */
	static List<String> propagate(ProbabilisticNetwork net) throws Exception {
		new JunctionTreeAlgorithm(net).run();
		List<String> values = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				StringBuilder sb = new StringBuilder(node.getName()).append('=');
				for (int i = 0; i < node.getStatesSize(); i++) {
					sb.append(String.format(java.util.Locale.ROOT, "%.4f ", ((TreeVariable) node).getMarginalAt(i)));
				}
				values.add(sb.toString());
			}
		}
		Collections.sort(values);
		return values;
	}

	/**
	 * src/test/resources/RegularID.net (4 decisions in sequence, each with information arcs, one
	 * utility node) gives the same diagram and the same expected utilities after a round trip in
	 * each format.
	 */
	@Test
	public void testRegularIdInAllFormats() throws Exception {
		File file = resource("/RegularID.net");
		List<String> expectedValues = propagate((ProbabilisticNetwork) new NetIO().load(file));
		assertEquals(7, expectedValues.size());
		for (String format : new String[] { "net", "0.6", "0.5", "0.4" }) {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(file);
			ProbabilisticNetwork reloaded = roundTrip(net, format);
			assertSameDiagram(net, reloaded);
			assertEquals(format, expectedValues, propagate(reloaded));
		}
	}
}
