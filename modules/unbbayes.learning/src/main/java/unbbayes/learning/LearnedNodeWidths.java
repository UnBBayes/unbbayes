package unbbayes.learning;

import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;

/**
 * Widens the nodes of the learned network so the core's Edit the Learned Network dialog
 * ({@code unbbayes.gui.LearningPNEditionDialog}) draws their names whole (#1857). Every node had the default width
 * (80 pixels), which leaves about 40 pixels for the name, so contact-lenses3.txt's {@code astigmatism},
 * {@code spectacle} and {@code contact} read "ast&hellip;", "sp&hellip;" and "co&hellip;".
 * <p>
 * The dialog builds each node's shape at the node's own size, so the Learning module sets the size before it opens
 * the dialog, with the core's own rule for "Resize to fit text" ({@link NodeStyle#widthToFitLabel}), and puts the
 * sizes back after, so the network window that opens next lays the nodes out as before. A node is never narrower
 * than it was, and never wider than {@link #MAX_WIDTH}: the dialog places the nodes of a row 240 pixels apart, so a
 * wider node would cover its neighbour; a name longer than that still ends with an ellipsis.
 */
final class LearnedNodeWidths {

	/**
	 * The widest a node is made, in pixels: the dialog ({@code LearningPNEditionPane#update}) puts the nodes 120
	 * pixels apart on two alternating rows, so two nodes of one row are 240 apart; 10 pixels are left between them.
	 */
	static final int MAX_WIDTH = 230;

	private LearnedNodeWidths() {
	}

	/**
	 * Widens every node whose name does not fit, measured in the font the dialog draws names in
	 * ({@link NodeStyle#labelFont()}).
	 *
	 * @param nodes the nodes of the learned network
	 * @return the width and height each node had, to give back to {@link #restore}
	 */
	static Map<Node, double[]> fit(List<Node> nodes) {
		Map<Node, double[]> before = new LinkedHashMap<Node, double[]>();
		BufferedImage image = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
		Graphics2D g = image.createGraphics();
		try {
			FontMetrics metrics = g.getFontMetrics(NodeStyle.labelFont());
			for (Node node : nodes) {
				before.put(node, new double[] { node.getSize().x, node.getSize().y });
				int width = widthFor(metrics.stringWidth(label(node)), node.getWidth());
				node.setSize(width, node.getSize().y);
			}
		} finally {
			g.dispose();
		}
		return before;
	}

	/**
	 * @param textWidth the width of the name, in pixels
	 * @param current   the node's width now
	 * @return the width that draws the name whole, as the core's "Resize to fit text" computes it, but not less
	 *         than {@code current} nor more than {@link #MAX_WIDTH} (unless {@code current} already is)
	 */
	static int widthFor(int textWidth, int current) {
		int fitted = Math.min(NodeStyle.widthToFitLabel(textWidth), MAX_WIDTH);
		return Math.max(current, fitted);
	}

	/**
	 * Puts back the sizes {@link #fit} found.
	 *
	 * @param before what {@link #fit} returned
	 */
	static void restore(Map<Node, double[]> before) {
		for (Map.Entry<Node, double[]> entry : before.entrySet()) {
			entry.getKey().setSize(entry.getValue()[0], entry.getValue()[1]);
		}
	}

	/** @return the text the dialog draws for {@code node}: its label, or its name when it has none */
	static String label(Node node) {
		String label = node.getLabel();
		return label == null || label.isEmpty() ? node.getName() : label;
	}
}
