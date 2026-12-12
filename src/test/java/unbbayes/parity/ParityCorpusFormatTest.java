package unbbayes.parity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The parity runner's own rules (issue #1321): the tolerance test, what a comparison reports,
 * which case files are refused, and the regenerated file text. A runner that passes everything
 * would make the corpus worthless, so each rule has a case that must fail.
 */
public class ParityCorpusFormatTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static JSONObject beliefs(double yes) {
		return new JSONObject().put("beliefs", new JSONObject().put("A", new JSONObject().put("yes", yes).put("no", 1 - yes)));
	}

	@Test
	public void testEqualNumbersAgree() {
		assertTrue(ParityCorpus.compare(beliefs(0.25), beliefs(0.25), 1e-9).isEmpty());
	}

	@Test
	public void testDifferenceAboveToleranceIsReported() {
		List<String> problems = ParityCorpus.compare(beliefs(0.25), beliefs(0.25 + 1e-8), 1e-9);
		assertEquals(problems.toString(), 2, problems.size()); // yes and no both moved
		assertTrue(problems.get(0), problems.get(0).startsWith("beliefs.A.no: expected 0.75"));
	}

	@Test
	public void testDifferenceWithinToleranceAgrees() {
		assertTrue(ParityCorpus.compare(beliefs(0.25), beliefs(0.25 + 5e-5), 1e-4).isEmpty());
	}

	/** Large numbers (expected utilities) are compared relatively: t * max(1, |e|). */
	@Test
	public void testLargeNumbersCompareRelatively() {
		JSONObject expected = new JSONObject().put("u", 1000.0);
		assertTrue(ParityCorpus.compare(expected, new JSONObject().put("u", 1000.0 + 5e-7), 1e-9).isEmpty());
		assertEquals(1, ParityCorpus.compare(expected, new JSONObject().put("u", 1000.0 + 2e-6), 1e-9).size());
	}

	@Test
	public void testMissingKeyIsReported() {
		List<String> problems = ParityCorpus.compare(beliefs(0.25), new JSONObject().put("beliefs", new JSONObject()), 1e-9);
		assertEquals(java.util.Collections.singletonList("beliefs.A: missing"), problems);
	}

	@Test
	public void testNonNumberNeverAgrees() {
		assertEquals(1, ParityCorpus.compare(new JSONObject().put("p", 0.5), new JSONObject().put("p", "NaN"), 1).size());
	}

	/** Keys only in the actual result are not checked: a hand case may check a few nodes. */
	@Test
	public void testExtraActualKeysAreIgnored() {
		JSONObject actual = beliefs(0.25);
		actual.getJSONObject("beliefs").put("B", new JSONObject().put("yes", 0.5));
		assertTrue(ParityCorpus.compare(beliefs(0.25), actual, 1e-9).isEmpty());
	}

	@Test
	public void testPrettyIsSortedAndCanonical() {
		JSONObject value = new JSONObject().put("b", 1.0).put("a", new JSONObject().put("y", 0.1).put("x", 5e-7));
		assertEquals("{\n\t\"a\": {\n\t\t\"x\": 5e-7,\n\t\t\"y\": 0.1\n\t},\n\t\"b\": 1\n}", ParityCorpus.pretty(value, ""));
	}

	@Test
	public void testValidCaseIsRead() throws Exception {
		File file = write("ok", valid("ok"));
		assertEquals("ok", ParityCorpus.read(file).getString("id"));
	}

	@Test
	public void testMisspeltKeyIsRefused() throws Exception {
		refused(valid("bad").put("tolerence", 1e-4), "unknown key \"tolerence\"");
	}

	@Test
	public void testWrongFormatIsRefused() throws Exception {
		refused(valid("bad").put("format", 2), "\"format\" must be 1");
	}

	@Test
	public void testIdMustBeFileName() throws Exception {
		refused(valid("other"), "\"id\" must be the file name");
	}

	@Test
	public void testMissingNetworkFileIsRefused() throws Exception {
		refused(valid("bad").put("network", "testdata/parity/networks/nowhere.net"), "no network file");
	}

	@Test
	public void testUnknownSourceIsRefused() throws Exception {
		refused(valid("bad").put("source", "guess"), "\"source\" must be one of");
	}

	@Test
	public void testEmptyBeliefsAreRefused() throws Exception {
		refused(valid("bad").put("expected", new JSONObject().put("beliefs", new JSONObject())), "at least one node");
	}

	@Test
	public void testNonPositiveToleranceIsRefused() throws Exception {
		refused(valid("bad").put("tolerance", 0), "\"tolerance\" must be a positive number");
	}

	/** A case that follows the format, on a network that is in the corpus. */
	private static JSONObject valid(String id) {
		return new JSONObject().put("format", 1).put("id", id).put("network", "testdata/parity/networks/two-components.net")
				.put("source", "hand").put("expected", beliefs(0.2));
	}

	private File write(String name, JSONObject spec) throws Exception {
		File file = new File(folder.getRoot(), name + ".json");
		Files.write(file.toPath(), spec.toString().getBytes(StandardCharsets.UTF_8));
		return file;
	}

	private void refused(JSONObject spec, String message) throws Exception {
		try {
			ParityCorpus.read(write("bad", spec));
			fail("accepted a case that should be refused: " + message);
		} catch (IllegalArgumentException expected) {
			assertTrue(expected.getMessage(), expected.getMessage().contains(message));
		}
	}
}
