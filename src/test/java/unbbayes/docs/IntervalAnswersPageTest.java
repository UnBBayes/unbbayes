package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;

/**
 * Tutorial test for "See how sure an answer is" ({@code docs/tutorials/interval-answers.md}) and its Portuguese
 * version ({@code docs/pt/respostas-em-intervalo.md}), #2856. It opens the network the page opens,
 * {@code examples/bn/net/DiseaseTest.net} with the side file of its ranges, and recomputes each table of the page: the
 * probability with {@code query}, the lowest and highest with {@code bounds}, the action the editor's box uses.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree.</b> Either the code changed a result, or the page or the
 * example was edited by hand.
 */
@RunWith(Parameterized.class)
public class IntervalAnswersPageTest {

	/** The example the page opens, relative to the project folder. */
	private static final String NETWORK = "examples/bn/net/DiseaseTest.net";

	/** The page shows percentages with two decimals. */
	private static final double PAGE_PRECISION = 0.005 + 1e-6;

	/** @return each page, with the headers of its tables: before evidence, the positive test, the negative test */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/tutorials/interval-answers.md", "Before evidence" },
			{ "docs/pt/respostas-em-intervalo.md", "Antes da evidência" },
		});
	}

	private final String pagePath;
	private final String beforeHeader;
	private final ActionRegistry actions = ActionRegistry.standard();
	private NetworkSession session;
	private TutorialPage page;

	/**
	 * @param pagePath     the page to check, relative to the project folder
	 * @param beforeHeader the first header of its table without evidence
	 */
	public IntervalAnswersPageTest(String pagePath, String beforeHeader) {
		this.pagePath = pagePath;
		this.beforeHeader = beforeHeader;
	}

	@Before
	public void openTheExample() throws Exception {
		page = TutorialPage.read(pagePath);
		File file = TutorialPage.projectFile(NETWORK);
		assertTrue("the network", file.isFile());
		assertTrue("the ranges, in the side file", new File(file.getPath() + ".provenance.json").isFile());
		session = new NetworkSession();
		run("open_network", new JSONObject().put("path", file.getAbsolutePath()));
	}

	private ActionResult run(String name, JSONObject args) {
		ActionResult result = actions.run(session, name, args);
		assertTrue(name + ": " + result, result.isOk());
		return result;
	}

	private JSONObject bounds(String node) {
		return run("bounds", new JSONObject().put("node", node)).getData();
	}

	/** Checks every row "Node = state" of the table with this first header: probability, lowest, highest, in percent. */
	private void assertTable(String firstHeader, int rows) {
		TutorialPage.Table table = page.tableWithColumn(firstHeader);
		assertNotNull(pagePath + " has a table headed " + firstHeader, table);
		assertEquals(table.where(), rows, table.rows().size());
		for (List<String> row : table.rows()) {
			String[] nodeAndState = row.get(0).split(" = ");
			String where = table.where() + ", " + row.get(0);
			JSONObject data = bounds(nodeAndState[0]);
			int state = indexOf(data.getJSONArray("states"), nodeAndState[1]);
			double probability = probability(nodeAndState[0], nodeAndState[1]);
			assertEquals(where + ", probability", 100 * probability, table.number(row, 1), PAGE_PRECISION);
			assertEquals(where + ", lowest", 100 * data.getJSONArray("lower").getDouble(state), table.number(row, 2),
					PAGE_PRECISION);
			assertEquals(where + ", highest", 100 * data.getJSONArray("upper").getDouble(state), table.number(row, 3),
					PAGE_PRECISION);
		}
	}

	private static int indexOf(JSONArray states, String state) {
		for (int s = 0; s < states.length(); s++) {
			if (states.getString(s).equals(state)) {
				return s;
			}
		}
		throw new AssertionError("no state " + state + " in " + states);
	}

	/** The probability {@code query} gives with the session's findings. */
	private double probability(String node, String state) {
		JSONObject data = run("query", new JSONObject().put("targets", new JSONArray().put(node))).getData();
		JSONObject posterior = data.getJSONArray("posteriors").getJSONObject(0);
		assertEquals(node, posterior.getString("node"));
		return posterior.getJSONArray("probabilities").getDouble(indexOf(posterior.getJSONArray("states"), state));
	}

	@Test
	public void everyTableIsWhatUnBBayesGives() {
		assertTable(beforeHeader, 2);
		run("set_evidence", new JSONObject("{\"evidence\": {\"Test\": \"positive\"}}"));
		assertTable("Test = positive", 2);
		run("set_evidence", new JSONObject("{\"evidence\": {\"Test\": \"negative\"}}"));
		assertTable("Test = negative", 1);
	}

	/** "Exact: every corner of the ranges was tried (8)." */
	@Test
	public void theMethodLineIsRight() {
		run("set_evidence", new JSONObject("{\"evidence\": {\"Test\": \"positive\"}}"));
		JSONObject data = bounds("Disease");
		assertEquals("exact", data.getString("method"));
		assertEquals(8, data.getLong("vertexCombinations"));
		assertTrue(pagePath, String.join("\n", page.lines()).contains("(8)"));
	}

	/** "If you change a table afterwards, the ranges of the rows you changed no longer apply": here, in another program. */
	@Test
	public void aRowChangedOutsideLosesItsRange() throws Exception {
		File folder = java.nio.file.Files.createTempDirectory("interval-answers").toFile();
		File net = new File(folder, "DiseaseTest.net");
		File side = new File(folder, "DiseaseTest.net.provenance.json");
		try {
			File original = TutorialPage.projectFile(NETWORK);
			String text = new String(java.nio.file.Files.readAllBytes(original.toPath()), "UTF-8");
			assertTrue("the row to change", text.contains("0.01 0.99"));
			java.nio.file.Files.write(net.toPath(), text.replace("0.01 0.99", "0.3 0.7").getBytes("UTF-8"));
			java.nio.file.Files.copy(new File(original.getPath() + ".provenance.json").toPath(), side.toPath());
			session = new NetworkSession();
			run("open_network", new JSONObject().put("path", net.getAbsolutePath()));
			JSONObject data = bounds("Disease");
			assertEquals("the changed row is one number", data.getJSONArray("lower").getDouble(0),
					data.getJSONArray("upper").getDouble(0), 0);
			JSONObject test = bounds("Test");
			assertFalse("the other table keeps its ranges",
					test.getJSONArray("lower").getDouble(0) == test.getJSONArray("upper").getDouble(0));
		} finally {
			net.delete();
			side.delete();
			folder.delete();
		}
	}
}
