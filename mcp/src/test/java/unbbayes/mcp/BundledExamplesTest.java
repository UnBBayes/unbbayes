package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.json.JSONObject;
import org.junit.Test;

/**
 * A network the user names that lives in the bundled examples (the gallery's) opens by name, and a file that
 * is nowhere gets an error that says where files may live (#2287): in Rommel's Claude Desktop run the model
 * asked about {@code insurance.net}, could not open it, and asked for access to a folder, which the server
 * cannot grant.
 */
public class BundledExamplesTest {

	private static final String[] GALLERY = {"child", "hailfinder", "insurance", "sachs", "win95pts"};

	private McpTools tools(Path root, Path examples) throws Exception {
		return new McpTools(ServerConfig.parse(new String[] {"--root", root.toString(), "--examples", examples.toString()}));
	}

	private Path examplesWithTheGallery() throws Exception {
		Path examples = Files.createTempDirectory("unbbayes-examples").toRealPath();
		for (String name : GALLERY) {
			Files.copy(new File("../examples/gallery/bnlearn/" + name + ".net").toPath(), examples.resolve(name + ".net"));
		}
		return examples;
	}

	/** The extension's build copies the five gallery networks next to the others, with their README. */
	@Test
	public void theExtensionBuildBundlesTheGalleryNetworks() throws Exception {
		String script = new String(Files.readAllBytes(new File("extension/build.sh").toPath()), StandardCharsets.UTF_8);
		for (String name : GALLERY) {
			assertTrue(name + " is copied", script.contains(name));
			assertTrue(name + ".net exists", new File("../examples/gallery/bnlearn/" + name + ".net").isFile());
		}
		assertTrue("attribution goes along", script.contains("GALLERY-README.md"));
	}

	/** "insurance.net" opens by name from the examples, though the networks folder is empty. */
	@Test
	public void aBundledNetworkOpensByName() throws Exception {
		McpTools tools = tools(Files.createTempDirectory("unbbayes-nets").toRealPath(), examplesWithTheGallery());
		JSONObject open = tools.call("open_network", new JSONObject().put("path", "insurance.net"));
		assertTrue(open.toString(), open.getBoolean("ok"));
		assertEquals(27, open.getJSONObject("data").getJSONArray("nodes").length());
	}

	/** "insurance" with no extension opens the bundled insurance.net; the same for a file in the networks folder. */
	@Test
	public void aNameWithoutAnExtensionOpens() throws Exception {
		Path root = Files.createTempDirectory("unbbayes-nets").toRealPath();
		Files.copy(new File("../examples/bn/net/asia.net").toPath(), root.resolve("mine.net"));
		McpTools tools = tools(root, examplesWithTheGallery());
		JSONObject bundled = tools.call("open_network", new JSONObject().put("path", "insurance"));
		assertTrue(bundled.toString(), bundled.getBoolean("ok"));
		assertEquals(27, bundled.getJSONObject("data").getJSONArray("nodes").length());
		JSONObject own = tools.call("open_network", new JSONObject().put("path", "mine"));
		assertTrue(own.toString(), own.getBoolean("ok"));
		assertEquals(8, own.getJSONObject("data").getJSONArray("nodes").length());
	}

	/** A file of the same name in the networks folder wins over the bundled one. */
	@Test
	public void theNetworksFolderComesFirst() throws Exception {
		Path root = Files.createTempDirectory("unbbayes-nets").toRealPath();
		Files.copy(new File("../examples/bn/net/asia.net").toPath(), root.resolve("insurance.net"));
		JSONObject open = tools(root, examplesWithTheGallery()).call("open_network", new JSONObject().put("path", "insurance.net"));
		assertTrue(open.toString(), open.getBoolean("ok"));
		assertEquals("the user's own file, 8 nodes", 8, open.getJSONObject("data").getJSONArray("nodes").length());
	}

	/** A missing file: the error names the networks folder, the bundled names and what to do. */
	@Test
	public void aMissingFileSaysWhereFilesMayLive() throws Exception {
		Path root = Files.createTempDirectory("unbbayes-nets").toRealPath();
		JSONObject open = tools(root, examplesWithTheGallery()).call("open_network", new JSONObject().put("path", "nowhere.net"));
		assertFalse(open.toString(), open.getBoolean("ok"));
		assertEquals("io_error", open.getJSONObject("error").getString("code"));
		String hint = open.getJSONObject("error").getString("hint");
		assertTrue(hint, hint.contains(root.toString()));
		assertTrue(hint, hint.contains("insurance.net") && hint.contains("win95pts.net"));
		assertTrue(hint, hint.contains("copy it into the networks folder"));
		assertTrue(hint, hint.contains("cannot widen"));
	}

	/** A path outside every folder: refused as before, with the same where-to-put-it hint. */
	@Test
	public void aPathOutsideSaysWhereFilesMayLive() throws Exception {
		Path root = Files.createTempDirectory("unbbayes-nets").toRealPath();
		JSONObject open = tools(root, examplesWithTheGallery()).call("open_network", new JSONObject().put("path", "/etc/hosts"));
		assertEquals("path_not_allowed", open.getJSONObject("error").getString("code"));
		String hint = open.getJSONObject("error").getString("hint");
		assertTrue(hint, hint.contains(root.toString()) && hint.contains("sachs.net"));
	}

	/** A batch cannot save into the examples, whether its steps are a list or the same list as JSON text (#736). */
	@Test
	public void aBatchCannotSaveIntoTheExamples() throws Exception {
		Path examples = examplesWithTheGallery();
		McpTools tools = tools(Files.createTempDirectory("unbbayes-nets").toRealPath(), examples);
		assertTrue(tools.call("new_network", new JSONObject().put("name", "mine")).getBoolean("ok"));
		Path target = examples.resolve("mine.net");
		org.json.JSONArray steps = new org.json.JSONArray().put(new JSONObject().put("action", "save_network")
				.put("args", new JSONObject().put("path", target.toString())));
		for (Object actions : new Object[] {steps, steps.toString()}) {
			JSONObject refused = tools.call("batch", new JSONObject().put("actions", actions));
			assertTrue(refused.toString(), !refused.getBoolean("ok"));
			assertEquals("path_not_allowed", refused.getJSONObject("error").getString("code"));
			assertTrue("nothing was written", !Files.exists(target));
		}
	}

	/** Text that is no list still gets the action's own error. */
	@Test
	public void aBatchOfPlainTextIsRefusedByTheAction() throws Exception {
		McpTools tools = tools(Files.createTempDirectory("unbbayes-nets").toRealPath(), examplesWithTheGallery());
		assertTrue(tools.call("new_network", new JSONObject().put("name", "mine")).getBoolean("ok"));
		for (String actions : new String[] {"save it", "[{"}) {
			JSONObject refused = tools.call("batch", new JSONObject().put("actions", actions));
			assertEquals("invalid_arguments", refused.getJSONObject("error").getString("code"));
		}
	}
}
