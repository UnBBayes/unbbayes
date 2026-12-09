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
	 * A phrase whose evidence node was renamed or removed stays keyed by the old name, as in the
	 * core; sending back what describe_network lists must still work (TL review of #993).
	 */
	@Test
	public void phrasesForARenamedOrRemovedNodeCanBeSentBack() {
		buildDiseaseTest();
		ok("set_explanation", SET);
		ok("rename_node", "{'name': 'Test', 'new_name': 'Lab'}");
		JSONObject listed = explanationOf("Disease");
		assertEquals("Test", listed.getJSONArray("phrases").getJSONObject(0).getString("node"));
		ok("set_explanation", new JSONObject().put("name", "Disease").put("explanation", true)
				.put("description", "Edited").put("phrases", listed.getJSONArray("phrases")).toString());
		assertEquals("Edited", explanationOf("Disease").getString("description"));
		assertEquals("Test", explanationOf("Disease").getJSONArray("phrases").getJSONObject(0).getString("node"));
		ok("undo", null);
		assertEquals("Line one\nline #2", explanationOf("Disease").getString("description"));
		// a name the node has no phrase for is still refused
		fails(ActionException.UNKNOWN_NODE, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Nope', 'type': 'na', 'phrase': 'a'}]}");
		// and the old phrase can sit beside one for the renamed node
		ok("set_explanation", "{'name': 'Disease', 'explanation': true, 'phrases': ["
				+ "{'node': 'Test', 'type': 'trigger', 'phrase': 'old'}, {'node': 'Lab', 'type': 'necessary', 'phrase': 'new'}]}");
		assertEquals(2, explanationOf("Disease").getJSONArray("phrases").length());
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
				"{'name': 'Disease', 'explanation': false, 'description': 'text'}");
		fails(ActionException.UNKNOWN_NODE, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'phrases': [{'node': 'Nope', 'type': 'na', 'phrase': 'a'}]}");
		StringBuilder longText = new StringBuilder();
		for (int i = 0; i <= SetExplanation.MAX_DESCRIPTION; i++) {
			longText.append('x');
		}
		fails(ActionException.TOO_LARGE, "set_explanation",
				"{'name': 'Disease', 'explanation': true, 'description': '" + longText + "'}");
		assertNull(explanationOf("Disease"));
	}
}
