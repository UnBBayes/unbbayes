package unbbayes.io;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static unbbayes.io.InfluenceDiagramRoundTripTest.resource;
import static unbbayes.io.InfluenceDiagramRoundTripTest.tempFile;

import java.io.File;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.junit.Test;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Quoted strings and the charset of the Netica .dne format (issue #111).
 * <br/><br/>
 * Netica (files saved by Netica 2.x to 7.x, see src/test/resources/testCases/dne/README.md)
 * writes {@code \"} for a quote, {@code \n} for a line break, a backslash at the end of a line to
 * continue a long string on the next line (whose indentation is not part of the string),
 * {@code \|} to end that indentation, and a non-ASCII character as a backslash and the two
 * hexadecimal digits of its Windows-1252 code (e.g. {@code \92} for a right single quotation mark).
 */
public class DneStringEscapeTest {

	/** A quote, a backslash and line breaks (LF and CRLF). */
	static final String SPECIAL = "say \"hi\" to C:\\temp\nnext line\r\nlast";

	/** {@link #SPECIAL} as it is read back: .dne has one kind of line break ({@code \n}). */
	static final String SPECIAL_READ = "say \"hi\" to C:\\temp\nnext line\nlast";

	/** Written by hand in the syntax of files saved by Netica. */
	static final String NETICA_STRINGS = "/testCases/dne/netica-strings.dne";

	static final Charset WINDOWS_1252 = Charset.forName("windows-1252");

	static ProbabilisticNetwork loadAsia() throws Exception {
		return (ProbabilisticNetwork) new NetIO().load(resource(DneRoundTripTest.ASIA));
	}

	static File save(ProbabilisticNetwork net) throws Exception {
		File saved = tempFile(".dne");
		new DneIO().save(saved, net);
		return saved;
	}

	static ProbabilisticNetwork load(File file) throws Exception {
		return new DneIO().load(file);
	}

	static File write(byte[] bytes) throws Exception {
		File file = tempFile(".dne");
		Files.write(file.toPath(), bytes);
		return file;
	}

	/** A node title with a quote, a backslash and line breaks survives a round trip. */
	@Test
	public void testTitleRoundTrip() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		net.getNode("X").setDescription(SPECIAL);
		net.getNode("A").setDescription("\"");
		net.getNode("S").setDescription("\\");
		net.getNode("T").setDescription("lone\rcarriage return");
		ProbabilisticNetwork reloaded = load(save(net));
		assertEquals(SPECIAL_READ, reloaded.getNode("X").getDescription());
		assertEquals("\"", reloaded.getNode("A").getDescription());
		assertEquals("\\", reloaded.getNode("S").getDescription());
		// a lone CR is a line break too (it was dropped, joining the lines)
		assertEquals("lone\ncarriage return", reloaded.getNode("T").getDescription());
		// the declarations after them are still read
		assertEquals(2, reloaded.getNode("E").getParents().size());
		assertEquals(8, reloaded.getNodes().size());
	}

	/**
	 * Non-ASCII characters of Windows-1252 are written as Netica writes them ({@code \XX}), so the
	 * file is ASCII; other characters (not in Windows-1252) are written in UTF-8.
	 */
	@Test
	public void testNonAsciiTitle() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		String latin = "A\u00e7\u00e3o \u00e9 \u2019x\u2019 \u20ac \u00a0";
		String other = "\u65e5\u672c \u03b1 \ud83d\ude00";
		net.getNode("X").setDescription(latin);
		net.getNode("D").setDescription(other);
		File saved = save(net);
		String text = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8);
		assertTrue(text, text.contains("title = \"A\\E7\\E3o \\E9 \\92x\\92 \\80 \\A0\";"));
		assertTrue(text, text.contains("title = \"" + other + "\";"));
		ProbabilisticNetwork reloaded = load(saved);
		assertEquals(latin, reloaded.getNode("X").getDescription());
		assertEquals(other, reloaded.getNode("D").getDescription());
	}

	/**
	 * State names that are not Netica identifiers are kept in "statetitles", escaped, and read back as
	 * the names of the states, with or without the "states" lines before them (#113).
	 */
	@Test
	public void testStateTitles() throws Exception {
		ProbabilisticNetwork net = loadAsia();
		net.getNode("X").setStateAt(SPECIAL, 0);
		net.getNode("X").setStateAt("\u00e9t\u00e9 \u2019", 1);
		net.getNode("B").setStateAt("back\\slash", 0);
		File saved = save(net);
		String text = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8);
		assertTrue(text, text.contains("statetitles = (\"say \\\"hi\\\" to C:\\\\temp\\nnext line\\nlast\", \"\\E9t\\E9 \\92\");"));
		File titlesOnly = write(text.replaceAll("\tstates = \\([^)]*\\);\\R(?=\tstatetitles)", "").getBytes(StandardCharsets.UTF_8));
		for (ProbabilisticNetwork reloaded : new ProbabilisticNetwork[] {load(saved), load(titlesOnly)}) {
			assertStateTitles(reloaded);
		}
	}

	static void assertStateTitles(ProbabilisticNetwork reloaded) {
		Node x = reloaded.getNode("X");
		assertEquals(2, x.getStatesSize());
		assertEquals(SPECIAL_READ, x.getStateAt(0));
		assertEquals("\u00e9t\u00e9 \u2019", x.getStateAt(1));
		assertEquals("back\\slash", reloaded.getNode("B").getStateAt(0));
		assertEquals("no", reloaded.getNode("B").getStateAt(1));
		assertEquals(8, reloaded.getNodes().size());
	}

	/** The strings of a file in the Netica syntax (continued lines, \|, \XX, quoted keywords). */
	@Test
	public void testNeticaStrings() throws Exception {
		assertNeticaStrings(resource(NETICA_STRINGS));
	}

	/** The same file with CRLF line breaks (as Netica writes on Windows). */
	@Test
	public void testNeticaStringsCrlf() throws Exception {
		String text = new String(Files.readAllBytes(resource(NETICA_STRINGS).toPath()), StandardCharsets.US_ASCII)
				.replace("\r\n", "\n").replace("\n", "\r\n");
		assertNeticaStrings(write(text.getBytes(StandardCharsets.US_ASCII)));
	}

	static void assertNeticaStrings(File file) throws Exception {
		ProbabilisticNetwork net = load(file);
		assertEquals("Strings", net.getName());
		assertEquals(2, net.getNodes().size());
		Node a = net.getNode("A");
		assertEquals("First line\n  indented second line, continued on the next line", a.getDescription());
		assertEquals(2, a.getStatesSize());
		assertEquals("Yes, \"really\"", a.getStateAt(0));
		assertEquals(100, (int) a.getPosition().getX());
		Node b = net.getNode("B");
		assertEquals("Caf\u00e9 \u201cquoted\u201d C:\\x \"y\"", b.getDescription());
		assertEquals(3, b.getStatesSize());
		assertEquals("Don\u2019t \"know\"", b.getStateAt(0));
		assertEquals("C:\\temp\nnext", b.getStateAt(1));
		assertEquals("caf\u00e9\u00a0\u20ac", b.getStateAt(2));
		assertEquals(1, b.getParents().size());
		assertEquals(200, (int) b.getPosition().getX());
	}

	/**
	 * Files with non-ASCII bytes: UTF-8 (e.g. written by UnBBayes with a UTF-8 default charset) or,
	 * when they are not valid UTF-8, Windows-1252 (e.g. Netica, or UnBBayes on Windows before #111).
	 */
	@Test
	public void testRawNonAsciiBytes() throws Exception {
		String text = new String(Files.readAllBytes(resource(NETICA_STRINGS).toPath()), StandardCharsets.US_ASCII)
				.replace("title = \"Caf\\E9 \\93quoted\\94", "title = \"Caf\u00e9 \u201cquoted\u201d");
		String expected = "Caf\u00e9 \u201cquoted\u201d C:\\x \"y\"";
		assertEquals(expected, load(write(text.getBytes(StandardCharsets.UTF_8))).getNode("B").getDescription());
		assertEquals(expected, load(write(text.getBytes(WINDOWS_1252))).getNode("B").getDescription());
	}

	/**
	 * Files without quotes, backslashes, line breaks or non-ASCII characters in their strings are
	 * written byte for byte as before #111: the expected files were written by the writer of #85 (PR #90).
	 */
	@Test
	public void testFilesWithoutSpecialCharactersAreUnchanged() throws Exception {
		assertSavedAs(loadAsia(), "/testCases/dne/asia-saved-before-111.dne");
		assertSavedAs(load(resource(DneRoundTripTest.ID_DNE)), "/testCases/dne/oil-wildcatter-saved-before-111.dne");
		assertSavedAs(load(resource(DneRoundTripTest.NETICA_FILE)), "/testCases/dne/Threat_Assessment-saved-before-111.dne");
	}

	static void assertSavedAs(ProbabilisticNetwork net, String expectedFile) throws Exception {
		File saved = save(net);
		// the writer uses the platform line separator; the expected files may be checked out with CRLF
		String actual = new String(Files.readAllBytes(saved.toPath()), StandardCharsets.UTF_8)
				.replace(System.lineSeparator(), "\n");
		String expected = new String(Files.readAllBytes(resource(expectedFile).toPath()), StandardCharsets.UTF_8)
				.replace("\r\n", "\n");
		assertEquals(expectedFile, expected, actual);
	}
}
