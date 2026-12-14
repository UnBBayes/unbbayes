package unbbayes.metaphor.afin;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JTabbedPane;
import javax.swing.SwingUtilities;

import org.junit.AfterClass;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * The AFIN window's evidence-entry tab stays readable in the light and the dark theme (#1661).
 * <p>
 * {@link AFINMetaphorMainPanel} used to paint the tab and three of its panels a fixed white, so in
 * the dark theme the evidence tree's panel showed as a white block next to dark panels, and any
 * text the theme drew on it in its light colour would be unreadable. {@link #noPanelIsWhiteInTheDarkTheme}
 * fails on that code. The other tests guard the labels: each finds every label in the tab, works
 * out the colour actually painted behind it (the nearest opaque container), and checks the WCAG
 * contrast ratio between the two. Each check runs on the event dispatch thread, as Swing
 * components must be built there.
 */
public class AFINMetaphorMainPanelThemeTest {

	/** WCAG AA for normal text. */
	private static final double MIN_CONTRAST = 4.5;

	@AfterClass
	public static void restoreLightLaf() throws Exception {
		onEdt(() -> FlatLightLaf.setup());
	}

	@Test
	public void evidenceEntryIsReadableInTheLightTheme() throws Exception {
		onEdt(() -> {
			FlatLightLaf.setup();
			assertReadable(new AFINMetaphorMainPanel(), "light");
		});
	}

	@Test
	public void evidenceEntryIsReadableInTheDarkTheme() throws Exception {
		onEdt(() -> {
			FlatDarkLaf.setup();
			assertReadable(new AFINMetaphorMainPanel(), "dark");
		});
	}

	/** A window opened in the light theme stays readable after the user switches to dark. */
	@Test
	public void evidenceEntryFollowsAThemeSwitch() throws Exception {
		onEdt(() -> {
			FlatLightLaf.setup();
			AFINMetaphorMainPanel panel = new AFINMetaphorMainPanel();
			FlatDarkLaf.setup();
			SwingUtilities.updateComponentTreeUI(panel);
			assertReadable(panel, "light, then dark");
		});
	}

	/** In the dark theme no panel of the tab keeps the old fixed white. */
	@Test
	public void noPanelIsWhiteInTheDarkTheme() throws Exception {
		onEdt(() -> {
			FlatDarkLaf.setup();
			Container tab = evidenceEntryTab(new AFINMetaphorMainPanel());
			for (Container c : containers(tab, new ArrayList<Container>())) {
				assertFalse(c.getClass().getSimpleName() + " is white in the dark theme",
						Color.WHITE.equals(c.getBackground()));
			}
		});
	}

	/** Runs the steps on the event dispatch thread and rethrows what they throw, assertion errors included. */
	private static void onEdt(Runnable steps) throws Exception {
		Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				steps.run();
			} catch (Throwable t) {
				failure[0] = t;
			}
		});
		if (failure[0] instanceof Error) {
			throw (Error) failure[0];
		}
		if (failure[0] instanceof Exception) {
			throw (Exception) failure[0];
		}
	}

	private static void assertReadable(AFINMetaphorMainPanel panel, String theme) {
		List<JLabel> labels = labels(evidenceEntryTab(panel), new ArrayList<JLabel>());
		assertFalse("the evidence-entry tab has labels", labels.isEmpty());
		for (JLabel label : labels) {
			Color behind = paintedBehind(label);
			double ratio = contrast(label.getForeground(), behind);
			assertTrue(theme + ": label '" + label.getText() + "' " + label.getForeground() + " on "
					+ behind + " has contrast " + ratio, ratio >= MIN_CONTRAST);
		}
	}

	/** The first tab of the window: the evidence-entry panel. */
	private static Container evidenceEntryTab(AFINMetaphorMainPanel panel) {
		for (Component c : containers(panel, new ArrayList<Container>())) {
			if (c instanceof JTabbedPane) {
				return (Container) ((JTabbedPane) c).getComponentAt(0);
			}
		}
		throw new AssertionError("no tabbed pane in the AFIN window");
	}

	/** The background of the component itself if it is opaque, else of its nearest opaque ancestor. */
	private static Color paintedBehind(Component c) {
		for (Component at = c; at != null; at = at.getParent()) {
			if (!(at instanceof JComponent) || ((JComponent) at).isOpaque()) {
				return at.getBackground();
			}
		}
		return c.getBackground();
	}

	private static List<JLabel> labels(Container root, List<JLabel> found) {
		for (Component c : root.getComponents()) {
			if (c instanceof JLabel) {
				found.add((JLabel) c);
			} else if (c instanceof Container) {
				labels((Container) c, found);
			}
		}
		return found;
	}

	private static List<Container> containers(Container root, List<Container> found) {
		found.add(root);
		for (Component c : root.getComponents()) {
			if (c instanceof Container) {
				containers((Container) c, found);
			}
		}
		return found;
	}

	/** WCAG 2 contrast ratio, from 1 (same colour) to 21 (black on white). */
	static double contrast(Color a, Color b) {
		double la = luminance(a);
		double lb = luminance(b);
		return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
	}

	private static double luminance(Color c) {
		return 0.2126 * channel(c.getRed()) + 0.7152 * channel(c.getGreen()) + 0.0722 * channel(c.getBlue());
	}

	private static double channel(int value) {
		double s = value / 255.0;
		return s <= 0.03928 ? s / 12.92 : Math.pow((s + 0.055) / 1.055, 2.4);
	}
}
