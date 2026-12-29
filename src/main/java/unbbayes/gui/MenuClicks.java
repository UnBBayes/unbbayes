package unbbayes.gui;

import java.awt.AWTEvent;
import java.awt.EventQueue;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Supplier;

import javax.swing.AbstractButton;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

/**
 * Makes a button open a menu, and a click on the button close it again. Swing closes an open menu at the press, before the button
 * sees it, so the rest of that click must not open the menu once more (#2985).
 */
final class MenuClicks implements PopupMenuListener {

	/** When the mouse press happened that closed the menu last ({@link MouseEvent#getWhen()}), or -1. */
	private long closedByPressAt = -1;
	/** Whether the click going on now has closed the menu already. */
	private boolean clickClosedIt;
	private JPopupMenu last;

	private MenuClicks() {
	}

	/** @param show makes the menu ready, shows it and returns it */
	static void open(AbstractButton button, Supplier<JPopupMenu> show) {
		MenuClicks clicks = new MenuClicks();
		button.addMouseListener(new MouseAdapter() {
			@Override
			public void mousePressed(MouseEvent e) {
				clicks.clickClosedIt = e.getWhen() == clicks.closedByPressAt;
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				SwingUtilities.invokeLater(() -> clicks.clickClosedIt = false); // later, because the button may act after this
			}
		});
		button.addActionListener(e -> {
			if (clicks.clickClosedIt) {
				return;
			}
			JPopupMenu menu = show.get();
			if (menu != clicks.last) { // a button may show the same menu each time, or a new one
				menu.addPopupMenuListener(clicks);
				clicks.last = menu;
			}
		});
	}

	@Override
	public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
		AWTEvent cause = EventQueue.getCurrentEvent();
		closedByPressAt = cause instanceof MouseEvent && cause.getID() == MouseEvent.MOUSE_PRESSED
				? ((MouseEvent) cause).getWhen() : -1;
	}

	@Override
	public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
		// only closing matters
	}

	@Override
	public void popupMenuCanceled(PopupMenuEvent e) {
		// popupMenuWillBecomeInvisible comes too
	}
}
