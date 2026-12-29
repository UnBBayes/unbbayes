package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.event.MouseEvent;
import java.awt.geom.Path2D;

import javax.accessibility.AccessibleRole;
import javax.swing.Icon;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;
import javax.swing.ToolTipManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * A tool with a shape and a word, for a {@link WordToolBar} (Core 5.0, #2981). There are three kinds: one that stays
 * on ({@link #mode}), one that acts at once ({@link #action}) and one that opens a menu ({@link #menu}).
 * <p>
 * The shape is the caller's, so a plug-in's node type can bring its own. An icon is painted anew every time, so one
 * that takes its colours from {@link CanvasPalette#current()} follows a change of theme.
 * <p>
 * When the bar has no room for the word, the shape stays, and the word is its tooltip. Its accessible name is always
 * the word.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class WordTool extends PartButton {

	private static final long serialVersionUID = 1L;

	/** The space at each side of its content, in pixels at 100%, and when the bar gets narrow. */
	static final int SIDE = 7, SIDE_TIGHT = 4;

	private final JPopupMenu menu;
	private boolean wordShown = true;
	private boolean losesWordFirst;
	private boolean shapeOnly;

	private WordTool(Icon shape, String word, AccessibleRole role, JPopupMenu menu) {
		super(word, shape, 12.5f, SIDE, 5, role);
		this.menu = menu;
		getAccessibleContext().setAccessibleName(word);
		setToolTipText(null);
		if (menu != null) {
			MenuClicks.open(this, () -> {
				menu.show(this, 0, getHeight());
				return menu;
			});
		}
	}

	/** A tool that stays on, such as <i>Select</i>. Put the ones that exclude each other in a {@code ButtonGroup}. */
	public static WordTool mode(Icon shape, String word) {
		return new WordTool(shape, word, AccessibleRole.TOGGLE_BUTTON, null);
	}

	/** A tool that acts at once, such as <i>Delete</i>. */
	public static WordTool action(Icon shape, String word) {
		return new WordTool(shape, word, AccessibleRole.PUSH_BUTTON, null);
	}

	/**
	 * A tool that opens a menu, such as <i>More nodes</i>. A small arrow after the word says so.
	 * Opening the menu doesn't turn the tool on. While something from the menu is the active tool, the window turns this
	 * one on with {@code setSelected(true)}, and the others in its {@code ButtonGroup} go off.
	 *
	 * @param shape its shape, or null; without one, its word always shows
	 */
	public static WordTool menu(Icon shape, String word, JPopupMenu menu) {
		if (menu == null) {
			throw new IllegalArgumentException("no menu");
		}
		return new WordTool(shape, word, AccessibleRole.PUSH_BUTTON, menu);
	}

	/** @param first whether its word is the first to go when the bar gets narrow, as <i>Delete</i>'s is */
	public void setLosesWordFirst(boolean first) {
		losesWordFirst = first;
	}

	/** @return whether its word is the first to go */
	public boolean losesWordFirst() {
		return losesWordFirst;
	}

	/**
	 * Never shows its word, however wide the bar is, nor the arrow of its menu. The word stays its tooltip and its name.
	 * @return this tool
	 */
	WordTool shapeOnly() {
		shapeOnly = getIcon() != null;
		setWordShown(false);
		return this;
	}

	/** Shows the word, or only the shape. The bar decides it from the room it has. */
	void setWordShown(boolean shown) {
		shown = shown && !shapeOnly || getIcon() == null;
		if (wordShown != shown) {
			wordShown = shown;
			repaint();
		}
	}

	/** @return whether the word shows beside the shape */
	public boolean isWordShown() {
		return wordShown;
	}

	@Override
	String shownWord() {
		return wordShown ? getText() : null;
	}

	/** @return its size with the word or with the shape alone, and with this space at each side, whatever it shows now */
	Dimension size(boolean withWord, int side) {
		Dimension size = sizeWith(withWord && !shapeOnly || getIcon() == null ? getText() : null);
		size.width += widthWith(side) - getPreferredSize().width;
		return size;
	}

	@Override
	int widthAfter() {
		return menu == null || shapeOnly ? 0 : UIScale.scale(12); // the arrow and its gap
	}

	/** @param text more than the word, such as why the tool is off; null for the word alone */
	@Override
	public void setToolTipText(String text) {
		super.setToolTipText(text);
		ToolTipManager.sharedInstance().registerComponent(this); // null ends it, and the word would have no tooltip
	}

	/** The tool's own tooltip if it has one, after the word when only the shape shows. */
	@Override
	public String getToolTipText(MouseEvent event) {
		String own = getToolTipText();
		if (own == null || own.isEmpty()) {
			return wordShown ? null : getText();
		}
		return wordShown || own.startsWith(getText()) ? own : getText() + ": " + own;
	}

	/** Its menu isn't in the window's tree of components, so it changes its theme with the tool. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (menu != null) { // null while the constructor calls this
			SwingUtilities.updateComponentTreeUI(menu);
		}
	}

	@Override
	void paintState(Graphics2D g, CanvasPalette palette) {
		if (isSelected()) {
			paintBox(g, palette.selectionFill(), palette.accent(), 8);
		} else if (isHovered()) {
			paintBox(g, palette.canvas(), null, 8);
		}
	}

	@Override
	Color wordColor(CanvasPalette palette) {
		return palette.text();
	}

	/** Draws the arrow of a tool that opens a menu. */
	@Override
	void paintAfter(Graphics2D g, CanvasPalette palette) {
		if (menu == null || shapeOnly) {
			return;
		}
		paintArrow(g, palette, getWidth() - getInsets().right, getHeight() / 2f);
	}

	/** Draws the small arrow that says "opens a menu", 7 px wide at 100%, with its right end and its middle here. */
	public static void paintArrow(Graphics2D g, CanvasPalette palette, float right, float middle) {
		g.setColor(palette.text());
		g.setStroke(new BasicStroke(UIScale.scale(1.4f)));
		float half = UIScale.scale(3.5f);
		Path2D arrow = new Path2D.Float();
		arrow.moveTo(right - 2 * half, middle - half / 2);
		arrow.lineTo(right - half, middle + half / 2);
		arrow.lineTo(right, middle - half / 2);
		g.draw(arrow);
	}
}
