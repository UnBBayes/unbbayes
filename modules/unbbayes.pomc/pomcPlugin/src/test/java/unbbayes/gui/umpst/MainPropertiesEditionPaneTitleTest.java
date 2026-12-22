package unbbayes.gui.umpst;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import org.junit.Test;

/**
 * The title of a UMP-ST edition form ("Goals Details", "Detalhes do objetivo") stays visible when the form gets
 * less height than it needs (#2364). The goal editor puts the form in a split pane whose divider sits at 280
 * pixels; GridBagLayout then centred the form's rows, pushed the blue title banner above the top of the form and
 * over the titled border's text, and the title was cut in half in English and in Portuguese.
 */
public class MainPropertiesEditionPaneTitleTest {

	/** The blue of the title banner (MainPropertiesEditionPane). */
	private static final Color BANNER = new Color(0x4169AA);

	/**
	 * A pane shorter than the form's minimum height. On macOS at the tutorial's window size the goal editor's
	 * 280-pixel pane is already below it; headless fonts are smaller, so the test squeezes harder.
	 */
	private static final int SHORT = 150;

	/** The banner starts below the border's title in a pane shorter than the form's minimum height. */
	@Test
	public void bannerDoesNotCoverTheBorderTitleInAShortPane() {
		JPanel shown = new MainPropertiesEditionPane(new JButton("Return"), new JButton("Save"), "Goal",
				"Goals Details", null, null, false).getPanel();
		shown.setSize(465, SHORT);
		layOut(shown);
		Component banner = find(shown);
		assertTrue("no title banner found", banner != null);
		Point top = SwingUtilities.convertPoint(banner.getParent(), banner.getLocation(), shown);
		int titleBottom = shown.getInsets().top;
		assertTrue("the banner starts at y=" + top.y + ", above the end of the border's title (y=" + titleBottom
				+ ")", top.y >= titleBottom);
	}

	/** Lays out a container and everything in it, as showing it would (no window needed). */
	private static void layOut(Container c) {
		c.doLayout();
		for (Component child : c.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}

	/** The title banner: the panel painted in the banner's blue. */
	private static Component find(Container c) {
		for (Component child : c.getComponents()) {
			if (child instanceof JPanel && BANNER.equals(child.getBackground())) {
				return child;
			}
			if (child instanceof Container) {
				Component found = find((Container) child);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
