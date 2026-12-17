package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * The "What editing does to your tables" section of the user guide, and its Portuguese page, name the tests of
 * {@code EditNetworkIntegrityTest} that pin each claim (#2344). A name that no longer exists, or a claim the two
 * languages cover differently, fails here: when a test is renamed or removed, the docs say so.
 */
public class EditingTablesPageTest {

	private static final String TESTS = "src/test/java/unbbayes/gui/EditNetworkIntegrityTest.java";
	private static final String EN = "docs/user-guide/editor.md";
	private static final String PT = "docs/pt/editar-tabelas.md";

	private static String read(String path) throws IOException {
		return new String(Files.readAllBytes(new File(path).toPath()), StandardCharsets.UTF_8);
	}

	/** Every `backticked` word of the page that is a camelCase method name (it has an upper-case letter). */
	private static Set<String> testNamesIn(String page) {
		Set<String> names = new TreeSet<String>();
		Matcher m = Pattern.compile("`([a-z][A-Za-z]+)`").matcher(page);
		while (m.find()) {
			if (!m.group(1).equals(m.group(1).toLowerCase())) {
				names.add(m.group(1));
			}
		}
		return names;
	}

	@Test
	public void everyTestNamedInTheEnglishSectionExists() throws IOException {
		String guide = read(EN);
		String section = guide.substring(guide.indexOf("### What editing does to your tables"),
				guide.indexOf("### Global options"));
		String tests = read(TESTS);
		Set<String> names = testNamesIn(section);
		assertTrue(names.toString(), names.size() >= 8);
		for (String name : names) {
			assertTrue(EN + " names " + name + ", which " + TESTS + " does not have",
					tests.contains("public void " + name + "()"));
		}
	}

	@Test
	public void thePortuguesePageNamesTheSameTestsAsTheEnglishSection() throws IOException {
		String guide = read(EN);
		String section = guide.substring(guide.indexOf("### What editing does to your tables"),
				guide.indexOf("### Global options"));
		Set<String> english = testNamesIn(section);
		english.remove("EditNetworkIntegrityTest");
		Set<String> portuguese = testNamesIn(read(PT));
		portuguese.remove("EditNetworkIntegrityTest");
		assertEquals("the tests named in " + PT + " and in the English section", english, portuguese);
	}
}
