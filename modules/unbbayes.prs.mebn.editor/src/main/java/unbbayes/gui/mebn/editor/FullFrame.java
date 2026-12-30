package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.UIManager;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;

/**
 * One MFrag of the full MTheory (#4745): a frame with its name, all its nodes in the shapes of <i>Model</i> and at the places they
 * have there, and its arcs. It is painted, not edited, and reads the model without writing to it.
 */
class FullFrame {

	/** Between the frame's line and its nodes, at 100%. */
	static final int PADDING = 20;
	private static final int TITLE = 30;
	private static final int ROUND = 12;
	private static final double HEAD = 8;

	private final MFrag mfrag;
	private final List<MFragNodeShape> shapes = new ArrayList<>();
	private final Map<Node, MFragNodeShape> shapeOf = new IdentityHashMap<>();
	/** Where each node's body is, from the frame's corner. */
	private final Map<MFragNodeShape, Point> at = new IdentityHashMap<>();
	private final Dimension size;

	FullFrame(MFrag mfrag, Words words) {
		this.mfrag = mfrag;
		UCanvas canvas = new UCanvas();
		List<Node> nodes = new ArrayList<Node>();
		nodes.addAll(mfrag.getResidentNodeList());
		nodes.addAll(mfrag.getInputNodeList());
		nodes.addAll(mfrag.getContextNodeList());
		nodes.addAll(mfrag.getOrdinaryVariableList());
		List<Rectangle> bodies = new ArrayList<>();
		for (Node node : nodes) {
			MFragNodeShape shape = new MFragNodeShape(canvas, node, words, null);
			shapes.add(shape);
			shapeOf.put(node, shape);
			bodies.add(shape.getBody());
		}
		bodies = NodeSpread.separate(bodies, new ArrayList<Rectangle>()); // no node over another, as in Model
		Rectangle all = new Rectangle();
		for (int i = 0; i < bodies.size(); i++) {
			all = i == 0 ? new Rectangle(bodies.get(0)) : all.union(bodies.get(i));
		}
		for (int i = 0; i < bodies.size(); i++) {
			at.put(shapes.get(i), new Point(bodies.get(i).x - all.x + PADDING, bodies.get(i).y - all.y + TITLE + PADDING));
		}
		int titleWide = canvas.getFontMetrics(titleFont()).stringWidth(mfrag.getName());
		size = new Dimension(Math.max(all.width, titleWide) + 2 * PADDING, all.height + TITLE + 2 * PADDING);
	}

	MFrag getMFrag() {
		return mfrag;
	}

	Dimension getSize() {
		return new Dimension(size);
	}

	/** @return where a node's body is, from the frame's corner; null for a node of another MFrag */
	Rectangle bodyOf(Node node) {
		MFragNodeShape shape = shapeOf.get(node);
		if (shape == null) {
			return null;
		}
		Point corner = at.get(shape);
		return new Rectangle(corner, shape.getBody().getSize());
	}

	private static Font titleFont() {
		Font base = UIManager.getFont("Label.font");
		return (base == null ? new Font(Font.SANS_SERIF, Font.PLAIN, 13) : base).deriveFont(Font.BOLD);
	}

	/** Paints the frame with its corner at 0, 0, in the colours of the theme. @param marked whether it is the selected one */
	void paint(Graphics g0, boolean marked) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		CanvasPalette palette = CanvasPalette.current();
		g.setColor(marked ? palette.accent() : palette.outline());
		g.setStroke(new BasicStroke(marked ? 2f : 1f));
		g.drawRoundRect(0, 0, size.width - 1, size.height - 1, ROUND, ROUND);
		g.setColor(palette.text());
		g.setFont(titleFont());
		FontMetrics title = g.getFontMetrics();
		g.drawString(mfrag.getName(), PADDING, (TITLE - title.getHeight()) / 2 + title.getAscent() + 4);
		for (Edge arc : mfrag.getEdges()) {
			paintArc(g, shapeOf.get(arc.getOriginNode()), shapeOf.get(arc.getDestinationNode()), palette);
		}
		for (MFragNodeShape shape : shapes) {
			Point body = at.get(shape);
			Rectangle whole = shape.getBody();
			Graphics2D own = (Graphics2D) g.create();
			own.translate(body.x - (whole.x - shape.getX()), body.y - (whole.y - shape.getY()));
			shape.paintComponent(own);
			own.dispose();
		}
		g.dispose();
	}

	private void paintArc(Graphics2D g, MFragNodeShape from, MFragNodeShape to, CanvasPalette palette) {
		if (from == null || to == null) {
			return;
		}
		Point2D start = edgeOf(from, centre(from), centre(to));
		Point2D end = edgeOf(to, centre(to), centre(from));
		g.setColor(palette.arc());
		g.setStroke(new BasicStroke(1.5f));
		g.drawLine((int) Math.round(start.getX()), (int) Math.round(start.getY()), (int) Math.round(end.getX()),
				(int) Math.round(end.getY()));
		double angle = Math.atan2(end.getY() - start.getY(), end.getX() - start.getX());
		Path2D head = new Path2D.Double();
		head.moveTo(end.getX(), end.getY());
		for (double side : new double[] {-0.45, 0.45}) {
			head.lineTo(end.getX() - HEAD * Math.cos(angle + side), end.getY() - HEAD * Math.sin(angle + side));
		}
		head.closePath();
		g.fill(head);
	}

	private Point2D centre(MFragNodeShape shape) {
		Rectangle body = new Rectangle(at.get(shape), shape.getBody().getSize());
		return new Point2D.Double(body.getCenterX(), body.getCenterY());
	}

	/** @return where the line from the centre of a node to another point leaves the node's outline */
	private Point2D edgeOf(MFragNodeShape shape, Point2D inside, Point2D outside) {
		Shape outline = shape.outline();
		Rectangle whole = shape.getBody();
		double dx = whole.x - shape.getX() - at.get(shape).x, dy = whole.y - shape.getY() - at.get(shape).y;
		double near = 0, far = 1;
		for (int i = 0; i < 20; i++) {
			double half = (near + far) / 2;
			double x = inside.getX() + half * (outside.getX() - inside.getX());
			double y = inside.getY() + half * (outside.getY() - inside.getY());
			if (outline.contains(x + dx, y + dy)) {
				near = half;
			} else {
				far = half;
			}
		}
		return new Point2D.Double(inside.getX() + far * (outside.getX() - inside.getX()),
				inside.getY() + far * (outside.getY() - inside.getY()));
	}
}
