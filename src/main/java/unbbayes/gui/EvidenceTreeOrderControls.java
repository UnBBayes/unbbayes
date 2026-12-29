package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.util.ResourceBundle;

import javax.swing.ButtonGroup;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JMenu;
import javax.swing.JPopupMenu;
import javax.swing.JRadioButtonMenuItem;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

/**
 * The controls that choose the {@link EvidenceTreeOrder} (issue #57): a submenu for the
 * View menu and a small drop-down for the compiled view's toolbar. Both save the choice in
 * the user preferences and sort every open evidence tree again at once
 * ({@link #apply(EvidenceTreeOrder)}); each shows the current choice.
 */
public final class EvidenceTreeOrderControls {

	/** Resource key of the submenu's text (also the drop-down's tool tip). */
	public static final String MENU_KEY = "evidenceTreeOrderMenu";
	/** Resource key of the submenu's mnemonic. */
	public static final String MENU_MNEMONIC_KEY = "evidenceTreeOrderMenuMn";

	/**
	 * Client property set on the drop-downs made by {@link #createComboBox(ResourceBundle)},
	 * so {@link #apply(EvidenceTreeOrder)} finds them in open windows.
	 */
	static final String COMBO_BOX_PROPERTY = "unbbayes.evidenceTreeOrderBox";

	private EvidenceTreeOrderControls() {
	}

	/**
	 * Creates the View menu's "Evidence Tree Order" submenu: one radio item per order. The
	 * tick is refreshed whenever the menu opens, since the drop-down can change the choice.
	 *
	 * @param resource the GUI resources ({@code unbbayes.gui.resources.GuiResources})
	 * @return the submenu
	 */
	public static JMenu createMenu(ResourceBundle resource) {
		final JMenu menu = new JMenu(resource.getString(MENU_KEY));
		menu.setMnemonic(resource.getString(MENU_MNEMONIC_KEY).charAt(0));
		if (WindowStyle.current() == WindowStyle.NEW) {
			fillAsList(menu, resource);
			menu.addMenuListener(new MenuListener() {
				public void menuSelected(MenuEvent e) {
					menu.removeAll();
					fillAsList(menu, resource);
				}
				public void menuDeselected(MenuEvent e) {
				}
				public void menuCanceled(MenuEvent e) {
				}
			});
			return menu;
		}
		ButtonGroup group = new ButtonGroup();
		for (final EvidenceTreeOrder order : EvidenceTreeOrder.values()) {
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(resource.getString(order.getTextKey()));
			item.setMnemonic(resource.getString(order.getTextKey() + EvidenceTreeOrder.MNEMONIC_SUFFIX).charAt(0));
			item.putClientProperty(EvidenceTreeOrder.class, order);
			item.setSelected(order == EvidenceTreeOrder.getPreferred());
			item.addActionListener(e -> apply(order));
			group.add(item);
			menu.add(item);
		}
		menu.addMenuListener(new MenuListener() {
			public void menuSelected(MenuEvent e) {
				syncMenu(menu);
			}
			public void menuDeselected(MenuEvent e) {
			}
			public void menuCanceled(MenuEvent e) {
			}
		});
		return menu;
	}

	/** Adds the entries of the menu <i>List</i> of the window of Core 5.0 (#2989): three orders, and <i>Observed nodes on top</i>. */
	static void fillAsList(JComponent menu, ResourceBundle resource) {
		ButtonGroup group = new ButtonGroup();
		for (EvidenceTreeOrder order : EvidenceTreeOrder.inList()) {
			JRadioButtonMenuItem item = new JRadioButtonMenuItem(resource.getString(order.getListTextKey()),
					order == EvidenceTreeOrder.getListOrder());
			item.setName(order.getListTextKey());
			item.putClientProperty(EvidenceTreeOrder.class, order);
			item.addActionListener(e -> {
				EvidenceTreeOrder.setListOrder(order);
				refreshAll();
			});
			group.add(item);
			menu.add(item);
		}
		menu.add(new JPopupMenu.Separator());
		JCheckBoxMenuItem onTop = new JCheckBoxMenuItem(resource.getString("listObservedOnTop"), EvidenceTreeOrder.isObservedOnTop());
		onTop.setName("listObservedOnTop");
		onTop.addActionListener(e -> {
			EvidenceTreeOrder.setObservedOnTop(onTop.isSelected());
			refreshAll();
		});
		menu.add(onTop);
	}

	/**
	 * Ticks the item of the current choice in a menu made by {@link #createMenu}.
	 *
	 * @param menu the submenu
	 */
	static void syncMenu(JMenu menu) {
		EvidenceTreeOrder current = EvidenceTreeOrder.getPreferred();
		for (int i = 0; i < menu.getItemCount(); i++) {
			if (menu.getItem(i) != null) {
				menu.getItem(i).setSelected(
						menu.getItem(i).getClientProperty(EvidenceTreeOrder.class) == current);
			}
		}
	}

	/**
	 * Creates the drop-down for the compiled view's toolbar, showing the current choice.
	 * It is kept at its preferred size so the toolbar does not stretch it.
	 *
	 * @param resource the GUI resources ({@code unbbayes.gui.resources.GuiResources})
	 * @return the drop-down; its items are the {@link EvidenceTreeOrder} constants
	 */
	public static JComboBox<EvidenceTreeOrder> createComboBox(final ResourceBundle resource) {
		final boolean asList = WindowStyle.current() == WindowStyle.NEW;
		final JComboBox<EvidenceTreeOrder> box = new JComboBox<EvidenceTreeOrder>(
				asList ? EvidenceTreeOrder.inList().toArray(new EvidenceTreeOrder[0]) : EvidenceTreeOrder.values());
		box.setRenderer(new DefaultListCellRenderer() {
			private static final long serialVersionUID = 1L;

			@Override
			public Component getListCellRendererComponent(JList<?> list, Object value, int index,
					boolean isSelected, boolean cellHasFocus) {
				Object text = value instanceof EvidenceTreeOrder
						? resource.getString(asList ? ((EvidenceTreeOrder) value).getListTextKey() : ((EvidenceTreeOrder) value).getTextKey())
						: value;
				return super.getListCellRendererComponent(list, text, index, isSelected, cellHasFocus);
			}
		});
		box.setSelectedItem(asList ? EvidenceTreeOrder.getListOrder() : EvidenceTreeOrder.getPreferred());
		box.setToolTipText(resource.getString(MENU_KEY));
		box.setFocusable(false);
		box.setMaximumSize(box.getPreferredSize());
		box.putClientProperty(COMBO_BOX_PROPERTY, Boolean.TRUE);
		box.addActionListener(e -> {
			Object selected = box.getSelectedItem();
			// apply() selects the item in every drop-down: only act on a new choice
			if (asList && selected instanceof EvidenceTreeOrder) {
				if (selected != EvidenceTreeOrder.getListOrder()) {
					EvidenceTreeOrder.setListOrder((EvidenceTreeOrder) selected);
					refreshAll();
				}
			} else if (selected instanceof EvidenceTreeOrder && selected != EvidenceTreeOrder.getPreferred()) {
				apply((EvidenceTreeOrder) selected);
			}
		});
		return box;
	}

	/**
	 * Saves the choice and sorts every open evidence tree that follows it again (trees on
	 * which {@link EvidenceTree#setOrder} was called keep their own order), and shows it in
	 * every order drop-down.
	 *
	 * @param order the order chosen
	 */
	public static void apply(EvidenceTreeOrder order) {
		EvidenceTreeOrder.setPreferred(order);
		refreshAll();
	}

	private static void refreshAll() {
		for (Window window : Window.getWindows()) {
			refresh(window);
		}
	}

	/**
	 * Sorts the evidence trees inside a component again and updates its drop-downs.
	 *
	 * @param component a window, or any component holding evidence trees
	 */
	static void refresh(Component component) {
		if (component instanceof EvidenceTree) {
			((EvidenceTree) component).applyOrder();
		} else if (component instanceof BeliefsList) {
			((BeliefsList) component).refresh();
		} else if (component instanceof JComboBox
				&& ((JComboBox<?>) component).getClientProperty(COMBO_BOX_PROPERTY) != null) {
			((JComboBox<?>) component).setSelectedItem(WindowStyle.current() == WindowStyle.NEW ? EvidenceTreeOrder.getListOrder()
					: EvidenceTreeOrder.getPreferred());
		}
		if (component instanceof Container) {
			for (Component child : ((Container) component).getComponents()) {
				refresh(child);
			}
		}
	}
}
