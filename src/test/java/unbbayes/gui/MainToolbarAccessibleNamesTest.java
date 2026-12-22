package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.AbstractButton;
import javax.swing.JToolBar;

import org.junit.After;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.controller.MainController;
import unbbayes.gui.util.AccessibleNames;
import unbbayes.gui.util.SplitToggleButton;

/**
 * The main window's toolbars have no unnamed button (#2385, the main window's half of #1853): the plug-in and the
 * tools {@link SplitToggleButton}s, which have a blank text, are named after their tooltip, as are the two buttons
 * inside each (the main half and the arrow).
 */
public class MainToolbarAccessibleNamesTest {

	private UnBBayesFrame frame;

	@BeforeClass
	public static void useFlatLaf() {
		FlatLightLaf.setup();
	}

	@Before
	public void openMainWindow() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				frame = new MainController().getScreen();
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void closeMainWindow() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				if (frame != null) {
					frame.dispose();
				}
			}
		});
	}

	private static void toolBars(Component c, List<JToolBar> found) {
		if (c instanceof JToolBar) {
			found.add((JToolBar) c);
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				toolBars(child, found);
			}
		}
	}

	/** Every button of every toolbar of the main window has a name; an icon button's is its tooltip. */
	@Test
	public void noMainToolbarButtonIsUnnamed() throws Throwable {
		final List<String> blank = new ArrayList<String>();
		final int[] checked = new int[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				List<JToolBar> bars = new ArrayList<JToolBar>();
				toolBars(frame.getContentPane(), bars);
				for (JToolBar bar : bars) {
					for (AbstractButton button : AccessibleNames.buttons(bar)) {
						checked[0]++;
						String name = button.getAccessibleContext().getAccessibleName();
						if (name == null || name.trim().isEmpty()) {
							blank.add(button.getClass().getSimpleName() + " tooltip=" + button.getToolTipText());
						}
					}
				}
			}
		});
		assertTrue("toolbar buttons found: " + checked[0], checked[0] >= 6);
		assertEquals("buttons without an accessible name", new ArrayList<String>(), blank);
	}

	/** Both split buttons and their two halves read as the translated tooltip. */
	@Test
	public void theSplitButtonsAreNamedAfterTheirTooltips() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				check(frame.getPluginSplitButton());
				check(frame.getToolsSplitButton());
			}
		});
	}

	private static void check(SplitToggleButton split) {
		String tip = split.getToolTipText();
		assertTrue("tooltip", tip != null && !tip.trim().isEmpty());
		assertEquals(tip, split.getAccessibleContext().getAccessibleName());
		assertEquals(tip, split.getMainButton().getAccessibleContext().getAccessibleName());
		assertEquals(tip, split.getDropDownButton().getAccessibleContext().getAccessibleName());
	}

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
