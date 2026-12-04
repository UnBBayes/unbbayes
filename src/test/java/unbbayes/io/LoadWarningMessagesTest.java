package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.LoadWarningTest.describe;
import static unbbayes.io.LoadWarningTest.text;
import static unbbayes.io.LoadWarningTest.write;

import java.io.File;
import java.io.FileWriter;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

import unbbayes.io.resources.LoadWarningResources;
import unbbayes.io.resources.LoadWarningResources_pt;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Translated load warnings, more cases and line numbers (issue #120): each warning has a fixed
 * code and arguments, and its message is looked up by the code in
 * {@link LoadWarningResources} (English) and {@link LoadWarningResources_pt} (Portuguese).
 */
public class LoadWarningMessagesTest {

	static final Locale EN = Locale.ENGLISH;

	static final Locale PT = Locale.forLanguageTag("pt");

	/** @return the only warning of the list, after checking its code, node and line */
	static LoadWarning only(List<LoadWarning> warnings, String code, String node, int line) {
		assertEquals(describe(warnings), 1, warnings.size());
		LoadWarning warning = warnings.get(0);
		assertEquals(code, warning.getCode());
		assertEquals(node, warning.getNodeName());
		assertEquals(warning.getMessage(EN), line, warning.getLine());
		return warning;
	}

	/** Checks that the English and Portuguese messages contain the given texts. */
	static void assertMessages(LoadWarning warning, String english, String portuguese) {
		String en = warning.getMessage(EN);
		String pt = warning.getMessage(PT);
		assertTrue(en, en.contains(english));
		assertTrue(pt, pt.contains(portuguese));
		assertEquals("getMessage() is the English message", en, warning.getMessage());
		assertFalse("{ left in " + en, en.matches(".*\\{\\d.*"));
		assertFalse("{ left in " + pt, pt.matches(".*\\{\\d.*"));
	}

	/** @return the codes declared as constants of {@link LoadWarning} */
	static List<String> codes() throws Exception {
		List<String> codes = new ArrayList<String>();
		for (Field field : LoadWarning.class.getFields()) {
			if (Modifier.isStatic(field.getModifiers()) && field.getType() == String.class
					&& !field.getName().equals("MESSAGES_BUNDLE")) {
				codes.add((String) field.get(null));
			}
		}
		return codes;
	}

	/**
	 * Every code has an English and a Portuguese message (not inherited from the English bundle),
	 * and the two differ.
	 */
	@Test
	public void testEveryCodeHasEnglishAndPortugueseMessages() throws Exception {
		List<String> codes = codes();
		assertTrue(codes.toString(), codes.size() >= 11);
		List<String> english = Collections.list(new LoadWarningResources().getKeys());
		List<String> portuguese = Collections.list(new LoadWarningResources_pt().getKeys());
		for (String code : codes) {
			assertTrue("no English message for " + code, english.contains(code));
			assertTrue("no Portuguese message for " + code, portuguese.contains(code));
			assertFalse("not translated: " + code, new LoadWarningResources().getString(code)
					.equals(new LoadWarningResources_pt().getString(code)));
		}
		// and no message without a code
		for (String key : english) {
			assertTrue("message without a code: " + key, codes.contains(key) || key.equals("line"));
		}
		assertEquals(new java.util.TreeSet<String>(english), new java.util.TreeSet<String>(portuguese));
		assertEquals(LoadWarningResources.class.getName(), LoadWarning.MESSAGES_BUNDLE);
	}

	/**
	 * A code without a message (e.g. of a plug-in) gives the English message it was created with;
	 * a language without messages gives English, whatever the default locale is.
	 */
	@Test
	public void testFallbackToEnglish() throws Exception {
		LoadWarning plugin = new LoadWarning("myplugin.something", "Plug-in message", "N", 3);
		assertEquals("Plug-in message", plugin.getMessage(PT));
		assertEquals("Plug-in message", plugin.getMessage(EN));
		assertEquals(0, plugin.getArguments().length);
		assertEquals("Linha 3: Plug-in message", plugin.toString(PT));
		assertEquals("Line 3: Plug-in message", plugin.toString(EN));
		assertEquals("l.3: Plug-in message", plugin.toString());

		Locale saved = Locale.getDefault();
		try {
			Locale.setDefault(PT);
			LoadWarning warning = LoadWarning.create(LoadWarning.NET_POTENTIAL_EMPTY, "A", 12, "A");
			assertEquals(warning.getMessage(EN), warning.getMessage(Locale.FRENCH));
			assertTrue(warning.getMessage(), warning.getMessage().startsWith("The potential of node A is empty"));
			assertTrue(warning.getMessage(Locale.forLanguageTag("pt-BR")),
					warning.getMessage(Locale.forLanguageTag("pt-BR")).startsWith("O potencial do nó A está vazio"));
			assertEquals("Line 12: " + warning.getMessage(), warning.toString(null));
		} finally {
			Locale.setDefault(saved);
		}
		// a ResourceBundle lookup with the same rules
		assertNotNull(ResourceBundle.getBundle(LoadWarning.MESSAGES_BUNDLE, PT));
	}

	/** The arguments are kept; a line above 999 is not written with a thousands separator. */
	@Test
	public void testArguments() throws Exception {
		LoadWarning warning = LoadWarning.create(LoadWarning.DNE_STATE_TITLES_MISMATCH, "A", 1234, "A", 2, 3);
		assertEquals("[A, 2, 3]", java.util.Arrays.toString(warning.getArguments()));
		assertEquals("Node A has 2 states and 3 state titles: the titles were ignored and the states keep their"
				+ " identifiers.", warning.getMessage());
		assertEquals("O nó A tem 2 estados e 3 títulos de estados: os títulos foram ignorados e os estados"
				+ " mantêm seus identificadores.", warning.getMessage(PT));
		assertEquals("Linha 1234: " + warning.getMessage(PT), warning.toString(PT));
		// the arguments are a copy
		warning.getArguments()[0] = "B";
		assertEquals("A", warning.getArguments()[0]);
	}

	// ---------------------------------------------------------------- .dne

	@Test
	public void testDneUserBlocks() throws Exception {
		DneIO io = new DneIO();
		io.load(resource(DneConstructsTest.USER_BLOCK));
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.DNE_BLOCK_IGNORED, null, 20);
		assertMessages(warning, "user-defined fields (\"user\" blocks) of nodes, which were ignored in 2 nodes: A, B.",
				"campos definidos pelo usuário (blocos \"user\") dos nós, que foram ignorados em 2 nós: A, B.");
	}

	@Test
	public void testDneOtherBlock() throws Exception {
		String content = text(DneConstructsTest.USER_BLOCK).replace("\tuser U1 {\n\t\tX_info = \"a user block",
				"\tfoo F1 {\n\t\tX_info = \"a user block");
		DneIO io = new DneIO();
		io.load(write(".dne", content));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.block.ignored/A, dne.block.ignored/B]", describe(warnings));
		assertEquals(20, warnings.get(0).getLine());
		assertEquals(40, warnings.get(1).getLine());
		assertMessages(warnings.get(1), "\"foo\" blocks of nodes, which were ignored in 1 node: B.",
				"blocos \"foo\" dos nós, que foram ignorados em 1 nó: B.");
	}

	@Test
	public void testDneStateTitles() throws Exception {
		DneIO io = new DneIO();
		io.load(resource(DneConstructsTest.STATE_TITLES));
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.DNE_STATE_TITLES_DUPLICATE, "C", 48);
		assertMessages(warning, "The state titles of node C are not unique (Same, Same)",
				"Os títulos dos estados do nó C não são únicos (Same, Same)");

		String content = text(DneConstructsTest.STATE_TITLES)
				.replace("statetitles = (\"Visited\", \"not visited\");", "statetitles = (\"Visited\");");
		io.load(write(".dne", content));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.stateTitles.mismatch/A, dne.stateTitles.duplicate/C]", describe(warnings));
		assertEquals(14, warnings.get(0).getLine());
		assertEquals(48, warnings.get(1).getLine());
		assertMessages(warnings.get(0), "Node A has 2 states and 1 state titles",
				"O nó A tem 2 estados e 1 títulos de estados");
	}

	@Test
	public void testDneSolvedDecisionPolicy() throws Exception {
		String solved = text("/testCases/dne/oil-wildcatter.dne").replace(
				"\tstates = (yes, no);\n\tparents = ();\n\ttitle = \"Seismic test?\";",
				"\tstates = (yes, no);\n\tparents = ();\n\tfunctable = \n\t\t  (yes);\n"
				+ "\tbelief = (22.5, 20);\n\ttitle = \"Seismic test?\";");
		DneIO io = new DneIO();
		io.load(write(".dne", solved));
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.DNE_DECISION_POLICY_IGNORED, "Test", 32);
		assertMessages(warning, "The policy of decision node Test (its \"functable\", from a network solved by Netica)",
				"A política do nó de decisão Test (seu \"functable\", de uma rede resolvida pelo Netica)");
	}

	/** kind = ASSUME (older Netica files): a chance node, with a warning (#120). */
	@Test
	public void testDneKindAssume() throws Exception {
		String content = text(DneConstructsTest.STATE_TITLES).replace("node B {\n\tkind = NATURE;",
				"node B {\n\tkind = ASSUME;");
		DneIO io = new DneIO();
		ProbabilisticNetwork net = io.load(write(".dne", content));
		assertEquals("0.2 0.3 0.5 0.6 0.3 0.1", DneConstructsTest.values(net.getNode("B")));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.kind.readAsChance/B, dne.stateTitles.duplicate/C]", describe(warnings));
		LoadWarning warning = warnings.get(0);
		assertEquals(27, warning.getLine());
		assertMessages(warning, "Node B has kind = ASSUME", "O nó B tem kind = ASSUME");
		assertMessages(warning, "it was loaded as a chance node", "foi carregado como nó de probabilidade");
	}

	/** A chance node without "probs" gets a table of zeros, with a warning (#120). */
	@Test
	public void testDneMissingProbs() throws Exception {
		String content = text(DneConstructsTest.STATE_TITLES).replace(
				"\tprobs = \n\t\t// visited      not visited  \n\t\t  (0.4,         0.6);\n", "");
		DneIO io = new DneIO();
		ProbabilisticNetwork net = io.load(write(".dne", content));
		// the values of the table depend on the table factory (zeros, or not with proxy tables)
		assertEquals(2, net.getNode("A").getStatesSize());
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.probs.missing/A, dne.stateTitles.duplicate/C]", describe(warnings));
		LoadWarning warning = warnings.get(0);
		assertEquals(9, warning.getLine());
		assertMessages(warning, "Node A has no probability table in the file",
				"O nó A não tem tabela de probabilidades no arquivo");

		// decision nodes have no table, and utility nodes read theirs: no warning
		io.load(resource("/testCases/dne/oil-wildcatter.dne"));
		assertEquals("[]", describe(io.getLoadWarnings()));
	}

	// ---------------------------------------------------------------- .net

	static final String NET_HEADER = "net\n{\n     HR_Grid_X = \"10\";\n}\n";

	@Test
	public void testNetUnescapedQuote() throws Exception {
		String content = NET_HEADER
				+ "node A\n{\n     label = \"A\";\n     states = (\"yes\" \"no\");\n"
				+ "     %descricao \"The \"description\"\n"
				+ "     %frase \"A\" \"0\" \"He said \"hi\" today\"\n}\n"
				+ "potential (A)\n{\n data = ( 0.5 0.5 );\n}\n";
		NetIO io = new NetIO();
		io.load(write(".net", content));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[net.unescapedQuote/A, net.unescapedQuote/A]", describe(warnings));
		assertEquals(9, warnings.get(0).getLine());
		assertEquals(10, warnings.get(1).getLine());
		assertMessages(warnings.get(0), "The explanation description of node A has a quote that is not escaped",
				"A descrição de explanação do nó A tem aspas sem escape");
		assertMessages(warnings.get(1), "The explanation phrase for A of node A has a quote that is not escaped"
				+ " (a file written by an older version): only \"He said \" was read, and the rest of the line"
				+ " was ignored: hi\" today\"",
				"A frase de explanação para A do nó A tem aspas sem escape");

		// the same instance: the lines start again from 1
		io.load(write(".net", content));
		assertEquals(9, io.getLoadWarnings().get(0).getLine());
	}

	@Test
	public void testNetRepairedHierarchyLabels() throws Exception {
		NetIO io = new NetIO();
		io.load(resource(NetHierarchyLabelTest.SSBN_NET));
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.NET_HIERARCHY_LABELS_REPAIRED, null, 5);
		assertMessages(warning, "16 labels were read as folders and repaired (HasToChangeCommittee(procurement2),"
				+ " AreRelated(member3,person3), AreRelated(member4,person3), ...).",
				"16 rótulos foram lidos como pastas e corrigidos (HasToChangeCommittee(procurement2),"
				+ " AreRelated(member3,person3), AreRelated(member4,person3), ...).");
	}

	/**
	 * HUGIN declarations (HR_...) of nodes are ignored with one warning (#120); those of the
	 * net header (settings of the HUGIN application, e.g. its grid and fonts) without one.
	 */
	@Test
	public void testNetHuginDeclarations() throws Exception {
		NetIO io = new NetIO();
		io.load(resource(NetHierarchyLabelTest.ASIA));
		assertEquals("[]", describe(io.getLoadWarnings()));

		String content = NET_HEADER
				+ "node A\n{\n     label = \"A\";\n     states = (\"yes\" \"no\");\n     HR_Group = \"0\";\n"
				+ "     HR_Desc = \"\";\n}\n"
				+ "node B\n{\n     states = (\"yes\" \"no\");\n     HR_Group = \"1\";\n}\n"
				+ "potential (A)\n{\n data = ( 0.5 0.5 );\n}\n"
				+ "potential (B)\n{\n data = ( 0.5 0.5 );\n}\n";
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(write(".net", content));
		assertEquals(2, net.getNodeCount());
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.NET_HUGIN_DECLARATIONS_IGNORED, null, 9);
		assertMessages(warning, "HUGIN-specific declarations (HR_Group, HR_Desc) of 2 nodes were ignored: A, B.",
				"Declarações específicas do HUGIN (HR_Group, HR_Desc) de 2 nós foram ignoradas: A, B.");

		io.load(write(".net", content.replace("     HR_Group = \"1\";\n", "")));
		warning = only(io.getLoadWarnings(), LoadWarning.NET_HUGIN_DECLARATIONS_IGNORED, "A", 9);
		assertMessages(warning, "of 1 node were ignored: A.", "de 1 nó foram ignoradas: A.");
	}

	/** An empty potential of a chance node (#120); decision nodes have empty potentials. */
	@Test
	public void testNetEmptyPotential() throws Exception {
		String content = NET_HEADER
				+ "node A\n{\n     states = (\"yes\" \"no\");\n}\n"
				+ "node B\n{\n     states = (\"yes\" \"no\");\n}\n"
				+ "potential (A)\n{\n}\n"
				+ "potential (B | A)\n{\n data = (( 0.1 0.9 )( 0.2 0.8 ));\n}\n";
		NetIO io = new NetIO();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(write(".net", content));
		assertEquals(2, net.getNodeCount());
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.NET_POTENTIAL_EMPTY, "A", 13);
		assertMessages(warning, "The potential of node A is empty: its table was left empty, please fill it in",
				"O potencial do nó A está vazio: sua tabela ficou vazia, preencha-a");

		io.load(resource(InfluenceDiagramRoundTripTest.FIXTURE));
		assertEquals("[]", describe(io.getLoadWarnings()));
	}

	// ---------------------------------------------------------------- XMLBIF

	static final String ASIA_V5 = "/testCases/hierarchy/asia-folders-v5.xml";

	static final String ASIA_V6 = "/testCases/hierarchy/asia-folders-v6.xml";

	/** Files read by the reader of the version they declare give no warning. */
	@Test
	public void testXmlbifSameVersion() throws Exception {
		XMLBIFIO io = new XMLBIFIO();
		io.load(resource(ASIA_V5));
		assertEquals("[]", describe(io.getLoadWarnings()));
		ProbabilisticNetwork net = io.load(resource(ASIA_V6));
		assertEquals("[]", describe(io.getLoadWarnings()));

		File v4 = File.createTempFile("LoadWarningMessagesTest", ".xml");
		v4.deleteOnExit();
		FileWriter writer = new FileWriter(v4, StandardCharsets.US_ASCII);
		try {
			unbbayes.io.xmlbif.version4.XMLBIFIO.saveXML(writer, net);
		} finally {
			writer.close();
		}
		io.load(v4);
		assertEquals("[]", describe(io.getLoadWarnings()));
	}

	/** A file declaring a version, but read by the reader of another one (#120). */
	@Test
	public void testXmlbifVersionFallback() throws Exception {
		String v5 = text(ASIA_V5);
		XMLBIFIO io = new XMLBIFIO();
		ProbabilisticNetwork net = io.load(write(".xml", v5.replace("XMLBIF version=\"0.5\"", "XMLBIF version=\"0.6\"")));
		assertEquals(8, net.getNodeCount());
		LoadWarning warning = only(io.getLoadWarnings(), LoadWarning.XMLBIF_VERSION_FALLBACK, null, 2);
		assertEquals("[0.6, 0.5]", java.util.Arrays.toString(warning.getArguments()));
		assertMessages(warning, "The file declares XMLBIF version 0.6, but it was read as XMLBIF 0.5",
				"O arquivo declara a versão 0.6 do XMLBIF, mas foi lido como XMLBIF 0.5");

		String v6 = text(ASIA_V6);
		io.load(write(".xml", v6.replace("XMLBIF version=\"0.6\"", "XMLBIF version=\"0.5\"")));
		warning = only(io.getLoadWarnings(), LoadWarning.XMLBIF_VERSION_FALLBACK, null, 2);
		assertEquals("[0.5, 0.6]", java.util.Arrays.toString(warning.getArguments()));

		// "0.60" is 0.6
		io.load(write(".xml", v6.replace("XMLBIF version=\"0.6\"", "XMLBIF version=\"0.60\"")));
		assertEquals("[]", describe(io.getLoadWarnings()));
		// no version attribute: the namespace says the version
		io.load(write(".xml", v6.replace("XMLBIF version=\"0.6\"", "XMLBIF")));
		assertEquals("[]", describe(io.getLoadWarnings()));
		assertNull(new LoadWarning("x", "y").getNodeName());
	}
}
