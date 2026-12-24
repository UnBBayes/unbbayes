package unbbayes.draw;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.util.PercentText;

/**
 * Paints the card that shows how likely each state of a node is, in the colours of the new windows (Core 5.0, #2989;
 * MEBN editor 2.0, #2881). It also says how large the card is and which state is at a point.
 * <p>
 * <b>Bars show size, not good or bad.</b> They are neutral, and only the most likely state has the accent. Green, a check
 * mark and a green outline mean observed. {@link UShapeProbabilisticNode}, the card of today's window, keeps its look.
 * <p>
 * It is only a painter, so any canvas can use it. It keeps nothing about a node.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public final class BeliefCard {

	private static final int PAD = NodeStyle.CARD_PADDING_X;
	private static final int BAR_WIDTH = 44;
	private static final int GAP = 10;
	/** The longest name that widens a card. */
	private static final int LONGEST = 220;
	private static final int CHECK = 12;
	private static final int NARROWEST = 150;
	private static final int FOCUS_WIDTH = 2, FOCUS_DISTANCE = 3;

	private final NodeBeliefs beliefs;
	private final PercentText percent;

	public BeliefCard(NodeBeliefs beliefs, PercentText percent) {
		this.beliefs = beliefs;
		this.percent = percent;
	}

	private static FontMetrics metrics(Font font) {
		Graphics2D g = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
		try {
			return g.getFontMetrics(font);
		} finally {
			g.dispose();
		}
	}

	/** @return the size of the node's card, with room for its longest name and for any percentage. Only its height can change with the beliefs */
	public Dimension getSize(Node node) {
		return getSize(node, beliefs.getStates(node).size());
	}

	/** @return the size with every state that the card can ever show, for the room that the card needs */
	public Dimension getLargestSize(Node node) {
		return getSize(node, Math.max(node.getStatesSize(), beliefs.getStates(node).size()));
	}

	private Dimension getSize(Node node, int rowsShown) {
		FontMetrics title = metrics(NodeStyle.titleFont());
		FontMetrics state = metrics(NodeStyle.stateFont().deriveFont(Font.BOLD)); // the observed one is bold
		int names = 0;
		for (int each = 0; each < node.getStatesSize(); each++) { // also one that is hidden now
			names = Math.max(names, state.stringWidth(node.getStateAt(each)));
		}
		int rows = Math.min(names, LONGEST) + GAP + numberWidth(state) + GAP + BAR_WIDTH;
		// the check has its place from the start, so that an observation doesn't move the card
		int head = (int) NodeStyle.BADGE_SIZE + 7 + Math.min(title.stringWidth(beliefs.getName(node)), LONGEST) + 6 + CHECK;
		int width = Math.max(NARROWEST, 2 * PAD + Math.max(rows, head) + 2);
		return new Dimension(width, NodeStyle.HEADER_HEIGHT + rowsShown * NodeStyle.STATE_ROW_HEIGHT
				+ NodeStyle.CARD_BOTTOM_PADDING);
	}

	private int numberWidth(FontMetrics metrics) {
		return Math.max(metrics.stringWidth(percent.format(1)), metrics.stringWidth(percent.format(Math.nextDown(1f) - 0.0001)));
	}

	private static int titleRoom(int cardWidth) {
		return cardWidth - 1 - 2 * PAD - (int) NodeStyle.BADGE_SIZE - 7 - CHECK - 6;
	}

	/** @return whether the card can't show the node's whole name, so that a tooltip has to */
	public boolean isNameCut(Node node) {
		return metrics(NodeStyle.titleFont()).stringWidth(beliefs.getName(node)) > titleRoom(getSize(node).width);
	}

	/** @return the state at a point of the card, or -1 for its title and its edges */
	public int getStateAt(Node node, Rectangle card, int x, int y) {
		int row = y - card.y - NodeStyle.HEADER_HEIGHT;
		if (!card.contains(x, y) || row < 0) {
			return -1;
		}
		List<Integer> states = beliefs.getStates(node);
		row /= NodeStyle.STATE_ROW_HEIGHT;
		return row < states.size() ? states.get(row) : -1;
	}

	/**
	 * @param hoveredState the state under the pointer, which is tinted because a click observes it; -1 for none
	 */
	public void paint(Graphics2D g, Node node, Rectangle card, boolean selected, int hoveredState) {
		CanvasPalette palette = CanvasPalette.current();
		boolean observed = beliefs.isObserved(node);
		Shape outline = NodeStyle.card(card.x, card.y, card.width - 1, card.height - 1);
		Color border = observed ? palette.observed() : selected ? palette.accent() : palette.outline();
		NodeStyle.paintBody(g, outline, palette, palette.nodeFill(), border, selected || observed ? 2 : 1, selected);

		double middle = card.y + NodeStyle.HEADER_HEIGHT / 2.0;
		int left = card.x + PAD, right = card.x + card.width - 1 - PAD;
		NodeStyle.paintBadge(g, left + NodeStyle.BADGE_SIZE / 2, middle, palette.badge(NodeStyle.Kind.CHANCE));
		if (observed) {
			NodeStyle.paintCheck(g, right - CHECK, middle - CHECK / 2.0, CHECK, palette.observed(), palette.nodeFill());
		}
		write(g, beliefs.getName(node), NodeStyle.titleFont(), palette.text(), left + (int) NodeStyle.BADGE_SIZE + 7, middle, titleRoom(card.width));
		g.setColor(palette.divider());
		g.fillRect(card.x + 1, card.y + NodeStyle.HEADER_HEIGHT - 1, card.width - 3, 1);

		int mostLikely = beliefs.getMostLikely(node);
		int top = card.y + NodeStyle.HEADER_HEIGHT;
		for (int state : beliefs.getStates(node)) {
			paintState(g, palette, node, state, new Rectangle(card.x, top, card.width - 1, NodeStyle.STATE_ROW_HEIGHT),
					state == mostLikely, state == hoveredState);
			top += NodeStyle.STATE_ROW_HEIGHT;
		}
	}

	/**
	 * Paints the outlines of the keyboard's focus over a card that {@link #paint} has painted. The one around the card is 3 px outside it.
	 *
	 * @param state the state that has the focus too, with an outline of its own; -1 for none
	 */
	public void paintFocus(Graphics2D g, Node node, Rectangle card, int state) {
		Stroke before = g.getStroke();
		g.setColor(CanvasPalette.current().text());
		g.setStroke(new BasicStroke(FOCUS_WIDTH));
		double out = FOCUS_DISTANCE + FOCUS_WIDTH / 2.0, arc = 2 * (NodeStyle.CARD_RADIUS + out);
		g.draw(new RoundRectangle2D.Double(card.x - out, card.y - out, card.width - 1 + 2 * out, card.height - 1 + 2 * out, arc, arc));
		int row = beliefs.getStates(node).indexOf(state);
		if (row >= 0) {
			g.draw(new RoundRectangle2D.Double(card.x + 4, card.y + NodeStyle.HEADER_HEIGHT + row * NodeStyle.STATE_ROW_HEIGHT + 1,
					card.width - 9, NodeStyle.STATE_ROW_HEIGHT - 2, 6, 6));
		}
		g.setStroke(before);
	}

	private void paintState(Graphics2D g, CanvasPalette palette, Node node, int state, Rectangle row, boolean mostLikely,
			boolean hovered) {
		boolean observed = beliefs.isObserved(node, state);
		if (observed || hovered) {
			g.setColor(NodeStyle.withAlpha(observed ? palette.observed() : palette.accent(), palette.isDarkPalette() ? 40 : 30));
			g.fill(new RoundRectangle2D.Double(row.x + 3, row.y + 1, row.width - 6, row.height - 2, 8, 8));
		}
		double belief = beliefs.getBelief(node, state);
		double middle = row.y + row.height / 2.0;
		int barLeft = row.x + row.width - PAD - BAR_WIDTH;
		paintBar(g, palette, barLeft, middle - NodeStyle.BAR_HEIGHT / 2.0, BAR_WIDTH, NodeStyle.BAR_HEIGHT, belief,
				barColor(palette, observed, mostLikely));
		Font font = NodeStyle.stateFont().deriveFont(observed ? Font.BOLD : Font.PLAIN);
		boolean warning = beliefs.isWarning(node, state);
		String number = percent.format(belief);
		int numberLeft = barLeft - GAP - g.getFontMetrics(font).stringWidth(number);
		write(g, number, font, warning ? palette.warning() : observed ? palette.text() : palette.mutedText(), numberLeft, middle,
				Integer.MAX_VALUE);
		write(g, node.getStateAt(state), font, warning ? palette.warning() : palette.text(), row.x + PAD, middle,
				numberLeft - GAP - row.x - PAD);
	}

	/** @return the colour of a bar */
	public static Color barColor(CanvasPalette palette, boolean observed, boolean mostLikely) {
		return observed ? palette.observed() : mostLikely ? palette.mostLikely() : palette.otherStates();
	}

	/** Paints a bar on its track. Anything above zero shows. */
	public static void paintBar(Graphics2D g, CanvasPalette palette, double x, double y, int width, int height, double belief,
			Color color) {
		g.setColor(palette.divider());
		g.fill(new RoundRectangle2D.Double(x, y, width, height, height, height));
		int filled = NodeStyle.barFill(belief, width);
		if (filled > 0) {
			g.setColor(color);
			g.fill(new RoundRectangle2D.Double(x, y, filled, height, height, height));
		}
	}

	private static void write(Graphics2D g, String text, Font font, Color color, int x, double middle, int width) {
		g.setFont(font);
		FontMetrics metrics = g.getFontMetrics();
		g.setColor(color);
		g.drawString(NodeStyle.fitInTheMiddle(metrics, text, Math.max(0, width)), x,
				(int) Math.round(middle + (metrics.getAscent() - metrics.getDescent()) / 2.0));
	}
}
