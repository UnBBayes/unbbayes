package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.assertCompilesWithKnownUtilities;
import static unbbayes.io.InfluenceDiagramRoundTripTest.assertSameDiagram;
import static unbbayes.io.InfluenceDiagramRoundTripTest.names;
import static unbbayes.io.InfluenceDiagramRoundTripTest.propagate;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Ignore;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * Round-trip tests of the Netica .dne format (issue #83), in the style of
 * {@link InfluenceDiagramRoundTripTest} (whose helpers are reused).
 * <br/><br/>
 * Fixtures (see src/test/resources/testCases/dne/README.md):
 * <ul>
 * <li>testCases/asia.net, the chest clinic network, saved as .dne and loaded back;</li>
 * <li>testCases/dne/Threat_Assessment.dne, written by Netica 3.25 (13 nodes, a node with 3
 * parents), whose "belief" lines are the marginals Netica computed;</li>
 * <li>testCases/dne/oil-wildcatter.dne, an influence diagram written by hand in the Netica
 * syntax (UnBBayes cannot load or save influence diagrams in .dne: issue #85).</li>
 * </ul>
 * Format limitations (not bugs):
 * <ul>
 * <li>.dne has no explanation nodes (the "%descricao"/"%frase" of .net), so they are not saved;</li>
 * <li>Netica names (network, nodes, states) are identifiers (letters, digits and "_", starting
 * with a letter, at most 30 characters): other names are saved changed, and the original state
 * names are kept in "statetitles", which UnBBayes reads only when there is no "states" line.</li>
 * </ul>
 */
public class DneRoundTripTest {

	static final String ASIA = "/testCases/asia.net";
	static final String NETICA_FILE = "/testCases/dne/Threat_Assessment.dne";
	static final String ID_NET = "/testCases/id/oil-wildcatter.net";
	static final String ID_DNE = "/testCases/dne/oil-wildcatter.dne";

	static ProbabilisticNetwork loadNet(String name) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(resource(name));
	}

	/**
	 * @return asia.net, with its node X, which has no position in the file (so it is at (0, 0)),
	 * placed where a loader puts it. Like NetIO, DneIO loads a coordinate &lt;= 0 as the default
	 * node width or height, so X would move in any round trip (not specific to .dne).
	 */
	static ProbabilisticNetwork loadAsia() throws Exception {
		ProbabilisticNetwork net = loadNet(ASIA);
		Node x = net.getNode("X");
		assertEquals(0, (int) x.getPosition().getX());
		assertEquals(0, (int) x.getPosition().getY());
		x.setPosition(Node.getDefaultWidth(), Node.getDefaultHeight());
		return net;
	}

	static ProbabilisticNetwork loadDne(String name) throws Exception {
		return new DneIO().load(resource(name));
	}

	/** @return the network saved as .dne and loaded back */
	static ProbabilisticNetwork dneRoundTrip(ProbabilisticNetwork net) throws Exception {
		File dne = tempFile(".dne");
		new DneIO().save(dne, net);
		return new DneIO().load(dne);
	}

	/** @return the "belief" (marginals computed by Netica) of each node of a .dne file */
	static Map<String, float[]> neticaBeliefs(File file) throws Exception {
		Map<String, float[]> beliefs = new LinkedHashMap<String, float[]>();
		Pattern nodePattern = Pattern.compile("^node\\s+(\\w+)\\s*\\{");
		Pattern beliefPattern = Pattern.compile("^\\s*belief\\s*=\\s*\\(([^)]*)\\);");
		String node = null;
		for (String line : Files.readAllLines(file.toPath(), StandardCharsets.ISO_8859_1)) {
			Matcher matcher = nodePattern.matcher(line);
			if (matcher.find()) {
				node = matcher.group(1);
			}
			matcher = beliefPattern.matcher(line);
			if (matcher.find()) {
				String[] values = matcher.group(1).split(",");
				float[] belief = new float[values.length];
				for (int i = 0; i < values.length; i++) {
					belief[i] = Float.parseFloat(values[i].trim());
				}
				beliefs.put(node, belief);
			}
		}
		return beliefs;
	}

	/** Compiles the network and checks its marginals against the ones Netica wrote in the file. */
	static void assertNeticaBeliefs(File file, ProbabilisticNetwork net) throws Exception {
		Map<String, float[]> beliefs = neticaBeliefs(file);
		assertEquals(net.getNodeCount(), beliefs.size());
		new JunctionTreeAlgorithm(net).run();
		for (Map.Entry<String, float[]> entry : beliefs.entrySet()) {
			TreeVariable node = (TreeVariable) net.getNode(entry.getKey());
			assertNotNull(entry.getKey(), node);
			assertEquals(entry.getKey(), entry.getValue().length, node.getStatesSize());
			for (int i = 0; i < entry.getValue().length; i++) {
				// Netica writes 7 significant digits
				assertEquals(entry.getKey() + "[" + i + "]", entry.getValue()[i], node.getMarginalAt(i), 1e-5f);
			}
		}
	}

	/** @return the marginals of a node after compiling the network */
	static String marginals(ProbabilisticNetwork net, String name) throws Exception {
		for (String values : propagate(net)) {
			if (values.startsWith(name + "=")) {
				return values.substring(name.length() + 1);
			}
		}
		throw new AssertionError(name);
	}

	/**
	 * A file written by Netica is read as expected: states, titles, positions, a CPT with 3
	 * parents in the right order, and the marginals Netica computed.
	 */
	@Test
	public void testNeticaAuthoredFile() throws Exception {
		File file = resource(NETICA_FILE);
		ProbabilisticNetwork net = new DneIO().load(file);
		assertEquals("Threat_Assessment_v3", net.getName());
		assertEquals(13, net.getNodeCount());
		Node hostility = net.getNode("Hostility");
		assertEquals(6, hostility.getStatesSize());
		assertEquals("Friendly", hostility.getStateAt(0));
		assertEquals("Unknown", hostility.getStateAt(5));
		assertEquals("Hostility", hostility.getDescription());
		assertEquals(492, (int) hostility.getPosition().getX());
		assertEquals(102, (int) hostility.getPosition().getY());

		// parents = (AttackProfile, Intelligence, IDPlatform): the last one varies fastest
		Node threat = net.getNode("Threat");
		assertEquals("[AttackProfile, IDPlatform, Intelligence]", names(threat.getParents()).toString());
		PotentialTable table = ((ProbabilisticNode) threat).getProbabilityFunction();
		assertEquals("Threat", table.getVariableAt(0).getName());
		assertEquals("IDPlatform", table.getVariableAt(1).getName());
		assertEquals("Intelligence", table.getVariableAt(2).getName());
		assertEquals("AttackProfile", table.getVariableAt(3).getName());
		assertEquals(2 * 8 * 2 * 2, table.tableSize());
		assertEquals(0.4449234f, table.getValue(0), 1e-7f); // first row of the file
		assertEquals(0.5297382f, table.getValue(2), 1e-7f); // IDPlatform = FencerASM
		assertEquals(0.1666694f, table.getValue(16), 1e-7f); // Intelligence = AttackUnexpected
		assertEquals(0.4532118f, table.getValue(36), 1e-7f); // AttackProfile = Passive, FlankerAAM
		assertEquals(0.9130752f, table.getValue(table.tableSize() - 1), 1e-7f); // last row

		assertNeticaBeliefs(file, net);
	}

	/** The file written by Netica, saved by UnBBayes and loaded back, is unchanged. */
	@Test
	public void testNeticaAuthoredFileRoundTrip() throws Exception {
		File file = resource(NETICA_FILE);
		ProbabilisticNetwork net = new DneIO().load(file);
		ProbabilisticNetwork reloaded = dneRoundTrip(net);
		assertEquals(net.getName(), reloaded.getName());
		assertSameDiagram(net, reloaded);
		assertNeticaBeliefs(file, reloaded);
	}

	/** asia: states, CPTs (parent order included), positions and titles survive a .dne round trip. */
	@Test
	public void testAsiaRoundTrip() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		List<String> expectedValues = propagate(loadNet(ASIA));
		assertEquals(8, expectedValues.size());
		ProbabilisticNetwork reloaded = dneRoundTrip(net);
		assertSameDiagram(net, reloaded);
		assertEquals("Has bronchitis", reloaded.getNode("B").getDescription());
		assertEquals(expectedValues, propagate(reloaded));
	}

	/**
	 * Cross-format: .net to .dne to .net keeps the network. The network name "Chest-clinic" is
	 * not a Netica identifier, so it comes back as "Chest_clinic" (format limitation).
	 */
	@Test
	public void testNetToDneToNet() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		List<String> expectedValues = propagate(loadNet(ASIA));
		ProbabilisticNetwork viaDne = dneRoundTrip(net);
		assertEquals("Chest_clinic", viaDne.getName());
		File saved = tempFile(".net");
		new NetIO().save(saved, viaDne);
		ProbabilisticNetwork reloaded = (ProbabilisticNetwork) new NetIO().load(saved);
		assertSameDiagram(net, reloaded);
		assertEquals(expectedValues, propagate(reloaded));
	}

	/** The saved file is in the Netica syntax, not the Hugin .net syntax. */
	@Test
	public void testSavedFileIsNeticaSyntax() throws Exception {
		File dne = tempFile(".dne");
		new DneIO().save(dne, loadNet(ASIA));
		String text = new String(Files.readAllBytes(dne.toPath()), StandardCharsets.ISO_8859_1);
		assertTrue(text, text.startsWith("// ~->[DNET-1]->~"));
		assertTrue(text, text.contains("bnet Chest_clinic {"));
		assertTrue(text, text.contains("node D {"));
		assertTrue(text, text.contains("kind = NATURE;"));
		assertTrue(text, text.contains("states = (yes, no);"));
		assertTrue(text, text.contains("parents = (B, E);"));
		assertTrue(text, text.contains("title = \"Dyspnoea?\";"));
		assertFalse(text, text.contains("potential ("));
		assertFalse(text, text.contains("node_size"));
	}

	/**
	 * Names that are not Netica identifiers are saved as identifiers (format limitation); the
	 * file still loads, with the same structure and tables, and quotes in titles survive.
	 */
	@Test
	public void testNamesThatAreNotNeticaIdentifiers() throws Exception {
		ProbabilisticNetwork net = loadNet(ASIA);
		Node node = net.getNode("D");
		node.setName("1 dyspnoea");
		node.setStateAt("very yes", 0);
		node.setDescription("Has \"dyspnoea\"\\no?");
		File dne = tempFile(".dne");
		new DneIO().save(dne, net);
		String text = new String(Files.readAllBytes(dne.toPath()), StandardCharsets.ISO_8859_1);
		assertTrue(text, text.contains("node N1_dyspnoea {"));
		assertTrue(text, text.contains("states = (very_yes, no);"));
		assertTrue(text, text.contains("statetitles = (\"very yes\", \"no\");"));

		ProbabilisticNetwork reloaded = new DneIO().load(dne);
		Node other = reloaded.getNode("N1_dyspnoea");
		assertNotNull(other);
		assertEquals("very_yes", other.getStateAt(0));
		assertEquals("Has \"dyspnoea\"\\no?", other.getDescription());
		assertEquals("[B, E]", names(other.getParents()).toString());
		assertEquals(marginals(loadNet(ASIA), "D"), marginals(reloaded, "N1_dyspnoea"));
	}

	/** Explanation nodes have no .dne equivalent (format limitation): they come back as plain nodes. */
	@Test
	public void testExplanationIsNotSaved() throws Exception {
		ProbabilisticNetwork net = loadNet(ASIA);
		net.getNode("A").setInformationType(Node.EXPLANATION_TYPE);
		ProbabilisticNetwork reloaded = dneRoundTrip(net);
		assertEquals(Node.DESCRIPTION_TYPE, reloaded.getNode("A").getInformationType());
	}

	/**
	 * Until #85, the writer refuses influence diagrams instead of writing a file that would load
	 * back as a different network.
	 */
	@Test
	public void testInfluenceDiagramIsRefused() throws Exception {
		File dne = tempFile(".dne");
		try {
			new DneIO().save(dne, loadNet(ID_NET));
			fail("an influence diagram was saved as .dne");
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains("Test"));
		}
	}

	/** The hand-written Netica influence diagram loads as the oil wildcatter diagram. */
	@Ignore("#85: DneIO does not load decision and utility nodes")
	@Test
	public void testHandWrittenInfluenceDiagram() throws Exception {
		ProbabilisticNetwork net = loadDne(ID_DNE);
		assertTrue(net.getNode("Test") instanceof DecisionNode);
		assertTrue(net.getNode("Drill") instanceof DecisionNode);
		assertTrue(net.getNode("Cost") instanceof UtilityNode);
		assertTrue(net.getNode("Payoff") instanceof UtilityNode);
		ProbabilisticNetwork expected = loadNet(ID_NET);
		expected.getNode("Oil").setInformationType(Node.DESCRIPTION_TYPE);
		assertSameDiagram(expected, net);
		assertCompilesWithKnownUtilities(net);
	}

	/** The oil wildcatter diagram survives a .dne round trip (without its explanation). */
	@Ignore("#85: DneIO does not load or save decision and utility nodes")
	@Test
	public void testInfluenceDiagramRoundTrip() throws Exception {
		ProbabilisticNetwork net = loadNet(ID_NET);
		net.getNode("Oil").setInformationType(Node.DESCRIPTION_TYPE);
		ProbabilisticNetwork reloaded = dneRoundTrip(net);
		assertSameDiagram(net, reloaded);
		assertCompilesWithKnownUtilities(reloaded);
	}
}
