package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static unbbayes.io.NodeHierarchyRoundTripTest.tempFile;

import java.awt.Color;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Quoted strings of the .net writer other than {@code label} and {@code tree} (issue #109):
 * the network name, state names and explanation texts are written with the escapes of
 * {@link NetIO#escapeString(String)}, so that quotes, backslashes and line breaks in them survive
 * a round trip, and files without these characters are written as before.
 */
public class NetStringEscapeTest {

	/** A quote, a backslash and line breaks (LF and CRLF). */
	static final String SPECIAL = "say \"hi\" to C:\\temp\nnext line\r\nlast";

	static ProbabilisticNetwork load(File file) throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(file);
	}

	static File resource(String name) throws Exception {
		return new File(NetStringEscapeTest.class.getResource(name).toURI());
	}

	static ProbabilisticNetwork saveAndLoad(ProbabilisticNetwork net) throws Exception {
		File saved = tempFile(".net");
		new NetIO().save(saved, net);
		return load(saved);
	}

	/** The network name survives a round trip. */
	@Test
	public void testNetworkName() throws Exception {
		ProbabilisticNetwork net = load(resource(NetHierarchyLabelTest.ASIA));
		net.setName(SPECIAL);
		ProbabilisticNetwork reloaded = saveAndLoad(net);
		assertEquals(SPECIAL, reloaded.getName());
		// the declarations after the name are still read
		assertEquals("Positive X-ray?", reloaded.getNode("X").getDescription());
		assertEquals(8, reloaded.getNodes().size());
	}

	/** State names survive a round trip, and so do the states and nodes declared after them. */
	@Test
	public void testStateNames() throws Exception {
		ProbabilisticNetwork net = load(resource(NetHierarchyLabelTest.ASIA));
		Node node = net.getNode("X");
		node.setStateAt(SPECIAL, 0);
		node.setStateAt("\"", 1);
		net.getNode("B").setStateAt("back\\slash", 0);
		ProbabilisticNetwork reloaded = saveAndLoad(net);
		Node x = reloaded.getNode("X");
		assertEquals(2, x.getStatesSize());
		assertEquals(SPECIAL, x.getStateAt(0));
		assertEquals("\"", x.getStateAt(1));
		Node b = reloaded.getNode("B");
		assertEquals(2, b.getStatesSize());
		assertEquals("back\\slash", b.getStateAt(0));
		assertEquals("no", b.getStateAt(1));
		assertEquals(8, reloaded.getNodes().size());
	}

	/** The explanation description and the phrases (their node and text) survive a round trip. */
	@Test
	public void testExplanation() throws Exception {
		ProbabilisticNetwork net = load(resource(NetHierarchyLabelTest.ASIA));
		Node node = net.getNode("X");
		node.setInformationType(Node.EXPLANATION_TYPE);
		node.setExplanationDescription(SPECIAL);
		node.addExplanationPhrase(new ExplanationPhrase(SPECIAL, "Has \"TB\" C:\\x", ExplanationPhrase.TRIGGER_EVIDENCE_TYPE));
		node.addExplanationPhrase(new ExplanationPhrase("plain phrase", "Smoker?", ExplanationPhrase.NA_EVIDENCE_TYPE));
		ProbabilisticNetwork reloaded = saveAndLoad(net);
		Node x = reloaded.getNode("X");
		assertEquals(Node.EXPLANATION_TYPE, x.getInformationType());
		assertEquals(SPECIAL, x.getExplanationDescription());
		List<String> keys = x.getPhrasesMap().getKeys();
		assertEquals(2, keys.size());
		ExplanationPhrase phrase = x.getExplanationPhrase("Has \"TB\" C:\\x");
		assertNotNull(phrase);
		assertEquals(SPECIAL, phrase.getPhrase());
		assertEquals(ExplanationPhrase.TRIGGER_EVIDENCE_TYPE, phrase.getEvidenceType());
		assertEquals("plain phrase", x.getExplanationPhrase("Smoker?").getPhrase());
		assertEquals(8, reloaded.getNodes().size());
	}

	/**
	 * Files without quotes, backslashes or line breaks in their strings are written byte for byte
	 * as before #109: the expected files were written by the writer of #103 (PR #108). The one
	 * difference is node_size, whose first number (the width) has been kept since #159.
	 */
	@Test
	public void testFilesWithoutSpecialCharactersAreUnchanged() throws Exception {
		assertSavedAs(NetHierarchyLabelTest.ASIA, "/testCases/net/asia-saved-before-109.net");
		// explanation descriptions and phrases, with line breaks written as '#'
		assertSavedAs("/testCases/hierarchy/HumanIdentification_eng.net",
				"/testCases/net/HumanIdentification_eng-saved-before-109.net");
	}

	static void assertSavedAs(String source, String expectedFile) throws Exception {
		// the colors of the net header are static: use the defaults the expected files were written with
		Color description = ProbabilisticNode.getDescriptionColor();
		Color explanation = ProbabilisticNode.getExplanationColor();
		try {
			ProbabilisticNode.setDescriptionColor(Color.YELLOW.getRGB());
			ProbabilisticNode.setExplanationColor(Color.GREEN.getRGB());
			File saved = tempFile(".net");
			new NetIO().save(saved, load(resource(source)));
			// the writer uses the platform line separator; the expected files may be checked out with CRLF
			String actual = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8)
					.replace(System.lineSeparator(), "\n");
			String expected = new String(Files.readAllBytes(resource(expectedFile).toPath()), StandardCharsets.UTF_8)
					.replace("\r\n", "\n");
			assertEquals(source, expected, actual);
		} finally {
			ProbabilisticNode.setDescriptionColor(description.getRGB());
			ProbabilisticNode.setExplanationColor(explanation.getRGB());
		}
	}
}
