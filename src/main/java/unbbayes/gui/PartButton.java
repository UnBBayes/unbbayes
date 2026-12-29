package unbbayes.gui;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.geom.RoundRectangle2D;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.ButtonGroup;
import javax.swing.DefaultButtonModel;
import javax.swing.Icon;
import javax.swing.JToggleButton;
import javax.swing.JToolTip;
import javax.swing.UIManager;

import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * What the buttons of the new editors' parts have in common (#2981): a shape, a word or both, drawn in the palette's
 * colours. Selected, the word is bold; its width is always the bold one's, so nothing moves when it is chosen.
 * <p>
 * A click doesn't take the keyboard's focus, which stays on the canvas. The focus outline is painted by the
 * {@link PartRow} around the button, because it stands outside it.
 */
abstract class PartButton extends JToggleButton {

	private static final long serialVersionUID = 1L;

	/** How much of a part that is off still shows. */
	private static final float DISABLED_OPACITY = 0.42f;

	private final AccessibleRole role;
	private final float fontSize;
	private int side;
	private final int above;
	private boolean focused;

	/**
	 * @param side  the space at each side of the content, in pixels at 100%
	 * @param above the space above and below it
	 * @param role  what a screen reader calls it
	 */
	PartButton(String word, Icon shape, float fontSize, int side, int above, AccessibleRole role) {
		super(word, shape);
		this.fontSize = fontSize;
		this.side = side;
		this.above = above;
		this.role = role;
		putClientProperty("html.disable", true); // a plug-in's word is shown as it is
		setOpaque(false);
		setContentAreaFilled(false);
		setBorderPainted(false);
		setFocusPainted(false);
		setRolloverEnabled(true);
		setRequestFocusEnabled(false); // with the mouse; Tab still gets here
		if (role == AccessibleRole.PUSH_BUTTON) {
			setModel(new ActionModel());
		}
		addFocusListener(new FocusListener() {
			@Override
			public void focusGained(FocusEvent e) {
				setFocused(true);
			}

			@Override
			public void focusLost(FocusEvent e) {
				setFocused(false);
			}
		});
		applyTheme();
	}

	private void setFocused(boolean value) {
		focused = value;
		if (getParent() != null) {
			getParent().repaint();
		}
	}

	/** @return whether the keyboard's focus is here, so that the row paints its outline */
	boolean isFocused() {
		return focused;
	}

	/** Paints what is behind the content: the fill and the line of the state it is in. */
	abstract void paintState(Graphics2D g, CanvasPalette palette);

	/** @return the colour of the word */
	abstract Color wordColor(CanvasPalette palette);

	/** @return the word as it is drawn now; null or empty for none */
	String shownWord() {
		return getText();
	}

	/** @return the space between the shape and the word, in pixels at 100% */
	int gap() {
		return 6;
	}

	/** @return the width kept free at the right of the content, in pixels, for what {@link #paintAfter} draws */
	int widthAfter() {
		return 0;
	}

	/** Draws something at the right of the content; nothing here. */
	void paintAfter(Graphics2D g, CanvasPalette palette) {
	}

	/** Changes the space at each side of the content, in pixels at 100%. */
	void setSide(int side) {
		if (this.side != side) {
			this.side = side;
			applyTheme();
		}
	}

	/** @return its width with this space at each side, in pixels at 100%; it changes nothing */
	int widthWith(int otherSide) {
		return getPreferredSize().width + 2 * (UIScale.scale(otherSide) - UIScale.scale(side));
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (role != null) { // null while the constructor above calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		setFont(font(Font.PLAIN, fontSize));
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(above), UIScale.scale(side), UIScale.scale(above),
				UIScale.scale(side)));
	}

	/** @return the theme's font for words, in this size at 100% */
	static Font font(int style, float size) {
		Font base = UIManager.getFont("Label.font");
		return (base == null ? new javax.swing.JLabel().getFont() : base).deriveFont(style, UIScale.scale(size));
	}

	@Override
	public Dimension getPreferredSize() {
		return sizeWith(shownWord());
	}

	/** @return the measures of a word that isn't bold, as it is drawn: on macOS a derived font can be wider than the one it comes from */
	FontMetrics drawnMetrics() {
		return getFontMetrics(getFont().deriveFont(Font.PLAIN));
	}

	/** @return the size with this word, or with the shape alone if it is null */
	Dimension sizeWith(String word) {
		int width = 2 * UIScale.scale(side) + widthAfter();
		FontMetrics bold = getFontMetrics(getFont().deriveFont(Font.BOLD));
		FontMetrics plain = getFontMetrics(getFont());
		int height = Math.max(bold.getHeight(), plain.getHeight()); // the same without a word
		if (getIcon() != null) {
			width += getIcon().getIconWidth();
			height = Math.max(height, getIcon().getIconHeight());
		}
		if (word != null && !word.isEmpty()) {
			width += Math.max(bold.stringWidth(word), plain.stringWidth(word))
					+ (getIcon() == null ? 0 : UIScale.scale(gap()));
		}
		return new Dimension(width, height + 2 * UIScale.scale(above));
	}

	@Override
	public Dimension getMinimumSize() {
		return getPreferredSize();
	}

	@Override
	public Dimension getMaximumSize() {
		return getPreferredSize();
	}

	@Override
	protected void paintComponent(Graphics g0) {
		CanvasPalette palette = CanvasPalette.current();
		Graphics2D g = (Graphics2D) g0.create();
		if (!isEnabled()) {
			g.setComposite(AlphaComposite.SrcOver.derive(DISABLED_OPACITY));
		}
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); // whole lines
		paintState(g, palette);
		String word = shownWord();
		boolean hasWord = word != null && !word.isEmpty();
		g.setFont(getFont().deriveFont(isSelected() ? Font.BOLD : Font.PLAIN));
		FontMetrics metrics = g.getFontMetrics();
		Icon shape = getIcon();
		int wordWidth = hasWord ? metrics.stringWidth(word) : 0;
		int shapeWidth = shape == null ? 0 : shape.getIconWidth() + (hasWord ? UIScale.scale(gap()) : 0);
		// a shape keeps its place at the left when the word turns bold; a word alone is in the middle
		int x = shape != null && hasWord ? getInsets().left : (getWidth() - widthAfter() - shapeWidth - wordWidth) / 2;
		if (shape != null) {
			shape.paintIcon(this, g, x, (getHeight() - shape.getIconHeight()) / 2);
		}
		if (hasWord) {
			g.setColor(wordColor(palette));
			FlatUIUtils.drawString(this, g, word, x + shapeWidth,
					(getHeight() - metrics.getHeight()) / 2 + metrics.getAscent());
		}
		paintAfter(g, palette);
		g.dispose();
	}

	/** Fills and outlines a rounded box as large as the button; null for no fill or no line. */
	void paintBox(Graphics2D g, Color fill, Color line, int radius) {
		float width = UIScale.scale(1f);
		float arc = UIScale.scale(2f * radius);
		RoundRectangle2D box = new RoundRectangle2D.Float(width / 2, width / 2, getWidth() - width,
				getHeight() - width, arc, arc);
		if (fill != null) {
			g.setColor(fill);
			g.fill(box);
		}
		if (line != null) {
			g.setColor(line);
			g.setStroke(new java.awt.BasicStroke(width));
			g.draw(box);
		}
	}

	/** @return whether the pointer is over it and it can be used */
	boolean isHovered() {
		return isEnabled() && getModel().isRollover();
	}

	/** A click acts and doesn't leave the button on. The program can turn it on, and its group then turns the others off. */
	private static class ActionModel extends DefaultButtonModel {

		private static final long serialVersionUID = 1L;

		@Override
		public void setSelected(boolean selected) {
			ButtonGroup group = getGroup();
			if (group != null) {
				group.setSelected(this, selected);
				selected = group.isSelected(this);
			}
			super.setSelected(selected);
		}
	}

	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", true);
		return tip;
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJToggleButton() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return role;
				}
			};
		}
		return accessibleContext;
	}
}
