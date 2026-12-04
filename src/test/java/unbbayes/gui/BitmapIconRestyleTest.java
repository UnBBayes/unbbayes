package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JInternalFrame;

import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

import unbbayes.controller.IconController;

/**
 * The last bitmap icons replaced by SVGs (issue #50): the internal window's title icon,
 * plug-in node icons, and the chance-node glyph drawn as a pill.
 */
public class BitmapIconRestyleTest {

	/** The stub plug-in shipped in the source tree, relative to the project folder. */
	private static final File STUB_PLUGIN = new File("plugins/unbbayes.prs.extension.impl.ProbabilisticNodePluginStub");

	@Before
	public void lightTheme() {
		FlatLightLaf.setup();
	}

	@Test
	public void internalWindowsGetTheNetworkGlyph() {
		JInternalFrame frame = new JInternalFrame("net");
		MDIDesktopPane.useDefaultFrameIcon(frame);
		assertTrue(frame.getFrameIcon() instanceof FlatSVGIcon);
		assertTrue(((FlatSVGIcon) frame.getFrameIcon()).getName().endsWith("bn-network.svg"));
		// kept after a look and feel change, as it is not a UIResource
		frame.updateUI();
		assertTrue(frame.getFrameIcon() instanceof FlatSVGIcon);
	}

	@Test
	public void anIconTheWindowSetIsKept() {
		JInternalFrame frame = new JInternalFrame("net");
		Icon own = new ImageIcon(new java.awt.image.BufferedImage(16, 16, java.awt.image.BufferedImage.TYPE_INT_ARGB));
		frame.setFrameIcon(own);
		MDIDesktopPane.useDefaultFrameIcon(frame);
		assertSame(own, frame.getFrameIcon());
	}

	@Test
	public void desktopAddUsesTheGlyph() {
		MDIDesktopPane desktop = new MDIDesktopPane();
		JInternalFrame frame = new JInternalFrame("net");
		desktop.add(frame);
		assertTrue(frame.getFrameIcon() instanceof FlatSVGIcon);
	}

	@Test
	public void pluginIconsMayBeSvg() throws Exception {
		assertNull(SvgIcons.fromUrl(null));
		URL svg = SvgIcons.resourceUrl(SvgIcons.LUCIDE_DIR + "puzzle.svg");
		ImageIcon icon = SvgIcons.fromUrl(svg);
		assertTrue(icon instanceof FlatSVGIcon);
		assertEquals(SvgIcons.TOOLBAR_SIZE, icon.getIconWidth());
		assertTrue(SvgIconsTest.countOpaque(SvgIconsTest.paint(icon)) > 0);
		URL gif = getClass().getResource("/icons/change-node-type.gif");
		assertNotNull(gif);
		ImageIcon bitmap = SvgIcons.fromUrl(gif);
		assertFalse(bitmap instanceof FlatSVGIcon);
	}

	@Test
	public void stubPluginUsesAStrokeOnlySvg() throws Exception {
		File xml = new File(STUB_PLUGIN, "plugin.xml");
		assertTrue(xml.getAbsolutePath(), xml.isFile());
		String manifest = new String(Files.readAllBytes(xml.toPath()), StandardCharsets.UTF_8);
		assertTrue(manifest.contains("value=\"icon_stub.svg\""));
		File svg = new File(STUB_PLUGIN, "icons/icon_stub.svg");
		String text = new String(Files.readAllBytes(svg.toPath()), StandardCharsets.UTF_8);
		assertTrue(text.contains("stroke=\"currentColor\""));
		assertTrue(text.contains("fill=\"none\""));
		ImageIcon icon = SvgIcons.fromUrl(svg.toURI().toURL());
		assertTrue(SvgIconsTest.countOpaque(SvgIconsTest.paint(icon)) > 0);
	}

	@Test
	public void pluginNodeFallbackIconIsAnSvg() {
		assertTrue(IconController.getInstance().getChangeNodeTypeIcon() instanceof FlatSVGIcon);
	}

	@Test
	public void chanceNodeGlyphIsAPill() throws Exception {
		URL url = SvgIcons.resourceUrl(SvgIcons.UNBBAYES_DIR + "bn-node-probabilistic.svg");
		String text = new String(Files.readAllBytes(new File(url.toURI()).toPath()), StandardCharsets.UTF_8);
		assertFalse("the canvas draws pills, not ellipses", text.contains("<ellipse"));
		// a rounded rectangle whose corner radius is half its height
		assertTrue(text, text.contains("height=\"12\" rx=\"6\""));
	}
}
