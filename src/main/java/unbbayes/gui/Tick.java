package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

/** A ✓ in the colour of the text beside it: the sign of an observed node or state among others (#2881). It is drawn, because not every font has it. */
final class Tick implements Icon {

	private final Color color;

	/** @param color null for the colour of the component */
	Tick(Color color) {
		this.color = color;
	}

	@Override
	public int getIconWidth() {
		return UIScale.scale(10);
	}

	@Override
	public int getIconHeight() {
		return UIScale.scale(10);
	}

	@Override
	public void paintIcon(Component c, Graphics g0, int x, int y) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setColor(color == null ? c.getForeground() : color);
		g.setStroke(new BasicStroke(UIScale.scale(1.5f), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D path = new Path2D.Double();
		path.moveTo(x + UIScale.scale(1.5f), y + UIScale.scale(5.5f));
		path.lineTo(x + UIScale.scale(4f), y + UIScale.scale(8f));
		path.lineTo(x + UIScale.scale(8.5f), y + UIScale.scale(2f));
		g.draw(path);
		g.dispose();
	}
}
