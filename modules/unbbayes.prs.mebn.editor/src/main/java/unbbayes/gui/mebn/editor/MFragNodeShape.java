package unbbayes.gui.mebn.editor;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleContext;
import javax.accessibility.AccessibleRole;
import javax.swing.JMenuItem;
import javax.swing.JPopupMenu;
import javax.swing.SwingUtilities;

import unbbayes.draw.CanvasPalette;
import unbbayes.draw.INodeHolderShape;
import unbbayes.draw.NodeNameFit;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.UCanvas;
import unbbayes.draw.UShapeMultiEntityNode;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * A resident, input, context or variable node on the new editor's canvas (#2878), with the shape and the colours of
 * {@link NodeLook}. Below its name a resident node says its states, and an input node says where the node that it copies is
 * defined; a click on that opens it.
 * <p>
 * The node grows to show its name, and never writes that size to the model: opening a model must not change it. The size in the
 * model, which the classic editor sets, is the least that it has here.
 */
class MFragNodeShape extends UShapeMultiEntityNode implements INodeHolderShape {

	private static final long serialVersionUID = 1L;

	/** How many states a resident node names before it only counts them. */
	static final int STATES_NAMED = 4;

	/** The curve of a number, and the room it takes to the left of the text. */
	private static final int CURVE_WIDTH = 22, CURVE_HEIGHT = 14, CURVE_ROOM = 32;
	private static final int SIDE = 14, ABOVE = 7, MIN_HEIGHT = 28;
	/** The accent line of a selected node, and the line of the others. */
	private static final float SELECTED_LINE = 2f, LINE = 1.5f;

	/** What a node on the canvas asks of the editor. */
	interface Host {

		/** Shows this node in its MFrag, and selects it. */
		void openHome(ResidentNode node);

		/** Adds what can be done with this node to its menu. */
		void fillMenu(JPopupMenu menu, Node node);

		/** @return whether the user may move nodes now */
		boolean canMove();

		/** The user moves a node, so what is on the canvas is now how the user wants it. */
		void nodeMoved();

		/** The user presses on a node, before anything can move. */
		void nodePressed();

		/** The user let go of the mouse on the node that was pressed, after {@link #nodeDropped} if it moved. */
		void nodeReleased();

		/** The user let go of a node that was dragged. */
		void nodeDropped(MFragNodeShape shape);
	}

	private final transient Host host;
	private final Words words;
	private final Part part;
	private List<String> lines = new ArrayList<String>();
	private String detail;
	/** Where the line about the input's home is, in this component; null when there is none. */
	private Rectangle link;
	private boolean overLink;
	/** Where the canvas put this node; null once the place is the model's. */
	private Point placed;
	private Point pressedAt;

	/** Off in a drawing that leaves the states of resident nodes out. */
	private final boolean states;

	MFragNodeShape(UCanvas canvas, Node node, Words words, Host host) {
		this(canvas, node, words, host, true);
	}

	MFragNodeShape(UCanvas canvas, Node node, Words words, Host host, boolean states) {
		super(canvas, node, (int) node.getPosition().x, (int) node.getPosition().y, node.getWidth(), node.getHeight());
		this.host = host;
		this.words = words;
		part = Part.of(node);
		this.states = states;
		fit();
		placed = getLocation();
	}

	// ---- what it says ----

	/** @return the resident node that an input node copies, or null */
	static ResidentNode homeOf(Node node) {
		Object copied = node instanceof InputNode ? ((InputNode) node).getInputInstanceOf() : null;
		return copied instanceof ResidentNode && ((ResidentNode) copied).getMFrag() != null ? (ResidentNode) copied : null;
	}

	/** @param most how many states a resident node may name; it counts the others */
	private String detailOf(int most) {
		if (part == Part.INPUT) {
			ResidentNode home = homeOf(getNode());
			return home == null ? null : words.get("from", home.getMFrag().getName());
		}
		if (part != Part.RESIDENT || !this.states) {
			return null;
		}
		if (NodeEdits.isNumber((ResidentNode) getNode())) {
			return NodeEdits.numberOf((ResidentNode) getNode(), words);
		}
		List<StateLink> states = ((ResidentNode) getNode()).getPossibleValueLinkList();
		StringBuilder said = new StringBuilder();
		int named = Math.min(most, states.size());
		for (StateLink state : states.subList(0, named)) {
			said.append(said.length() == 0 ? "" : " \u00b7 ").append(state.getState().getName());
		}
		if (named < states.size()) {
			said.append(named == 0 ? "" : " ").append(words.get(named == 0 ? "someStates" : "moreStates", states.size() - named));
		}
		return states.isEmpty() ? words.get("noStates") : said.toString();
	}

	/** @return the line below the name as it is shown, or null; for tests */
	String getDetail() {
		return detail;
	}

	/** @return how much room the curve of a number takes; 0 for the other nodes */
	private int curveRoom() {
		return part == Part.RESIDENT && NodeEdits.isNumber((ResidentNode) getNode()) ? CURVE_ROOM : 0;
	}

	private Font nameFont() {
		Font font = NodeStyle.labelFont();
		return part == Part.RESIDENT ? font.deriveFont(Font.BOLD) : font;
	}

	private static Font detailFont() {
		return NodeStyle.labelFont().deriveFont(11f);
	}

	/** Reads the node, and takes the size that shows it. */
	private void fit() {
		FontMetrics name = getFontMetrics(nameFont()), small = getFontMetrics(detailFont());
		int insets = 2 * (SIDE + (part == Part.INPUT ? NodeLook.SLANT : 0)) + curveRoom();
		String label = Part.label(getNode(), words);
		String whole = detailOf(Integer.MAX_VALUE);
		detail = detailOf(STATES_NAMED);
		// the count is never cut: fewer states are named until it fits
		for (int named = STATES_NAMED - 1; states && part == Part.RESIDENT && named >= 0
				&& small.stringWidth(detail) > NodeNameFit.MAX_WIDTH - insets; named--) {
			detail = detailOf(named);
		}
		int least = getNode().getWidth() - 2 * GAP;
		if (detail != null) {
			least = Math.max(least, Math.min(NodeNameFit.MAX_WIDTH, small.stringWidth(detail) + insets));
		}
		NodeNameFit fit = NodeNameFit.of(label, name, least, insets);
		lines = fit.getLines();
		detail = NodeStyle.fit(small, detail, fit.getWidth() - insets);
		int high = 2 * ABOVE + lines.size() * name.getHeight() + (detail == null ? 0 : small.getHeight())
				+ (part == Part.CONTEXT ? NodeLook.ROOF : 0);
		high = Math.max(high, Math.max(MIN_HEIGHT, getNode().getHeight() - 2 * GAP));
		setBounds(getX(), getY(), fit.getWidth() + 2 * GAP, high + 2 * GAP);

		boolean cut = fit.getTooltip() != null || whole != null && !whole.equals(detail);
		putClientProperty("html.disable", Boolean.TRUE);
		setToolTipText(cut ? whole == null ? label : label + ": " + whole : null);
		getAccessibleContext().setAccessibleName(words.get(part.key) + " " + label + (whole == null ? "" : ", " + whole));
	}

	/** The node was edited: it is read again. */
	@Override
	public void update() {
		super.update();
		updateNodeInformation();
		if (words != null) { // null while the constructor above this one runs
			fit();
		}
		repaint();
	}

	/** Core's shapes have none, so a screen reader says nothing about them. This one is a label with the node's kind and text. */
	@Override
	public AccessibleContext getAccessibleContext() {
		if (accessibleContext == null) {
			accessibleContext = new AccessibleJComponent() {

				private static final long serialVersionUID = 1L;

				@Override
				public AccessibleRole getAccessibleRole() {
					return AccessibleRole.LABEL;
				}
			};
		}
		return accessibleContext;
	}

	// ---- how it looks ----

	Shape outline() {
		return NodeLook.outline(part, GAP, GAP, getWidth() - 2 * GAP - 1, getHeight() - 2 * GAP - 1);
	}

	@Override
	public void paintComponent(Graphics g0) {
		Graphics2D g = (Graphics2D) g0.create();
		g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
		g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
		CanvasPalette palette = CanvasPalette.current();
		Shape outline = outline();
		boolean selected = isShownSelected();
		if (selected) {
			NodeStyle.paintHalo(g, outline, palette);
		}
		// only the inside: the line still says the kind
		Color own = NodeLook.ownColour(part, getNode());
		g.setColor(own == null ? NodeLook.fill(part, palette) : own);
		g.fill(outline);
		g.setColor(selected ? palette.accent() : NodeLook.line(part, palette));
		float width = selected ? SELECTED_LINE : LINE;
		g.setStroke(NodeLook.isDashed(part)
				? new BasicStroke(width, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[] {5f, 3f}, 0f)
				: new BasicStroke(width));
		g.draw(outline);

		FontMetrics name = g.getFontMetrics(nameFont()), small = g.getFontMetrics(detailFont());
		int roof = part == Part.CONTEXT ? NodeLook.ROOF : 0;
		int high = lines.size() * name.getHeight() + (detail == null ? 0 : small.getHeight());
		int y = GAP + roof + (getHeight() - 2 * GAP - roof - high) / 2;
		int curve = curveRoom();
		if (curve > 0) {
			g.setStroke(NodeLook.CURVE_LINE); // in the colour of the outline
			g.setColor(own == null ? selected ? palette.accent() : NodeLook.line(part, palette) : palette.textOn(own));
			g.draw(NodeLook.curve(GAP + SIDE, (getHeight() - CURVE_HEIGHT) / 2.0, CURVE_WIDTH, CURVE_HEIGHT));
		}
		g.setFont(nameFont());
		g.setColor(own == null ? palette.text() : palette.textOn(own));
		for (String line : lines) {
			g.drawString(line, (getWidth() + curve - name.stringWidth(line)) / 2, y + name.getAscent());
			y += name.getHeight();
		}
		link = null;
		if (detail != null) {
			int wide = small.stringWidth(detail), x = (getWidth() + curve - wide) / 2;
			g.setFont(detailFont());
			g.setColor(own == null ? palette.mutedText() : palette.textOn(own));
			g.drawString(detail, x, y + small.getAscent());
			if (part == Part.INPUT) {
				link = new Rectangle(x - 3, y - 1, wide + 6, small.getHeight() + 2);
				if (overLink && !isPaintingFile()) {
					g.setStroke(new BasicStroke(1f));
					g.drawLine(x, y + small.getAscent() + 2, x + wide, y + small.getAscent() + 2);
				}
			}
		}
		g.dispose();
	}

	/** The halo and the accent line mark the selection. */
	@Override
	protected void paintSelectionFrame(Graphics g) {
		// nothing more
	}

	/** Arcs end at the outline itself. The point is on the canvas. */
	@Override
	public boolean contain(double x, double y) {
		return outline().contains(x - getGlobalX(), y - getGlobalY());
	}

	// ---- its size is its own ----

	@Override
	protected boolean isSizeStoredInNode() {
		return false;
	}

	/** Its size follows from its text, so it has no handles to change it. */
	@Override
	public boolean createResizeBtn() {
		return false;
	}

	@Override
	public void moveResizeBtn() {
		// no handles
	}

	/** @return where the node is drawn on the canvas, without the margin around it */
	Rectangle getBody() {
		return new Rectangle(getX() + GAP, getY() + GAP, getWidth() - 2 * GAP, getHeight() - 2 * GAP);
	}

	/** Gives the body this size at least; it stays where its corner is. */
	void atLeast(Dimension body) {
		setSize(Math.max(getWidth(), body.width + 2 * GAP), Math.max(getHeight(), body.height + 2 * GAP));
	}

	/** The canvas shows the node here, so that it covers no other. The model isn't told. */
	void place(Rectangle body) {
		placeAt(new Point(body.x - GAP, body.y - GAP));
	}

	/** Like {@link #place}, with the margin around the node in it. */
	void placeAt(Point corner) {
		placed = new Point(corner);
		setLocation(placed);
	}

	/** From now on this place is the model's too, because the user is arranging the nodes. */
	void keepPlace() {
		if (placed != null) {
			placed = null;
			super.copyBoundsToNode();
		}
	}

	/** A place is in whole pixels here, and not in every file. */
	boolean isWhereTheModelSays() {
		return getX() == Math.max(0, (int) getNode().getPosition().x) && getY() == Math.max(0, (int) getNode().getPosition().y);
	}

	/** Only a node that the user moved tells the model. */
	private boolean isWhereTheCanvasPutIt() {
		return placed != null && placed.equals(getLocation());
	}

	@Override
	public void componentMoved(ComponentEvent e) {
		if (getParent() != null && isWhereTheCanvasPutIt()) {
			getCanvas().onPositionChanged(this);
		} else {
			super.componentMoved(e);
			if (getParent() != null) {
				host.nodeMoved();
			}
		}
	}

	@Override
	public void copyBoundsToNode() {
		if (!isWhereTheCanvasPutIt()) {
			super.copyBoundsToNode();
		}
	}

	// ---- the mouse ----

	/** @return where the line that opens the input's home was painted, for tests */
	Rectangle getLink() {
		return link;
	}

	private boolean isOnLink(MouseEvent e) {
		return link != null && link.contains(e.getPoint());
	}

	private void setOverLink(boolean over) {
		if (over != overLink) {
			overLink = over;
			setCursor(Cursor.getPredefinedCursor(over ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
			repaint();
		}
	}

	@Override
	public void mouseMoved(MouseEvent e) {
		super.mouseMoved(e);
		setOverLink(isOnLink(e));
	}

	@Override
	public void mouseExited(MouseEvent e) {
		super.mouseExited(e);
		setOverLink(false);
	}

	@Override
	public void mouseClicked(MouseEvent e) {
		ResidentNode home = homeOf(getNode());
		if (SwingUtilities.isLeftMouseButton(e) && home != null && isOnLink(e)
				&& !UCanvas.STATE_CTRL.equals(getCanvas().getState())) {
			// after this event, because the canvas then shows another MFrag and this shape is gone
			SwingUtilities.invokeLater(() -> host.openHome(home));
			return;
		}
		super.mouseClicked(e);
	}

	@Override
	public void mousePressed(MouseEvent e) {
		pressedAt = getLocation();
		host.nodePressed();
		super.mousePressed(e);
	}

	@Override
	public void mouseDragged(MouseEvent e) {
		if (host.canMove()) {
			super.mouseDragged(e);
		}
	}

	@Override
	public void mouseReleased(MouseEvent e) {
		if (pressedAt != null && !pressedAt.equals(getLocation())) {
			host.nodeDropped(this); // first, so that the way to its free place is part of the same move
		}
		pressedAt = null;
		host.nodeReleased();
		super.mouseReleased(e);
	}

	/**
	 * The classic menu, without the size, which follows from the text, and the colour, which says the kind. Core adds the align
	 * commands to it.
	 */
	@Override
	public void createBasicPopupMenu() {
		popup.removeAll();
		host.fillMenu(popup, getNode());
		popup.addSeparator();
		JMenuItem across = new JMenuItem(resource.getString("popupDistributeHorizontally"));
		across.addActionListener(e -> getCanvas().redistributeUShapeProbabilisticNode());
		popup.add(across);
		JMenuItem down = new JMenuItem(resource.getString("popupDistributeVertically"));
		down.addActionListener(e -> getCanvas().redistributeUShapeProbabilisticNodeVertically());
		popup.add(down);
	}
}
