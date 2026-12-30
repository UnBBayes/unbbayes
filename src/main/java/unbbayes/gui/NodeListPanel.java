package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.FocusEvent;
import java.awt.event.FocusListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.text.MessageFormat;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

import javax.accessibility.AccessibleContext;
import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.JToolTip;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.event.ChangeEvent;
import javax.swing.event.ChangeListener;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.icons.FlatSearchIcon;
import com.formdev.flatlaf.ui.FlatUIUtils;
import com.formdev.flatlaf.util.UIScale;

import unbbayes.draw.BeliefCard;
import unbbayes.draw.NodeBeliefs;
import unbbayes.draw.NodeStyle;
import unbbayes.draw.CanvasPalette;
import unbbayes.draw.NamesPreference;
import unbbayes.gui.util.Shortcuts;
import unbbayes.prs.Node;
import unbbayes.util.PercentText;

/**
 * The list of a network's nodes, at the left of the canvas, with a field that filters it (Core 5.0, #2981). A row shows
 * the node's kind, its name and its short name. {@link #setTexts} puts other texts there, such as a node's most likely
 * state (#2881).
 * <p>
 * It shows the nodes it is given, in the order it is given them, and changes nothing in the network. The window calls
 * {@link #setNodes} again when nodes come, go or change their names, and {@link #setSelectedNode} when the selection
 * changes on the canvas. The change listeners are told only when the <i>user</i> chooses a node, so the two can follow
 * each other without a loop.
 * <p>
 * <b>Keyboard.</b> In the field, the down arrow goes to the list, Enter chooses the first node of the list, and Esc
 * clears the filter. In the list, the arrows choose a node, and Enter chooses the one with the
 * focus, also when it is selected already.
 * <p>
 * It needs nothing from the main window, and it follows a change of theme while it is open. Use it on the interface
 * thread, like every Swing component. It stands beside {@link EvidenceTree}, which plug-ins create themselves and which
 * keeps its behaviour.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public class NodeListPanel extends JPanel {

	private static final long serialVersionUID = 1L;

	private static final int ROW_HEIGHT = 25;

	private final JLabel title = new CutLabel();
	private final JTextField filter = new JTextField();
	private final DefaultListModel<Node> shown = new DefaultListModel<Node>();
	private final Rows list = new Rows(shown);
	private final JLabel nothing = new CutLabel();
	private final JScrollPane scroll = new JScrollPane(list, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED,
			JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);

	private final String noMatch;
	private final String empty;
	private List<Node> nodes = new ArrayList<Node>();
	private Node selected;
	/** What a row shows instead of the node's own name and short name; null for those. */
	private transient Function<Node, String> names, values;
	private transient Predicate<Node> observed = node -> false;
	/** why a node's table has to be corrected, or null if it doesn't */
	private transient Function<Node, String> wrong = node -> null;
	private boolean kindShown = true;
	private final String observedWord;
	private final JPanel head = new JPanel(new BorderLayout());
	private final JPanel titleLine = new JPanel(new BorderLayout());
	/** What the open nodes show; null for a list whose nodes can't be opened. */
	private transient NodeBeliefs beliefs;
	private transient PercentText percent;
	private transient BeliefCanvas.ExcludingObserver observer;
	private transient BeliefCanvas.StateMenu menu;
	/** The nodes that show their states. */
	private final transient Set<Node> open = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
	/** The nodes that stand in another list, so that this one has them only while somebody looks for a name. */
	private transient Predicate<Node> elsewhere = node -> false;
	private String allElsewhere = "";
	/** While this class changes the rows or the selection itself, which is no choice of the user. */
	private boolean changing;

	/** An empty list. */
	public NodeListPanel() {
		this(unbbayes.util.ResourceController.newInstance()
				.getBundle(unbbayes.gui.resources.GuiResources.class.getName()));
	}

	/** @param resource the words, from {@code unbbayes.gui.resources.GuiResources} */
	NodeListPanel(ResourceBundle resource) {
		super(new BorderLayout());
		title.setText(resource.getString("nodeListTitle"));
		noMatch = resource.getString("nodeListNoMatch");
		empty = resource.getString("nodeListEmpty");
		observedWord = resource.getString("nodeObserved");
		String filterName = resource.getString("nodeListFilter");
		filter.setName("filterNodes"); // the same in every language, for tests and picture scenarios
		filter.getAccessibleContext().setAccessibleName(filterName);
		filter.putClientProperty("JTextField.placeholderText", filterName);
		filter.putClientProperty("JTextField.showClearButton", true);
		list.setName("nodes");
		list.getAccessibleContext().setAccessibleName(title.getText());
		title.setLabelFor(list);

		head.setOpaque(false);
		titleLine.setOpaque(false);
		titleLine.add(title, BorderLayout.CENTER);
		head.add(titleLine, BorderLayout.NORTH);
		head.add(filter, BorderLayout.CENTER);
		head.add(nothing, BorderLayout.SOUTH);
		nothing.setVisible(false);
		add(head, BorderLayout.NORTH);
		scroll.setOpaque(false);
		scroll.getViewport().setOpaque(false);
		add(scroll, BorderLayout.CENTER);

		filter.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				showNodes();
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				showNodes();
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				// only the text counts
			}
		});
		filter.addActionListener(e -> {
			if (!shown.isEmpty()) {
				choose(shown.get(0));
				whenDone.run();
			}
		});
		onKey(filter, KeyEvent.VK_DOWN, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (!shown.isEmpty()) {
					list.requestFocusInWindow();
					if (list.isSelectionEmpty()) {
						choose(shown.get(0));
					}
				}
			}
		});
		onKey(filter, KeyEvent.VK_ESCAPE, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			/** Off when there is nothing to clear, so that Esc can mean something else to the window. */
			@Override
			public boolean isEnabled() {
				return !filter.getText().isEmpty();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				filter.setText("");
			}
		});
		onKey(list, KeyEvent.VK_ENTER, new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (!shown.isEmpty()) {
					choose(shown.get(list.rowWithFocus()));
					whenDone.run();
				}
			}
		});
		list.addMouseListener(new java.awt.event.MouseAdapter() {
			@Override
			public void mouseReleased(MouseEvent e) {
				int row = list.locationToIndex(e.getPoint());
				if (SwingUtilities.isLeftMouseButton(e) && row >= 0 && list.getCellBounds(row, row).contains(e.getPoint())) {
					SwingUtilities.invokeLater(() -> whenDone.run()); // later, because the row may be chosen after this
				}
			}
		});
		list.addListSelectionListener(e -> {
			// not while the mouse is still down on another row: the choice is made when it is let go
			if (!changing && !e.getValueIsAdjusting() && list.getSelectedValue() != null
					&& list.getSelectedValue() != selected) {
				choose(list.getSelectedValue());
			}
		});
		look();
	}

	private Runnable whenDone = () -> { };

	/** @param whenDone runs after a click on a row and after Enter, but not after the arrow keys: with them, somebody still looks */
	void setWhenDone(Runnable whenDone) {
		this.whenDone = whenDone;
	}

	private static void onKey(JComponent c, int key, AbstractAction action) {
		c.getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke(key, 0), "nodeList" + key);
		c.getActionMap().put("nodeList" + key, action);
	}

	/**
	 * Shows these nodes, in this order. The filter stays, and so does the selection if its node is still there.
	 *
	 * @param nodes the nodes; the list keeps a copy
	 */
	public void setNodes(Collection<? extends Node> nodes) {
		keep(nodes);
		if (this.nodes.isEmpty()) {
			filter.setText(""); // it is hidden now, and must not hide the first new node
		}
		showNodes();
	}

	private void keep(Collection<? extends Node> nodes) {
		this.nodes = new ArrayList<Node>(nodes);
		if (!containsSame(this.nodes, selected)) {
			selected = null;
		}
		open.removeIf(node -> !containsSame(this.nodes, node));
	}

	/** Shows these nodes and their new numbers. The rows stay where they are, as far as they can: nothing scrolls. */
	void update(Collection<? extends Node> nodes) {
		keep(nodes);
		List<Node> found = find();
		boolean same = found.size() == shown.size();
		for (int i = 0; same && i < found.size(); i++) {
			same = found.get(i) == shown.get(i);
		}
		if (same) {
			list.repaint();
		} else {
			fill(found);
			select(false);
		}
	}

	/**
	 * Lets the user open a node and see its states, each with its number and its bar, and observe them there.
	 * A double-click on a name, or the right and left arrows, open and close it.
	 */
	void setBeliefs(NodeBeliefs beliefs, PercentText percent, BeliefCanvas.ExcludingObserver observer, BeliefCanvas.StateMenu menu) {
		this.beliefs = beliefs;
		this.percent = percent;
		this.observer = observer;
		this.menu = menu;
		onKey(list, KeyEvent.VK_RIGHT, openWithKey(true));
		onKey(list, KeyEvent.VK_LEFT, openWithKey(false));
		BeliefCanvas.StateMenu.onKeys(list, () -> {
			if (!shown.isEmpty()) {
				Rectangle row = list.getCellBounds(list.rowWithFocus(), list.rowWithFocus());
				menu.open(list, new Point(UIScale.scale(20), row.y + UIScale.scale(ROW_HEIGHT)), shown.get(list.rowWithFocus()), -1);
			}
		});
	}

	private AbstractAction openWithKey(boolean opens) {
		return new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				if (!shown.isEmpty()) {
					setOpen(shown.get(list.rowWithFocus()), opens);
				}
			}
		};
	}

	/** @return a state's number in an opened node; empty for a node without numbers, such as a decision */
	String numberOf(Node node, int state) {
		return beliefs.hasNumbers(node) ? percent.format(beliefs.getBelief(node, state)) : "";
	}

	void setPercentText(PercentText percent) {
		this.percent = percent;
		list.repaint();
	}

	/** @return whether this node shows its states */
	boolean isOpen(Node node) {
		return open.contains(node) && (beliefs == null || !beliefs.isNumber(node)); // a number has no states to show
	}

	void setOpen(Node node, boolean opens) {
		if (opens ? open.add(node) : open.remove(node)) {
			list.measure();
		}
	}

	void setAllOpen(boolean opens) {
		open.clear();
		if (opens) {
			open.addAll(nodes);
		}
		list.measure();
	}

	/**
	 * @param elsewhere the nodes that the window shows in another list. This one has them only while the filter looks for something
	 * @param all       what it says when no other node is left. Call {@link #update} after it
	 */
	void setElsewhere(Predicate<Node> elsewhere, String all) {
		this.elsewhere = elsewhere;
		this.allElsewhere = all;
	}

	/** @param button stands at the right of the title */
	void setTitleButton(JComponent button) {
		titleLine.add(button, BorderLayout.EAST);
		look();
	}

	/**
	 * Shows other texts than the node's own names. Call it again when they change.
	 *
	 * @param names  the name of a node, which the filter searches too; null for the node's own. One that is too long is cut in the middle
	 * @param values what stands at the right of the name, such as <i>yes 70.2%</i>; null for the short name
	 */
	public void setTexts(Function<Node, String> names, Function<Node, String> values) {
		this.names = names;
		this.values = values;
		showNodes();
	}

	/** @param observed the nodes with a ✓ after the text at the right. Call {@link #setTexts} after it, and again when they change */
	/** @param reason what is wrong with a node's table, which puts a ! on its row, or null if nothing is */
	public void setWrong(Function<Node, String> reason) {
		this.wrong = reason;
		list.repaint();
	}

	public void setObserved(Predicate<Node> observed) {
		this.observed = observed;
	}

	/** @param shown whether each row begins with the shape of the node's kind; without it, which suits nodes of one kind, the names have more room */
	public void setKindShown(boolean shown) {
		kindShown = shown;
		list.repaint();
	}

	/** @return the node that is selected, also while the filter hides it; null if there is none */
	public Node getSelectedNode() {
		return selected;
	}

	/**
	 * Selects a node as the canvas did, without telling the change listeners.
	 *
	 * @param node one of the list's nodes; null, or a node that isn't in the list, for none
	 */
	public void setSelectedNode(Node node) {
		selected = containsSame(nodes, node) ? node : null;
		select();
	}

	/** Puts the cursor in the filter, for the window's find key, and selects what is in it. */
	public void focusFilter() {
		filter.requestFocusInWindow();
		filter.selectAll();
	}

	/** @return the field that filters the list */
	public JTextField getFilterField() {
		return filter;
	}

	/** @param listener is told when the user chooses a node, also when it was chosen already */
	public void addChangeListener(ChangeListener listener) {
		listenerList.add(ChangeListener.class, listener);
	}

	public void removeChangeListener(ChangeListener listener) {
		listenerList.remove(ChangeListener.class, listener);
	}

	/** @return the rows, for tests */
	JList<Node> getList() {
		return list;
	}

	private void choose(Node node) {
		selected = node;
		select();
		ChangeEvent event = new ChangeEvent(this);
		for (ChangeListener listener : listenerList.getListeners(ChangeListener.class)) {
			listener.stateChanged(event);
		}
	}

	/** Shows which row is selected, and brings it into view. */
	private void select() {
		select(true);
	}

	private void select(boolean show) {
		changing = true;
		try {
			int at = -1;
			for (int i = 0; i < shown.size(); i++) {
				if (shown.get(i) == selected) {
					at = i;
				}
			}
			if (at < 0) {
				list.clearSelection();
			} else {
				list.setSelectedIndex(at);
				if (show) {
					list.ensureIndexIsVisible(at);
				}
			}
		} finally {
			changing = false;
		}
	}

	private void showNodes() {
		fill(find());
		select();
	}

	private List<Node> find() {
		String wanted = simple(filter.getText().trim());
		List<Node> found = new ArrayList<Node>();
		for (Node node : nodes) {
			if (wanted.isEmpty() && elsewhere.test(node)) {
				continue;
			}
			if (simple(nameOf(node)).contains(wanted) || simple(String.valueOf(node.getName())).contains(wanted)) {
				found.add(node);
			}
		}
		return found;
	}

	private void fill(List<Node> found) {
		changing = true;
		try {
			shown.clear();
			for (Node node : found) {
				shown.addElement(node);
			}
		} finally {
			changing = false;
		}
		filter.setVisible(!nodes.isEmpty());
		nothing.setVisible(found.isEmpty());
		nothing.setText(nodes.isEmpty() ? empty : filter.getText().trim().isEmpty() ? allElsewhere : MessageFormat.format(noMatch, filter.getText().trim()));
		nothing.setBorder(BorderFactory.createEmptyBorder(nodes.isEmpty() ? 0 : UIScale.scale(12), 0, 0, 0));
		filter.getAccessibleContext().setAccessibleDescription(found.isEmpty() ? nothing.getText() : null);
		list.setFocusable(!found.isEmpty()); // without a row nothing could show the focus
	}

	/** By identity: two nodes with the same name are equal, and only one of them is meant. */
	private static boolean containsSame(List<Node> nodes, Node node) {
		for (Node each : nodes) {
			if (each == node) {
				return true;
			}
		}
		return false;
	}

	/** @return the text without capitals and accents, so that <i>no</i> finds <i>N&oacute;</i> */
	private static String simple(String text) {
		return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
	}

	/** @return the name that the list shows, for tests */
	String getNameOf(Node node) {
		return nameOf(node);
	}

	/** @return the name to show: the node's name from the file, or its short name when it has none, unless the window has another */
	private String nameOf(Node node) {
		if (names != null) {
			return names.apply(node);
		}
		return String.valueOf(NamesPreference.fullNameOf(node));
	}

	@Override
	public void updateUI() {
		super.updateUI();
		if (list != null) { // null while the constructor of the superclass calls this
			look();
		}
	}

	private void look() {
		title.setFont(PartButton.font(Font.BOLD, 13));
		titleLine.setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(titleLine.getComponentCount() > 1 ? 8 : 11), 0));
		nothing.setFont(PartButton.font(Font.PLAIN, 12.5f));
		setBorder(BorderFactory.createEmptyBorder(UIScale.scale(15), 0, 0, 0));
		head.setBorder(
				BorderFactory.createEmptyBorder(0, UIScale.scale(12), UIScale.scale(10), UIScale.scale(12)));
		filter.putClientProperty("JTextField.leadingIcon", new FlatSearchIcon()); // it keeps the colours it is made with
		scroll.setBorder(BorderFactory.createEmptyBorder());
		list.look();
		showNodes();
	}

	@Override
	protected void paintComponent(Graphics g) {
		CanvasPalette palette = CanvasPalette.current();
		title.setForeground(palette.text());
		nothing.setForeground(palette.mutedText());
		g.setColor(palette.nodeFill());
		g.fillRect(0, 0, getWidth(), getHeight());
	}

	/** The rows. */
	private class Rows extends JList<Node> {

		private static final long serialVersionUID = 1L;

		private final Row row = new Row();
		private boolean focused;
		/** Whether the last click began on a state, or opened a menu. Then its other clicks mean nothing to the rows, wherever they are by then. */
		private boolean onState;
		private transient Node pressedNode, hoveredNode;
		private int pressedState = -1, hoveredState = -1;

		Rows(DefaultListModel<Node> model) {
			super(model);
			setOpaque(false);
			setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
			setCellRenderer(row);
			setToolTipText(""); // registers it for tooltips; the text is decided when one is asked for
			addFocusListener(new FocusListener() {
				@Override
				public void focusGained(FocusEvent e) {
					focused = true;
					repaint();
				}

				@Override
				public void focusLost(FocusEvent e) {
					focused = false;
					repaint();
				}
			});
		}

		/** @return the selected row, or the first one, which the down arrow would choose */
		int rowWithFocus() {
			return Math.max(0, getSelectedIndex());
		}

		void look() {
			SwingUtilities.updateComponentTreeUI(row);
			row.look();
			measure();
			setFixedCellWidth(UIScale.scale(100));
			setBorder(BorderFactory.createEmptyBorder(0, 0, UIScale.scale(8), 0));
			setOpaque(false);
		}

		/** The rows get their heights again. They have a fixed one until a node is open, so that no row of a large network is measured. */
		void measure() {
			setFixedCellHeight(UIScale.scale(ROW_HEIGHT));
			if (!open.isEmpty()) {
				setFixedCellHeight(-1);
			}
			revalidate();
			repaint();
		}

		/** @return the state at this place of an open node, or -1 */
		private int stateAt(Point point) {
			Node node = nodeAt(point);
			if (node == null || !isOpen(node)) {
				return -1;
			}
			int at = locationToIndex(point), row = (point.y - getCellBounds(at, at).y) / UIScale.scale(ROW_HEIGHT) - 1;
			List<Integer> states = beliefs.getStates(node);
			return row >= 0 && row < states.size() ? states.get(row) : -1;
		}

		/** @return whether the event was about a state or asked for a menu, so that the row isn't selected */
		private boolean isDone(MouseEvent e) {
			Node node = nodeAt(e.getPoint());
			int state = stateAt(e.getPoint());
			if (e.isPopupTrigger()) {
				onState = true;
				pressedState = -1;
				if (node != null) {
					menu.open(this, e.getPoint(), node, state);
				}
				return true;
			}
			if (!SwingUtilities.isLeftMouseButton(e)) {
				return false;
			}
			boolean withKey = Shortcuts.isMenuShortcutDown(e);
			if (e.getID() == MouseEvent.MOUSE_PRESSED) {
				if (e.getClickCount() == 1) {
					onState = state >= 0;
					pressedNode = node;
					pressedState = withKey ? -1 : state;
				} else if (onState) {
					pressedState = -1;
					if (withKey && state >= 0 && e.getClickCount() == 2) {
						observer.stateExcluded(node, state);
					}
				} else if (state < 0 && node != null && e.getClickCount() == 2) {
					setOpen(node, !isOpen(node));
				}
				if (onState) {
					requestFocusInWindow();
				}
			} else if (e.getID() == MouseEvent.MOUSE_RELEASED && onState && pressedState >= 0) {
				int before = pressedState;
				pressedState = -1;
				if (node == pressedNode && state == before) {
					observer.stateClicked(node, state);
				}
			}
			return onState;
		}

		@Override
		protected void processMouseMotionEvent(MouseEvent e) {
			if (beliefs != null) {
				hover(nodeAt(e.getPoint()), stateAt(e.getPoint()));
				if (e.getID() == MouseEvent.MOUSE_DRAGGED && onState) {
					return; // it would select rows
				}
			}
			super.processMouseMotionEvent(e);
		}

		private void hover(Node node, int state) {
			if (node != hoveredNode || state != hoveredState) {
				hoveredNode = node;
				hoveredState = state;
				setCursor(state >= 0 ? Cursor.getPredefinedCursor(Cursor.HAND_CURSOR) : null);
				repaint();
			}
		}

		@Override
		public boolean getScrollableTracksViewportWidth() {
			return true;
		}

		/** A click on the node that is selected already chooses it again: it may have been scrolled out of view. */
		@Override
		protected void processMouseEvent(MouseEvent e) {
			if (beliefs != null) {
				if (e.getID() == MouseEvent.MOUSE_EXITED) {
					hover(null, -1);
				} else if (e.getID() != MouseEvent.MOUSE_ENTERED && isDone(e)) {
					return;
				}
			}
			Node before = selected;
			super.processMouseEvent(e);
			if (e.getID() == MouseEvent.MOUSE_RELEASED && SwingUtilities.isLeftMouseButton(e) && before != null
					&& before == selected && nodeAt(e.getPoint()) == before) {
				choose(before);
			}
		}

		private Node nodeAt(Point point) {
			int at = locationToIndex(point);
			return at >= 0 && getCellBounds(at, at).contains(point) ? getModel().getElementAt(at) : null;
		}

		/** @return the name and the short name, when the row can't show all of them */
		@Override
		public String getToolTipText(MouseEvent event) {
			Node node = nodeAt(event.getPoint());
			if (node == null) {
				return null;
			}
			getCellRenderer().getListCellRendererComponent(this, node, 0, node == selected, false);
			int state = stateAt(event.getPoint());
			if (state >= 0) {
				return row.isCut(node, state, getWidth()) ? textOf(node, state) : null;
			}
			return row.isCut(getWidth()) || observed.test(node) || wrong.apply(node) != null
					? row.getAccessibleContext().getAccessibleName() : null;
		}

		/** A tooltip that shows the name as it is. */
		@Override
		public JToolTip createToolTip() {
			JToolTip tip = super.createToolTip();
			tip.putClientProperty("html.disable", true);
			return tip;
		}

		@Override
		protected void paintComponent(Graphics g) {
			super.paintComponent(g);
			if (focused && getModel().getSize() > 0) {
				Rectangle bounds = getCellBounds(rowWithFocus(), rowWithFocus());
				bounds.height = UIScale.scale(ROW_HEIGHT); // the name, without the states
				bounds.grow(-UIScale.scale(12), 0);
				PartRow.paintOutline(g, bounds, -UIScale.scale(1f)); // inside, because the next row begins below it
			}
		}
	}

	private String textOf(Node node, int state) {
		return beliefs.hasNumbers(node) ? node.getStateAt(state) + " " + percent.format(beliefs.getBelief(node, state)) : node.getStateAt(state);
	}

	/** One row: the kind, the name, and the short name at the right. Below them, the states of an open node. */
	private class Row extends JPanel implements ListCellRenderer<Node> {

		private static final long serialVersionUID = 1L;

		private final JLabel name = new JLabel();
		private final JLabel shortName = new JLabel();
		private Font plain, bold;
		private boolean chosen;
		private String wholeName = "";
		/** The width the name is measured against, as laid out. */
		private int room;
		private transient Node node;

		Row() {
			super(new BorderLayout());
			setOpaque(false);
			for (JLabel label : new JLabel[] {name, shortName}) {
				label.putClientProperty("html.disable", true);
			}
			shortName.setHorizontalAlignment(SwingConstants.RIGHT);
			shortName.setHorizontalTextPosition(SwingConstants.LEFT);
			add(name, BorderLayout.CENTER);
			add(shortName, BorderLayout.EAST);
		}

		void look() {
			plain = PartButton.font(Font.PLAIN, 13);
			bold = PartButton.font(Font.BOLD, 13);
			shortName.setFont(PartButton.font(Font.PLAIN, 12));
			setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(20), 0, UIScale.scale(22)));
			name.setIconTextGap(UIScale.scale(8));
			((BorderLayout) getLayout()).setHgap(UIScale.scale(8));
		}

		@Override
		public Component getListCellRendererComponent(JList<? extends Node> list, Node node, int index,
				boolean isSelected, boolean cellHasFocus) {
			CanvasPalette palette = CanvasPalette.current();
			this.node = node;
			boolean opened = isOpen(node);
			setBorder(BorderFactory.createEmptyBorder(0, UIScale.scale(20),
					opened ? beliefs.getStates(node).size() * UIScale.scale(ROW_HEIGHT) : 0, UIScale.scale(22)));
			chosen = isSelected;
			wholeName = nameOf(node);
			name.setText(wholeName);
			name.setIcon(kindShown ? NodeShape.of(node) : null);
			name.setFont(isSelected ? bold : plain);
			name.setForeground(palette.text());
			String second = opened ? "" : values != null ? values.apply(node) : String.valueOf(node.getName());
			shortName.setText(second.equals(wholeName) ? "" : second); // once is enough
			boolean marked = observed.test(node);
			shortName.setIcon(marked ? new Tick(null) : null);
			shortName.setForeground(palette.mutedText());
			String why = wrong.apply(node);
			shortName.setFont(PartButton.font(why == null ? Font.PLAIN : Font.BOLD, 12));
			if (why != null) { // in the place of the short name, as long as the table is wrong (#2987)
				shortName.setText("!");
				shortName.setForeground(palette.warning());
			}
			StringBuilder spoken = new StringBuilder(why != null ? wholeName + ", " + why
					: shortName.getText().isEmpty() ? wholeName : wholeName + ", " + second);
			if (opened) {
				for (int state : beliefs.getStates(node)) {
					spoken.append(", ").append(textOf(node, state));
				}
			}
			getAccessibleContext().setAccessibleName(spoken + (marked ? ", " + observedWord : ""));
			return this;
		}

		@Override
		public Dimension getPreferredSize() {
			return new Dimension(UIScale.scale(100), UIScale.scale(ROW_HEIGHT) + getInsets().bottom);
		}

		/** A long text at the right gives way too: the name keeps at least half of the row. */
		@Override
		public void doLayout() {
			shortName.setPreferredSize(null);
			Dimension size = shortName.getPreferredSize();
			shortName.setPreferredSize(new Dimension(Math.min(size.width, values == null ? getWidth() / 3 : getWidth() / 2), size.height));
			super.doLayout();
			room = name.getWidth() - (name.getIcon() == null ? 0 : name.getIcon().getIconWidth() + name.getIconTextGap());
			// bold never costs a name: where only the bold one would be cut, it stays plain (#2989)
			name.setFont(chosen && name.getFontMetrics(bold).stringWidth(wholeName) <= room ? bold : plain);
			if (names != null) { // the label itself cuts a text at its end
				name.setText(NodeStyle.fitWithRoomToSpare(name.getFontMetrics(name.getFont()), wholeName, room));
				// the label ends inside the gap before the value: where the screen is scaled, the text is drawn wider than measured
				name.setSize(name.getWidth() + UIScale.scale(4), name.getHeight());
			}
		}

		/** The list lays its rows out only in a window that shows, and it is also painted without one, for pictures. */
		@Override
		public void paint(Graphics g) {
			doLayout();
			super.paint(g);
		}

		/** @return whether the name or the short name doesn't fit in a row of this width */
		boolean isCut(int width) {
			setSize(width, getPreferredSize().height);
			doLayout();
			FontMetrics metrics = name.getFontMetrics(name.getFont());
			return metrics.stringWidth(wholeName) > room
					|| shortName.getFontMetrics(shortName.getFont()).stringWidth(shortName.getText()) > shortName.getWidth()
							- (shortName.getIcon() == null ? 0 : shortName.getIcon().getIconWidth() + shortName.getIconTextGap());
		}

		@Override
		protected void paintComponent(Graphics g) {
			if (chosen) {
				Graphics2D g2 = (Graphics2D) g.create();
				g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
				g2.setColor(CanvasPalette.current().selectionFill());
				int side = UIScale.scale(12);
				int arc = UIScale.scale(12);
				g2.fillRoundRect(side, 0, getWidth() - 2 * side, UIScale.scale(ROW_HEIGHT), arc, arc);
				g2.dispose();
			}
			if (isOpen(node)) {
				paintStates((Graphics2D) g.create());
			}
		}

		private int stateLeft() {
			return UIScale.scale(20 + (kindShown ? 28 : 12));
		}

		private int barLeft(int width) {
			return width - UIScale.scale(22 + 56);
		}

		private Font fontOf(Node node, int state) {
			return PartButton.font(beliefs.isObserved(node, state) ? Font.BOLD : Font.PLAIN, 12.5f);
		}

		/** @return how much room a state's name has */
		private int roomForState(Node node, int state, FontMetrics metrics, int width) {
			return barLeft(width) - UIScale.scale(11 + 8) - metrics.stringWidth(numberOf(node, state)) - stateLeft();
		}

		boolean isCut(Node node, int state, int width) {
			FontMetrics metrics = getFontMetrics(fontOf(node, state));
			return metrics.stringWidth(node.getStateAt(state)) > roomForState(node, state, metrics, width);
		}

		private void paintStates(Graphics2D g) {
			g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
			CanvasPalette palette = CanvasPalette.current();
			int high = UIScale.scale(ROW_HEIGHT), top = high, bar = UIScale.scale(6), arc = UIScale.scale(12);
			for (int state : beliefs.getStates(node)) {
				if (node == list.hoveredNode && state == list.hoveredState) { // as on a card, because a click observes it
					g.setColor(NodeStyle.withAlpha(palette.accent(), palette.isDarkPalette() ? 40 : 30));
					g.fillRoundRect(stateLeft() - UIScale.scale(8), top, getWidth() - stateLeft() - UIScale.scale(12 - 8), high, arc, arc);
				}
				g.setFont(fontOf(node, state));
				g.setColor(BeliefCard.textColor(palette, beliefs, node, state));
				FontMetrics metrics = g.getFontMetrics();
				int base = top + (high - metrics.getHeight()) / 2 + metrics.getAscent();
				String number = numberOf(node, state);
				FlatUIUtils.drawString(this, g, NodeStyle.fitInTheMiddle(metrics, node.getStateAt(state),
						roomForState(node, state, metrics, getWidth())), stateLeft(), base);
				FlatUIUtils.drawString(this, g, number, barLeft(getWidth()) - UIScale.scale(11) - metrics.stringWidth(number), base);
				if (beliefs.hasNumbers(node)) {
					BeliefCard.paintBar(g, palette, barLeft(getWidth()), top + (high - bar) / 2, UIScale.scale(56), bar, beliefs.getBelief(node, state),
							BeliefCard.barColor(palette, beliefs.isObserved(node, state), BeliefCard.isMostLikely(beliefs, node, state)));
				}
				top += high;
			}
			g.dispose();
		}

		@Override
		public AccessibleContext getAccessibleContext() {
			if (accessibleContext == null) {
				accessibleContext = new AccessibleJPanel() {
					private static final long serialVersionUID = 1L;

					@Override
					public javax.accessibility.AccessibleRole getAccessibleRole() {
						return javax.accessibility.AccessibleRole.LABEL;
					}
				};
			}
			return accessibleContext;
		}
	}
}
