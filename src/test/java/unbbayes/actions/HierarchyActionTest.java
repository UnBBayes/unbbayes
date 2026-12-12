package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of set_hierarchy and the hierarchy describe_network lists (issue #969): folders by node
 * name, kept in .net, kept in step when a node is renamed, removed or made an explanation node, and
 * undone in one step with those.
 */
public class HierarchyActionTest extends ActionTestSupport {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** Disease -> Test, plus Age and Sex with no arcs. */
	private void build() {
		buildDiseaseTest();
		ok("add_node", "{'name': 'Age', 'states': ['young', 'old']}");
		ok("add_node", "{'name': 'Sex', 'states': ['f', 'm']}");
	}

	private static final String TREE = "{'hierarchy': [{'folder': 'Patient', 'items': ['Age', {'folder': 'Body',"
			+ " 'items': ['Sex']}]}, 'Disease']}";

	private JSONArray hierarchy() {
		return ok("describe_network", null).optJSONArray("hierarchy");
	}

	private static String text(JSONArray hierarchy) {
		return hierarchy == null ? null : hierarchy.toString().replace('"', '\'');
	}

	@Test
	public void noFoldersMeansNoHierarchy() {
		build();
		assertNull(hierarchy());
		ok("set_hierarchy", "{'hierarchy': ['Disease', 'Test']}");
		assertNull(hierarchy());
	}

	@Test
	public void setsFoldersAndPutsUnlistedNodesAtTheTop() {
		build();
		JSONObject data = ok("set_hierarchy", TREE);
		String expected = "[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Sex']}]},'Disease','Test']";
		assertEquals(expected, text(data.getJSONArray("hierarchy")));
		assertEquals(expected, text(hierarchy()));
		assertEquals("Hierarchy", ok("describe_network", null).getString("undo"));
		ok("undo", null);
		assertNull(hierarchy());
		ok("redo", null);
		assertEquals(expected, text(hierarchy()));
	}

	@Test
	public void netFileKeepsTheHierarchy() throws Exception {
		build();
		ok("set_hierarchy", TREE);
		File file = new File(folder.getRoot(), "tree.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		String saved = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
		assertTrue(saved, saved.contains("tree = \"(Patient(Age,Body(Sex)),Disease,Test)\";"));
		ok("open_network", "{'path': '" + file.getPath() + "'}");
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Sex']}]},'Disease','Test']",
				text(hierarchy()));
	}

	/** A node can't take a folder's label (TL review of #994): the folder would quietly become its entry. */
	@Test
	public void nodesCannotTakeAFoldersName() {
		build();
		ok("set_hierarchy", TREE);
		String expected = text(hierarchy());
		fails(ActionException.DUPLICATE_NAME, "add_node", "{'name': 'Patient', 'states': ['a', 'b']}");
		fails(ActionException.DUPLICATE_NAME, "add_node", "{'name': 'P2', 'description': 'Body', 'states': ['a', 'b']}");
		fails(ActionException.DUPLICATE_NAME, "rename_node", "{'name': 'Disease', 'new_name': 'Body'}");
		fails(ActionException.DUPLICATE_NAME, "rename_node", "{'name': 'Disease', 'new_name': 'Disease', 'description': 'Patient'}");
		assertEquals(expected, text(hierarchy()));
		// a label no folder uses is fine, and so is keeping a node's own name
		ok("rename_node", "{'name': 'Age', 'new_name': 'Age', 'description': 'Age in years'}");
		ok("add_node", "{'name': 'Other', 'states': ['a', 'b']}");
	}

	@Test
	public void renameKeepsTheFolderAndUndoTakesBothBack() {
		build();
		ok("set_hierarchy", TREE);
		ok("rename_node", "{'name': 'Sex', 'new_name': 'Gender'}");
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Gender']}]},'Disease','Test']",
				text(hierarchy()));
		// a new description keeps it there too
		ok("rename_node", "{'name': 'Gender', 'new_name': 'Gender', 'description': 'Biological sex'}");
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Gender']}]},'Disease','Test']",
				text(hierarchy()));
		ok("undo", null);
		ok("undo", null);
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Sex']}]},'Disease','Test']",
				text(hierarchy()));
	}

	@Test
	public void removeAndExplanationTakeTheNodeOutAndUndoPutsItBack() {
		build();
		ok("set_hierarchy", TREE);
		ok("remove_node", "{'name': 'Sex'}");
		assertEquals("[{'folder':'Patient','items':['Age']},'Disease','Test']", text(hierarchy()));
		// a node added under the same name starts at the top level
		ok("add_node", "{'name': 'Sex', 'states': ['f', 'm']}");
		assertEquals("[{'folder':'Patient','items':['Age']},'Disease','Test','Sex']", text(hierarchy()));
		ok("undo", null);
		ok("undo", null);
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Sex']}]},'Disease','Test']",
				text(hierarchy()));

		ok("set_explanation", "{'name': 'Age', 'explanation': true}");
		assertEquals("[{'folder':'Patient','items':[{'folder':'Body','items':['Sex']}]},'Disease','Test']",
				text(hierarchy()));
		ok("set_explanation", "{'name': 'Age', 'explanation': false}");
		assertEquals("[{'folder':'Patient','items':[{'folder':'Body','items':['Sex']}]},'Disease','Test','Age']",
				text(hierarchy()));
		ok("undo", null);
		ok("undo", null);
		assertEquals("[{'folder':'Patient','items':['Age',{'folder':'Body','items':['Sex']}]},'Disease','Test']",
				text(hierarchy()));
	}

	@Test
	public void inverseTakesItBack() {
		build();
		ok("set_hierarchy", TREE);
		String before = text(hierarchy());
		ActionResult change = actions.run(session, "set_hierarchy", json("{'hierarchy': [{'folder': 'All', 'items': ['Test']}]}"));
		assertTrue(change.toString(), change.isOk());
		assertEquals("[{'folder':'All','items':['Test']},'Disease','Age','Sex']", text(hierarchy()));
		ActionResult back = actions.run(session, "set_hierarchy", change.getInverse().getJSONObject("args"));
		assertTrue(back.toString(), back.isOk());
		assertEquals(before, text(hierarchy()));
	}

	@Test
	public void refusesBadHierarchies() {
		build();
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{}");
		fails(ActionException.UNKNOWN_NODE, "set_hierarchy", "{'hierarchy': ['Nope']}");
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{'hierarchy': ['Age', {'folder': 'F', 'items': ['Age']}]}");
		fails(ActionException.DUPLICATE_NAME, "set_hierarchy", "{'hierarchy': [{'folder': 'Test', 'items': ['Age']}]}");
		fails(ActionException.DUPLICATE_NAME, "set_hierarchy",
				"{'hierarchy': [{'folder': 'F', 'items': ['Age']}, {'folder': 'F', 'items': ['Sex']}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{'hierarchy': [{'folder': ' F', 'items': []}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{'hierarchy': [{'folder': 'F'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{'hierarchy': [3]}");
		ok("set_explanation", "{'name': 'Age', 'explanation': true}");
		fails(ActionException.UNSUPPORTED_NODE, "set_hierarchy", "{'hierarchy': [{'folder': 'F', 'items': ['Age']}]}");
		ok("rename_node", "{'name': 'Sex', 'new_name': 'Sex', 'description': 'Test'}");
		fails(ActionException.INVALID_ARGUMENTS, "set_hierarchy", "{'hierarchy': [{'folder': 'F', 'items': ['Sex']}]}");
		assertNull(hierarchy());
		assertFalse(ok("describe_network", null).has("hierarchy"));
	}
}
