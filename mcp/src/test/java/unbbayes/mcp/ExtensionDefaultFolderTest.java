package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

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
}
