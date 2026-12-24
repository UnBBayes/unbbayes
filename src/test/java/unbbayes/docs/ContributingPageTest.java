package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;
import org.junit.runner.JUnitCore;
import org.junit.runner.Result;

/**
 * Keeps "Contributing" (#1938), in English and Portuguese, true: the example test gives the output the pages show, and the
 * commands name programs, files and pictures that exist.
 */
public class ContributingPageTest {

	private static final String ENGLISH = "docs/developer/contributing.md";
	private static final String PORTUGUESE = "docs/pt/contribuir.md";

	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#:]+)(#[^)]*)?\\)");

	/** {@code mvn test -Dtest=X} on the page: X runs, and Maven's summary line is the one shown. */
	@Test
	public void theExampleTestGivesTheOutputShown() throws Exception {
		TutorialPage page = TutorialPage.read(ENGLISH);
		List<Matcher> command = page.codeLinesMatching(Pattern.compile("mvn -B test -Dtest=(\\w+)"));
		assertEquals(ENGLISH + ": one example test", 1, command.size());
		Result result = JUnitCore.runClasses(Class.forName("unbbayes.docs." + command.get(0).group(1)));
		String expected = "Tests run: " + result.getRunCount() + ", Failures: " + result.getFailureCount() + ", Errors: 0, Skipped: "
				+ result.getIgnoreCount();
		assertEquals(ENGLISH + ": the line Maven prints", 1, page.codeLinesMatching(Pattern.compile(Pattern.quote(expected))).size());
	}

	/** The screenshot command names a program and a network that exist, and its folder holds the pictures listed, in both themes. */
	@Test
	public void theScreenshotCommandMakesThePicturesListed() throws Exception {
		TutorialPage page = TutorialPage.read(ENGLISH);
		List<Matcher> command = page.codeLinesMatching(Pattern.compile("(tools/docs-screenshots/capture\\.sh) (\\w+) (\\S+) (\\S+)"));
		assertEquals(ENGLISH + ": one screenshot command", 1, command.size());
		Matcher c = command.get(0);
		assertTrue(c.group(1), TutorialPage.projectFile(c.group(1)).isFile());
		assertTrue(c.group(2), TutorialPage.projectFile("tools/docs-screenshots/" + c.group(2) + ".java").isFile());
		assertTrue(c.group(3), TutorialPage.projectFile(c.group(3)).isFile());
		List<String> listed = new ArrayList<String>();
		for (Matcher picture : page.codeLinesMatching(Pattern.compile("light/(\\S+\\.png)"))) {
			listed.add(picture.group(1));
		}
		for (String folder : new String[] { c.group(4), c.group(4) + "-pt" }) {
			for (String theme : new String[] { "light", "dark" }) {
				String[] made = TutorialPage.projectFile(folder + "/" + theme).list((dir, name) -> name.endsWith(".png"));
				Arrays.sort(made);
				assertEquals(folder + "/" + theme, listed, Arrays.asList(made));
			}
		}
	}

	/** The command for Linux without a display is the one the Build workflow runs. */
	@Test
	public void theCommandWithoutADisplayIsTheOneTheBuildUses() throws Exception {
		assertTrue(text(".github/workflows/build.yml").contains("run: xvfb-run -a mvn -B test"));
		for (String page : new String[] { ENGLISH, PORTUGUESE }) {
			assertTrue(page, text(page).contains("`xvfb-run -a mvn -q test`"));
		}
	}

	/** Same commands and outputs in both languages, links to each other, and no link to a missing file. */
	@Test
	public void bothLanguagesHaveTheSameCommandsAndWorkingLinks() throws Exception {
		assertEquals(TutorialPagesTest.fencedBlocks(TutorialPage.read(ENGLISH)),
				TutorialPagesTest.fencedBlocks(TutorialPage.read(PORTUGUESE)));
		assertTrue(text(ENGLISH).contains("](../pt/contribuir.md)"));
		assertTrue(text(PORTUGUESE).contains("](../developer/contributing.md)"));
		for (String page : new String[] { ENGLISH, PORTUGUESE }) {
			Matcher link = LINK.matcher(text(page));
			while (link.find()) {
				assertTrue(page + " links to " + link.group(1),
						new File(TutorialPage.projectFile(page).getParentFile(), link.group(1)).exists());
			}
		}
	}

	private static String text(String path) throws IOException {
		return new String(Files.readAllBytes(TutorialPage.projectFile(path).toPath()), StandardCharsets.UTF_8);
	}
}
