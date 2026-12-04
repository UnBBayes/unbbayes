package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.Test;

/**
 * The documentation's tutorials are each checked by a test (issue #410, release bar #408).
 * <ul>
 * <li>Every page with a {@code <!-- tutorial-test: a.b.C -->} marker names a test class that exists and has
 * at least one {@code @Test} method, and shows the reader a {@code !!! success} box that names that test.</li>
 * <li>Every tutorial that {@code docs/tutorials/index.md} lists as verified carries such a marker.</li>
 * </ul>
 * The tutorial test itself (e.g. {@link FirstNetworkPageTest}) checks the page's numbers.
 */
public class TutorialPagesTest {

	/** The tutorials index: one row per tutorial, with its plug-in and status. */
	private static final String INDEX = "docs/tutorials/index.md";

	/** A Markdown link to a page: {@code [text](../get-started/first-network.md)}. */
	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#]+\\.md)(#[^)]*)?\\)");

	@Test
	public void everyMarkedPageNamesARealTestAndSaysSo() throws IOException {
		List<String> marked = new ArrayList<String>();
		for (String path : docsPages()) {
			TutorialPage page = TutorialPage.read(path);
			String className = page.testClassName();
			if (className == null) {
				continue;
			}
			marked.add(path);
			String simpleName = className.substring(className.lastIndexOf('.') + 1);
			Class<?> testClass = null;
			try {
				testClass = Class.forName(className);
			} catch (ClassNotFoundException e) {
				// a plug-in tutorial's test lives in its module (#443), which the core can't load
			}
			if (testClass != null) {
				assertTrue(path + ": " + className + " has no @Test method", hasTestMethod(testClass));
			} else {
				File source = moduleTestSource(className);
				assertNotNull(path + " names " + className + " in its tutorial-test marker, but there is no such"
						+ " class in the core nor a modules/[group/]module/src/test/java/" + className.replace('.', '/') + ".java",
						source);
				assertTrue(path + ": " + source + " has no @Test method",
						new String(Files.readAllBytes(source.toPath()), StandardCharsets.UTF_8).contains("@Test"));
			}
			assertTrue(path + " must show a '!!! success' box that names " + simpleName,
					hasSuccessBoxNaming(page, simpleName));
		}
		assertFalse("No page carries a tutorial-test marker", marked.isEmpty());
	}

	@Test
	public void everyVerifiedTutorialInTheIndexIsMarked() throws IOException {
		TutorialPage index = TutorialPage.read(INDEX);
		TutorialPage.Table table = index.tableWithColumn("Status");
		int tutorial = table.column("Tutorial");
		int status = table.column("Status");
		assertTrue(INDEX + ": the table needs a Tutorial column", tutorial >= 0);
		int verified = 0;
		for (List<String> row : table.rows()) {
			if (!row.get(status).startsWith("Verified")) {
				continue;
			}
			verified++;
			Matcher link = LINK.matcher(row.get(tutorial));
			assertTrue(INDEX + ": a verified row must link to its page: " + row, link.find());
			String target = new File(new File(INDEX).getParentFile(), link.group(1)).toPath().normalize().toString();
			assertNotNull(INDEX + " lists " + target + " as verified, but the page has no tutorial-test marker",
					TutorialPage.read(target).testClassName());
		}
		assertTrue(INDEX + ": at least one tutorial is verified", verified > 0);
	}

	/** @return every Markdown page under {@code docs/}, relative to the project folder */
	private static List<String> docsPages() throws IOException {
		Path base = TutorialPage.projectFile(".").toPath();
		try (Stream<Path> files = Files.walk(base.resolve("docs"))) {
			return files.filter(p -> p.toString().endsWith(".md"))
					.map(p -> base.relativize(p).toString().replace(File.separatorChar, '/'))
					.sorted().collect(Collectors.toList());
		}
	}

	/**
	 * Finds the source of a test class in a plug-in module, for tutorials of plug-ins (#443).
	 *
	 * @param className the fully qualified class name
	 * @return {@code modules/<module>/src/test/java/<package path>/<Name>.java}, or the same under a module
	 *         nested in a group folder ({@code modules/unbbayes.pomc/pomcPlugin/}, #506); null if no module has it
	 */
	static File moduleTestSource(String className) {
		String relative = "src/test/java/" + className.replace('.', '/') + ".java";
		return findIn(TutorialPage.projectFile("modules").listFiles(File::isDirectory), relative, 2);
	}

	/**
	 * @param folders module folders to look in
	 * @param relative the source path inside a module
	 * @param depth how many folder levels to go down: 1 for {@code modules/<module>}, 2 to also try
	 *        {@code modules/<group>/<module>}
	 * @return the first existing source, or null
	 */
	private static File findIn(File[] folders, String relative, int depth) {
		if (folders == null) {
			return null;
		}
		for (File module : folders) {
			File source = new File(module, relative);
			if (source.isFile()) {
				return source;
			}
		}
		if (depth > 1) {
			for (File group : folders) {
				File source = findIn(group.listFiles(File::isDirectory), relative, depth - 1);
				if (source != null) {
					return source;
				}
			}
		}
		return null;
	}

	/**
	 * Every API tutorial ({@code docs/tutorials/*-api.md}, #443) names the plug-in whose ZIP its program runs
	 * on, in an {@code api-tutorial} marker that {@code tools/plugin-check/run-api-tutorials.sh} reads, and
	 * shows the reader a {@code !!! success} box that names the script.
	 */
	@Test
	public void everyApiTutorialIsRunByTheScript() throws IOException {
		for (String path : docsPages()) {
			if (!path.startsWith("docs/tutorials/") || !path.endsWith("-api.md")) {
				continue;
			}
			TutorialPage page = TutorialPage.read(path);
			boolean marked = false;
			for (String line : page.lines()) {
				marked |= API_MARKER.matcher(line).find();
			}
			assertTrue(path + " must carry <!-- api-tutorial: plugin=<module> main=<Class> -->", marked);
			assertTrue(path + " must show a '!!! success' box that names run-api-tutorials.sh",
					hasSuccessBoxNaming(page, "run-api-tutorials.sh"));
		}
	}

	/** The marker of an API tutorial: {@code <!-- api-tutorial: plugin=unbbayes.learning main=LearnFromData -->}. */
	static final Pattern API_MARKER = Pattern.compile("<!--\\s*api-tutorial:\\s*plugin=\\S+\\s+main=\\w+.*-->");

	/** A plug-in test is found by its source file in its module. */
	@Test
	public void findsATestClassInAModule() {
		assertNull(moduleTestSource("unbbayes.docs.NoSuchTest"));
		// a module of its own (modules/unbbayes.learning) and one inside a group folder (#506)
		assertEquals(TutorialPage.projectFile("modules/unbbayes.learning/src/test/java/unbbayes/docs/LearningPageTest.java"),
				moduleTestSource("unbbayes.docs.LearningPageTest"));
		assertEquals(TutorialPage.projectFile(
				"modules/unbbayes.pomc/pomcPlugin/src/test/java/unbbayes/docs/UmpstPageTest.java"),
				moduleTestSource("unbbayes.docs.UmpstPageTest"));
	}

	private static boolean hasTestMethod(Class<?> testClass) {
		for (Method method : testClass.getMethods()) {
			if (method.isAnnotationPresent(Test.class)) {
				return true;
			}
		}
		return false;
	}

	/** A {@code !!! success} admonition whose title or body (the indented lines after it) names the test. */
	private static boolean hasSuccessBoxNaming(TutorialPage page, String simpleName) {
		List<String> lines = page.lines();
		for (int i = 0; i < lines.size(); i++) {
			if (!lines.get(i).startsWith("!!! success")) {
				continue;
			}
			for (int j = i; j < lines.size() && (j == i || lines.get(j).startsWith("    ") || lines.get(j).isEmpty()); j++) {
				if (lines.get(j).contains(simpleName)) {
					return true;
				}
			}
		}
		return false;
	}

	/** The link pattern reads the target of a relative link, without its anchor. */
	@Test
	public void linkPatternReadsTheTarget() {
		Matcher m = LINK.matcher("[Your first network](../get-started/first-network.md#3-compile)");
		assertTrue(m.find());
		assertEquals("../get-started/first-network.md", m.group(1));
	}
}
