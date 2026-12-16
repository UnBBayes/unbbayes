package unbbayes.gui;

import static org.junit.Assume.assumeFalse;
import static org.junit.Assume.assumeNotNull;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.function.Supplier;

import javax.imageio.ImageIO;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.gallery.GalleryCatalogue;
import unbbayes.gallery.GalleryFetcher;

/**
 * Writes the pictures the gallery docs use (issue #1801). It does nothing unless {@code -Dgallery.docs.shots=<folder>} is set, and
 * the language follows {@code -Duser.language}. Each picture is painted into an image with {@code printAll}, never captured
 * from the screen.
 */
public class GalleryDocsScreenshotsTest {

	private static void shoot(JDialog d, int w, int h, File out) throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			try {
				d.addNotify();
				d.setSize(w, h);
				d.validate();
				BufferedImage img = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = img.createGraphics();
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, w, h);
				g.dispose();
				d.getContentPane().printAll(img.getGraphics());
				ImageIO.write(img, "png", out);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
	}

	@Test
	public void writePictures() throws Exception {
		String dir = System.getProperty("gallery.docs.shots");
		assumeNotNull(dir);
		assumeFalse(GraphicsEnvironment.isHeadless());
		String lang = System.getProperty("user.language", "en");
		File folder = new File(dir);
		folder.mkdirs();
		Supplier<GalleryCatalogue> cat = () -> {
			try {
				return GalleryCatalogue.load();
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		};
		GalleryOpenDialog open = new GalleryOpenDialog(null, cat.get(), new GalleryFetcher(), f -> { });
		shoot(open, 720, 520, new File(folder, "open-from-gallery-" + lang + ".png"));
		open.dispose();
		GalleryGetAllDialog all = new GalleryGetAllDialog(null, cat.get(), new GalleryFetcher(), new File("~/.unbbayes/examples/gallery"));
		shoot(all, 640, 480, new File(folder, "get-all-" + lang + ".png"));
		all.dispose();
	}
}
