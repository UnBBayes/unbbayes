package unbbayes.gui;

import java.awt.Dimension;
import java.awt.Rectangle;
import java.util.function.Supplier;

import javax.swing.JComponent;
import javax.swing.JScrollPane;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

/**
 * A canvas that scrolls under its zoom buttons (#2983): they stand still at the bottom right. It is a scroll pane like the
 * one of today's window, because plug-ins get it from {@link NetworkWindow#getJspGraph()}.
 */
final class CanvasScrollPane extends JScrollPane {

	private static final long serialVersionUID = 1L;

	/** Between the buttons and the edges of the canvas, in pixels at 100%. */
	private static final int GAP = 16;
	/** With less room than this beside the zoom buttons, the keys don't show. */
	private static final int NARROWEST_KEYS = 160;

	private final ZoomBox zoom;

	/** What stands in the middle of the canvas, see {@link #setMiddle(JComponent)}. */
	private JComponent middle;

	/** The box with the keys, see {@link #setKeys}; null where there is none. */
	private KeysLine keys;
	/** The focused card, in the coordinates of the canvas, or null. */
	private Supplier<Rectangle> focused;

	CanvasScrollPane(JViewport viewport, ZoomBox zoom) {
		super(viewport);
		this.zoom = zoom;
		add(zoom, 0);
	}

	/**
	 * Puts the box with the keys at the bottom left of the canvas, beside the zoom buttons (#2994). Where it would cover the
	 * focused card, it stands at the top left, and where it would cover it there too, it doesn't show.
	 *
	 * @param focused the focused card, in the coordinates of the canvas, or null for none
	 */
	void setKeys(KeysLine keys, Supplier<Rectangle> focused) {
		this.keys = keys;
		this.focused = focused;
		add(keys, 0);
		getViewport().addChangeListener(e -> {
			if (keys.isListing()) {
				revalidate(); // the card may have scrolled under it
			}
		});
	}

	/** Puts a component in the middle of the canvas, under the zoom buttons, or takes it away with null. */
	void setMiddle(JComponent component) {
		if (component == middle) {
			return;
		}
		if (middle != null) {
			remove(middle);
		}
		middle = component;
		if (middle != null) {
			add(middle, 1);
		}
		revalidate();
		repaint();
	}

	/** @return what stands in the middle of the canvas, or null */
	JComponent getMiddle() {
		return middle;
	}

	@Override
	public void doLayout() {
		super.doLayout();
		if (zoom != null) {
			Rectangle canvas = getViewport().getBounds();
			Dimension size = zoom.getPreferredSize();
			int gap = UIScale.scale(GAP);
			// in a canvas too small for it, it would cover the network
			zoom.setVisible(canvas.width >= size.width + 2 * gap && canvas.height >= size.height + 2 * gap);
			zoom.setBounds(canvas.x + canvas.width - size.width - gap, canvas.y + canvas.height - size.height - gap,
					size.width, size.height);
			if (keys != null) {
				layoutKeys(canvas, gap);
			}
			if (middle != null) {
				Dimension wanted = middle.getPreferredSize();
				middle.setVisible(canvas.width >= wanted.width && canvas.height >= wanted.height);
				middle.setBounds(canvas.x + (canvas.width - wanted.width) / 2, canvas.y + (canvas.height - wanted.height) / 2,
						wanted.width, wanted.height);
				// where both don't fit, an empty canvas needs no zoom
				zoom.setVisible(zoom.isVisible() && !(middle.isVisible() && middle.getBounds().intersects(zoom.getBounds())));
			}
		}
	}

	private void layoutKeys(Rectangle canvas, int gap) {
		int left = canvas.x + gap;
		int room = (zoom.isVisible() ? zoom.getX() : canvas.x + canvas.width) - gap - left;
		boolean shown = keys.isListing() && room >= UIScale.scale(NARROWEST_KEYS);
		if (shown) {
			Dimension size = keys.sizeIn(room);
			// as the zoom buttons: not in a canvas too small for it
			shown = size.height <= canvas.height - 2 * gap;
			Rectangle box = new Rectangle(left, canvas.y + canvas.height - size.height - gap, size.width, size.height);
			Rectangle card = focused.get();
			if (card != null) {
				card = SwingUtilities.convertRectangle(getViewport().getView(), card, this);
				if (box.intersects(card)) {
					box.y = canvas.y + gap;
					shown &= !box.intersects(card); // a short canvas: the card is never under it
				}
			}
			keys.setBounds(box);
		}
		keys.setVisible(shown);
	}

	/**
	 * The buttons lie on the canvas, so Swing has to draw them after it. It also makes the viewport draw the canvas again
	 * when it scrolls: copying what is on screen would drag a copy of the buttons along.
	 */
	@Override
	public boolean isOptimizedDrawingEnabled() {
		return false;
	}
}
