package unbbayes.gui.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import javax.imageio.ImageIO;
import javax.swing.JToolBar;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;
import javax.swing.border.TitledBorder;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;

import unbbayes.gui.mebn.auxiliary.MebnToolkit;

/**
 * MEBN editor texts are readable in the dark theme (#573): no fixed white, blue or light tints.
 */
public class MebnDarkThemeTest {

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

	/** The MTheory Tree and Finding titles take the theme's colours, not blue. */
	@Test
	public void titledBordersFollowTheTheme() {
		assertTrue(MebnToolkit.isDarkTheme());
		TitledBorder border = MebnToolkit.getBorderForTabPanel("MTheory Tree");
		assertNotEquals(Color.BLUE, border.getTitleColor());
		assertEquals(MebnToolkit.themeColor("TitledBorder.titleColor", "Label.foreground"), border.getTitleColor());
		assertNotEquals(Color.BLUE, MebnToolkit.getBorderColor());
	}

	/** A colour set on purpose still wins. */
	@Test
	public void anExplicitBorderColourStillWins() {
		try {
			MebnToolkit.setBorderColor(Color.RED);
			assertEquals(Color.RED, MebnToolkit.getBorderForTabPanel("x").getTitleColor());
		} finally {
			MebnToolkit.setBorderColor(null);
		}
	}

	/** The Description pane has no white bar; painted (printAll, no window) its bar is dark. */
	@Test
	public void descriptionPaneHasNoWhite() throws Exception {
		DescriptionPane pane = new DescriptionPane(null);
		JToolBar bar = find(pane, JToolBar.class);
		assertNotEquals(Color.WHITE, bar.getBackground());
		pane.setSize(300, 140);
		layOut(pane);
		BufferedImage image = new BufferedImage(300, 140, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		pane.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", new File("target/description-dark.png"));
		assertNotEquals(Color.WHITE.getRGB(), image.getRGB(bar.getX() + 2, bar.getY() + bar.getHeight() / 2));
	}

	/**
	 * The findings counts, the argument type labels and the "Finding:" border no longer carry fixed colours
	 * (checked in the compiled classes, which need a full MEBN model to build).
	 */
	@Test
	public void noFixedColoursInFindingsAndQueryPanes() throws Exception {
		String findings = classText("finding/RandomVariableFindingEdtitionPane");
		assertFalse(findings.contains("color=blue"));
		assertFalse(findings.contains("BLUE"));
		assertFalse(classText("QueryArgumentsPane").contains("java/awt/Color"));
		assertFalse(classText("finding/FindingArgumentPane").contains("java/awt/Color"));
	}

	private static String classText(String name) throws Exception {
		try (InputStream in = MebnDarkThemeTest.class.getResourceAsStream("/unbbayes/gui/mebn/" + name + ".class")) {
			return new String(in.readAllBytes(), StandardCharsets.ISO_8859_1);
		}
	}

	private static <T> T find(Container container, Class<T> type) {
		for (Component child : container.getComponents()) {
			if (type.isInstance(child)) {
				return type.cast(child);
			}
			if (child instanceof Container) {
				T found = find((Container) child, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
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
