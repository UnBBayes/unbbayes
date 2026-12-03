package unbbayes.gui;

import java.awt.Window;
import java.awt.event.KeyEvent;
import java.util.ResourceBundle;

import javax.swing.JCheckBoxMenuItem;

import unbbayes.draw.GridPreference;
import unbbayes.gui.util.Shortcuts;

/**
 * The View menu's "Show Grid" check box (issue #32): turns the dot grid of every network
 * canvas on or off and remembers the choice in the user preferences
 * ({@link GridPreference}).
 * <p>
 * Shortcut: the platform menu key with the apostrophe (Ctrl+' or &#8984;'), the usual
 * "show grid" key of drawing tools.
 */
public class ShowGridMenuItem extends JCheckBoxMenuItem {

	private static final long serialVersionUID = 1L;

	/** Resource key of the item's text. */
	public static final String TEXT_KEY = "showGridItem";
	/** Resource key of the item's mnemonic. */
	public static final String MNEMONIC_KEY = "showGridItemMn";

	/**
	 * Creates the item, ticked if the grid is shown.
	 *
	 * @param resource the GUI resources ({@code unbbayes.gui.resources.GuiResources})
	 */
	public ShowGridMenuItem(ResourceBundle resource) {
		super(resource.getString(TEXT_KEY), GridPreference.isShowGrid());
		setMnemonic(resource.getString(MNEMONIC_KEY).charAt(0));
		setAccelerator(Shortcuts.menuKey(KeyEvent.VK_QUOTE));
		addActionListener(e -> apply(isSelected()));
	}

	/**
	 * Saves the choice and repaints every window, so open canvases show it at once.
	 * Canvases on which {@code UCanvas.setShowGrid} was called keep their own setting.
	 *
	 * @param show whether canvases show the dot grid
	 */
	public static void apply(boolean show) {
		GridPreference.setShowGrid(show);
		for (Window window : Window.getWindows()) {
			window.repaint();
		}
	}
}
