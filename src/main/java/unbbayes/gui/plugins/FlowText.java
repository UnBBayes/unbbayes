package unbbayes.gui.plugins;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

import unbbayes.draw.CanvasPalette;

/**
 * Plain text that wraps between words, with parts in other fonts and colours, such as <b>Learning</b> 2.0.0 → <b>2.1.0</b>. Unlike a label,
 * it says how high it is for a width, and no text in it is ever read as HTML. The colours are asked for at each painting, so it follows a
 * change of the theme.
 */
class FlowText extends JComponent implements PluginLook.Flowing {

	private static final long serialVersionUID = 1L;

	private static final class Part {

		private final String text;
		private final float size;
		private final boolean bold;
		private final Function<CanvasPalette, Color> color;
		private final int gap;

		private Part(String text, float size, boolean bold, Function<CanvasPalette, Color> color, int gap) {
			this.text = text;
			this.size = size;
			this.bold = bold;
			this.color = color;
			this.gap = gap;
		}
	}

	/** One word where it stands. */
	private static final class Word {

		private final Part part;
		private final String text;
		private final int x;
		private int baseline;

		private Word(Part part, String text, int x) {
			this.part = part;
			this.text = text;
			this.x = x;
		}
	}

	private static final Part NEW_LINE = new Part("", 0, false, null, 0);

	private final transient List<Part> parts = new ArrayList<Part>();

	FlowText() {
		setOpaque(false);
	}

	void clear() {
		parts.clear();
		repaint();
	}

	/**
	 * @param size of the text, for the usual size of 13
	 * @param gap before it, in the same measure; 0 for the space between two words
	 */
	FlowText add(String text, float size, boolean bold, Function<CanvasPalette, Color> color, int gap) {
		if (text != null && !text.isEmpty()) {
			parts.add(new Part(text, size, bold, color, gap));
		}
		revalidate();
		repaint();
		return this;
	}

	/** What comes next begins a new line. */
	void newLine() {
		if (!parts.isEmpty()) {
			parts.add(NEW_LINE);
		}
	}

	boolean isEmpty() {
		return parts.isEmpty();
	}

	/** @return all of it, as a screen reader says it */
	String getText() {
		StringBuilder all = new StringBuilder();
		for (Part each : parts) {
			if (each != NEW_LINE) {
				all.append(all.length() == 0 ? "" : " ").append(each.text);
			}
		}
		return all.toString();
	}

	private FontMetrics metrics(Part part) {
		return getFontMetrics(PluginSizes.font(part.size, part.bold ? Font.BOLD : Font.PLAIN));
	}

	/** The line that is being filled. */
	private static final class Row {

		private final List<Word> words = new ArrayList<Word>();
		private int x;
		private int ascent;
		private int height;

		/** Ends it at this height. @return where the next one begins */
		private int end(int y) {
			for (Word each : words) {
				each.baseline = y + ascent;
			}
			return y + height;
		}
	}

	/** Puts the words in lines. @return the height */
	private int lines(int width, List<Word> into) {
		int y = 0;
		Row row = new Row();
		for (Part part : parts) {
			if (part == NEW_LINE) {
				y = row.end(y);
				row = new Row();
				continue;
			}
			FontMetrics metrics = metrics(part);
			boolean first = true;
			for (String word : part.text.split(" ")) {
				int gap = row.x == 0 ? 0 : first && part.gap > 0 ? PluginSizes.px(part.gap) : metrics.charWidth(' ');
				first = false;
				if (row.x > 0 && row.x + gap + metrics.stringWidth(word) > width) {
					y = row.end(y);
					row = new Row();
					gap = 0;
				}
				Word one = new Word(part, word, row.x + gap);
				row.words.add(one);
				into.add(one);
				row.x += gap + metrics.stringWidth(word);
				row.ascent = Math.max(row.ascent, metrics.getAscent());
				row.height = Math.max(row.height, metrics.getHeight());
			}
		}
		return row.end(y);
	}

	@Override
	public int getHeightFor(int width) {
		return lines(width, new ArrayList<Word>());
	}

	/** @return the size without wrapping, unless another one was set */
	@Override
	public Dimension getPreferredSize() {
		if (isPreferredSizeSet()) {
			return super.getPreferredSize();
		}
		List<Word> words = new ArrayList<Word>();
		int height = lines(Integer.MAX_VALUE / 2, words);
		int width = 0;
		for (Word each : words) {
			width = Math.max(width, each.x + metrics(each.part).stringWidth(each.text) + 1);
		}
		return new Dimension(width, height);
	}

	@Override
	protected void paintComponent(Graphics g) {
		Graphics2D g2 = (Graphics2D) g.create();
		Object hints = java.awt.Toolkit.getDefaultToolkit().getDesktopProperty("awt.font.desktophints");
		if (hints instanceof java.util.Map) {
			g2.addRenderingHints((java.util.Map<?, ?>) hints);
		} else {
			g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
		}
		List<Word> words = new ArrayList<Word>();
		lines(getWidth(), words);
		for (Word each : words) {
			g2.setFont(metrics(each.part).getFont());
			g2.setColor(each.part.color.apply(CanvasPalette.current()));
			g2.drawString(each.text, each.x, each.baseline);
		}
		g2.dispose();
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.LABEL;
				}

				@Override
				public String getAccessibleName() {
					return getText();
				}
			};
		}
		return accessibleContext;
	}
}
