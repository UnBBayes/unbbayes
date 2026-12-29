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

/** The arrow of the <i>Select</i> tool, the size of the other tools' shapes. It follows the theme. */
class SelectIcon implements Icon {

	@Override
	public void paintIcon(Component c, Graphics g0, int x, int y) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		g.translate(x, y);
		g.scale(UIScale.scale(1f), UIScale.scale(1f));
		g.setColor(CanvasPalette.current().text());
		g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
		Path2D arrow = new Path2D.Double();
		arrow.moveTo(2, 1);
		arrow.lineTo(12, 5.5);
		arrow.lineTo(7.5, 7.5);
		arrow.lineTo(5.5, 12.5);
		arrow.closePath();
		g.draw(arrow);
		g.dispose();
	}

	@Override
	public int getIconWidth() {
		return UIScale.scale(14);
	}

	@Override
	public int getIconHeight() {
		return UIScale.scale(14);
	}
}
