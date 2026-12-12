package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.StreamTokenizer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;
import java.util.regex.Pattern;

import org.junit.Rule;
import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.testutil.GlobalState;
import unbbayes.testutil.RestoreGlobalState;

/**
 * Colours read from a .dne or XMLBIF 0.4 file apply to the nodes of the loaded network, not to the
 * class-wide (static) colours of every network in the JVM (issue #130).
 */
public class NodeColorLoadTest {

	/** Puts the class-wide colours back if the code under test changes them. */
	@Rule
	public final RestoreGlobalState globalState = new RestoreGlobalState();

	private static final Color FILE_DESCRIPTION = new Color(0x112233);
	private static final Color FILE_EXPLANATION = new Color(0x445566);
	private static final Color FILE_DECISION = new Color(0x778899);
	private static final Color FILE_UTILITY = new Color(0xaabbcc);

	/** Class-wide colours, by identity, so that replacing them by equal objects is noticed too. */
	private final Color[] staticColours = staticColours();

	private static Color[] staticColours() {
		return new Color[] { ProbabilisticNode.getDescriptionColor(), ProbabilisticNode.getExplanationColor(),
				DecisionNode.getStaticColor(), UtilityNode.getStaticColor() };
	}

	private void assertStaticColoursUnchanged(GlobalState before) {
		List<String> diffs = before.diff(GlobalState.capture());
		assertTrue(diffs.toString(), diffs.isEmpty());
		Color[] now = staticColours();
		for (int i = 0; i < now.length; i++) {
			assertSame("static colour " + i, staticColours[i], now[i]);
		}
	}

	/** New nodes of any network still get the default colours, also as explanation nodes. */
	private static void assertNewNodesUseDefaultColours() {
		ProbabilisticNode fresh = new ProbabilisticNode();
		assertEquals(Color.YELLOW, fresh.getColor());
		fresh.setInformationType(Node.EXPLANATION_TYPE);
		assertEquals(Color.GREEN, fresh.getColor());
	}

	private static ProbabilisticNode node(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		node.appendState("a");
		node.appendState("b");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValue(0, 0.3f);
		node.getProbabilityFunction().setValue(1, 0.7f);
		net.addNode(node);
		return node;
	}

	private static String setElement(String xml, String element, Color colour) {
		// the element may have a namespace prefix
		String regex = "<((?:\\w+:)?" + element + ")>[^<]*</\\1>";
		String replaced = xml.replaceAll(regex, "<$1>" + colour.getRGB() + "</$1>");
		assertTrue(xml, hasElement(replaced, element, colour));
		return replaced;
	}

	private static boolean hasElement(String xml, String element, Color colour) {
		return Pattern.compile("<(?:\\w+:)?" + element + ">" + colour.getRGB() + "</").matcher(xml).find();
	}

	private static String saveXmlbif04(SingleEntityNetwork net) throws Exception {
		File file = File.createTempFile("NodeColorLoadTest", ".xml");
		file.deleteOnExit();
		FileWriter writer = new FileWriter(file, StandardCharsets.US_ASCII);
		try {
			unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(writer, net);
		} finally {
			writer.close();
		}
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.US_ASCII);
	}

	private static File write(String content, String suffix) throws IOException {
		File file = File.createTempFile("NodeColorLoadTest", suffix);
		file.deleteOnExit();
		Files.write(file.toPath(), content.getBytes(StandardCharsets.US_ASCII));
		return file;
	}

	/**
	 * XMLBIF 0.4 keeps the colours in STATICPROPERTY. Loading such a file replaced the class-wide
	 * colours; afterwards the loaded nodes held other Color objects, so marking one as an
	 * explanation node left it in the description colour.
	 */
	@Test
	public void testXmlbif04ColoursApplyToLoadedNetworkOnly() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("colours");
		node(net, "A");
		ProbabilisticNode b = node(net, "B");
		b.setInformationType(Node.EXPLANATION_TYPE);
		b.setExplanationDescription("explanation of B");
		String xml = saveXmlbif04(net);
		xml = setElement(xml, "COLORPROBDESCRIPTION", FILE_DESCRIPTION);
		xml = setElement(xml, "COLORPROBEXPLANATION", FILE_EXPLANATION);
		xml = setElement(xml, "COLORDECISION", FILE_DECISION);
		xml = setElement(xml, "COLORUTILITY", FILE_UTILITY);
		File file = write(xml, ".xml");

		GlobalState before = GlobalState.capture();
		ProbabilisticNetwork loaded = new ProbabilisticNetwork("loaded");
		unbbayes.io.xmlbif.version4.XMLBIFIO.loadXML(file, loaded);

		assertStaticColoursUnchanged(before);
		assertNewNodesUseDefaultColours();

		Node loadedA = loaded.getNode("A");
		Node loadedB = loaded.getNode("B");
		assertEquals(FILE_DESCRIPTION, loadedA.getColor());
		assertEquals(Node.EXPLANATION_TYPE, loadedB.getInformationType());
		assertEquals(FILE_EXPLANATION, loadedB.getColor());

		// a loaded node marked as explanation node takes the explanation colour of its file
		loadedA.setInformationType(Node.EXPLANATION_TYPE);
		assertEquals(FILE_EXPLANATION, loadedA.getColor());

		// saving the loaded network keeps the colours of its file
		String saved = saveXmlbif04(loaded);
		assertTrue(saved, hasElement(saved, "COLORPROBDESCRIPTION", FILE_DESCRIPTION));
		assertTrue(saved, hasElement(saved, "COLORPROBEXPLANATION", FILE_EXPLANATION));
	}

	/**
	 * Reads the UnBBayes_Color_* properties of the network, which {@link DneIO} itself skips, with
	 * {@link DneIO#loadNetHeaderBody(StreamTokenizer, SingleEntityNetwork)}, as a subclass can.
	 */
	private static class HeaderColoursDneIO extends DneIO {
		@Override
		protected void loadNetName(StreamTokenizer st, SingleEntityNetwork net) throws IOException {
			if (st.ttype == StreamTokenizer.TT_WORD && st.sval.startsWith("UnBBayes_Color_")) {
				this.loadNetHeaderBody(st, net);
			} else {
				super.loadNetName(st, net);
			}
		}
	}

	private static final String DNE = "// ~->[DNET-1]->~\n"
			+ "bnet colours {\n"
			+ "UnBBayes_Color_Probabilistic_Description = \"" + FILE_DESCRIPTION.getRGB() + "\";\n"
			+ "UnBBayes_Color_Probabilistic_Explanation = \"" + FILE_EXPLANATION.getRGB() + "\";\n"
			+ "UnBBayes_Color_Decision = \"" + FILE_DECISION.getRGB() + "\";\n"
			+ "UnBBayes_Color_Utility = \"" + FILE_UTILITY.getRGB() + "\";\n"
			+ "node A {\n"
			+ "\tdiscrete = TRUE;\n"
			+ "\tstates = (a, b);\n"
			+ "\tkind = NATURE;\n"
			+ "\tparents = ();\n"
			+ "\tprobs = (0.3, 0.7);\n"
			+ "\t};\n"
			+ "};\n";

	/** The UnBBayes_Color_* properties of a .dne file replaced the class-wide colours. */
	@Test
	public void testDneColoursApplyToLoadedNetworkOnly() throws Exception {
		File file = write(DNE, ".dne");

		GlobalState before = GlobalState.capture();
		ProbabilisticNetwork loaded = new HeaderColoursDneIO().load(file);

		assertStaticColoursUnchanged(before);
		assertNewNodesUseDefaultColours();

		Node a = loaded.getNode("A");
		assertEquals(FILE_DESCRIPTION, a.getColor());
		a.setInformationType(Node.EXPLANATION_TYPE);
		assertEquals(FILE_EXPLANATION, a.getColor());
	}

	/** {@link DneIO} without the subclass above: a plain .dne load leaves the colours alone. */
	@Test
	public void testPlainDneLoadKeepsDefaultColours() throws Exception {
		File file = write(DNE, ".dne");

		GlobalState before = GlobalState.capture();
		ProbabilisticNetwork loaded = new DneIO().load(file);

		assertStaticColoursUnchanged(before);
		assertEquals(Color.YELLOW, loaded.getNode("A").getColor());
	}
}
