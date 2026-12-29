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
				// the image is the size of the content, so that no empty band is left under the buttons
				java.awt.Dimension content = d.getContentPane().getSize();
				BufferedImage img = new BufferedImage(content.width, content.height, BufferedImage.TYPE_INT_RGB);
				Graphics2D g = img.createGraphics();
				g.setColor(Color.WHITE);
				g.fillRect(0, 0, content.width, content.height);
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
		// -Dgallery.docs.theme=dark paints with FlatLaf dark, else FlatLaf light (the look the app has)
		boolean dark = "dark".equals(System.getProperty("gallery.docs.theme"));
		SwingUtilities.invokeAndWait(() -> {
			if (dark) {
				com.formdev.flatlaf.FlatDarkLaf.setup();
			} else {
				com.formdev.flatlaf.FlatLightLaf.setup();
			}
		});
		String suffix = lang + (dark ? "-dark" : "");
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
		SwingUtilities.invokeAndWait(() -> open.searchFor("brown trout"));
		SwingUtilities.invokeAndWait(() -> open.searchFor("")); // the whole list again, with Brown trout selected
		shoot(open, 720, 520, new File(folder, "open-from-gallery-" + suffix + ".png"));
		// not in the docs: what a search shows that finds nothing
		SwingUtilities.invokeAndWait(() -> open.searchFor("xyz"));
		shoot(open, 720, 520, new File(folder, "no-model-" + suffix + ".png"));
		open.dispose();
		GalleryGetAllDialog all = new GalleryGetAllDialog(null, cat.get(), new GalleryFetcher(), new File("~/.unbbayes/examples/gallery"));
		shoot(all, 640, 480, new File(folder, "get-all-" + suffix + ".png"));
		all.dispose();
	}
}
