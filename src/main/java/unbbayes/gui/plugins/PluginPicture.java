package unbbayes.gui.plugins;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.HashMap;
import java.util.Map;

import javax.swing.Icon;

import com.formdev.flatlaf.extras.FlatSVGIcon;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/** The small picture of a plug-in, for the light and the dark theme; the plain one if it has none. */
final class PluginPicture implements Icon {

	/** As drawn: five to four. */
	static final int WIDTH = 40;
	static final int HEIGHT = 32;

	private static final Map<String, Icon> LOADED = new HashMap<String, Icon>();

	private final String id;
	/** of a card, it is a little larger */
	private final double larger;

	PluginPicture(String id, double larger) {
		this.id = id;
		this.larger = larger;
	}

	@Override
	public int getIconWidth() {
		return PluginSizes.px(WIDTH * larger);
	}

	@Override
	public int getIconHeight() {
		return PluginSizes.px(HEIGHT * larger);
	}

	/** An icon grows with FlatLaf's factor when it is painted. So one that was made for another text size must not be used again. */
	private static String getSizeNow(int size) {
		return size + "@" + UIScale.getUserScaleFactor();
	}

	/** @return null if there is none */
	private Icon load(boolean dark) {
		String file = "unbbayes/plugin-pages/" + id + "/icon-" + (dark ? "dark" : "light") + ".svg";
		return LOADED.computeIfAbsent(file + getSizeNow(getIconWidth()), key -> PluginPicture.class.getClassLoader().getResource(file) == null ? null
				: new FlatSVGIcon(file, PluginLook.unscaled(getIconWidth()), PluginLook.unscaled(getIconHeight()), PluginPicture.class.getClassLoader()));
	}

	@Override
	public void paintIcon(Component c, Graphics g, int x, int y) {
		CanvasPalette palette = CanvasPalette.current();
		Icon own = load(palette.isDarkPalette());
		if (own != null) {
			own.paintIcon(c, g, x, y);
			return;
		}
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		int arc = PluginSizes.px(8);
		g2.setColor(palette.nodeFill());
		g2.fillRoundRect(x, y, getIconWidth() - 1, getIconHeight() - 1, arc, arc);
		g2.setColor(palette.mutedText());
		g2.setStroke(new BasicStroke(1, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] { 3, 2 }, 0));
		g2.drawRoundRect(x, y, getIconWidth() - 1, getIconHeight() - 1, arc, arc);
		g2.dispose();
		Icon plain = LOADED.computeIfAbsent("plain" + getSizeNow(PluginSizes.px(18 * larger)), key -> PluginLook.icon("puzzle", 18 * larger, CanvasPalette::mutedText));
		plain.paintIcon(c, g, x + (getIconWidth() - plain.getIconWidth()) / 2, y + (getIconHeight() - plain.getIconHeight()) / 2);
	}
}
