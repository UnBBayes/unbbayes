package unbbayes.gui;

import java.awt.geom.Point2D;
import java.text.Collator;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.prefs.Preferences;

import unbbayes.prs.Node;

/**
 * The order of the nodes in the {@link EvidenceTree}, the list of nodes and their marginals
 * left of the compiled network (issue #57).
 * <p>
 * The user's choice is remembered in the user preferences
 * ({@link Preferences#userNodeForPackage(Class)} of this package, key {@value #KEY}), so it
 * survives a restart; {@link #GRAPH_POSITION} is the default. Evidence trees follow it
 * unless {@link EvidenceTree#setOrder(EvidenceTreeOrder)} was called on them.
 * <p>
 * Every order is total and stable: nodes it cannot tell apart (same place on the canvas,
 * same label) keep the order of the file, so the tree never shuffles between updates.
 */
public enum EvidenceTreeOrder {

	/**
	 * Top to bottom, then left to right, as the nodes are laid out on the canvas. Nodes
	 * whose positions differ by at most {@link #ROW_TOLERANCE} pixels vertically count as
	 * one row, so a slightly uneven hand-drawn row still reads left to right.
	 */
	GRAPH_POSITION("evidenceTreeOrderGraph") {
		@Override
		List<Node> arrange(List<Node> nodes, Predicate<Node> evidence) {
			return byGraphPosition(nodes);
		}
	},

	/** By the label shown in the tree, ignoring case, using the rules of the user's language. */
	ALPHABETICAL("evidenceTreeOrderAlphabetical") {
		@Override
		List<Node> arrange(List<Node> nodes, Predicate<Node> evidence) {
			final Collator collator = Collator.getInstance();
			// letters that differ only in case are equal; accents still count
			collator.setStrength(Collator.SECONDARY);
			List<Node> sorted = new ArrayList<Node>(nodes);
			// List.sort is stable: equal labels keep the file order
			sorted.sort(new Comparator<Node>() {
				public int compare(Node a, Node b) {
					return collator.compare(labelOf(a), labelOf(b));
				}
			});
			return sorted;
		}
	},

	/**
	 * Nodes with a finding or a likelihood (the ones with the check mark) on top, then the
	 * others; each group by {@link #GRAPH_POSITION}.
	 */
	EVIDENCE_FIRST("evidenceTreeOrderEvidenceFirst") {
		@Override
		List<Node> arrange(List<Node> nodes, Predicate<Node> evidence) {
			List<Node> withEvidence = new ArrayList<Node>();
			List<Node> others = new ArrayList<Node>();
			for (Node node : nodes) {
				(evidence.test(node) ? withEvidence : others).add(node);
			}
			List<Node> sorted = byGraphPosition(withEvidence);
			sorted.addAll(byGraphPosition(others));
			return sorted;
		}

		@Override
		public boolean dependsOnEvidence() {
			return true;
		}
	},

	/** The order of the nodes in the network file (the order before issue #57). */
	FILE_ORDER("evidenceTreeOrderFile") {
		@Override
		List<Node> arrange(List<Node> nodes, Predicate<Node> evidence) {
			return new ArrayList<Node>(nodes);
		}
	};

	/** Preference key of the user's choice; the value is the constant's name. */
	public static final String KEY = "evidenceTreeOrder";

	/** The order used when the user never chose. */
	public static final EvidenceTreeOrder DEFAULT = GRAPH_POSITION;

	/**
	 * Largest vertical distance, in pixels, between two node positions that
	 * {@link #GRAPH_POSITION} still treats as the same row. About half the height of a
	 * node in the editor.
	 */
	public static final double ROW_TOLERANCE = 20;

	/**
	 * Preference key of <i>Observed nodes on top</i>, which the window of Core 5.0 has beside the order (#2989). Today's window has
	 * {@link #EVIDENCE_FIRST} instead, and doesn't read it.
	 */
	static final String ON_TOP_KEY = "evidenceTreeObservedOnTop";

	/** Suffix of the resource key of a constant's mnemonic, after {@link #getTextKey()}. */
	public static final String MNEMONIC_SUFFIX = "Mn";

	/** Where the choice is stored; replaced by tests so they leave the real one alone. */
	private static Preferences preferences;

	/** Cached choice; null until first read. */
	private static volatile EvidenceTreeOrder cached;

	private final String textKey;

	private EvidenceTreeOrder(String textKey) {
		this.textKey = textKey;
	}

	/**
	 * @return the key of this order's name in the GUI resources
	 *         ({@code unbbayes.gui.resources.GuiResources}); its mnemonic is under this key
	 *         followed by {@value #MNEMONIC_SUFFIX}
	 */
	public String getTextKey() {
		return textKey;
	}

	/**
	 * @return true if the order changes when evidence is entered or removed, so the tree
	 *         has to be sorted again then (only {@link #EVIDENCE_FIRST})
	 */
	public boolean dependsOnEvidence() {
		return false;
	}

	/**
	 * Sorts the given nodes in this order. The list given is left unchanged.
	 *
	 * @param nodes the nodes in file order (as {@code SingleEntityNetwork.getNodesCopy()}
	 *        lists them); this order breaks every tie
	 * @return a new list with the same nodes
	 */
	public List<Node> sort(List<? extends Node> nodes) {
		return sort(nodes, EvidenceTreeCellRenderer::hasEvidence);
	}

	/** @param evidence says which nodes have evidence; a node doesn't know what was observed of its number (#4031) */
	List<Node> sort(List<? extends Node> nodes, Predicate<Node> evidence) {
		return arrange(new ArrayList<Node>(nodes), evidence);
	}

	/**
	 * Sorts a private copy of the nodes, see {@link #sort(List)}.
	 *
	 * @param nodes the nodes in file order; may be reordered or returned
	 * @param evidence says which nodes have evidence
	 * @return the nodes in this order
	 */
	abstract List<Node> arrange(List<Node> nodes, Predicate<Node> evidence);

	/**
	 * Sorts nodes top to bottom in rows, then left to right within a row, see
	 * {@link #GRAPH_POSITION}.
	 * <p>
	 * Rows are formed by walking the nodes from the top: a node starts a new row when it is
	 * more than {@link #ROW_TOLERANCE} below the first node of the current row. Measuring
	 * from that first node, rather than from the previous one, keeps a slanted chain of
	 * nodes from merging into a single row.
	 *
	 * @param nodes the nodes in file order
	 * @return a new list in graph position order
	 */
	static List<Node> byGraphPosition(List<Node> nodes) {
		// file order, used to break ties so the result never depends on the sort algorithm
		final Map<Node, Integer> fileIndex = new IdentityHashMap<Node, Integer>();
		for (int i = 0; i < nodes.size(); i++) {
			fileIndex.put(nodes.get(i), i);
		}
		List<Node> byY = new ArrayList<Node>(nodes);
		byY.sort(new Comparator<Node>() {
			public int compare(Node a, Node b) {
				int c = Double.compare(yOf(a), yOf(b));
				if (c == 0) {
					c = Double.compare(xOf(a), xOf(b));
				}
				return c != 0 ? c : Integer.compare(fileIndex.get(a), fileIndex.get(b));
			}
		});

		Comparator<Node> leftToRight = new Comparator<Node>() {
			public int compare(Node a, Node b) {
				int c = Double.compare(xOf(a), xOf(b));
				if (c == 0) {
					c = Double.compare(yOf(a), yOf(b));
				}
				return c != 0 ? c : Integer.compare(fileIndex.get(a), fileIndex.get(b));
			}
		};

		List<Node> sorted = new ArrayList<Node>(nodes.size());
		List<Node> row = new ArrayList<Node>();
		double rowTop = 0;
		for (Node node : byY) {
			if (!row.isEmpty() && yOf(node) - rowTop > ROW_TOLERANCE) {
				Collections.sort(row, leftToRight);
				sorted.addAll(row);
				row.clear();
			}
			if (row.isEmpty()) {
				rowTop = yOf(node);
			}
			row.add(node);
		}
		Collections.sort(row, leftToRight);
		sorted.addAll(row);
		return sorted;
	}

	/** The node's vertical position on the canvas; 0 if it has none. */
	private static double yOf(Node node) {
		Point2D position = node.getPosition();
		return position == null ? 0 : position.getY();
	}

	/** The node's horizontal position on the canvas; 0 if it has none. */
	private static double xOf(Node node) {
		Point2D position = node.getPosition();
		return position == null ? 0 : position.getX();
	}

	/**
	 * The text the tree shows for the node, as {@link EvidenceTree} labels it; the node's
	 * name while it has no label yet (labels are set when the canvas first shows the node).
	 */
	private static String labelOf(Node node) {
		String label = node.getLabel();
		if (label == null || label.isEmpty()) {
			label = node.getName();
		}
		return label == null ? "" : label;
	}

	// ------------------------------------------------------------------ preference

	/**
	 * @return the user's choice, or {@link #DEFAULT} if they never chose (or the saved value
	 *         is not a known order)
	 */
	public static EvidenceTreeOrder getPreferred() {
		EvidenceTreeOrder value = cached;
		if (value == null) {
			synchronized (EvidenceTreeOrder.class) {
				value = parse(preferences().get(KEY, null));
				cached = value;
			}
		}
		return value;
	}

	/**
	 * Saves the user's choice. Open trees are not sorted again here: the View menu and the
	 * compiled view's order box do that (see {@link EvidenceTreeOrderControls#apply}).
	 *
	 * @param order the order; null goes back to {@link #DEFAULT}
	 */
	public static synchronized void setPreferred(EvidenceTreeOrder order) {
		EvidenceTreeOrder value = order == null ? DEFAULT : order;
		cached = value;
		preferences().put(KEY, value.name());
	}

	/**
	 * @param name a constant's name, as saved in the preferences
	 * @return that constant, or {@link #DEFAULT} for null or an unknown name
	 */
	static EvidenceTreeOrder parse(String name) {
		if (name != null) {
			for (EvidenceTreeOrder order : values()) {
				if (order.name().equals(name)) {
					return order;
				}
			}
		}
		return DEFAULT;
	}

	// ------------------------------------------------------------------ the window of Core 5.0

	/** @return the orders to choose from in the window of Core 5.0, where {@link #EVIDENCE_FIRST} goes together with each of them */
	static List<EvidenceTreeOrder> inList() {
		return Arrays.asList(GRAPH_POSITION, ALPHABETICAL, FILE_ORDER);
	}

	/** @return the key of this order's name in the window of Core 5.0 */
	String getListTextKey() {
		return this == GRAPH_POSITION ? "listOrderCanvas" : this == FILE_ORDER ? "listOrderFile" : textKey;
	}

	/** @return the user's choice among {@link #inList()} */
	static EvidenceTreeOrder getListOrder() {
		EvidenceTreeOrder order = getPreferred();
		return order == EVIDENCE_FIRST ? GRAPH_POSITION : order;
	}

	/** @param order one of {@link #inList()} */
	static void setListOrder(EvidenceTreeOrder order) {
		setObservedOnTop(isObservedOnTop()); // also if today's window said it with the order
		setPreferred(order);
	}

	/** @return whether the observed nodes come first in the window of Core 5.0, as they do until the user says no */
	static boolean isObservedOnTop() {
		return getPreferred() == EVIDENCE_FIRST || preferences().getBoolean(ON_TOP_KEY, true);
	}

	static void setObservedOnTop(boolean onTop) {
		preferences().putBoolean(ON_TOP_KEY, onTop);
		if (!onTop && getPreferred() == EVIDENCE_FIRST) {
			setPreferred(GRAPH_POSITION);
		}
	}

	/** Sorts as the user chose in the window of Core 5.0. @param nodes in file order */
	static List<Node> sortForList(List<? extends Node> nodes, Predicate<Node> observed) {
		List<Node> sorted = getListOrder().sort(nodes, observed);
		if (isObservedOnTop()) {
			sorted.sort(Comparator.comparing(node -> !observed.test(node))); // it is stable
		}
		return sorted;
	}

	/** The preference node, created on first use. */
	private static synchronized Preferences preferences() {
		if (preferences == null) {
			preferences = Preferences.userNodeForPackage(EvidenceTreeOrder.class);
		}
		return preferences;
	}

	/**
	 * Stores the choice in another node and forgets the cached value. For tests only.
	 *
	 * @param node the node to use; null goes back to the real user preferences
	 */
	static synchronized void usePreferencesForTests(Preferences node) {
		preferences = node;
		cached = null;
	}
}
