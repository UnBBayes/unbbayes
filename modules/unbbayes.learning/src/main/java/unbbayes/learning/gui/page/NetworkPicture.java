package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.JComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;

/** The drawing on the card <i>Learn a network</i>: a table of cases, an arrow and a network. It says nothing a screen reader needs. */
class NetworkPicture extends JComponent {

	private static final long serialVersionUID = 1L;

	private final boolean classifier;

	NetworkPicture(boolean classifier) {
		this.classifier = classifier;
	}

	@Override
	public Dimension getPreferredSize() {
		return UIScale.scale(new Dimension(300, 78));
	}

	@Override
	protected void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.scale(UIScale.getUserScaleFactor(), UIScale.getUserScaleFactor());
		CanvasPalette p = CanvasPalette.current();
		g.setStroke(new BasicStroke(1f));
		if (classifier) { // the column to predict
			g.setColor(NodeStyle.withAlpha(p.accent(), 70));
			g.fillRect(75, 6, 25, 65);
		}
		g.setColor(p.outline());
		for (int row = 0; row <= 5; row++) {
			g.drawLine(0, 6 + row * 13, 100, 6 + row * 13);
		}
		for (int column = 0; column <= 4; column++) {
			g.drawLine(column * 25, 6, column * 25, 71);
		}
		g.setStroke(new BasicStroke(2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		g.setColor(p.accent());
		arrow(g, 118, 39, 160, 39);
		g.setStroke(new BasicStroke(1.4f));
		g.setColor(p.arc());
		if (classifier) {
			for (int clue = 0; clue < 4; clue++) {
				g.setColor(p.arc());
				arrow(g, 224 + 5 * clue, 22, 188 + 31 * clue, 54);
				box(g, p, p.badge(NodeStyle.Kind.CHANCE), 174 + 31 * clue, 54, 27);
			}
			box(g, p, p.accent(), 212, 2, 40);
			g.dispose();
			return;
		}
		arrow(g, 232, 22, 213, 54);
		arrow(g, 244, 22, 266, 54);
		arrow(g, 233, 64, 248, 64);
		node(g, p, 218, 2);
		node(g, p, 193, 54);
		node(g, p, 249, 54);
		g.dispose();
	}

	private static void node(Graphics2D g, CanvasPalette p, int x, int y) {
		box(g, p, p.badge(NodeStyle.Kind.CHANCE), x, y, 40);
	}

	private static void box(Graphics2D g, CanvasPalette p, Color chance, int x, int y, int width) {
		RoundRectangle2D box = new RoundRectangle2D.Double(x, y, width, 20, 8, 8);
		g.setColor(p.nodeFill());
		g.fill(box);
		g.setColor(NodeStyle.withAlpha(chance, 28));
		g.fill(box);
		g.setColor(chance);
		g.draw(box);
	}

	private static void arrow(Graphics2D g, double x1, double y1, double x2, double y2) {
		g.draw(new Line2D.Double(x1, y1, x2, y2));
		double angle = Math.atan2(y2 - y1, x2 - x1);
		Path2D head = new Path2D.Double();
		head.moveTo(x2 - 7 * Math.cos(angle - 0.45), y2 - 7 * Math.sin(angle - 0.45));
		head.lineTo(x2, y2);
		head.lineTo(x2 - 7 * Math.cos(angle + 0.45), y2 - 7 * Math.sin(angle + 0.45));
		g.draw(head);
	}
}
