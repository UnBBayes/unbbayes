package unbbayes.gui;

import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.net.URL;

import javax.swing.JEditorPane;
import javax.swing.UIManager;
import javax.swing.text.AbstractDocument;
import javax.swing.text.Document;
import javax.swing.text.html.HTMLEditorKit;

import org.junit.AfterClass;
import org.junit.Test;
import org.junit.runner.RunWith;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;

/**
 * Help &gt; About's Collaborators list was dark blue text on dark grey in the dark theme (#1854), because the page
 * hard-coded a colour. This paints the page the way the dialog builds it, in each look and feel, and checks the
 * text against the pane's background with the WCAG 2.x contrast ratio: at least 4.5:1 (level AA).
 */
@RunWith(EdtTestSupport.OnEdt.class)
public class AboutPaneThemeTest {

	/** WCAG AA for normal text. */
	private static final double MINIMUM_CONTRAST = 4.5;

	@AfterClass
	public static void restoreLightLaf() {
		FlatLightLaf.setup();
	}

	/** WCAG relative luminance of an sRGB colour. */
	static double luminance(Color c) {
		double[] v = { c.getRed() / 255.0, c.getGreen() / 255.0, c.getBlue() / 255.0 };
		for (int i = 0; i < 3; i++) {
			v[i] = v[i] <= 0.03928 ? v[i] / 12.92 : Math.pow((v[i] + 0.055) / 1.055, 2.4);
		}
		return 0.2126 * v[0] + 0.7152 * v[1] + 0.0722 * v[2];
	}

	/** WCAG contrast ratio between two colours, from 1 to 21. */
	static double contrast(Color a, Color b) {
		double la = luminance(a), lb = luminance(b);
		return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
	}

	/**
	 * Paints the page in a pane set up as the dialog does and returns the contrast between the background and the
	 * pixel that differs most from it (the middle of a stroke of text, whatever the anti-aliasing).
	 */
	private double paintedContrast(String page) throws Exception {
		JEditorPane pane = new JEditorPane();
		pane.setEditable(false);
		// a synchronous load (priority -1), so the page is there when it is painted
		pane.setEditorKit(new HTMLEditorKit() {
			private static final long serialVersionUID = 1L;

			@Override
			public Document createDefaultDocument() {
				Document doc = super.createDefaultDocument();
				((AbstractDocument) doc).setAsynchronousLoadPriority(-1);
				return doc;
			}
		});
		AboutPane.applyThemeColours(pane);
		URL url = AboutPane.class.getResource(page);
		pane.setPage(url);
		pane.setBackground(UIManager.getColor("Panel.background"));
		pane.setSize(380, 600);
		pane.doLayout();
		BufferedImage img = new BufferedImage(380, 600, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = img.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		pane.paint(g);
		g.dispose();
		Color background = pane.getBackground();
		Color farthest = background;
		for (int y = 0; y < img.getHeight(); y++) {
			for (int x = 0; x < img.getWidth(); x++) {
				Color c = new Color(img.getRGB(x, y));
				if (contrast(c, background) > contrast(farthest, background)) {
					farthest = c;
				}
			}
		}
		return contrast(farthest, background);
	}

	private void check(String page) throws Exception {
		double ratio = paintedContrast(page);
		assertTrue(page + " has contrast " + ratio + ":1, below " + MINIMUM_CONTRAST + ":1", ratio >= MINIMUM_CONTRAST);
	}

	@Test
	public void collaboratorsListIsReadableInTheLightTheme() throws Exception {
		FlatLightLaf.setup();
		check("/html/Colaborators.html");
	}

	@Test
	public void collaboratorsListIsReadableInTheDarkTheme() throws Exception {
		FlatDarkLaf.setup();
		check("/html/Colaborators.html");
	}

	@Test
	public void licenceTextIsReadableInTheDarkTheme() throws Exception {
		FlatDarkLaf.setup();
		check("/html/GNULicencePreview.html");
	}

	@Test
	public void theOldHardCodedBlueFailsTheCheck() {
		// the colour the page had: dark blue on the dark theme's grey, so the check is able to catch the bug
		assertTrue(contrast(new Color(0x2a00ff), new Color(0x3c3f41)) < MINIMUM_CONTRAST);
	}
}
