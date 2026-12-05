import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;

import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.UnBBayesFrame;
import unbbayes.prs.Node;

/**
 * Before/after screenshots for the release announcement (the home-site news post, rendered from
 * {@code tools/release/announce/templates/news-home.md}) and the What's new pages, issue #406.
 * <p>
 * It uses only API that already existed in the SVN import ({@code eeaad58b0}, 4.22.18) plus plain Swing,
 * so the same scenario runs on the old core (the "before" shots) and on the current one (the "after"
 * shots). See {@code capture-before.sh}.
 * <ol>
 * <li>{@code 02-edit.png}: {@code asia.net} opened, in edit mode;</li>
 * <li>{@code 03-table.png}: node D selected, its probability table shown;</li>
 * <li>{@code 04-evidence.png}: compiled, with X, D and A = yes entered in the evidence tree;</li>
 * <li>{@code 05-help-menu.png}: the top-left corner with the Help menu open;</li>
 * <li>{@code 06-edit-menu.png}: the top-left corner with the Edit menu open after a cut, so Undo is
 * enabled. Only builds that have an Edit menu write it.</li>
 * </ol>
 * Arguments: output folder, network file ({@code examples/bn/net/asia.net}).
 */
public final class NewsPostShots {

	/** Size of the menu crops, in window points (before the 2x scale). */
	private static final int MENU_WIDTH = 560, MENU_HEIGHT = 240;

	private NewsPostShots() {
	}

	/**
	 * @param args the output folder and the path of {@code asia.net}
	 * @throws Exception if a step fails
	 */
	public static void main(String[] args) throws Exception {
		try {
			shoot(args);
		} catch (Throwable e) {
			e.printStackTrace(); // the GUI threads would keep the JVM alive
			System.exit(1);
		}
	}

	private static void shoot(String[] args) throws Exception {
		File out = new File(args[0]);
		File net = new File(args[1]);
		UnBBayesFrame frame = Shots.start();
		shootMenu(frame, menu(frame, "Help", "Ajuda"), out, "05-help-menu.png");

		NetworkWindow window = Shots.open(frame, net);
		shoot(frame, out, "02-edit.png");

		// Edit menu (new since 4.22.18): cut node X (outside the crop) through the menu, then open it with Undo
		// enabled; Undo then brings X back for the next shots
		JMenu edit = menu(frame, "Edit", "Editar");
		if (edit != null) {
			Shots.onEdt(() -> {
				GraphPane pane = window.getGraphPane();
				pane.selectNode(window.getNet().getNode("X"));
				item(edit, "Cut", "Recortar").doClick();
			});
			Shots.settle();
			shootMenu(frame, edit, out, "06-edit-menu.png");
			Shots.onEdt(() -> item(edit, "Undo", "Desfazer").doClick());
			Shots.settle();
		}

		// Click node D: its table appears above the drawing
		Shots.onEdt(() -> {
			GraphPane pane = window.getGraphPane();
			Node d = window.getNet().getNode("D");
			pane.selectNode(d);
			pane.showCPT(d);
			frame.validate();
		});
		shoot(frame, out, "03-table.png");

		// Compile, then X, D and A = yes: tuberculosis explains away the X-ray
		Shots.onEdt(() -> window.getNetworkController().unselectAll());
		Shots.onEdt(() -> window.getNetWindowEdition().getBtnCompile().doClick());
		Shots.settle();
		for (String node : new String[] { "X", "D", "A" }) {
			Shots.onEdt(() -> window.getEvidenceTree().selectTreeItemByState(window.getNet().getNode(node), "yes"));
			Shots.settle();
			Shots.onEdt(() -> window.getNetWindowCompilation().getPropagate().doClick());
			Shots.settle();
		}
		shoot(frame, out, "04-evidence.png");
		Shots.quit();
	}

	/**
	 * Sets the window back to {@link Shots#WIDTH} x {@link Shots#HEIGHT}, then shoots it. The old build
	 * resizes its window after it starts, so the size is set again before each shot to keep the before and
	 * after images the same size.
	 */
	private static void shoot(UnBBayesFrame frame, File dir, String name) throws Exception {
		fixSize(frame);
		Shots.shoot(frame, dir, name);
	}

	private static void fixSize(UnBBayesFrame frame) throws Exception {
		Shots.onEdt(() -> {
			frame.setExtendedState(javax.swing.JFrame.NORMAL);
			frame.setBounds(40, 40, Shots.WIDTH, Shots.HEIGHT);
			frame.validate();
		});
		Shots.settle();
	}

	/** @return the menu of the main window whose text is one of {@code names}, or null */
	private static JMenu menu(UnBBayesFrame frame, String... names) {
		JMenuBar bar = frame.getJMenuBar();
		for (int i = 0; i < bar.getMenuCount(); i++) {
			JMenu m = bar.getMenu(i);
			for (String name : names) {
				if (m != null && name.equals(m.getText())) {
					return m;
				}
			}
		}
		return null;
	}

	/** @return the item of {@code menu} whose text starts with one of {@code names} */
	private static JMenuItem item(JMenu menu, String... names) {
		for (Component c : menu.getMenuComponents()) {
			if (c instanceof JMenuItem) {
				for (String name : names) {
					if (((JMenuItem) c).getText().startsWith(name)) {
						return (JMenuItem) c;
					}
				}
			}
		}
		throw new IllegalArgumentException("no item " + names[0] + " in " + menu.getText());
	}

	/**
	 * Paints the top-left corner of the window with {@code menu} drawn open. An open popup closes as soon
	 * as the window loses focus, so it is opened, painted onto the window image and closed again in one
	 * task on the event thread. (Opening it also makes the old macOS look-and-feel lay it out: it needs
	 * the menu on screen.)
	 */
	private static void shootMenu(UnBBayesFrame frame, JMenu menu, File dir, String name) throws Exception {
		if (menu == null) {
			return;
		}
		fixSize(frame);
		Shots.onEdt(() -> {
			try {
				JRootPane root = frame.getRootPane();
				menu.setSelected(true);
				double s = Shots.SCALE;
				BufferedImage image = new BufferedImage((int) (MENU_WIDTH * s), (int) (MENU_HEIGHT * s),
						BufferedImage.TYPE_INT_RGB);
				Graphics2D g = image.createGraphics();
				g.scale(s, s);
				g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
				root.printAll(g);
				JPopupMenu popup = menu.getPopupMenu();
				menu.setPopupMenuVisible(true);
				popup.setSize(popup.getPreferredSize());
				popup.doLayout();
				Point at = SwingUtilities.convertPoint(menu, 0, menu.getHeight(), root);
				Graphics2D pg = (Graphics2D) g.create(at.x, at.y, popup.getWidth(), popup.getHeight());
				popup.printAll(pg);
				pg.dispose();
				g.dispose();
				menu.setPopupMenuVisible(false);
				menu.setSelected(false);
				dir.mkdirs();
				File file = new File(dir, name);
				ImageIO.write(image, "png", file);
				System.out.println("wrote " + file);
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		});
	}
}
