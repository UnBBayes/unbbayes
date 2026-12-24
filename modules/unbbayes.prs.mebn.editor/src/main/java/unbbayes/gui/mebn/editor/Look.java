package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RenderingHints;
import java.awt.geom.Line2D;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.SwingConstants;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** The texts and buttons the editor's panels share. Their colours are set by {@link #theme}, again after a change of theme. */
final class Look {

	private Look() {
	}

	/** A text that wraps, in the colour of plain or muted text. It can't be edited, and Tab skips it. */
	static JTextArea wrapped(String text) {
		JTextArea area = new JTextArea(text);
		area.setLineWrap(true);
		area.setWrapStyleWord(true);
		area.setEditable(false);
		area.setFocusable(false);
		area.setOpaque(false);
		area.setBorder(BorderFactory.createEmptyBorder()); // with none, a change of the theme would put its own
		return area;
	}

	/** A question for a dialog. A name in it is text, also when the question begins with &lt;html>. */
	static JLabel plain(String text) {
		JLabel label = new JLabel();
		label.putClientProperty("html.disable", Boolean.TRUE);
		label.setText(text);
		return label;
	}

	/** Gives a text its size and colour. */
	static void theme(Component text, int style, float bigger, boolean muted) {
		Font base = UIManager.getFont("Label.font");
		base = base == null ? new JLabel().getFont() : base;
		text.setFont(base.deriveFont(style, base.getSize2D() + UIScale.scale(bigger)));
		text.setForeground(muted ? CanvasPalette.current().mutedText() : CanvasPalette.current().text());
	}

	/** Makes a button the main one of its panel: filled with the accent colour, and as the others while it is off. */
	static void primary(JButton button) {
		button.putClientProperty("FlatLaf.style", "background:$Button.default.background;"
				+ "foreground:$Button.default.foreground;borderColor:$Button.default.borderColor;"
				+ "hoverBackground:$Button.default.hoverBackground;pressedBackground:$Button.default.pressedBackground");
	}

	/** Puts a small arrow after a button's word: a click opens a menu. */
	static void opensMenu(JButton button) {
		button.setIcon(new MenuArrow());
		button.setHorizontalTextPosition(SwingConstants.LEADING);
		button.setIconTextGap(UIScale.scale(8));
	}

	/** An arrow that points down, in the colour of the text. */
	private static class MenuArrow implements Icon {

		@Override
		public void paintIcon(Component c, Graphics g0, int x, int y) {
			Graphics2D g = (Graphics2D) g0.create();
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g.translate(x, y);
			g.scale(UIScale.scale(1f), UIScale.scale(1f));
			g.setColor(c.getForeground());
			g.setStroke(new BasicStroke(1.5f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
			g.draw(new Line2D.Double(1, 1.5, 4.5, 5));
			g.draw(new Line2D.Double(4.5, 5, 8, 1.5));
			g.dispose();
		}

		@Override
		public int getIconWidth() {
			return UIScale.scale(9);
		}

		@Override
		public int getIconHeight() {
			return UIScale.scale(6);
		}
	}

	/** A button with a name for tests, and the tooltip that says why it is off. */
	static JButton button(String name, String word, String whyOff) {
		JButton button = new JButton(word);
		button.setName(name);
		if (whyOff != null) {
			button.setEnabled(false);
			button.setToolTipText(whyOff);
		}
		return button;
	}
}
