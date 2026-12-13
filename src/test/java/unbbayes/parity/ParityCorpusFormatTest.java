package unbbayes.parity;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.List;

import org.json.JSONArray;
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

	/** {@code expect} may be an array: one entry per action checked. */
	@Test
	public void testExpectArrayIsRead() throws Exception {
		JSONObject spec = valid("ok").put("expect", new JSONArray().put(query(0.2))
				.put(new JSONObject().put("action", "expected_utilities").put("expectedUtilities",
						new JSONObject().put("D", new JSONObject().put("go", 10.0)))));
		assertEquals(2, ParityCorpus.expects(ParityCorpus.read(write("ok", spec))).size());
	}

	@Test
	public void testRecordedDropsActionArgsAndTolerance() {
		JSONObject entry = query(0.2).put("args", new JSONObject()).put("tolerance", 1e-4);
		assertEquals(new java.util.TreeSet<String>(java.util.Arrays.asList("beliefs", "probabilityOfEvidence")),
				new java.util.TreeSet<String>(ParityCorpus.recorded(entry.put("probabilityOfEvidence", 1)).keySet()));
	}

	/** Regenerating keeps action, args, tolerance and the array form, and replaces the numbers. */
	@Test
	public void testWithResultsKeepsTheShape() throws Exception {
		JSONObject spec = valid("ok").put("expect", new JSONArray().put(query(0.2).put("tolerance", 1e-4)));
		JSONObject result = new JSONObject().put("beliefs", new JSONObject().put("Rain", new JSONObject().put("yes", 0.5)))
				.put("probabilityOfEvidence", 1);
		JSONObject written = new JSONObject(ParityCorpus.withResults(spec, java.util.Collections.singletonList(result)));
		JSONObject entry = written.getJSONArray("expect").getJSONObject(0);
		assertEquals("query", entry.getString("action"));
		assertEquals(1e-4, entry.getDouble("tolerance"), 0);
		assertEquals(0.5, entry.getJSONObject("beliefs").getJSONObject("Rain").getDouble("yes"), 0);
		assertEquals(1, entry.getInt("probabilityOfEvidence"));
	}

	@Test
	public void testMisspeltKeyIsRefused() throws Exception {
		refused(valid("bad").put("opps", new JSONArray()), "unknown key \"opps\"");
	}

	@Test
	public void testOldEvidenceKeyIsRefused() throws Exception {
		refused(valid("bad").put("evidence", new JSONObject()), "unknown key \"evidence\"");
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
	public void testOpsMustBeAnArrayOfSteps() throws Exception {
		refused(valid("bad").put("ops", new JSONObject()), "\"ops\" must be an array");
		refused(valid("bad").put("ops", new JSONArray().put(new JSONObject().put("args", new JSONObject()))),
				"ops[0]: \"action\" is required");
		refused(valid("bad").put("ops", new JSONArray().put(new JSONObject().put("action", "query").put("arg", 1))),
				"ops[0]: unknown key \"arg\"");
	}

	/** ops change the session only: a step that writes a file or leaves the batch is refused. */
	@Test
	public void testWritingOrReplacingActionsAreRefusedInOps() throws Exception {
		for (String action : ParityCorpus.REFUSED_OPS) {
			JSONObject step = new JSONObject().put("action", action).put("args", new JSONObject().put("path", "x.net"));
			refused(valid("bad").put("ops", new JSONArray().put(step)), action + " is not allowed: ops change the session only");
		}
	}

	@Test
	public void testUnknownOpsActionIsRefused() throws Exception {
		refused(valid("bad").put("ops", new JSONArray().put(new JSONObject().put("action", "delete_everything"))),
				"unknown action delete_everything");
	}

	/**
	 * Every registered action is classified as session-only or refused, so an action added to the
	 * registry later (one that might write) can't be used in ops until someone decides which it is.
	 */
	@Test
	public void testEveryRegisteredActionIsClassified() {
		java.util.Set<String> registered = new java.util.TreeSet<String>();
		for (unbbayes.actions.Action action : unbbayes.actions.ActionRegistry.standard().getActions()) {
			registered.add(action.getName());
		}
		java.util.Set<String> classified = new java.util.TreeSet<String>(ParityCorpus.SESSION_ONLY);
		classified.addAll(ParityCorpus.REFUSED_OPS);
		assertEquals("ParityCorpus.SESSION_ONLY + REFUSED_OPS", registered, classified);
	}

	@Test
	public void testExpectIsRequired() throws Exception {
		JSONObject spec = valid("bad");
		spec.remove("expect");
		refused(spec, "\"expect\" is required");
		refused(valid("bad").put("expect", new JSONArray()), "non-empty array");
	}

	@Test
	public void testUnknownExpectActionIsRefused() throws Exception {
		refused(valid("bad").put("expect", query(0.2).put("action", "get_cpt")), "\"action\" must be one of");
	}

	@Test
	public void testResultKeyOfAnotherActionIsRefused() throws Exception {
		refused(valid("bad").put("expect", query(0.2).put("expectedUtilities", new JSONObject())),
				"unknown key \"expectedUtilities\" for query");
	}

	@Test
	public void testEmptyBeliefsAreRefused() throws Exception {
		refused(valid("bad").put("expect", query(0.2).put("beliefs", new JSONObject())), "\"beliefs\" needs at least one entry");
	}

	@Test
	public void testNonPositiveToleranceIsRefused() throws Exception {
		refused(valid("bad").put("expect", query(0.2).put("tolerance", 0)), "\"tolerance\" must be a positive number");
	}

	/**
	 * The README is the contract the REST and Python runners follow, so its key tables must list
	 * exactly the keys this runner accepts: top-level keys, {@code expect} entries'
	 * keys and their result keys.
	 */
	@Test
	public void testReadmeListsExactlyTheAcceptedKeys() throws Exception {
		File readme = new File(ParityCorpus.directory(), "README.md");
		java.util.Set<String> documented = new java.util.TreeSet<String>();
		java.util.regex.Matcher row = java.util.regex.Pattern.compile("(?m)^\\| `([A-Za-z]+)` \\|")
				.matcher(new String(Files.readAllBytes(readme.toPath()), StandardCharsets.UTF_8));
		while (row.find()) {
			documented.add(row.group(1));
		}
		java.util.Set<String> accepted = new java.util.TreeSet<String>(ParityCorpus.KEYS);
		accepted.addAll(ParityCorpus.EXPECT_KEYS);
		for (java.util.List<String> results : ParityCorpus.RESULTS.values()) {
			accepted.addAll(results);
		}
		assertEquals("keys in the README's tables", accepted, documented);
		assertTrue("README states the format version", new String(Files.readAllBytes(readme.toPath()), StandardCharsets.UTF_8)
				.contains("format version " + ParityCorpus.FORMAT));
	}

	/** One query entry checking Rain. */
	private static JSONObject query(double yes) {
		return new JSONObject().put("action", "query")
				.put("beliefs", new JSONObject().put("Rain", new JSONObject().put("yes", yes).put("no", 1 - yes)));
	}

	/** A case that follows the format, on a network that is in the corpus. */
	private static JSONObject valid(String id) {
		return new JSONObject().put("format", 1).put("id", id).put("network", "testdata/parity/networks/two-components.net")
				.put("source", "hand").put("ops", new JSONArray().put(new JSONObject().put("action", "set_evidence")
						.put("args", new JSONObject().put("evidence", new JSONObject().put("Wet", "yes")))))
				.put("expect", query(0.2));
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
