package unbbayes.gui.resources;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Test;

/**
 * English and Portuguese texts have the same keys (#1036). The core's text bundles are ListResourceBundle classes
 * named {@code Foo.java} (English, the default) and {@code Foo_pt.java}. A key only the Portuguese bundle has makes
 * an English user hit a {@code MissingResourceException} (for example {@code internalError} used to); a key only the
 * English bundle falls back to English text for a Portuguese user, and for a mnemonic it leaves a letter that is not
 * in the Portuguese label ({@code saveAsItemMn}). The assistant's bundles are checked on their own since #1406; this
 * test covers every {@code *_pt} bundle under {@code src/main/java}.
 */
public class ResourceBundleKeyParityTest {

	private static void collect(File dir, List<File> out) {
		File[] children = dir.listFiles();
		if (children == null) {
			return;
		}
		for (File child : children) {
			if (child.isDirectory()) {
				collect(child, out);
			} else if (child.getName().endsWith("_pt.java")) {
				out.add(child);
			}
		}
	}

	private static Set<String> keys(String className) throws Exception {
		return new TreeSet<String>(((ResourceBundle) Class.forName(className).newInstance()).keySet());
	}

	/** Every Portuguese bundle has an English one with exactly the same keys. */
	@Test
	public void everyPortugueseBundleHasTheKeysOfItsEnglishBundle() throws Exception {
		File root = new File(System.getProperty("basedir", System.getProperty("user.dir")), "src/main/java");
		List<File> portuguese = new ArrayList<File>();
		collect(root, portuguese);
		assertTrue("found the Portuguese bundles: " + portuguese.size(), portuguese.size() >= 10);
		StringBuilder problems = new StringBuilder();
		for (File pt : portuguese) {
			String path = root.toURI().relativize(pt.toURI()).getPath();
			String ptClass = path.substring(0, path.length() - ".java".length()).replace('/', '.');
			String enClass = ptClass.substring(0, ptClass.length() - "_pt".length());
			Set<String> english = keys(enClass);
			Set<String> port = keys(ptClass);
			Set<String> missing = new TreeSet<String>(english);
			missing.removeAll(port);
			Set<String> extra = new TreeSet<String>(port);
			extra.removeAll(english);
			if (!missing.isEmpty()) {
				problems.append(ptClass).append(" lacks ").append(missing).append('\n');
			}
			if (!extra.isEmpty()) {
				problems.append(ptClass).append(" has keys the English bundle lacks: ").append(extra).append('\n');
			}
		}
		assertEquals("English and Portuguese keys differ:\n" + problems, "", problems.toString());
	}

	/** A Portuguese mnemonic is a letter of its label, as the English ones are. */
	@Test
	public void saveAsMnemonicIsALetterOfThePortugueseLabel() throws Exception {
		ResourceBundle pt = new GuiResources_pt();
		String mnemonic = pt.getString("saveAsItemMn");
		assertEquals(1, mnemonic.length());
		assertTrue("'" + mnemonic + "' is in " + pt.getString("saveAsItem"),
				pt.getString("saveAsItem").toLowerCase().contains(mnemonic.toLowerCase()));
		assertFalse("not the one of Salvar", mnemonic.equalsIgnoreCase(pt.getString("saveItemMn")));
	}
}
