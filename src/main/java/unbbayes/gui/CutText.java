package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.Icon;

import com.formdev.flatlaf.util.UIScale;

/** How the lists of nodes write a name that is too long, and the small mark behind the value of an observed node (#2881). */
final class CutText {

	private static final String MISSING = "\u2026";

	private CutText() {
	}

	/**
	 * Cuts a name in its middle, because names that begin alike often differ at the end. What stands in brackets at the end stays whole, if at
	 * least one letter of the name has room before it: <i>DistFr\u2026(ST1, T0)</i>.
	 *
	 * @return the text, or as much of it as fits in this many pixels
	 */
	static String inTheMiddle(FontMetrics metrics, String text, int width) {
		if (metrics.stringWidth(text) <= width) {
			return text;
		}
		int bracket = text.endsWith(")") ? text.indexOf('(') : -1;
		for (int before = bracket - 1; before > 0; before--) {
			String cut = text.substring(0, before) + MISSING + text.substring(bracket);
			if (metrics.stringWidth(cut) <= width) {
				return cut;
			}
		}
		for (int kept = text.length() - 1; kept > 0; kept--) {
			String cut = text.substring(0, (kept + 1) / 2) + MISSING + text.substring(text.length() - kept / 2);
			if (metrics.stringWidth(cut) <= width) {
				return cut;
			}
		}
		return MISSING;
	}

	/** A \u2713 in the colour of the text beside it. It is drawn, because not every font has the sign. */
	static final class Tick implements Icon {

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
}
