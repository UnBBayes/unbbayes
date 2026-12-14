package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of new_network, open_network, save_network and describe_network, and of the folder
 * limits (issue #486).
 */
public class NetworkActionsTest extends ActionTestSupport {

	/** A folder per test. */
	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** A built network saved as .net and as XMLBIF opens again with the same numbers. */
	@Test
	public void saveAndReopenNetAndXml() throws Exception {
		for (String extension : new String[] { ".net", ".xml" }) {
			buildDiseaseTest();
			File file = new File(folder.getRoot(), "disease" + extension);
			JSONObject saved = ok("save_network", "{'path': '" + file.getPath() + "'}");
			assertTrue(file.length() > 0);
			assertEquals(0, saved.getJSONArray("defaultTables").length());
			// saving again without a path goes to the same file
			ok("save_network", null);
			ok("new_network", "{'name': 'Other'}");
			ok("open_network", "{'path': '" + file.getPath() + "'}");
			JSONObject q = ok("query", "{'evidence': {'Test': 'positive'}}");
			assertEquals(extension, 0.009 / 0.0585, posterior(q, "Disease")[0], 1e-5);
		}
	}

	/** new_network replaces the network and forgets evidence and undo history. */
	@Test
	public void newNetworkResetsTheSession() {
		buildDiseaseTest();
		ok("set_evidence", "{'evidence': {'Test': 'positive'}}");
		ok("new_network", "{'name': 'Fresh'}");
		JSONObject d = ok("describe_network", null);
		assertEquals("Fresh", d.getString("name"));
		assertEquals(0, d.getJSONArray("nodes").length());
		assertEquals(0, d.getJSONObject("evidence").length());
		assertTrue(d.isNull("undo"));
		fails(ActionException.INVALID_ARGUMENTS, "new_network", "{'name': '" + "x".repeat(101) + "'}");
	}

	/** describe_network lists nodes, arcs and the data notice. */
	@Test
	public void describe() {
		buildDiseaseTest();
		JSONObject d = ok("describe_network", null);
		assertEquals(2, d.getJSONArray("nodes").length());
		JSONObject test = d.getJSONArray("nodes").getJSONObject(1);
		assertEquals("Test", test.getString("name"));
		assertEquals("chance", test.getString("type"));
		assertEquals("Disease", test.getJSONArray("parents").getString(0));
		assertEquals("Disease", d.getJSONArray("edges").getJSONObject(0).getString("from"));
		assertFalse(d.getBoolean("compiled"));
		assertTrue(d.getString("dataNotice").contains("data"));
	}

	/**
	 * The summary says outright whether the tables are set (issue #664): models read an empty
	 * defaultTables list as "the tables are defaults" and asked for numbers instead of querying.
	 */
	@Test
	public void summarySaysWhetherTablesAreSet() {
		ok("new_network", "{'name': 'N'}");
		ok("add_node", "{'name': 'A', 'states': ['y', 'n']}");
		ok("add_node", "{'name': 'B', 'states': ['y', 'n']}");
		ActionResult r = actions.run(session, "describe_network", null);
		assertEquals("N has 2 nodes and 0 arcs. 2 tables still have default values: A, B.", r.getSummary());
		assertFalse(r.getData().getBoolean("allTablesSet"));
		ok("set_cpt", "{'node': 'A', 'probabilities': [0.3, 0.7]}");
		r = actions.run(session, "describe_network", null);
		assertTrue(r.getSummary(), r.getSummary().endsWith("1 table still has default values: B."));
		ok("set_cpt", "{'node': 'B', 'probabilities': [0.5, 0.5]}");
		r = actions.run(session, "describe_network", null);
		assertTrue(r.getSummary(), r.getSummary().endsWith("Every table is set: query gives exact probabilities."));
		assertTrue(r.getData().getBoolean("allTablesSet"));
	}

	/** A network loaded from a file has its tables set, and open_network says so. */
	@Test
	public void openedNetworkHasItsTablesSet() {
		ActionResult r = actions.run(session, "open_network",
				json("{'path': '" + new java.io.File("examples/bn/net/asia.net").getAbsolutePath() + "'}"));
		assertTrue(r.toString(), r.isOk());
		assertTrue(r.getSummary(), r.getSummary().endsWith("Every table is set: query gives exact probabilities."));
		assertTrue(r.getData().getBoolean("allTablesSet"));
		assertEquals(0, r.getData().getJSONArray("defaultTables").length());
	}

	/**
	 * #1522: a table left at its default when the network was saved is still a default after the file
	 * is opened again, in .net and XMLBIF: open_network does not say "every table is set", and query
	 * and describe_network name the node. A table that was set stays set.
	 */
	@Test
	public void defaultTablesStayDefaultAfterSaveAndReopen() throws Exception {
		for (String extension : new String[] { ".net", ".xml" }) {
			ok("new_network", "{'name': 'Half'}");
			ok("add_node", "{'name': 'Cause', 'states': ['yes', 'no']}");
			ok("add_node", "{'name': 'Effect', 'states': ['yes', 'no']}");
			ok("add_node", "{'name': 'Three', 'states': ['a', 'b', 'c']}");
			ok("add_edge", "{'from': 'Cause', 'to': 'Effect'}");
			// Cause is set to real numbers; Effect (two uniform rows) and Three (uniform, 3 states) stay defaults
			ok("set_cpt", "{'node': 'Cause', 'probabilities': [0.3, 0.7]}");
			File file = new File(folder.getRoot(), "half" + extension);
			JSONObject saved = ok("save_network", "{'path': '" + file.getPath() + "'}");
			assertEquals(extension, "[\"Effect\",\"Three\"]", saved.getJSONArray("defaultTables").toString());

			ok("new_network", "{'name': 'Other'}");
			ActionResult opened = actions.run(session, "open_network", json("{'path': '" + file.getPath() + "'}"));
			assertTrue(opened.toString(), opened.isOk());
			assertFalse(extension + " " + opened.getSummary(), opened.getSummary().contains("Every table is set"));
			assertTrue(opened.getSummary(), opened.getSummary().contains("Effect") && opened.getSummary().contains("Three"));
			assertEquals(extension, "[\"Effect\",\"Three\"]", opened.getData().getJSONArray("defaultTables").toString());
			assertFalse(opened.getData().getBoolean("allTablesSet"));
			// the set one is not flagged, and the query warns about the two
			JSONObject q = ok("query", "{'targets': ['Cause']}");
			assertEquals(extension, "[\"Effect\",\"Three\"]", q.getJSONArray("defaultTables").toString());
			// setting a table clears its flag, as in a session that was never saved
			ok("set_cpt", "{'node': 'Effect', 'rows': [{'given': {'Cause': 'yes'}, 'probabilities': [0.9, 0.1]},"
					+ "{'given': {'Cause': 'no'}, 'probabilities': [0.2, 0.8]}]}");
			assertEquals("[\"Three\"]", ok("describe_network", null).getJSONArray("defaultTables").toString());
		}
	}

	/**
	 * The side file's defaultTables list is advice that is checked: a name that is not in the network is
	 * skipped, and so is a table that no longer looks like a default (edited by another program since the save).
	 * Neither makes open_network fail or warn.
	 */
	@Test
	public void staleDefaultTablesInTheSideFileAreSkipped() throws Exception {
		ok("new_network", "{'name': 'Pair'}");
		ok("add_node", "{'name': 'Cause', 'states': ['yes', 'no']}");
		ok("add_node", "{'name': 'Effect', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'Cause', 'to': 'Effect'}");
		ok("set_cpt", "{'node': 'Cause', 'probabilities': [0.3, 0.7]}");
		File file = new File(folder.getRoot(), "pair.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}"); // Effect is a default: the side file lists it
		File side = new File(file.getPath() + ".provenance.json");
		org.json.JSONObject doc = new org.json.JSONObject(new String(Files.readAllBytes(side.toPath()), "UTF-8"));
		assertEquals("[\"Effect\"]", doc.getJSONArray("defaultTables").toString());
		// as if another program had set Cause since, and the node Gone had been deleted: both are listed as defaults
		doc.put("defaultTables", new org.json.JSONArray().put("Cause").put("Gone").put("Effect"));
		Files.write(side.toPath(), doc.toString().getBytes("UTF-8"));
		ok("new_network", "{'name': 'Other'}");
		ActionResult opened = actions.run(session, "open_network", json("{'path': '" + file.getPath() + "'}"));
		assertTrue(opened.toString(), opened.isOk());
		assertEquals("[\"Effect\"]", opened.getData().getJSONArray("defaultTables").toString());
		assertEquals(0, opened.getData().getJSONArray("warnings").length());
	}

	/** A save with every table set removes the side file an earlier save made, even one that held only defaults. */
	@Test
	public void savingWithEveryTableSetRemovesTheDefaultsOnlySideFile() throws Exception {
		ok("new_network", "{'name': 'One'}");
		ok("add_node", "{'name': 'Flip', 'states': ['heads', 'tails']}");
		File file = new File(folder.getRoot(), "one.net");
		JSONObject first = ok("save_network", "{'path': '" + file.getPath() + "'}");
		File side = new File(file.getPath() + ".provenance.json");
		assertTrue("a default table gets a side file", side.isFile());
		assertEquals(side.getCanonicalPath(), new File(first.getString("provenanceFile")).getCanonicalPath());
		ok("set_cpt", "{'node': 'Flip', 'probabilities': [0.2, 0.8]}");
		JSONObject second = ok("save_network", "{'path': '" + file.getPath() + "'}");
		assertFalse("every table is set: the old side file would describe a default that is gone", side.exists());
		assertTrue(second.isNull("provenanceFile"));
	}

	/** A table the user set to uniform numbers (a fair coin) is not mistaken for a default after reopening. */
	@Test
	public void uniformTableThatWasSetStaysSet() throws Exception {
		ok("new_network", "{'name': 'Coin'}");
		ok("add_node", "{'name': 'Flip', 'states': ['heads', 'tails']}");
		ok("set_cpt", "{'node': 'Flip', 'probabilities': [0.5, 0.5]}");
		File file = new File(folder.getRoot(), "coin.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		ok("new_network", "{'name': 'Other'}");
		JSONObject opened = ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertEquals(0, opened.getJSONArray("defaultTables").length());
		assertTrue(opened.getBoolean("allTablesSet"));
	}

	/** Errors: no file yet, unknown format, missing file. */
	@Test
	public void ioErrors() throws Exception {
		buildDiseaseTest();
		fails(ActionException.INVALID_ARGUMENTS, "save_network", null);
		fails(ActionException.UNSUPPORTED_FORMAT, "save_network",
				"{'path': '" + new File(folder.getRoot(), "x.dne").getPath() + "'}");
		fails(ActionException.IO_ERROR, "open_network",
				"{'path': '" + new File(folder.getRoot(), "missing.net").getPath() + "'}");
		File text = folder.newFile("notes.txt");
		Files.write(text.toPath(), "hello".getBytes("UTF-8"));
		fails(ActionException.UNSUPPORTED_FORMAT, "open_network", "{'path': '" + text.getPath() + "'}");
	}

	/** With allowed folders, paths outside them are refused, and relative paths resolve inside. */
	@Test
	public void fileAccessLimits() throws Exception {
		File allowed = folder.newFolder("allowed");
		File outside = folder.newFolder("outside");
		session.setFileAccess(FileAccess.within(Collections.singletonList(allowed)));
		buildDiseaseTest();
		fails(ActionException.PATH_NOT_ALLOWED, "save_network",
				"{'path': '" + new File(outside, "d.net").getPath() + "'}");
		fails(ActionException.PATH_NOT_ALLOWED, "save_network", "{'path': '../outside/d.net'}");
		// a missing file outside the folders is "not allowed", not "no such file"
		fails(ActionException.PATH_NOT_ALLOWED, "open_network",
				"{'path': '" + new File(outside, "missing.net").getPath() + "'}");
		ok("save_network", "{'path': 'd.net'}");
		assertTrue(new File(allowed, "d.net").exists());
		ok("open_network", "{'path': 'd.net'}");
	}

	/** A symbolic link inside an allowed folder that points outside is refused. */
	@Test
	public void symbolicLinkOutsideIsRefused() throws Exception {
		File allowed = folder.newFolder("allowed");
		File outside = folder.newFolder("outside");
		buildDiseaseTest();
		File target = new File(outside, "d.net");
		ok("save_network", "{'path': '" + target.getPath() + "'}");
		File link = new File(allowed, "link.net");
		try {
			Files.createSymbolicLink(link.toPath(), target.toPath());
		} catch (UnsupportedOperationException | java.io.IOException e) {
			return; // no symbolic links on this file system
		}
		session.setFileAccess(FileAccess.within(Collections.singletonList(allowed)));
		fails(ActionException.PATH_NOT_ALLOWED, "open_network", "{'path': 'link.net'}");
	}
}
