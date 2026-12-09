package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertSame;

import javax.swing.JMenu;
import javax.swing.JMenuBar;

import org.junit.Test;

/**
 * The Help menu stays the last menu of the main window (issue #242, SourceForge bug #146): the
 * Plug-ins menu and the menus that plug-ins create for their own categories are inserted before
 * it, through {@link UnBBayesFrame#addMenuBeforeHelp(JMenuBar, JMenu, JMenu)}. Menu bars and menus
 * are lightweight components, so this runs without a display.
 */
public class HelpMenuLastTest {

	/** @return a menu bar with File, Window and Help, as the main window builds it */
	private static JMenuBar barWith(JMenu help) {
		JMenuBar bar = new JMenuBar();
		bar.add(new JMenu("File"));
		bar.add(new JMenu("Window"));
		bar.add(help);
		return bar;
	}

	/** Plug-ins first, then a plug-in category menu: both land before Help, in that order. */
	@Test
	public void menusAddedLaterGoBeforeHelp() {
		JMenu help = new JMenu("Help");
		JMenuBar bar = barWith(help);
		JMenu plugins = new JMenu("Plug-ins");
		JMenu category = new JMenu("MEBN");

		UnBBayesFrame.addMenuBeforeHelp(bar, plugins, help);
		UnBBayesFrame.addMenuBeforeHelp(bar, category, help);

		assertEquals(5, bar.getMenuCount());
		assertSame(plugins, bar.getMenu(2));
		assertSame(category, bar.getMenu(3));
		assertSame("Help is the last menu", help, bar.getMenu(4));
	}

	/** The Help menu is found by identity, so a translated title ("Ajuda") does not matter. */
	@Test
	public void helpIsFoundWhateverItsTitle() {
		JMenu help = new JMenu("Ajuda");
		JMenuBar bar = barWith(help);
		JMenu category = new JMenu("Aprendizagem");

		UnBBayesFrame.addMenuBeforeHelp(bar, category, help);

		assertSame(category, bar.getMenu(2));
		assertSame(help, bar.getMenu(3));
	}

	/** Without a Help menu in the bar (or none known), the menu is simply added at the end. */
	@Test
	public void withoutHelpTheMenuGoesLast() {
		JMenuBar bar = new JMenuBar();
		bar.add(new JMenu("File"));
		JMenu category = new JMenu("Tools");

		UnBBayesFrame.addMenuBeforeHelp(bar, category, null);
		assertSame(category, bar.getMenu(1));

		JMenu other = new JMenu("Other");
		UnBBayesFrame.addMenuBeforeHelp(bar, other, new JMenu("Help, not in this bar"));
		assertSame(other, bar.getMenu(2));
	}
}
