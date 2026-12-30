package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Arc2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import javax.swing.JToolTip;
import javax.swing.SwingUtilities;
import javax.swing.UIManager;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.MFrag;

/**
 * Draws the <i>Map</i>: a card for each MFrag, and the arrows between them (#2882). Zooming and moving around are Core's. The
 * cards aren't Core's shapes, because nothing here can be moved or edited.
 */
class MapCanvas extends UCanvas {

	private static final long serialVersionUID = 1L;

	/** What the user does on the map. */
	interface Listener {

		/** An MFrag was clicked, or reached with an arrow key. */
		void select(MFrag mfrag);

		/** An MFrag was double-clicked, or <b>Enter</b> was pressed on it. */
		void open(MFrag mfrag);

		/** Frames of the full MTheory were moved. */
		default void placed(FrameStep step) {
		}

		/** A node of the full MTheory was double-clicked. */
		default void open(MFrag mfrag, Node node) {
			open(mfrag);
		}

		/** @param mfrag null beside the cards; the place is at 100%, whatever the zoom */
		void showMenu(MFrag mfrag, int x, int y);
	}

	/** What a card can list below its resident nodes, and the arrows that are only there on request. */
	enum Extra {
		INPUTS("mapInputs"), CONDITIONS("mapConditions"), LINKS("mapLinks");

		/** The key of its word in the <i>Show</i> menu. */
		final String key;

		Extra(String key) {
			this.key = key;
		}
	}

	/** Sizes in pixels at 100%. */
	private static final int MARGIN = 36, PADDING = 14, ROW = 26, CORNER = 14, LEAST_WIDTH = 190, MOST_WIDTH = 380, NEAR = 6;
	/** Room below the last card, so that it can be scrolled out from under the zoom buttons. */
	private static final int BELOW_ALL = 64;
	/** How many cards beside each other a group below the map has at least room for. */
	private static final int IN_A_ROW = 3;

	private static final class Card {

		private final MFrag mfrag;
		private final List<Node> rows = new ArrayList<Node>();
		private Rectangle bounds;

		Card(MFrag mfrag) {
			this.mfrag = mfrag;
		}
	}

	/** An arrow with its line on the canvas. */
	private static final class Line {

		private final MTheoryMap.Arrow arrow;
		private final Path2D path = new Path2D.Double();
		private Point2D end, before;

		Line(MTheoryMap.Arrow arrow) {
			this.arrow = arrow;
		}
	}

	private final Words words;
	private final Listener listener;
	private final Set<Extra> extras;
	private final List<Card> cards = new ArrayList<Card>();
	private final List<Line> lines = new ArrayList<Line>();
	/** The words above a group of cards that has no arrows, and where they begin. */
	private final Map<Point, String> captions = new IdentityHashMap<Point, String>();
	private MTheoryMap map = new MTheoryMap(Collections.<MFrag>emptyList());
	private MFrag selected;

	/** @param extras is read each time the map is laid out */
	MapCanvas(Words words, Set<Extra> extras, Listener listener) {
		this.words = words;
		this.extras = extras;
		this.listener = listener;
		setName("mapCanvas");
		getAccessibleContext().setAccessibleName(words.get("viewMap"));
		setToolTipText(""); // so that Swing asks for one at each place
	}

	/** Shows a model's MFrags, placed anew. @param hidden the MFrags that the user took off the map */
	void show(MTheoryMap map, Set<MFrag> hidden) {
		this.map = map;
		cards.clear();
		for (MFrag mfrag : map.mfrags) {
			if (!hidden.contains(mfrag)) {
				Card card = new Card(mfrag);
				card.rows.addAll(mfrag.getResidentNodeList());
				if (extras.contains(Extra.INPUTS)) {
					card.rows.addAll(mfrag.getInputNodeList());
				}
				if (extras.contains(Extra.CONDITIONS)) {
					card.rows.addAll(mfrag.getContextNodeList());
				}
				cards.add(card);
			}
		}
		layOut();
		describe();
	}

	/** Marks an MFrag's card. @param mfrag null for none */
	void select(MFrag mfrag) {
		selected = mfrag;
		Card card = cardOf(mfrag);
		describe();
		if (card != null) {
			scrollRectToVisible(card.bounds);
		}
		repaint();
	}

	/** Says for a screen reader what the marked card has, and what its loop mark and the arrows at it mean, as their tooltips do. */
	private void describe() {
		Card card = cardOf(selected);
		if (card == null) {
			getAccessibleContext().setAccessibleDescription(null);
			return;
		}
		List<String> said = new ArrayList<String>();
		said.add(card.mfrag.getName());
		if (!card.rows.isEmpty()) {
			said.add(names(card.rows));
		}
		if (loopOf(card) != null) {
			said.add(loopHint(card));
		}
		lines.stream().filter(line -> isAt(line, selected)).forEach(line -> said.add(hint(line)));
		getAccessibleContext().setAccessibleDescription(String.join(". ", said));
	}

	private static boolean isAt(Line line, MFrag mfrag) {
		return line.arrow.from == mfrag || line.arrow.to == mfrag;
	}

	private Card cardOf(MFrag mfrag) {
		return cards.stream().filter(card -> card.mfrag == mfrag).findFirst().orElse(null);
	}

	private Font font(int style, float bigger) {
		Font base = UIManager.getFont("Label.font");
		base = base == null ? getFont() : base;
		return base.deriveFont(style, base.getSize2D() + UIScale.scale(bigger));
	}

	/** The cards with arrows go in columns; those that only conditions use, and those that nothing uses, in groups below. */
	private void layOut() {
		lines.clear();
		captions.clear();
		FontMetrics title = getFontMetrics(font(Font.BOLD, 1)), row = getFontMetrics(font(Font.PLAIN, 0));
		int width = UIScale.scale(LEAST_WIDTH), padding = UIScale.scale(PADDING);
		for (Card card : cards) {
			int loop = map.loopOf(card.mfrag).isEmpty() ? 0 : UIScale.scale(24);
			width = Math.max(width, 2 * padding + title.stringWidth(card.mfrag.getName()) + loop);
			for (Node node : card.rows) {
				width = Math.max(width, 2 * padding + textOfRow() + row.stringWidth(Part.label(node, words)));
			}
		}
		width = Math.min(width, UIScale.scale(MOST_WIDTH));
		boolean links = extras.contains(Extra.LINKS);
		List<Card> linked = new ArrayList<Card>(), inConditions = new ArrayList<Card>(), alone = new ArrayList<Card>();
		for (Card card : cards) {
			card.bounds = new Rectangle(0, 0, width, 2 * padding - UIScale.scale(4) + titleHeight() + card.rows.size() * UIScale.scale(ROW));
			boolean used = map.arrows.stream().anyMatch(arrow -> arrow.from == card.mfrag || arrow.to == card.mfrag);
			boolean input = map.arrows.stream().anyMatch(arrow -> !arrow.condition && (arrow.from == card.mfrag || arrow.to == card.mfrag));
			(input || used && links ? linked : map.isOnlyInConditions(card.mfrag) ? inConditions : alone).add(card);
		}
		int margin = UIScale.scale(MARGIN);
		int bottom = margin + place(linked, margin, links);
		int right = Math.max(linked.stream().mapToInt(card -> card.bounds.x + width(card)).max().orElse(0),
				margin + IN_A_ROW * (width + MapLayout.BESIDE));
		bottom = placeGroup(inConditions, "mapOnlyInConditions", margin, bottom, right);
		placeGroup(alone, linked.isEmpty() && inConditions.isEmpty() ? null : "mapAlone", margin, bottom, right);
		Rectangle all = getContentBounds();
		setModelPreferredSize(all == null ? new Dimension() : new Dimension(all.x + all.width + margin, all.y + all.height
				+ UIScale.scale(BELOW_ALL)));
		revalidate();
		repaint();
	}

	private static int width(Card card) {
		return card.bounds.width;
	}

	private static int titleHeight() {
		return UIScale.scale(24);
	}

	/** @return where a row's text begins, from the card's padding */
	private static int textOfRow() {
		return new PartIcon(Part.RESIDENT).getIconWidth() + UIScale.scale(9);
	}

	/** @return how high the columns are */
	private int place(List<Card> linked, int margin, boolean links) {
		List<MFrag> mfrags = linked.stream().map(card -> card.mfrag).collect(Collectors.toList());
		List<Dimension> sizes = linked.stream().map(card -> card.bounds.getSize()).collect(Collectors.toList());
		List<MTheoryMap.Arrow> arrows = map.arrowsAmong(mfrags, links);
		List<int[]> ends = new ArrayList<int[]>();
		for (MTheoryMap.Arrow arrow : arrows) {
			ends.add(new int[] {indexOf(arrow.from, mfrags), indexOf(arrow.to, mfrags)});
		}
		MapLayout layout = new MapLayout(sizes, ends);
		int height = 0;
		for (int i = 0; i < linked.size(); i++) {
			linked.get(i).bounds = layout.cards[i];
			linked.get(i).bounds.translate(margin, margin);
			height = Math.max(height, layout.cards[i].y - margin + layout.cards[i].height);
		}
		List<List<Point>> passes = layout.passes;
		passes.forEach(points -> points.forEach(point -> point.translate(margin, margin)));
		draw(arrows, passes);
		return height;
	}

	private static int indexOf(MFrag mfrag, List<MFrag> mfrags) {
		for (int i = 0; i < mfrags.size(); i++) {
			if (mfrags.get(i) == mfrag) {
				return i;
			}
		}
		throw new IllegalArgumentException(mfrag.getName());
	}

	/** Makes the lines. The ends on one side of a card are spread along it, in the order in which their other ends lie, so that they don't cross there. */
	private void draw(List<MTheoryMap.Arrow> arrows, List<List<Point>> passes) {
		Map<Card, List<End>> left = new IdentityHashMap<Card, List<End>>(), right = new IdentityHashMap<Card, List<End>>();
		List<End[]> ends = new ArrayList<End[]>();
		for (int i = 0; i < arrows.size(); i++) {
			Card from = cardOf(arrows.get(i).from), to = cardOf(arrows.get(i).to);
			List<Point> through = passes.get(i);
			boolean forward = from.bounds.x < to.bounds.x;
			End begin = new End(from, forward, through.isEmpty() ? to.bounds.getCenterY() : through.get(0).y);
			End end = new End(to, !forward, through.isEmpty() ? from.bounds.getCenterY() : through.get(through.size() - 1).y);
			for (End one : new End[] {begin, end}) {
				(one.right ? right : left).computeIfAbsent(one.card, card -> new ArrayList<End>()).add(one);
			}
			ends.add(new End[] {begin, end});
		}
		for (Map<Card, List<End>> side : java.util.Arrays.asList(left, right)) {
			side.forEach((card, on) -> {
				on.sort(Comparator.comparingDouble(end -> end.towards));
				for (int i = 0; i < on.size(); i++) {
					on.get(i).y = card.bounds.y + card.bounds.height * (i + 1.0) / (on.size() + 1);
				}
			});
		}
		for (int i = 0; i < arrows.size(); i++) {
			Line line = new Line(arrows.get(i));
			Point2D last = ends.get(i)[0].point();
			line.path.moveTo(last.getX(), last.getY());
			List<Point2D> points = new ArrayList<Point2D>(passes.get(i));
			points.add(ends.get(i)[1].point());
			for (Point2D next : points) { // level at both ends, so that the pieces join without a corner
				double middle = (last.getX() + next.getX()) / 2;
				line.path.curveTo(middle, last.getY(), middle, next.getY(), next.getX(), next.getY());
				last = next;
			}
			line.end = last;
			line.before = new Point2D.Double(last.getX() + (ends.get(i)[1].right ? 10 : -10), last.getY());
			lines.add(line);
		}
	}

	/** Where a line leaves or reaches a card. */
	private static final class End {

		private final Card card;
		private final boolean right;
		/** The height of what is at the other end. */
		private final double towards;
		private double y;

		End(Card card, boolean right, double towards) {
			this.card = card;
			this.right = right;
			this.towards = towards;
		}

		Point2D point() {
			return new Point2D.Double(card.bounds.x + (right ? card.bounds.width : 0), y);
		}
	}

	/** @return where the next group begins */
	private int placeGroup(List<Card> group, String caption, int left, int top, int right) {
		if (group.isEmpty()) {
			return top;
		}
		int x = left, y = top, highest = 0;
		if (caption != null) {
			y += top > left ? UIScale.scale(44) : UIScale.scale(12); // apart from the columns, if there are any
			captions.put(new Point(left, y), words.get(caption));
			y += UIScale.scale(12);
		}
		for (Card card : group) {
			if (x > left && x + card.bounds.width > right) {
				x = left;
				y += highest + MapLayout.BELOW;
				highest = 0;
			}
			card.bounds.setLocation(x, y);
			x += card.bounds.width + MapLayout.BESIDE;
			highest = Math.max(highest, card.bounds.height);
		}
		return y + highest;
	}

	/** Shows all of it if it fits, but never larger than it is, nor smaller than this. */
	void fit(double least) {
		zoomToFit();
		double fitting = getZoom();
		setZoom(Math.max(least, Math.min(1, fitting)));
		Dimension size = getModelPreferredSize();
		setModelPreferredSize(size, size); // zooming around the middle had made it larger for a while
		revalidate();
		if (fitting < least) {
			scrollRectToVisible(new Rectangle(0, 0, 1, 1));
		}
	}

	/** @return what the cards and lines take, for Core's zooming; null for an empty map */
	@Override
	public Rectangle getContentBounds() {
		Rectangle all = null;
		if (cards == null) { // while Core's constructor asks
			return null;
		}
		for (Card card : cards) {
			all = all == null ? new Rectangle(card.bounds) : all.union(card.bounds);
		}
		for (Line line : lines) {
			all = all.union(line.path.getBounds());
		}
		for (Point caption : captions.keySet()) {
			all.add(new Point(caption.x, caption.y - UIScale.scale(16)));
		}
		return all;
	}

	@Override
	public void paintComponent(Graphics g) {
		super.paintComponent(g);
		Graphics2D g2 = (Graphics2D) g.create();
		CanvasPalette palette = CanvasPalette.current();
		for (Line line : lines) {
			paint(line, g2, palette.outline());
		}
		for (Line line : lines) { // over the others, so that one can follow them
			if (isAt(line, selected)) {
				paint(line, g2, palette.accent());
			}
		}
		g2.setFont(font(Font.PLAIN, 0));
		g2.setColor(palette.mutedText());
		captions.forEach((at, text) -> g2.drawString(text, at.x, at.y));
		cards.forEach(card -> paint(card, (Graphics2D) g2.create(), palette));
		g2.dispose();
	}

	/** Paints the map at 100% without the mark of the selected card, for a picture. */
	void paintUnmarked(Graphics2D g) {
		MFrag marked = selected;
		selected = null;
		try {
			runAtActualSize(() -> paintAtActualSize(g));
		} finally {
			selected = marked;
		}
	}

	private static void paint(Line line, Graphics2D g, Color color) {
		g.setColor(color);
		g.setStroke(line.arrow.condition
				? new BasicStroke(1.5f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_ROUND, 1, new float[] {6, 4}, 0) : new BasicStroke(1.5f));
		g.draw(line.path);
		g.fill(NodeStyle.arrowHead(line.before.getX(), line.before.getY(), line.end.getX(), line.end.getY(), 1.5f));
	}

	private void paint(Card card, Graphics2D g, CanvasPalette palette) {
		Rectangle in = card.bounds;
		double corner = UIScale.scale(CORNER);
		if (card.mfrag == selected) {
			g.setColor(palette.selectionFill());
			g.fill(new RoundRectangle2D.Double(in.x - 4, in.y - 4, in.width + 8, in.height + 8, corner + 6, corner + 6));
		}
		Shape outline = new RoundRectangle2D.Double(in.x, in.y, in.width, in.height, corner, corner);
		g.setColor(palette.nodeFill());
		g.fill(outline);
		g.setColor(card.mfrag == selected ? palette.accent() : palette.outline());
		g.setStroke(new BasicStroke(card.mfrag == selected ? 2 : 1.5f));
		g.draw(outline);

		int padding = UIScale.scale(PADDING), x = in.x + padding, y = in.y + padding, room = in.width - 2 * padding;
		Shape loop = loopOf(card);
		g.setColor(palette.text());
		g.setFont(font(Font.BOLD, 1));
		text(g, card.mfrag.getName(), x, y, titleHeight() - UIScale.scale(4), room - (loop == null ? 0 : UIScale.scale(22)));
		if (loop != null) {
			paintLoop(loop.getBounds(), (Graphics2D) g.create(), palette);
		}
		y += titleHeight();
		g.setFont(font(Font.PLAIN, 0));
		int height = UIScale.scale(ROW);
		for (Node node : card.rows) {
			PartIcon icon = PartIcon.of(node);
			icon.paintIcon(this, g, x, y + (height - icon.getIconHeight()) / 2);
			text(g, Part.label(node, words), x + textOfRow(), y, height, room - textOfRow());
			y += height;
		}
		g.dispose();
	}

	/** Writes a text in the middle of a row's height, and as much of it as there is room for. */
	private static void text(Graphics2D g, String text, int x, int y, int height, int room) {
		FontMetrics metrics = g.getFontMetrics();
		g.drawString(SwingUtilities.layoutCompoundLabel(metrics, text, null, SwingUtilities.CENTER, SwingUtilities.LEFT,
				SwingUtilities.CENTER, SwingUtilities.RIGHT, new Rectangle(x, y, room, height), new Rectangle(), new Rectangle(), 0), x,
				y + (height - metrics.getHeight()) / 2 + metrics.getAscent());
	}

	/** @return where the mark of an MFrag that uses its own node is; null if it doesn't */
	private Shape loopOf(Card card) {
		int size = UIScale.scale(14), padding = UIScale.scale(PADDING);
		return map.loopOf(card.mfrag).isEmpty() ? null
				: new Rectangle(card.bounds.x + card.bounds.width - padding - size, card.bounds.y + padding + UIScale.scale(3), size, size);
	}

	/** A circle that isn't closed, with an arrow at its end. */
	private static void paintLoop(Rectangle in, Graphics2D g, CanvasPalette palette) {
		g.setColor(palette.mutedText());
		g.setStroke(new BasicStroke(UIScale.scale(1.5f)));
		Arc2D circle = new Arc2D.Double(in.x + 1, in.y + 1, in.width - 2, in.height - 2, 60, 285, Arc2D.OPEN);
		g.draw(circle);
		g.translate(circle.getStartPoint().getX(), circle.getStartPoint().getY());
		g.rotate(Math.toRadians(30)); // along the circle, where it begins
		double head = UIScale.scale(3.5f);
		Path2D arrow = new Path2D.Double();
		arrow.moveTo(head * 1.4, 0);
		arrow.lineTo(-head * 0.4, -head);
		arrow.lineTo(-head * 0.4, head);
		arrow.closePath();
		g.fill(arrow);
		g.dispose();
	}

	// ---- the mouse and the keys: nothing is dragged here, so Core's rubber band stays out. Core gives the mouse's place at 100% ----

	private Card cardAt(Point2D place) {
		for (int i = cards.size() - 1; i >= 0; i--) {
			if (cards.get(i).bounds.contains(place)) {
				return cards.get(i);
			}
		}
		return null;
	}

	@Override
	public void mousePressed(MouseEvent e) {
		requestFocusInWindow();
		Card card = cardAt(e.getPoint());
		if (card != null && card.mfrag != selected) {
			listener.select(card.mfrag);
		}
		menu(e, card);
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		menu(e, cardAt(e.getPoint()));
	}

	private void menu(MouseEvent e, Card card) {
		if (e.isPopupTrigger()) {
			listener.showMenu(card == null ? null : card.mfrag, e.getX(), e.getY());
		}
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		Card card = cardAt(e.getPoint());
		if (card != null && SwingUtilities.isLeftMouseButton(e) && e.getClickCount() == 2) {
			listener.open(card.mfrag);
		}
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		// Core moves the canvas with Space or the middle button before this
	}

	@Override
	public void keyPressed(KeyEvent e) {
		Card from = cardOf(selected);
		if (e.getModifiersEx() != 0 && e.getKeyCode() != KeyEvent.VK_F10 || cards.isEmpty()) {
			return;
		}
		switch (e.getKeyCode()) {
		case KeyEvent.VK_LEFT:
			go(from, -1, 0, e);
			break;
		case KeyEvent.VK_RIGHT:
			go(from, 1, 0, e);
			break;
		case KeyEvent.VK_UP:
			go(from, 0, -1, e);
			break;
		case KeyEvent.VK_DOWN:
			go(from, 0, 1, e);
			break;
		case KeyEvent.VK_ENTER:
			if (from != null) {
				e.consume();
				listener.open(from.mfrag);
			}
			break;
		case KeyEvent.VK_F10:
			if (!e.isShiftDown()) {
				break;
			}
			// falls through: Shift+F10 is the menu key of keyboards without one
		case KeyEvent.VK_CONTEXT_MENU:
			e.consume();
			Point at = from == null ? new Point() : new Point(from.bounds.x + PADDING, from.bounds.y + PADDING);
			listener.showMenu(from == null ? null : from.mfrag, at.x, at.y);
			break;
		default:
		}
	}

	@Override
	public void keyReleased(KeyEvent e) {
		// Core's canvas has states here
	}

	/** Goes to the nearest card that way; a card straight ahead is nearer than one that is off to the side. */
	private void go(Card from, int right, int down, KeyEvent e) {
		e.consume(); // or the scroll pane would move too
		Card nearest = from == null ? cards.get(0) : null;
		double least = Double.MAX_VALUE;
		for (Card card : cards) {
			if (from == null || card == from) {
				continue;
			}
			double x = card.bounds.getCenterX() - from.bounds.getCenterX(), y = card.bounds.getCenterY() - from.bounds.getCenterY();
			double ahead = x * right + y * down, aside = Math.abs(x * down) + Math.abs(y * right);
			boolean past = right != 0 ? Math.abs(x) >= from.bounds.width : ahead > 0; // cards of a column aren't left or right of each other
			if (ahead > 0 && past && ahead + 2 * aside < least) {
				least = ahead + 2 * aside;
				nearest = card;
			}
		}
		if (nearest != null) {
			listener.select(nearest.mfrag);
		}
	}

	/** An arrow names the nodes it stands for, and so does the mark of a loop. */
	@Override
	public String getToolTipText(MouseEvent e) {
		Point at = e.getPoint(); // at 100%, as the mouse's events are
		Card card = cardAt(at);
		if (card != null) {
			Shape loop = loopOf(card);
			return loop != null && loop.contains(at) ? loopHint(card) : null;
		}
		for (Line line : lines) {
			if (new BasicStroke(UIScale.scale(2 * NEAR)).createStrokedShape(line.path).contains(at)) {
				return hint(line);
			}
		}
		return null;
	}

	private String loopHint(Card card) {
		return words.get("mapLoopHint", names(map.loopOf(card.mfrag)));
	}

	private String hint(Line line) {
		return words.get(line.arrow.condition ? "mapLinkHint" : "mapArrowHint", line.arrow.from.getName(), line.arrow.to.getName(),
				names(line.arrow.nodes));
	}

	private String names(List<? extends Node> nodes) {
		return nodes.stream().map(node -> Part.label(node, words)).collect(Collectors.joining(", "));
	}

	/** A name in it is text, also when it looks like HTML. */
	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", Boolean.TRUE);
		return tip;
	}

	// ---- for the tests ----

	/** @return where an MFrag's card is, at 100%; null if it isn't on the map */
	Rectangle boundsOf(MFrag mfrag) {
		Card card = cardOf(mfrag);
		return card == null ? null : new Rectangle(card.bounds);
	}

	/** @return what a card lists */
	List<String> rowsOf(MFrag mfrag) {
		return cardOf(mfrag).rows.stream().map(node -> Part.label(node, words)).collect(Collectors.toList());
	}

	/** @return the arrows, as "from > to", and "from ~ to" for those of conditions */
	List<String> arrows() {
		return lines.stream().map(line -> line.arrow.from.getName() + (line.arrow.condition ? " ~ " : " > ") + line.arrow.to.getName())
				.collect(Collectors.toList());
	}

	List<Path2D> paths() {
		return lines.stream().map(line -> line.path).collect(Collectors.toList());
	}

	List<String> captions() {
		return new ArrayList<String>(captions.values());
	}

	MFrag getSelected() {
		return selected;
	}
}
