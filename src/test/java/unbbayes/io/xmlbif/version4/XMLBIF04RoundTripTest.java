package unbbayes.io.xmlbif.version4;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;

/**
 * Round-trip tests of the XMLBIF 0.4 writer and reader ({@link XMLBIFIO}), issue #71.
 * <br/><br/>
 * The network (src/test/resources/testCases/hierarchy/asia-folders.net) has nested folders, nodes
 * with two parents and positions. It is saved as XMLBIF 0.4 and loaded back, both with the 0.4
 * reader and with {@link unbbayes.io.XMLBIFIO}, which falls back to 0.4 when the file is not
 * 0.6 or 0.5.
 */
public class XMLBIF04RoundTripTest {

	/** Hierarchy of asia-folders.net after loading, root included. */
	static final String ASIA_FOLDERS_LOADED = "Information Variable(Symptoms(Positive X-ray?,Dyspnoea?),"
			+ "Causes(Habits(Smoker?),Visit to Asia?),Empty folder,"
			+ "Has bronchitis,Has lung cancer,Has tuberculosis,Tuberculosis or cancer)";

	static File resource(String name) throws Exception {
		return new File(XMLBIF04RoundTripTest.class.getResource(name).toURI());
	}

	static File saveAs04(SingleEntityNetwork net) throws Exception {
		File file = File.createTempFile("XMLBIF04RoundTripTest", ".xml");
		file.deleteOnExit();
		FileWriter writer = new FileWriter(file, StandardCharsets.US_ASCII);
		try {
			XMLBIFIO.saveXML(writer, net);
		} finally {
			writer.close();
		}
		return file;
	}

	static List<String> names(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** Checks that two networks have the same nodes, states, positions, parents and CPTs. */
	static void assertSameNetwork(SingleEntityNetwork expected, SingleEntityNetwork actual) {
		assertEquals(expected.getNodeCount(), actual.getNodeCount());
		assertEquals(expected.getEdges().size(), actual.getEdges().size());
		for (Node node : expected.getNodes()) {
			Node other = actual.getNode(node.getName());
			assertNotNull(node.getName(), other);
			assertEquals(node.getName(), node.getDescription(), other.getDescription());
			assertEquals(node.getName(), node.getStatesSize(), other.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				assertEquals(node.getName(), node.getStateAt(i), other.getStateAt(i));
			}
			assertEquals(node.getName(), (int) node.getPosition().getX(), (int) other.getPosition().getX());
			assertEquals(node.getName(), (int) node.getPosition().getY(), (int) other.getPosition().getY());
			assertEquals(node.getName(), names(node.getParents()).size(), other.getParents().size());
			assertTrue(node.getName(), names(other.getParents()).containsAll(names(node.getParents())));

			PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
			PotentialTable otherTable = ((ProbabilisticNode) other).getProbabilityFunction();
			// same variables in the same order (child first, then the parents)
			assertEquals(node.getName(), table.variableCount(), otherTable.variableCount());
			for (int i = 0; i < table.variableCount(); i++) {
				assertEquals(node.getName(), table.getVariableAt(i).getName(), otherTable.getVariableAt(i).getName());
			}
			assertEquals(node.getName(), table.tableSize(), otherTable.tableSize());
			for (int i = 0; i < table.tableSize(); i++) {
				assertEquals(node.getName() + "[" + i + "]", table.getValue(i), otherTable.getValue(i), 1e-6f);
			}
		}
	}

	/**
	 * A network saved as XMLBIF 0.4 loads back with the same structure, CPTs (parent order
	 * included), positions and hierarchy. This failed before #71: the writer used a JAXB package
	 * that no longer exists.
	 */
	@Test
	public void testRoundTrip() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(resource("/testCases/hierarchy/asia-folders.net"));
		assertEquals(ASIA_FOLDERS_LOADED, net.getNodeHierarchy().toString());

		File xml = saveAs04(net);
		String content = new String(Files.readAllBytes(xml.toPath()), StandardCharsets.US_ASCII);
		assertTrue(content, content.contains("<mstns:BIF"));

		ProbabilisticNetwork reloaded = new ProbabilisticNetwork("reloaded");
		XMLBIFIO.loadXML(xml, reloaded);
		assertEquals(net.getName(), reloaded.getName());
		assertSameNetwork(net, reloaded);
		assertEquals(ASIA_FOLDERS_LOADED, reloaded.getNodeHierarchy().toString());

		// D has two parents, and the order of its CPT, (D, E, B) after loading the .net file,
		// differs from the order of its edges (B then E): the CPT order is the one kept
		PotentialTable dyspnoea = ((ProbabilisticNode) net.getNode("D")).getProbabilityFunction();
		assertEquals("E", dyspnoea.getVariableAt(1).getName());
		assertEquals("B", dyspnoea.getVariableAt(2).getName());
		assertEquals("B", net.getNode("D").getParents().get(0).getName());
		PotentialTable reloadedDyspnoea = ((ProbabilisticNode) reloaded.getNode("D")).getProbabilityFunction();
		assertEquals("E", reloadedDyspnoea.getVariableAt(1).getName());
		assertEquals("B", reloadedDyspnoea.getVariableAt(2).getName());

		// saving the reloaded network gives the same file, except for the order of the arcs of
		// STRUCTURE: the reader ignores that element and adds the edges in the order of each CONDSET
		File again = saveAs04(reloaded);
		String contentAgain = new String(Files.readAllBytes(again.toPath()), StandardCharsets.US_ASCII);
		assertEquals(withoutArcs(content), withoutArcs(contentAgain));
		assertEquals(arcs(content), arcs(contentAgain));
		assertEquals(8, arcs(content).size());
	}

	private static final Pattern ARC = Pattern.compile("<mstns:ARC [^>]*/>");

	/** @return the ARC elements of a 0.4 file, sorted */
	static List<String> arcs(String content) {
		List<String> arcs = new ArrayList<String>();
		Matcher matcher = ARC.matcher(content);
		while (matcher.find()) {
			arcs.add(matcher.group());
		}
		Collections.sort(arcs);
		return arcs;
	}

	/** @return a 0.4 file without its ARC elements */
	static String withoutArcs(String content) {
		return ARC.matcher(content).replaceAll("");
	}

	/**
	 * The generic {@link unbbayes.io.XMLBIFIO} reads a 0.4 file (it falls back to 0.4 after 0.6
	 * and 0.5).
	 */
	@Test
	public void testGenericReaderFallsBackTo04() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(resource("/testCases/hierarchy/asia-folders.net"));
		File xml = saveAs04(net);
		ProbabilisticNetwork reloaded = new unbbayes.io.XMLBIFIO().load(xml);
		assertSameNetwork(net, reloaded);
		assertEquals(ASIA_FOLDERS_LOADED, reloaded.getNodeHierarchy().toString());
	}

	/**
	 * A network without a hierarchy (built in code, or loaded without one) is written and read.
	 */
	@Test
	public void testRoundTripWithoutHierarchy() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(resource("/testCases/asia.net"));
		net.getNodeHierarchy().getRoot().removeAllChildren();
		File xml = saveAs04(net);
		ProbabilisticNetwork reloaded = new ProbabilisticNetwork("reloaded");
		XMLBIFIO.loadXML(xml, reloaded);
		assertSameNetwork(net, reloaded);
		assertTrue(reloaded.getNodeHierarchy().toString(), reloaded.getNodeHierarchy().isEmpty());
	}
}
