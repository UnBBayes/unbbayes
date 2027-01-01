package unbbayes.learning.gui.page;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;

/**
 * The shape a classifier will have: what is predicted on top and an arc to each clue. It shows a shape and isn't a list:
 * four boxes at most, each at a fixed place, so that no arc passes through another box and nothing ever shrinks.
 */
class ShapePicture extends JComponent {

	private static final long serialVersionUID = 1L;

	/** The most boxes under what is predicted; with more clues the last one says how many more there are. */
	static final int MOST_CLUES = 4;

	/** The room the places below are in. */
	private static final int WIDE = 260, HIGH = 320, BOX = 36;

	private final List<String> names = new ArrayList<String>();
	private final List<Rectangle> boxes = new ArrayList<Rectangle>();

	/**
	 * @param predicted what the top box says
	 * @param clues     what the boxes under it say, {@link #MOST_CLUES} at most
	 */
	void show(String predicted, List<String> clues) {
		names.clear();
		boxes.clear();
		names.add(predicted);
		boxes.add(box(130, 40, 150));
		for (int i = 0; i < clues.size(); i++) {
			names.add(clues.get(i));
			if (i < 2) {
				boxes.add(box(i == 0 ? 49 : 211, 140, 92));
			} else if (i == 2) {
				boxes.add(clues.size() == 3 ? box(130, 225, 100) : box(82, 225, 100));
			} else {
				boxes.add(box(180, 295, 100));
			}
		}
		getAccessibleContext().setAccessibleDescription(String.join(", ", names));
		repaint();
	}

	/** @return a box centred on that point */
	private static Rectangle box(int x, int y, int width) {
		return new Rectangle(UIScale.scale(x - width / 2), UIScale.scale(y - BOX / 2), UIScale.scale(width),
				UIScale.scale(BOX));
	}

	/** @return where what is predicted is drawn, and after it each clue */
	List<Rectangle> boxes() {
		return boxes;
	}

	/** @return what each box says, in full */
	List<String> names() {
		return names;
	}

	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {
				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.ICON;
				}
			};
		}
		return accessibleContext;
	}

	@Override
	public Dimension getPreferredSize() {
		return new Dimension(UIScale.scale(WIDE), UIScale.scale(HIGH));
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		Graphics2D g2 = (Graphics2D) g.create();
		g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g2.setColor(palette.canvas());
		g2.fillRect(0, 0, getWidth(), getHeight());
		g2.translate((getWidth() - UIScale.scale(WIDE)) / 2, Math.max(0, (getHeight() - UIScale.scale(HIGH)) / 2));
		g2.setStroke(new BasicStroke(UIScale.scale(1.2f)));
		for (int i = 1; i < boxes.size(); i++) {
			arrow(g2, boxes.get(0), boxes.get(i), palette);
		}
		Font font = UIManager.getFont("Label.font");
		g2.setFont((font == null ? getFont() : font).deriveFont(Font.BOLD));
		FontMetrics metrics = g2.getFontMetrics();
		int round = UIScale.scale(12);
		for (int i = 0; i < boxes.size(); i++) {
			Rectangle box = boxes.get(i);
			g2.setColor(palette.nodeFill());
			g2.fillRoundRect(box.x, box.y, box.width, box.height, round, round);
			Color chance = palette.badge(NodeStyle.Kind.CHANCE); // as a node of the canvas
			g2.setColor(NodeStyle.withAlpha(chance, 28));
			g2.fillRoundRect(box.x, box.y, box.width, box.height, round, round);
			g2.setColor(i == 0 ? palette.accent() : chance);
			g2.drawRoundRect(box.x, box.y, box.width, box.height, round, round);
			String name = shortened(names.get(i), metrics, box.width - UIScale.scale(12));
			g2.setColor(palette.text());
			g2.drawString(name, box.x + (box.width - metrics.stringWidth(name)) / 2,
					box.y + (box.height + metrics.getAscent() - metrics.getDescent()) / 2);
		}
		g2.dispose();
	}

	private static String shortened(String name, FontMetrics metrics, int room) {
		if (metrics.stringWidth(name) <= room) {
			return name;
		}
		int length = name.length();
		while (length > 1 && metrics.stringWidth(name.substring(0, length) + "\u2026") > room) {
			length--;
		}
		return name.substring(0, length) + "\u2026";
	}

	/** An arrow from the middle of one box to the edge of the other. */
	private static void arrow(Graphics2D g, Rectangle from, Rectangle to, CanvasPalette palette) {
		double x = from.getCenterX(), y = from.getCenterY(), dx = to.getCenterX() - x, dy = to.getCenterY() - y;
		double length = Math.hypot(dx, dy);
		// how far back from the other box's middle its edge is
		double back = Math.min(Math.abs(dx) < 1 ? Double.MAX_VALUE : to.width / 2.0 / Math.abs(dx),
				Math.abs(dy) < 1 ? Double.MAX_VALUE : to.height / 2.0 / Math.abs(dy));
		double tipX = to.getCenterX() - dx * back, tipY = to.getCenterY() - dy * back;
		g.setColor(palette.mutedText());
		g.drawLine((int) x, (int) y, (int) tipX, (int) tipY);
		double head = UIScale.scale(8), ux = dx / length, uy = dy / length;
		Path2D.Double triangle = new Path2D.Double();
		triangle.moveTo(tipX, tipY);
		triangle.lineTo(tipX - head * ux - head / 2 * uy, tipY - head * uy + head / 2 * ux);
		triangle.lineTo(tipX - head * ux + head / 2 * uy, tipY - head * uy - head / 2 * ux);
		triangle.closePath();
		g.fill(triangle);
	}
}
