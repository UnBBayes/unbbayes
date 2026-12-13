package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * The extension installs with no saved settings (the networks-folder setting is optional): the server then
 * works in {@code Documents/UnBBayes} of the user's home, made if missing, and can open the bundled examples,
 * which it never writes into. Never the home folder or the working directory.
 */
public class ExtensionDefaultFolderTest {

	private String oldHome;
	private Path home;
	private Path examples;

	@Before
	public void setUp() throws Exception {
		oldHome = System.getProperty("user.home");
		home = Files.createTempDirectory("unbbayes-home").toRealPath();
		System.setProperty("user.home", home.toString());
		examples = Files.createTempDirectory("unbbayes-examples").toRealPath();
		Files.copy(new File("../examples/bn/net/asia.net").toPath(), examples.resolve("asia.net"));
	}

	@After
	public void tearDown() {
		System.setProperty("user.home", oldHome);
	}

	/** The arguments Claude Desktop passes for an install with nothing saved, as the manifest says them. */
	private String[] unsetArgs(String networksFolder) throws Exception {
		JSONObject manifest = new JSONObject(new String(Files.readAllBytes(new File("extension/manifest.json").toPath()),
				StandardCharsets.UTF_8));
		org.json.JSONArray args = manifest.getJSONObject("server").getJSONObject("mcp_config").getJSONArray("args");
		String[] ret = new String[args.length()];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = args.getString(i).replace("${user_config.networks_folder}", networksFolder)
					.replace("${__dirname}/server/examples", examples.toString());
		}
		return ret;
	}

	private void assertDefaultFolder(String networksFolder) throws Exception {
		ServerConfig config = ServerConfig.parse(unsetArgs(networksFolder));
		Path expected = home.resolve("Documents").resolve("UnBBayes").toRealPath();
		assertEquals(java.util.Collections.singletonList(expected), config.getRoots());
		assertTrue("made on first start", Files.isDirectory(expected));
		assertEquals(java.util.Collections.singletonList(examples), config.getReadOnlyRoots());
		assertFalse("never the home folder", config.getRoots().contains(home));
	}

	/** The setting arrives blank, or as the unfilled placeholder: the default folder is used. */
	@Test
	public void noSavedSettingUsesDocumentsUnBBayes() throws Exception {
		assertDefaultFolder("");
		assertDefaultFolder("${user_config.networks_folder}");
	}

	/** A launcher that drops the empty argument leaves "--root --examples DIR": still the default folder. */
	@Test
	public void aDroppedEmptyArgumentIsTolerated() throws Exception {
		ServerConfig config = ServerConfig.parse(new String[] {"--create-roots", "--root", "--examples", examples.toString()});
		assertEquals(1, config.getRoots().size());
		assertTrue(config.getRoots().get(0).endsWith(java.nio.file.Paths.get("Documents", "UnBBayes")));
	}

	/** Without --create-roots a missing --root is still an error (the zips and the HTTP server). */
	@Test(expected = IllegalArgumentException.class)
	public void withoutCreateRootsARootIsStillRequired() {
		ServerConfig.parse(new String[] {"--root", ""});
	}

	/** A folder the user chose is used as before, not the default one. */
	@Test
	public void aChosenFolderWins() throws Exception {
		Path chosen = Files.createTempDirectory("unbbayes-chosen").toRealPath();
		ServerConfig config = ServerConfig.parse(unsetArgs(chosen.toString()));
		assertEquals(java.util.Collections.singletonList(chosen), config.getRoots());
		assertFalse(Files.exists(home.resolve("Documents")));
	}

	/** With no setting: a bundled example opens, a path outside the folders is refused, saving into the examples is refused. */
	@Test
	public void opensAnExampleAndRefusesOutsideAndSavingIntoExamples() throws Exception {
		McpTools tools = new McpTools(ServerConfig.parse(unsetArgs("")));
		JSONObject open = tools.call("open_network", new JSONObject().put("path", examples.resolve("asia.net").toString()));
		assertTrue(open.toString(), open.getBoolean("ok"));

		JSONObject outside = tools.call("open_network", new JSONObject().put("path", "/etc/hosts"));
		assertFalse(outside.getBoolean("ok"));
		assertEquals("path_not_allowed", outside.getJSONObject("error").getString("code"));
		JSONObject up = tools.call("open_network", new JSONObject().put("path", "../../etc/hosts"));
		assertFalse(up.getBoolean("ok"));

		JSONObject intoExamples = tools.call("save_network", new JSONObject().put("path", examples.resolve("copy.net").toString()));
		assertFalse(intoExamples.toString(), intoExamples.getBoolean("ok"));
		assertFalse(Files.exists(examples.resolve("copy.net")));

		// a plain file name goes to the user's folder
		JSONObject saved = tools.call("save_network", new JSONObject().put("path", "mine.net"));
		assertTrue(saved.toString(), saved.getBoolean("ok"));
		assertTrue(Files.exists(home.resolve("Documents").resolve("UnBBayes").resolve("mine.net")));
	}

	private McpTools toolsWithNoSetting() throws Exception {
		return new McpTools(ServerConfig.parse(unsetArgs("")));
	}

	private void assertRefused(JSONObject result) {
		assertFalse(result.toString(), result.getBoolean("ok"));
		assertEquals(result.toString(), "path_not_allowed", result.getJSONObject("error").getString("code"));
	}

	/** Saving into the examples through batch, nested batch, or with no path (after opening an example) is refused. */
	@Test
	public void batchAndPathlessSaveCannotWriteIntoTheExamples() throws Exception {
		McpTools tools = toolsWithNoSetting();
		java.io.File example = examples.resolve("asia.net").toFile();
		byte[] before = Files.readAllBytes(example.toPath());
		tools.call("open_network", new JSONObject().put("path", example.getPath()));

		JSONObject save = new JSONObject().put("action", "save_network")
				.put("args", new JSONObject().put("path", examples.resolve("copy.net").toString()));
		assertRefused(tools.call("batch", new JSONObject().put("actions", new org.json.JSONArray().put(save))));
		JSONObject nested = new JSONObject().put("action", "batch").put("args",
				new JSONObject().put("actions", new org.json.JSONArray().put(save)));
		assertRefused(tools.call("batch", new JSONObject().put("actions", new org.json.JSONArray().put(nested))));
		// no path: the network was opened from an example, so saving writes back into it
		assertRefused(tools.call("save_network", new JSONObject()));
		assertRefused(tools.call("batch", new JSONObject().put("actions", new org.json.JSONArray()
				.put(new JSONObject().put("action", "save_network").put("args", new JSONObject())))));

		assertFalse(Files.exists(examples.resolve("copy.net")));
		org.junit.Assert.assertArrayEquals(before, Files.readAllBytes(example.toPath()));
	}

	/** A path that reaches the examples through .. or a symbolic link is the same folder: refused. */
	@Test
	public void dotDotAndSymlinksDoNotGetAroundIt() throws Exception {
		McpTools tools = toolsWithNoSetting();
		tools.call("open_network", new JSONObject().put("path", examples.resolve("asia.net").toString()));
		Path userFolder = home.resolve("Documents").resolve("UnBBayes").toRealPath();
		String viaDotDot = userFolder.relativize(examples.resolve("viaDotDot.net")).toString();
		assertRefused(tools.call("save_network", new JSONObject().put("path", viaDotDot)));
		assertRefused(tools.call("save_network", new JSONObject().put("path", userFolder.resolve("..").resolve("..")
				.resolve(home.relativize(examples)).resolve("viaDotDot2.net").toString())));
		Files.createSymbolicLink(userFolder.resolve("link"), examples);
		assertRefused(tools.call("save_network", new JSONObject().put("path", "link/viaLink.net")));
		assertFalse(Files.exists(examples.resolve("viaDotDot.net")));
		assertFalse(Files.exists(examples.resolve("viaLink.net")));
	}

	/** The only actions that take a file path are open_network and save_network: save_network is the one write path. */
	@Test
	public void saveNetworkIsTheOnlyWritePath() throws Exception {
		java.util.TreeSet<String> withPath = new java.util.TreeSet<String>();
		JSONArray definitions = toolsWithNoSetting().definitions();
		for (int i = 0; i < definitions.length(); i++) {
			JSONObject tool = definitions.getJSONObject(i);
			if (tool.getJSONObject("inputSchema").getJSONObject("properties").has("path")) {
				withPath.add(tool.getString("name"));
			}
		}
		assertEquals(new java.util.TreeSet<String>(java.util.Arrays.asList("open_network", "save_network")), withPath);
	}
}
