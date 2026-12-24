package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.io.IOException;
import java.util.Collections;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Assume;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of provenance on tables and of set_cpt_from_counts (issue #735): the table and row
 * forms, validation, undo, layout changes, counts with and without a prior, and the side file
 * that save_network writes and open_network reads.
 */
public class ProvenanceTest extends ActionTestSupport {

	private static final double EPS = 1e-6;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The node's entry in describe_network. */
	private JSONObject described(String node) {
		JSONArray nodes = ok("describe_network", null).getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).getString("name").equals(node)) {
				return nodes.getJSONObject(i);
			}
		}
		throw new AssertionError("no node " + node);
	}

	/** Today's calls and results are unchanged: no provenance anywhere. */
	@Test
	public void setCptWithoutProvenanceReportsNone() {
		buildDiseaseTest();
		JSONObject cpt = ok("get_cpt", "{'node': 'Test'}");
		assertFalse(cpt.toString(), cpt.has("provenance"));
		assertFalse(cpt.getJSONArray("rows").getJSONObject(0).has("provenance"));
		assertFalse(described("Test").has("provenance"));
	}

	/** A source for the whole table, with a reference and a range for the first state. */
	@Test
	public void tableProvenance() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
				+ "'reference': 'https://example.org/prevalence', 'range': [0.005, 0.02]}");
		JSONObject provenance = ok("get_cpt", "{'node': 'Disease'}").getJSONObject("provenance");
		assertEquals("literature", provenance.getString("source"));
		assertEquals("https://example.org/prevalence", provenance.getString("reference"));
		assertEquals(0.005, provenance.getJSONArray("range").getDouble(0), EPS);
		assertEquals(1, described("Disease").getJSONObject("provenance").getInt("literature"));
	}

	/** Rows override the table, and inherit its source when they only add a range or reference. */
	@Test
	public void rowProvenanceOverridesTheTable() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'llm', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'source': 'literature', "
				+ "'reference': 'doi:10.1000/182', 'range': [[0.85, 0.95], [0.05, 0.15]]},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95], 'range': [0.01, 0.1]}]}");
		JSONObject cpt = ok("get_cpt", "{'node': 'Test'}");
		assertEquals("llm", cpt.getJSONObject("provenance").getString("source"));
		JSONObject yes = cpt.getJSONArray("rows").getJSONObject(0).getJSONObject("provenance");
		assertEquals("literature", yes.getString("source"));
		assertEquals("doi:10.1000/182", yes.getString("reference"));
		assertEquals(2, yes.getJSONArray("range").length());
		JSONObject no = cpt.getJSONArray("rows").getJSONObject(1).getJSONObject("provenance");
		assertEquals("llm", no.getString("source"));
		assertEquals(0.1, no.getJSONArray("range").getDouble(1), EPS);
		JSONObject summary = described("Test").getJSONObject("provenance");
		assertEquals(1, summary.getInt("literature"));
		assertEquals(1, summary.getInt("llm"));
	}

	/** Unknown sources, a reference without a source and malformed or violated ranges are refused. */
	@Test
	public void invalidProvenanceIsRefused() {
		buildDiseaseTest();
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt",
				"{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'rumour'}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt",
				"{'node': 'Disease', 'probabilities': [0.01, 0.99], 'reference': 'a book'}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt",
				"{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'llm', 'range': [0.3, 0.2]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt",
				"{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'llm', 'range': [[0, 0.1]]}");
		ActionException outside = fails(ActionException.INVALID_TABLE, "set_cpt",
				"{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'llm', 'range': [0.05, 0.1]}");
		assertTrue(outside.getMessage(), outside.getMessage().contains("outside its range"));
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt", "{'node': 'Test', 'rows': ["
				+ "{'given': {'Disease': 'yes'}, 'probabilities': [0.9, 0.1], 'reference': 'no source'},"
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.05, 0.95]}]}");
		// nothing was changed by the refused calls
		assertFalse(ok("get_cpt", "{'node': 'Disease'}").has("provenance"));
	}

	/** A range is checked after normalising. */
	@Test
	public void rangeIsCheckedAfterNormalising() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [1, 99], 'normalize': true, 'source': 'data', "
				+ "'range': [0.009, 0.011]}");
	}

	/** New numbers without a source drop the old source; undo and redo bring each back. */
	@Test
	public void undoAndRedoRestoreProvenance() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.02, 0.98], 'source': 'user'}");
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.03, 0.97]}");
		assertFalse(ok("get_cpt", "{'node': 'Disease'}").has("provenance"));
		ok("undo", null);
		JSONObject back = ok("get_cpt", "{'node': 'Disease'}");
		assertEquals("user", back.getJSONObject("provenance").getString("source"));
		assertEquals(0.02, back.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		ok("undo", null);
		assertFalse(ok("get_cpt", "{'node': 'Disease'}").has("provenance"));
		ok("redo", null);
		assertEquals("user", ok("get_cpt", "{'node': 'Disease'}").getJSONObject("provenance").getString("source"));
		assertEquals("Edit Table", session.getUndoName());
	}

	/** An arc changes what the rows mean: provenance is hidden, and comes back on undo. */
	@Test
	public void layoutChangeHidesProvenanceUntilUndone() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("add_node", "{'name': 'Age', 'states': ['young', 'old']}");
		ok("add_edge", "{'from': 'Age', 'to': 'Test'}");
		assertFalse(ok("get_cpt", "{'node': 'Test'}").has("provenance"));
		assertFalse(described("Test").has("provenance"));
		ok("undo", null);
		assertEquals("literature", ok("get_cpt", "{'node': 'Test'}").getJSONObject("provenance").getString("source"));
	}

	/** Counts become relative frequencies, with the counts behind each row recorded. */
	@Test
	public void tableFromCounts() {
		buildDiseaseTest();
		JSONObject data = ok("set_cpt_from_counts", "{'node': 'Test', 'reference': 'SELECT d, t, COUNT(*) GROUP BY d, t', "
				+ "'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'positive', 'count': 45},"
				+ "{'given': {'Disease': 'yes'}, 'state': 'negative', 'count': 5},"
				+ "{'given': {'Disease': 'no'}, 'state': 'positive', 'count': 10},"
				+ "{'given': {'Disease': 'no'}, 'state': 'positive', 'count': 10},"
				+ "{'given': {'Disease': 'no'}, 'state': 'negative', 'count': 380}]}");
		JSONArray rows = data.getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		// repeated pairs are added up: 20 of 400
		assertEquals(0.05, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(450, data.getDouble("countTotal"), EPS);
		assertEquals(0, data.getJSONArray("rowsWithoutCounts").length());
		assertEquals("data", data.getJSONObject("provenance").getString("source"));
		JSONObject second = rows.getJSONObject(1).getJSONObject("provenance");
		assertEquals(20, second.getJSONObject("counts").getDouble("positive"), EPS);
		assertEquals(400, second.getDouble("total"), EPS);
		assertTrue(second.getString("reference").startsWith("SELECT"));
		assertEquals(2, described("Test").getJSONObject("provenance").getInt("data"));
		assertEquals("Edit Table", session.getUndoName());
	}

	/** A prior weight spreads pseudo-cases as the current table; unseen states keep a chance. */
	@Test
	public void priorWeightSpreadsTheCurrentTable() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'llm', 'probabilities': [[0.8, 0.2], [0.1, 0.9]]}");
		JSONObject data = ok("set_cpt_from_counts", "{'node': 'Test', 'prior_weight': 10, 'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'positive', 'count': 10},"
				+ "{'given': {'Disease': 'no'}, 'state': 'negative', 'count': 30}]}");
		JSONArray rows = data.getJSONArray("rows");
		// (10 + 10 * 0.8) / 20 = 0.9; (0 + 10 * 0.1) / 40 = 0.025
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0.025, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(0, data.getInt("zeroProbabilities"));
		JSONObject first = rows.getJSONObject(0).getJSONObject("provenance");
		assertEquals(10, first.getDouble("priorWeight"), EPS);
		assertEquals("llm", first.getString("priorSource"));
	}

	/** Rows without counts keep their numbers and source, and are reported; zeros are warned about. */
	@Test
	public void rowsWithoutCountsAreReported() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ActionResult result = actions.run(session, "set_cpt_from_counts", json("{'node': 'Test', 'counts': ["
				+ "{'given': {'Disease': 'no'}, 'state': 'negative', 'count': 30}]}"));
		assertTrue(result.toString(), result.isOk());
		JSONObject data = result.getData();
		JSONArray without = data.getJSONArray("rowsWithoutCounts");
		assertEquals(1, without.length());
		assertEquals("yes", without.getJSONObject(0).getString("Disease"));
		JSONArray rows = data.getJSONArray("rows");
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals("literature", rows.getJSONObject(0).getJSONObject("provenance").getString("source"));
		assertEquals(0.0, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals(1, data.getInt("zeroProbabilities"));
		assertTrue(result.getSummary(), result.getSummary().contains("no counts"));
		assertTrue(result.getSummary(), result.getSummary().contains("prior_weight"));
	}

	/** A default table stays flagged while rows without counts still hold the default numbers. */
	@Test
	public void defaultTableWithMissingRowsStaysFlagged() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Disease', 'to': 'Fever'}");
		JSONObject data = ok("set_cpt_from_counts", "{'node': 'Fever', 'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'yes', 'count': 3},"
				+ "{'given': {'Disease': 'yes'}, 'state': 'no', 'count': 1}]}");
		assertTrue(data.getBoolean("defaultTable"));
		assertTrue(data.getJSONArray("rows").getJSONObject(1).isNull("provenance"));
		JSONObject summary = described("Fever").getJSONObject("provenance");
		assertEquals(1, summary.getInt("data"));
		assertEquals(1, summary.getInt("none"));
		ok("set_cpt_from_counts", "{'node': 'Fever', 'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'yes', 'count': 3},"
				+ "{'given': {'Disease': 'no'}, 'state': 'no', 'count': 1}]}");
		assertFalse(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
	}

	/** Bad counts are refused with the error codes of set_cpt. */
	@Test
	public void invalidCountsAreRefused() {
		buildDiseaseTest();
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt_from_counts", "{'node': 'Test'}");
		fails(ActionException.UNKNOWN_STATE, "set_cpt_from_counts",
				"{'node': 'Test', 'counts': [{'given': {'Disease': 'yes'}, 'state': 'maybe', 'count': 1}]}");
		fails(ActionException.UNKNOWN_STATE, "set_cpt_from_counts",
				"{'node': 'Test', 'counts': [{'given': {'Disease': 'perhaps'}, 'state': 'positive', 'count': 1}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt_from_counts",
				"{'node': 'Test', 'counts': [{'state': 'positive', 'count': 1}]}");
		fails(ActionException.INVALID_TABLE, "set_cpt_from_counts",
				"{'node': 'Test', 'counts': [{'given': {'Disease': 'yes'}, 'state': 'positive', 'count': -1}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_cpt_from_counts",
				"{'node': 'Test', 'prior_weight': -2, 'counts': []}");
		fails(ActionException.UNKNOWN_NODE, "set_cpt_from_counts", "{'node': 'Nope', 'counts': []}");
	}

	/** Saving writes the side file; opening it again gives back every entry, for .net and .xml. */
	@Test
	public void provenanceSurvivesSaveAndOpen() throws Exception {
		for (String extension : new String[] { ".net", ".xml" }) {
			buildDiseaseTest();
			ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'literature', "
					+ "'reference': 'doi:10.1000/182', 'range': [0.005, 0.02]}");
			ok("set_cpt_from_counts", "{'node': 'Test', 'reference': 'SELECT 1', 'counts': ["
					+ "{'given': {'Disease': 'yes'}, 'state': 'positive', 'count': 9},"
					+ "{'given': {'Disease': 'yes'}, 'state': 'negative', 'count': 1}]}");
			JSONObject disease = ok("get_cpt", "{'node': 'Disease'}");
			JSONObject test = ok("get_cpt", "{'node': 'Test'}");
			File file = new File(folder.getRoot(), "disease" + extension);
			JSONObject saved = ok("save_network", "{'path': '" + file.getPath() + "'}");
			File side = new File(file.getPath() + ".provenance.json");
			assertEquals(side.getName(), new File(saved.getString("provenanceFile")).getName());
			assertTrue(side.isFile());

			NetworkSession fresh = new NetworkSession();
			ActionResult opened = actions.run(fresh, "open_network", json("{'path': '" + file.getPath() + "'}"));
			assertTrue(opened.toString(), opened.isOk());
			assertEquals(side.getName(), new File(opened.getData().getString("provenanceFile")).getName());
			JSONObject diseaseBack = actions.run(fresh, "get_cpt", json("{'node': 'Disease'}")).getData();
			JSONObject testBack = actions.run(fresh, "get_cpt", json("{'node': 'Test'}")).getData();
			assertEquals(disease.getJSONObject("provenance").toString(), diseaseBack.getJSONObject("provenance").toString());
			assertEquals(test.getJSONObject("provenance").toString(), testBack.getJSONObject("provenance").toString());
			for (int r = 0; r < 2; r++) {
				Object before = test.getJSONArray("rows").getJSONObject(r).get("provenance");
				Object after = testBack.getJSONArray("rows").getJSONObject(r).get("provenance");
				assertEquals(extension + " row " + r, before.toString(), after.toString());
			}
			assertTrue(testBack.getJSONArray("rows").getJSONObject(1).isNull("provenance"));
		}
	}

	/** A save with no provenance removes the side file of an earlier save, which would be stale. */
	@Test
	public void saveWithoutProvenanceRemovesAStaleSideFile() throws Exception {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'user'}");
		File file = new File(folder.getRoot(), "d.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		File side = Provenance.sideFile(file);
		assertTrue(side.isFile());
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.02, 0.98]}");
		JSONObject saved = ok("save_network", null);
		assertTrue(saved.isNull("provenanceFile"));
		assertFalse(side.exists());
	}

	/** A broken or mismatched side file never stops the network from opening; it is reported. */
	@Test
	public void badSideFileIsReportedNotFatal() throws Exception {
		buildDiseaseTest();
		File file = new File(folder.getRoot(), "d.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		File side = Provenance.sideFile(file);

		Files.write(side.toPath(), "{not json".getBytes(StandardCharsets.UTF_8));
		JSONObject opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertTrue(opened.getJSONArray("warnings").toString(), opened.getJSONArray("warnings").toString().contains("provenance"));

		JSONObject doc = new JSONObject().put("format", Provenance.FORMAT).put("version", 1).put("nodes",
				new JSONObject()
						.put("Ghost", new JSONObject().put("provenance", new JSONObject().put("source", "llm")))
						.put("Test", new JSONObject().put("provenance", new JSONObject().put("source", "user"))
								.put("rows", new JSONArray().put(new JSONObject()
										.put("given", new JSONObject().put("Disease", "maybe"))
										.put("provenance", new JSONObject().put("source", "data"))))));
		Files.write(side.toPath(), doc.toString().getBytes(StandardCharsets.UTF_8));
		opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		String warnings = opened.getJSONArray("warnings").toString();
		assertTrue(warnings, warnings.contains("Ghost"));
		assertTrue(warnings, warnings.contains("maybe"));
		// what fits is still read
		JSONObject test = ok("get_cpt", "{'node': 'Test'}");
		assertNotNull(test.optJSONObject("provenance"));
		assertEquals("user", test.getJSONObject("provenance").getString("source"));
	}

	/** Without a side file, opening behaves as before. */
	@Test
	public void noSideFileNoProvenance() throws Exception {
		buildDiseaseTest();
		File file = new File(folder.getRoot(), "plain.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		assertFalse(Provenance.sideFile(file).exists());
		JSONObject opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertTrue(opened.isNull("provenanceFile"));
		assertFalse(ok("get_cpt", "{'node': 'Test'}").has("provenance"));
	}

	/** A partial set_cpt changes the source of the rows given only; one undo takes it all back. */
	@Test
	public void partialSetKeepsOtherRowsSources() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("set_cpt", "{'node': 'Test', 'partial': true, 'rows': ["
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.08, 0.92], 'source': 'user'}]}");
		JSONArray rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals("literature", rows.getJSONObject(0).getJSONObject("provenance").getString("source"));
		assertEquals("user", rows.getJSONObject(1).getJSONObject("provenance").getString("source"));
		// a partial set without a source: that row loses its source, the other keeps its own
		ok("set_cpt", "{'node': 'Test', 'partial': true, 'rows': ["
				+ "{'given': {'Disease': 'no'}, 'probabilities': [0.07, 0.93]}]}");
		rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals("literature", rows.getJSONObject(0).getJSONObject("provenance").getString("source"));
		assertTrue(rows.getJSONObject(1).isNull("provenance"));
		ok("undo", null);
		rows = ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows");
		assertEquals("user", rows.getJSONObject(1).getJSONObject("provenance").getString("source"));
		assertEquals(0.08, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), EPS);
	}

	/** set_cpt_noisy_or writes numbers without a source, so it drops the old one; undo brings it back. */
	@Test
	public void noisyOrDropsProvenanceAndUndoRestoresIt() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'data', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("set_cpt_noisy_or", "{'node': 'Test', 'state': 'positive', 'leak': 0.05, "
				+ "'causes': [{'parent': 'Disease', 'state': 'yes', 'probability': 0.8}]}");
		assertFalse(ok("get_cpt", "{'node': 'Test'}").has("provenance"));
		ok("undo", null);
		JSONObject back = ok("get_cpt", "{'node': 'Test'}");
		assertEquals("data", back.getJSONObject("provenance").getString("source"));
		assertEquals(0.9, back.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
	}

	/**
	 * One undo step gives back the numbers, the default flag and the provenance together (the
	 * table edit, #721's default-flag edit and the provenance edit are one compound edit).
	 */
	@Test
	public void oneUndoStepRestoresNumbersFlagAndProvenance() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Fever', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Disease', 'to': 'Fever'}");
		ok("set_cpt_from_counts", "{'node': 'Fever', 'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'yes', 'count': 3},"
				+ "{'given': {'Disease': 'no'}, 'state': 'no', 'count': 1}]}");
		assertFalse(ok("get_cpt", "{'node': 'Fever'}").getBoolean("defaultTable"));
		ok("undo", null);
		JSONObject back = ok("get_cpt", "{'node': 'Fever'}");
		assertTrue(back.getBoolean("defaultTable"));
		assertFalse(back.has("provenance"));
		assertEquals(0.5, back.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
		assertEquals("Add Arc", session.getUndoName()); // the step before: one undo took back the whole table edit
		ok("redo", null);
		JSONObject again = ok("get_cpt", "{'node': 'Fever'}");
		assertFalse(again.getBoolean("defaultTable"));
		assertEquals("data", again.getJSONObject("provenance").getString("source"));
	}

	/** In a batch, the provenance edits join the batch's one undo step. */
	@Test
	public void batchIsOneUndoStepWithProvenance() {
		buildDiseaseTest();
		ok("batch", "{'actions': ["
				+ "{'action': 'set_cpt', 'args': {'node': 'Disease', 'probabilities': [0.02, 0.98], 'source': 'user'}},"
				+ "{'action': 'set_cpt_from_counts', 'args': {'node': 'Test', 'counts': ["
				+ "{'given': {'Disease': 'yes'}, 'state': 'positive', 'count': 8},"
				+ "{'given': {'Disease': 'yes'}, 'state': 'negative', 'count': 2},"
				+ "{'given': {'Disease': 'no'}, 'state': 'negative', 'count': 10}]}}]}");
		assertEquals("user", ok("get_cpt", "{'node': 'Disease'}").getJSONObject("provenance").getString("source"));
		ok("undo", null);
		assertFalse(ok("get_cpt", "{'node': 'Disease'}").has("provenance"));
		assertFalse(ok("get_cpt", "{'node': 'Test'}").has("provenance"));
		assertEquals(0.9, ok("get_cpt", "{'node': 'Test'}").getJSONArray("rows").getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), EPS);
	}

	/** The inverse of add_edge (remove_edge, #623) gives back the layout, and with it the provenance. */
	@Test
	public void addEdgeInverseBringsProvenanceBack() {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("add_node", "{'name': 'Age', 'states': ['young', 'old']}");
		ActionResult added = actions.run(session, "add_edge", json("{'from': 'Age', 'to': 'Test'}"));
		assertTrue(added.toString(), added.isOk());
		assertFalse(ok("get_cpt", "{'node': 'Test'}").has("provenance"));
		JSONObject inverse = added.getInverse();
		ActionResult undone = actions.run(session, inverse.getString("action"), inverse.getJSONObject("args"));
		assertTrue(undone.toString(), undone.isOk());
		JSONObject back = ok("get_cpt", "{'node': 'Test'}");
		assertEquals("literature", back.getJSONObject("provenance").getString("source"));
		assertEquals(0.9, back.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), EPS);
	}

	/** check_network counts the rows per source, by node, without adding a problem. */
	@Test
	public void checkNetworkReportsProvenance() {
		buildDiseaseTest();
		JSONObject before = ok("check_network", null);
		assertFalse(before.has("provenance"));
		ok("set_cpt", "{'node': 'Test', 'source': 'llm', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		JSONObject after = ok("check_network", null);
		assertEquals(2, after.getJSONObject("provenance").getJSONObject("Test").getInt("llm"));
		assertEquals(before.getInt("count"), after.getInt("count"));
	}

	/**
	 * Review of #735: a side file that is a symbolic link pointing outside the allowed folder is
	 * neither written (save_network refuses, the target is untouched, a dangling link creates no
	 * file) nor read (open_network warns and opens the network without it).
	 */
	@Test
	public void sideFileLinkOutsideTheFolderIsNeitherWrittenNorRead() throws Exception {
		File allowed = folder.newFolder("allowed");
		File outside = folder.newFolder("outside");
		File victim = new File(outside, "victim.json");
		Files.write(victim.toPath(), "keep me".getBytes(StandardCharsets.UTF_8));
		File link = Provenance.sideFile(new File(allowed, "d.net"));
		try {
			Files.createSymbolicLink(link.toPath(), victim.toPath());
		} catch (UnsupportedOperationException | IOException | SecurityException e) {
			Assume.assumeNoException("symbolic links cannot be made here", e);
		}
		session.setFileAccess(FileAccess.within(Collections.singletonList(allowed)));
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'user'}");
		ActionException refused = fails(ActionException.PATH_NOT_ALLOWED, "save_network",
				"{'path': '" + new File(allowed, "d.net").getPath() + "'}");
		assertTrue(refused.getMessage(), refused.getMessage().contains("did not write"));
		assertEquals("keep me", new String(Files.readAllBytes(victim.toPath()), StandardCharsets.UTF_8));

		// a save without provenance must not delete through the link either
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99]}");
		fails(ActionException.PATH_NOT_ALLOWED, "save_network", "{'path': '" + new File(allowed, "d.net").getPath() + "'}");
		assertTrue(victim.isFile());
		assertTrue(Files.isSymbolicLink(link.toPath()));

		// reading: the target holds valid provenance, yet it is not read
		JSONObject planted = new JSONObject().put("format", Provenance.FORMAT).put("version", 1).put("nodes",
				new JSONObject().put("Disease", new JSONObject().put("provenance", new JSONObject().put("source", "data"))));
		Files.write(victim.toPath(), planted.toString().getBytes(StandardCharsets.UTF_8));
		JSONObject opened = ok("open_network", "{'path': '" + new File(allowed, "d.net").getPath() + "'}");
		assertTrue(opened.getJSONArray("warnings").toString(), opened.getJSONArray("warnings").toString().contains("did not read"));
		assertTrue(opened.isNull("provenanceFile"));
		assertFalse(ok("get_cpt", "{'node': 'Disease'}").has("provenance"));

		// a dangling link: saving must not create its target
		File missing = new File(outside, "created.json");
		File dangling = Provenance.sideFile(new File(allowed, "e.net"));
		Files.createSymbolicLink(dangling.toPath(), missing.toPath());
		ok("set_cpt", "{'node': 'Disease', 'probabilities': [0.01, 0.99], 'source': 'user'}");
		fails(ActionException.PATH_NOT_ALLOWED, "save_network", "{'path': '" + new File(allowed, "e.net").getPath() + "'}");
		assertFalse(missing.exists());
	}

	/** Rows another program changed after the save lose their source on open, with a warning. */
	@Test
	public void rowsChangedSinceTheSaveLoseTheirSource() throws Exception {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		File file = new File(folder.getRoot(), "drift.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		// another program (here NetIO directly, as the editor would) changes one row and keeps the side file
		NetworkSession other = new NetworkSession();
		assertTrue(actions.run(other, "open_network", json("{'path': '" + file.getPath() + "'}")).isOk());
		assertTrue(actions.run(other, "set_cpt", json("{'node': 'Test', 'probabilities': [[0.9, 0.1], [0.2, 0.8]]}")).isOk());
		new unbbayes.io.NetIO().save(file, other.getNetwork());
		assertTrue(Provenance.hasSideFile(file));

		JSONObject opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		String warnings = opened.getJSONArray("warnings").toString();
		assertTrue(warnings, warnings.contains("changed since it was saved"));
		JSONObject test = ok("get_cpt", "{'node': 'Test'}");
		assertEquals("literature", test.getJSONObject("provenance").getString("source"));
		assertTrue(test.getJSONArray("rows").getJSONObject(1).isNull("provenance"));
		assertFalse(test.getJSONArray("rows").getJSONObject(0).has("provenance"));
	}

	/** save_network names the tables whose provenance no longer fits and was left out. */
	@Test
	public void saveNamesProvenanceNotSaved() throws Exception {
		buildDiseaseTest();
		ok("set_cpt", "{'node': 'Test', 'source': 'literature', 'probabilities': [[0.9, 0.1], [0.05, 0.95]]}");
		ok("add_node", "{'name': 'Age', 'states': ['young', 'old']}");
		ok("add_edge", "{'from': 'Age', 'to': 'Test'}");
		ActionResult saved = actions.run(session, "save_network",
				json("{'path': '" + new File(folder.getRoot(), "n.net").getPath() + "'}"));
		assertTrue(saved.toString(), saved.isOk());
		assertEquals("[\"Test\"]", saved.getData().getJSONArray("provenanceNotSaved").toString());
		assertTrue(saved.getSummary(), saved.getSummary().contains("was not saved"));
	}

	/** A side file over the size limit is not read; the network still opens. */
	@Test
	public void oversizedSideFileIsNotRead() throws Exception {
		buildDiseaseTest();
		File file = new File(folder.getRoot(), "big.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		byte[] big = new byte[(int) Provenance.MAX_SIDE_FILE_BYTES + 1];
		java.util.Arrays.fill(big, (byte) ' ');
		Files.write(Provenance.sideFile(file).toPath(), big);
		JSONObject opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertTrue(opened.getJSONArray("warnings").toString(), opened.getJSONArray("warnings").toString().contains("the limit is"));
	}

	/** Issue #3408: save_network and open_network keep the note that the network was learned from a file, and never show it. */
	@Test
	public void saveAndOpenKeepTheNoteOfALearnedNetwork() throws Exception {
		buildDiseaseTest();
		unbbayes.prs.LearnedFromFile.add(session.getNetwork(), java.util.Arrays.asList("Disease", "Test"));
		String note = unbbayes.prs.LearnedFromFile.textOf(session.getNetwork());
		String id = unbbayes.prs.LearnedFromFile.of(session.getNetwork()).getId();
		for (String name : new String[] { "l.net", "l.xml" }) {
			String path = "{'path': '" + new File(folder.getRoot(), name).getPath() + "'}";
			ok("save_network", path);
			ok("new_network", "{'name': 'Empty'}");
			org.junit.Assert.assertNull(unbbayes.prs.LearnedFromFile.of(session.getNetwork()));
			String answer = ok("open_network", path).toString() + ok("describe_network", null);
			assertEquals(note, unbbayes.prs.LearnedFromFile.textOf(session.getNetwork()));
			assertFalse(answer, answer.contains(id));
		}
		// a format with no place for it: the note is beside the file
		File netica = new File(folder.getRoot(), "l.dne");
		new unbbayes.io.DneIO().save(netica, session.getNetwork());
		unbbayes.io.LearnedFromFileIO.saveBeside(netica, new unbbayes.io.DneIO(), session.getNetwork());
		String answer = ok("open_network", "{'path': '" + netica.getPath() + "'}").toString();
		assertEquals(note, unbbayes.prs.LearnedFromFile.textOf(session.getNetwork()));
		assertFalse(answer, answer.contains(id));
	}
}
