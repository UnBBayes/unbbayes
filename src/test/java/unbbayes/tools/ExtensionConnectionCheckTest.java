package unbbayes.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/**
 * Tests of {@link ExtensionConnectionCheck} (issue #1249): the loader connects every extension that a {@code plugin.xml}
 * of this repository declares, apart from those listed in {@code tools/plugin-check/extension-baseline.txt}.
 */
public class ExtensionConnectionCheckTest {

	/** What every JPF descriptor starts with; without the DOCTYPE nothing is registered. */
	private static final String HEADER = "<?xml version=\"1.0\" ?>\n<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" "
			+ "\"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n";

	@Rule
	public TemporaryFolder temp = new TemporaryFolder();

	/**
	 * Fails on an extension the loader leaves out and that is not listed, and on a listed one that now connects. This is
	 * the guard that would have caught #645's three lost Noisy-MAX tabs.
	 */
	@Test
	public void theRepositoryExtensionsAreAllConnected() throws Exception {
		File root = new File(System.getProperty("basedir", ".")).getCanonicalFile();
		Map<String, String> problems = ExtensionConnectionCheck.check(root);
		List<String> known = ExtensionConnectionCheck.readBaseline(new File(root, "tools/plugin-check/extension-baseline.txt"));
		List<String> fresh = new ArrayList<String>(problems.keySet());
		fresh.removeAll(known);
		List<String> fixed = new ArrayList<String>(known);
		fixed.removeAll(problems.keySet());
		assertEquals("extensions the loader leaves out (declare the parameter in the core descriptor): " + problems,
				Collections.emptyList(), fresh);
		assertEquals("listed but now connected (delete from extension-baseline.txt)", Collections.emptyList(), fixed);
	}

	/**
	 * A point with a required parameter {@code class} and an optional {@code name}: a plug-in that uses an
	 * undeclared parameter, one that omits the required one, one that repeats the optional one, and one that is right.
	 */
	@Test
	public void reportsTheReasonJpfLeavesAnExtensionOut() throws Exception {
		File root = temp.newFolder("repo");
		write(root, "plugins/unbbayes.core/plugin.xml", HEADER + "<plugin id=\"unbbayes.util.extension.core\" version=\"1.0.0\">\n"
				+ "<extension-point id=\"Panel\">\n"
				+ "  <parameter-def id=\"class\"/>\n"
				+ "  <parameter-def id=\"name\" multiplicity=\"none-or-one\"/>\n"
				+ "</extension-point>\n</plugin>\n");
		write(root, "modules/m/plugins/undeclared/plugin.xml", plugin("undeclared",
				"<parameter id=\"class\" value=\"A\"/><parameter id=\"resourceBundle\" value=\"B\"/>"));
		write(root, "modules/m/plugins/missing/plugin.xml", plugin("missing", "<parameter id=\"name\" value=\"N\"/>"));
		write(root, "modules/m/plugins/repeated/plugin.xml", plugin("repeated",
				"<parameter id=\"class\" value=\"A\"/><parameter id=\"name\" value=\"N\"/><parameter id=\"name\" value=\"O\"/>"));
		write(root, "modules/m/plugins/fine/plugin.xml", plugin("fine", "<parameter id=\"class\" value=\"A\"/>"));
		// a module's copy of the core descriptor is replaced by the shipped one: its stale point must not hide the problem
		write(root, "modules/m/plugins/unbbayes.core/plugin.xml", HEADER + "<plugin id=\"unbbayes.util.extension.core\" version=\"0.1.0\">\n"
				+ "<extension-point id=\"Panel\"><parameter-def id=\"class\"/><parameter-def id=\"resourceBundle\" multiplicity=\"none-or-one\"/>"
				+ "</extension-point>\n</plugin>\n");

		Map<String, String> problems = ExtensionConnectionCheck.check(root);

		assertEquals(problems.toString(), 3, problems.size());
		String undeclared = problems.get("extension modules/m/plugins/undeclared/plugin.xml e unbbayes.util.extension.core:Panel");
		String missing = problems.get("extension modules/m/plugins/missing/plugin.xml e unbbayes.util.extension.core:Panel");
		String repeated = problems.get("extension modules/m/plugins/repeated/plugin.xml e unbbayes.util.extension.core:Panel");
		assertTrue(problems.toString(), undeclared != null && undeclared.contains("parameter resourceBundle is not declared"));
		assertTrue(problems.toString(), missing != null && missing.contains("parameter class is declared ONE but the extension has 0"));
		assertTrue(problems.toString(), repeated != null && repeated.contains("parameter name is declared NONE_OR_ONE but the extension has 2"));
	}

	/** An extension of a point no registered plug-in declares, and a descriptor that does not parse. */
	@Test
	public void reportsAnUnknownPointAndABrokenDescriptor() throws Exception {
		File root = temp.newFolder("repo2");
		write(root, "plugins/unbbayes.core/plugin.xml",
				HEADER + "<plugin id=\"unbbayes.util.extension.core\" version=\"1.0.0\"><extension-point id=\"Panel\"/></plugin>\n");
		write(root, "modules/m/plugins/lost/plugin.xml", HEADER + "<plugin id=\"lost\" version=\"1.0.0\">\n"
				+ "<requires><import plugin-id=\"unbbayes.util.extension.core\"/></requires>\n"
				+ "<extension plugin-id=\"unbbayes.util.extension.core\" point-id=\"Nope\" id=\"e\"/>\n</plugin>\n");
		write(root, "modules/m/plugins/broken/plugin.xml", HEADER + "<plugin id=\"broken\"");

		Map<String, String> problems = ExtensionConnectionCheck.check(root);

		assertTrue(problems.toString(), problems.containsKey("point modules/m/plugins/lost/plugin.xml e unbbayes.util.extension.core:Nope"));
		assertTrue(problems.toString(), problems.containsKey("register modules/m/plugins/broken/plugin.xml"));
	}

	/** A plug-in {@code id} with one extension {@code e} of the core's {@code Panel} point, with the given parameters. */
	private static String plugin(String id, String parameters) {
		return HEADER + "<plugin id=\"" + id + "\" version=\"1.0.0\">\n<requires><import plugin-id=\"unbbayes.util.extension.core\"/></requires>\n"
				+ "<extension plugin-id=\"unbbayes.util.extension.core\" point-id=\"Panel\" id=\"e\">" + parameters
				+ "</extension>\n</plugin>\n";
	}

	private static void write(File root, String path, String text) throws IOException {
		File file = new File(root, path);
		file.getParentFile().mkdirs();
		Files.write(file.toPath(), text.getBytes(StandardCharsets.UTF_8));
	}
}
