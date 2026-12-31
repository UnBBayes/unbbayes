package unbbayes.gui;

import java.awt.BasicStroke;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.function.Function;
import java.util.function.Supplier;

import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;

import unbbayes.draw.BeliefCard;
import unbbayes.draw.ChoiceRows;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.CanvasZoom;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.PercentText;

/**
 * Shows some of a network's nodes as {@linkplain BeliefCard belief cards}, with the arcs between them (MEBN editor 2.0,
 * #2881; made so that Core 5.0's <i>Beliefs</i>, #2989, can use its parts). It arranges the cards itself, and changes nothing in the network:
 * the nodes keep their positions, and nothing can be edited here. In Core 5.0 the user can drag a card to another place, which only this view
 * knows ({@link #setMoveListener(Runnable)}).
 * <p>
 * A click on a state tells the {@linkplain #setObserver observer}, which decides what it means. Clicks that follow it
 * quickly are ignored, because a double-click counts as one. A click anywhere else on a card selects its node, and the change listeners are
 * told. They are told only of what the <i>user</i> selects.
 * <p>
 * <b>Keyboard.</b> The arrows go from node to node. The states of the selected node are in {@link NodeBars}, for the panel beside the canvas.
 * On the cards of Core 5.0, &uarr; and &darr; go to the states of the card itself, Space observes one, and &#8997; with an arrow goes to a node.
 * <p>
 * It zooms and pans like every {@link UCanvas}. Use it on the interface thread, like every Swing component.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class BeliefCanvas extends UCanvas {

	private static final long serialVersionUID = 1L;

	/** Is told that the user clicked a state. */
	public interface Observer {
		void stateClicked(Node node, int state);
	}

	/**
	 * Is also told that the user says that a node is <b>not</b> in a state: with a double-click while the menu key is down, as in today's tree.
	 * One click with that key then means nothing.
	 */
	interface ExcludingObserver extends Observer {
		void stateExcluded(Node node, int state);
	}

	/** Opens the menu of a state, or of a node. */
	interface StateMenu {

		/**
		 * @param on    what was clicked, or has the focus
		 * @param at    the place in it
		 * @param state -1 for the node itself
		 */
		void open(Component on, Point at, Node node, int state);

		/** Opens it with the menu key and with shift and F10. @param open opens it for what has the focus */
		static void onKeys(JComponent on, Runnable open) {
			on.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_CONTEXT_MENU, 0), "stateMenu");
			on.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_F10, InputEvent.SHIFT_DOWN_MASK), "stateMenu");
			on.getActionMap().put("stateMenu", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					open.run();
				}
			});
		}
	}

	/** What stays free between a card that is dragged and the edge of the canvas. */
	private static final int EDGE = 8;
	/** From so many pixels on the screen, the pointer drags. */
	private static final int DRAG_FROM = 5;
	/** The line between two cards that are connected through hidden ones. */
	private static final BasicStroke LINK_STROKE = new BasicStroke(NodeStyle.ARC_STROKE.getLineWidth(), BasicStroke.CAP_BUTT,
			BasicStroke.JOIN_ROUND, 1, new float[] {6, 4}, 0);

	private transient StateMenu menu;
	private final transient NodeBeliefs beliefs;
	private final transient ResourceBundle words;
	private transient BeliefCard card;
	private transient PercentText percent;
	private transient List<Node> nodes = Collections.emptyList();
	private transient Function<Node, ? extends Collection<? extends INode>> parents = node -> Collections.<Node>emptyList();
	/** Where the middle of each node is in the drawing; null if the cards always stand in rows. */
	private transient Function<Node, ? extends Point2D> middles;
	private transient BeliefLayout layout;
	/** How high each card is now. The layout has room for the most that it can be. */
	private transient Map<Node, Integer> heights = new IdentityHashMap<Node, Integer>();
	/** How far the user has moved cards from their places in the layout. */
	private final transient Map<Node, Point> moves = new IdentityHashMap<Node, Point>();
	/** What the canvas has to have room for, in the layout's coordinates: the layout, and the cards that were moved out of it. */
	private transient Rectangle reach;
	/** The nodes that show as shapes and not as cards. Each keeps the room of its card. */
	private final transient Set<Node> shapes = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** What stands under the name of a node's shape. */
	private transient Function<Node, String> shapeText = node -> "";
	/** The nodes that the filter hides. Their cards keep their places. */
	private final transient Set<Node> hidden = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** The pairs of nodes that are connected through hidden nodes only. */
	private transient List<Node[]> links = Collections.emptyList();
	/** Whether a picture or a page is painted, and not the screen. */
	private boolean onPaper;
	/** The nodes from the lowest card to the top one: a card that was moved can cover others. */
	private transient List<Node> stack = new ArrayList<Node>();
	private transient Runnable moveListener, clickListener;
	/** Where the button went down, on the canvas at 100%. */
	private transient Point pressedAt;
	private boolean dragging;
	private transient Observer observer;
	/** Of several selected nodes, the one that the keyboard goes on from. */
	private transient Node selected;
	/** Every selected node; in the MEBN editor, no more than one. */
	private final transient List<Node> selection = new ArrayList<Node>();
	/** Where the cards that are dragged stood before, on the canvas at 100%. */
	private final transient Map<Node, Point> dragged = new IdentityHashMap<Node, Point>();
	/** The frame that selects the cards inside it; null while none is drawn. */
	private transient Rectangle band;
	private transient Node pressed;
	private int pressedState = -1;
	private transient Node hovered;
	private int hoveredState = -1;
	/** The state of the selected node that the keyboard has gone to; -1 for the card itself. */
	private int focusedState = -1;
	/** Whether the focus is here and came from the keyboard, or was used by it since. Only then does the selected card show it. */
	private boolean focusShown;
	private boolean outOfDate;
	private boolean clicking;
	/** Whether another window or a menu has the focus only for a while, and what {@link #focusShown} was before. */
	private boolean away, shownBefore;

	/** @param percent writes the numbers */
	public BeliefCanvas(NodeBeliefs beliefs, PercentText percent) {
		this(beliefs, percent, null);
	}

	/** @param words the texts of <code>GuiResources</code>, for the cards of <i>Beliefs</i> in Core 5.0; null for cards that show every state */
	BeliefCanvas(NodeBeliefs beliefs, PercentText percent, ResourceBundle words) {
		this.beliefs = beliefs;
		this.words = words;
		this.percent = percent;
		card = new BeliefCard(beliefs, percent, words);
		layout = new BeliefLayout(nodes, parents, node -> card.getLargestSize(node));
		reach = new Rectangle(layout.size);
		setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
		if (words != null) { // while the pointer is beside the canvas; else see spaceTapped()
			getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0, true), "observe");
			getActionMap().put("observe", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					spaceTapped();
				}
			});
			getInputMap().put(Shortcuts.menuKey(KeyEvent.VK_A), "selectAll"); // Edit > Select All finds it here too
			getActionMap().put("selectAll", new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					selectAll();
				}
			});
		}
		addFocusListener(new FocusListener() {
			@Override
			public void focusGained(FocusEvent e) {
				if (away) { // back from another window or a menu: as it was
					away = false;
					focusShown = shownBefore;
				} else {
					focusShown = !clicking && e.getCause() != FocusEvent.Cause.MOUSE_EVENT; // a quick click ends before the focus comes
					if (focusShown && selected == null && !nodes.isEmpty()) { // something has to show where the focus is
						Node first = nodeTowards(0, 1);
						select(first);
						showNode(first);
					}
				}
				repaint();
			}

			@Override
			public void focusLost(FocusEvent e) {
				away = e.isTemporary();
				shownBefore = focusShown;
				focusShown = false;
				repaint();
			}
		});
		int[] keys = {KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT, KeyEvent.VK_UP, KeyEvent.VK_DOWN};
		int[][] ways = {{-1, 0}, {1, 0}, {0, -1}, {0, 1}};
		for (int i = 0; i < keys.length; i++) {
			int[] way = ways[i];
			getInputMap().put(KeyStroke.getKeyStroke(keys[i], 0), "node" + i);
			if (words != null) {
				getInputMap().put(KeyStroke.getKeyStroke(keys[i], InputEvent.ALT_DOWN_MASK), "node" + i);
				if (way[1] != 0) {
					getInputMap().put(KeyStroke.getKeyStroke(keys[i], 0), "state" + way[1]);
					getActionMap().put("state" + way[1], new AbstractAction() {
						private static final long serialVersionUID = 1L;

						@Override
						public void actionPerformed(ActionEvent e) {
							if (selected == null) {
								getActionMap().get("node3").actionPerformed(e); // the first node
							} else {
								focusState(way[1]);
							}
						}
					});
				}
			}
			getActionMap().put("node" + i, new AbstractAction() {
				private static final long serialVersionUID = 1L;

				@Override
				public void actionPerformed(ActionEvent e) {
					focusShown = true;
					repaint();
					Node next = nodeTowards(way[0], way[1]);
					if (next != null) {
						select(next);
						showNode(next);
					}
				}
			});
		}
	}

	/** Goes to the next or the previous state of the selected card. */
	private void focusState(int step) {
		if (shapes.contains(selected)) {
			return;
		}
		List<Integer> states = card.getStatesShown(selected);
		int next = Math.max(0, Math.min(states.indexOf(focusedState) + step, states.size() - 1)); // from the card itself to the first one
		focusShown = true;
		if (selection.size() > 1) { // a state belongs to one node
			select(selected);
		}
		if (!states.isEmpty()) {
			focusedState = states.get(next);
		}
		describe();
		repaint();
	}

	/** Space observes the state that has the focus, or takes it back. The focus stays there. What doesn't show isn't observed. */
	@Override
	protected void spaceTapped() {
		if (words != null && observer != null && selected != null && focusShown && focusedState >= 0 && beliefs.isObservable(selected)) {
			observer.stateClicked(selected, focusedState);
			describe();
		}
	}

	/** A screen reader hears the selected node, and the state that has the focus. */
	private void describe() {
		getAccessibleContext().setAccessibleDescription(selected == null ? null : selection.size() > 1 ? getSelectionText()
				: beliefs.isNumber(selected) ? beliefs.getName(selected) + ": " + NumberTexts.spoken(beliefs.getNumber(selected), beliefs.getObservedNumber(selected),
						((ProbabilisticNode) selected).getNumericPart().getType())
				: shapes.contains(selected) ? withHint(describeNode(selected) + (beliefs.hasNumbers(selected) ? ": " + getSpokenBeliefs(selected) : ""))
				: focusedState < 0 ? withHint(describeNode(selected))
				: !beliefs.hasNumbers(selected) ? beliefs.getName(selected) + ": " + selected.getStateAt(focusedState)
				: beliefs.getName(selected) + ": " + selected.getStateAt(focusedState) + " " + (beliefs.isApproximate(selected) ? NumberTexts.CLOSE + " " : "")
						+ percent.format(beliefs.getBelief(selected, focusedState))
						+ (words != null && beliefs.isRuledOut(selected, focusedState) ? ", " + words.getString("nodeRuledOut") : ""));
	}

	/** @return what is heard of the selected node, with its hint as a sentence of its own at the end */
	private String withHint(String heard) {
		String hint = beliefs.getHint(selected);
		return hint == null ? heard : heard + ". " + hint;
	}

	/** @return the numbers that a shape doesn't show, as <i>yes 39.2%, no 60.8%</i> */
	private String getSpokenBeliefs(Node node) {
		StringBuilder all = new StringBuilder();
		for (int state : beliefs.getStates(node)) {
			all.append(all.length() == 0 ? "" : ", ").append(node.getStateAt(state)).append(' ')
					.append(beliefs.isApproximate(node) ? NumberTexts.CLOSE + " " : "").append(percent.format(beliefs.getBelief(node, state)));
		}
		return all.toString();
	}

	/** @return the name, what the title line says, and the rows of a decision's card */
	private String describeNode(Node node) {
		StringBuilder heard = new StringBuilder(beliefs.getName(node));
		String note = beliefs.getTitleNote(node);
		if (note != null) {
			heard.append(", ").append(note);
		}
		List<ChoiceRows.Row> choices = beliefs.getChoices(node);
		if (choices != null) {
			for (ChoiceRows.Row row : choices) {
				heard.append(". ").append(row.getLabel()).append(row.getChoice() == null ? "" : ", " + row.getChoice());
				heard.append(Double.isNaN(row.getValue()) ? "" : " " + percent.number(row.getValue()));
			}
		}
		return heard.toString();
	}

	/** @return for example <i>3 nodes selected</i> */
	String getSelectionText() {
		return MessageFormat.format(words.getString("nodesSelected"), selection.size());
	}

	/**
	 * Shows these nodes and arranges them. The selection stays if its node is still there.
	 *
	 * @param nodes   the nodes, in the order they have when nothing else decides
	 * @param parents where the arcs come from; a parent that isn't among the nodes is left out
	 */
	public void setNodes(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents) {
		setNodes(nodes, parents, null);
	}

	/**
	 * Shows these nodes as they are drawn, moved apart so that no card covers another one, or in rows where that is better to read.
	 *
	 * @param middles where the middle of each node is in the drawing; null for rows in any case
	 * @see #setNodes(Collection, Function)
	 */
	void setNodes(Collection<? extends Node> nodes, Function<Node, ? extends Collection<? extends INode>> parents,
			Function<Node, ? extends Point2D> middles) {
		this.middles = middles;
		this.nodes = new ArrayList<Node>(nodes);
		this.parents = parents;
		stopDragging();
		hovered = pressed = null;
		arrange();
		selection.removeIf(node -> !shows(node));
		if (!shows(selected)) {
			selected = selection.isEmpty() ? null : selection.get(selection.size() - 1);
		}
		focusedState = -1; // its states may be others now
	}

	/**
	 * The numbers or the observations have changed. A card can also have more or fewer states now, but every card keeps its place, so that a second
	 * click finds the state of the first.
	 */
	public void beliefsChanged() {
		if (selected != null && !card.getStatesShown(selected).contains(focusedState)) {
			focusedState = -1; // an observation elsewhere can take its row away
		}
		describe(); // with the new number
		measure();
		repaint();
	}

	/** Writes the numbers in another way, and gives the cards the room for them. */
	void setPercentText(PercentText percent) {
		this.percent = percent;
		card = new BeliefCard(beliefs, percent, words);
		arrange();
		describe(); // a screen reader hears the numbers as they are written now
	}

	private void measure() {
		heights = new IdentityHashMap<Node, Integer>();
		for (Node node : nodes) {
			heights.put(node, card.getSize(node).height);
		}
	}

	private void arrange() {
		Map<Node, Dimension> sizes = new IdentityHashMap<Node, Dimension>(); // measured once: the layout asks for each often
		for (Node node : nodes) {
			sizes.put(node, card.getLargestSize(node));
		}
		BeliefLayout before = layout;
		layout = middles == null ? new BeliefLayout(nodes, parents, sizes::get) : BeliefLayout.of(nodes, parents, sizes::get, middles);
		if (!layout.isLike(before)) { // otherwise nothing was edited, and what the user moved stays there
			forgetMoves();
		}
		measure();
		setModelPreferredSize(layout.size);
		revalidate();
		repaint();
	}

	// ---- moving a card

	/**
	 * Lets the user drag the cards. A move changes only this canvas, and lasts until the cards are arranged in another way.
	 *
	 * @param listener is told after each move; null if the cards can't be moved
	 */
	void setMoveListener(Runnable listener) {
		moveListener = listener;
	}

	/** @param listener is told when the user has clicked a card beside its states: the button was let go, and the card wasn't dragged */
	void setClickListener(Runnable listener) {
		clickListener = listener;
	}

	/** @return whether the mouse button is down on the canvas, so that a selection can still become a drag */
	boolean isPressed() {
		return clicking;
	}

	/** @return whether a card stands at a place that the user gave it */
	boolean hasMovedCards() {
		return !moves.isEmpty();
	}

	/** Takes back all moves. */
	void putCardsBack() {
		stopDragging();
		forgetMoves();
		setModelPreferredSize(layout.size);
		revalidate();
		repaint();
	}

	private void forgetMoves() {
		moves.clear();
		stack = new ArrayList<Node>(nodes);
		reach = new Rectangle(layout.size);
	}

	/** @return what the canvas has to have room for now */
	private Rectangle getReach() {
		Rectangle all = new Rectangle(layout.size);
		for (Node node : moves.keySet()) {
			Rectangle box = placeOf(node);
			box.grow(EDGE, EDGE);
			all.add(box);
		}
		return all;
	}

	/** @return the room of a node's card, in the layout's coordinates, where the user has it */
	private Rectangle placeOf(Node node) {
		Rectangle box = new Rectangle(layout.boxes.get(node));
		Point move = moves.get(node);
		if (move != null) {
			box.translate(move.x, move.y);
		}
		return box;
	}

	// ---- a node as a shape

	/** @param text what stands under the name of a node's shape: its states, or what was observed */
	void setShapeText(Function<Node, String> text) {
		shapeText = text;
	}

	/** @return whether the node's shape can write this line under its name without cutting it */
	boolean fitsShape(Node node, String line) {
		return card.fitsShape(node, line);
	}

	boolean isShape(Node node) {
		return shapes.contains(node);
	}

	/** Shows these nodes as shapes, or with their bars again. */
	void setShapes(Collection<Node> some, boolean asShapes) {
		for (Node node : some) {
			if (asShapes) {
				shapes.add(node);
			} else {
				shapes.remove(node);
			}
		}
		focusedState = -1; // a shape shows no state that could have it
		describe();
		repaint();
	}

	/** @return where what shows of a node is inside the room of its card: all of the card, or the shape in its middle */
	private Rectangle inside(Node node) {
		Dimension room = layout.boxes.get(node).getSize();
		int height = heights.get(node);
		if (!shapes.contains(node)) {
			return new Rectangle(0, 0, room.width, height);
		}
		Dimension shape = card.getShapeSize(node, shapeText.apply(node));
		return new Rectangle((room.width - shape.width) / 2, Math.max(0, (height - shape.height) / 2), shape.width, shape.height);
	}

	/** Drags every selected card, or the one under the pointer, as far as the pointer went since the button went down. */
	private void drag(Point to) {
		int x = to.x - pressedAt.x, y = to.y - pressedAt.y;
		Dimension room = getModelSize();
		JViewport viewport = getScrollViewport();
		Dimension seen = viewport == null ? getSize() : viewport.getExtentSize();
		for (Map.Entry<Node, Point> each : dragged.entrySet()) {
			Rectangle box = layout.boxes.get(each.getKey());
			Rectangle inside = inside(each.getKey()); // the limits hold for the whole room, also around a shape
			if (getWidth() <= seen.width) {
				x = Math.min(x, room.width - EDGE - box.width - (each.getValue().x - inside.x));
			}
			if (getHeight() <= seen.height) {
				y = Math.min(y, room.height - EDGE - box.height - (each.getValue().y - inside.y));
			}
		}
		for (Map.Entry<Node, Point> each : dragged.entrySet()) { // after the other edges: these two always hold
			Rectangle inside = inside(each.getKey());
			x = Math.max(x, EDGE - (each.getValue().x - inside.x));
			y = Math.max(y, EDGE - (each.getValue().y - inside.y));
		}
		Map<Node, Point> places = new IdentityHashMap<Node, Point>();
		for (Map.Entry<Node, Point> each : dragged.entrySet()) {
			places.put(each.getKey(), new Point(each.getValue().x + x, each.getValue().y + y));
		}
		move(places);
	}

	/**
	 * Moves cards, and no other ones: neither does the drawing slide while cards are dragged, nor when they are let go. They stop at the left and the
	 * upper edge, and at the others too as long as the whole canvas can be seen. A canvas that scrolls gets larger instead.
	 *
	 * @param places where the upper left corner of each card, or shape, should be on the canvas
	 */
	private void move(Map<Node, Point> places) {
		Point shift = shift();
		places.forEach((node, place) -> {
			Rectangle box = layout.boxes.get(node);
			Rectangle inside = inside(node);
			moves.put(node, new Point(place.x - shift.x - inside.x - box.x, place.y - shift.y - inside.y - box.y));
		});
		reach = reach.union(getReach()); // it only grows: with less room, the other cards would slide
		setModelPreferredSize(layout.size);
		revalidate();
		repaint();
	}

	/** Moves the selected cards to one line. @param side {@link SwingConstants#LEFT}, <code>RIGHT</code>, <code>TOP</code> or <code>BOTTOM</code> */
	void align(int side) {
		Rectangle all = null;
		for (Node node : selection) {
			all = all == null ? boxOf(node) : all.union(boxOf(node));
		}
		for (Node node : selection) { // no room goes past the left or the upper edge: the canvas would slide
			Rectangle inside = inside(node);
			if (side == SwingConstants.LEFT && all.x < EDGE + inside.x) {
				all.width -= EDGE + inside.x - all.x;
				all.x = EDGE + inside.x;
			} else if (side == SwingConstants.TOP && all.y < EDGE + inside.y) {
				all.height -= EDGE + inside.y - all.y;
				all.y = EDGE + inside.y;
			}
		}
		Map<Node, Point> places = new IdentityHashMap<Node, Point>();
		for (Node node : selection) {
			Rectangle box = boxOf(node);
			places.put(node, new Point(side == SwingConstants.LEFT ? all.x : side == SwingConstants.RIGHT ? all.x + all.width - box.width : box.x,
					side == SwingConstants.TOP ? all.y : side == SwingConstants.BOTTOM ? all.y + all.height - box.height : box.y));
		}
		moveSelected(places);
	}

	/** Makes the gaps between the selected cards equal. The first and the last one stay. @param across from left to right, otherwise from the top down */
	void distribute(boolean across) {
		List<Node> inOrder = new ArrayList<Node>(selection);
		inOrder.sort(Comparator.comparingDouble(node -> across ? boxOf(node).getCenterX() : boxOf(node).getCenterY()));
		Rectangle first = boxOf(inOrder.get(0)), last = boxOf(inOrder.get(inOrder.size() - 1));
		double gap = across ? last.getMaxX() - first.x : last.getMaxY() - first.y;
		for (Node node : inOrder) {
			gap -= across ? boxOf(node).width : boxOf(node).height;
		}
		gap /= inOrder.size() - 1;
		Map<Node, Point> places = new IdentityHashMap<Node, Point>();
		double next = across ? first.x : first.y;
		for (Node node : inOrder) {
			Rectangle box = boxOf(node);
			places.put(node, across ? new Point((int) Math.round(next), box.y) : new Point(box.x, (int) Math.round(next)));
			next += gap + (across ? box.width : box.height);
		}
		moveSelected(places);
	}

	private void moveSelected(Map<Node, Point> places) {
		places.entrySet().removeIf(each -> boxOf(each.getKey()).getLocation().equals(each.getValue()));
		if (!places.isEmpty() && moveListener != null) {
			move(places);
			moveListener.run();
		}
	}

	private void stopDragging() {
		if (dragging) {
			dragging = false;
			setAutoscrolls(false);
			setCursor(null);
		}
		if (band != null) {
			band = null;
			setAutoscrolls(false);
			repaint();
		}
	}

	private void raise(Node node) {
		if (stack.removeIf(other -> other == node)) { // two nodes with the same name are equal
			stack.add(node);
		}
	}

	/** Without the room that a moved card has left again. */
	@Override
	public void zoomToFit(double largest) {
		reach = getReach();
		super.zoomToFit(largest);
	}

	/** Opens without the room of a moved card too. */
	@Override
	public void zoomToOpen(Supplier<Rectangle> keepInView) {
		reach = getReach();
		super.zoomToOpen(keepInView);
	}

	/** A change of the look and feel changes the fonts, and so the cards. */
	@Override
	public void updateUI() {
		super.updateUI();
		if (layout != null) { // null while the constructor of the superclass calls this
			arrange();
		}
	}

	/** @return whether this very node is on the canvas, and the filter doesn't hide it */
	public boolean shows(Node node) {
		return node != null && layout.boxes.containsKey(node) && !hidden.contains(node);
	}

	/**
	 * Hides the other cards. Those that stay keep their places. What is hidden isn't selected any more.
	 *
	 * @param shown the nodes to show; null for all of them
	 * @param links pairs of these nodes that are connected through hidden nodes only: each gets a dashed line
	 */
	void setShownOnly(Collection<Node> shown, Collection<Node[]> links) {
		stopDragging();
		hovered = pressed = null;
		hidden.clear();
		this.links = new ArrayList<Node[]>();
		if (shown != null) {
			hidden.addAll(nodes);
			for (Node node : shown) {
				hidden.remove(node);
			}
			for (Node[] link : links) { // one line for both ways, or the gaps of one would fill those of the other
				if (this.links.stream().noneMatch(other -> other[0] == link[1] && other[1] == link[0] || other[0] == link[0] && other[1] == link[1])) {
					this.links.add(link);
				}
			}
		}
		setSelectedNodes(getSelectedNodes());
	}

	/** @return what paints the cards for a page or a file: at 100%, whatever the zoom, without what only the screen shows */
	JComponent getPicture() {
		Rectangle all = getPictureBounds();
		JComponent picture = new JComponent() {
			private static final long serialVersionUID = 1L;

			@Override
			public void paint(Graphics g0) {
				Graphics2D g = (Graphics2D) g0.create();
				g.clipRect(0, 0, getWidth(), getHeight());
				g.setColor(BeliefCanvas.this.getBackground());
				g.fillRect(0, 0, getWidth(), getHeight());
				Rectangle now = getPictureBounds(); // the cards stand in the middle of the canvas, which can have another size by now
				g.translate(-now.x, -now.y);
				onPaper = true;
				setGridSuppressed(true); // the dots are for the screen
				try {
					paintAtActualSize(g);
				} finally {
					setGridSuppressed(false);
					onPaper = false;
					g.dispose();
				}
			}
		};
		picture.setSize(all.width, all.height);
		return picture;
	}

	/** @return where the cards and the arcs that show are, with a margin */
	private Rectangle getPictureBounds() {
		Rectangle all = null;
		for (Node node : nodes) {
			if (shows(node)) {
				all = all == null ? getCard(node) : all.union(getCard(node));
			}
		}
		if (all == null) {
			return new Rectangle(1, 1);
		}
		for (BeliefLayout.Arc arc : layout.arcs) {
			if (shows(arc.parent) && shows(arc.child) && !isStraight(arc)) {
				all = all.union(arc.path.getBounds()); // it can go round other cards
			}
		}
		all.grow(BeliefLayout.MARGIN, BeliefLayout.MARGIN);
		Point shift = shift();
		all.translate(shift.x, shift.y);
		return all;
	}

	/** @return whether the arc goes straight from card to card, because one of them was moved or because there is nothing between them */
	private boolean isStraight(BeliefLayout.Arc arc) {
		return arc.straight || moves.containsKey(arc.parent) || moves.containsKey(arc.child)
				|| shapes.contains(arc.parent) || shapes.contains(arc.child);
	}

	/** @return the selected node; null if there is none, or more than one */
	public Node getSelectedNode() {
		return selection.size() == 1 ? selected : null;
	}

	/** @return every selected node, in the order in which they were selected */
	List<Node> getSelectedNodes() {
		return new ArrayList<Node>(selection);
	}

	/** Selects a node without telling the change listeners. @param node one that isn't on the canvas selects none */
	public void setSelectedNode(Node node) {
		setSelectedNodes(Collections.singletonList(node));
	}

	/** Selects these nodes, and no others, without telling the change listeners. Those that aren't on the canvas are left out. */
	void setSelectedNodes(Collection<Node> nodes) {
		Node before = selected;
		List<Node> next = new ArrayList<Node>(nodes);
		next.removeIf(node -> !shows(node));
		selection.clear();
		selection.addAll(next);
		selected = next.isEmpty() ? null : next.get(next.size() - 1);
		if (selected != before || next.size() > 1) {
			focusedState = -1;
		}
		next.forEach(this::raise);
		describe();
		repaint();
	}

	private boolean isSelected(Node node) {
		for (Node each : selection) {
			if (each == node) { // two nodes with the same name are equal
				return true;
			}
		}
		return false;
	}

	/** <i>Select All</i>. */
	void selectAll() {
		select(new ArrayList<Node>(nodes));
	}

	/** @return where the selected card is drawn on this canvas, or null */
	Rectangle getSelectedBox() {
		if (selected == null || !shows(selected)) {
			return null;
		}
		return CanvasZoom.toView(boxOf(selected), getZoom());
	}

	/** Brings a node to the middle of what can be seen, also right after {@link #setNodes(Collection, Function)}. */
	public void showNode(Node node) {
		JViewport viewport = getScrollViewport();
		if (!shows(node) || viewport == null) {
			return;
		}
		// other nodes give the canvas another size, which it only gets with the next layout: the old one could end before the node (#3936)
		Dimension preferred = getPreferredSize(), room = viewport.getExtentSize();
		setSize(Math.max(preferred.width, room.width), Math.max(preferred.height, room.height));
		Rectangle box = boxOf(node);
		Point2D centre = toView(new Point2D.Double(box.getCenterX(), box.getCenterY()));
		Dimension extent = viewport.getExtentSize(), size = getSize();
		viewport.setViewPosition(new Point(
				Math.max(0, Math.min((int) centre.getX() - extent.width / 2, size.width - extent.width)),
				Math.max(0, Math.min((int) centre.getY() - extent.height / 2, size.height - extent.height))));
	}

	/** @param observer is told that a state was clicked; null if the numbers can only be read */
	public void setObserver(Observer observer) {
		this.observer = observer;
	}

	/** @param menu opens with a right-click, and with the menu key for the selected node */
	void setMenu(StateMenu menu) {
		this.menu = menu;
		StateMenu.onKeys(this, () -> {
			if (selected != null) {
				Rectangle box = boxOf(selected);
				int row = card.getStatesShown(selected).indexOf(focusedState);
				Point2D at = toView(new Point2D.Double(box.x + 12, row < 0 ? box.y + 26
						: box.y + NodeStyle.HEADER_HEIGHT + (row + 1) * NodeStyle.STATE_ROW_HEIGHT));
				menu.open(this, new Point((int) at.getX(), (int) at.getY()), selected, row < 0 ? -1 : focusedState);
			}
		});
	}

	/** @return whether the event asks for a menu, which is open then if there is something under the pointer */
	private boolean opensMenu(MouseEvent e) {
		if (menu == null || !e.isPopupTrigger()) {
			return false;
		}
		Node node = nodeAt(e.getPoint());
		if (node != null) {
			Point2D at = toView(e.getPoint());
			menu.open(this, new Point((int) at.getX(), (int) at.getY()), node, stateAt(node, e.getPoint()));
		}
		return true;
	}

	/** @param listener is told when the user selects a node, or none with a click beside the cards of Core 5.0 */
	public void addChangeListener(ChangeListener listener) {
		listenerList.add(ChangeListener.class, listener);
	}

	public void removeChangeListener(ChangeListener listener) {
		listenerList.remove(ChangeListener.class, listener);
	}

	private void select(Node node) {
		select(Collections.singletonList(node));
	}

	private void select(Collection<Node> nodes) {
		setSelectedNodes(nodes);
		ChangeEvent event = new ChangeEvent(this);
		for (ChangeListener listener : listenerList.getListeners(ChangeListener.class)) {
			listener.stateChanged(event);
		}
	}

	/**
	 * The arrangement has its own margins and stands in the middle, so the canvas never needs to be larger than that. Without this, each zoom would
	 * count the empty space around the cards as a part of the network.
	 */
	@Override
	protected void setModelPreferredSize(Dimension model, Dimension reach) {
		Dimension size = this.reach == null ? model : this.reach.getSize(); // null while the constructor of the superclass calls this
		super.setModelPreferredSize(size, this.reach == null ? reach : size);
	}

	/** What is smaller than the canvas stands in its middle, as far as there is room for the cards that were moved. */
	private Point shift() {
		Dimension room = getModelSize();
		return new Point(shift(room.width, layout.size.width, reach.x, reach.x + reach.width),
				shift(room.height, layout.size.height, reach.y, reach.y + reach.height));
	}

	private static int shift(int room, int size, int from, int to) {
		return Math.max(-from, Math.min((room - size) / 2, room - to));
	}

	/** @return where a node's card is, in the canvas's own coordinates at 100%; null if it isn't shown */
	public Rectangle boxOf(Node node) {
		if (!shows(node)) {
			return null;
		}
		Rectangle box = getCard(node);
		Point shift = shift();
		box.translate(shift.x, shift.y);
		return box;
	}

	@Override
	public Rectangle getContentBounds() {
		if (nodes.isEmpty()) {
			return null;
		}
		Rectangle all = new Rectangle(reach);
		Point shift = shift();
		all.translate(shift.x, shift.y);
		return all;
	}

	@Override
	protected List<Rectangle> getNodeBounds() {
		return nodes.stream().filter(this::shows).map(this::boxOf).collect(Collectors.toList());
	}

	private Node nodeAt(Point point) {
		for (int i = stack.size() - 1; i >= 0; i--) {
			if (shows(stack.get(i)) && boxOf(stack.get(i)).contains(point)) {
				return stack.get(i);
			}
		}
		return null;
	}

	/** @return the state that a click at this point observes, or -1 */
	private int stateAt(Node node, Point point) {
		return node == null || observer == null || shapes.contains(node) || !beliefs.isObservable(node) ? -1
				: card.getStateAt(node, boxOf(node), point.x, point.y);
	}

	@Override
	public void mousePressed(MouseEvent e) { // in the canvas's own coordinates, whatever the zoom
		clicking = true; // until the button is let go, because the focus comes later
		focusShown = false;
		focusedState = -1; // whoever goes on with the mouse has left it
		describe();
		repaint();
		requestFocusInWindow(FocusEvent.Cause.MOUSE_EVENT);
		boolean moved = dragging;
		stopDragging();
		pressed = null;
		pressedAt = null; // only what follows can begin a drag
		if (moved) { // another button ends the drag, and the card stays where it is
			moveListener.run();
		}
		if (opensMenu(e)) {
			return;
		}
		if (excludes(e)) {
			if (e.getClickCount() == 2) {
				Node node = nodeAt(e.getPoint());
				int state = stateAt(node, e.getPoint());
				if (state >= 0) {
					((ExcludingObserver) observer).stateExcluded(node, state);
				}
			}
			return;
		}
		if (!SwingUtilities.isLeftMouseButton(e) || e.getClickCount() > 1) {
			return;
		}
		Node node = nodeAt(e.getPoint());
		if (words != null && e.isShiftDown()) { // adds a card to the others, or takes it out; also on a state, which isn't observed then
			if (node != null) {
				List<Node> changed = getSelectedNodes();
				if (!changed.removeIf(other -> other == node)) {
					changed.add(node);
				}
				select(changed);
			}
			return;
		}
		pressedState = stateAt(node, e.getPoint());
		pressed = node;
		pressedAt = e.getPoint();
		if (node != null && pressedState < 0) {
			if (selection.size() < 2 || !isSelected(node)) { // otherwise they may be dragged together
				select(node);
			}
		} else if (node == null && words != null && selected != null) {
			select(Collections.<Node>emptyList());
		}
	}

	private boolean excludes(MouseEvent e) {
		return observer instanceof ExcludingObserver && SwingUtilities.isLeftMouseButton(e) && Shortcuts.isMenuShortcutDown(e);
	}

	/** Not at the click event, which Swing leaves out when the pointer moved a little. */
	@Override
	public void mouseReleased(MouseEvent e) {
		clicking = false;
		if (dragging) {
			drag(e.getPoint()); // while Swing scrolls by itself, it leaves out the last drags
			stopDragging();
			pressed = null;
			mouseMoved(e); // the pointer may be on a state now
			moveListener.run();
			return;
		}
		if (band != null) {
			stretch(e.getPoint());
			Rectangle frame = band;
			stopDragging();
			List<Node> inside = new ArrayList<Node>(nodes);
			inside.removeIf(node -> !shows(node) || !frame.contains(boxOf(node)));
			if (!inside.isEmpty()) {
				select(inside);
			}
			mouseMoved(e);
			return;
		}
		if (opensMenu(e)) {
			pressed = null;
			return;
		}
		Node node = pressed;
		pressed = null;
		if (node != null && pressedState < 0 && selection.size() > 1) { // it wasn't dragged with the others, so it was only clicked
			select(node);
		}
		if (node != null && pressedState < 0 && clickListener != null) {
			clickListener.run();
		}
		if (node != null && pressedState >= 0 && boxOf(node).contains(e.getPoint()) && stateAt(node, e.getPoint()) == pressedState) {
			observer.stateClicked(node, pressedState);
		}
	}

	/** Drags a card, also by one of its states, which then isn't observed, and with it the others if it is one of several selected ones. Beside the cards, it draws a frame. */
	@Override
	public void mouseDragged(MouseEvent e) {
		if (!SwingUtilities.isLeftMouseButton(e) || pressedAt == null) {
			return;
		}
		boolean far = e.getPoint().distance(pressedAt) * getZoom() >= DRAG_FROM; // a hand that isn't quite still clicks
		if (pressed == null) {
			if (band != null || far && words != null) {
				setAutoscrolls(true);
				stretch(e.getPoint());
			}
			return;
		}
		if (moveListener == null) {
			return;
		}
		if (!dragging) {
			if (!far) {
				return;
			}
			dragging = true;
			hover(null, -1);
			setCursor(Cursor.getPredefinedCursor(Cursor.MOVE_CURSOR));
			setAutoscrolls(true);
			if (!isSelected(pressed)) {
				select(pressed);
			}
			dragged.clear();
			for (Node node : selection) {
				dragged.put(node, boxOf(node).getLocation());
			}
		}
		drag(e.getPoint());
	}

	private void stretch(Point to) {
		band = new Rectangle(pressedAt);
		band.add(to);
		repaint();
	}

	@Override
	public void mouseMoved(MouseEvent e) {
		Node node = nodeAt(e.getPoint());
		hover(node, stateAt(node, e.getPoint()));
	}

	@Override
	public void mouseExited(MouseEvent e) {
		hover(null, -1);
	}

	private void hover(Node node, int state) {
		if (node != hovered || state != hoveredState) {
			hovered = node;
			hoveredState = state;
			setCursor(state >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
			repaint();
		}
	}

	@Override
	public String getToolTipText(MouseEvent e) { // Swing asks with the place on the screen, not on the canvas
		Point2D point = toModel(e.getPoint());
		Node node = nodeAt(new Point((int) point.getX(), (int) point.getY()));
		if (node == null) {
			return null;
		}
		String hint = beliefs.getHint(node);
		return !isNameCut(node) ? hint : hint == null ? beliefs.getName(node) : beliefs.getName(node) + ". " + hint;
	}

	/** @return whether the node's card, or its shape, can't show its whole name */
	boolean isNameCut(Node node) {
		return shapes.contains(node) ? card.isShapeNameCut(node, inside(node).width) : card.isNameCut(node, boxOf(node).width); // as wide as it was laid out
	}

	/** A tooltip that shows a name as it is. */
	@Override
	public JToolTip createToolTip() {
		JToolTip tip = super.createToolTip();
		tip.putClientProperty("html.disable", true);
		return tip;
	}

	/** @return the nearest node in a direction from the selected one, or the first of the top row when none is selected; null for none */
	Node nodeTowards(int right, int down) {
		Rectangle from = boxOf(selected);
		Node nearest = null;
		double least = Double.MAX_VALUE;
		for (Node node : nodes) {
			if (node == selected || !shows(node)) {
				continue;
			}
			Rectangle box = boxOf(node);
			double far;
			if (from == null) {
				far = box.y * 100000.0 + box.x;
			} else {
				double x = box.getCenterX() - from.getCenterX(), y = box.getCenterY() - from.getCenterY();
				double ahead = x * right + y * down, aside = Math.abs(x * down) + Math.abs(y * right);
				if (ahead <= 0) {
					continue;
				}
				far = ahead + 2 * aside; // one that is straight ahead comes before a closer one that is off to a side
			}
			if (far < least) {
				least = far;
				nearest = node;
			}
		}
		return nearest;
	}

	@Override
	public void DeleteSelectedShape() {
		// nothing can be deleted here
	}

	/** @return the card as it is now, in the layout's coordinates */
	private Rectangle getCard(Node node) {
		Rectangle box = placeOf(node);
		Rectangle inside = inside(node);
		return new Rectangle(box.x + inside.x, box.y + inside.y, inside.width, inside.height);
	}

	boolean isOutOfDate() {
		return outOfDate;
	}

	/** @param old whether the beliefs are from before the last change, which fades them */
	void setOutOfDate(boolean old) {
		if (old != outOfDate) {
			outOfDate = old;
			repaint();
		}
	}

	@Override
	public void paintComponent(Graphics g0) {
		super.paintComponent(g0);
		Graphics2D g = (Graphics2D) g0.create();
		try {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			CanvasPalette palette = CanvasPalette.current();
			Point shift = shift();
			g.translate(shift.x, shift.y);
			boolean picture = isPaintingFile(); // which shows no selection, focus or pointer
			for (int pass = 0; pass < 2; pass++) { // those of the selected node last, so that no other arc covers them
				for (BeliefLayout.Arc each : layout.arcs) {
					if (!shows(each.parent) || !shows(each.child)) {
						continue;
					}
					BeliefLayout.Arc arc = isStraight(each)
							// to the cards as they are now, which can be lower than their room
							? BeliefLayout.Arc.straight(each.parent, each.child, getCard(each.parent), getCard(each.child)) : each;
					boolean marked = !picture && (isSelected(arc.child) || isSelected(arc.parent));
					if (marked == (pass == 1)) {
						g.setColor(marked ? palette.accent() : palette.arc());
						g.setStroke(NodeStyle.ARC_STROKE);
						g.draw(arc.path);
						Rectangle from = layout.boxes.get(arc.parent);
						if (!arc.straight && heights.get(arc.parent) < from.height) { // the path begins below the room of the card
							g.draw(new Line2D.Double(from.getCenterX(), from.y + heights.get(arc.parent) - 1, from.getCenterX(), from.getMaxY()));
						}
						if (!arc.straight && arc.child instanceof UtilityNode) { // down to the diamond, which is below the top of its box
							Rectangle to = getCard(arc.child);
							double tipY = to.y + to.height / 2.0 * Math.min(1, Math.abs(arc.tipX - to.getCenterX()) / (to.width / 2.0));
							g.draw(new Line2D.Double(arc.tipX, arc.tipY - 7, arc.tipX, tipY - 7));
							g.fill(NodeStyle.arrowHead(arc.tipX, tipY - 20, arc.tipX, tipY, NodeStyle.ARC_STROKE.getLineWidth()));
						} else {
							g.fill(NodeStyle.arrowHead(arc.fromX, arc.fromY, arc.tipX, arc.tipY, NodeStyle.ARC_STROKE.getLineWidth()));
						}
					}
				}
			}
			g.setColor(palette.arc());
			g.setStroke(LINK_STROKE);
			for (Node[] link : links) {
				BeliefLayout.Arc line = BeliefLayout.Arc.straight(link[0], link[1], getCard(link[0]), getCard(link[1]));
				BeliefLayout.Arc back = BeliefLayout.Arc.straight(link[1], link[0], getCard(link[1]), getCard(link[0]));
				g.draw(new Line2D.Double(back.tipX, back.tipY, line.tipX, line.tipY)); // no arrowhead: it stands for a path, not for an arc
			}
			for (Node node : stack) {
				if (!shows(node)) {
					continue;
				}
				Rectangle box = getCard(node);
				if (g.hitClip(box.x - 8, box.y - 8, box.width + 16, box.height + 16)) { // a large network has many outside
					if (shapes.contains(node)) {
						card.paintShape(g, node, box, shapeText.apply(node), !picture && isSelected(node));
					} else {
						card.paint(g, node, box, !picture && isSelected(node), !picture && node == hovered ? hoveredState : -1);
					}
					if (focusShown && !picture && node == selected) {
						card.paintFocus(g, node, box, focusedState); // without words, its states have the focus in NodeBars
					}
				}
			}
			if (outOfDate && !onPaper) { // the numbers are old ones: a veil of the background's colour
				g.setColor(NodeStyle.withAlpha(palette.canvas(), 90));
				Rectangle all = g.getClipBounds();
				g.fill(all != null ? all : new Rectangle(-shift.x, -shift.y, getWidth(), getHeight()));
			}
			if (band != null && !picture) {
				g.translate(-shift.x, -shift.y);
				g.setColor(palette.selectionFill());
				g.fill(band);
				g.setColor(palette.accent());
				g.setStroke(new BasicStroke(1));
				g.draw(band);
			}
		} finally {
			g.dispose();
		}
	}
}
