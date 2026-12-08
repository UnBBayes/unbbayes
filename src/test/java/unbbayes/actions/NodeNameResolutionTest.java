package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;

/**
 * Actions accept a node's label where they expect its name (the evaluation of #661 found models
 * writing "bronchitis" or "lung_cancer" for asia's B and L). A label, or its last words, counts
 * only when exactly one node fits; results use the real name.
 */
public class NodeNameResolutionTest extends ActionTestSupport {

	@Before
	public void openAsia() {
		ok("open_network", "{'path': '" + new File("examples/bn/net/asia.net").getAbsolutePath() + "'}");
	}

	/** "lung_cancer" is the last words of L's label, "Has lung cancer". */
	@Test
	public void queryByLabelWords() {
		JSONObject q = ok("query", "{'targets': ['lung_cancer']}");
		assertEquals(0.055, posterior(q, "L")[0], 1e-4);
	}

	/** The full label, with its question mark; the evidence is kept under the real name. */
	@Test
	public void evidenceByFullLabel() {
		JSONObject data = ok("set_evidence", "{'evidence': {'Smoker?': 'yes'}}");
		assertTrue(data.toString(), data.getJSONObject("evidence").has("S"));
		JSONObject cleared = ok("clear_evidence", "{'nodes': ['smoker']}");
		assertEquals(new JSONArray("[\"S\"]").toString(), cleared.getJSONArray("cleared").toString());
	}

	/** The edit qwen3:8b proposed in task edit-4 now lands on B and L. */
	@Test
	public void edgesFromLabels() {
		ok("add_node", "{'name': 'Cough', 'states': ['yes', 'no']}");
		ok("add_edge", "{'from': 'bronchitis', 'to': 'Cough'}");
		ok("add_edge", "{'from': 'Has lung cancer', 'to': 'Cough'}");
		assertTrue(session.getNetwork().getNode("B").getChildren().contains(session.getNetwork().getNode("Cough")));
		assertTrue(session.getNetwork().getNode("L").getChildren().contains(session.getNetwork().getNode("Cough")));
	}

	/** Names ignore case; d_separated reports the real names. */
	@Test
	public void namesIgnoreCase() {
		JSONObject d = ok("d_separated", "{'x': ['a'], 'y': ['s']}");
		assertTrue(d.toString(), d.toString().contains("\"A\""));
	}

	/** "cancer" ends two labels ("Has lung cancer", "Tuberculosis or cancer"): refused, with both named. */
	@Test
	public void ambiguousLabelIsRefused() {
		ActionException e = fails(ActionException.UNKNOWN_NODE, "query", "{'targets': ['cancer']}");
		assertTrue(e.getHint(), e.getHint().contains("L (Has lung cancer)"));
		assertTrue(e.getHint(), e.getHint().contains("E (Tuberculosis or cancer)"));
	}

	/** Nothing fits: the usual error, listing the names. */
	@Test
	public void unknownNode() {
		ActionException e = fails(ActionException.UNKNOWN_NODE, "query", "{'targets': ['fever']}");
		assertTrue(e.getHint(), e.getHint().startsWith("The nodes are"));
	}

	/** The normal form used to compare labels. */
	@Test
	public void normalizedText() {
		assertEquals("positive x ray", NetworkSession.normalized("Positive X-ray?"));
		assertEquals("lung cancer", NetworkSession.normalized(" lung_cancer "));
		assertEquals("", NetworkSession.normalized(null));
	}
}
