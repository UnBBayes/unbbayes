package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.BasicStroke;
import java.awt.Stroke;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.CanvasPalette.MFragNode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.IdentityNode;
import unbbayes.prs.mebn.extension.IMEBNPluginNode;

/**
 * The shape and the colours of each kind of part, on the canvas and in the small icons of the tree, the tools and the
 * inspector. This is the only place that says them (#2878); the colours themselves are roles of Core's palette.
 */
final class NodeLook {

	/** The most that a trapezoid's sides lean, and that a house's roof rises, in pixels at 100%. */
	static final int SLANT = 12, ROOF = 12;

	private static final int CORNER = 16;

	private NodeLook() {
	}

	/** @return the outline that fills this rectangle; small rectangles get smaller corners, slants and roofs */
	static Shape outline(Part part, double x, double y, double width, double height) {
		double corner = Math.min(CORNER, height * 7 / 12);
		Path2D path = new Path2D.Double();
		switch (part) {
		case INPUT: // a trapezoid
			double slant = Math.min(SLANT, width * 3 / 16);
			path.moveTo(x, y);
			path.lineTo(x + width, y);
			path.lineTo(x + width - slant, y + height);
			path.lineTo(x + slant, y + height);
			break;
		case CONTEXT: // a house
			double roof = Math.min(ROOF, height / 3);
			path.moveTo(x, y + roof);
			path.lineTo(x + width / 2, y);
			path.lineTo(x + width, y + roof);
			path.lineTo(x + width, y + height);
			path.lineTo(x, y + height);
			break;
		case VARIABLE:
		case ENTITY: // a pill
			return new RoundRectangle2D.Double(x, y, width, height, height, height);
		case RESIDENT:
			return new RoundRectangle2D.Double(x, y, width, height, corner, corner);
		default:
			return new RoundRectangle2D.Double(x, y, width, height, corner * 3 / 7, corner * 3 / 7);
		}
		path.closePath();
		return path;
	}

	/** The line of {@link #curve}. */
	static final Stroke CURVE_LINE = new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);

	/** @return Core's sign of a number, a small bell, in this rectangle */
	static Shape curve(double x, double y, double width, double height) {
		double bottom = y + height, middle = x + width / 2, side = width * 0.32;
		Path2D bell = new Path2D.Double();
		bell.moveTo(x, bottom);
		bell.curveTo(x + side, bottom, middle - width * 0.21, y, middle, y);
		bell.curveTo(middle + width * 0.21, y, x + width - side, bottom, x + width, bottom);
		return bell;
	}

	/** @return the colour inside; an MFrag, an entity type, an entity and a plug-in's node have the neutral one */
	static Color fill(Part part, CanvasPalette palette) {
		return part.colours == null ? palette.nodeFill() : palette.fill(part.colours);
	}

	/**
	 * A file has a colour for every node, also when nobody chose one: then it is the one that the classic editor gives to its kind.
	 *
	 * @return the colour that the user gave to this node, or null when it has that of its kind
	 */
	static Color ownColour(Part part, Node node) {
		Color colour = node.getColor();
		return colour == null || (colour.getRGB() & 0xFFFFFF) == usual(part, node) ? null : new Color(colour.getRGB());
	}

	/** Gives a node a colour of its own, or for null that of its kind: the file then has the classic editor's colour. */
	static void setOwnColour(Node node, Color colour) {
		node.setColor(colour == null ? new Color(usual(Part.of(node), node)) : colour);
	}

	/** @return the colour that the classic editor gives to a new node of this kind; a plug-in's node begins white */
	private static int usual(Part part, Node node) {
		if (part == Part.OTHER || node instanceof IMEBNPluginNode) {
			return node instanceof IdentityNode ? 0xDCDCDC : 0xFFFFFF;
		}
		return part == Part.RESIDENT ? 0xFEFA9E : part == Part.INPUT ? 0xDCDCDC : 0xB0FC83;
	}

	static Color line(Part part, CanvasPalette palette) {
		return palette.line(part.colours == null ? MFragNode.INPUT : part.colours);
	}

	/** An input node is a copy of a node that is defined elsewhere, so its line is dashed. */
	static boolean isDashed(Part part) {
		return part == Part.INPUT;
	}
}
