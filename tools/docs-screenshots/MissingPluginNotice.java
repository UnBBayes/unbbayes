import java.awt.Graphics2D;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.JDialog;

/**
 * Screenshot of the notice that names a plug-in whose prerequisite is not installed (#2377), for the MEBN tutorial's
 * install section. Set {@code UNBBAYES_HOME} to a download that has the MEBN Gibbs and Gibbs sampling plug-ins but not
 * Monte Carlo sampling, and run it through {@code capture.sh}:
 * <pre>
 * UNBBAYES_HOME=/path/to/unbbayes tools/docs-screenshots/capture.sh MissingPluginNotice examples/bn/net/asia.net \
 *   /path/to/out [en|pt]
 * </pre>
 * The network argument is unused. The dialog is the one UnBBayes opens by itself at start-up, painted with
 * {@code printAll}; the scenario fails if it does not open.
 */
public class MissingPluginNotice {

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if the notice does not open
	 */
	public static void main(String[] args) throws Exception {
		Shots.failFast();
		File out = new File(args[0]);
		Shots.start();
		for (int i = 0; i < 100; i++) {
			for (Window w : Window.getWindows()) {
				if (w instanceof JDialog && w.isShowing()) {
					Shots.settle();
					Shots.onEdt(() -> paint((JDialog) w, new File(out, "missing-plugin.png")));
					Shots.quit();
					return;
				}
			}
			Thread.sleep(100);
		}
		throw new IllegalStateException("no notice within 10 seconds");
	}

	private static void paint(JDialog dialog, File file) {
		try {
			java.awt.Container content = dialog.getContentPane();
			BufferedImage image = new BufferedImage((int) (content.getWidth() * Shots.SCALE),
					(int) (content.getHeight() * Shots.SCALE), BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image.createGraphics();
			g.scale(Shots.SCALE, Shots.SCALE);
			content.printAll(g);
			g.dispose();
			file.getParentFile().mkdirs();
			ImageIO.write(image, "png", file);
			System.out.println("wrote " + file);
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
