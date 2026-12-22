import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;

import unbbayes.gui.AboutPane;
import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot of Help &gt; About in the current theme, to see the Collaborators list's contrast (#1854). The dialog
 * is built and painted with {@code printAll} without being shown, so it takes no focus. Run it through
 * {@code capture.sh} (the network argument is unused); the theme comes from {@code -Dunbbayes.theme}.
 */
public class AboutShots {

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if the dialog can't be built or written
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		out.mkdirs();
		Shots.start();
		BufferedImage[] image = new BufferedImage[1];
		Shots.onEdt(() -> {
			AboutPane about = new AboutPane();
			about.setSize(about.getPreferredSize().width, Math.max(about.getPreferredSize().height, 300));
			about.getContentPane().setSize(about.getContentPane().getPreferredSize());
			about.validate();
			image[0] = new BufferedImage(about.getContentPane().getWidth(), about.getContentPane().getHeight(),
					BufferedImage.TYPE_INT_RGB);
			Graphics2D g = image[0].createGraphics();
			about.getContentPane().printAll(g);
			g.dispose();
		});
		ImageIO.write(image[0], "png", new File(out, "about.png"));
		System.out.println("wrote " + new File(out, "about.png"));
		Shots.quit();
	}
}
