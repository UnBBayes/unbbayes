package unbbayes.gui;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Insets;

import javax.swing.BoxLayout;
import javax.swing.ButtonGroup;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JToggleButton;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicTabbedPaneUI;

/**
 * The tabs of a table's area as buttons on its title line: the table and what plug-ins put beside it (#2987). The tabbed pane
 * stays, without its own row of tabs, and is as high as the tab that shows, so a tab that needs more height gets it.
 */
final class TabButtons extends JPanel {

	private static final long serialVersionUID = 1L;

	/** @param resized run after another tab was chosen */
	TabButtons(JTabbedPane tabs, Runnable resized) {
		setName("modelTableTabs");
		setLayout(new BoxLayout(this, BoxLayout.LINE_AXIS));
		ButtonGroup group = new ButtonGroup();
		JToggleButton[] buttons = new JToggleButton[tabs.getTabCount()];
		for (int i = 0; i < buttons.length; i++) {
			int tab = i;
			buttons[i] = new JToggleButton(tabs.getTitleAt(i), i == tabs.getSelectedIndex());
			buttons[i].setName("modelTableTab" + i);
			buttons[i].setToolTipText(tabs.getToolTipTextAt(i));
			buttons[i].putClientProperty("JButton.buttonType", "toolBarButton");
			buttons[i].addActionListener(e -> tabs.setSelectedIndex(tab));
			group.add(buttons[i]);
			add(buttons[i]);
		}
		setVisible(buttons.length > 1); // the table alone needs no button
		// on the model: whoever rebuilds the tabs takes the listeners of the pane away for a while
		tabs.getModel().addChangeListener(e -> {
			int shown = tabs.getSelectedIndex();
			if (shown >= 0 && shown < buttons.length) {
				buttons[shown].setSelected(true);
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
			return shown == null ? new Dimension() : shown.getPreferredSize();
		}
	}
}
