package unbbayes.gui;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JTextPane;
import javax.swing.text.SimpleAttributeSet;
import javax.swing.text.StyleConstants;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * A text of several lines for a {@link SidePanel} (#2989), with one part in bold if it needs one. A name in it is text, whatever is in it.
 * It is as high as its lines need at the width of its parent.
 */
final class WrappedText extends JTextPane {

	private static final long serialVersionUID = 1L;

	private final boolean muted;
	private String before = "", bold = "", after = "";

	/** @param muted whether it is written smaller and in the colour of a hint */
	WrappedText(boolean muted) {
		this.muted = muted;
		setEditable(false);
		setFocusable(false);
		write();
	}

	void setWords(String words) {
		setWords(words, "", "");
	}

	void setWords(String before, String bold, String after) {
		if (!before.equals(this.before) || !bold.equals(this.bold) || !after.equals(this.after)) {
			this.before = before;
			this.bold = bold;
			this.after = after;
			write();
		}
	}

	private void write() {
		setOpaque(false);
		setBorder(BorderFactory.createEmptyBorder()); // with none, a change of the theme would put its own
		setMargin(null);
		setCursor(null);
		CanvasPalette palette = CanvasPalette.current();
		Color color = muted ? palette.mutedText() : palette.text();
		setText("");
		add(before, Font.PLAIN, color);
		add(bold, Font.BOLD, color);
		add(after, Font.PLAIN, color);
		revalidate();
		repaint();
	}

	private void add(String part, int style, Color color) {
		Font font = PartButton.font(style, muted ? 12 : 13);
		SimpleAttributeSet look = new SimpleAttributeSet();
		StyleConstants.setFontFamily(look, font.getFamily());
		StyleConstants.setFontSize(look, font.getSize());
		StyleConstants.setBold(look, style == Font.BOLD);
		StyleConstants.setForeground(look, color);
		try {
			getStyledDocument().insertString(getStyledDocument().getLength(), part, look);
		} catch (javax.swing.text.BadLocationException e) {
			throw new IllegalStateException(e); // the end of a document is a place in it
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (before != null) { // null while the constructor of the superclass calls this
			write();
		}
	}

	@Override
	public Dimension getPreferredSize() {
		int width = UIScale.scale(200); // until it has a place
		if (getParent() != null && getParent().getWidth() > 0) {
			Insets sides = getParent().getInsets();
			width = getParent().getWidth() - sides.left - sides.right;
		}
		if (getWidth() != width) {
			setSize(width, Short.MAX_VALUE); // the height of a wrapped text depends on its width
		}
		return new Dimension(width, super.getPreferredSize().height);
	}

	@Override
	public Dimension getMinimumSize() {
		return new Dimension(0, getPreferredSize().height);
	}

	@Override
	public Dimension getMaximumSize() {
		return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
	}
}
