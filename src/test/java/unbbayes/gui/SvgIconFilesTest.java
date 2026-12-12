package unbbayes.gui;

import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.swing.ImageIcon;
import javax.swing.LookAndFeel;
import javax.swing.UIManager;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.formdev.flatlaf.FlatLightLaf;

/**
 * Checks every SVG shipped in {@link SvgIcons#LUCIDE_DIR} and {@link SvgIcons#UNBBAYES_DIR}:
 * it loads, paints at 16 px, and follows the Lucide conventions the theming relies on
 * (24x24 view box, currentColor stroke, no fill). Also checks the Lucide licence ships.
 * <p>
 * The folders are listed from the build output directory, which is a plain directory
 * when Maven runs the tests.
 */
public class SvgIconFilesTest {

	private LookAndFeel previousLaf;

	@Before
	public void useLightTheme() throws Exception {
		previousLaf = UIManager.getLookAndFeel();
		UIManager.setLookAndFeel(new FlatLightLaf());
	}

	@After
	public void restoreLookAndFeel() throws Exception {
		if (previousLaf != null) {
			UIManager.setLookAndFeel(previousLaf);
		}
	}

	@Test
	public void lucideLicenceShipsWithTheIcons() {
		assertNotNull("Lucide's ISC LICENSE must sit next to the icons",
				SvgIcons.resourceUrl(SvgIcons.LUCIDE_DIR + "LICENSE"));
	}

	@Test
	public void lucideIconsLoadPaintAndUseCurrentColor() throws Exception {
		checkFolder(SvgIcons.LUCIDE_DIR);
	}

	@Test
	public void unbbayesIconsLoadPaintAndUseCurrentColor() throws Exception {
		checkFolder(SvgIcons.UNBBAYES_DIR);
	}

	private static void checkFolder(String dir) throws IOException, URISyntaxException {
		List<File> svgs = listSvgs(dir);
		for (File svg : svgs) {
			String name = svg.getName();
			String text = new String(Files.readAllBytes(svg.toPath()), StandardCharsets.UTF_8);
			assertTrue(name + ": view box must be 0 0 24 24", text.contains("viewBox=\"0 0 24 24\""));
			assertTrue(name + ": must stroke with currentColor", text.contains("stroke=\"currentColor\""));
			assertTrue(name + ": must not fill", text.contains("fill=\"none\""));
			assertTrue(name + ": no hard-coded colours, or dark mode breaks",
					!text.matches("(?s).*(fill|stroke)=\"#.*"));

			ImageIcon icon = SvgIcons.load(dir + name, SvgIcons.TOOLBAR_SIZE);
			assertNotNull(name, icon);
			assertTrue(name + ": painted nothing",
					SvgIconsTest.countOpaque(SvgIconsTest.paint(icon)) > 0);
		}
	}

	/** Lists the .svg files of a class-path folder; fails if the folder is empty. */
	static List<File> listSvgs(String dir) throws URISyntaxException {
		URL url = SvgIcons.resourceUrl(dir);
		assertNotNull("missing folder " + dir, url);
		File[] files = new File(url.toURI()).listFiles((d, n) -> n.endsWith(".svg"));
		List<File> result = new ArrayList<File>();
		if (files != null) {
			for (File f : files) {
				result.add(f);
			}
		}
		assertTrue("no icons in " + dir, !result.isEmpty());
		return result;
	}
}
