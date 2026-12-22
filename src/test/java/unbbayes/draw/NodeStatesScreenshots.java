package unbbayes.draw;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.File;

import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.Theme;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * One node in four states, for issue #1683's review: default, coloured, selected, and
 * coloured and selected, in the light and the dark theme, side by side in one picture per
 * theme. Painted with printAll (no screen capture), on a real editor canvas.
 * <p>
 * Run with the window-placement agent in {@code JAVA_TOOL_OPTIONS}. The argument is the
 * output folder, and an optional label for the file names ({@code before} or {@code after}).
 */
public final class NodeStatesScreenshots {

	private NodeStatesScreenshots() {
	}

	/** The colour the assistant was asked for in the alpha-2 test: "colour L red". */
	static final Color CHOSEN = Color.red;

	public static void main(String[] args) throws Exception {
		File out = new File(args.length > 0 ? args[0] : "target/node-states");
		String label = args.length > 1 ? args[1] : "after";
		out.mkdirs();
		try {
			shootBoth(out, label);
		} finally {
			// the AWT threads would keep the program alive after a failure
			System.exit(0);
		}
	}

	private static void shootBoth(File out, String label) throws Exception {
		for (Theme theme : new Theme[] { Theme.LIGHT, Theme.DARK }) {
			File file = new File(out, "node-states-" + label + "-" + (theme == Theme.DARK ? "dark" : "light") + ".png");
			SwingUtilities.invokeAndWait(() -> {
				try {
					shoot(theme, file);
				} catch (Exception e) {
					throw new RuntimeException(e);
				}
			});
		}
	}

	/** Paints the four states of one node into {@code file}, at twice the size. */
	private static void shoot(Theme theme, File file) throws Exception {
		theme.apply();
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File(NodeStatesScreenshots.class.getResource("/ChestClinic2.net").toURI()));
		NetworkWindow window = new NetworkWindow(net);
		Node node = net.getNode("Bronchitis");
		// the shapes are built when the canvas is updated, as the editor does on opening
		window.getGraphPane().update();
		UShape shape = window.getGraphPane().getNodeUShape(node);
		Color original = node.getColor();
		String[] titles = { "default", "coloured", "selected", "coloured + selected" };
		int pad = 24;
		int w = shape.getWidth();
		int h = shape.getHeight();
		int scale = 2;
		BufferedImage image = new BufferedImage((w + pad) * 4 * scale + pad * scale, (h + pad * 2) * scale,
				BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		g.scale(scale, scale);
		g.setColor(CanvasPalette.current().canvas());
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		for (int i = 0; i < 4; i++) {
			boolean coloured = i == 1 || i == 3;
			boolean selected = i >= 2;
			shape.setBackColor(coloured ? CHOSEN : original);
			shape.setState(selected ? UShape.STATE_SELECTED : UShape.STATE_NONE, null);
			Graphics2D cell = (Graphics2D) g.create(pad + i * (w + pad), pad, w, h);
			shape.printAll(cell);
			cell.dispose();
			g.setColor(CanvasPalette.current().text());
			g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 10));
			g.drawString(titles[i], pad + i * (w + pad), pad + h + 16);
		}
		g.dispose();
		ImageIO.write(image, "png", file);
		window.dispose();
	}
}
