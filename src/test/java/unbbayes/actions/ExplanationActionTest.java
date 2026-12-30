package unbbayes.actions;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests of set_explanation (issue #970): an explanation node's text and phrases, their undo and
 * inverse, how describe_network lists them, and that a .net file keeps them.
 */
public class ExplanationActionTest extends ActionTestSupport {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final String SET = "{'name': 'Disease', 'explanation': true, 'description': 'Line one\\nline #2',"
			+ " 'phrases': [{'node': 'Test', 'type': 'trigger', 'phrase': 'A positive test'}]}";

	/** The explanation describe_network lists for Disease, or null. */
	private JSONObject explanationOf(String name) {
		JSONArray nodes = ok("describe_network", null).getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).getString("name").equals(name)) {
				return nodes.getJSONObject(i).optJSONObject("explanation");
			}
		}
		throw new AssertionError("no node " + name);
	}

	@Test
	public void setsTextAndPhrasesAndDescribeListsThem() {
		buildDiseaseTest();
		assertNull(explanationOf("Disease"));
		ok("set_explanation", SET);
		Node disease = session.getNetwork().getNode("Disease");
		assertEquals(Node.EXPLANATION_TYPE, disease.getInformationType());
		JSONObject explanation = explanationOf("Disease");
		assertEquals("Line one\nline #2", explanation.getString("description"));
		JSONObject phrase = explanation.getJSONArray("phrases").getJSONObject(0);
		assertEquals("Test", phrase.getString("node"));
		assertEquals("trigger", phrase.getString("type"));
		assertEquals("A positive test", phrase.getString("phrase"));
		assertEquals("Node Explanation", ok("describe_network", null).getString("undo"));
	}

	/**
	 * Whatever describe_network lists, set_explanation takes back (TL review of #993): phrases stay
	 * keyed by name, as in the core, so one whose node was renamed or removed is kept, with a
	 * warning. The inverses the web client sends as plain edits must work too.
	 */
	@Test
	public void phrasesForARenamedOrRemovedNodeAreTakenBack() {
		buildDiseaseTest();
		ok("set_explanation", SET);
		ok("rename_node", "{'name': 'Test', 'new_name': 'Lab'}");
		JSONObject listed = explanationOf("Disease");
		assertEquals("Test", listed.getJSONArray("phrases").getJSONObject(0).getString("node"));
		String resend = new JSONObject().put("name", "Disease").put("explanation", true).put("description", "Edited")
				.put("phrases", listed.getJSONArray("phrases")).toString();
		JSONObject data = ok("set_explanation", resend);
		assertEquals("unknown_node", data.getJSONArray("warnings").getJSONObject(0).getString("code"));
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));

		// the inverses of taking the stale phrase out, and of making the node plain, put it back
		JSONObject inverse = actions.run(session, "set_explanation",
				json("{'name': 'Disease', 'explanation': true, 'phrases': []}")).getInverse();
		assertEquals(0, explanationOf("Disease").getJSONArray("phrases").length());
		ok(inverse.getString("action"), inverse.getJSONObject("args").toString());
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));
		inverse = actions.run(session, "set_explanation", json("{'name': 'Disease', 'explanation': false}")).getInverse();
		assertNull(explanationOf("Disease"));
		ok(inverse.getString("action"), inverse.getJSONObject("args").toString());
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));

		// remove the node and restore it as the web client's undo does: add_node, then set_explanation
		JSONObject before = explanationOf("Disease");
		ok("remove_node", "{'name': 'Disease'}");
		ok("add_node", "{'name': 'Disease', 'states': ['yes', 'no']}");
		ok("set_explanation", new JSONObject().put("name", "Disease").put("explanation", true)
				.put("description", before.getString("description")).put("phrases", before.getJSONArray("phrases")).toString());
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));

		// a phrase about the node itself is still refused
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Disease', 'type': 'na', 'phrase': 'a'}]}");
	}

	/**
	 * A phrase kept under an old node name must not move to another node whose description equals
	 * that name (issue #995); a phrase that does resolve by label moves with a warning.
	 */
	@Test
	public void aKeptPhraseKeyDoesNotMoveToANodeWithThatDescription() {
		buildDiseaseTest();
		ok("set_explanation", SET);
		ok("rename_node", "{'name': 'Test', 'new_name': 'Lab'}");
		// another node whose description is the old name "Test"
		session.getNetwork().getNode("Lab").setDescription("Test");
		JSONObject listed = explanationOf("Disease");
		String resend = new JSONObject().put("name", "Disease").put("explanation", true).put("description", "Edited")
				.put("phrases", listed.getJSONArray("phrases")).toString();
		JSONObject data = ok("set_explanation", resend);
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));
		assertEquals("unknown_node", data.getJSONArray("warnings").getJSONObject(0).getString("code"));

		// a name the node has no phrase under still resolves by label, and says so
		ok("set_explanation", "{'name': 'Disease', 'explanation': true, 'phrases': []}");
		data = ok("set_explanation", "{'name': 'Disease', 'explanation': true,"
				+ " 'phrases': [{'node': 'Test', 'type': 'trigger', 'phrase': 'x'}]}");
		assertEquals("Lab", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));
		assertEquals("phrase_moved", data.getJSONArray("warnings").getJSONObject(0).getString("code"));
	}

	@Test
	public void undoAndRedoPutTheOldExplanationBackWithItsColour() {
		buildDiseaseTest();
		ProbabilisticNode disease = (ProbabilisticNode) session.getNetwork().getNode("Disease");
		Object plainColour = disease.getColor();
		ok("set_explanation", SET);
		assertFalse(plainColour.equals(disease.getColor()));
		ok("undo", null);
		assertNull(explanationOf("Disease"));
		assertEquals(Node.DESCRIPTION_TYPE, disease.getInformationType());
		assertEquals(plainColour, disease.getColor());
		ok("redo", null);
		assertEquals("A positive test",
				explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("phrase"));
	}

	@Test
	public void inverseTakesItBack() {
		buildDiseaseTest();
		ok("set_explanation", SET);
		JSONObject before = explanationOf("Disease");
		ActionResult change = actions.run(session, "set_explanation",
				json("{'name': 'Disease', 'explanation': true, 'phrases': []}"));
		assertTrue(change.toString(), change.isOk());
		assertEquals(0, explanationOf("Disease").getJSONArray("phrases").length());
		assertEquals("Line one\nline #2", explanationOf("Disease").getString("description"));
		JSONObject inverse = change.getInverse();
		ok(inverse.getString("action"), inverse.getJSONObject("args").toString().replace('"', '\''));
		assertEquals(before.toString(), explanationOf("Disease").toString());

		ActionResult plain = actions.run(session, "set_explanation", json("{'name': 'Disease', 'explanation': false}"));
		assertTrue(plain.isOk());
		assertNull(explanationOf("Disease"));
		ActionResult back = actions.run(session, plain.getInverse().getString("action"),
				plain.getInverse().getJSONObject("args"));
		assertTrue(back.toString(), back.isOk());
		assertEquals(before.toString(), explanationOf("Disease").toString());
	}

	@Test
	public void netFileKeepsTheExplanation() throws Exception {
		buildDiseaseTest();
		ok("set_explanation", SET);
		File file = new File(folder.getRoot(), "explained.net");
		ok("save_network", "{'path': '" + file.getPath() + "'}");
		ok("open_network", "{'path': '" + file.getPath() + "'}");
		JSONObject explanation = explanationOf("Disease");
		assertNotNull(explanation);
		assertEquals("Line one\nline #2", explanation.getString("description"));
		JSONObject phrase = explanation.getJSONArray("phrases").getJSONObject(0);
		assertEquals("Test", phrase.getString("node"));
		assertEquals("trigger", phrase.getString("type"));
		assertEquals("A positive test", phrase.getString("phrase"));
		assertNull(explanationOf("Test"));
	}

	@Test
	public void sameExplanationAgainRecordsNoStep() {
		buildDiseaseTest();
		ok("set_explanation", SET);
		ok("move_node", "{'name': 'Test', 'x': 400, 'y': 400}");
		ActionResult again = actions.run(session, "set_explanation", json(SET));
		assertTrue(again.isOk());
		assertFalse(again.isUndoable());
		assertEquals("Move Node", ok("describe_network", null).getString("undo"));
	}

	@Test
	public void refusesBadArguments() {
		buildDiseaseTest();
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation", "{'name': 'Disease'}");
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Disease', 'type': 'trigger', 'phrase': 'x'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Test', 'type': 'sometimes', 'phrase': 'x'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Test', 'type': 'na', 'phrase': 'a'},"
						+ " {'node': 'Test', 'type': 'trigger', 'phrase': 'b'}]}");
		fails(ActionException.INVALID_ARGUMENTS, "set_explanation",
				"{'name': 'Disease', 'explanation': false, 'phrases': [{'node': 'Test', 'type': 'na', 'phrase': 'a'}]}");
		StringBuilder longText = new StringBuilder();
		for (int i = 0; i <= SetExplanation.MAX_DESCRIPTION; i++) {
			longText.append('x');
		}
		fails(ActionException.TOO_LARGE, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'description': '" + longText + "'}");
		assertNull(explanationOf("Disease"));
	}

	/** A plain node's text is its notes (#2986): making a node plain, also one that already is, keeps it. */
	@Test
	public void makingANodePlainKeepsItsText() throws Exception {
		buildDiseaseTest();
		session.getNetwork().getNode("Disease").setExplanationDescription("from the registry");
		ok("set_explanation", "{'name': 'Disease', 'explanation': false}");
		assertEquals("from the registry", session.getNetwork().getNode("Disease").getExplanationDescription());

		ok("set_explanation", "{'name': 'Disease', 'explanation': true, 'description': 'why'}");
		ok("set_explanation", "{'name': 'Disease', 'explanation': false}");
		assertEquals("why", session.getNetwork().getNode("Disease").getExplanationDescription());
		ok("set_explanation", "{'name': 'Disease', 'explanation': false, 'description': 'from the registry'}");
		assertEquals("from the registry", session.getNetwork().getNode("Disease").getExplanationDescription());
	}
}
