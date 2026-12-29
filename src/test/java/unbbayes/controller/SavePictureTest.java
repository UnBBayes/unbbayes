package unbbayes.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.prs.bn.ProbabilisticNetwork;

/** Saving a network or a table as a picture (#4577). */
public class SavePictureTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The error messages that the user would see, by their keys. */
	private final List<String> errors = new ArrayList<String>();

	private final NetworkController controller = new NetworkController(new ProbabilisticNetwork("net"), null) {
		@Override
		void showPictureError(String key) {
			errors.add(key);
		}
	};

	/** Red at the left, blue in the middle, and nothing at the right. */
	private final Component drawing = new Component() {
		private static final long serialVersionUID = 1L;

		@Override
		public void paint(Graphics g) {
			g.setColor(Color.RED);
			g.fillRect(0, 0, 32, 32);
			g.setColor(Color.BLUE);
			g.fillRect(32, 0, 32, 32);
		}
	};

	private boolean save(File file) {
		return controller.saveComponentAsImage(drawing, 96, 32, file);
	}

	private static void assertColour(String what, Color expected, int rgb) {
		Color colour = new Color(rgb);
		assertEquals(what + " red", expected.getRed(), colour.getRed(), 8); // JPG keeps colours only nearly
		assertEquals(what + " green", expected.getGreen(), colour.getGreen(), 8);
		assertEquals(what + " blue", expected.getBlue(), colour.getBlue(), 8);
	}

	@Test
	public void everyFormatOpensAgain() throws Exception {
		for (String ending : new String[] {"png", "jpg", "gif", "bmp", "PNG", "JPG", "GIF", "BMP"}) {
			File file = new File(folder.newFolder(), "picture." + ending);
			assertTrue(ending, save(file));
			assertTrue(ending + " is there", file.length() > 0);
			BufferedImage read = ImageIO.read(file);
			assertNotNull(ending + " opens", read);
			assertEquals(ending, 96, read.getWidth());
			assertEquals(ending, 32, read.getHeight());
			assertColour(ending, Color.RED, read.getRGB(16, 16));
			assertColour(ending, Color.BLUE, read.getRGB(48, 16));
			if (!read.getColorModel().hasAlpha()) {
				assertColour(ending + ", where nothing is painted,", Color.WHITE, read.getRGB(80, 16));
			}
		}
		assertEquals(Collections.emptyList(), errors);
	}

	@Test
	public void aNameWithoutAnEndingBecomesAPng() throws Exception {
		File in = folder.newFolder("in.folder");
		assertTrue(save(new File(in, "asia")));
		assertArrayEquals(new String[] {"asia.png"}, in.list());
		assertNotNull(ImageIO.read(new File(in, "asia.png")));
	}

	/** The folder isn't there, so nothing can be written. */
	@Test
	public void theUserHearsThatNothingWasSaved() {
		for (String ending : new String[] {"png", "jpg", "gif", "bmp"}) {
			errors.clear();
			assertFalse(ending, save(new File(folder.getRoot(), "missing/picture." + ending)));
			assertEquals(ending, Arrays.asList("saveImageError"), errors);
		}
		errors.clear();
		assertFalse(save(new File(folder.getRoot(), "picture.txt")));
		assertEquals(Arrays.asList("wrongImageFormat"), errors);
		assertEquals("nothing is there", 0, folder.getRoot().list().length);
	}
}
