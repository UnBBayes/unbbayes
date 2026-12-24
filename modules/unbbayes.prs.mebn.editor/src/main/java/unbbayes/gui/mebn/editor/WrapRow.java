package unbbayes.gui.mebn.editor;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.JPanel;

import com.formdev.flatlaf.util.UIScale;

/** Small parts beside each other that go on in the next line, like words. It is as high as they need at its width. */
class WrapRow extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int GAP = 6;

	/** Between the parts of a line; the lines are always as far apart. */
	private final int gap;

	WrapRow() {
		this(GAP);
	}

	/** @param gap the space between the parts of a line, at 100% */
	WrapRow(int gap) {
		super(null);
		this.gap = gap;
		setOpaque(false);
		addComponentListener(new ComponentAdapter() {
			private int width;

			@Override
			public void componentResized(ComponentEvent e) {
				if (width != getWidth()) { // the lines break at other places
					width = getWidth();
					revalidate();
				}
			}
		});
	}

	/** Puts the parts in their places, if asked, and returns the height they need. A lower part stands in the middle of its line. */
	private int wrap(int width, boolean place) {
		int beside = UIScale.scale(gap), below = UIScale.scale(GAP), x = 0, y = 0, high = 0, first = 0;
		for (int i = 0; i < getComponentCount(); i++) {
			Component part = getComponent(i);
			Dimension size = part.getPreferredSize();
			if (x > 0 && x + size.width > width) {
				centre(first, i, y, high, place);
				x = 0;
				y += high + below;
				high = 0;
				first = i;
			}
			if (place) {
				part.setBounds(x, y, Math.min(size.width, Math.max(1, width)), size.height);
			}
			x += size.width + beside;
			high = Math.max(high, size.height);
		}
		centre(first, getComponentCount(), y, high, place);
		return y + high;
	}

	private void centre(int from, int to, int y, int high, boolean place) {
		for (int i = from; place && i < to; i++) {
			Component part = getComponent(i);
			part.setLocation(part.getX(), y + (high - part.getHeight()) / 2);
		}
	}

	@Override
	public void doLayout() {
		wrap(getWidth(), true);
	}

	@Override
	public Dimension getPreferredSize() {
		int width = getWidth() > 0 ? getWidth() : UIScale.scale(240);
		return new Dimension(width, wrap(width, false));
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
