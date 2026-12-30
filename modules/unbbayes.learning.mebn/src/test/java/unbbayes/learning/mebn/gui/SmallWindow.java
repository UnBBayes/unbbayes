package unbbayes.learning.mebn.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Rectangle;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingUtilities;

/**
 * The window as on a screen 1,024 pixels wide, and as on one of 1,366 at 150 %, which Java lays out as 911: on Windows, a text once pushed the main button
 * out of it (#3994).
 */
final class SmallWindow {

	/** What is left for the pages of a window as wide as the screen, inside its frame; 984 is a window of 1,000 (#3317). */
	private static final int[] WIDTHS = { 1008, 984, 895 };
	private static final int HEIGHT = 660;
	private static final String LONG = "Saved as C:\\Users\\Maria\\Documents\\" + String.join("\\", Collections.nCopies(12, "houses and towns")) + ".ubf";

	private SmallWindow() {
	}

	/** Every button that the page shows, also the ticks, the choices and the links, is inside the window at its full width, whatever the status line says. */
	static void check(LearningWindow w, String page) {
		for (int width : WIDTHS) {
			check(w, page + ", " + width, width);
			JLabel status = (JLabel) Ui.named(w, "status");
			if (status != null) {
				String said = status.getText();
				status.setText(LONG);
				check(w, page + ", " + width + ", a long status", width);
				assertEquals(page, Ui.escaped(LONG), status.getToolTipText());
				status.setText(said);
			}
		}
	}

	private static void check(LearningWindow w, String page, int width) {
		w.setSize(width, HEIGHT);
		for (int i = 0; i < 5; i++) { // until no text changes its height any more, as a window on the screen does by itself
			invalidate(w);
			layOut(w);
		}
		List<String> wrong = new ArrayList<String>();
		int seen = buttons(w, w, wrong);
		assertTrue(page + " has buttons", seen > 1);
		if (width >= 984) {
			sideways(w, wrong); // no page scrolls sideways from a window of 1,000 on
		}
		assertEquals(page, Collections.emptyList(), wrong);
	}

	private static void sideways(Container c, List<String> wrong) {
		for (Component x : c.getComponents()) {
			if (!x.isVisible()) {
				continue;
			}
			if (x instanceof Container) {
				sideways((Container) x, wrong);
			}
		}
		if (c instanceof JViewport && ((JViewport) c).getView() instanceof StartPage.Sheet) {
			Component view = ((JViewport) c).getView();
			if (view.getWidth() > c.getWidth()) {
				wrong.add("a page scrolls sideways: " + view.getWidth() + " in " + c.getWidth());
			}
		}
	}

	private static int buttons(Container c, LearningWindow w, List<String> wrong) {
		int seen = 0;
		for (Component x : c.getComponents()) {
			if (!x.isVisible()) {
				continue;
			}
			if (x instanceof AbstractButton && !(c instanceof javax.swing.JScrollBar) && !(c instanceof javax.swing.JComboBox)) {
				seen++;
				String name = x.getName() + " \u201c" + ((AbstractButton) x).getText() + "\u201d";
				if (x instanceof JButton && x.getWidth() < x.getPreferredSize().width) {
					wrong.add(name + " is squeezed to " + x.getWidth() + " of " + x.getPreferredSize().width);
				}
				String cut = cut(x, w);
				if (cut != null) {
					wrong.add(name + cut);
				}
			}
			if (x instanceof Container) {
				seen += buttons((Container) x, w, wrong);
			}
		}
		return seen;
	}

	/** @return where a part of it can't be seen, or null */
	private static String cut(Component x, LearningWindow w) {
		Component inner = x;
		for (Container c = x.getParent(); c != null; c = c.getParent()) {
			if (c instanceof JViewport && c.getParent() instanceof JScrollPane
					&& ((JScrollPane) c.getParent()).getHorizontalScrollBarPolicy() != ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER) {
				inner = c; // it can be scrolled there, so its pane has to be inside
			}
			Rectangle at = SwingUtilities.convertRectangle(inner.getParent(), inner.getBounds(), c);
			if (inner != c && (at.x < 0 || at.x + at.width > c.getWidth())) {
				return " is cut off: " + at.x + " to " + (at.x + at.width) + " of " + c.getWidth() + " in " + c.getClass().getSimpleName() + " " + c.getName();
			}
			if (c == w) {
				return null;
			}
		}
		throw new AssertionError("not in the window");
	}

	private static void invalidate(Container c) {
		for (Component x : c.getComponents()) {
			if (x instanceof Container) {
				invalidate((Container) x);
			}
		}
		c.invalidate();
	}

	private static void layOut(Container c) {
		c.doLayout();
		for (Component x : c.getComponents()) {
			if (x instanceof Container) {
				layOut((Container) x);
			}
		}
	}
}
