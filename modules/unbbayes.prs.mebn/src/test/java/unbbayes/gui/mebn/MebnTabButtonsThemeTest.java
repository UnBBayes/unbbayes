package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.image.BufferedImage;
import java.io.File;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;
import javax.swing.AbstractButton;
import javax.swing.JToggleButton;
import javax.swing.JToolBar;
import javax.swing.LookAndFeel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/**
 * The five tab buttons above the MTheory tree filter take the theme's button colours (#2316). They used to
 * get a fixed white background from {@link MebnToolkit#getColorTabPanelButton()}, which stayed white in
 * the dark theme.
 */
public class MebnTabButtonsThemeTest {

	private static final int WIDTH = 1000;
	private static final int HEIGHT = 700;

	private LookAndFeel previous;

	@Before
	public void rememberTheme() {
		previous = UIManager.getLookAndFeel();
	}

	@After
	public void restoreTheme() throws Exception {
		UIManager.setLookAndFeel(previous);
	}

	/** By default no colour is forced on the buttons: null means the theme's colours. */
	@Test
	public void noFixedColourByDefault() {
		assertNull(MebnToolkit.getColorTabPanelButton());
	}

	/**
	 * In the dark theme the five buttons carry no white background, and painted (printAll, no window) they
	 * are dark. The picture of the editor goes to target/mebn-tab-buttons-dark.png.
	 */
	@Test
	public void tabButtonsAreDarkInTheDarkTheme() throws Exception {
		UIManager.setLookAndFeel(new FlatDarkLaf());
		assertTrue(MebnToolkit.isDarkTheme());
		MEBNEditionPane pane = newEditionPane();
		List<JToggleButton> buttons = tabButtons(pane);
		assertEquals(5, buttons.size());
		BufferedImage image = paint(pane, "target/mebn-tab-buttons-dark.png");
		for (JToggleButton button : buttons) {
			assertNotEquals(Color.WHITE, button.getBackground());
			assertTrue("button painted light in the dark theme", luminance(sample(image, pane, button)) < 0.5);
		}
	}

	/** In the light theme the buttons still look like light buttons. */
	@Test
	public void tabButtonsAreLightInTheLightTheme() throws Exception {
		UIManager.setLookAndFeel(new FlatLightLaf());
		MEBNEditionPane pane = newEditionPane();
		List<JToggleButton> buttons = tabButtons(pane);
		BufferedImage image = paint(pane, "target/mebn-tab-buttons-light.png");
		for (JToggleButton button : buttons) {
			assertTrue("button painted dark in the light theme", luminance(sample(image, pane, button)) > 0.5);
		}
	}

	/** A colour set on purpose with setColorTabPanelButton still wins. */
	@Test
	public void anExplicitColourStillWins() throws Exception {
		UIManager.setLookAndFeel(new FlatDarkLaf());
		// restore what was there, not null, so the other tests see the real default whatever the order
		Color before = MebnToolkit.getColorTabPanelButton();
		try {
			MebnToolkit.setColorTabPanelButton(Color.RED);
			for (JToggleButton button : tabButtons(newEditionPane())) {
				assertEquals(Color.RED, button.getBackground());
			}
		} finally {
			MebnToolkit.setColorTabPanelButton(before);
		}
	}

	/** A fresh MEBN editor, as the GUI opens it for a new MTheory, sized and laid out without a window. */
	private static MEBNEditionPane newEditionPane() {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("TabButtons");
		MEBNEditionPane pane = new MEBNNetworkWindow(mebn).getMebnEditionPane();
		pane.setSize(WIDTH, HEIGHT);
		layOut(pane);
		return pane;
	}

	/** The toggle buttons of the bar above the MTheory tree filter (the private field jtbTabSelection). */
	private static List<JToggleButton> tabButtons(MEBNEditionPane pane) throws Exception {
		Field field = MEBNEditionPane.class.getDeclaredField("jtbTabSelection");
		field.setAccessible(true);
		JToolBar bar = (JToolBar) field.get(pane);
		List<JToggleButton> buttons = new ArrayList<JToggleButton>();
		for (Component child : bar.getComponents()) {
			if (child instanceof JToggleButton) {
				buttons.add((JToggleButton) child);
			}
		}
		return buttons;
	}

	private static BufferedImage paint(MEBNEditionPane pane, String file) throws Exception {
		BufferedImage image = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		pane.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", new File(file));
		return image;
	}

	/** A pixel inside the button, near its left edge and away from the icon in its centre. */
	private static int sample(BufferedImage image, Container root, AbstractButton button) {
		assertTrue("button not laid out", button.getWidth() > 8 && button.getHeight() > 8);
		Point at = SwingUtilities.convertPoint(button, 4, button.getHeight() / 2, root);
		return image.getRGB(at.x, at.y);
	}

	private static double luminance(int rgb) {
		Color c = new Color(rgb);
		return (0.299 * c.getRed() + 0.587 * c.getGreen() + 0.114 * c.getBlue()) / 255;
	}

	private static void layOut(Container container) {
		container.doLayout();
		for (Component child : container.getComponents()) {
			if (child instanceof Container) {
				layOut((Container) child);
			}
		}
	}
}
