package unbbayes.gui;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.EnumMap;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.AbstractAction;
import javax.swing.ActionMap;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.JInternalFrame;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.event.MenuEvent;
import javax.swing.event.MenuListener;

import unbbayes.draw.UCanvas;
import unbbayes.gui.util.Shortcuts;

/**
 * The zoom commands of the View menu (issue #59): Zoom In (⌘+), Zoom Out (⌘−), Actual
 * Size (⌘0) and Zoom to Fit (⇧⌘1). They act on the network canvas of the selected
 * window, in edit or compiled mode, and do nothing when no network window is selected.
 * <p>
 * The menu shows ⌘= for Zoom In (the key that types "+" on most keyboards without
 * Shift); ⌘+ with Shift, and the keypad's + and −, work too (see
 * {@link #installAlternativeKeys(JComponent, EditMenu.WindowSupplier)}).
 */
public final class ZoomMenuItems {

	/** The zoom commands, in menu order. */
	public enum Command {
		ZOOM_IN("zoomInItem", "zoomInItemMn", Shortcuts.menuKey(KeyEvent.VK_EQUALS)),
		ZOOM_OUT("zoomOutItem", "zoomOutItemMn", Shortcuts.menuKey(KeyEvent.VK_MINUS)),
		ACTUAL_SIZE("actualSizeItem", "actualSizeItemMn", Shortcuts.menuKey(KeyEvent.VK_0)),
		ZOOM_TO_FIT("zoomToFitItem", "zoomToFitItemMn", Shortcuts.menuKey(KeyEvent.VK_1, InputEvent.SHIFT_DOWN_MASK));

		private final String textKey;
		private final String mnemonicKey;
		private final KeyStroke accelerator;

		Command(String textKey, String mnemonicKey, KeyStroke accelerator) {
			this.textKey = textKey;
			this.mnemonicKey = mnemonicKey;
			this.accelerator = accelerator;
		}

		/** @return the resource key of the item's text */
		public String getTextKey() {
			return textKey;
		}

		/** @return the resource key of the item's mnemonic */
		public String getMnemonicKey() {
			return mnemonicKey;
		}

		/** @return the menu accelerator */
		public KeyStroke getAccelerator() {
			return accelerator;
		}
	}

	private ZoomMenuItems() {
		// static helpers only
	}

	/**
	 * Adds the four zoom items to {@code menu}.
	 *
	 * @param menu     the View menu
	 * @param resource the GUI resources ({@code unbbayes.gui.resources.GuiResources})
	 * @param windows  gives the selected internal window when a command runs
	 * @return the items added, by command
	 */
	public static Map<Command, JMenuItem> addTo(JMenu menu, ResourceBundle resource,
			final EditMenu.WindowSupplier windows) {
		final Map<Command, JMenuItem> items = new EnumMap<Command, JMenuItem>(Command.class);
		for (final Command command : Command.values()) {
			JMenuItem item = new JMenuItem(new AbstractAction(resource.getString(command.getTextKey())) {
				private static final long serialVersionUID = 1L;

				public void actionPerformed(ActionEvent e) {
					perform(command, canvasOf(windows.getSelectedWindow()));
				}
			});
			item.setMnemonic(resource.getString(command.getMnemonicKey()).charAt(0));
			item.setAccelerator(command.getAccelerator());
			items.put(command, item);
			menu.add(item);
		}
		menu.addMenuListener(new MenuListener() {
			public void menuSelected(MenuEvent e) {
				enable(canvasOf(windows.getSelectedWindow()) != null);
			}

			public void menuDeselected(MenuEvent e) {
				enable(true); // a disabled item would not take its key
			}

			public void menuCanceled(MenuEvent e) {
				enable(true);
			}

			private void enable(boolean enabled) {
				for (JMenuItem item : items.values()) {
					item.setEnabled(enabled);
				}
			}
		});
		return items;
	}

	/**
	 * Also accepts the other usual keys for zooming, which a menu item cannot list as a
	 * second accelerator: ⇧⌘= and ⌘+ (Zoom In), and ⌘ with the keypad's + and −.
	 *
	 * @param root    the frame's root pane (keys work anywhere in the window)
	 * @param windows gives the selected internal window when a key is pressed
	 */
	public static void installAlternativeKeys(JComponent root, final EditMenu.WindowSupplier windows) {
		InputMap inputs = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
		ActionMap actions = root.getActionMap();
		bind(inputs, actions, Shortcuts.menuKey(KeyEvent.VK_EQUALS, InputEvent.SHIFT_DOWN_MASK), Command.ZOOM_IN, windows);
		bind(inputs, actions, Shortcuts.menuKey(KeyEvent.VK_PLUS), Command.ZOOM_IN, windows);
		bind(inputs, actions, Shortcuts.menuKey(KeyEvent.VK_ADD), Command.ZOOM_IN, windows);
		bind(inputs, actions, Shortcuts.menuKey(KeyEvent.VK_SUBTRACT), Command.ZOOM_OUT, windows);
	}

	private static void bind(InputMap inputs, ActionMap actions, KeyStroke key, final Command command,
			final EditMenu.WindowSupplier windows) {
		String name = "unbbayes.zoom." + command.name() + "." + key;
		inputs.put(key, name);
		actions.put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			public void actionPerformed(ActionEvent e) {
				perform(command, canvasOf(windows.getSelectedWindow()));
			}
		});
	}

	/**
	 * @param window an internal window, may be null
	 * @return the canvas that it shows, or null if it shows none
	 */
	static UCanvas canvasOf(JInternalFrame window) {
		if (window instanceof NetworkWindow) {
			return ((NetworkWindow) window).getShownCanvas();
		}
		if (window instanceof ZoomableWindow) {
			return ((ZoomableWindow) window).getZoomCanvas();
		}
		return null;
	}

	/**
	 * Runs {@code command} on {@code canvas}.
	 *
	 * @param command the zoom command
	 * @param canvas  the canvas; nothing happens if null
	 */
	public static void perform(Command command, UCanvas canvas) {
		if (canvas == null) {
			return;
		}
		switch (command) {
		case ZOOM_IN:
			canvas.zoomIn();
			break;
		case ZOOM_OUT:
			canvas.zoomOut();
			break;
		case ACTUAL_SIZE:
			canvas.resetZoom();
			break;
		case ZOOM_TO_FIT:
			canvas.zoomToFit();
			break;
		default:
			break;
		}
	}
}
