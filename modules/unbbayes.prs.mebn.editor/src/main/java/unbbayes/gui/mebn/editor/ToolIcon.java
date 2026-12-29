package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** The line drawings of the tools that draw no node: <i>Arc</i> and <i>Delete</i>. They follow the theme, as {@link SelectIcon} does. */
enum ToolIcon implements Icon {

	/** An arrow that goes up to the right. */
	ARC {
		@Override
		void draw(Path2D lines) {
			line(lines, 2, 13, 13, 2);
			line(lines, 7, 2, 13, 2, 13, 8);
		}
	},
	/** A bin with its lid. */
	DELETE {
		@Override
		void draw(Path2D lines) {
			line(lines, 1.5, 4, 13.5, 4);
			line(lines, 5, 4, 5.5, 1.5, 9.5, 1.5, 10, 4);
			line(lines, 3, 4, 3.8, 13.5, 11.2, 13.5, 12, 4);
		}
	};

	private static final int SIZE = 15;

	abstract void draw(Path2D lines);

	/** Adds a line through these points: x, y, x, y... */
	private static void line(Path2D lines, double... points) {
		lines.moveTo(points[0], points[1]);
		for (int i = 2; i < points.length; i += 2) {
			lines.lineTo(points[i], points[i + 1]);
		}
	}

	@Override
	public void paintIcon(Component c, Graphics g0, int x, int y) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.translate(x, y);
		g.scale(UIScale.scale(1f), UIScale.scale(1f));
		g.setColor(CanvasPalette.current().text());
		g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D lines = new Path2D.Double();
		draw(lines);
		g.draw(lines);
		g.dispose();
	}

	@Override
	public int getIconWidth() {
		return UIScale.scale(SIZE);
	}

	@Override
	public int getIconHeight() {
		return UIScale.scale(SIZE);
	}
}
