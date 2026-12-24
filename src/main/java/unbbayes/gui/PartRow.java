package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.RoundRectangle2D;

import javax.swing.AbstractAction;
import javax.swing.JPanel;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;

/**
 * A row of {@link PartButton}s (#2981). It paints the focus outline of the new design around the button that has the
 * keyboard's focus, and the left and right arrows move that focus along the row, as Tab does.
 */
class PartRow extends JPanel {

	private static final long serialVersionUID = 1L;

	/** The outline's width and its distance from the button, in pixels at 100%. */
	private static final float OUTLINE = 2f;
	private static final float DISTANCE = 3f;
	/** The corners of what it goes around. */
	private static final float RADIUS = 8f;
	/** The room a row leaves around its buttons, so that the outline isn't cut, in pixels at 100%. */
	static final int ROOM = 5;

	PartRow(LayoutManager layout) {
		super(layout);
		onArrow(KeyEvent.VK_LEFT, -1);
		onArrow(KeyEvent.VK_RIGHT, 1);
	}

	private void onArrow(int key, final int step) {
		String name = "part" + step;
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(key, 0), name);
		getActionMap().put(name, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				PartButton next = neighbour(step);
				if (next != null) {
					next.requestFocusInWindow();
				}
			}
		});
	}

	/** @return the next button that can be used, in this direction from the one with the focus; null at the end */
	PartButton neighbour(int step) {
		int at = -1;
		for (int i = 0; i < getComponentCount(); i++) {
			if (getComponent(i) instanceof PartButton && ((PartButton) getComponent(i)).isFocused()) {
				at = i;
			}
		}
		if (at < 0) {
			return null;
		}
		for (int i = at + step; i >= 0 && i < getComponentCount(); i += step) {
			Component c = getComponent(i);
			if (c instanceof PartButton && c.isVisible() && c.isEnabled()) {
				return (PartButton) c;
			}
		}
		return null;
	}

	@Override
	protected void paintChildren(Graphics g) {
		super.paintChildren(g);
		for (Component c : getComponents()) {
			if (c instanceof PartButton && c.isVisible() && ((PartButton) c).isFocused()) {
				paintFocus(g, c.getBounds());
			}
		}
	}

	/** Paints the outline around the button with these bounds: 3 px outside it. */
	void paintFocus(Graphics g, Rectangle bounds) {
		paintOutline(g, bounds, UIScale.scale(DISTANCE + OUTLINE / 2));
	}

	/** Paints an outline whose line has its middle this far outside the bounds; negative for inside. */
	static void paintOutline(Graphics g, Rectangle bounds, float out) {
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE); // whole lines
		g2.setColor(CanvasPalette.current().text());
		g2.setStroke(new BasicStroke(UIScale.scale(OUTLINE)));
		float arc = 2 * (UIScale.scale(RADIUS) + out);
		g2.draw(new RoundRectangle2D.Float(bounds.x - out, bounds.y - out, bounds.width + 2 * out,
				bounds.height + 2 * out, arc, arc));
		g2.dispose();
	}
}
