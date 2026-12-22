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
 * Another menu of the main window can be shot by naming its title's resource key in the
 * system property {@code shots.menu}, for example {@code samplingMenu} for the Sampling menu
 * (#1807), or {@code newMenu} for the File &gt; New submenu (#1808); pass it through
 * {@code JAVA_TOOL_OPTIONS}. The file is then {@code <key>.png}.
 * <p>
 * An open popup closes as soon as the window loses focus, which happens while the shot
 * is taken, so the menu is painted onto the window image here instead of being opened:
 * the menu title is drawn as selected and its popup is laid out and painted below it.
 */
public class ToolsMenuShots {

	/** Resource key of the title of the menu to shoot: {@code toolsMenu} unless {@code shots.menu} names another. */
	private static final String MENU_KEY = System.getProperty("shots.menu", "toolsMenu");

	/** Size of the corner kept, in window points (before the 2x scale). */
	private static final int CROP_WIDTH = 700, CROP_HEIGHT = 300;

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
				// the menu titled like the frame's own resource for it (English or Portuguese)
				String title = unbbayes.util.ResourceController.newInstance()
						.getBundle(unbbayes.gui.resources.GuiResources.class.getName()).getString(MENU_KEY);
				// a menu of the menu bar, or a submenu of one (File > New: #1808)
				JMenu tools = null, parent = null;
				for (int i = 0; i < bar.getMenuCount(); i++) {
					JMenu top = bar.getMenu(i);
					if (top == null) {
						continue;
					}
					if (title.equals(top.getText())) {
						tools = top;
					}
					for (int j = 0; j < top.getItemCount(); j++) {
						if (top.getItem(j) instanceof JMenu && title.equals(top.getItem(j).getText())) {
							tools = (JMenu) top.getItem(j);
							parent = top;
						}
					}
				}
				if (tools == null) {
					throw new IllegalStateException("no menu titled " + title);
				}
				(parent != null ? parent : tools).setSelected(true);
				tools.setArmed(parent != null);

				double s = Shots.SCALE;
				BufferedImage image = new BufferedImage((int) (CROP_WIDTH * s),
						(int) (CROP_HEIGHT * s), BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(s, s);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION,
						RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);

				if (parent == null) {
					// the popup, laid out at its preferred size, just below the menu title
					Point at = SwingUtilities.convertPoint(tools, 0, tools.getHeight(), root);
					paintPopup(g, tools.getPopupMenu(), at);
				} else {
					// the parent's popup below its title, then the submenu's popup to its right,
					// level with the submenu's item
					JPopupMenu parentPopup = tools.getParent() instanceof JPopupMenu
							? (JPopupMenu) tools.getParent() : parent.getPopupMenu();
					Point at = SwingUtilities.convertPoint(parent, 0, parent.getHeight(), root);
					paintPopup(g, parentPopup, at);
					paintPopup(g, tools.getPopupMenu(),
							new Point(at.x + parentPopup.getWidth(), at.y + tools.getY()));
				}
				g.dispose();

				out.mkdirs();
				File file = new File(out, "toolsMenu".equals(MENU_KEY) ? "tools-menu.png" : MENU_KEY + ".png");
				ImageIO.write(image, "png", file);
				System.out.println("wrote " + file);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
		Shots.quit();
	}

	/**
	 * Lays a popup out at its preferred size and paints it at a point of the window image. Also used by
	 * {@link MedgTutorial} for the MEBN node palette's plug-in node list (#2096).
	 *
	 * @param g graphics of the window image, in window points
	 * @param popup the popup
	 * @param at where its top-left corner goes, in window points
	 */
	static void paintPopup(Graphics2D g, JPopupMenu popup, Point at) {
		popup.setSize(popup.getPreferredSize());
		popup.doLayout();
		Graphics2D pg = (Graphics2D) g.create(at.x, at.y, popup.getWidth(), popup.getHeight());
		popup.printAll(pg);
		pg.dispose();
	}
}
