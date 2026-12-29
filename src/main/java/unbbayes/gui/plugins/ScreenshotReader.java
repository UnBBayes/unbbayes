package unbbayes.gui.plugins;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Iterator;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import unbbayes.util.Debug;

/**
 * Makes a picture from the bytes of a screenshot (#4071). It is here and not in <code>unbbayes.util.extension.install</code>, because nothing
 * there needs a window (#54). That package compares the bytes with the published list first and says how large they may be.
 * <p>
 * <b>Not yet public API.</b>
 */
public final class ScreenshotReader {

	private ScreenshotReader() {
	}

	/**
	 * Can take long, so don't call it on the interface thread.
	 * @param png the whole file. Only a PNG is read, whatever other formats Java knows
	 * @return null if it is damaged
	 */
	public static BufferedImage read(byte[] png) {
		Iterator<ImageReader> readers = ImageIO.getImageReadersByFormatName("png");
		if (!readers.hasNext()) {
			return null;
		}
		ImageReader reader = readers.next();
		try (ImageInputStream in = ImageIO.createImageInputStream(new ByteArrayInputStream(png))) {
			reader.setInput(in, true, true);
			return reader.read(0);
		} catch (IOException | RuntimeException e) { // Java's reader answers some damaged files with others than IOException
			Debug.println(ScreenshotReader.class, "Can't show a picture", e);
			return null;
		} finally {
			reader.dispose();
		}
	}
}
