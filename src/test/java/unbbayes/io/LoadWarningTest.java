package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ExplanationPhrase;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.id.DecisionNode;

/**
 * Non-fatal load warnings (issue #116): {@link DneIO} and {@link NetIO} load these files, and
 * report what they ignored or repaired through {@link BaseIO#getLoadWarnings()}.
 */
public class LoadWarningTest {

	static String describe(List<LoadWarning> warnings) {
		List<String> codes = new ArrayList<String>();
		for (LoadWarning warning : warnings) {
			codes.add(warning.getCode() + "/" + warning.getNodeName());
		}
		return codes.toString();
	}

	static File write(String suffix, String content) throws Exception {
		File file = tempFile(suffix);
		Files.write(file.toPath(), content.getBytes(StandardCharsets.ISO_8859_1));
		return file;
	}

	static String text(String fixture) throws Exception {
		return new String(Files.readAllBytes(resource(fixture).toPath()), StandardCharsets.ISO_8859_1);
	}

	/** The "user" blocks of two nodes give one warning, naming both nodes. */
	@Test
	public void testDneUserBlocks() throws Exception {
		DneIO io = new DneIO();
		io.load(resource(DneConstructsTest.USER_BLOCK));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.block.ignored/null]", describe(warnings));
		String message = warnings.get(0).getMessage();
		assertTrue(message, message.contains("user-defined fields (\"user\" blocks)"));
		assertTrue(message, message.contains("2 nodes: A, B"));
	}

	/** Titles that are not unique are reported; titles that name the states are not. */
	@Test
	public void testDneDuplicateStateTitles() throws Exception {
		DneIO io = new DneIO();
		io.load(resource(DneConstructsTest.STATE_TITLES));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.stateTitles.duplicate/C]", describe(warnings));
		String message = warnings.get(0).getMessage();
		assertTrue(message, message.contains("not unique (Same, Same)"));
	}

	/**
	 * "states" and "statetitles" of different sizes: the titles are ignored, with a warning. One
	 * title for two states does not make the node a constant node.
	 */
	@Test
	public void testDneMismatchedStateTitles() throws Exception {
		for (String titles : new String[] {"(\"Visited\")", "(\"Visited\", \"not visited\", \"other\")"}) {
			String text = text(DneConstructsTest.STATE_TITLES)
					.replace("statetitles = (\"Visited\", \"not visited\");", "statetitles = " + titles + ";");
			DneIO io = new DneIO();
			ProbabilisticNetwork net = io.load(write(".dne", text));
			assertEquals("[visited, not_visited]", net.getNode("A").getStatesCopy().toString());
			assertEquals("0.4 0.6", DneConstructsTest.values(net.getNode("A")));
			assertEquals("0.2 0.3 0.5 0.6 0.3 0.1", DneConstructsTest.values(net.getNode("B")));
			List<LoadWarning> warnings = io.getLoadWarnings();
			assertEquals(titles, "[dne.stateTitles.mismatch/A, dne.stateTitles.duplicate/C]", describe(warnings));
			String message = warnings.get(0).getMessage();
			int count = titles.split(",").length;
			assertTrue(message, message.contains("Node A has 2 states and " + count + " state titles"));
		}
	}

	/**
	 * The policy of a decision node of a network solved by Netica ("functable") is ignored with a
	 * warning; its expected utilities ("belief") are ignored without one.
	 */
	@Test
	public void testDneSolvedDecisionPolicy() throws Exception {
		String unsolved = text("/testCases/dne/oil-wildcatter.dne");
		String solved = unsolved.replace("\tstates = (yes, no);\n\tparents = ();\n\ttitle = \"Seismic test?\";",
				"\tstates = (yes, no);\n\tparents = ();\n\tfunctable = \n\t\t  (yes);\n"
				+ "\tbelief = (22.5, 20);\n\ttitle = \"Seismic test?\";");
		assertTrue("fixture changed", !solved.equals(unsolved));
		DneIO io = new DneIO();
		ProbabilisticNetwork net = io.load(write(".dne", solved));
		assertTrue(net.getNode("Test") instanceof DecisionNode);
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[dne.decisionPolicy.ignored/Test]", describe(warnings));
		assertTrue(warnings.get(0).getMessage(), warnings.get(0).getMessage().contains("\"functable\""));

		// the same instance: warnings are those of the last load only
		io.load(write(".dne", unsolved));
		assertEquals("[]", describe(io.getLoadWarnings()));
	}

	/** Files without these constructs (and files UnBBayes writes) load without warnings. */
	@Test
	public void testNoWarnings() throws Exception {
		DneIO dne = new DneIO();
		ProbabilisticNetwork net = dne.load(resource("/testCases/dne/Threat_Assessment.dne"));
		assertEquals("[]", describe(dne.getLoadWarnings()));
		File saved = tempFile(".dne");
		dne.save(saved, net);
		dne.load(saved);
		assertEquals("[]", describe(dne.getLoadWarnings()));

		NetIO netIO = new NetIO();
		netIO.load(resource(NetHierarchyLabelTest.ASIA));
		assertEquals("[]", describe(netIO.getLoadWarnings()));
		netIO.load(resource(InfluenceDiagramRoundTripTest.FIXTURE));
		assertEquals("[]", describe(netIO.getLoadWarnings()));
	}

	/** The labels of an older SSBN file repaired by NetIO (#103) give one warning. */
	@Test
	public void testNetRepairedSsbnLabels() throws Exception {
		NetIO io = new NetIO();
		io.load(resource(NetHierarchyLabelTest.SSBN_NET));
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[net.hierarchyLabels.repaired/null]", describe(warnings));
		String message = warnings.get(0).getMessage();
		assertTrue(message, message.contains("labels were read as folders and repaired"));
		assertTrue(message, message.contains("AreRelated(member3,person3)"));

		// saved by this version: escaped, no warning
		File saved = tempFile(".net");
		io.save(saved, io.load(resource(NetHierarchyLabelTest.SSBN_NET)));
		io.load(saved);
		assertEquals("[]", describe(io.getLoadWarnings()));
	}

	/**
	 * An explanation phrase of an older file with an unescaped quote (#109) is cut at the quote,
	 * with a warning that shows what was lost.
	 */
	@Test
	public void testNetUnescapedQuoteInExplanationPhrase() throws Exception {
		String content = String.join("\n",
				"net",
				"{",
				"}",
				"node A",
				"{",
				"     label = \"A\";",
				"     position = (10 10);",
				"     states = (\"yes\" \"no\");",
				"     %descricao \"The description\"",
				"     %frase \"A\" \"0\" \"He said \"hi\" today\"",
				"     %frase \"B\" \"1\" \"Fine\"",
				"}",
				"potential (A)",
				"{",
				" data = ( 0.5 0.5 );",
				"}",
				"");
		NetIO io = new NetIO();
		ProbabilisticNetwork net = (ProbabilisticNetwork) io.load(write(".net", content));
		Node a = net.getNode("A");
		assertEquals("The description", a.getExplanationDescription());
		ExplanationPhrase phrase = a.getExplanationPhrase("A");
		assertEquals("He said ", phrase.getPhrase());
		assertEquals("Fine", a.getExplanationPhrase("B").getPhrase());
		List<LoadWarning> warnings = io.getLoadWarnings();
		assertEquals("[net.unescapedQuote/A]", describe(warnings));
		String message = warnings.get(0).getMessage();
		assertTrue(message, message.contains("explanation phrase for A of node A"));
		assertTrue(message, message.contains("only \"He said \" was read"));
		assertTrue(message, message.endsWith("hi\" today\""));
	}

	/** The delegator returns the warnings of the reader it used; other readers report none. */
	@Test
	public void testDelegatorAndDefault() throws Exception {
		FileExtensionIODelegator delegator = FileExtensionIODelegator.newInstance();
		delegator.getDelegators().add(new NetIO());
		delegator.getDelegators().add(new DneIO());
		assertEquals("[]", describe(delegator.getLoadWarnings()));
		delegator.load(resource(DneConstructsTest.STATE_TITLES));
		assertEquals("[dne.stateTitles.duplicate/C]", describe(delegator.getLoadWarnings()));
		delegator.load(resource(NetHierarchyLabelTest.ASIA));
		assertEquals("[]", describe(delegator.getLoadWarnings()));

		assertEquals("[]", describe(new XMLBIFIO().getLoadWarnings()));
	}

	/** The value class. */
	@Test
	public void testLoadWarning() throws Exception {
		LoadWarning warning = new LoadWarning("x.y", "Message", "N", 12);
		assertEquals("l.12: Message", warning.toString());
		assertEquals("N", warning.getNodeName());
		warning = new LoadWarning("x.y", "Message");
		assertEquals("Message", warning.toString());
		assertNull(warning.getNodeName());
		assertEquals(0, warning.getLine());
		try {
			new LoadWarning(null, "Message");
			fail();
		} catch (IllegalArgumentException expected) {
		}
	}
}
