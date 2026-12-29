package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * Tabs that are only words, with a line under the one that is chosen, and the chosen tab's component below them (Core
 * 5.0, #2981). Tabs can be added while the window is open. The ones that don't fit go into a <b>⋯</b> menu at the end
 * of the row; the chosen tab always shows.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class TextTabs extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The space at each side of a word, and the one when there is little room, in pixels at 100%. */
	private static final int SIDE = 8, NARROW_SIDE = 6;

	private final List<Tab> tabs = new ArrayList<Tab>();
	private final Row row = new Row();
	private final Tab more;
	private final CardLayout cards = new CardLayout();
	private final JPanel content = new JPanel(cards);
	private int lastCard;
	private int selected = -1;

	/** @param accessibleName what a screen reader calls the row of tabs */
	public TextTabs(String accessibleName) {
		this(accessibleName, unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	TextTabs(String accessibleName, ResourceBundle resource) {
		super(new BorderLayout());
		more = new Tab(null, new Dots(), null, AccessibleRole.PUSH_BUTTON);
		more.setToolTipText(resource.getString("textTabsMore"));
		more.getAccessibleContext().setAccessibleName(resource.getString("textTabsMore"));
		more.addActionListener(e -> hiddenTabs().show(more, 0, more.getHeight()));
		more.setName("moreTabs");
		more.setVisible(false);
		row.add(more);
		row.getAccessibleContext().setAccessibleName(accessibleName);
		content.setOpaque(false);
		add(row, BorderLayout.NORTH);
		add(content, BorderLayout.CENTER);
		applyTheme();
	}

	/** Adds a tab at the end. The first one is chosen. */
	public void addTab(String name, Component component) {
		insertTab(name, component, tabs.size());
	}

	/** Adds a tab at this place. The chosen tab stays chosen. */
	public void insertTab(String name, Component component, int index) {
		Tab tab = new Tab(name, null, component, AccessibleRole.PAGE_TAB);
		tab.card = "tab" + lastCard++;
		tab.addActionListener(e -> setSelectedIndex(tabs.indexOf(tab)));
		tabs.add(index, tab);
		row.add(tab, index); // the menu's button is the last one
		content.add(component, tab.card);
		if (selected < 0) {
			setSelectedIndex(0);
		} else if (index <= selected) {
			selected++;
		}
		row.revalidate();
		row.repaint();
	}

	/** Takes a tab away. If it was the chosen one, the one after it is chosen, or the last. */
	public void removeTab(int index) {
		Tab tab = tabs.remove(index);
		row.remove(tab);
		content.remove(tab.component);
		tab.component.setVisible(true); // the card layout hides it, and the caller may use it elsewhere
		if (index < selected) {
			selected--;
		} else if (index == selected) {
			selected = -1;
			if (tabs.isEmpty()) {
				fireChange();
			} else {
				setSelectedIndex(Math.min(index, tabs.size() - 1));
			}
		}
		row.revalidate();
		row.repaint();
	}

	/** @return how many tabs there are */
	public int getTabCount() {
		return tabs.size();
	}

	/** @return the index of the tab that is chosen; -1 if there is none */
	public int getSelectedIndex() {
		return selected;
	}

	/** Gives a tab's button a name that doesn't change with the language, for tests and picture scenarios. */
	public void setNameAt(int index, String name) {
		tabs.get(index).setName(name);
	}

	/** Gives a tab's button a tooltip; null for none. */
	public void setToolTipTextAt(int index, String text) {
		tabs.get(index).setToolTipText(text);
	}

	/** @return the component of a tab */
	public Component getComponentAt(int index) {
		return tabs.get(index).component;
	}

	/** Chooses a tab, shows its component, and tells the listeners if it wasn't chosen already. */
	public void setSelectedIndex(int index) {
		Tab chosen = tabs.get(index);
		for (Tab tab : tabs) {
			tab.setSelected(tab == chosen); // also when the user clicks the chosen one, which would turn it off
		}
		if (index != selected) {
			selected = index;
			cards.show(content, chosen.card);
			row.revalidate(); // it may come out of the menu
			row.repaint();
			fireChange();
		}
	}

	private void fireChange() {
		ChangeEvent event = new ChangeEvent(this);
		for (ChangeListener listener : listenerList.getListeners(ChangeListener.class)) {
			listener.stateChanged(event);
		}
	}

	/** @param listener is told after every change of tab, by the user or by the program */
	public void addChangeListener(ChangeListener listener) {
		listenerList.add(ChangeListener.class, listener);
	}

	public void removeChangeListener(ChangeListener listener) {
		listenerList.remove(ChangeListener.class, listener);
	}

	/** @return how wide the row must be to show every tab's name */
	public int getWidthOfAllTabs() {
		return row.widthOf(tabs, SIDE) + row.getInsets().left + row.getInsets().right;
	}

	/** @return the menu with the tabs that don't fit now */
	JPopupMenu hiddenTabs() {
		JPopupMenu menu = new JPopupMenu();
		for (final Tab tab : tabs) {
			if (!tab.isVisible()) {
				JMenuItem item = new JMenuItem(tab.getText());
				item.putClientProperty("html.disable", true);
				item.addActionListener(e -> setSelectedIndex(tabs.indexOf(tab)));
				menu.add(item);
			}
		}
		return menu;
	}

	/** @return the button of a tab, for tests */
	PartButton getButton(int index) {
		return tabs.get(index);
	}

	/** @return the button that opens the menu of tabs, for tests */
	PartButton getMoreButton() {
		return more;
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (content != null) { // null while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		CanvasPalette palette = CanvasPalette.current();
		setBackground(palette.nodeFill());
		row.setBackground(palette.nodeFill());
		int room = UIScale.scale(PartRow.ROOM);
		row.setBorder(BorderFactory.createCompoundBorder(
				BorderFactory.createMatteBorder(0, 0, Math.max(1, UIScale.scale(1)), 0, palette.divider()),
				BorderFactory.createEmptyBorder(0, room, 0, room)));
	}

	/** One tab, or the button at the end of the row. */
	private static class Tab extends PartButton {

		private static final long serialVersionUID = 1L;

		private final Component component;
		private String card;

		Tab(String name, Icon shape, Component component, AccessibleRole role) {
			super(name, shape, 13f, SIDE, 9, role);
			this.component = component;
		}

		@Override
		void paintState(Graphics2D g, CanvasPalette palette) {
			if (isSelected()) {
				int inset = UIScale.scale(NARROW_SIDE);
				int line = UIScale.scale(3);
				g.setColor(palette.accent());
				g.fillRect(inset, getHeight() - line, getWidth() - 2 * inset, line);
			}
		}

		@Override
		Color wordColor(CanvasPalette palette) {
			return isSelected() || isHovered() ? palette.text() : palette.mutedText();
		}
	}

	/** Three dots in a row. Drawn, because not every font has the character. */
	private static class Dots implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			g.setColor(CanvasPalette.current().text());
			int dot = UIScale.scale(3);
			for (int i = 0; i < 3; i++) {
				g.fillOval(x + i * UIScale.scale(5), y, dot, dot);
			}
		}

		@Override
		public int getIconWidth() {
			return 2 * UIScale.scale(5) + UIScale.scale(3);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(3);
		}
	}

	/** The row of tabs, which decides which ones go into the menu. */
	private class Row extends PartRow implements LayoutManager {

		private static final long serialVersionUID = 1L;

		Row() {
			super(null);
			setLayout(this);
		}

		/** Inside the tab and above its line, because the row has no room above and below its tabs. */
		@Override
		void paintFocus(Graphics g, Rectangle bounds) {
			Rectangle inside = new Rectangle(bounds);
			inside.height -= UIScale.scale(4);
			paintOutline(g, inside, -UIScale.scale(2f));
		}

		private int widthOf(List<Tab> some, int side) {
			int width = 0;
			for (Tab tab : some) {
				width += tab.widthWith(side);
			}
			return width;
		}

		@Override
		public void layoutContainer(Container parent) {
			Insets in = getInsets();
			int room = getWidth() - in.left - in.right;
			List<Tab> shown = new ArrayList<Tab>(tabs);
			int side = widthOf(shown, SIDE) > room ? NARROW_SIDE : SIDE;
			for (Tab tab : tabs) {
				tab.setSide(side);
			}
			if (widthOf(shown, side) > room) {
				int left = room - more.getPreferredSize().width;
				shown.clear();
				Tab chosen = selected < 0 ? null : tabs.get(selected);
				int used = chosen == null ? 0 : chosen.getPreferredSize().width;
				boolean full = false;
				for (Tab tab : tabs) {
					int width = tab.getPreferredSize().width;
					if (tab == chosen) {
						shown.add(tab);
					} else if (!full && used + width <= left) {
						shown.add(tab);
						used += width;
					} else {
						full = true; // the ones after it go too, so that the menu keeps their order
					}
				}
			}
			int x = in.left;
			int height = getHeight() - in.top - in.bottom;
			for (Tab tab : tabs) {
				boolean show = shown.contains(tab);
				tab.setVisible(show);
				if (show) {
					int width = tab.getPreferredSize().width;
					tab.setBounds(x, in.top, width, height);
					x += width;
				}
			}
			more.setVisible(shown.size() < tabs.size());
			more.setBounds(x, in.top, more.getPreferredSize().width, height);
		}

		@Override
		public Dimension preferredLayoutSize(Container parent) {
			Insets in = getInsets();
			int height = more.getPreferredSize().height;
			for (Tab tab : tabs) {
				height = Math.max(height, tab.getPreferredSize().height);
			}
			return new Dimension(widthOf(tabs, SIDE) + in.left + in.right, height + in.top + in.bottom);
		}

		@Override
		public Dimension minimumLayoutSize(Container parent) {
			Insets in = getInsets();
			return new Dimension(more.getPreferredSize().width + in.left + in.right,
					preferredLayoutSize(parent).height);
		}

		@Override
		public void addLayoutComponent(String name, Component c) {
			// the list of tabs is enough
		}

		@Override
		public void removeLayoutComponent(Component c) {
			// the list of tabs is enough
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJPanel() {
					private static final long serialVersionUID = 1L;

					@Override
					public AccessibleRole getAccessibleRole() {
						return AccessibleRole.PAGE_TAB_LIST;
					}
				};
			}
			return accessibleContext;
		}
	}
}
