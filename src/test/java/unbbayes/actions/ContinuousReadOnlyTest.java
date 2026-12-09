package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;

import org.json.JSONObject;
import org.junit.Test;

/**
 * Continuous nodes are read-only in the actions (#1208): every edit to one, to its arcs, or
 * evidence on it is refused with the same message, and saving a hybrid network keeps them.
 * CN.xml has C3 (discrete) and C0, C1, C2 (continuous); C2 has parents C0, C1 and C3.
 */
public class ContinuousReadOnlyTest extends ActionTestSupport {

	private static final String CN = new File("src/test/resources/testCases/net/CN.xml").getAbsolutePath();

	private void open() {
		ok("open_network", "{'path': '" + CN + "'}");
	}

	/** The refusal names the node, the action and says continuous nodes are read-only. */
	private void refused(String action, String args, String node) {
		ActionException e = fails(ActionException.UNSUPPORTED_NODE, action, args);
		assertTrue(e.getMessage(), e.getMessage().contains(node));
		assertTrue(e.getMessage(), e.getMessage().contains(ContinuousNodes.READ_ONLY));
	}

	@Test
	public void structureEditsAreRefused() {
		open();
		refused("remove_node", "{'name': 'C0'}", "C0");
		refused("rename_node", "{'name': 'C0', 'new_name': 'Z'}", "C0");
		refused("set_states", "{'name': 'C0', 'states': ['a', 'b']}", "C0");
		refused("remove_edge", "{'from': 'C0', 'to': 'C2'}", "C0");
		refused("add_edge", "{'from': 'C3', 'to': 'C1'}", "C1");
		refused("add_edge", "{'from': 'C0', 'to': 'C3'}", "C0");
	}

	/** C3 is the discrete parent of C2: removing it or changing its states would rewrite C2, so both are refused. */
	@Test
	public void aParentOfAContinuousNodeCannotBeRemovedOrResized() {
		open();
		String before = ok("describe_network", "{}").toString();
		ActionException removed = fails(ActionException.UNSUPPORTED_NODE, "remove_node", "{'name': 'C3'}");
		assertTrue(removed.getMessage(), removed.getMessage().contains("C2"));
		ActionException resized = fails(ActionException.UNSUPPORTED_NODE, "set_states",
				"{'name': 'C3', 'states': ['s0', 's1', 's2']}");
		assertTrue(resized.getMessage(), resized.getMessage().contains("C2"));
		// nothing changed: C2's distribution (and the rest) is as the file gave it
		assertEquals(before, ok("describe_network", "{}").toString());
	}

	@Test
	public void tablesAreRefused() {
		open();
		refused("set_cpt", "{'node': 'C0', 'probabilities': [1.0]}", "C0");
		refused("suggest_cpt", "{'node': 'C0'}", "C0");
		refused("set_cpt_noisy_or", "{'node': 'C0'}", "C0");
		refused("set_cpt_from_counts", "{'node': 'C0'}", "C0");
	}

	@Test
	public void evidenceIsRefused() {
		open();
		refused("set_evidence", "{'evidence': {'C0': 'x'}}", "C0");
	}

	/** Nothing was changed by the refusals, and a discrete node still edits as before. */
	@Test
	public void refusalsChangeNothingAndDiscreteNodesStillEdit() {
		open();
		fails(ActionException.UNSUPPORTED_NODE, "remove_node", "{'name': 'C2'}");
		assertEquals(4, ok("describe_network", "{}").getJSONArray("nodes").length());
		ok("rename_node", "{'name': 'C3', 'new_name': 'Discrete'}");
	}

	/** Saving as XMLBIF and reopening keeps the continuous nodes and their distribution. */
	@Test
	public void saveAndReopenKeepsContinuousNodes() throws IOException {
		open();
		JSONObject before = ok("describe_network", "{}");
		File out = File.createTempFile("hybrid", ".xml");
		out.deleteOnExit();
		ok("save_network", "{'path': '" + out.getAbsolutePath() + "'}");
		ok("open_network", "{'path': '" + out.getAbsolutePath() + "'}");
		JSONObject after = ok("describe_network", "{}");
		assertEquals(4, after.getJSONArray("nodes").length());
		for (int i = 0; i < before.getJSONArray("nodes").length(); i++) {
			JSONObject b = before.getJSONArray("nodes").getJSONObject(i);
			JSONObject a = null;
			for (int j = 0; j < after.getJSONArray("nodes").length(); j++) {
				if (after.getJSONArray("nodes").getJSONObject(j).getString("name").equals(b.getString("name"))) {
					a = after.getJSONArray("nodes").getJSONObject(j);
				}
			}
			assertEquals(b.getString("type"), a.getString("type"));
			if (b.has("distribution")) {
				assertEquals(b.getJSONObject("distribution").toString(), a.getJSONObject("distribution").toString());
			}
		}
	}
}
