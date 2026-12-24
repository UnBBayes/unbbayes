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

	WrapRow() {
		super(null);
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

	/** Puts the parts in their places, if asked, and returns the height they need. */
	private int wrap(int width, boolean place) {
		int gap = UIScale.scale(GAP), x = 0, y = 0, line = 0;
		for (Component part : getComponents()) {
			Dimension size = part.getPreferredSize();
			if (x > 0 && x + size.width > width) {
				x = 0;
				y += line + gap;
				line = 0;
			}
			if (place) {
				part.setBounds(x, y, Math.min(size.width, Math.max(1, width)), size.height);
			}
			x += size.width + gap;
			line = Math.max(line, size.height);
		}
		return y + line;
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
