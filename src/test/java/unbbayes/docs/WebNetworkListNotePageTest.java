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
 * Keeps the security note about the web server's network list (#1332) honest, like
 * {@link SecurityNotePageTest} does for XMLBIF. Both pages name the setting, the fixed version and the test
 * that proves the fix, and that test file must exist; the pages link to each other and every relative link
 * resolves.
 */
public class WebNetworkListNotePageTest {

	private static final String[] PAGES = { "docs/project/security-web-network-list.md",
			"docs/pt/seguranca-lista-redes-web.md" };

	private static final Pattern LINK = Pattern.compile("\\]\\(([^)#:]+)(#[^)]*)?\\)");

	private static String read(String page) throws IOException {
		File file = TutorialPage.projectFile(page);
		assertTrue("Missing " + file.getAbsolutePath(), file.isFile());
		return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
	}

	/** Each page names the setting, the fixed version and the test, which exists in the web server. */
	@Test
	public void namedSettingVersionAndTestExist() throws Exception {
		for (String page : PAGES) {
			String text = read(page);
			assertTrue(page + " names the setting", text.contains("unbbayes.web.list-networks"));
			assertTrue(page + " names the environment variable", text.contains("UNBBAYES_WEB_LIST_NETWORKS=gallery"));
			assertTrue(page + " names the fixed version", text.contains("1.0.0-rc2"));
			assertTrue(page + " names the test", text.contains("ListNetworksModeRestTest"));
			assertTrue(page + " refers to issue #1332", text.contains("#1332"));
		}
		assertTrue("the test the note names exists",
				TutorialPage.projectFile("web/server/src/test/java/unbbayes/web/rest/ListNetworksModeRestTest.java").isFile());
		assertTrue("the setting the note names exists", read("web/server/src/main/resources/application.properties")
				.contains("unbbayes.web.list-networks"));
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
		assertTrue(read(PAGES[0]).contains("../pt/seguranca-lista-redes-web.md"));
		assertTrue(read(PAGES[1]).contains("../project/security-web-network-list.md"));
	}
}
