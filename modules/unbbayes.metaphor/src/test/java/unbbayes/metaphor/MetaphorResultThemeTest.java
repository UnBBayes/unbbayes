package unbbayes.metaphor;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.junit.AfterClass;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * The report's two text areas stay readable in the light and the dark theme (#540).
 * <p>
 * {@link MetaphorResult} used to give them a fixed light-yellow background while keeping the
 * theme's text colour, which is light grey in the dark theme: light text on light yellow. The
 * test reads the colours Swing would paint with and checks the WCAG contrast ratio between them.
 * Each check runs on the event dispatch thread, as Swing components must be built there.
 */
public class MetaphorResultThemeTest {

	/** WCAG AA for normal text. */
	private static final double MIN_CONTRAST = 4.5;

	@AfterClass
	public static void restoreLightLaf() throws Exception {
		onEdt(() -> FlatLightLaf.setup());
	}

	@Test
	public void reportTextIsReadableInTheLightTheme() throws Exception {
		onEdt(() -> {
			FlatLightLaf.setup();
			assertReadable(new MetaphorResult(), "light");
		});
	}

	@Test
	public void reportTextIsReadableInTheDarkTheme() throws Exception {
		onEdt(() -> {
			FlatDarkLaf.setup();
			assertReadable(new MetaphorResult(), "dark");
		});
	}

	/** A window opened in the light theme stays readable after the user switches to dark. */
	@Test
	public void reportTextFollowsAThemeSwitch() throws Exception {
		onEdt(() -> {
			FlatLightLaf.setup();
			MetaphorResult result = new MetaphorResult();
			FlatDarkLaf.setup();
			SwingUtilities.updateComponentTreeUI(result);
			assertReadable(result, "light, then dark");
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

	private static void assertReadable(MetaphorResult result, String theme) {
		List<JTextArea> areas = textAreas(result, new ArrayList<JTextArea>());
		assertEquals("the description and the report", 2, areas.size());
		for (JTextArea area : areas) {
			double ratio = contrast(area.getForeground(), area.getBackground());
			assertTrue(theme + ": text " + area.getForeground() + " on " + area.getBackground()
					+ " has contrast " + ratio, ratio >= MIN_CONTRAST);
		}
	}

	private static List<JTextArea> textAreas(Container root, List<JTextArea> found) {
		for (Component c : root.getComponents()) {
			if (c instanceof JTextArea) {
				found.add((JTextArea) c);
			} else if (c instanceof Container) {
				textAreas((Container) c, found);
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
