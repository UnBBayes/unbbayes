package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.Test;

/**
 * The texts behind the main toolbar's accessible names (#2385). It needs no window, so it runs in the headless job
 * too; the window-based checks are in {@link MainToolbarAccessibleNamesTest}.
 */
public class MainToolbarTextsTest {

	/** The two tooltips exist in English and in Portuguese, so the names do. */
	@Test
	public void theSplitButtonTextsAreInBothLanguages() {
		for (Locale locale : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle texts = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", locale);
			assertTrue(locale + " pluginMenu", !texts.getString("pluginMenu").trim().isEmpty());
			assertTrue(locale + " toolsMenu", !texts.getString("toolsMenu").trim().isEmpty());
		}
		assertEquals("Ferramentas", ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources",
				new Locale("pt")).getString("toolsMenu"));
	}
}
