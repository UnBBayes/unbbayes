import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import unbbayes.gui.UnBBayesFrame;

/**
 * Screenshot of the Help menu, which now opens the user guide on the docs site instead
 * of the old JavaHelp window (#449). Run it through {@code capture.sh}:
 * <pre>
 * tools/docs-screenshots/capture.sh HelpMenuShots examples/asia.net /path/to/out
 * </pre>
 * The network argument is unused. The shot is the top-left corner of the empty main
 * window with the Help menu open.
 * <p>
 * An open popup closes as soon as the window loses focus, which happens while the shot
 * is taken, so the menu is painted onto the window image here instead of being opened:
 * the menu title is drawn as selected and its popup is laid out and painted below it.
 */
public class HelpMenuShots {

	/** Size of the corner kept, in window points (before the 2x scale). */
	private static final int CROP_WIDTH = 520, CROP_HEIGHT = 200;

	/**
	 * @param args the output folder, then the (unused) network file
	 * @throws Exception if the window can't be started or shot
	 */
	public static void main(String[] args) throws Exception {
		File out = new File(args[0]);
		UnBBayesFrame frame = Shots.start();
		Shots.settle();
		Shots.onEdt(() -> {
			try {
				JRootPane root = frame.getRootPane();
				JMenuBar bar = frame.getJMenuBar();
				JMenu help = bar.getMenu(bar.getMenuCount() - 1);
				help.setSelected(true);

				double s = Shots.SCALE;
				BufferedImage image = new BufferedImage((int) (CROP_WIDTH * s),
						(int) (CROP_HEIGHT * s), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(s, s);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
						RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);

				// the popup, laid out at its preferred size, just below the menu title
				JPopupMenu popup = help.getPopupMenu();
				popup.setSize(popup.getPreferredSize());
				popup.doLayout();
				Point at = SwingUtilities.convertPoint(help, 0, help.getHeight(), root);
				Graphics2D pg = (Graphics2D) g.create(at.x, at.y, popup.getWidth(), popup.getHeight());
				popup.printAll(pg);
				pg.dispose();
				g.dispose();

				out.mkdirs();
				File file = new File(out, "help-menu.png");
				ImageIO.write(image, "png", file);
				System.out.println("wrote " + file);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		Shots.quit();
	}
}
