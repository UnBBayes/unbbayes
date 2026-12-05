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
		fails(ActionException.INVALID_ARGUMENTS, "new_network", "{'name': 'has space'}");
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
