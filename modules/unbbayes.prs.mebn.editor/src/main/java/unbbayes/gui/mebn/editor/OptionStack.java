package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.Rectangle;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.util.UIScale;

/** Parts under each other, each as wide as the panel. Texts wrap, and the panel is as high as they need at that width. */
class OptionStack extends JPanel implements Scrollable {

	private static final long serialVersionUID = 1L;

	/** Before a scroll pane has given it a width. */
	private static final int FIRST_WIDTH = 480;

	OptionStack() {
		super(null);
		setOpaque(false);
		addComponentListener(new ComponentAdapter() {
			private int width;

			@Override
			public void componentResized(ComponentEvent e) {
				if (width != getWidth()) { // the texts wrap at other places
					width = getWidth();
					revalidate();
				}
			}
		});
	}

	/** Adds a part below the others, with a space above it and one at its left, in pixels at 100%. */
	void add(JComponent part, int above, int left) {
		add(part, new Insets(above, left, 0, 0));
	}

	@Override
	protected void addImpl(Component part, Object place, int index) {
		((JComponent) part).putClientProperty(OptionStack.class, place);
		super.addImpl(part, null, index);
	}

	/** Puts the parts in their places for a width, if asked, and returns the height they need. */
	private int stack(int width, boolean place) {
		Insets border = getInsets();
		int y = border.top;
		for (Component part : getComponents()) {
			if (!part.isVisible()) {
				continue;
			}
			Insets space = (Insets) ((JComponent) part).getClientProperty(OptionStack.class);
			int left = border.left + UIScale.scale(space.left);
			int room = Math.max(1, width - left - border.right);
			if (part instanceof JTextArea) {
				part.setSize(room, Math.max(1, part.getHeight())); // its height depends on its width
			}
			int height = part instanceof OptionStack ? ((OptionStack) part).stack(room, false) : part.getPreferredSize().height;
			y += UIScale.scale(space.top);
			if (place) {
				part.setBounds(left, y, room, height);
			}
			y += height;
		}
		return y + border.bottom;
	}

	@Override
	public void doLayout() {
		stack(getWidth(), true);
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getWidth() > 0 ? getWidth() : UIScale.scale(FIRST_WIDTH);
		return new Dimension(width, stack(width, false));
	}

	@Override
	public Dimension getPreferredScrollableViewportSize() {
		return getPreferredSize();
	}

	@Override
	public int getScrollableUnitIncrement(Rectangle visible, int orientation, int direction) {
		return UIScale.scale(16);
	}

	@Override
	public int getScrollableBlockIncrement(Rectangle visible, int orientation, int direction) {
		return orientation == SwingConstants.VERTICAL ? visible.height : visible.width;
	}

	@Override
	public boolean getScrollableTracksViewportWidth() {
		return true;
	}

	@Override
	public boolean getScrollableTracksViewportHeight() {
		return false;
	}
}
