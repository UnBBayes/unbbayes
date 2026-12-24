package unbbayes.docs;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;
import org.junit.runners.Parameterized.Parameters;

import unbbayes.controller.ConfigurationsController;
import unbbayes.gui.Configurations;
import unbbayes.gui.Theme;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Checks "Where UnBBayes keeps your settings" ({@code docs/reference/configuration.md}, #1938) and its Portuguese
 * version against the program: the {@code -D} options, the folder of {@code config.cfg} and the number of recent files.
 * <p>
 * <b>If this test fails, the page and UnBBayes disagree</b>: fix whichever is wrong.
 */
@RunWith(Parameterized.class)
public class ConfigurationPageTest {

	private static final Pattern OPTION = Pattern.compile("-D([a-z.]+)=(\\w+)");
	private static final Pattern RECENT_FILES = Pattern.compile("(\\d+) (files|arquivos)");
	private static final String CONFIG_DIR = ConfigurationsController.USER_CONFIGURATIONS_DIRECTORY_PROPERTY;

	/** @return the pages this test checks */
	@Parameters(name = "{0}")
	public static Collection<Object[]> pages() {
		return Arrays.asList(new Object[][] {
			{ "docs/reference/configuration.md" },
			{ "docs/pt/configuracao.md" },
		});
	}

	private final String pagePath;
	private TutorialPage page;
	private String configDir;

	/** @param pagePath the page to check, relative to the project folder */
	public ConfigurationPageTest(String pagePath) {
		this.pagePath = pagePath;
	}

	@Before
	public void readPage() throws Exception {
		page = TutorialPage.read(pagePath);
		configDir = System.getProperty(CONFIG_DIR);
	}

	@After
	public void restoreConfigDir() {
		if (configDir == null) {
			System.clearProperty(CONFIG_DIR);
		} else {
			System.setProperty(CONFIG_DIR, configDir);
		}
	}

	@Test
	public void pageNamesThisTest() {
		assertEquals(getClass().getName(), page.testClassName());
	}

	/** The table of options names the properties the program reads, and the example uses only those. */
	@Test
	public void options() {
		List<String> expected = Arrays.asList(CONFIG_DIR, UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY,
				Theme.PROPERTY, "user.language");
		List<String> inTable = new ArrayList<String>();
		for (String line : page.lines()) {
			Matcher option = OPTION.matcher(line);
			while (option.find()) {
				assertTrue(pagePath + ": " + line, expected.contains(option.group(1)));
				if (line.startsWith("|")) {
					inTable.add(option.group(1));
				}
				if (option.group(1).equals(Theme.PROPERTY)) {
					assertNotNull(pagePath + ": no such theme: " + line, Theme.parse(option.group(2)));
				}
			}
		}
		assertEquals(pagePath, expected, inTable);
	}

	/** config.cfg is in ~/.unbbayes, and -Dunbbayes.config.dir moves it. */
	@Test
	public void configFile() {
		System.clearProperty(CONFIG_DIR);
		assertEquals(new File(new File(System.getProperty("user.home"), ".unbbayes"), "config.cfg"),
				ConfigurationsController.getInstance().getUserConfigurationsFile());
		System.setProperty(CONFIG_DIR, "settings");
		assertEquals(new File("settings", "config.cfg"),
				ConfigurationsController.getInstance().getUserConfigurationsFile());
	}

	/** The number of recent files on the page is the number the program keeps. */
	@Test
	public void recentFiles() {
		Configurations configurations = new Configurations();
		for (int i = 0; i < 100; i++) {
			configurations.addPreviewFile("file" + i);
		}
		for (String line : page.lines()) {
			if (line.startsWith("| `config.cfg`")) {
				Matcher number = RECENT_FILES.matcher(line);
				assertTrue(line, number.find());
				assertEquals(line, configurations.getPreviewOpenFiles().size(), Integer.parseInt(number.group(1)));
				return;
			}
		}
		throw new AssertionError(pagePath + ": no row for config.cfg");
	}
}
