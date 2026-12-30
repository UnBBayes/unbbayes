package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.actions.NumericNodes;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.prs.Node;

/** The small shape that says what kind a node is, a curve for a number, in the colours of the theme at the time it is painted. */
class NodeShape implements Icon {

	private static final float WIDTH = 18, HEIGHT = 14, LINE = 1.5f, CORNER = 5;

	private final NodeStyle.Kind kind;
	private final boolean explanation;
	private final boolean number;

	/** @param explanation whether it is an explanation node, which is grey */
	NodeShape(NodeStyle.Kind kind, boolean explanation) {
		this(kind, explanation, false);
	}

	private NodeShape(NodeStyle.Kind kind, boolean explanation, boolean number) {
		this.number = number;
		this.kind = kind;
		this.explanation = explanation;
	}

	/** @return the shape of this node. A plug-in's own kind of node looks like a chance node, as on the canvas */
	static NodeShape of(Node node) {
		NodeStyle.Kind kind = node.getType() == Node.DECISION_NODE_TYPE ? NodeStyle.Kind.DECISION
				: node.getType() == Node.UTILITY_NODE_TYPE ? NodeStyle.Kind.UTILITY : NodeStyle.Kind.CHANCE;
		return new NodeShape(kind, node.getInformationType() == Node.EXPLANATION_TYPE, NumericNodes.isNumber(node));
	}

	/** @return the colours of this kind of node */
	CanvasPalette.MFragNode getPair() {
		return kind == NodeStyle.Kind.DECISION ? CanvasPalette.MFragNode.DECISION
				: kind == NodeStyle.Kind.UTILITY ? CanvasPalette.MFragNode.UTILITY : CanvasPalette.MFragNode.RESIDENT;
	}

	@Override
	public void paintIcon(Component c, Graphics g, int x, int y) {
		CanvasPalette palette = CanvasPalette.current();
		// not badge(), whose amber is too weak beside text in the light theme
		CanvasPalette.MFragNode pair = getPair();
		Color line = explanation ? palette.mutedText() : palette.line(pair);
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		float stroke = UIScale.scale(LINE);
		float w = UIScale.scale(WIDTH) - stroke;
		float h = UIScale.scale(HEIGHT) - stroke;
		if (number) {
			g2.setColor(line);
			g2.setStroke(new BasicStroke(stroke, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g2.draw(curve(x + stroke / 2, y + stroke / 2, w, h));
			g2.dispose();
			return;
		}
		float corner = 2 * UIScale.scale(CORNER);
		Shape shape = kind == NodeStyle.Kind.CHANCE
				? new RoundRectangle2D.Float(x + stroke / 2, y + stroke / 2, w, h, corner, corner)
				: NodeStyle.outline(kind, x + stroke / 2, y + stroke / 2, w, h);
		g2.setColor(palette.fill(explanation ? CanvasPalette.MFragNode.INPUT : pair)); // the grey one
		g2.fill(shape);
		g2.setColor(line);
		g2.setStroke(new BasicStroke(stroke));
		g2.draw(shape);
		g2.dispose();
	}

	private static Shape curve(float x, float y, float w, float h) {
		Path2D.Float bell = new Path2D.Float();
		bell.moveTo(x, y + h);
		bell.curveTo(x + w * 0.33f, y + h, x + w * 0.3f, y, x + w / 2, y);
		bell.curveTo(x + w * 0.7f, y, x + w * 0.67f, y + h, x + w, y + h);
		return bell;
	}

	@Override
	public int getIconWidth() {
		return UIScale.scale(Math.round(WIDTH));
	}

	@Override
	public int getIconHeight() {
		return UIScale.scale(Math.round(HEIGHT));
	}
}
