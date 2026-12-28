package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONObject;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Step 12 of the MCP tutorial, "A number" (#2803), in English and in Portuguese: runs the step's {@code [tool]} lines through the
 * action registry, the same actions that the MCP server serves, and checks that the page gives their answers.
 */
public class McpTutorialNumberStepTest {

	/** A tool line of a transcript: {@code [tool] name {json}}. */
	private static final Pattern TOOL = Pattern.compile("^\\[tool\\] (\\w+) (\\{.*\\})$");

	private static void checkPage(String path, char decimal) throws Exception {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		List<String> answers = new ArrayList<String>();
		StringBuilder text = new StringBuilder();
		boolean in = false;
		for (String line : TutorialPage.read(path).lines()) {
			if (line.startsWith("## ")) {
				in = line.startsWith("## 12. ");
			}
			Matcher tool = TOOL.matcher(line.trim());
			if (!in) {
				continue;
			}
			if (!tool.matches()) {
				text.append(line).append('\n');
				continue;
			}
			ActionResult result = actions.run(session, tool.group(1), new JSONObject(tool.group(2)));
			assertTrue(line + " failed: " + result, result.isOk());
			if ("query".equals(tool.group(1))) {
				JSONObject faulty = result.getData().getJSONArray("posteriors").getJSONObject(0);
				assertEquals(line, "exact", faulty.getString("precision"));
				answers.add(String.format(Locale.ROOT, "%.2f%%", 100 * faulty.getJSONArray("probabilities").getDouble(0)).replace('.', decimal));
			}
		}
		assertEquals("the step's queries", 2, answers.size());
		for (String answer : answers) {
			assertTrue(path + " says " + answer, text.indexOf(answer) >= 0);
		}
		assertEquals("the intervals that the step names", 32, session.getNetwork().getNode("Temperature").getStatesSize());
		assertTrue("no table is left to fill in", session.nodesWithDefaultTables().isEmpty());
	}

	@Test
	public void english() throws Exception {
		checkPage("docs/tutorials/mcp.md", '.');
	}

	@Test
	public void portuguese() throws Exception {
		checkPage("docs/pt/tutorial-mcp.md", ',');
	}
}
