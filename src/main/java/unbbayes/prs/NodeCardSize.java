package unbbayes.prs;

/**
 * The size of a node's compiled-view belief card, as the editor canvas paints it: a title row,
 * one row per state and a margin around them, never narrower than {@link #MIN_WIDTH}. The card
 * keeps the node's top-left corner and grows right and down from it.
 * <p>
 * The one place this formula lives (issue #2046), so that the canvas ({@code NodeStyle} and
 * {@code UShapeProbabilisticNode}, which paint the card) and the headless {@code layout_network}
 * action (which leaves room for it) always agree. It has no GUI types, so the action layer can
 * use it.
 */
public final class NodeCardSize {

	/** Space around the card inside its component, in pixels (the canvas's {@code UShape.GAP}). */
	public static final int MARGIN = 10;
	/** Height of the card's title row. */
	public static final int HEADER_HEIGHT = 28;
	/** Height of one state row. */
	public static final int STATE_ROW_HEIGHT = 20;
	/** Space below the last state row. */
	public static final int BOTTOM_PADDING = 6;
	/** The narrowest a card gets, in pixels, so the bars and percentages fit. */
	public static final int MIN_WIDTH = 250;

	/** The room below the title for the picture of a number and the words under it (#4031). */
	private static final int NUMBER_BODY = 76;

	/** The height of the card of a node that is a number, however many calculation steps it has (#4031). */
	public static final int NUMBER_HEIGHT = MARGIN * 2 + HEADER_HEIGHT + NUMBER_BODY + BOTTOM_PADDING;

	private NodeCardSize() {
	}

	/**
	 * The width of the card of a node that was {@code width} pixels wide before: never narrower
	 * than {@link #MIN_WIDTH}, and a wider node keeps its width.
	 */
	public static int width(int width) {
		return Math.max(MIN_WIDTH, width);
	}

	/**
	 * The height of a card with {@code states} state rows of {@code rowHeight} pixels each: the
	 * margin above and below, the title row, the state rows and the bottom padding.
	 */
	public static int height(int states, int rowHeight) {
		return MARGIN * 2 + HEADER_HEIGHT + Math.max(0, states) * rowHeight + BOTTOM_PADDING;
	}

	/** The height of a card with {@code states} rows of the standard {@link #STATE_ROW_HEIGHT}. */
	public static int height(int states) {
		return height(states, STATE_ROW_HEIGHT);
	}
}
