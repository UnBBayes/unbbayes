package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.json.JSONObject;
import org.junit.Test;

/** Tests of rename_network (issue #1262): the name is trimmed and checked, and undo, redo and the inverse put it back. */
public class RenameNetworkTest extends ActionTestSupport {

	private String name() {
		return ok("describe_network", null).getString("name");
	}

	/** A readable name with spaces and accents is kept, trimmed, and describe_network shows it. */
	@Test
	public void renamesAndTrims() {
		ok("new_network", "{'name': 'N'}");
		JSONObject r = ok("rename_network", "{'name': '  Rede de Ásia  '}");
		assertEquals("Rede de Ásia", r.getString("name"));
		assertEquals("Rede de Ásia", name());
		assertEquals("Rede de Ásia", session.getNetwork().getName());
	}

	/** Undo and redo take the name back and forth, and the edit is named in describe_network. */
	@Test
	public void undoAndRedo() {
		ok("new_network", "{'name': 'First'}");
		ok("rename_network", "{'name': 'Second one'}");
		assertEquals("Network Name", ok("describe_network", null).getString("undo"));
		ok("undo", null);
		assertEquals("First", name());
		ok("redo", null);
		assertEquals("Second one", name());
	}

	/** The result carries the inverse, which renames back (what the web editor's undo sends). */
	@Test
	public void inverseRenamesBack() {
		ok("new_network", "{'name': 'First'}");
		ActionResult result = actions.run(session, "rename_network", json("{'name': 'Second'}"));
		assertTrue(result.isOk());
		JSONObject inverse = result.toJSON().getJSONObject("inverse");
		assertEquals("rename_network", inverse.getString("action"));
		assertEquals("First", inverse.getJSONObject("args").getString("name"));
		ok("rename_network", inverse.getJSONObject("args").toString().replace('"', '\''));
		assertEquals("First", name());
	}

	/** An empty, blank, long or multi-line name is refused with a hint, and nothing changes. */
	@Test
	public void refusesBadNames() {
		ok("new_network", "{'name': 'Keep'}");
		for (String bad : new String[] { "''", "'   '", "'" + "x".repeat(101) + "'", "'two\\nlines'" }) {
			ActionException e = fails(ActionException.INVALID_ARGUMENTS, "rename_network", "{'name': " + bad + "}");
			// an empty or blank name is refused as a missing argument; the others by the name check, with a hint
			assertTrue(bad + " " + e, bad.startsWith("'  ") || bad.equals("''") || (e.getHint() != null && !e.getHint().isEmpty()));
		}
		assertEquals("Keep", name());
		// exactly the limit is fine
		ok("rename_network", "{'name': '" + "y".repeat(100) + "'}");
	}

	/** Renaming to the name it has records no undo step. */
	@Test
	public void sameNameIsNoStep() {
		ok("new_network", "{'name': 'Same'}");
		String undo = ok("describe_network", null).optString("undo", null);
		ok("rename_network", "{'name': 'Same'}");
		assertEquals(undo, ok("describe_network", null).optString("undo", null));
	}

	/** Without a network open it says so. */
	@Test
	public void needsANetwork() {
		fails(ActionException.NO_NETWORK, "rename_network", "{'name': 'X'}");
	}
}
