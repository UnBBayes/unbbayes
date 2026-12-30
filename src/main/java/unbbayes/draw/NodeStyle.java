package unbbayes.draw;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.UIManager;

/**
 * Shapes, metrics, fonts and paint helpers of the modern node style, shared by the
 * canvas shapes ({@link UShapeProbabilisticNode}, {@link UShapeDecisionNode},
 * {@link UShapeUtilityNode}, {@link UShapeState}, {@link UShapeLine}). Colours come from
 * {@link CanvasPalette}; this class decides how they are used.
 * <p>
 * The look follows current node editors and diagram tools: flat "cards" with a hairline
 * border and a soft shadow, an accent outline with a translucent halo for selection, a
 * small coloured badge for the node type, and clean arrowheads. The classic shapes are
 * kept so types stay recognisable: chance nodes are pills (the modern take on the
 * ellipse), decision nodes are rectangles with small corners and utility nodes diamonds.
 * <p>
 * Every shape is drawn inside the {@link UShape#GAP} margin of its component, which also
 * holds the shadow, the selection halo and the resize handles.
 */
public final class NodeStyle {

	/** The node types the canvas draws, for {@link #outline} and the type badge. */
	public enum Kind {
		/** Probabilistic (chance) nodes: a pill. */
		CHANCE,
		/** Decision nodes: a rectangle with small corners. */
		DECISION,
		/** Utility nodes: a diamond. */
		UTILITY
	}

	/** Corner radius of compiled-view cards. */
	public static final double CARD_RADIUS = 8;
	/** Corner radius of decision nodes: small, so they still read as rectangles. */
	public static final double DECISION_RADIUS = 3;
	/** Width of the coloured outline of a node in <i>Model</i>'s look (#4514). */
	static final float OUTLINE_WIDTH = 1.5f;
	/** Width of a node's hairline border. */
	public static final float BORDER_WIDTH = 1f;
	/** Width of the border of a hovered, selected or observed node. */
	public static final float EMPHASIS_WIDTH = 1.5f;
	/** How far the translucent selection halo reaches outside the node, in pixels. */
	public static final float HALO_WIDTH = 4f;
	/** Alpha (0-255) of the selection halo. */
	public static final int HALO_ALPHA = 70;
	/** Number of layers of the fake-blur drop shadow; each is {@link CanvasPalette#shadow()}. */
	public static final int SHADOW_LAYERS = 3;
	/** Diameter of the type badge. */
	public static final double BADGE_SIZE = 7;
	/** Distance from the left of the node to the centre of its badge. */
	public static final double BADGE_INSET = 13;
	/** Left edge of the label area, from the left of the node (right of the badge). */
	public static final int LABEL_INSET_LEFT = 21;
	/** Right padding of the label area. */
	public static final int LABEL_INSET_RIGHT = 9;
	/** Height of the title row of a compiled-view card. */
	public static final int HEADER_HEIGHT = unbbayes.prs.NodeCardSize.HEADER_HEIGHT;
	/** Height of one state row of a compiled-view card. */
	public static final int STATE_ROW_HEIGHT = unbbayes.prs.NodeCardSize.STATE_ROW_HEIGHT;
	/** Space below the last state row of a compiled-view card. */
	public static final int CARD_BOTTOM_PADDING = unbbayes.prs.NodeCardSize.BOTTOM_PADDING;
	/** The narrowest a compiled-view card gets, in pixels, so the bars and percentages fit. */
	public static final int CARD_MIN_WIDTH = unbbayes.prs.NodeCardSize.MIN_WIDTH;
	/** Horizontal padding inside compiled-view cards. */
	public static final int CARD_PADDING_X = 10;
	/** Height of a probability bar (and its track). */
	public static final int BAR_HEIGHT = 6;
	/** Where the bar column starts in a state row, as a fraction of the row width. */
	public static final double BAR_COLUMN = 0.58;
	/** Gap between the probability text and its bar. */
	public static final int BAR_TEXT_GAP = 8;
	/** Length of an arrowhead along its arc, for a 1 px arc. */
	public static final double ARROW_LENGTH = 9;
	/** Half the width of an arrowhead at its base, for a 1 px arc. */
	public static final double ARROW_HALF_WIDTH = 4.5;
	/** Default arc stroke: a little heavier than 1 px, with round ends. */
	public static final BasicStroke ARC_STROKE = new BasicStroke(1.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND);
	/** Spacing of the dots of the canvas grid. */
	public static final int GRID_SPACING = 20;
	/** Size of a grid dot. */
	public static final int GRID_DOT = 2;

	private NodeStyle() {
	}

	// ---------------------------------------------------------------- shapes

	/**
	 * The outline of a node of the given kind filling the rectangle (x, y, w, h).
	 */
	public static Shape outline(Kind kind, double x, double y, double w, double h) {
		switch (kind) {
		case DECISION:
			return new RoundRectangle2D.Double(x, y, w, h, DECISION_RADIUS * 2, DECISION_RADIUS * 2);
		case UTILITY:
			Path2D.Double diamond = new Path2D.Double();
			diamond.moveTo(x + w / 2, y);
			diamond.lineTo(x + w, y + h / 2);
			diamond.lineTo(x + w / 2, y + h);
			diamond.lineTo(x, y + h / 2);
			diamond.closePath();
			return diamond;
		default:
			// a pill: the arc is the full height, so the ends are half circles
			double arc = Math.min(w, h);
			return new RoundRectangle2D.Double(x, y, w, h, arc, arc);
		}
	}

	/** A compiled-view card filling the rectangle (x, y, w, h). */
	public static Shape card(double x, double y, double w, double h) {
		return new RoundRectangle2D.Double(x, y, w, h, CARD_RADIUS * 2, CARD_RADIUS * 2);
	}

	/** The height of a compiled-view card component with {@code states} state rows. */
	public static int cardHeight(int states) {
		return cardHeight(states, STATE_ROW_HEIGHT);
	}

	/**
	 * The height of a compiled-view card component with {@code states} state rows of
	 * {@code rowHeight} pixels each: the {@link UShape#GAP} margin above and below, the title
	 * row, the state rows and the bottom padding ({@link unbbayes.prs.NodeCardSize#height(int, int)}).
	 */
	public static int cardHeight(int states, int rowHeight) {
		return unbbayes.prs.NodeCardSize.height(states, rowHeight);
	}

	/**
	 * The width of a compiled-view card component that was {@code width} pixels wide before:
	 * never narrower than {@link #CARD_MIN_WIDTH}. The card keeps its top-left corner, so it
	 * grows to the right (and down, see {@link #cardHeight(int)}). The formula is
	 * {@link unbbayes.prs.NodeCardSize}'s, which the headless {@code layout_network} action uses
	 * too, so the layout leaves room for the cards (issue #2046).
	 */
	public static int cardWidth(int width) {
		return unbbayes.prs.NodeCardSize.width(width);
	}

	// ---------------------------------------------------------------- colours by state

	/**
	 * The colour of a node's border: the accent when hovered or selected, the evidence
	 * colour when observed, else the shape's own line colour (already themed).
	 */
	public static Color borderColor(CanvasPalette p, Color line, boolean hovered, boolean selected,
			boolean evidence) {
		if (hovered || selected) {
			return p.accent();
		}
		if (evidence) {
			return p.evidence();
		}
		return line == null ? p.nodeBorder() : line;
	}

	/** The border width that goes with {@link #borderColor}: heavier when emphasised. */
	public static float borderWidth(boolean hovered, boolean selected, boolean evidence) {
		return hovered || selected || evidence ? EMPHASIS_WIDTH : BORDER_WIDTH;
	}

	/** The selection halo colour: the accent made translucent. */
	public static Color haloColor(CanvasPalette p) {
		return withAlpha(p.accent(), HALO_ALPHA);
	}

	/** {@code c} with its alpha replaced (0-255). */
	public static Color withAlpha(Color c, int alpha) {
		return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, alpha)));
	}

	/**
	 * Width of the filled part of a probability bar.
	 *
	 * @param p     the probability; clamped to [0, 1]
	 * @param track the width of the whole track
	 * @return the filled width, rounded, and at least 2 px for any non-zero probability so
	 *         small values stay visible
	 */
	public static int barFill(double p, int track) {
		double t = Double.isNaN(p) ? 0 : Math.max(0, Math.min(1, p));
		if (t == 0 || track <= 0) {
			return 0;
		}
		return Math.max(Math.min(2, track), (int) Math.round(t * track));
	}

	/**
	 * {@code text} shortened with an ellipsis so it fits in {@code width} pixels in the
	 * given metrics; unchanged if it fits. Returns at least the ellipsis.
	 */
	public static String fit(java.awt.FontMetrics fm, String text, int width) {
		if (text == null || fm.stringWidth(text) <= width) {
			return text;
		}
		String ellipsis = "\u2026";
		int end = text.length();
		while (end > 0 && fm.stringWidth(text.substring(0, end) + ellipsis) > width) {
			end--;
		}
		return text.substring(0, end) + ellipsis;
	}

	/**
	 * Cuts a name in its middle, because names that begin alike often differ at the end. What stands in brackets at the end stays whole, if at
	 * least one letter of the name has room before it: <i>DistFr\u2026(ST1, T0)</i>.
	 *
	 * <b>Not yet public API:</b> it may change until MEBN 2.0 ships.
	 *
	 * @return the text, or as much of it as fits in this many pixels
	 */
	public static String fitInTheMiddle(java.awt.FontMetrics metrics, String text, int width) {
		if (metrics.stringWidth(text) <= width) {
			return text;
		}
		int bracket = text.endsWith(")") ? text.indexOf('(') : -1;
		for (int before = bracket - 1; before > 0; before--) {
			String cut = text.substring(0, before) + "\u2026" + text.substring(bracket);
			if (metrics.stringWidth(cut) <= width) {
				return cut;
			}
		}
		for (int kept = text.length() - 1; kept > 0; kept--) {
			String cut = text.substring(0, (kept + 1) / 2) + "\u2026" + text.substring(text.length() - kept / 2);
			if (metrics.stringWidth(cut) <= width) {
				return cut;
			}
		}
		return "\u2026";
	}

	/**
	 * As {@link #fitInTheMiddle}, for a text that is shortened: it is drawn a little wider than measured where the screen is scaled, and its last
	 * letter would be cut.
	 */
	public static String fitWithRoomToSpare(java.awt.FontMetrics metrics, String text, int width) {
		return metrics.stringWidth(text) <= width ? text : fitInTheMiddle(metrics, text, width - com.formdev.flatlaf.util.UIScale.scale(FIT_SLACK));
	}

	/** Spare pixels {@link #widthToFitLabel} adds, so rounding never brings back the ellipsis. */
	public static final int FIT_SLACK = 2;

	/**
	 * The component width at which a label {@code textWidth} pixels wide is drawn whole by
	 * the node card: the body ({@link #body}: the width less {@code 2 * UShape.GAP + 1})
	 * must leave {@link #LABEL_INSET_LEFT} and {@link #LABEL_INSET_RIGHT} around the text.
	 * Used by "Resize to fit text" (#481), which used to add a fixed 50 pixels, one short.
	 */
	public static int widthToFitLabel(int textWidth) {
		return textWidth + LABEL_INSET_LEFT + LABEL_INSET_RIGHT + 2 * UShape.GAP + 1 + FIT_SLACK;
	}

	/**
	 * The x of a label of width {@code textWidth} in a node body starting at
	 * {@code bodyX} with width {@code bodyWidth} and a badge on the left: centred on the
	 * node when it clears the badge, else centred in the space right of the badge.
	 */
	public static int labelX(double bodyX, double bodyWidth, int textWidth) {
		double centred = bodyX + (bodyWidth - textWidth) / 2;
		if (centred >= bodyX + LABEL_INSET_LEFT) {
			return (int) Math.round(centred);
		}
		double area = bodyWidth - LABEL_INSET_LEFT - LABEL_INSET_RIGHT;
		return (int) Math.round(bodyX + LABEL_INSET_LEFT + Math.max(0, (area - textWidth) / 2));
	}

	// ---------------------------------------------------------------- fonts

	/** The base UI font (FlatLaf's default font), or SansSerif without a look and feel. */
	private static Font baseFont() {
		Font f = UIManager.getFont("Label.font");
		return f != null ? f : new Font(Font.SANS_SERIF, Font.PLAIN, 12);
	}

	/** Font of node labels in the edit view. */
	public static Font labelFont() {
		return baseFont().deriveFont(Font.PLAIN, 12f);
	}

	/** Font of the title of a compiled-view card. */
	public static Font titleFont() {
		return baseFont().deriveFont(Font.BOLD, 12f);
	}

	/** Font of state names and probabilities in compiled-view cards. */
	public static Font stateFont() {
		return baseFont().deriveFont(Font.PLAIN, 11f);
	}

	// ---------------------------------------------------------------- painting

	/**
	 * Paints a soft drop shadow under {@code shape}: a few translucent strokes of growing
	 * width, slightly below the shape (Java2D has no blur, so this fakes one). Paint the
	 * node body over it.
	 */
	public static void paintShadow(Graphics2D g, Shape shape, CanvasPalette p) {
		Stroke oldStroke = g.getStroke();
		Shape below = AffineTransform.getTranslateInstance(0, 2).createTransformedShape(shape);
		g.setColor(p.shadow());
		for (int i = SHADOW_LAYERS; i >= 1; i--) {
			g.setStroke(new BasicStroke(i * 2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(below);
		}
		g.fill(below);
		g.setStroke(oldStroke);
	}

	/** Paints the translucent selection halo around {@code shape}; paint the body over it. */
	public static void paintHalo(Graphics2D g, Shape shape, CanvasPalette p) {
		Stroke oldStroke = g.getStroke();
		g.setColor(haloColor(p));
		g.setStroke(new BasicStroke(HALO_WIDTH * 2, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.draw(shape);
		g.setStroke(oldStroke);
	}

	/**
	 * Paints a node body: shadow (and halo if selected), fill, border.
	 *
	 * @param fill     body colour
	 * @param border   border colour, see {@link #borderColor}
	 * @param width    border width, see {@link #borderWidth}
	 * @param selected whether to paint the selection halo
	 */
	public static void paintBody(Graphics2D g, Shape shape, CanvasPalette p, Color fill, Color border,
			float width, boolean selected) {
		paintShadow(g, shape, p);
		if (selected) {
			paintHalo(g, shape, p);
		}
		g.setColor(fill);
		g.fill(shape);
		Stroke oldStroke = g.getStroke();
		g.setStroke(new BasicStroke(width, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(border);
		g.draw(shape);
		g.setStroke(oldStroke);
	}

	/** Paints the round type badge centred at (cx, cy). */
	public static void paintBadge(Graphics2D g, double cx, double cy, Color c) {
		g.setColor(c);
		g.fill(new Ellipse2D.Double(cx - BADGE_SIZE / 2, cy - BADGE_SIZE / 2, BADGE_SIZE, BADGE_SIZE));
	}

	/**
	 * Paints a small check mark in a filled circle of diameter {@code size} at (x, y): the
	 * "has evidence" sign in a compiled-view card title.
	 */
	public static void paintCheck(Graphics2D g, double x, double y, double size, Color circle, Color mark) {
		g.setColor(circle);
		g.fill(new Ellipse2D.Double(x, y, size, size));
		Path2D.Double tick = new Path2D.Double();
		tick.moveTo(x + size * 0.28, y + size * 0.52);
		tick.lineTo(x + size * 0.44, y + size * 0.68);
		tick.lineTo(x + size * 0.73, y + size * 0.36);
		Stroke oldStroke = g.getStroke();
		g.setStroke(new BasicStroke((float) Math.max(1.2, size / 8), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(mark);
		g.draw(tick);
		g.setStroke(oldStroke);
	}

	/**
	 * The arrowhead of an arc ending at (x2, y2) and coming from (x1, y1): a filled triangle
	 * with its tip on the end point, scaled with the arc's stroke width.
	 *
	 * @param lineWidth the arc's stroke width; widths up to 1.5 give the base size
	 */
	public static Path2D.Double arrowHead(double x1, double y1, double x2, double y2, float lineWidth) {
		double scale = Math.max(1, lineWidth / 1.5);
		double length = ARROW_LENGTH * scale;
		double half = ARROW_HALF_WIDTH * scale;
		double angle = Math.atan2(y2 - y1, x2 - x1);
		double cos = Math.cos(angle), sin = Math.sin(angle);
		double bx = x2 - length * cos, by = y2 - length * sin; // centre of the base
		Path2D.Double head = new Path2D.Double();
		head.moveTo(x2, y2);
		head.lineTo(bx - half * sin, by + half * cos);
		// a slight notch makes the head read as an arrow rather than a triangle
		head.lineTo(x2 - length * 0.8 * cos, y2 - length * 0.8 * sin);
		head.lineTo(bx + half * sin, by - half * cos);
		head.closePath();
		return head;
	}

	/** The rectangle of a shape's body inside its component, i.e. without the GAP margin. */
	public static Rectangle2D.Double body(int componentWidth, int componentHeight) {
		return new Rectangle2D.Double(UShape.GAP, UShape.GAP, componentWidth - UShape.GAP * 2 - 1,
				componentHeight - UShape.GAP * 2 - 1);
	}
}
