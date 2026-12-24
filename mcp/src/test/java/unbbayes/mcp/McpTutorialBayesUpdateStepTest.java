package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * The second half of the MCP tutorial's step 2, "A second result, and one you aren't sure of" (#2228), in English and in
 * Portuguese. The page is the source of truth: the test runs its {@code [tool]} lines and compares the results with its
 * table. It also checks the names of the prompts in step 7.
 */
public class McpTutorialBayesUpdateStepTest {

	private static final File DOCS = new File(System.getProperty("basedir", "."), "../docs");
	private static final Pattern TOOL = Pattern.compile("(?m)^\\[tool\\] (\\w+) (\\{.*\\})$");
	/** A row of the table: what we know, and a percentage. */
	private static final Pattern ROW = Pattern.compile("(?m)^\\| [^|]+ \\| ([0-9.,]+)% \\|$");

	private static String part(String page, String heading, String end) throws Exception {
		String text = new String(Files.readAllBytes(new File(DOCS, page).toPath()), StandardCharsets.UTF_8);
		int start = text.indexOf(heading);
		assertTrue(page + " has " + heading.trim(), start >= 0);
		return text.substring(start, text.indexOf(end, start + 1));
	}

	private static void check(String page, String heading) throws Exception {
		String step = part(page, heading, "\n## ");
		McpTools tools = Fixtures.tools(ServerConfig.of(Fixtures.root()));
		List<JSONObject> answers = new ArrayList<JSONObject>();
		Matcher call = TOOL.matcher(step);
		while (call.find()) {
			JSONObject answer = tools.call(call.group(1), new JSONObject(call.group(2)));
			assertTrue(page + ": " + call.group() + ": " + answer, answer.getBoolean("ok"));
			answers.add(answer);
		}
		assertEquals(page, 3, answers.size());
		JSONObject update = answers.get(0).getJSONObject("data");
		JSONArray steps = update.getJSONArray("steps");
		JSONObject cancer = answers.get(2).getJSONObject("data").getJSONArray("posteriors").getJSONObject(0);
		assertEquals("Cancer", cancer.getString("node"));
		assertEquals("yes", cancer.getJSONArray("states").getString(0));
		// Bayes' rule by hand: 0.7 x P(cancer | both positive) + 0.3 x P(cancer | positive, negative)
		double both = 0.01 * 0.8 * 0.8 / (0.01 * 0.8 * 0.8 + 0.99 * 0.096 * 0.096);
		double one = 0.01 * 0.8 * 0.2 / (0.01 * 0.8 * 0.2 + 0.99 * 0.096 * 0.904);
		assertEquals(0.7 * both + 0.3 * one, cancer.getJSONArray("probabilities").getDouble(0), 1e-6);

		double[] expected = {update.getDouble("prior"), steps.getJSONObject(0).getDouble("posterior"),
				steps.getJSONObject(1).getDouble("posterior"), cancer.getJSONArray("probabilities").getDouble(0)};
		Matcher row = ROW.matcher(step);
		for (double value : expected) {
			assertTrue(page + " has a row for " + value, row.find());
			String shown = row.group(1).replace(',', '.');
			int decimals = shown.indexOf('.') < 0 ? 0 : shown.length() - shown.indexOf('.') - 1;
			assertEquals(page + " shows " + row.group(1), 100 * value, Double.parseDouble(shown), 0.5 * Math.pow(10, -decimals) + 1e-9);
		}
	}

	@Test
	public void englishStepMatchesTheServer() throws Exception {
		check("tutorials/mcp.md", "\n### A second result");
	}

	@Test
	public void portugueseStepMatchesTheServer() throws Exception {
		check("pt/tutorial-mcp.md", "\n### Um segundo resultado");
	}

	/** Step 7 lists the server's prompts, all of them, in both languages. */
	@Test
	public void theStepListsEveryPrompt() throws Exception {
		JSONArray prompts = McpPrompts.list();
		for (String page : new String[] {"tutorials/mcp.md", "pt/tutorial-mcp.md"}) {
			String step = part(page, "\n## 7. ", "\n## ");
			for (int i = 0; i < prompts.length(); i++) {
				String name = prompts.getJSONObject(i).getString("name");
				assertTrue(page + " lists " + name, step.contains("\n| `" + name + "` | "));
			}
		}
	}
}
