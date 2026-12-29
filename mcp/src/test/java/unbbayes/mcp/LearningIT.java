package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assume.assumeTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * The learning tools with a real learner (#736): starts the packaged server with the published Learning
 * plug-in on the class path, without a window, and runs the calls of the tutorial's step 11.
 * {@code -Dunbbayes.learning.jar} names the plug-in's jar (CI gets it with
 * {@code tools/release/mcp/fetch-learning.sh}); without it these tests are skipped.
 */
public class LearningIT {

	private static final Pattern CLASS_LOAD = Pattern.compile("\\[class,load\\]\\s+(\\S+)\\s");
	private static final Pattern TOOL_CALL = Pattern.compile("(?m)^\\[tool\\] (\\w+) (\\{.*\\})$");
	private static final File DOCS = new File(System.getProperty("basedir", "."), "../docs");

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private File learning;
	private Path root;

	@Before
	public void setUp() throws Exception {
		String jar = System.getProperty("unbbayes.learning.jar", "");
		assumeTrue("no -Dunbbayes.learning.jar", !jar.isEmpty());
		learning = new File(jar);
		assertTrue("not a file: " + jar, learning.isFile());
		root = folder.newFolder("networks").toPath();
	}

	/** One tools/call. */
	private static JSONObject call(String tool, String arguments) {
		return new JSONObject().put("method", "tools/call")
				.put("params", new JSONObject().put("name", tool).put("arguments", new JSONObject(arguments)));
	}

	/**
	 * Sends the requests to a new server, checks that it loaded no class of Swing's user interface, and
	 * returns the results in order. The core's undo history uses {@code javax.swing.undo} and its listener
	 * type, which are plain data classes and open nothing.
	 */
	private List<JSONObject> serve(List<JSONObject> requests) throws Exception {
		File in = folder.newFile();
		File out = folder.newFile();
		File err = folder.newFile();
		File classes = folder.newFile();
		StringBuilder lines = new StringBuilder();
		for (int i = 0; i < requests.size(); i++) {
			lines.append(requests.get(i).put("jsonrpc", "2.0").put("id", i)).append('\n');
		}
		Files.write(in.toPath(), lines.toString().getBytes(StandardCharsets.UTF_8));
		String server = System.getProperty("unbbayes.mcp.jar", "target/unbbayes-mcp.jar");
		// the plug-in on the class path by hand; smoke-test.sh checks the downloads, which find it in lib/ (#1008)
		ProcessBuilder builder = new ProcessBuilder(
				System.getProperty("java.home") + File.separator + "bin" + File.separator + "java",
				"-Djava.awt.headless=true", "-Xlog:class+load=info:file=" + classes.getAbsolutePath(),
				"-cp", server + File.pathSeparator + learning, "unbbayes.mcp.McpMain", "--root", root.toString());
		builder.environment().remove("DISPLAY");
		Process process = builder.redirectInput(in).redirectOutput(out).redirectError(err).start();
		try {
			assertTrue("the server did not end", process.waitFor(120, TimeUnit.SECONDS));
		} finally {
			process.destroyForcibly();
		}
		List<String> answers = Files.readAllLines(out.toPath(), StandardCharsets.UTF_8);
		assertEquals(new String(Files.readAllBytes(err.toPath()), StandardCharsets.UTF_8), requests.size(), answers.size());

		Set<String> window = new TreeSet<String>();
		int loaded = 0;
		Matcher matcher = CLASS_LOAD.matcher(new String(Files.readAllBytes(classes.toPath()), StandardCharsets.UTF_8));
		while (matcher.find()) {
			String name = matcher.group(1);
			loaded++;
			if (name.startsWith("javax.swing.") && !name.startsWith("javax.swing.undo.")
					&& !name.equals("javax.swing.event.UndoableEditListener")) {
				window.add(name);
			}
		}
		assertTrue("no class in the log: the check below would mean nothing", loaded > 500);
		assertEquals("Swing classes loaded", Collections.<String>emptySet(), window);

		List<JSONObject> ret = new ArrayList<JSONObject>();
		for (String answer : answers) {
			ret.add(new JSONObject(answer).getJSONObject("result"));
		}
		return ret;
	}

	/** The result of a call that worked, after checking it against the tool's declared shape. */
	private static JSONObject ok(JSONObject request, JSONObject result) {
		String tool = request.getJSONObject("params").getString("name");
		JSONObject structured = result.getJSONObject("structuredContent");
		assertTrue(structured.toString(), structured.getBoolean("ok"));
		assertEquals(Collections.emptyList(), OutputSchemaTest.validate(structured, McpOutputSchemas.of(tool), tool));
		return structured;
	}

	private static double snow(JSONObject cpt) {
		JSONObject data = cpt.getJSONObject("data");
		int yes = data.getJSONArray("states").toList().indexOf("yes");
		return data.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(yes);
	}

	/** Step 11 of the tutorial, in both languages, gives the numbers the page shows. */
	@Test
	public void testTutorialStep() throws Exception {
		for (String page : new String[] {"tutorials/mcp.md", "pt/tutorial-mcp.md"}) {
			String text = new String(Files.readAllBytes(new File(DOCS, page).toPath()), StandardCharsets.UTF_8);
			int start = text.indexOf("\n## 11. ");
			assertTrue(page + " has no step 11", start >= 0);
			String step = text.substring(start, text.indexOf("\n## ", start + 1));
			Files.copy(new File(DOCS, "assets/mcp-tutorial/learning/trains.csv").toPath(), root.resolve("trains.csv"),
					java.nio.file.StandardCopyOption.REPLACE_EXISTING);

			List<JSONObject> requests = new ArrayList<JSONObject>();
			Matcher matcher = TOOL_CALL.matcher(step);
			while (matcher.find()) {
				requests.add(call(matcher.group(1), matcher.group(2)));
			}
			assertEquals(page, 10, requests.size());
			// the table's first row: the default weight, after taking the last fit back
			requests.add(call("undo", "{}"));
			requests.add(call("fit_cpts", "{\"data\": \"trains\"}"));
			requests.add(call("get_cpt", "{\"node\": \"Snow\"}"));
			List<JSONObject> results = serve(requests);
			List<JSONObject> answers = new ArrayList<JSONObject>();
			for (int i = 0; i < results.size(); i++) {
				answers.add(ok(requests.get(i), results.get(i)));
			}

			assertEquals("[[\"Snow\",\"TrainLate\"],[\"TrainLate\",\"MeetingMissed\"]]",
					answers.get(2).getJSONObject("data").getJSONArray("arcs").toString());
			String query = answers.get(3).getString("summary");
			assertEquals("P(Snow | MeetingMissed = yes) = no 0.484688, yes 0.515312.", query);
			assertTrue(page + " quotes the answer", step.replace('\n', ' ').contains(query.substring(0, query.length() - 1)));
			char point = page.startsWith("pt/") ? ',' : '.';
			double[] shown = {snow(answers.get(12)), snow(answers.get(6)), snow(answers.get(9))};
			double[] expected = {0.2006, 0.2273, 0.4727};
			for (int i = 0; i < shown.length; i++) {
				assertEquals(expected[i], shown[i], 5e-5);
				assertTrue(page + " shows " + expected[i],
						step.contains(" | " + String.valueOf(expected[i]).replace('.', point) + " |"));
			}
		}
	}

	/** tools/list and the instructions with the plug-in, and a fit with missing values, which runs inference. */
	@Test
	public void testToolsAreOfferedAndMissingValuesAreFitted() throws Exception {
		List<JSONObject> requests = new ArrayList<JSONObject>();
		requests.add(new JSONObject().put("method", "initialize").put("params", new JSONObject()
				.put("protocolVersion", "2025-06-18").put("capabilities", new JSONObject())
				.put("clientInfo", new JSONObject().put("name", "test").put("version", "1"))));
		requests.add(new JSONObject().put("method", "tools/list"));
		requests.add(call("create_network", "{\"name\": \"Two\", \"nodes\": [{\"name\": \"A\", \"states\": [\"y\", \"n\"]},"
				+ " {\"name\": \"B\", \"states\": [\"y\", \"n\"], \"parents\": [\"A\"]}]}"));
		requests.add(call("load_data", "{\"columns\": [\"A\", \"B\", \"C\"], \"rows\": [[\"y\", \"y\", 1], [\"n\", null, 2],"
				+ " [null, \"n\", 3], [\"n\", \"n\", 4]]}"));
		requests.add(call("fit_cpts", "{}"));
		List<JSONObject> results = serve(requests);

		assertEquals(McpServer.INSTRUCTIONS + McpTools.LEARNING_INSTALLED, results.get(0).getString("instructions"));
		Set<String> offered = new TreeSet<String>();
		JSONArray tools = results.get(1).getJSONArray("tools");
		for (int i = 0; i < tools.length(); i++) {
			JSONObject tool = tools.getJSONObject(i);
			if (McpTools.LEARNING_TOOLS.contains(tool.getString("name"))) {
				offered.add(tool.getString("name"));
				assertTrue(tool.getString("description").startsWith(McpHints.all().get(tool.getString("name"))));
				assertNotNull(tool.optJSONObject("outputSchema"));
			}
		}
		assertEquals(McpTools.LEARNING_TOOLS, offered);
		for (int i = 2; i < requests.size(); i++) {
			ok(requests.get(i), results.get(i));
		}
		JSONObject fit = results.get(4).getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(2, fit.getInt("rowsWithMissingValues"));
		assertTrue(fit.toString(), fit.getInt("emIterations") > 0);
		assertEquals("[\"C\"]", fit.getJSONArray("ignoredColumns").toString());
	}
}
