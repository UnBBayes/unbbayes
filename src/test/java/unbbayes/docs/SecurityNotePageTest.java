package unbbayes.docs;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Test;

/**
 * Keeps the security note about XMLBIF and external entities (#752, #1029) honest. The English and
 * Portuguese pages quote the test that proves the fix and the classes it names; this test fails if a page
 * names something that no longer exists, if the two pages stop pointing at each other, or if a relative link
 * is broken.
 */
public class SecurityNotePageTest {

	private static final String[] PAGES = { "docs/project/security-xmlbif-xxe.md", "docs/pt/seguranca-xmlbif.md" };

	/** Relative Markdown links: {@code [text](target.md)}, without a scheme or an anchor-only target. */
	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#:]+)(#[^)]*)?\\)");

	private static String read(String page) throws IOException {
		File file = TutorialPage.projectFile(page);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** Each page names the test of the fix, and that test class and the fix's helper class exist. */
	@Test
	public void namedTestAndClassExist() throws Exception {
		for (String page : PAGES) {
			String text = read(page);
			assertTrue(page + " names XMLBIFExternalEntityTest", text.contains("XMLBIFExternalEntityTest"));
			assertTrue(page + " refers to issue #752", text.contains("#752"));
		}
		Class.forName("unbbayes.io.xmlbif.XMLBIFExternalEntityTest");
		Class.forName("unbbayes.io.xmlbif.SecureXMLSource");
		for (String version : Arrays.asList("version4", "version5", "version6")) {
			Class.forName("unbbayes.io.xmlbif." + version + ".XMLBIFIO");
		}
	}

	/** Every relative link of both pages points to a file that exists. */
	@Test
	public void relativeLinksResolve() throws Exception {
		for (String page : PAGES) {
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

	/** The two pages link to each other (the EN/PT pair). */
	@Test
	public void pagesLinkToEachOther() throws Exception {
		assertTrue(read(PAGES[0]).contains("../pt/seguranca-xmlbif.md"));
		assertTrue(read(PAGES[1]).contains("../project/security-xmlbif-xxe.md"));
	}
}
