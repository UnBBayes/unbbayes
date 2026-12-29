package unbbayes.gui.plugins;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;

import javax.imageio.ImageIO;

import org.junit.Test;

/** A screenshot's bytes become a picture, or null, and never an exception (#4071). */
public class ScreenshotReaderTest {

	private static byte[] write(String format) throws Exception {
		BufferedImage image = new BufferedImage(8, 5, BufferedImage.TYPE_INT_RGB);
		image.setRGB(3, 2, 0x336699);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		assertTrue(ImageIO.write(image, format, out));
		return out.toByteArray();
	}

	@Test
	public void aPngIsRead() throws Exception {
		BufferedImage read = ScreenshotReader.read(write("png"));
		assertEquals(8, read.getWidth());
		assertEquals(5, read.getHeight());
		assertEquals(0xFF336699, read.getRGB(3, 2));
	}

	/** Java could show a GIF, but the list has PNGs only. */
	@Test
	public void anotherFormatIsNotRead() throws Exception {
		assertNull(ScreenshotReader.read(write("gif")));
	}

	/** Cut at each place before the picture's own bytes, and with each byte of its head changed. */
	@Test
	public void aDamagedOneIsNoPictureAndNoException() throws Exception {
		byte[] png = write("png");
		for (int length = 0; length < 41; length++) {
			assertNull("cut at " + length, ScreenshotReader.read(Arrays.copyOf(png, length)));
		}
		for (int i = 0; i < 16; i++) {
			byte[] changed = png.clone();
			changed[i] ^= 0x55;
			ScreenshotReader.read(changed); // some can still be shown; none throws
		}
	}
}
