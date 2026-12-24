package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Keeps "Cite UnBBayes" and its Portuguese version (#1938) in step with {@code CITATION.cff}, which GitHub's "Cite this
 * repository" button reads: same authors in the same order, titles, years and DOIs.
 */
public class CitePageTest {

	private static final String ENGLISH = "docs/project/cite.md";
	private static final String PORTUGUESE = "docs/pt/como-citar.md";

	/** The first BibTeX entry is the file's preferred citation, and the second its one reference. */
	@Test
	public void theBibtexEntriesAreThoseOfTheCitationFile() throws Exception {
		String cff = text("CITATION.cff");
		int preferred = cff.indexOf("\npreferred-citation:");
		int references = cff.indexOf("\nreferences:");
		assertTrue("CITATION.cff has both parts, in this order", 0 < preferred && preferred < references);
		List<String> entries = TutorialPagesTest.fencedBlocks(TutorialPage.read(ENGLISH));
		assertEquals(ENGLISH + ": two BibTeX entries", 2, entries.size());
		assertSameWork(cff.substring(preferred, references), entries.get(0));
		assertSameWork(cff.substring(references), entries.get(1));
	}

	/** The software's DOI for all versions is on both pages, as are the DOIs and the citations in words. */
	@Test
	public void bothLanguagesGiveTheSameCitations() throws Exception {
		String concept = find("(?m)^doi: (\\S+)$", text("CITATION.cff"));
		assertEquals(TutorialPagesTest.fencedBlocks(TutorialPage.read(ENGLISH)),
				TutorialPagesTest.fencedBlocks(TutorialPage.read(PORTUGUESE)));
		assertEquals(all("(?m)^> .*$", text(ENGLISH)), all("(?m)^> .*$", text(PORTUGUESE)));
		assertEquals(all("doi\\.org/[^\\s)]+", text(ENGLISH)), all("doi\\.org/[^\\s)]+", text(PORTUGUESE)));
		assertTrue(ENGLISH + " gives " + concept, text(ENGLISH).contains("https://doi.org/" + concept));
		assertTrue(text(ENGLISH).contains("](../pt/como-citar.md)"));
		assertTrue(text(PORTUGUESE).contains("](../project/cite.md)"));
	}

	private static void assertSameWork(String cff, String bibtex) {
		// the editors come after the authors, under "editors:"
		String authors = cff.substring(cff.indexOf("authors:"), cff.indexOf("editors:"));
		List<String> families = all("family-names: (.+)", authors);
		List<String> given = all("given-names: (.+)", authors);
		List<String> expected = new ArrayList<String>();
		for (int i = 0; i < families.size(); i++) {
			expected.add(families.get(i) + ", " + given.get(i));
		}
		String[] shown = find("(?s)author\\s*= \\{(.*?)\\},\n", bibtex).trim().split("\\s+and\\s+");
		assertEquals("authors", expected, java.util.Arrays.asList(shown));
		assertEquals("title", find("title: \"(.+)\"", cff).toLowerCase(),
				find("\n\\s*title\\s*= \\{(.*)\\},", bibtex).replaceAll("[{}]", "").toLowerCase());
		assertEquals("year", find("\\byear: (\\d+)", cff), find("\\byear\\s*= \\{(\\d+)\\}", bibtex));
		assertEquals("DOI", all("\\bdoi: (\\S+)", cff), all("\\bdoi\\s*= \\{(.+)\\}", bibtex));
	}

	private static String find(String regex, String text) {
		List<String> found = all(regex, text);
		assertTrue("no " + regex, !found.isEmpty());
		return found.get(0);
	}

	/** Every match of a pattern: its first group, or the whole match when it has none. */
	private static List<String> all(String regex, String text) {
		List<String> found = new ArrayList<String>();
		Matcher m = Pattern.compile(regex).matcher(text);
		while (m.find()) {
			found.add(m.group(m.groupCount() > 0 ? 1 : 0));
		}
		return found;
	}

	private static String text(String path) throws IOException {
		return new String(Files.readAllBytes(TutorialPage.projectFile(path).toPath()), StandardCharsets.UTF_8);
	}
}
