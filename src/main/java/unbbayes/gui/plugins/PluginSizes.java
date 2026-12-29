package unbbayes.gui.plugins;

import java.awt.Font;

import javax.swing.UIManager;

/** The sizes of the plug-in manager's window. The design is drawn for text of 13 points; with larger text everything grows with it. */
final class PluginSizes {

	private static final float DRAWN_FOR = 13;

	private PluginSizes() {
	}

	private static Font base() {
		Font font = UIManager.getFont("Label.font");
		return font == null ? new Font(Font.DIALOG, Font.PLAIN, 13) : font;
	}

	/** @return how much larger than in the design; never smaller */
	static float scale() {
		return Math.max(1, base().getSize2D() / DRAWN_FOR);
	}

	static int px(double drawn) {
		return Math.round((float) (drawn * scale()));
	}

	static Font font(float drawn, int style) {
		return base().deriveFont(style, drawn * scale());
	}
}
