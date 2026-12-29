package unbbayes.gui.plugins;

import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.RoundRectangle2D;
import java.util.function.Function;

import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.gui.SvgIcons;

/** What the parts of the plug-in manager's window share: buttons, and boxes with round corners. */
final class PluginLook {

	private PluginLook() {
	}

	/** A part of the list that says how high it is for a width. */
	interface Flowing {

		int getHeightFor(int width);
	}

	/**
	 * @param drawn the size in the design. The icon grows with the text by itself, so it isn't multiplied here
	 * @return one of the icons in {@link SvgIcons#LUCIDE_DIR}, in a colour that follows the theme
	 */
	static Icon icon(String name, double drawn, Function<CanvasPalette, Color> color) {
		return SvgIcons.tinted(SvgIcons.LUCIDE_DIR + name + ".svg", unscaled(PluginSizes.px(drawn)), () -> color.apply(CanvasPalette.current()));
	}

	/** @return the size that FlatLaf makes as large as this one */
	static int unscaled(int size) {
		return Math.round(size / UIScale.getUserScaleFactor());
	}

	static JButton button(String text) {
		JButton button = new JButton(text);
		plain(button);
		return button;
	}

	/** The usual look of a button. */
	static void plain(JButton button) {
		button.putClientProperty("FlatLaf.style", null);
		setMargin(button);
	}

	/** The look of the main choice; not a real default button, which would take Enter from the search field. */
	static void main(JButton button) {
		button.putClientProperty("FlatLaf.style", "background:$Button.default.background;foreground:$Button.default.foreground;"
				+ "borderColor:$Button.default.borderColor;hoverBackground:$Button.default.hoverBackground;font:bold");
		setMargin(button);
	}

	private static void setMargin(JButton button) {
		button.putClientProperty("JButton.minimumWidth", 72);
	}

	static JButton link(String text) {
		JButton link = new JButton(text);
		asLink(link, true);
		return link;
	}

	/** The arrow of the way back, in the colour of a link. */
	static final class Back implements Icon {

		@Override
		public int getIconWidth() {
			return PluginSizes.px(9);
		}

		@Override
		public int getIconHeight() {
			return PluginSizes.px(12);
		}

		@Override
		public void paintIcon(Component c, Graphics g, int x, int y) {
			Graphics2D g2 = (Graphics2D) g.create();
			g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
			g2.translate(x, y);
			double one = PluginSizes.px(100) / 100.0;
			g2.scale(one, one);
			g2.setColor(c.getForeground());
			g2.setStroke(new java.awt.BasicStroke(1.8f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
			g2.drawPolyline(new int[] { 6, 2, 6 }, new int[] { 2, 6, 10 }, 3);
			g2.dispose();
		}
	}

	/** Gives a button the look of a link, or the usual look again. */
	static void asLink(JButton button, boolean isLink) {
		if (isLink == "borderless".equals(button.getClientProperty("JButton.buttonType"))) {
			return;
		}
		button.putClientProperty("JButton.buttonType", isLink ? "borderless" : null);
		if (isLink) {
			button.putClientProperty("FlatLaf.style", "foreground:$Component.linkColor;margin:2,0,2,0");
		} else {
			plain(button);
		}
		button.setCursor(isLink ? java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR) : null);
	}

	/** Fills and outlines a box with round corners, over a whole component. */
	static void box(Graphics g, Component c, Color fill, Color line, double radius) {
		box(g, 0, 0, c.getWidth(), c.getHeight(), fill, line, radius);
	}

	static void box(Graphics g, int x, int y, int width, int height, Color fill, Color line, double radius) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		double arc = 2 * PluginSizes.px(radius);
		RoundRectangle2D shape = new RoundRectangle2D.Double(x + 0.5, y + 0.5, width - 1, height - 1, arc, arc);
		if (fill != null) {
			g2.setColor(fill);
			g2.fill(shape);
		}
		if (line != null) {
			g2.setColor(line);
			g2.draw(shape);
		}
		g2.dispose();
	}

	/** @return the blue of a box with news: a little of the accent over the canvas */
	static Color news() {
		CanvasPalette palette = CanvasPalette.current();
		Color accent = palette.accent();
		Color canvas = palette.canvas();
		double part = palette.isDarkPalette() ? 0.2 : 0.13;
		return new Color(mix(accent.getRed(), canvas.getRed(), part), mix(accent.getGreen(), canvas.getGreen(), part), mix(accent.getBlue(), canvas.getBlue(), part));
	}

	private static int mix(int a, int b, double part) {
		return (int) Math.round(a * part + b * (1 - part));
	}

	/** Puts a component of its preferred size with its right edge and its middle here. */
	static void placeRight(JComponent component, int right, int middle) {
		int width = component.getPreferredSize().width;
		int height = component.getPreferredSize().height;
		component.setBounds(right - width, middle - height / 2, width, height);
	}
}
