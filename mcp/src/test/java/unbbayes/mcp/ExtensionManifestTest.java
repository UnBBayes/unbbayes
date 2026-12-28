package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.TreeSet;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Checks the Claude Desktop extension's manifest ({@code mcp/extension/manifest.json}, MCPB
 * format 0.3, issue #679) against the server it packs: the same tools, the same version as the
 * pom, and a launcher that exists. {@code extension/build.sh} runs the MCPB tool's own
 * validation; this test catches the drift that validation cannot see.
 */
public class ExtensionManifestTest {

	private static final File EXTENSION = new File(System.getProperty("basedir", "."), "extension");

	/** The repo's brand mark, the files build.sh packs as the extension's icon. */
	private static final File BRAND_512 = new File(EXTENSION, "../../src/main/resources/icons/brand/unbbayes-512.png");
	private static final File BRAND_SVG = new File(EXTENSION, "../../src/main/resources/icons/brand/unbbayes-mark.svg");

	private static JSONObject manifest() throws Exception {
		return new JSONObject(new String(Files.readAllBytes(new File(EXTENSION, "manifest.json").toPath()),
				StandardCharsets.UTF_8));
	}

	/**
	 * The extension's icon is the UnBBayes brand mark (logo C, issue #1273): the repo's 512 px export of
	 * unbbayes-mark.svg, which has the brand's three colours (verde, azul, amarelo) and is not the old logo.
	 */
	@Test
	public void iconIsTheBrandMark() throws Exception {
		assertEquals("icon.png", manifest().getString("icon"));
		java.awt.image.BufferedImage png = javax.imageio.ImageIO.read(BRAND_512);
		assertEquals(512, png.getWidth());
		assertEquals(512, png.getHeight());
		// the centre of the mark is the yellow dot, the top is green, the bottom is blue (alpha ignored)
		assertEquals(0xFEDF00, png.getRGB(256, 256) & 0xFFFFFF);
		assertEquals(0x009C3B, png.getRGB(100, 80) & 0xFFFFFF);
		assertEquals(0x002776, png.getRGB(100, 400) & 0xFFFFFF);
		// the corner is outside the circle: transparent, not the old logo's background
		assertEquals(0, png.getRGB(2, 2) >>> 24);
		// build.sh packs exactly this file, not the desktop app's image
		String build = new String(Files.readAllBytes(new File(EXTENSION, "build.sh").toPath()), StandardCharsets.UTF_8);
		assertTrue(build.contains("icons/brand/unbbayes-512.png\" \"$STAGE/icon.png\""));
		String svg = new String(Files.readAllBytes(BRAND_SVG.toPath()), StandardCharsets.UTF_8);
		for (String colour : new String[] {"#009C3B", "#002776", "#FEDF00"}) {
			assertTrue(colour, svg.contains(colour));
		}
	}

	/**
	 * The listed tools are exactly the tools the server offers without --read-only: the ones it has here, and the
	 * learning tools, which come with the plug-in that build.sh puts into the extension (#1008).
	 */
	@Test
	public void toolsMatchTheServer() throws Exception {
		Set<String> listed = new TreeSet<String>();
		JSONArray tools = manifest().getJSONArray("tools");
		for (int i = 0; i < tools.length(); i++) {
			listed.add(tools.getJSONObject(i).getString("name"));
		}
		Set<String> served = new TreeSet<String>();
		JSONArray definitions = new McpTools(ServerConfig.parse(new String[] {"--root", "."})).definitions();
		for (int i = 0; i < definitions.length(); i++) {
			served.add(definitions.getJSONObject(i).getString("name"));
		}
		served.addAll(McpTools.LEARNING_TOOLS);
		assertEquals(served, listed);
	}

	/** The extension's version is the pom's, without -SNAPSHOT (MCPB wants plain semver). */
	@Test
	public void versionMatchesThePom() throws Exception {
		String pom = System.getProperty("unbbayes.mcp.version");
		org.junit.Assume.assumeNotNull(pom); // set by surefire; absent when run from an IDE
		assertEquals(pom.replace("-SNAPSHOT", ""), manifest().getString("version"));
		// and the version the server reports in initialize (Claude Desktop's log shows it)
		assertEquals(pom, McpServer.SERVER_VERSION);
	}

	/** The server is the launcher script, given the user's folder as the one --root. */
	@Test
	public void serverRunsTheLauncherWithTheChosenFolder() throws Exception {
		JSONObject manifest = manifest();
		assertEquals("0.3", manifest.getString("manifest_version"));
		JSONObject server = manifest.getJSONObject("server");
		assertEquals("binary", server.getString("type"));
		File launcher = new File(EXTENSION, server.getString("entry_point"));
		assertTrue(launcher + " is missing", launcher.isFile());
		assertTrue(launcher + " must be executable", launcher.canExecute());
		assertTrue(new File(EXTENSION, "server/unbbayes-mcp.cmd").isFile());

		JSONObject config = server.getJSONObject("mcp_config");
		assertEquals("${__dirname}/" + server.getString("entry_point"), config.getString("command"));
		JSONArray args = config.getJSONArray("args");
		assertEquals("--create-roots", args.getString(0));
		assertEquals("--root", args.getString(1));
		assertEquals("${user_config.networks_folder}", args.getString(2));
		assertEquals("--examples", args.getString(3));
		assertEquals("${__dirname}/server/examples", args.getString(4));
		// every argument the manifest passes is one the server accepts, and a folder that does not
		// exist yet (the default one on a first start) is made, not an error
		java.io.File fresh = new File(System.getProperty("java.io.tmpdir"), "unbbayes-first-start-" + System.nanoTime());
		try {
			ServerConfig config2 = ServerConfig.parse(new String[] {args.getString(0), args.getString(1), fresh.getPath()});
			assertTrue(fresh.isDirectory());
			assertEquals(1, config2.getRoots().size());
		} finally {
			fresh.delete();
		}
	}

	/**
	 * No setting is required (an install with no saved settings must enable: Claude Desktop does not
	 * enable an extension whose required setting has no saved value, whatever its default, #1522 follow-up),
	 * and every placeholder the server config uses is one Claude Desktop fills: __dirname, HOME and the
	 * extension's own settings.
	 */
	@Test
	public void noRequiredSettingAndOnlyKnownPlaceholders() throws Exception {
		JSONObject manifest = manifest();
		JSONObject settings = manifest.getJSONObject("user_config");
		for (String key : settings.keySet()) {
			assertEquals(key + " must not be required", false, settings.getJSONObject(key).optBoolean("required", false));
		}
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\\$\\{([^}]*)\\}")
				.matcher(manifest.getJSONObject("server").getJSONObject("mcp_config").toString() + settings.toString());
		while (m.find()) {
			String name = m.group(1);
			assertTrue("unknown placeholder ${" + name + "}", name.equals("__dirname") || name.equals("HOME")
					|| (name.startsWith("user_config.") && settings.has(name.substring("user_config.".length()))));
		}
	}

	/** The folder setting is an optional directory; read-only is an optional boolean the launcher reads. */
	@Test
	public void userConfig() throws Exception {
		JSONObject manifest = manifest();
		JSONObject config = manifest.getJSONObject("user_config");
		JSONObject folder = config.getJSONObject("networks_folder");
		assertEquals("directory", folder.getString("type"));
		// the default is a folder of its own, not all of Documents: the install dialog applies it unasked
		assertEquals("${HOME}/Documents/UnBBayes", folder.getString("default"));
		JSONObject readOnly = config.getJSONObject("read_only");
		assertEquals("boolean", readOnly.getString("type"));
		assertEquals(false, readOnly.getBoolean("default"));
		assertEquals("${user_config.read_only}", manifest.getJSONObject("server").getJSONObject("mcp_config")
				.getJSONObject("env").getString("UNBBAYES_MCP_READ_ONLY"));
		// no log of tool calls unless the user names a file (#1981)
		JSONObject callLog = config.getJSONObject("call_log");
		assertEquals("string", callLog.getString("type"));
		assertEquals("", callLog.getString("default"));
		assertEquals("${user_config.call_log}", manifest.getJSONObject("server").getJSONObject("mcp_config")
				.getJSONObject("env").getString(ServerConfig.CALL_LOG_ENV));
	}

	/**
	 * The skill that sends Claude to UnBBayes on a probability question (#1778) is packed by build.sh into
	 * unbbayes-probability-skill.zip. Claude Desktop rejects a skill without a name that matches its folder and
	 * a description, so check both, and that the description carries the words a probability question uses.
	 */
	@Test
	public void probabilitySkillHasNameAndDescription() throws Exception {
		File skill = new File(EXTENSION, "skill/unbbayes-probability/SKILL.md");
		assertTrue("SKILL.md exists", skill.isFile());
		String text = new String(Files.readAllBytes(skill.toPath()), StandardCharsets.UTF_8);
		assertTrue("front matter", text.startsWith("---\n"));
		assertTrue("name matches the folder", text.contains("\nname: unbbayes-probability\n"));
		java.util.regex.Matcher m = java.util.regex.Pattern.compile("\ndescription: (.+)\n").matcher(text);
		assertTrue("has a description", m.find());
		String description = m.group(1);
		assertTrue("under the 1024 characters skills allow", description.length() <= 1024);
		for (String word : new String[] { "base rate", "false positive", "Bayes" }) {
			assertTrue("description mentions " + word, description.contains(word));
		}
		assertTrue("names the tool to call", text.contains("`bayes_update`") && text.contains("`create_network`"));
	}
}
