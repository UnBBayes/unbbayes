package unbbayes.gui.prm;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.Enumeration;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.prm.resources.PrmResources;
import unbbayes.gui.prm.resources.PrmResources_pt;

/**
 * The PRM window's texts follow the interface language (issue #560). They were hard-coded in English
 * in every language. The window test pins the default locale to Portuguese, builds a PRM window on
 * the event dispatch thread and reads its tab titles: it fails on the hard-coded "Schema" and
 * "Skeleton".
 */
public class PrmTextsTest {

	private Locale saved;

	@Before
	public void portuguese() {
		saved = Locale.getDefault();
		Locale.setDefault(new Locale("pt", "BR"));
	}

	@After
	public void restore() {
		Locale.setDefault(saved);
	}

	@Test
	public void windowTabsAreInPortuguese() throws Exception {
		String[] tabs = new String[2];
		SwingUtilities.invokeAndWait(() -> {
			JTabbedPane pane = find(PRMWindow.newInstance(), JTabbedPane.class);
			tabs[0] = pane.getTitleAt(0);
			tabs[1] = pane.getTitleAt(1);
		});
		assertEquals("Esquema", tabs[0]);
		assertEquals("Esqueleto", tabs[1]);
	}

	/** Every English key has a Portuguese text, and no Portuguese text is left in English. */
	@Test
	public void bundlesHaveTheSameKeysAndPortugueseIsTranslated() {
		ResourceBundle en = new PrmResources();
		ResourceBundle pt = new PrmResources_pt();
		for (Enumeration<String> keys = en.getKeys(); keys.hasMoreElements();) {
			String key = keys.nextElement();
			assertTrue("missing in pt: " + key, pt.containsKey(key));
			assertFalse("not translated: " + key, en.getString(key).equals(pt.getString(key)));
		}
		assertEquals(en.keySet(), pt.keySet());
	}

	@SuppressWarnings("unchecked")
	private static <T> T find(Container root, Class<T> type) {
		for (Component c : root.getComponents()) {
			if (type.isInstance(c)) {
				return (T) c;
			}
			if (c instanceof Container) {
				T found = find((Container) c, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
