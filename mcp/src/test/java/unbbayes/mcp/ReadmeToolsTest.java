package unbbayes.mcp;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.junit.Test;

/**
 * Keeps {@code mcp/README.md} honest about the tools (issue #1019): every tool the server offers
 * must be named in the README's "Tools" section, so a new tool cannot ship undocumented (the
 * README once listed 27 of 33). Like {@link ExtensionManifestTest} for the manifest, but for the docs.
 */
public class ReadmeToolsTest {

	/** The README of the module under test ({@code basedir} is set by surefire). */
	private static final File README = new File(System.getProperty("basedir", "."), "README.md");

	/** The text of the "## Tools" section, up to the next "## " heading. */
	static String toolsSection(String readme) {
		int start = readme.indexOf("\n## Tools");
		assertTrue("README.md has no '## Tools' section", start >= 0);
		Matcher next = Pattern.compile("\n## ").matcher(readme);
		return next.find(start + 3) ? readme.substring(start, next.start()) : readme.substring(start);
	}

	/** Every served tool appears in backticks in the Tools section. */
	@Test
	public void everyToolIsListedInTheReadme() throws Exception {
		String section = toolsSection(new String(Files.readAllBytes(README.toPath()), StandardCharsets.UTF_8));
		JSONArray definitions = new McpTools(ServerConfig.parse(new String[] {"--root", "."})).definitions();
		StringBuilder missing = new StringBuilder();
		for (int i = 0; i < definitions.length(); i++) {
			String name = definitions.getJSONObject(i).getString("name");
			if (!section.contains("`" + name + "`")) {
				missing.append(' ').append(name);
			}
		}
		assertTrue("tools missing from the README's Tools section:" + missing, missing.length() == 0);
	}

	/** The helper cuts the section at the next heading and fails loudly without one. */
	@Test
	public void toolsSectionStopsAtTheNextHeading() {
		String text = "# T\n\n## Tools\n`a`\n\n## Build\n`b`\n";
		String section = toolsSection(text);
		assertTrue(section.contains("`a`"));
		assertTrue(!section.contains("`b`"));
	}
}
