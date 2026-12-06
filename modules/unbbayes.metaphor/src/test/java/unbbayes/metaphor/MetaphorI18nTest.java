package unbbayes.metaphor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;

import java.util.Locale;

import javax.swing.JTabbedPane;

import org.junit.After;
import org.junit.Test;

import unbbayes.util.ResourceController;

/** The medical metaphor window uses the UI language, not hard-coded text (#539). */
public class MetaphorI18nTest {

	private final Locale original = ResourceController.newInstance().getDefaultLocale();

	@After
	public void restoreLocale() {
		ResourceController.newInstance().setDefaultLocale(original);
	}

	private JTabbedPane tabs(Locale locale) throws Exception {
		ResourceController.newInstance().setDefaultLocale(locale);
		MetaphorMainPanel panel = new MetaphorMainPanel();
		for (java.awt.Component c : panel.getComponents()) {
			if (c instanceof JTabbedPane) {
				return (JTabbedPane) c;
			}
		}
		return null;
	}

	@Test
	public void tabsFollowTheLanguage() throws Exception {
		JTabbedPane en = tabs(Locale.ENGLISH);
		assertNotNull(en);
		assertEquals("Evidence entry", en.getTitleAt(0));
		assertEquals("Report", en.getTitleAt(1));
		JTabbedPane pt = tabs(new Locale("pt", "BR"));
		assertEquals("Entrada de evidências", pt.getTitleAt(0));
		assertEquals("Laudo", pt.getTitleAt(1));
	}

	@Test
	public void resultTextsFollowTheLanguage() throws Exception {
		ResourceController.newInstance().setDefaultLocale(Locale.ENGLISH);
		assertEquals("Likely diagnoses:", new MetaphorResult().getLikelyListTitle());
		ResourceController.newInstance().setDefaultLocale(new Locale("pt", "BR"));
		assertEquals("Prováveis Diagnósticos:", new MetaphorResult().getLikelyListTitle());
	}
}
