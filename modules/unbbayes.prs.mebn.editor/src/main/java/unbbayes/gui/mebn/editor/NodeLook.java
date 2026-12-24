package unbbayes.gui.mebn.editor;

import java.awt.Color;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.CanvasPalette.MFragNode;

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
		case VARIABLE: // a pill
			return new RoundRectangle2D.Double(x, y, width, height, height, height);
		case RESIDENT:
			return new RoundRectangle2D.Double(x, y, width, height, corner, corner);
		default:
			return new RoundRectangle2D.Double(x, y, width, height, corner * 3 / 7, corner * 3 / 7);
		}
		path.closePath();
		return path;
	}

	/** @return the colour inside; an MFrag and a plug-in's node have the neutral one */
	static Color fill(Part part, CanvasPalette palette) {
		return part.colours == null ? palette.nodeFill() : palette.fill(part.colours);
	}

	static Color line(Part part, CanvasPalette palette) {
		return palette.line(part.colours == null ? MFragNode.INPUT : part.colours);
	}

	/** An input node is a copy of a node that is defined elsewhere, so its line is dashed. */
	static boolean isDashed(Part part) {
		return part == Part.INPUT;
	}
}
