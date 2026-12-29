package unbbayes.draw;

import java.awt.Font;
import java.awt.Rectangle;

/** Lets tests of other packages read what a node says in <i>Model</i>'s look (#4514). */
public final class ModelNodeTestSupport {

	private ModelNodeTestSupport() {
	}

	/** @return the lines of the name as drawn */
	public static String[] name(UShape shape) {
		return shape.modelText().name;
	}

	/** @return the line under the name; null if none */
	public static String second(UShape shape) {
		return shape.modelText().second;
	}

	/** @return whether the name is in bold */
	public static boolean isBold(UShape shape) {
		return (shape.modelText().font.getStyle() & Font.BOLD) != 0;
	}

	/** @return whether the corners of every line of the name lie inside the diamond that the box holds */
	public static boolean isNameInDiamond(UShape shape) {
		UShape.ModelText text = shape.modelText();
		java.awt.FontMetrics fm = shape.getFontMetrics(text.font);
		java.awt.geom.Rectangle2D.Double body = NodeStyle.body(shape.getWidth(), shape.getHeight());
		double top = -text.name.length * fm.getHeight() / 2.0;
		for (int i = 0; i < text.name.length; i++) {
			double half = fm.stringWidth(text.name[i]) / 2.0;
			double first = top + i * fm.getHeight();
			double last = first + fm.getAscent() + fm.getDescent();
			if (half / (body.width / 2) + Math.max(Math.abs(first), Math.abs(last)) / (body.height / 2) > 1) {
				return false;
			}
		}
		return true;
	}

	/** @return where the node itself is, whatever the size of its box */
	public static Rectangle ownBounds(UShape shape) {
		return shape.getOwnBounds();
	}
}
