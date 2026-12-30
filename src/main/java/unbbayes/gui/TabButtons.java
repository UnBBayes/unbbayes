package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Insets;

import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

import com.formdev.flatlaf.util.UIScale;

/**
 * The tabs of a table's area as buttons on its title line: the table and what plug-ins put beside it (#2987). The tabbed pane
 * stays, without its own row of tabs, and is as high as the tab that shows, so a tab that needs more height gets it.
 */
final class TabButtons extends JPanel {

	private static final long serialVersionUID = 1L;

	/**
	 * @param accessibleName what a screen reader calls the switch
	 * @param resized        run after another tab was chosen
	 */
	TabButtons(JTabbedPane tabs, String accessibleName, Runnable resized) {
		setName("modelTableTabs");
		setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
		setVisible(tabs.getTabCount() > 1); // the table alone needs no switch
		if (tabs.getTabCount() == 0) {
			return;
		}
		String[] names = new String[tabs.getTabCount()];
		for (int i = 0; i < names.length; i++) {
			names[i] = tabs.getTitleAt(i);
		}
		// the same switch as Model and Beliefs
		ViewSwitch chosen = new ViewSwitch(accessibleName, names);
		for (int i = 0; i < names.length; i++) {
			chosen.setNameAt(i, "modelTableTab" + i);
			chosen.setEnabledAt(i, true, tabs.getToolTipTextAt(i));
		}
		chosen.setSelectedIndex(Math.max(0, tabs.getSelectedIndex()));
		chosen.addChangeListener(e -> tabs.setSelectedIndex(chosen.getSelectedIndex()));
		add(chosen);
		// on the model: whoever rebuilds the tabs takes the listeners of the pane away for a while
		tabs.getModel().addChangeListener(e -> {
			int shown = tabs.getSelectedIndex();
			if (shown >= 0 && shown < names.length) {
				chosen.setSelectedIndex(shown);
				SwingUtilities.invokeLater(() -> {
					tabs.revalidate();
					resized.run();
				});
			}
		});
		hideRow(tabs);
		tabs.addPropertyChangeListener("UI", e -> SwingUtilities.invokeLater(() -> hideRow(tabs))); // another theme
	}

	private static void hideRow(JTabbedPane tabs) {
		if (!(tabs.getUI() instanceof NoRow)) {
			tabs.setUI(new NoRow());
			tabs.revalidate();
		}
	}

	/** A tabbed pane that shows only the chosen tab's content. */
	private static final class NoRow extends BasicTabbedPaneUI {

		@Override
		protected int calculateTabAreaHeight(int placement, int runs, int maxTabHeight) {
			return 0;
		}

		@Override
		protected Insets getContentBorderInsets(int placement) {
			return new Insets(0, 0, 0, 0);
		}

		@Override
		protected Insets getTabAreaInsets(int placement) {
			return new Insets(0, 0, 0, 0);
		}

		@Override
		protected void paintTabArea(Graphics g, int placement, int selected) {
			// the buttons on the title line stand for the tabs
		}

		@Override
		protected void paintContentBorder(Graphics g, int placement, int selected) {
			// no frame: the content stands as it would alone
		}

		@Override
		public Dimension getPreferredSize(JComponent c) {
			Component shown = tabPane.getSelectedComponent();
			if (shown == null) {
				return new Dimension();
			}
			Dimension size = shown.getPreferredSize();
			Component table = tabPane.getComponentAt(0);
			if (shown != table) {
				// a plug-in's panel may ask for nothing: it gets the table's height, and at least a usable one
				size.height = Math.max(size.height, Math.max(table.getPreferredSize().height, UIScale.scale(160)));
			}
			return size;
		}
	}
}
