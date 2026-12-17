package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Collections;

import javax.imageio.ImageIO;

import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;

import unbbayes.prs.mebn.ssbn.SSBNWarning;

/**
 * The SSBN warning dialog's button bar follows the theme (#667). It used to be fixed to white, which left
 * the Close (Fechar) button's light text unreadable in the dark theme.
 */
public class WarningPanelThemeTest {

	private LookAndFeel previous;

	@Before
	public void useDarkTheme() throws Exception {
		previous = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatDarkLaf());
	}

	@After
	public void restoreTheme() throws Exception {
		UIManager.setLookAndFeel(previous);
	}

	/** In the dark theme the bar has the dark theme's tool-bar colour, not white. */
	@Test
	public void buttonBarTakesTheDarkThemeColour() {
		WarningPanel panel = new WarningPanel(null);
		Color background = panel.toolBar.getBackground();
		assertNotEquals(Color.white, background);
		assertEquals(UIManager.getColor("ToolBar.background"), background);
	}

	/**
	 * Paints the panel in the dark theme (printAll, no window) to target/warning-panel-dark.png, for the
	 * review: the bar under the text and its Close button should be dark with light text.
	 */
	@Test
	public void paintsInTheDarkTheme() throws Exception {
		WarningPanel panel = new WarningPanel(null);
		panel.setListWarningAndUpdateText(Collections.<SSBNWarning>emptyList());
		panel.setSize(600, 200);
		layOut(panel);
		BufferedImage image = new BufferedImage(600, 200, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		panel.printAll(g);
		g.dispose();
		File out = new File("target/warning-panel-dark.png");
		ImageIO.write(image, "png", out);
		// the bottom-left corner of the bar is the theme's tool-bar colour, not white
		assertNotEquals(Color.white.getRGB(), image.getRGB(2, 197));
	}

	/** Lays out a container and everything in it, as showing it in a window would. */
	private static void layOut(java.awt.Container container) {
		container.doLayout();
		for (java.awt.Component child : container.getComponents()) {
			if (child instanceof java.awt.Container) {
				layOut((java.awt.Container) child);
			}
		}
	}
}
