package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Step 9 of the MCP tutorial, "How sure is the answer?" (#2589, C4 of the interval answers), in English and in
 * Portuguese. The page is the source of truth (as for every {@link TutorialPage} test): the test reads the
 * {@code [tool]} lines of the step's code block, runs each one through the action registry, the same actions the
 * MCP server serves, and compares the {@code bounds} result with the step's table. It also checks the step's two
 * other claims: the summary line it quotes, and that the ranges give the same bounds after a save and an open.
 * <p>
 * The numbers are the known-answer example of {@code docs/design/interval-answers.md}: P(Disease = yes | Test =
 * positive) in [0.050686, 0.392562], method exact, 8 corners.
 */
public class McpTutorialBoundsStepTest {

	private static final String EN = "docs/tutorials/mcp.md";
	private static final String PT = "docs/pt/tutorial-mcp.md";

	/** A tool line of a transcript: {@code [tool] name {json}}. */
	private static final Pattern TOOL = Pattern.compile("^\\[tool\\] (\\w+) (\\{.*\\})$");

	/** The page's numbers have six decimals. */
	private static final double PAGE_PRECISION = 5e-7;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The lines of step 9, from its heading to the next {@code ## } heading. */
	private static List<String> step(String path) throws Exception {
		List<String> ret = new ArrayList<String>();
		boolean in = false;
		for (String line : TutorialPage.read(path).lines()) {
			if (line.startsWith("## ")) {
				in = line.startsWith("## 9. ");
				if (in) {
					ret.add(line);
				}
				continue;
			}
			if (in) {
				ret.add(line);
			}
		}
		assertTrue(path + " has a step 9", !ret.isEmpty());
		return ret;
	}

	/** Runs the step's tool lines on a fresh session and returns it; the last call's result is in {@code last}. */
	private static NetworkSession run(ActionRegistry actions, List<String> step, ActionResult[] last) {
		NetworkSession session = new NetworkSession();
		int calls = 0;
		for (String line : step) {
			Matcher tool = TOOL.matcher(line.trim());
			if (!tool.matches()) {
				continue;
			}
			calls++;
			ActionResult result = actions.run(session, tool.group(1), new JSONObject(tool.group(2)));
			assertTrue(line + " failed: " + result, result.isOk());
			last[0] = result;
		}
		assertEquals("the step's tool calls", 8, calls);
		assertEquals("bounds", last[0].getAction());
		return session;
	}

	/** The step's table, by its first column ("Disease"): state to {lowest, highest}. */
	private static void assertTableMatches(String path, List<String> step, JSONObject bounds) {
		TutorialPage.Table table = null;
		for (TutorialPage.Table t : tablesOf(step)) {
			if (!t.header().isEmpty() && "Disease".equals(t.header().get(0))) {
				table = t;
			}
		}
		assertTrue(path + ": step 9 has a table headed Disease", table != null);
		JSONArray states = bounds.getJSONArray("states");
		assertEquals(path + ": one row per state", states.length(), table.rows().size());
		for (List<String> row : table.rows()) {
			int state = -1;
			for (int s = 0; s < states.length(); s++) {
				if (states.getString(s).equals(row.get(0))) {
					state = s;
				}
			}
			assertTrue(path + ": unknown state " + row.get(0), state >= 0);
			assertEquals(path + " lowest, " + row.get(0), bounds.getJSONArray("lower").getDouble(state),
					table.number(row, 1), PAGE_PRECISION);
			assertEquals(path + " highest, " + row.get(0), bounds.getJSONArray("upper").getDouble(state),
					table.number(row, 2), PAGE_PRECISION);
		}
	}

	/** The tables inside the step only, read by {@link TutorialPage}'s own parser. */
	private static List<TutorialPage.Table> tablesOf(List<String> step) {
		return TutorialPage.ofLines("step 9", step).tables();
	}

	private void checkPage(String path) throws Exception {
		ActionRegistry actions = ActionRegistry.standard();
		List<String> step = step(path);
		ActionResult[] last = new ActionResult[1];
		NetworkSession session = run(actions, step, last);
		JSONObject bounds = last[0].getData();
		assertEquals("exact", bounds.getString("method"));
		assertEquals(8, bounds.getLong("vertexCombinations"));
		assertTableMatches(path, step, bounds);
		// the summary the step quotes, word for word
		String quoted = "\"" + last[0].getSummary() + "\"";
		boolean found = false;
		for (String line : step) {
			found |= line.contains(quoted);
		}
		assertTrue(path + " quotes the summary " + quoted, found);

		// "the same answer after save_network and open_network"
		File saved = new File(folder.getRoot(), "DiseaseTest.net");
		assertTrue(actions.run(session, "save_network", new JSONObject().put("path", saved.getAbsolutePath())).isOk());
		assertTrue("the ranges are in the side file", new File(saved.getPath() + ".provenance.json").isFile());
		NetworkSession reopened = new NetworkSession();
		assertTrue(actions.run(reopened, "open_network", new JSONObject().put("path", saved.getAbsolutePath())).isOk());
		assertTrue(actions.run(reopened, "set_evidence", new JSONObject("{\"evidence\": {\"Test\": \"positive\"}}"))
				.isOk());
		ActionResult again = actions.run(reopened, "bounds", new JSONObject().put("node", "Disease"));
		assertTrue(again.toString(), again.isOk());
		assertEquals(last[0].getSummary(), again.getSummary());
		assertTableMatches(path, step, again.getData());
	}

	/** The English step's calls give the numbers of its table. */
	@Test
	public void englishStepMatchesTheServer() throws Exception {
		checkPage(EN);
	}

	/** The Portuguese step's calls give the numbers of its table (decimal commas). */
	@Test
	public void portugueseStepMatchesTheServer() throws Exception {
		checkPage(PT);
	}
}
