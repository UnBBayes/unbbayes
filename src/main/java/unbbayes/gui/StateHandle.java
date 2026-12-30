package unbbayes.gui;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.Icon;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

/**
 * The six dots before a state's name: dragging them moves the state to another place in the list (#2986). While they are
 * dragged, a line shows where the state would go. The rows are the children of the list that are {@link Row}s.
 */
final class StateHandle extends JLabel {

	private static final long serialVersionUID = 1L;

	/** A row of one state in the list. */
	static class Row extends JPanel {

		private static final long serialVersionUID = 1L;

		Row(java.awt.LayoutManager layout) {
			super(layout);
			setBorder(line(0, 0));
		}

		@Override
		public java.awt.Dimension getMaximumSize() {
			return new java.awt.Dimension(Integer.MAX_VALUE, getPreferredSize().height);
		}
	}

	private static final int LINE = 2;

	/**
	 * @param list the panel with the rows
	 * @param index the place of this handle's state
	 * @param mover takes the place a state has and the place it gets
	 */
	StateHandle(JComponent list, int index, BiConsumer<Integer, Integer> mover) {
		super(dots());
		setName("moveState" + index);
		setCursor(Cursor.getPredefinedCursor(Cursor.N_RESIZE_CURSOR));
		MouseAdapter drag = new MouseAdapter() {
			@Override
			public void mouseDragged(MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e)) {
					mark(list, index, place(list, at(list, e)));
				}
			}

			@Override
			public void mouseReleased(MouseEvent e) {
				if (SwingUtilities.isLeftMouseButton(e)) {
					Point point = at(list, e);
					mark(list, index, index);
					// let go outside the list, the state stays where it was
					if (point.x >= 0 && point.x < list.getWidth()) {
						mover.accept(index, place(list, point));
					}
				}
			}
		};
		addMouseListener(drag);
		addMouseMotionListener(drag);
	}

	private Point at(JComponent list, MouseEvent e) {
		return SwingUtilities.convertPoint(this, e.getPoint(), list);
	}

	/** @return the place of the row at this height of the list; the first or the last one above or below the rows */
	private static int place(JComponent list, Point point) {
		int place = 0;
		int row = 0;
		for (Component child : list.getComponents()) {
			if (child instanceof Row) {
				if (point.y >= child.getY()) {
					place = row;
				}
				row++;
			}
		}
		return place;
	}

	/** Draws the line above the row the state would take when it moves up, and below it when it moves down. */
	private static void mark(JComponent list, int from, int to) {
		int row = 0;
		for (Component child : list.getComponents()) {
			if (child instanceof Row) {
				boolean here = row == to && to != from;
				((Row) child).setBorder(line(here && to < from ? LINE : 0, here && to > from ? LINE : 0));
				row++;
			}
		}
		list.revalidate();
		list.repaint();
	}

	/** A border that always takes the same room, with a line of the focus colour at the top or the bottom. */
	private static javax.swing.border.Border line(int top, int bottom) {
		java.awt.Color colour = UIManager.getColor("Component.focusColor");
		int room = UIScale.scale(LINE);
		return BorderFactory.createCompoundBorder(
				BorderFactory.createEmptyBorder(room - UIScale.scale(top), 0, room - UIScale.scale(bottom), 0),
				BorderFactory.createMatteBorder(UIScale.scale(top), 0, UIScale.scale(bottom), 0,
						colour == null ? java.awt.Color.BLUE : colour));
	}

	private static Icon dots() {
		return new Icon() {
			@Override
			public void paintIcon(Component on, Graphics graphics, int x, int y) {
				Graphics2D g = (Graphics2D) graphics.create();
				g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g.setColor(UIManager.getColor("Label.disabledForeground"));
				int size = UIScale.scale(3);
				for (int column = 0; column < 2; column++) {
					for (int row = 0; row < 3; row++) {
						g.fillOval(x + UIScale.scale(5 * column), y + UIScale.scale(5 * row), size, size);
					}
				}
				g.dispose();
			}

			@Override
			public int getIconWidth() {
				return UIScale.scale(8);
			}

			@Override
			public int getIconHeight() {
				return UIScale.scale(13);
			}
		};
	}
}
