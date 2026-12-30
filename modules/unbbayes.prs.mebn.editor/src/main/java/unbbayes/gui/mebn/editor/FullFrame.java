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
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.swing.UIManager;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.UCanvas;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;

/**
 * One MFrag of the full MTheory (#4745): a frame with its name, all its nodes in the shapes of <i>Model</i> and at the places they
 * have there, and its arcs. It is painted, not edited, and reads the model without writing to it.
 */
class FullFrame {

	/** Between the frame's line and its nodes, at 100%. */
	static final int PADDING = 20;
	private static final int TITLE = 30;
	private static final int LINE = 16;
	private static final int ROUND = 12;
	private static final double HEAD = 8;

	private final MFrag mfrag;
	private final List<MFragNodeShape> shapes = new ArrayList<>();
	private final Map<Node, MFragNodeShape> shapeOf = new IdentityHashMap<>();
	/** Where each node's body is, from the frame's corner. */
	private final Map<MFragNodeShape, Point> at = new IdentityHashMap<>();
	private final Dimension size;
	/** The line under the name that stands for the variables when their nodes are left out; null when they are drawn. */
	private final String variables;

	/**
	 * @param variables whether the ordinary variables are nodes; else one line under the MFrag's name says them
	 * @param states    whether a resident node names its states
	 */
	FullFrame(MFrag mfrag, Words words, boolean variables, boolean states) {
		this.mfrag = mfrag;
		UCanvas canvas = new UCanvas();
		List<Node> nodes = new ArrayList<Node>();
		nodes.addAll(mfrag.getResidentNodeList());
		nodes.addAll(mfrag.getInputNodeList());
		nodes.addAll(mfrag.getContextNodeList());
		if (variables) {
			nodes.addAll(mfrag.getOrdinaryVariableList());
		}
		this.variables = variables || mfrag.getOrdinaryVariableList().isEmpty() ? null : said(mfrag);
		List<Rectangle> bodies = new ArrayList<>();
		// a node is as wide as the wider language needs, so that the places of the frames are the same in both
		Words[] both = {new Words(Locale.ENGLISH), new Words(new Locale("pt", "BR"))};
		for (Node node : nodes) {
			MFragNodeShape shape = new MFragNodeShape(canvas, node, words, null, states);
			for (Words other : both) {
				shape.atLeast(new MFragNodeShape(canvas, node, other, null, states).getBody().getSize());
			}
			shapes.add(shape);
			shapeOf.put(node, shape);
			bodies.add(shape.getBody());
		}
		List<Node> everyNode = new ArrayList<Node>(mfrag.getResidentNodeList());
		everyNode.addAll(mfrag.getInputNodeList());
		everyNode.addAll(mfrag.getContextNodeList());
		everyNode.addAll(mfrag.getOrdinaryVariableList());
		if (NodeRows.isUnplaced(everyNode)) { // the rows that Model gives nodes that nobody has placed
			List<Dimension> sizes = new ArrayList<>();
			for (Rectangle body : bodies) {
				sizes.add(body.getSize());
			}
			bodies = NodeRows.of(nodes, sizes, 0);
		}
		bodies = NodeSpread.separate(bodies, new ArrayList<Rectangle>()); // no node over another, as in Model
		Rectangle all = new Rectangle();
		for (int i = 0; i < bodies.size(); i++) {
			all = i == 0 ? new Rectangle(bodies.get(0)) : all.union(bodies.get(i));
		}
		int top = TITLE + (this.variables == null ? 0 : LINE);
		for (int i = 0; i < bodies.size(); i++) {
			at.put(shapes.get(i), new Point(bodies.get(i).x - all.x + PADDING, bodies.get(i).y - all.y + top + PADDING));
		}
		int titleWide = canvas.getFontMetrics(titleFont()).stringWidth(mfrag.getName());
		if (this.variables != null) {
			titleWide = Math.max(titleWide, canvas.getFontMetrics(lineFont()).stringWidth(this.variables));
		}
		size = new Dimension(Math.max(all.width, titleWide) + 2 * PADDING, all.height + top + 2 * PADDING);
	}

	/** @return the variables with their types, those of a type together: <i>s, st: Starship &middot; t: TimeStep</i> */
	private static String said(MFrag mfrag) {
		Map<String, List<String>> types = new LinkedHashMap<String, List<String>>();
		List<OrdinaryVariable> drawn = new ArrayList<OrdinaryVariable>(mfrag.getOrdinaryVariableList());
		// in the order in which their nodes are read: from the top, and from the left
		drawn.sort(Comparator.<OrdinaryVariable>comparingDouble(one -> one.getPosition().y).thenComparingDouble(one -> one.getPosition().x));
		for (OrdinaryVariable variable : drawn) {
			types.computeIfAbsent(String.valueOf(variable.getValueType()), type -> new ArrayList<String>()).add(variable.getName());
		}
		List<String> parts = new ArrayList<String>();
		types.forEach((type, names) -> parts.add(String.join(", ", names) + ": " + type));
		return String.join(" \u00b7 ", parts);
	}

	/** @return the line that stands for the variables, or null; for tests */
	String getVariablesLine() {
		return variables;
	}

	private static Font lineFont() {
		return titleFont().deriveFont(Font.PLAIN, titleFont().getSize2D() - 2);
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

	/** @return the node at a place of the frame, or null; the one painted last is on top */
	Node nodeAt(Point place) {
		Node found = null;
		for (Map.Entry<Node, MFragNodeShape> one : shapeOf.entrySet()) {
			if (bodyOf(one.getKey()).contains(place)) {
				found = one.getKey();
			}
		}
		return found;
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
		// its own ground, as a card has one, so that the frames stand out from the canvas
		if (marked) {
			g.setColor(palette.selectionFill());
			g.fillRoundRect(-4, -4, size.width + 8, size.height + 8, ROUND + 6, ROUND + 6);
		}
		g.setColor(palette.nodeFill());
		g.fillRoundRect(0, 0, size.width - 1, size.height - 1, ROUND, ROUND);
		g.setColor(marked ? palette.accent() : palette.outline());
		g.setStroke(new BasicStroke(marked ? 2f : 1f));
		g.drawRoundRect(0, 0, size.width - 1, size.height - 1, ROUND, ROUND);
		g.setColor(palette.text());
		g.setFont(titleFont());
		FontMetrics title = g.getFontMetrics();
		g.drawString(mfrag.getName(), PADDING, (TITLE - title.getHeight()) / 2 + title.getAscent() + 4);
		if (variables != null) {
			g.setColor(palette.mutedText());
			g.setFont(lineFont());
			g.drawString(variables, PADDING, TITLE + g.getFontMetrics().getAscent());
		}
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
