package unbbayes.docs;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Keeps the release note "Why your numbers changed" (#1033) honest. The English and Portuguese pages name the
 * issues and the tests that prove the two fixes (#847 normalisation precision, #814 likelihood evidence on a
 * separator); this test fails if a named test class disappears, if the two pages stop pointing at each other,
 * if the examples' numbers are edited in only one language, or if a relative link breaks.
 */
public class NumbersChangedPageTest {

	private static final String EN = "docs/project/why-your-numbers-changed.md";
	private static final String PT = "docs/pt/por-que-seus-numeros-mudaram.md";

	/** Relative Markdown links: {@code [text](target.md)}, without a scheme or an anchor-only target. */
	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#:]+)(#[^)]*)?\\)");

	private static String read(String page) throws IOException {
		File file = TutorialPage.projectFile(page);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** Each page cites both issues and the two test classes that prove the fixes, and those classes exist. */
	@Test
	public void namedIssuesAndTestsExist() throws Exception {
		for (String page : new String[] { EN, PT }) {
			String text = read(page);
			for (String name : new String[] { "#847", "#880", "#814", "#860",
					"PotentialTableNormalizePrecisionTest", "LikelihoodEvidenceSeparatorTest" }) {
				assertTrue(page + " mentions " + name, text.contains(name));
			}
		}
		Class.forName("unbbayes.prs.bn.PotentialTableNormalizePrecisionTest");
		Class.forName("unbbayes.prs.bn.LikelihoodEvidenceSeparatorTest");
	}

	/** The before/after numbers are the same in both languages (decimal point or comma aside). */
	@Test
	public void bothLanguagesQuoteTheSameNumbers() throws Exception {
		String en = read(EN);
		String pt = read(PT).replace(',', '.');
		for (String number : new String[] { "3.42e-2", "3.58e-7", "2.98e-7", "0.017035272", "0.2170912", "0.0667", "0.72" }) {
			assertTrue("EN has " + number, en.contains(number));
			assertTrue("PT has " + number, pt.contains(number));
		}
	}

	/** Every relative link of both pages points to a file that exists. */
	@Test
	public void relativeLinksResolve() throws Exception {
		for (String page : new String[] { EN, PT }) {
			File folder = TutorialPage.projectFile(page).getParentFile();
			Matcher matcher = LINK.matcher(read(page));
			int found = 0;
			while (matcher.find()) {
				found++;
				File target = new File(folder, matcher.group(1)).getCanonicalFile();
				assertTrue(page + " links to " + matcher.group(1) + ", which does not exist", target.exists());
			}
			assertTrue(page + " has relative links", found > 0);
		}
	}

	/** The two pages link to each other, and the left pane lists both. */
	@Test
	public void pagesLinkToEachOtherAndAreInTheNav() throws Exception {
		assertTrue(read(EN).contains("../pt/por-que-seus-numeros-mudaram.md"));
		assertTrue(read(PT).contains("../project/why-your-numbers-changed.md"));
		String nav = new String(Files.readAllBytes(TutorialPage.projectFile("mkdocs.yml").toPath()), StandardCharsets.UTF_8);
		assertTrue(nav.contains("project/why-your-numbers-changed.md"));
		assertTrue(nav.contains("pt/por-que-seus-numeros-mudaram.md"));
	}
}
