package unbbayes.gui.mebn.editor;

import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JTextArea;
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
		area.setBorder(null);
		return area;
	}

	/** Gives a text its size and colour. */
	static void theme(java.awt.Component text, int style, float bigger, boolean muted) {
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
