package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.lang.reflect.Method;

import javax.swing.ImageIcon;
import javax.swing.JLabel;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatDarkLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.extras.FlatSVGIcon;

/**
 * Checks the {@link IconController} getters that the core toolbars use: each returns an
 * SVG icon (not the bitmap fallback), 16 px, that paints and changes colour between the
 * light and dark themes. Runs headless: icons are painted into off-screen images.
 */
public class IconControllerSvgTest {

	/** Getters switched to SVG icons (issue #8): main, edit and compiled-view toolbars. */
	static final String[] SVG_GETTERS = {
			// main toolbar
			"getNewBNIcon", "getOpenIcon", "getSaveIcon", "getMetalIcon", "getMotifIcon",
			"getHomeIcon", "getCascadeIcon", "getTileIcon", "getTileHorizontallyIcon",
			"getHelpIcon",
			// edit toolbar and the node-state toolbar under it
			"getPrintNetIcon", "getPrintPreviewNetIcon", "getSaveNetIcon", "getPrintTableIcon",
			"getPrintPreviewTableIcon", "getSaveTableIcon", "getArrowIcon", "getEllipsisIcon",
			"getDecisionNodeIcon", "getUtilityNodeIcon", "getEdgeIcon", "getEditDelete",
			"getCompileIcon", "getEvaluateIcon", "getGlobalOptionIcon", "getHierarchyIcon",
			"getEditFind", "getFiterNodeIcon", "getFillIcon", "getMoreIcon", "getLessIcon",
			// compiled-view toolbar (print, preview and filter are shared with the edit toolbar)
			"getColapseIcon", "getExpandIcon", "getPropagateIcon", "getEditIcon",
			"getInformationIcon", "getInitializeIcon", "getRemoveEvidenceIcon",
	};

	private LookAndFeel previousLaf;

	@Before
	public void rememberLookAndFeel() {
		previousLaf = UIManager.getLookAndFeel();
	}

	@After
	public void restoreLookAndFeel() throws Exception {
		if (previousLaf != null) {
			UIManager.setLookAndFeel(previousLaf);
		}
	}

	@Test
	public void toolbarGettersReturnSvgIconsAt16px() throws Exception {
		UIManager.setLookAndFeel(new FlatLightLaf());
		IconController controller = IconController.getInstance();
		for (String getter : SVG_GETTERS) {
			ImageIcon icon = call(controller, getter);
			assertNotNull(getter, icon);
			assertTrue(getter + " should return an SVG icon, not the bitmap fallback",
					icon instanceof FlatSVGIcon);
			assertTrue(getter + ": SVG not found", ((FlatSVGIcon) icon).hasFound());
			assertEquals(getter, 16, icon.getIconWidth());
			assertEquals(getter, 16, icon.getIconHeight());
			assertTrue(getter + " painted nothing", opaquePixels(paint(icon)) > 0);
		}
	}

	@Test
	public void toolbarIconsLookDifferentInLightAndDarkThemes() throws Exception {
		IconController controller = IconController.getInstance();
		for (String getter : SVG_GETTERS) {
			ImageIcon icon = call(controller, getter);
			UIManager.setLookAndFeel(new FlatLightLaf());
			BufferedImage light = paint(icon);
			UIManager.setLookAndFeel(new FlatDarkLaf());
			BufferedImage dark = paint(icon);
			assertFalse(getter + " looks the same in both themes", samePixels(light, dark));
		}
	}

	@Test
	public void gettersCacheTheirIcon() throws Exception {
		IconController controller = IconController.getInstance();
		for (String getter : SVG_GETTERS) {
			assertSame(getter, call(controller, getter), call(controller, getter));
		}
	}

	@Test
	public void fallsBackToBitmapThenToEmptyIcon() {
		IconController controller = IconController.getInstance();
		ImageIcon bitmap = controller.svgOrBitmap(null, "/icons/open.gif");
		assertFalse(bitmap instanceof FlatSVGIcon);
		assertTrue(bitmap.getIconWidth() > 0);
		assertSame(controller.getEmptyIcon(), controller.svgOrBitmap(null, "/icons/no-such.gif"));
	}

	private static ImageIcon call(IconController controller, String getter) throws Exception {
		Method m = IconController.class.getMethod(getter);
		return (ImageIcon) m.invoke(controller);
	}

	private static BufferedImage paint(ImageIcon icon) {
		BufferedImage image = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(),
				BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			// a fresh label picks up the current theme's foreground, as a toolbar button would
			icon.paintIcon(new JLabel(), g, 0, 0);
		} finally {
			g.dispose();
		}
		return image;
	}

	private static int opaquePixels(BufferedImage image) {
		int n = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				if ((image.getRGB(x, y) >>> 24) != 0) {
					n++;
				}
			}
		}
		return n;
	}

	private static boolean samePixels(BufferedImage a, BufferedImage b) {
		for (int y = 0; y < a.getHeight(); y++) {
			for (int x = 0; x < a.getWidth(); x++) {
				if (a.getRGB(x, y) != b.getRGB(x, y)) {
					return false;
				}
			}
		}
		return true;
	}
}
