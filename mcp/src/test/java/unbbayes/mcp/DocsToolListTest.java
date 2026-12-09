package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.junit.Test;

/**
 * Keeps the design document's tool list (section 6.3 of {@code docs/design/mcp-server.md}) and the
 * tool count it quotes in step with the server (issue #1020). Skipped when the docs folder is not
 * next to the module (for example when the module is built from a source archive).
 */
public class DocsToolListTest {

	private static final File DESIGN = new File(System.getProperty("basedir", "."),
			"../docs/design/mcp-server.md");

	private static String design() throws Exception {
		org.junit.Assume.assumeTrue(DESIGN.isFile());
		return new String(Files.readAllBytes(DESIGN.toPath()), StandardCharsets.UTF_8);
	}

	private static JSONArray served() throws Exception {
		return new McpTools(ServerConfig.parse(new String[] {"--root", "."})).definitions();
	}

	/** Section 6.3 names every served tool. */
	@Test
	public void designListsEveryTool() throws Exception {
		String text = design();
		int start = text.indexOf("### 6.3 Tool and resource surface");
		assertTrue("section 6.3 not found", start >= 0);
		int end = text.indexOf("### 6.4", start);
		String section = text.substring(start, end);
		StringBuilder missing = new StringBuilder();
		for (int i = 0; i < served().length(); i++) {
			String name = served().getJSONObject(i).getString("name");
			if (!section.contains("`" + name + "`")) {
				missing.append(' ').append(name);
			}
		}
		assertEquals("tools missing from design 6.3:", "", missing.toString());
	}

	/** The "(N tools)" the design quotes in its problem statement is the served count. */
	@Test
	public void designQuotesTheRightCount() throws Exception {
		Matcher m = Pattern.compile("UnBBayes \\((\\d+) tools\\)").matcher(design());
		assertTrue("no '(N tools)' in the design", m.find());
		assertEquals(served().length(), Integer.parseInt(m.group(1)));
	}
}
