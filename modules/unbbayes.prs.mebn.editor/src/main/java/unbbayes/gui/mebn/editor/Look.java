package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Graphics;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
import javax.swing.JToolTip;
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

	/** A cylinder, the sign for a database, with a small arrow after it: a menu button that has no room for its words. */
	static Icon databaseMenu() {
		Icon arrow = new MenuArrow();
		return new Icon() {

			@Override
			public void paintIcon(Component c, Graphics g0, int x, int y) {
				Graphics2D g = (Graphics2D) g0.create();
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
				g.translate(x, y);
				g.scale(UIScale.scale(1f), UIScale.scale(1f));
				g.setColor(c.getForeground());
				g.setStroke(new BasicStroke(1.3f));
				g.draw(new Ellipse2D.Double(1, 1, 11, 4));
				g.draw(new Line2D.Double(1, 3, 1, 11));
				g.draw(new Line2D.Double(12, 3, 12, 11));
				g.draw(new Arc2D.Double(1, 5, 11, 4, 180, 180, Arc2D.OPEN));
				g.draw(new Arc2D.Double(1, 9, 11, 4, 180, 180, Arc2D.OPEN));
				g.dispose();
				arrow.paintIcon(c, g0, x + UIScale.scale(18), y + (getIconHeight() - arrow.getIconHeight()) / 2);
			}

			@Override
			public int getIconWidth() {
				return UIScale.scale(18) + arrow.getIconWidth();
			}

			@Override
			public int getIconHeight() {
				return UIScale.scale(14);
			}
		};
	}

	/** A word that does something, in the accent colour and without a box. */
	static JButton link(String name, String word) {
		JButton link = flat(name, word);
		link.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor;margin:1,0,1,0");
		return link;
	}

	/** A row that goes to what it names. A long name is cut, and the tooltip has all of it. */
	static JButton row(String name, Icon shape, String text) {
		JButton row = flat(name, text);
		row.setIcon(shape);
		row.setIconTextGap(UIScale.scale(8));
		row.setToolTipText(text);
		row.putClientProperty("FlatLaf.style", "margin:2,0,2,4");
		return row;
	}

	private static JButton flat(String name, String text) {
		JButton button = plainText(name, text);
		button.putClientProperty("JButton.buttonType", "borderless");
		button.setHorizontalAlignment(SwingConstants.LEADING);
		button.setAlignmentX(Component.LEFT_ALIGNMENT);
		return button;
	}

	/** A small round button with the name of something. */
	static JButton chip(String name, String text) {
		JButton chip = plainText(name, text);
		chip.putClientProperty("JButton.buttonType", "roundRect");
		return chip;
	}

	/** A name on a button is text, also when it begins with &lt;html>. */
	private static JButton plainText(String name, String text) {
		JButton button = new JButton() {

			private static final long serialVersionUID = 1L;

			@Override
			public JToolTip createToolTip() {
				JToolTip tip = super.createToolTip();
				tip.putClientProperty("html.disable", Boolean.TRUE);
				return tip;
			}
		};
		button.putClientProperty("html.disable", Boolean.TRUE);
		button.setText(text);
		button.setName(name);
		return button;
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
