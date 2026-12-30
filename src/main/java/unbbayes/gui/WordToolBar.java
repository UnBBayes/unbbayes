package unbbayes.gui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Insets;
import java.awt.LayoutManager;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.BorderFactory;
import javax.swing.JComponent;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * The bar above the canvas with the tools that have a word (Core 5.0, #2981). When the words don't fit, the tools first get
 * less space around them. Then the ones that may go first lose their words ({@link WordTool#setLosesWordFirst}), and then the
 * others; the tool that is on keeps its word as long as that one fits. It goes by the measured width, so it is right in any
 * language and at any text size.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class WordToolBar extends PartRow {

	private static final long serialVersionUID = 1L;

	/** Which words show. In all but the first there is less space around the tools. */
	private static final int ALL = 0, ALL_TIGHT = 1, WITHOUT_THE_FIRST_TO_GO = 2, THE_ACTIVE_ONE = 3, NONE = 4;
	/** The space between two tools, in pixels at 100%. */
	private static final int BETWEEN = 2;

	private boolean ready;
	/** In a bar narrower than this, in pixels at 100%, no word shows, also where the words would fit; 0 for never. */
	private int wordsFrom;

	/** @param accessibleName what a screen reader calls the bar, such as "Tools" */
	public WordToolBar(String accessibleName) {
		super(null);
		setLayout(new WordsThatFit());
		getAccessibleContext().setAccessibleName(accessibleName);
		ready = true;
		applyTheme();
	}

	/** Adds a tool at the end, and returns it. */
	public WordTool addTool(WordTool tool) {
		add(tool);
		tool.addItemListener(e -> revalidate()); // the one that is on may keep its word when the others have none
		return tool;
	}

	/** Adds a thin line between two groups of tools. */
	public void addDivider() {
		add(new Divider());
	}

	/** Sends what is added after this to the right end of the bar. */
	public void addSpace() {
		add(new Space());
	}

	/** Below this width, in pixels at 100%, the tools show their pictures only. The words stay as tooltips and accessible names. */
	void setWordsFrom(int width) {
		wordsFrom = width;
		revalidate();
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (ready) { // false while JPanel's constructor calls this
			applyTheme();
		}
	}

	private void applyTheme() {
		setBackground(CanvasPalette.current().nodeFill());
		int room = UIScale.scale(ROOM);
		int sides = UIScale.scale(8);
		setBorder(BorderFactory.createEmptyBorder(room, sides, room, sides));
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJPanel() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.TOOL_BAR;
				}
			};
		}
		return accessibleContext;
	}

	private static boolean withWord(WordTool tool, int words) {
		return words <= ALL_TIGHT || words == WITHOUT_THE_FIRST_TO_GO && !tool.losesWordFirst()
				|| words <= THE_ACTIVE_ONE && tool.isSelected();
	}

	private static int side(int words) {
		return words == ALL ? WordTool.SIDE : WordTool.SIDE_TIGHT;
	}

	private static Dimension size(Component c, int words) {
		return c instanceof WordTool ? ((WordTool) c).size(withWord((WordTool) c, words), side(words)) : c.getPreferredSize();
	}

	/** Places the tools in a row, with the words there is room for. */
	private static class WordsThatFit implements LayoutManager {

		private static Dimension sizeOf(Container bar, int words) {
			Insets in = bar.getInsets();
			int width = 0;
			int height = 0;
			for (Component c : bar.getComponents()) {
				if (c.isVisible()) {
					Dimension size = size(c, words);
					width += size.width + (width == 0 ? 0 : UIScale.scale(BETWEEN));
					height = Math.max(height, size.height);
				}
			}
			return new Dimension(width + in.left + in.right, height + in.top + in.bottom);
		}

		@Override
		public Dimension preferredLayoutSize(Container bar) {
			return sizeOf(bar, ALL);
		}

		@Override
		public Dimension minimumLayoutSize(Container bar) {
			return sizeOf(bar, NONE);
		}

		@Override
		public void layoutContainer(Container bar) {
			int words = bar.getWidth() < UIScale.scale(((WordToolBar) bar).wordsFrom) ? NONE : ALL;
			while (words < NONE && sizeOf(bar, words).width > bar.getWidth()) {
				words++;
			}
			Insets in = bar.getInsets();
			int free = Math.max(0, bar.getWidth() - sizeOf(bar, words).width);
			int x = in.left;
			int height = bar.getHeight() - in.top - in.bottom;
			for (Component c : bar.getComponents()) {
				if (!c.isVisible()) {
					continue;
				}
				Dimension size = size(c, words);
				if (c instanceof WordTool) {
					((WordTool) c).setWordShown(withWord((WordTool) c, words));
					((WordTool) c).setSide(side(words));
				}
				if (c instanceof Space) {
					size.width += free;
					free = 0;
				}
				c.setBounds(x, in.top + (height - size.height) / 2, size.width, size.height);
				x += size.width + UIScale.scale(BETWEEN);
			}
		}

		@Override
		public void addLayoutComponent(String name, Component c) {
			// the bar's own list is enough
		}

		@Override
		public void removeLayoutComponent(Component c) {
			// the bar's own list is enough
		}
	}

	/** A thin line, 20 px tall. */
	private static class Divider extends JComponent {

		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			return UIScale.scale(new Dimension(5, 20));
		}

		@Override
		protected void paintComponent(Graphics g) {
			g.setColor(CanvasPalette.current().divider());
			int width = Math.max(1, UIScale.scale(1));
			g.fillRect((getWidth() - width) / 2, 0, width, getHeight());
		}
	}

	/** What takes the room that is left. */
	private static class Space extends JComponent {

		private static final long serialVersionUID = 1L;

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(0, 0);
		}
	}
}
