package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.util.Locale;

import org.junit.Test;

/** What the manager says if no window can show a folder names that folder rightly (#4558). */
public class FolderNotOpenedTest {

	private final File plugins = new File("home/.unbbayes/plugins-5");
	private final File kept = new File("home/.unbbayes/kept");

	@Test
	public void theFolderForPlugins() {
		assertEquals("folderNotOpened", PluginManagerWindow.notOpenedKey(plugins, plugins, kept));
	}

	@Test
	public void theKeptFiles() {
		assertEquals("keptNotOpened", PluginManagerWindow.notOpenedKey(new File(kept, "unbbayes.metaphor-1.3.2"), plugins, kept));
	}

	@Test
	public void theFolderOfOnePlugin() {
		assertEquals("otherFolderNotOpened", PluginManagerWindow.notOpenedKey(new File(plugins, "mine"), plugins, kept));
		assertEquals("otherFolderNotOpened", PluginManagerWindow.notOpenedKey(new File("elsewhere"), plugins, null));
	}

	@Test
	public void eachSentenceIsInBothLanguages() {
		for (Locale language : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			PluginWords words = new PluginWords(language);
			for (String key : new String[] { "folderNotOpened", "keptNotOpened", "otherFolderNotOpened" }) {
				String said = words.get(key, "X");
				assertEquals(said, true, said.endsWith(": X"));
			}
		}
		assertEquals("Os arquivos guardados ficam aqui: X", new PluginWords(new Locale("pt")).get("keptNotOpened", "X"));
	}
}
