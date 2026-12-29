package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.ListResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.resources.GuiResources_pt;

/**
 * Checks "The Bayesian network editor" ({@code docs/user-guide/editor.md}, #1938) and its Portuguese version against
 * the program's texts: every name in bold in the tables of menus, buttons and orders is a text of the interface in that
 * language. It needs no window, so it can't tell where a text is shown.
 * <p>
 * <b>If this test fails, a menu item or button was renamed</b>: correct the page.
 */
@RunWith(Parameterized.class)
public class EditorPageTest {

	private static final Pattern BOLD = Pattern.compile("\\*\\*([^*]+)\\*\\*");
	private static final Pattern SHORTCUT = Pattern.compile(" \\(Ctrl [^)]*\\)$");

	/** @return the pages, the texts of their language, and the headers of the tables to check */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/user-guide/editor.md", new GuiResources(), Arrays.asList("Menu", "Button (tooltip)", "Order") },
			{ "docs/pt/editor.md", new GuiResources_pt(), Arrays.asList("Menu", "Botão", "Ordem") },
		});
	}

	private final String pagePath;
	private final ListResourceBundle texts;
	private final List<String> headers;
	private TutorialPage page;

	public EditorPageTest(String pagePath, ListResourceBundle texts, List<String> headers) {
		this.pagePath = pagePath;
		this.texts = texts;
		this.headers = headers;
	}

	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
	}

	@Test
	public void pageNamesThisTest() {
		assertEquals(getClass().getName(), page.testClassName());
	}

	@Test
	public void everyNameInTheTablesIsATextOfTheProgram() {
		Set<String> known = new TreeSet<String>();
		for (String key : texts.keySet()) {
			Object text = texts.getObject(key);
			if (text instanceof String) {
				known.add(plain((String) text));
			}
		}
		int menus = 0;
		int checked = 0;
		Set<String> unknown = new TreeSet<String>();
		for (String line : page.lines()) {
			String header = headerOf(line);
			if (header == null) {
				continue;
			}
			// a menu's items are in the second column; the other tables describe the name in the first one
			boolean menu = header.equals(headers.get(0));
			String[] cells = line.split("\\|");
			Matcher bold = BOLD.matcher(menu ? line : cells[1]);
			while (bold.find()) {
				checked++;
				if (!known.contains(plain(bold.group(1)))) {
					unknown.add(bold.group(1));
				}
			}
			menus += menu ? 1 : 0;
		}
		assertEquals(pagePath + ": names that the program does not use", new TreeSet<String>(), unknown);
		assertEquals(pagePath + ": menus", 6, menus);
		assertTrue(pagePath + ": only " + checked + " names checked", checked > 60);
	}

	/** The first header of the table that {@code line} is a row of, if it is one to check; otherwise null. */
	private String headerOf(String line) {
		if (!line.startsWith("| **")) {
			return null;
		}
		List<String> lines = page.lines();
		int i = lines.indexOf(line);
		while (i > 0 && lines.get(i - 1).startsWith("|")) {
			i--;
		}
		String header = lines.get(i).split("\\|")[1].trim();
		return headers.contains(header) ? header : null;
	}

	/** Without the shortcut that some tooltips end with, which the program adds to some of them itself. */
	private static String plain(String text) {
		return SHORTCUT.matcher(text.trim()).replaceFirst("");
	}
}
