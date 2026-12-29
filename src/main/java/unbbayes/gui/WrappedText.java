package unbbayes.gui;

import java.util.Arrays;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;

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
	/** The parts of the text: every second one is in bold. */
	private String[] parts = {""};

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
		setParts(before, bold, after);
	}

	/** @param text with the parts in bold between two {@link DecisionWords#BOLD} marks */
	void setMarked(String text) {
		setParts(text.split(String.valueOf(DecisionWords.BOLD), -1));
	}

	private void setParts(String... parts) {
		if (!Arrays.equals(parts, this.parts)) {
			this.parts = parts;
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
		for (int i = 0; i < parts.length; i++) {
			add(parts[i], i % 2 == 0 ? Font.PLAIN : Font.BOLD, color);
		}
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

	/**
	 * The true widths of the letters. Swing measures in whole pixels at 100%, but on Linux a screen at 150% or 200% gets letters that are
	 * wider or narrower than that, and then the bold part covers the space before it.
	 */
	@Override
	public FontMetrics getFontMetrics(Font font) {
		return trueMetrics(font);
	}

	static FontMetrics trueMetrics(Font font) {
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try {
			g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
			g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			return g.getFontMetrics(font);
		} finally {
			g.dispose();
		}
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D own = (Graphics2D) g.create();
		try {
			own.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
			super.paintComponent(own);
		} finally {
			own.dispose();
		}
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (parts != null) { // null while the constructor of the superclass calls this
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
