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
 * Screenshot of the Tools menu, where plug-ins of the "tool" category (Learning, TAN, BAN,
 * Incremental Learning, ...) add their items with the icons their plugin.xml names; used for
 * the before and after shots of the SVG plug-in icons (#1806). Run it through
 * {@code capture.sh} with the plug-ins unpacked into {@code UNBBAYES_HOME}'s plugins folder:
 * <pre>
 * UNBBAYES_HOME=/path/to/dist tools/docs-screenshots/capture.sh ToolsMenuShots examples/asia.net /path/to/out
 * </pre>
 * The network argument is unused. The shot is the top-left corner of the empty main
 * window with the Tools menu open (same technique as {@link HelpMenuShots}).
 * <p>
 * An open popup closes as soon as the window loses focus, which happens while the shot
 * is taken, so the menu is painted onto the window image here instead of being opened:
 * the menu title is drawn as selected and its popup is laid out and painted below it.
 */
public class ToolsMenuShots {

	/** Size of the corner kept, in window points (before the 2x scale). */
	private static final int CROP_WIDTH = 520, CROP_HEIGHT = 300;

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
				// the menu titled like the frame's own "toolsMenu" resource (English or Portuguese)
				String title = unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString("toolsMenu");
				JMenu tools = null;
				for (int i = 0; i < bar.getMenuCount(); i++) {
					if (bar.getMenu(i) != null && title.equals(bar.getMenu(i).getText())) {
						tools = bar.getMenu(i);
					}
				}
				if (tools == null) {
					throw new IllegalStateException("no menu titled " + title);
				}
				tools.setSelected(true);

				double s = Shots.SCALE;
				BufferedImage image = new BufferedImage((int) (CROP_WIDTH * s),
						(int) (CROP_HEIGHT * s), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(s, s);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
						RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);

				// the popup, laid out at its preferred size, just below the menu title
				JPopupMenu popup = tools.getPopupMenu();
				popup.setSize(popup.getPreferredSize());
				popup.doLayout();
				Point at = SwingUtilities.convertPoint(tools, 0, tools.getHeight(), root);
				Graphics2D pg = (Graphics2D) g.create(at.x, at.y, popup.getWidth(), popup.getHeight());
				popup.printAll(pg);
				pg.dispose();
				g.dispose();

				out.mkdirs();
				File file = new File(out, "tools-menu.png");
				ImageIO.write(image, "png", file);
				System.out.println("wrote " + file);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		Shots.quit();
	}
}
