package unbbayes.draw;

import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import org.json.JSONObject;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.NetworkSession;
import unbbayes.gui.GraphPane;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.Theme;

/**
 * Pictures of {@code layout_network} for the review of issue #1729: a garden network as a model
 * left it after placing nodes one at a time (uneven, an arc going up, two nodes nearly on top of
 * each other), then after one {@code layout_network}. Then, for issue #2046, the same network
 * compiled, in the light and the dark theme: the belief cards must sit apart as laid out.
 * Painted with printAll on a real editor canvas, never by screen capture.
 * <p>
 * Run with the window-placement agent in {@code JAVA_TOOL_OPTIONS}; arguments: the output
 * folder (default {@code target/layout}).
 */
public final class LayoutScreenshots {

	private LayoutScreenshots() {
	}

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/layout");
		out.mkdirs();
		try {
			SwingUtilities.invokeAndWait(() -> {
				try {
					shoot(out);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
		} finally {
			// the AWT threads would keep the program alive after a failure
			System.exit(0);
		}
	}

	private static void shoot(File out) throws Exception {
		Theme.LIGHT.apply();
		NetworkSession session = garden();
		NetworkWindow window = new NetworkWindow(session.getNetwork());
		paint(window, new File(out, "layout-before.png"));
		run(ActionRegistry.standard(), session, "layout_network", "{}");
		paint(window, new File(out, "layout-after.png"));
		window.dispose();
		compiled(Theme.LIGHT, new File(out, "layout-compiled-light.png"));
		compiled(Theme.DARK, new File(out, "layout-compiled-dark.png"));
		Theme.LIGHT.apply();
	}

	/** The garden network laid out, compiled, and painted in the given theme. */
	private static void compiled(Theme theme, File file) throws Exception {
		theme.apply();
		NetworkSession session = garden();
		run(ActionRegistry.standard(), session, "layout_network", "{}");
		NetworkWindow window = new NetworkWindow(session.getNetwork());
		if (!window.getController().compileNetwork()) {
			throw new IllegalStateException("Could not compile the garden network");
		}
		window.changeToPNCompilationPane();
		paint(window, file);
		window.dispose();
	}

	/** The garden network, nodes where a small model put them one move at a time. */
	private static NetworkSession garden() {
		ActionRegistry actions = ActionRegistry.standard();
		NetworkSession session = new NetworkSession();
		run(actions, session, "new_network", "{'name': 'Garden'}");
		// where a small model put them, one move at a time, in the alpha 2 test's spirit
		String[][] nodes = { { "Season", "420", "380" }, { "Rain", "120", "90" }, { "Sprinkler", "160", "130" },
				{ "Wet", "560", "120" }, { "Slippery", "300", "260" } };
		for (String[] node : nodes) {
			run(actions, session, "add_node", "{'name': '" + node[0] + "', 'states': ['yes', 'no'], 'x': " + node[1]
					+ ", 'y': " + node[2] + "}");
		}
		String[][] arcs = { { "Season", "Rain" }, { "Season", "Sprinkler" }, { "Rain", "Wet" },
				{ "Sprinkler", "Wet" }, { "Season", "Wet" }, { "Wet", "Slippery" } };
		for (String[] arc : arcs) {
			run(actions, session, "add_edge", "{'from': '" + arc[0] + "', 'to': '" + arc[1] + "'}");
		}
		return session;
	}

	/** Paints the canvas, at twice the size, into {@code file}. */
	private static void paint(NetworkWindow window, File file) throws Exception {
		GraphPane pane = window.getGraphPane();
		pane.update();
		// room for the compiled garden: rows of two 250-pixel cards, four rows of cards
		int w = 760;
		int h = 680;
		pane.setSize(w, h);
		pane.doLayout();
		int scale = 2;
		BufferedImage image = new BufferedImage(w * scale, h * scale, BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.scale(scale, scale);
		pane.printAll(g);
		g.dispose();
		ImageIO.write(image, "png", file);
	}

	private static void run(ActionRegistry actions, NetworkSession session, String name, String args) {
		ActionResult result = actions.run(session, name, new JSONObject(args.replace('\'', '"')));
		if (!result.isOk()) {
			throw new IllegalStateException(name + " failed: " + result);
		}
	}
}
