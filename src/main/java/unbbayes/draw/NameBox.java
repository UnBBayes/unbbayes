package unbbayes.draw;

import java.awt.Dimension;
import java.awt.FontMetrics;

/**
 * How a node's name goes into its box where the canvas shows full names (#2985): on one line or two, then with an ellipsis; and how
 * large the box has to be for it.
 */
final class NameBox {

	/** A box doesn't get wider than this for its name, in pixels at 100%. */
	static final int LARGEST_WIDTH = 190;

	/** Above and below the lines together, inside the box. */
	private static final int ROOM = 8;

	/** The part of a diamond's width that is free at the height of its lines, when it is {@link #DIAMOND_HEIGHT} times as high. */
	private static final double DIAMOND_WIDTH = 0.6;

	private static final double DIAMOND_HEIGHT = 2.5;

	private NameBox() {
	}

	/**
	 * @param width the room for a line
	 * @param most  the most lines, 1 or 2
	 * @return the name on that many lines, the last with an ellipsis if there is more of the name
	 */
	static String[] lines(FontMetrics metrics, String name, int width, int most) {
		if (most < 2 || metrics.stringWidth(name) <= width) {
			return new String[] {NodeStyle.fit(metrics, name, width)};
		}
		int end = 0;
		for (int i = 1; i < name.length(); i++) {
			if (isBreak(name, i) && metrics.stringWidth(name.substring(0, i).trim()) <= width) {
				end = i;
			}
		}
		return end == 0 ? new String[] {NodeStyle.fit(metrics, name, width)}
				: new String[] {name.substring(0, end).trim(), NodeStyle.fit(metrics, name.substring(end).trim(), width)};
	}

	/** A line may end before a space and after _ or -. */
	private static boolean isBreak(String name, int at) {
		char before = name.charAt(at - 1);
		return Character.isWhitespace(name.charAt(at)) || before == '_' || before == '-';
	}

	/** @return the most lines there is room for in a body of this height */
	static int mostLines(FontMetrics metrics, double height) {
		return height >= 2 * metrics.getHeight() + ROOM / 2 ? 2 : 1;
	}

	/** @return the room for a line in the body of a box */
	static int lineWidth(NodeStyle.Kind kind, double bodyWidth) {
		int inside = (int) bodyWidth - NodeStyle.LABEL_INSET_LEFT - NodeStyle.LABEL_INSET_RIGHT;
		return kind == NodeStyle.Kind.UTILITY ? Math.min(inside, (int) (bodyWidth * DIAMOND_WIDTH)) : inside;
	}

	/**
	 * @param narrow true for the narrowest box, on two lines if the name has two parts; false for one line where it isn't too long
	 * @return the size of a component that shows the name whole, or as much of it as goes into the largest box
	 */
	static Dimension sizeFor(FontMetrics metrics, String name, NodeStyle.Kind kind, boolean narrow) {
		int around = LARGEST_WIDTH - lineWidth(kind, NodeStyle.body(LARGEST_WIDTH, 100).width);
		int room = LARGEST_WIDTH - around;
		int width = metrics.stringWidth(name);
		int lines = 1;
		if (narrow || width > room) {
			int narrowest = Math.min(width, room);
			for (int i = 1; i < name.length(); i++) {
				if (isBreak(name, i)) {
					lines = 2;
					narrowest = Math.min(narrowest, Math.max(metrics.stringWidth(name.substring(0, i).trim()),
							metrics.stringWidth(name.substring(i).trim())));
				}
			}
			width = narrowest;
		}
		int height = lines * metrics.getHeight();
		int margin = 2 * UShape.GAP + 1;
		if (kind == NodeStyle.Kind.UTILITY) {
			return new Dimension(Math.min(LARGEST_WIDTH, Math.max(NodeStyle.widthToFitLabel(width),
					(int) Math.ceil((width + NodeStyle.FIT_SLACK) / DIAMOND_WIDTH) + margin)),
					(int) Math.ceil(height * DIAMOND_HEIGHT) + margin);
		}
		return new Dimension(NodeStyle.widthToFitLabel(width), height + ROOM + margin);
	}
}
