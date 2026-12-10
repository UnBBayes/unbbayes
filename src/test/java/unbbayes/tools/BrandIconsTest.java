package unbbayes.tools;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.imageio.ImageIO;

import org.junit.Test;

import unbbayes.controller.IconController;

/**
 * Checks the desktop app's icons are the UnBBayes brand mark (issue #1271): every committed file
 * has its size, the mark's colours where the SVG puts them, and a valid ICO or ICNS header; and the
 * window gets every size. Without the new files (the old "UnB Bayes" pie), the colour and size checks
 * fail.
 */
public class BrandIconsTest {

	/** The mark's colours (unbbayes-mark.svg, the site's favicon.svg). */
	private static final int VERDE = 0x009C3B, AZUL = 0x002776, AMARELO = 0xFEDF00;

	private static BufferedImage resource(String path) throws IOException {
		try (InputStream in = BrandIconsTest.class.getResourceAsStream(path)) {
			assertNotNull(path + " is missing", in);
			return ImageIO.read(in);
		}
	}

	/** True if the pixel's colour is within {@code tolerance} of {@code rgb} in each channel and opaque. */
	private static boolean near(BufferedImage image, int x, int y, int rgb, int tolerance) {
		int argb = image.getRGB(x, y);
		if ((argb >>> 24) < 250) {
			return false;
		}
		for (int shift = 0; shift <= 16; shift += 8) {
			if (Math.abs(((argb >> shift) & 0xFF) - ((rgb >> shift) & 0xFF)) > tolerance) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Asserts the image is the mark: square, transparent corner, green top, blue bottom, yellow node.
	 * Positions are fractions of the 64-unit SVG view box, so they hold at any size from 32 px up.
	 */
	private static void assertMark(String what, BufferedImage image, int size) {
		assertEquals(what + " width", size, image.getWidth());
		assertEquals(what + " height", size, image.getHeight());
		assertTrue(what + ": corner should be transparent", (image.getRGB(0, 0) >>> 24) < 10);
		double s = size / 64.0;
		assertTrue(what + ": top should be green", near(image, (int) (20 * s), (int) (8 * s), VERDE, 30));
		assertTrue(what + ": bottom should be blue", near(image, (int) (20 * s), (int) (50 * s), AZUL, 30));
		assertTrue(what + ": centre node should be yellow", near(image, (int) (32 * s), (int) (30 * s), AMARELO, 40));
	}

	@Test
	public void everySizeOfTheMarkIsInTheJar() throws IOException {
		for (int size : BrandIcons.SIZES) {
			BufferedImage image = resource("/icons/brand/unbbayes-" + size + ".png");
			if (size >= 32) { // at 16 px the node is a few antialiased pixels; size is enough
				assertMark(size + " px", image, size);
			} else {
				assertEquals(size, image.getWidth());
			}
		}
		assertNotNull("the SVG source is in the jar", BrandIconsTest.class.getResource(BrandIcons.MARK));
	}

	@Test
	public void theOldFileNamesShowTheNewMark() throws IOException {
		assertMark("icons/unbbayes.png", resource("/icons/unbbayes.png"), 1024);
		assertMark("img/logo.png", resource("/img/logo.png"), 1024);
		assertMark("img/logo_512.png", resource("/img/logo_512.png"), 512);
		assertMark("img/logo_small.png (About)", resource("/img/logo_small.png"), 160);
	}

	@Test
	public void theWindowsIconHasEachSizeAsAPngEntry() throws IOException {
		byte[] ico = Files.readAllBytes(new File("src/main/resources/img/logo_windows.ico").toPath());
		ByteBuffer b = ByteBuffer.wrap(ico).order(ByteOrder.LITTLE_ENDIAN);
		assertEquals("reserved", 0, b.getShort());
		assertEquals("type 1 = icon", 1, b.getShort());
		int count = b.getShort();
		assertEquals(BrandIcons.ICO_SIZES.length, count);
		for (int i = 0; i < count; i++) {
			int entry = 6 + 16 * i;
			int width = ico[entry] & 0xFF;
			int size = b.getInt(entry + 8), offset = b.getInt(entry + 12);
			int expected = BrandIcons.ICO_SIZES[i];
			assertEquals(expected == 256 ? 0 : expected, width);
			BufferedImage png = ImageIO.read(new ByteArrayInputStream(Arrays.copyOfRange(ico, offset, offset + size)));
			assertNotNull("entry " + i + " is a PNG", png);
			assertEquals(expected, png.getWidth());
		}
	}

	@Test
	public void theMacIconIsAnIcnsWithTheLargestSizes() throws IOException {
		byte[] icns = Files.readAllBytes(new File("src/main/resources/img/logo_mac.icns").toPath());
		assertEquals("icns", new String(icns, 0, 4, StandardCharsets.US_ASCII));
		assertEquals("the length in the header", icns.length, ByteBuffer.wrap(icns, 4, 4).getInt());
		String body = new String(icns, StandardCharsets.ISO_8859_1);
		// ic10 is 512@2x (1024 px), ic09 is 512 px, ic07 is 128 px: what the Dock and Finder use
		for (String type : new String[] { "ic10", "ic09", "ic07" }) {
			assertTrue("icns has " + type, body.contains(type));
		}
	}

	@Test
	public void writeIcoRoundTripsAndRefusesTooBigImages() throws IOException {
		List<BufferedImage> images = new ArrayList<BufferedImage>();
		images.add(BrandIcons.render(16));
		images.add(BrandIcons.render(256));
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		BrandIcons.writeIco(images, out);
		byte[] ico = out.toByteArray();
		assertArrayEquals(new byte[] { 0, 0, 1, 0, 2, 0 }, Arrays.copyOf(ico, 6));
		assertEquals("256 is written as 0", 0, ico[6 + 16]);
		try {
			BrandIcons.writeIco(Arrays.asList(new BufferedImage(512, 512, BufferedImage.TYPE_INT_ARGB)), out);
			throw new AssertionError("a 512 px entry must be refused");
		} catch (IllegalArgumentException expected) {
			// ICO sizes stop at 256
		}
	}

	@Test
	public void renderDrawsTheMarkFromTheSvg() {
		assertMark("render(128)", BrandIcons.render(128), 128);
	}

	@Test
	public void theWindowGetsEverySizeSmallestFirst() {
		List<Image> images = IconController.getInstance().getUnBBayesIconImages();
		assertEquals(IconController.UNBBAYES_ICON_SIZES.length, images.size());
		for (int i = 0; i < images.size(); i++) {
			assertEquals(IconController.UNBBAYES_ICON_SIZES[i], images.get(i).getWidth(null));
		}
	}
}
