package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.ResourceBundle;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import unbbayes.draw.NamesPreference;
import unbbayes.draw.UCanvas;

/** <i>View &rsaquo; Names on nodes</i> of the new window (#2985): full or short names, for every network and remembered. */
final class NamesMenu {

	private NamesMenu() {
	}

	static JMenu create(ResourceBundle words) {
		JMenu menu = new JMenu(words.getString("namesOnNodes"));
		menu.setMnemonic(words.getString("namesOnNodesMn").charAt(0));
		ButtonGroup group = new ButtonGroup();
		for (boolean full : new boolean[] {true, false}) {
			String key = full ? "fullNames" : "shortNames";
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(words.getString(key), full == NamesPreference.isFull());
			item.setMnemonic(words.getString(key + "Mn").charAt(0));
			item.addActionListener(e -> choose(full));
			// the options (#3000) change it too
			menu.addMenuListener(new MenuListener() {
				@Override
				public void menuSelected(MenuEvent e) {
					item.setSelected(full == NamesPreference.isFull());
				}

				@Override
				public void menuDeselected(MenuEvent e) {
					// nothing to do
				}

				@Override
				public void menuCanceled(MenuEvent e) {
					// nothing to do
				}
			});
			group.add(item);
			menu.add(item);
		}
		return menu;
	}

	/** Remembers the choice and shows it in every window. */
	static void choose(boolean full) {
		NamesPreference.setFull(full);
		for (Window window : Window.getWindows()) {
			fitBoxes(window);
			window.repaint();
		}
	}

	private static void fitBoxes(Container parent) {
		for (Component each : parent.getComponents()) {
			if (each instanceof UCanvas) {
				((UCanvas) each).fitBoxesToNames();
			} else if (each instanceof Container) {
				fitBoxes((Container) each);
			}
		}
	}
}
