package unbbayes.prs.bn.numeric;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.CannotRedoException;
import javax.swing.undo.CannotUndoException;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Brings the bins and tables of a network's numeric nodes and their children up to date, as one step that can be undone.
 * <p>
 * Nothing does this by itself. Call it after everything that a table depends on: a new distribution or other bins, an arc that
 * came or went, a parent's new states, and also another table further up, because the automatic edges follow it:
 *
 * <pre>
 * network.addEdge(edge);
 * NumericEdit tables = NumericEdit.update(network, "Add Arc", null); // refused: remove the arc again
 * // tables is null if nothing changed; else add it to the same step, after the edit of the arc
 * </pre>
 *
 * Undo gives back the earlier numbers, it doesn't calculate them again. It must come before the undo of the arc, while each
 * table still has the variables it was calculated for: a {@link javax.swing.undo.CompoundEdit} does that. Only the model
 * changes; drawing it again is the work of {@code refresh}. Findings that a change of bins removed don't come back.
 */
public final class NumericEdit extends AbstractUndoableEdit {

	private static final long serialVersionUID = 1L;

	/** a node's part, states and table */
	private static final class Content {
		final ProbabilisticNode node;
		final NumericPart part;
		final List<String> states;
		final List<INode> variables = new ArrayList<INode>();
		final float[] cells;

		Content(ProbabilisticNode node) {
			this.node = node;
			this.part = node.getNumericPart();
			this.states = NumericTables.states(node);
			PotentialTable table = node.getProbabilityFunction();
			for (int i = 0; i < table.getVariablesSize(); i++) {
				variables.add(table.getVariableAt(i));
			}
			this.cells = Arrays.copyOf(table.getValues(), table.tableSize());
		}

		boolean sameAs(Content other) {
			return Objects.equals(part, other.part) && states.equals(other.states) && Arrays.equals(cells, other.cells);
		}

		boolean fits() {
			PotentialTable table = node.getProbabilityFunction();
			boolean fits = table.getVariablesSize() == variables.size();
			for (int i = 0; fits && i < variables.size(); i++) {
				fits = table.getVariableAt(i) == variables.get(i);
			}
			return fits;
		}

		void write() {
			node.setNumericPart(part);
			NumericTables.write(node, states, cells); // the table copies them
		}
	}

	private final transient Network network;
	private final transient List<Content> before;
	private final transient List<Content> after;
	private final String name;
	private final transient Runnable refresh;

	private NumericEdit(Network network, List<Content> before, List<Content> after, String name, Runnable refresh) {
		this.network = network;
		this.before = before;
		this.after = after;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * Brings all tables up to date after another change.
	 * @see #change(Network, Map, String, Runnable)
	 */
	public static NumericEdit update(Network network, String name, Runnable refresh) {
		return change(network, Collections.<ProbabilisticNode, NumericPart>emptyMap(), name, refresh);
	}

	/**
	 * Gives nodes another {@link NumericPart} and brings all tables up to date.
	 * @param parts the new part of each node that gets one; null makes it an ordinary node with the states and the table it has
	 * @param name the step's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 * @return the step, already done, or null if nothing changed
	 * @throws NumericModelException if something can't be computed; then nothing has changed
	 */
	public static NumericEdit change(Network network, Map<ProbabilisticNode, NumericPart> parts, String name, Runnable refresh) {
		return change(network, parts, Collections.<Node>emptyList(), name, refresh);
	}

	/**
	 * As {@link #change(Network, Map, String, Runnable)}, but the bins of some numbers have to stay as their part says, although no
	 * hand-written table hangs on them yet: one is about to be pasted.
	 * @param held these numbers
	 * @throws NumericModelException also if one of them needs other bins; then nothing has changed
	 */
	public static NumericEdit change(Network network, Map<ProbabilisticNode, NumericPart> parts, Collection<? extends Node> held,
			String name, Runnable refresh) {
		Map<ProbabilisticNode, NumericPart> present = new IdentityHashMap<ProbabilisticNode, NumericPart>();
		List<Content> before = new ArrayList<Content>();
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && (((ProbabilisticNode) node).getNumericPart() != null || parts.containsKey(node))) {
				present.put((ProbabilisticNode) node, ((ProbabilisticNode) node).getNumericPart());
				if (((ProbabilisticNode) node).getProbabilityFunction() == null) {
					throw new NumericModelException(node.getName() + ": it has no table.");
				}
				before.add(new Content((ProbabilisticNode) node));
			}
		}
		// a child with a table of its own is resized with the bins above it, if the table is the same for all of them
		for (Node node : network.getNodes()) {
			if (node instanceof ProbabilisticNode && !present.containsKey(node) && NumericTables.hasUsualTable(node)
					&& node.getParents().stream().anyMatch(present::containsKey)) {
				before.add(new Content((ProbabilisticNode) node));
			}
		}
		for (ProbabilisticNode node : parts.keySet()) {
			if (!present.containsKey(node)) {
				throw new NumericModelException(node.getName() + ": it isn't in this network.");
			}
		}
		boolean done = false;
		try {
			parts.forEach((node, part) -> node.setNumericPart(part == null ? null : part.after(present.get(node))));
			NumericTables.compute(network, held);
			done = true;
		} finally {
			if (!done) {
				present.forEach(ProbabilisticNode::setNumericPart);
			}
		}
		List<Content> changedBefore = new ArrayList<Content>();
		List<Content> changedAfter = new ArrayList<Content>();
		for (Content old : before) {
			Content now = new Content(old.node);
			if (!now.sameAs(old)) {
				changedBefore.add(old);
				changedAfter.add(now);
			}
		}
		return changedBefore.isEmpty() ? null : new NumericEdit(network, changedBefore, changedAfter, name, refresh);
	}

	private boolean write(List<Content> contents) {
		for (Content content : contents) {
			if (!content.fits()) {
				return false; // before anything changes
			}
		}
		contents.forEach(Content::write);
		NumericTables.forgetLastCompilation(network);
		if (refresh != null) {
			refresh.run();
		}
		return true;
	}

	@Override
	public void undo() throws CannotUndoException {
		if (!canUndo() || !write(before)) {
			throw new CannotUndoException();
		}
		super.undo();
	}

	@Override
	public void redo() throws CannotRedoException {
		if (!canRedo() || !write(after)) {
			throw new CannotRedoException();
		}
		super.redo();
	}

	@Override
	public String getPresentationName() {
		return name;
	}
}
