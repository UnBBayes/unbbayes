package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.ResourceBundle;

import javax.swing.ButtonGroup;
import javax.swing.JMenu;
import javax.swing.JRadioButtonMenuItem;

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
			item.addActionListener(e -> {
				NamesPreference.setFull(full);
				for (Window window : Window.getWindows()) {
					fitBoxes(window);
					window.repaint();
				}
			});
			group.add(item);
			menu.add(item);
		}
		return menu;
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
