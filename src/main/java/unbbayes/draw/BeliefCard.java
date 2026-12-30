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
import java.awt.font.TextAttribute;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.actions.NumberAnswer;
import unbbayes.gui.NumberTexts;
import unbbayes.prs.Node;
import unbbayes.prs.NodeCardSize;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.PercentText;

/**
 * Paints the card that shows how likely each state of a node is, in the colours of the new windows (Core 5.0, #2989;
 * MEBN editor 2.0, #2881). It also says how large the card is and which state is at a point.
 * <p>
 * <b>Bars show size, not good or bad.</b> They are neutral, and only the most likely state has the accent. Green, a check
 * mark and a green outline mean observed. A node with states that were ruled out has the mark and the outline too, but no green state: the
 * names of those states are struck through. {@link UShapeProbabilisticNode}, the card of today's window, keeps its look.
 * <p>
 * <b>In <i>Beliefs</i> of Core 5.0,</b> which gives it words, a card shows five states at most, the most likely first, and one line for the
 * others. It also says when a node has uncertain evidence. Without words, as in the MEBN editor, a card shows every state.
 * <p>
 * <b>The card of a number</b> (#4031) has a picture in the place of the states: its curve, the average, or what was observed. A sign in the title says
 * when a card's numbers are close and not exact.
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
	/** The narrowest card of a number: the words below the picture stand between its two ends. */
	private static final int NUMBER_WIDTH = 226;
	/** A card with words shows no more states than these. */
	private static final int MOST_STATES = 5;
	private static final float[] DASHES = {5, 4};
	private static final Map<TextAttribute, Object> STRUCK = Collections.singletonMap(TextAttribute.STRIKETHROUGH,
			TextAttribute.STRIKETHROUGH_ON);
	/** Two states that differ by less are equally likely: the numbers of a network are rounded. */
	private static final double SAME = 1e-6;
	private static final int FOCUS_WIDTH = 2, FOCUS_DISTANCE = 3;

	private final NodeBeliefs beliefs;
	private final PercentText percent;
	/** Null if the card shows every state, and says nothing of uncertain evidence. */
	private final String more, uncertain;

	public BeliefCard(NodeBeliefs beliefs, PercentText percent) {
		this(beliefs, percent, null);
	}

	/** @param words the texts of {@code unbbayes.gui.resources.GuiResources}, for a card of <i>Beliefs</i>; null for a card without words */
	public BeliefCard(NodeBeliefs beliefs, PercentText percent, ResourceBundle words) {
		this.beliefs = beliefs;
		this.percent = percent;
		more = words == null ? null : words.getString("beliefCardMore");
		uncertain = words == null ? null : words.getString("beliefCardUncertain");
	}

	/** @return the states that have a row of their own, from the top down: all in their order, or the five most likely if there are more */
	public List<Integer> getStatesShown(Node node) {
		if (beliefs.getChoices(node) != null) { // one row for each option, which a click decides; a row for a result isn't a state
			return beliefs.isObservable(node) ? beliefs.getStates(node) : Collections.<Integer>emptyList();
		}
		List<Integer> states = beliefs.getStates(node);
		if (more == null || states.size() <= MOST_STATES) {
			return states;
		}
		return new ArrayList<Integer>(beliefs.getRanking(node, MOST_STATES).subList(0, MOST_STATES));
	}

	private int countRows(int states) {
		return more == null || states <= MOST_STATES ? states : MOST_STATES + 1;
	}

	private String getMoreText(int states) {
		return MessageFormat.format(more, states);
	}

	private boolean isUncertain(Node node) {
		return uncertain != null && beliefs.isUncertain(node) && !beliefs.isObserved(node);
	}

	/** The room for the check mark or for the word <i>uncertain</i>, which stands in the same place: a node never needs both. */
	private int signWidth() {
		return uncertain == null ? CHECK : Math.max(CHECK, metrics(NodeStyle.stateFont()).stringWidth(uncertain));
	}

	/** @return the sign in the title: that the numbers are close, or for a number that they can be far off; null for none */
	private String getSign(Node node) {
		if (!beliefs.isApproximate(node) || beliefs.getObservedNumber(node) != null) {
			return null;
		}
		String wide = NumberTexts.wideStep(beliefs.getNumber(node));
		return wide == null ? NumberTexts.CLOSE : wide;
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
		return getSize(node, countRows(beliefs.getStates(node).size()));
	}

	/** @return the size with every state that the card can ever show, for the room that the card needs */
	public Dimension getLargestSize(Node node) {
		Dimension size = getSize(node, countRows(Math.max(node.getStatesSize(), beliefs.getStates(node).size())));
		List<ChoiceRows.Row> possible = beliefs.getPossibleChoices(node);
		if (possible != null) {
			size.height = Math.max(countRows(node.getStatesSize()), possible.size()) * NodeStyle.STATE_ROW_HEIGHT + NodeStyle.HEADER_HEIGHT
					+ NodeStyle.CARD_BOTTOM_PADDING;
		}
		return size;
	}

	private Dimension getSize(Node node, int rowsShown) {
		FontMetrics title = metrics(NodeStyle.titleFont());
		if (node instanceof UtilityNode) { // a diamond with its name, as in Model: it has no states
			return NameBox.sizeFor(title, beliefs.getName(node), NodeStyle.Kind.UTILITY, false);
		}
		if (beliefs.isNumber(node)) { // the same size, whatever is known; the longest sign has its place from the start
			int name = Math.min(title.stringWidth(beliefs.getName(node)), LONGEST);
			int sign = Math.max(CHECK, metrics(NodeStyle.stateFont()).stringWidth(NumberTexts.wideStep()));
			return new Dimension(Math.max(NUMBER_WIDTH, 2 * PAD + name + 6 + sign + 2), NodeCardSize.NUMBER_HEIGHT - 2 * NodeCardSize.MARGIN);
		}
		FontMetrics state = metrics(NodeStyle.stateFont().deriveFont(Font.BOLD)); // the observed one is bold
		int names = 0;
		for (int each = 0; each < node.getStatesSize(); each++) { // also one that is hidden now
			names = Math.max(names, state.stringWidth(node.getStateAt(each)));
		}
		if (more != null && node.getStatesSize() > MOST_STATES) { // with one state more than that, there are as many rows as states
			names = Math.max(names, state.stringWidth(getMoreText(node.getStatesSize())));
		}
		int rows = Math.min(names, LONGEST) + GAP + numberWidth(state) + GAP + BAR_WIDTH;
		// the check, or the word, has its place from the start, so that evidence doesn't move the card
		int head = Math.min(title.stringWidth(beliefs.getName(node)), LONGEST) + 6 + signWidth() + noteWidth(node, metrics(NodeStyle.stateFont())); // the note is plain
		List<ChoiceRows.Row> choices = beliefs.getChoices(node), possible = beliefs.getPossibleChoices(node);
		if (possible != null) {
			rows = Math.max(rows, choicesWidth(possible, state)); // whatever is decided or observed, the card is as wide
		}
		if (choices != null) {
			rows = Math.max(rows, choicesWidth(choices, state));
			rowsShown = choices.size();
		}
		int width = Math.max(NARROWEST, 2 * PAD + Math.max(rows, head) + 2);
		return new Dimension(width, NodeStyle.HEADER_HEIGHT + rowsShown * NodeStyle.STATE_ROW_HEIGHT
				+ NodeStyle.CARD_BOTTOM_PADDING);
	}

	private String getNote(Node node, FontMetrics metrics) {
		String note = beliefs.getTitleNote(node);
		return note == null || metrics.stringWidth(note) <= LONGEST ? note : beliefs.getShortTitleNote(node);
	}

	/** The room for the longest note that the card can get, so that it doesn't grow when the note changes. */
	private int noteWidth(Node node, FontMetrics metrics) {
		String now = getNote(node, metrics);
		int width = now == null ? 0 : metrics.stringWidth(now);
		for (String note : beliefs.getPossibleTitleNotes(node)) {
			width = Math.max(width, metrics.stringWidth(note));
		}
		for (String sentence : beliefs.getPossibleTitleSentences(node)) {
			int wide = metrics.stringWidth(sentence);
			width = wide > LONGEST ? width : Math.max(width, wide);
		}
		return width == 0 ? 0 : GAP + width;
	}

	/** @return the room for the rows of a decision: what they are about, the choice, and the number */
	private static int choicesWidth(List<ChoiceRows.Row> choices, FontMetrics state) {
		int labels = 0, middle = 0, values = 0;
		for (ChoiceRows.Row row : choices) {
			labels = Math.max(labels, state.stringWidth(row.getLabel()));
			String choice = row.getChoice() == null ? "" : row.getChoice();
			if (Double.isNaN(row.getValue())) { // the words stand where the number would
				values = Math.max(values, state.stringWidth(choice));
			} else {
				middle = Math.max(middle, state.stringWidth(choice));
				values = Math.max(values, state.stringWidth(formatValue(row.getValue())));
			}
		}
		return Math.min(labels, LONGEST) + GAP + middle + GAP + values;
	}

	/** @return an expected value, with one decimal */
	private static String formatValue(double value) {
		return String.format("%.1f", value);
	}

	private void paintChoices(Graphics2D g, CanvasPalette palette, Node node, Rectangle card, List<ChoiceRows.Row> choices, int hoveredState) {
		int right = card.x + card.width - 1 - PAD;
		int labels = 0;
		FontMetrics bold = metrics(NodeStyle.stateFont().deriveFont(Font.BOLD));
		for (ChoiceRows.Row row : choices) {
			labels = Math.max(labels, Math.min(bold.stringWidth(row.getLabel()), LONGEST));
		}
		double middle = card.y + NodeStyle.HEADER_HEIGHT + NodeStyle.STATE_ROW_HEIGHT / 2.0;
		if (hoveredState >= 0 && hoveredState < choices.size()) {
			g.setColor(NodeStyle.withAlpha(palette.accent(), palette.isDarkPalette() ? 40 : 30));
			g.fill(new RoundRectangle2D.Double(card.x + 3, card.y + NodeStyle.HEADER_HEIGHT + hoveredState * NodeStyle.STATE_ROW_HEIGHT + 1, card.width - 7,
					NodeStyle.STATE_ROW_HEIGHT - 2, 8, 8));
		}
		for (ChoiceRows.Row row : choices) {
			Font font = NodeStyle.stateFont().deriveFont(row.isBest() ? Font.BOLD : Font.PLAIN);
			boolean none = Double.isNaN(row.getValue()); // then what there is to say of it stands in the number's place
			String value = !none ? formatValue(row.getValue()) : row.getChoice() == null ? "" : row.getChoice();
			write(g, value, font, none ? palette.mutedText() : palette.text(), right - g.getFontMetrics(font).stringWidth(value), middle,
					Integer.MAX_VALUE);
			write(g, row.getLabel(), font, palette.text(), card.x + PAD, middle, labels);
			if (row.getChoice() != null && !none) {
				write(g, row.getChoice(), NodeStyle.stateFont().deriveFont(Font.BOLD), row.isBest() ? palette.accent() : palette.text(),
						card.x + PAD + labels + GAP, middle, Integer.MAX_VALUE);
			}
			middle += NodeStyle.STATE_ROW_HEIGHT;
		}
	}

	private int numberWidth(FontMetrics metrics) {
		return Math.max(metrics.stringWidth(percent.format(1)), metrics.stringWidth(percent.format(Math.nextDown(1f) - 0.0001)));
	}

	/** The title keeps its place when evidence comes. Only a card with two signs at once takes more of it. */
	private int titleRoom(Node node, int cardWidth) {
		FontMetrics small = metrics(NodeStyle.stateFont());
		String sign = getSign(node);
		int second = hasMark(node) ? CHECK : isUncertain(node) ? small.stringWidth(uncertain) : 0;
		int both = sign == null ? 0 : small.stringWidth(sign) + (second == 0 ? 0 : second + 6);
		String note = getNote(node, small);
		int noted = note == null ? 0 : small.stringWidth(note) + GAP;
		return cardWidth - 1 - 2 * PAD - Math.max(beliefs.isNumber(node) ? CHECK : signWidth(), both) - 6 - noted;
	}

	private boolean hasMark(Node node) {
		return beliefs.isObserved(node) || beliefs.isRuledOut(node);
	}

	/** The least and the narrowest sides of a shape, and the room between its outline and its text. */
	private static final int SHAPE_WIDTH = 100, SHAPE_INSET = 12, SHAPE_PAD = 5;

	/**
	 * @param second the widest line that can stand under the name
	 * @return the size of the node's shape, which stands in the place of the card and is never wider than it
	 */
	public Dimension getShapeSize(Node node, String second) {
		FontMetrics bold = metrics(NodeStyle.titleFont());
		FontMetrics small = metrics(NodeStyle.stateFont());
		int width = Math.max(bold.stringWidth(beliefs.getName(node)), metrics(NodeStyle.stateFont().deriveFont(Font.BOLD)).stringWidth(second))
				+ 2 * (SHAPE_INSET + CHECK); // the check mark stands beside the name, which stays in the middle
		width = Math.min(Math.max(SHAPE_WIDTH, width), getSize(node).width);
		return new Dimension(width, getShapeLines(node, width).length * bold.getHeight() + small.getHeight() + 2 * SHAPE_PAD);
	}

	/** @return whether a shape of the node can write this line under its name without cutting it */
	public boolean fitsShape(Node node, String second) {
		return metrics(NodeStyle.stateFont().deriveFont(Font.BOLD)).stringWidth(second) <= getSize(node).width - 2 * SHAPE_INSET;
	}

	/** @return the name on one line or two, as a shape of this width writes it */
	private String[] getShapeLines(Node node, int width) {
		return NameBox.lines(metrics(NodeStyle.titleFont()), beliefs.getName(node), width - 2 * (SHAPE_INSET + CHECK), 2);
	}

	/** @return whether the shape of this width can't show the node's whole name */
	public boolean isShapeNameCut(Node node, int width) {
		String[] lines = getShapeLines(node, width);
		return lines[lines.length - 1].endsWith("\u2026") && !beliefs.getName(node).endsWith(lines[lines.length - 1]);
	}

	/**
	 * Paints a node as <i>Model</i> shows it: its name, and one line under it, without its states.
	 *
	 * @param second what stands under the name: the states, or what was observed
	 */
	public void paintShape(Graphics2D g, Node node, Rectangle box, String second, boolean selected) {
		CanvasPalette palette = CanvasPalette.current();
		boolean observed = hasMark(node), unsure = isUncertain(node);
		CanvasPalette.MFragNode kind = node.getInformationType() == Node.EXPLANATION_TYPE ? CanvasPalette.MFragNode.INPUT
				: CanvasPalette.MFragNode.RESIDENT;
		Color chosen = node.getColor();
		if (chosen != null && (CanvasPalette.LEGACY_BACKGROUND.equals(chosen) || CanvasPalette.LEGACY_NODE.equals(chosen)
				|| CanvasPalette.LEGACY_EXPLANATION.equals(chosen))) {
			chosen = null; // the colour of its kind, which files store too
		}
		Color fill = chosen != null ? chosen : palette.fill(kind);
		Shape outline = NodeStyle.card(box.x, box.y, box.width - 1, box.height - 1);
		Color border = observed ? palette.observed() : selected ? palette.accent() : palette.line(kind);
		if (unsure) {
			NodeStyle.paintBody(g, outline, palette, fill, fill, 1, selected);
			Stroke before = g.getStroke();
			g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, DASHES, 0));
			g.setColor(border);
			g.draw(outline);
			g.setStroke(before);
		} else {
			NodeStyle.paintBody(g, outline, palette, fill, border, selected || observed ? 2 : 1, selected);
		}

		FontMetrics bold = metrics(NodeStyle.titleFont());
		Font small = observed ? NodeStyle.stateFont().deriveFont(Font.BOLD) : NodeStyle.stateFont();
		FontMetrics under = metrics(small);
		Color text = chosen != null ? palette.textOn(fill) : palette.text();
		int room = box.width - 2 * SHAPE_INSET;
		double line = box.y + SHAPE_PAD + bold.getHeight() / 2.0;
		for (String each : getShapeLines(node, box.width)) {
			write(g, each, NodeStyle.titleFont(), text, box.x + (box.width - bold.stringWidth(each)) / 2, line, Integer.MAX_VALUE);
			line += bold.getHeight();
		}
		int width = Math.min(under.stringWidth(second), room);
		write(g, second, small, observed || chosen != null ? text : palette.mutedText(), box.x + (box.width - width) / 2,
				line - bold.getHeight() / 2.0 + under.getHeight() / 2.0, room);
		if (observed) {
			NodeStyle.paintCheck(g, box.x + box.width - 1 - CHECK - 5, box.y + 5, CHECK, palette.observed(), fill);
		}
	}

	/** @return whether the card can't show the node's whole name, so that a tooltip has to */
	public boolean isNameCut(Node node) {
		return isNameCut(node, getSize(node).width);
	}

	/** @return whether a card of this width can't show the node's whole name */
	public boolean isNameCut(Node node, int cardWidth) {
		return metrics(NodeStyle.titleFont()).stringWidth(beliefs.getName(node)) > titleRoom(node, cardWidth);
	}

	/** @return the state at a point of the card, or -1 for its title, its edges and the line for the other states */
	public int getStateAt(Node node, Rectangle card, int x, int y) {
		int row = y - card.y - NodeStyle.HEADER_HEIGHT;
		if (!card.contains(x, y) || row < 0) {
			return -1;
		}
		List<Integer> states = getStatesShown(node);
		row /= NodeStyle.STATE_ROW_HEIGHT;
		return row < states.size() ? states.get(row) : -1;
	}

	/**
	 * @param hoveredState the state under the pointer, which is tinted because a click observes it; -1 for none
	 */
	public void paint(Graphics2D g, Node node, Rectangle card, boolean selected, int hoveredState) {
		CanvasPalette palette = CanvasPalette.current();
		if (node instanceof UtilityNode) {
			paintUtility(g, palette, node, card, selected);
			return;
		}
		boolean observed = hasMark(node), unsure = isUncertain(node);
		boolean decision = node instanceof DecisionNode;
		Shape outline = decision ? NodeStyle.outline(NodeStyle.Kind.DECISION, card.x, card.y, card.width - 1, card.height - 1)
				: NodeStyle.card(card.x, card.y, card.width - 1, card.height - 1);
		Color border = observed ? palette.observed() : selected ? palette.accent()
				: decision ? palette.line(CanvasPalette.MFragNode.DECISION) : palette.outline();
		if (unsure) {
			NodeStyle.paintBody(g, outline, palette, palette.nodeFill(), palette.nodeFill(), 1, selected);
			Stroke before = g.getStroke();
			g.setStroke(new BasicStroke(2, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 10, DASHES, 0));
			g.setColor(border);
			g.draw(outline);
			g.setStroke(before);
		} else {
			NodeStyle.paintBody(g, outline, palette, palette.nodeFill(), border, selected || observed ? 2 : 1, selected);
		}

		double middle = card.y + NodeStyle.HEADER_HEIGHT / 2.0;
		int left = card.x + PAD, right = card.x + card.width - 1 - PAD;
		if (observed) {
			NodeStyle.paintCheck(g, right - CHECK, middle - CHECK / 2.0, CHECK, palette.observed(), palette.nodeFill());
			right -= CHECK + 6;
		} else if (unsure) {
			Font font = NodeStyle.stateFont();
			write(g, uncertain, font, palette.mutedText(), right - g.getFontMetrics(font).stringWidth(uncertain), middle, Integer.MAX_VALUE);
			right -= g.getFontMetrics(font).stringWidth(uncertain) + 6;
		}
		String sign = getSign(node);
		if (sign != null) {
			Font font = NodeStyle.stateFont();
			write(g, sign, font, sign.equals(NumberTexts.CLOSE) ? palette.mutedText() : palette.warning(), right - g.getFontMetrics(font).stringWidth(sign),
					middle, Integer.MAX_VALUE);
		}
		String note = getNote(node, metrics(NodeStyle.stateFont()));
		if (note != null) {
			Font font = NodeStyle.stateFont();
			write(g, note, font, palette.mutedText(), right - g.getFontMetrics(font).stringWidth(note), middle, Integer.MAX_VALUE);
			right -= g.getFontMetrics(font).stringWidth(note) + GAP;
		}
		write(g, beliefs.getName(node), NodeStyle.titleFont(), palette.text(), left, middle,
				titleRoom(node, card.width));
		g.setColor(palette.divider());
		g.fillRect(card.x + 1, card.y + NodeStyle.HEADER_HEIGHT - 1, card.width - 3, 1);
		List<ChoiceRows.Row> choices = beliefs.getChoices(node);
		if (choices != null) {
			paintChoices(g, palette, node, card, choices, hoveredState);
			return;
		}
		if (beliefs.isNumber(node)) {
			int below = card.y + NodeStyle.HEADER_HEIGHT;
			NumberAnswer answer = beliefs.getNumber(node);
			NumberPicture.paint(g, answer, beliefs.getObservedNumber(node), ((ProbabilisticNode) node).getNumericPart().getType(),
					new Rectangle(card.x + PAD, below, card.width - 1 - 2 * PAD, card.y + card.height - 1 - NodeStyle.CARD_BOTTOM_PADDING - below),
					palette, palette.nodeFill());
			return;
		}

		int mostLikely = beliefs.getMostLikely(node);
		int top = card.y + NodeStyle.HEADER_HEIGHT;
		List<Integer> all = beliefs.getStates(node), shown = getStatesShown(node);
		for (int state : shown) {
			boolean likely = more == null ? state == mostLikely : isMostLikely(beliefs, node, state);
			paintState(g, palette, node, state, new Rectangle(card.x, top, card.width - 1, NodeStyle.STATE_ROW_HEIGHT),
					likely, state == hoveredState);
			top += NodeStyle.STATE_ROW_HEIGHT;
		}
		if (shown.size() < all.size()) {
			double others = 0;
			for (int state : all) {
				others += shown.contains(state) ? 0 : beliefs.getBelief(node, state);
			}
			paintOthers(g, palette, all.size() - shown.size(), others, new Rectangle(card.x, top, card.width - 1, NodeStyle.STATE_ROW_HEIGHT));
		}
	}

	private void paintUtility(Graphics2D g, CanvasPalette palette, Node node, Rectangle card, boolean selected) {
		Shape outline = NodeStyle.outline(NodeStyle.Kind.UTILITY, card.x, card.y, card.width - 1, card.height - 1);
		NodeStyle.paintBody(g, outline, palette, palette.fill(CanvasPalette.MFragNode.UTILITY),
				selected ? palette.accent() : palette.line(CanvasPalette.MFragNode.UTILITY), selected ? 2 : 1, selected);
		Font font = NodeStyle.titleFont();
		FontMetrics metrics = g.getFontMetrics(font);
		int room = NameBox.lineWidth(NodeStyle.Kind.UTILITY, card.width);
		String[] lines = NameBox.lines(metrics, beliefs.getName(node), room, NameBox.mostLines(metrics, card.height / 2.0));
		double middle = card.y + card.height / 2.0 - (lines.length - 1) * metrics.getHeight() / 2.0;
		for (String line : lines) {
			write(g, line, font, palette.text(), card.x + (card.width - metrics.stringWidth(line)) / 2, middle, Integer.MAX_VALUE);
			middle += metrics.getHeight();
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
		int row = getStatesShown(node).indexOf(state);
		if (row >= 0) {
			g.draw(new RoundRectangle2D.Double(card.x + 4, card.y + NodeStyle.HEADER_HEIGHT + row * NodeStyle.STATE_ROW_HEIGHT + 1,
					card.width - 9, NodeStyle.STATE_ROW_HEIGHT - 2, 6, 6));
		}
		g.setStroke(before);
	}

	/** The line for the states without a row: how many they are, in the colour of a link, and their probability together. */
	private void paintOthers(Graphics2D g, CanvasPalette palette, int count, double belief, Rectangle row) {
		Font font = NodeStyle.stateFont();
		double middle = row.y + row.height / 2.0;
		String number = percent.format(belief);
		int numberLeft = row.x + row.width - PAD - BAR_WIDTH - GAP - g.getFontMetrics(font).stringWidth(number);
		write(g, number, font, palette.mutedText(), numberLeft, middle, Integer.MAX_VALUE);
		write(g, getMoreText(count), font, palette.accent(), row.x + PAD, middle, numberLeft - GAP - row.x - PAD);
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
		if (!beliefs.hasNumbers(node)) {
			Font font = NodeStyle.stateFont().deriveFont(observed ? Font.BOLD : Font.PLAIN);
			write(g, node.getStateAt(state), font, palette.text(), row.x + PAD, middle, row.width - 2 * PAD);
			return;
		}
		paintBar(g, palette, barLeft, middle - NodeStyle.BAR_HEIGHT / 2.0, BAR_WIDTH, NodeStyle.BAR_HEIGHT, belief,
				barColor(palette, observed, mostLikely));
		Font font = NodeStyle.stateFont().deriveFont(observed ? Font.BOLD : Font.PLAIN);
		boolean warning = beliefs.isWarning(node, state);
		Color color = warning ? palette.warning() : textColor(palette, beliefs, node, state);
		String number = percent.format(belief);
		int numberLeft = barLeft - GAP - g.getFontMetrics(font).stringWidth(number);
		write(g, number, font, color, numberLeft, middle, Integer.MAX_VALUE);
		write(g, node.getStateAt(state), beliefs.isRuledOut(node, state) ? font.deriveFont(STRUCK) : font, color, row.x + PAD, middle,
				numberLeft - GAP - row.x - PAD);
	}

	/**
	 * @return the colour of a state's name and number: muted for the other states of an observed node and for one that was ruled out, which
	 *         nobody has to read
	 */
	public static Color textColor(CanvasPalette palette, NodeBeliefs beliefs, Node node, int state) {
		return beliefs.isObserved(node) && !beliefs.isObserved(node, state) || beliefs.isRuledOut(node, state) ? palette.mutedText() : palette.text();
	}

	/** @return whether no other state is more likely; several can be equally likely */
	public static boolean isMostLikely(NodeBeliefs beliefs, Node node, int state) {
		int first = beliefs.getMostLikely(node);
		return state == first || first >= 0 && beliefs.getBelief(node, first) - beliefs.getBelief(node, state) < SAME;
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
