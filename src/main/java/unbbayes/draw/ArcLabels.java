package unbbayes.draw;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import unbbayes.prs.Edge;

/**
 * The text on the arcs of a canvas (#3133), see {@link UCanvas#setArcLabels(Function)}: each in a rounded box, painted after
 * every node and arc, so it stays readable where other arcs cross it. A box stands in the middle of its arc. Where a node, another
 * box or another arc is there, it moves along the arc, so that one can tell whose text it is.
 *
 * @author Rommel Carvalho
 */
final class ArcLabels {

	/** Where on the arc, from its start (0) to its end (1), a box is tried, the best first. */
	private static final double[] PLACES = { 0.5, 0.4, 0.6, 0.3, 0.7, 0.35, 0.65, 0.25, 0.75 };

	/** The least room between two boxes. */
	private static final int GAP = 6;

	private ArcLabels() {
	}

	/**
	 * Paints the labels and remembers on each arc where its own went, so that a click on it selects the arc.
	 *
	 * @param g      the canvas' graphics, in the coordinates of the network
	 * @param canvas whose arcs to label
	 * @param labels the text of an arc; null or blank for none
	 */
	static void paint(Graphics2D g, UCanvas canvas, Function<Edge, String> labels) {
		List<Rectangle2D> taken = new ArrayList<Rectangle2D>();
		List<UShapeLine> lines = new ArrayList<UShapeLine>();
		for (Component component : canvas.getComponents()) {
			if (component instanceof UShapeLine) {
				lines.add((UShapeLine) component);
			} else if (component.isVisible()) {
				taken.add(component.getBounds());
			}
		}
		CanvasPalette palette = CanvasPalette.current();
		for (UShapeLine line : lines) {
			line.labelBox = null;
		}
		// the last first: the mouse takes the first arc of the canvas where two boxes are left on one place
		for (int i = lines.size() - 1; i >= 0; i--) {
			UShapeLine line = lines.get(i);
			String text = line.isVisible() && line.getEdge() != null ? labels.apply(line.getEdge()) : null;
			if (text == null || text.trim().isEmpty()) {
				continue;
			}
			boolean selected = line.getUseSelection() && line.isSelectedState();
			g.setFont(line.getLineLabelFont());
			FontMetrics metrics = g.getFontMetrics();
			double width = metrics.stringWidth(text) + 12, height = metrics.getHeight() + 4;
			Rectangle2D box = place(line, width, height, taken, lines);
			taken.add(box);
			line.labelBox = box;

			RoundRectangle2D round = new RoundRectangle2D.Double(box.getX(), box.getY(), width, height, 8, 8);
			g.setColor(palette.nodeFill());
			g.fill(round);
			if (selected) {
				g.setColor(palette.selectionFill()); // see-through, so it goes over the solid fill
				g.fill(round);
			}
			g.setColor(selected ? palette.accent() : palette.arc());
			g.setStroke(new BasicStroke(selected ? 2f : 1f));
			g.draw(round);
			g.setColor(palette.text());
			g.drawString(text, (float) box.getX() + 6, (float) box.getY() + 2 + metrics.getAscent());
		}
	}

	/**
	 * @return the first place of {@link #PLACES} where the box covers no node, is {@link #GAP} from every box and has no other arc
	 *         under it; if there is none, the first one clear of nodes and boxes; if there is none either, the middle
	 */
	private static Rectangle2D place(UShapeLine line, double width, double height, List<Rectangle2D> taken,
			List<UShapeLine> lines) {
		Rectangle2D crossed = null;
		for (double place : PLACES) {
			Point2D at = line.pointAt(place);
			Rectangle2D box = new Rectangle2D.Double(at.getX() - width / 2, at.getY() - height / 2, width, height);
			Rectangle2D roomy = new Rectangle2D.Double(box.getX() - GAP, box.getY() - GAP, width + 2 * GAP, height + 2 * GAP);
			boolean free = true;
			for (Rectangle2D other : taken) {
				free &= !other.intersects(roomy);
			}
			if (!free) {
				continue;
			}
			boolean clear = true;
			for (UShapeLine other : lines) {
				clear &= other == line || !other.isVisible() || !box.intersectsLine(new Line2D.Double(other.pointAt(0), other.pointAt(1)));
			}
			if (clear) {
				return box;
			}
			if (crossed == null) {
				crossed = box;
			}
		}
		if (crossed != null) {
			return crossed;
		}
		Point2D at = line.pointAt(PLACES[0]);
		return new Rectangle2D.Double(at.getX() - width / 2, at.getY() - height / 2, width, height);
	}
}
