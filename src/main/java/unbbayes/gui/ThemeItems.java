package unbbayes.gui;

import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * <i>Light</i>, <i>Dark</i> and <i>Match System</i> for a menu, with a mark on the one that is on (#2983). The mark is
 * set each time the menu opens, since the theme can be chosen in two places: the tool bar and <i>View</i>.
 */
final class ThemeItems {

	private static final Theme[] THEMES = { Theme.LIGHT, Theme.DARK, Theme.SYSTEM };
	private static final String[] TEXTS = { "lightThemeItem", "darkThemeItem", "systemThemeItem" };
	private static final String[] MNEMONICS = { "metalItemMn", "motifItemMn", "windowsItemMn" };

	private final List<JMenuItem> items = new ArrayList<JMenuItem>();

	private ThemeItems(ResourceBundle words, ActionListener[] actions) {
		ButtonGroup group = new ButtonGroup();
		for (int i = 0; i < THEMES.length; i++) {
			JMenuItem item = new JRadioButtonMenuItem(words.getString(TEXTS[i]));
			item.setMnemonic(words.getString(MNEMONICS[i]).charAt(0));
			item.addActionListener(actions[i]);
			group.add(item);
			items.add(item);
		}
		mark();
	}

	/**
	 * @param menu a menu that has nothing else
	 * @param actions what chooses the light theme, the dark one and the system's, in this order
	 */
	static void addTo(JMenu menu, ResourceBundle words, ActionListener... actions) {
		final ThemeItems themes = new ThemeItems(words, actions);
		for (JMenuItem item : themes.items) {
			menu.add(item);
		}
		// not the popup's event: the menu bar of macOS doesn't open that one
		menu.addMenuListener(new MenuListener() {
			public void menuSelected(MenuEvent e) {
				themes.mark();
			}

			public void menuDeselected(MenuEvent e) {
				// nothing to do
			}

			public void menuCanceled(MenuEvent e) {
				// nothing to do
			}
		});
	}

	/** The same, for a menu that a button opens. */
	static void addTo(JPopupMenu menu, ResourceBundle words, ActionListener... actions) {
		final ThemeItems themes = new ThemeItems(words, actions);
		for (JMenuItem item : themes.items) {
			menu.add(item);
		}
		menu.addPopupMenuListener(new PopupMenuListener() {
			public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
				themes.mark();
			}

			public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
				// nothing to do
			}

			public void popupMenuCanceled(PopupMenuEvent e) {
				// nothing to do
			}
		});
	}

	private void mark() {
		Theme on = Theme.shown();
		for (int i = 0; i < THEMES.length; i++) {
			if (THEMES[i] == on) {
				items.get(i).setSelected(true);
			}
		}
	}
}
