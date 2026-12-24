package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import javax.swing.undo.CompoundEdit;
import javax.swing.undo.UndoableEdit;

import org.json.JSONObject;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.ParentReference;

/**
 * What the actions need to know about nodes whose table is calculated from a distribution (#2803): what they refuse, and how
 * the tables follow each change. In a network without such a node, nothing here does anything.
 */
final class NumericNodes {

	private NumericNodes() {
	}

	/** @return the node's distribution with its bins, or null for an ordinary node */
	static NumericPart part(Node node) {
		return node instanceof ProbabilisticNode ? ((ProbabilisticNode) node).getNumericPart() : null;
	}

	static boolean isNumber(Node node) {
		return part(node) != null && part(node).isNumeric();
	}

	static boolean anyIn(ProbabilisticNetwork network) {
		for (Node node : network.getNodes()) {
			if (part(node) != null) {
				return true;
			}
		}
		return false;
	}

	/** @return the states of every number: its bins */
	static Map<Node, List<String>> bins(ProbabilisticNetwork network) {
		Map<Node, List<String>> bins = new IdentityHashMap<Node, List<String>>();
		for (Node node : network.getNodes()) {
			if (isNumber(node)) {
				bins.put(node, NetworkSession.states(node));
			}
		}
		return bins;
	}

	/**
	 * An inverse writes tables by the names of the parents' states, so it can't work once the bins have moved. They can when a
	 * node loses the child whose hand-written table held them.
	 * @param before {@link #bins} before the action
	 * @return the inverse, or null if a number that is still there has other bins now
	 */
	static JSONObject inverseIfSameBins(JSONObject inverse, Map<Node, List<String>> before, ProbabilisticNetwork network) {
		for (Map.Entry<Node, List<String>> now : bins(network).entrySet()) {
			if (!now.getValue().equals(before.get(now.getKey()))) {
				return null;
			}
		}
		return inverse;
	}

	/** Refuses to write numbers into a table that is calculated. */
	static void requireTableByHand(Node node) throws ActionException {
		if (part(node) != null) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, "the table of " + node.getName()
					+ " is calculated from its distribution, " + part(node).getDistribution() + ", so it can't be set by hand",
					"get_cpt reads it.");
		}
	}

	/** Refuses to edit the states of a number: they are its bins. */
	static void requireOwnStates(Node node) throws ActionException {
		if (isNumber(node)) {
			throw new ActionException(ActionException.UNSUPPORTED_NODE, node.getName()
					+ " is a number: its states are its bins, " + part(node).getEdges() + ", so they can't be edited");
		}
	}

	/** Refuses to take a parent away from children whose distribution uses it. */
	static void requireUnused(Node parent, List<Node> children) throws ActionException {
		for (Node child : children) {
			if (part(child) != null && part(child).getDistribution().getParents().contains(new ParentReference(parent.getName(), null))) {
				throw new ActionException(ActionException.UNSUPPORTED_NODE, "the distribution of " + child.getName() + " uses "
						+ parent.getName() + ": " + part(child).getDistribution(),
						"Remove " + child.getName() + " first, or give it another distribution.");
			}
		}
	}

	/** @return the children's distributions with a new name for this parent; call it after the node was renamed */
	static Map<ProbabilisticNode, NumericPart> renamed(Node parent, String oldName) {
		return parent.getName().equals(oldName) ? Collections.<ProbabilisticNode, NumericPart>emptyMap()
				: children(parent, oldName, Collections.<String, String>emptyMap());
	}

	/** @return the distributions of the node and its children with new names for its states, matched by position */
	static Map<ProbabilisticNode, NumericPart> renamedStates(Node node, List<String> before, List<String> after) {
		Map<String, String> names = new HashMap<String, String>();
		for (int i = 0; i < Math.min(before.size(), after.size()); i++) {
			if (!before.get(i).equals(after.get(i))) {
				names.put(before.get(i), after.get(i));
			}
		}
		if (names.isEmpty()) {
			return Collections.emptyMap();
		}
		Map<ProbabilisticNode, NumericPart> parts = children(node, node.getName(), names);
		if (part(node) != null) {
			parts.put((ProbabilisticNode) node, part(node).withDistribution(part(node).getDistribution().withOwnStates(names)));
		}
		return parts;
	}

	private static Map<ProbabilisticNode, NumericPart> children(Node parent, String oldName, Map<String, String> states) {
		Map<ProbabilisticNode, NumericPart> parts = new IdentityHashMap<ProbabilisticNode, NumericPart>();
		for (Node child : parent.getChildren()) {
			if (part(child) != null) {
				parts.put((ProbabilisticNode) child,
						part(child).withDistribution(part(child).getDistribution().renamed(oldName, parent.getName(), states)));
			}
		}
		return parts;
	}

	/**
	 * Brings the calculated tables up to date after an edit, in the same undo step.
	 * @param edit what was changed already; it is undone if the tables can't follow
	 * @param parts nodes that get another distribution with it
	 * @return the step to record: the edit alone if no table changed
	 */
	static UndoableEdit follow(NetworkSession session, UndoableEdit edit, Map<ProbabilisticNode, NumericPart> parts)
			throws ActionException {
		ProbabilisticNetwork network = session.getNetwork();
		if (edit == null || network == null || !anyIn(network)) {
			return edit;
		}
		NumericEdit tables;
		try {
			tables = NumericEdit.change(network, parts, edit.getPresentationName(), session.refreshHook());
		} catch (NumericModelException e) {
			edit.undo();
			throw new ActionException(ActionException.INVALID_TABLE, e.getMessage(), "Nothing was changed.", e);
		}
		List<Node> calculated = new ArrayList<Node>();
		for (Node node : network.getNodes()) {
			if (part(node) != null) {
				calculated.add(node);
			}
		}
		calculated.forEach(session::markTableSet); // nobody has to fill it in
		if (tables == null) {
			return edit;
		}
		final String name = edit.getPresentationName();
		CompoundEdit both = new CompoundEdit() {
			private static final long serialVersionUID = 1L;

			@Override
			public String getPresentationName() {
				return name;
			}
		};
		both.addEdit(edit);
		both.addEdit(tables); // last, so that it is undone first
		both.end();
		return both;
	}
}
