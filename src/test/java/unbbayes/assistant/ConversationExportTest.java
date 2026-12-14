package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Tests the conversation export (#1724) without a model: a log built by hand. */
public class ConversationExportTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private static final String KEY = "AIzaTEST-not-a-real-key-123456";
	private static final String TOKEN = "ghp_TESTTOKEN0000111122223333";
	private static final String HOME = "/Users/someone";

	/** A log with one question, an answer with a good and a failed tool call, at fixed times. */
	private static ConversationLog log() {
		final long[] t = { 1765700000000L };
		ConversationLog log = new ConversationLog(() -> t[0] += 1000);
		log.networkBefore("net\n{\n}\nnode Flu\n{\n}\n");
		log.networkBefore("ignored: only the first call counts");
		log.user("# Add fever\nand open " + HOME + "/nets/flu.net");
		Assistant.Turn turn = new Assistant.Turn("Fever added, linked from Flu.",
				Arrays.asList(
						new Assistant.Step("add_node", new JSONObject("{\"name\":\"Fever\",\"states\":[\"yes\",\"no\"]}"),
								true, "Added node Fever"),
						new Assistant.Step("add_edge", new JSONObject("{\"from\":\"Flu\",\"to\":\"Nope\"}"), false,
								"no node named 'Nope'")),
				null, Collections.<Assistant.Change>emptyList(), Collections.singletonList("0.37"),
				Collections.singletonList("https://unbbayes.org/unbbayes/user-guide/assistant/"));
		log.answer(turn);
		log.error("localhost: error 500 (model crashed)");
		return log;
	}

	private static ConversationExport export(ConversationExport.Parts parts) {
		AssistantSettings settings = AssistantSettings.of(Provider.GEMINI, KEY);
		settings.setModel("gemini-test");
		settings.setBaseUrl("https://example.test/v1?key=" + KEY);
		Map<String, String> env = new HashMap<String, String>();
		env.put("GITHUB_TOKEN", TOKEN);
		env.put("PATH", "/usr/bin:/bin");
		return new ConversationExport(log(),
				ConversationExport.Info.of(settings, true, "4.50.0-SNAPSHOT", Locale.ENGLISH), parts,
				"You are the UnBBayes Assistant.", "net\n{\n}\nnode Flu\n{\n}\nnode Fever\n{\n}\n", KEY, HOME, env);
	}

	/** The JSON has the model and version and every tool call with its result or error. */
	@Test
	public void jsonHasTheModelAndEveryToolCall() {
		JSONObject json = new JSONObject(export(new ConversationExport.Parts()).toJSON().toString());
		JSONObject assistant = json.getJSONObject("assistant");
		assertEquals("gemini-test", assistant.getString("model"));
		assertEquals("GEMINI", assistant.getString("provider"));
		assertEquals("4.50.0-SNAPSHOT", assistant.getString("unbbayesVersion"));
		assertTrue(assistant.getJSONObject("settings").getBoolean("stepByStep"));
		JSONArray entries = json.getJSONArray("entries");
		assertEquals(3, entries.length());
		assertEquals("user", entries.getJSONObject(0).getString("kind"));
		assertEquals("2025-12-14T08:13:21Z", entries.getJSONObject(0).getString("time"));
		JSONArray calls = entries.getJSONObject(1).getJSONArray("toolCalls");
		assertEquals(2, calls.length());
		assertEquals("add_node", calls.getJSONObject(0).getString("tool"));
		assertEquals("Added node Fever", calls.getJSONObject(0).getString("result"));
		assertEquals("Fever", calls.getJSONObject(0).getJSONObject("arguments").getString("name"));
		assertFalse(calls.getJSONObject(1).getBoolean("ok"));
		assertEquals("no node named 'Nope'", calls.getJSONObject(1).getString("error"));
		assertEquals("0.37", entries.getJSONObject(1).getJSONArray("unsupportedNumbers").getString(0));
		assertEquals(1, entries.getJSONObject(1).getJSONArray("sources").length());
		assertEquals("error", entries.getJSONObject(2).getString("kind"));
		assertTrue(json.getString("networkBefore").contains("node Flu"));
		assertFalse(json.getString("networkBefore").contains("Fever"));
		assertTrue(json.getString("networkAfter").contains("node Fever"));
		assertFalse("off by default", json.has("systemPrompt"));
	}

	/**
	 * The Markdown renders: CommonMark reads the user's heading as a quote, closes every code
	 * block, and keeps the network sections as headings.
	 */
	@Test
	public void markdownRenders() {
		String md = export(new ConversationExport.Parts()).toMarkdown();
		String html = HtmlRenderer.builder().build().render(Parser.builder().build().parse(md));
		assertTrue(html, html.contains("<h1>UnBBayes Assistant conversation</h1>"));
		assertTrue(html, html.contains("<blockquote>"));
		assertFalse("the user's '# Add fever' is not a heading", html.contains("<h1>Add fever</h1>"));
		assertTrue(html, html.contains("<code class=\"language-json\">"));
		assertTrue(html, html.contains("<h2>Network before</h2>"));
		assertTrue(html, html.contains("<h2>Network after</h2>"));
		assertTrue(md, md.contains("Error: no node named 'Nope'"));
		assertTrue(md, md.contains("**Not from UnBBayes:** 0.37"));
	}

	/** No key, token or home path reaches any file, whatever parts are chosen. */
	@Test
	public void noKeyTokenOrHomePathInTheFiles() throws Exception {
		ConversationExport.Parts all = new ConversationExport.Parts();
		all.systemPrompt = true;
		ConversationExport.Saved saved = export(all).save(folder.getRoot(), "c");
		assertEquals(4, saved.files().size());
		for (File f : saved.files()) {
			String text = new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
			assertFalse(f.getName() + " has the key", text.contains(KEY));
			assertFalse(f.getName() + " has the token", text.contains(TOKEN));
			assertFalse(f.getName() + " has the home path", text.contains(HOME));
		}
		String md = new String(Files.readAllBytes(saved.markdown.toPath()), StandardCharsets.UTF_8);
		assertTrue(md, md.contains("~/nets/flu.net"));
		JSONObject json = new JSONObject(new String(Files.readAllBytes(saved.json.toPath()), StandardCharsets.UTF_8));
		assertEquals("https://example.test/v1", json.getJSONObject("assistant").getString("server"));
		assertEquals("You are the UnBBayes Assistant.", json.getString("systemPrompt"));
	}

	/** Parts left out are left out of both files and no .net file is written. */
	@Test
	public void partsLeftOutAreNotWritten() throws Exception {
		ConversationExport.Parts none = new ConversationExport.Parts();
		none.networks = false;
		none.sources = false;
		ConversationExport.Saved saved = export(none).save(folder.getRoot(), "c");
		assertNull(saved.before);
		assertNull(saved.after);
		assertEquals(2, saved.files().size());
		JSONObject json = new JSONObject(new String(Files.readAllBytes(saved.json.toPath()), StandardCharsets.UTF_8));
		assertFalse(json.has("networkBefore"));
		assertFalse(json.getJSONArray("entries").getJSONObject(1).has("sources"));
		String md = new String(Files.readAllBytes(saved.markdown.toPath()), StandardCharsets.UTF_8);
		assertFalse(md, md.contains("Network before"));
		assertFalse(md, md.contains("user-guide/assistant"));
	}

	/** A file name for a save carries the date and time, and the log forgets everything on clear. */
	@Test
	public void baseNameAndClear() {
		assertTrue(ConversationExport.baseName(0L).startsWith("unbbayes-assistant-19"));
		ConversationLog log = log();
		assertNotNull(log.getNetworkBefore());
		log.clear();
		assertTrue(log.isEmpty());
		assertNull(log.getNetworkBefore());
		log.networkBefore("again");
		assertEquals("again", log.getNetworkBefore());
	}
}
