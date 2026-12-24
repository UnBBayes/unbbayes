package unbbayes.gui.mebn.extension.prowl2;

import javax.swing.BorderFactory;
import javax.swing.JTextArea;
import javax.swing.UIManager;

import unbbayes.draw.CanvasPalette;

/** A line of help in the colour of muted text, also after a change of theme. It wraps, and Tab skips it. */
final class Muted extends JTextArea {

	private static final long serialVersionUID = 1L;

	private Muted(String text) {
		super(text);
		setLineWrap(true);
		setWrapStyleWord(true);
		setEditable(false);
		setFocusable(false);
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder());
	}

	static Muted wrapped(String text) {
		return new Muted(text);
	}

	@Override
	public void updateUI() {
		super.updateUI();
		setFont(UIManager.getFont("Label.font"));
		setForeground(CanvasPalette.current().mutedText());
	}
}
