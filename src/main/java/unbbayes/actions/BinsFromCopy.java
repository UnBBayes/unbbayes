package unbbayes.actions;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.undo.UndoableEdit;

import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SelectionSnapshot;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;

/**
 * Pasting a node with a table that someone typed in, below a number that stayed in the network (#3483). The table has a column for
 * each bin that the number had when the node was copied. The bins may have moved since, because the table that held them was cut.
 * Then the typed-in numbers would belong to other values, so the number first gets the bins from the copy back.
 * <p>
 * It doesn't if that would change something that the user chose: another number of bins, own edges, or the typed-in table of another
 * node that hangs on the present bins. Then the node can't be pasted.
 */
public final class BinsFromCopy {

	private final Network network;
	private final String name;
	private final Runnable refresh;
	private final List<UndoableEdit> edits = new ArrayList<UndoableEdit>();
	private final List<ProbabilisticNode> held = new ArrayList<ProbabilisticNode>();
	private NumericModelException trouble;

	/**
	 * @param network where the nodes are pasted
	 * @param name the step's name in the Edit menu
	 * @param refresh run after each undo and redo; may be null
	 */
	public BinsFromCopy(Network network, String name, Runnable refresh) {
		this.network = network;
		this.name = name;
		this.refresh = refresh;
	}

	/**
	 * Gives the numbers above a copied node the bins that its table was typed in for. Call it before the node is pasted.
	 * @param copied an ordinary node, whose table isn't calculated
	 * @param staying indexes of the copied node's parents that the copy will be linked to as they are in the network
	 * @return null, or the first number that can't get them back; then this node has changed nothing
	 */
	public Node giveBack(SelectionSnapshot.Entry copied, List<Integer> staying) {
		int before = edits.size();
		trouble = null;
		for (int i : staying) {
			Node parent = copied.getParents().get(i);
			NumericPart then = copied.getParentParts().get(i);
			if (copied.isParentAsCopied(i) || !NumericNodes.isNumber(parent) && (then == null || !then.isNumeric())) {
				continue;
			}
			if (!giveBack(parent, then)) {
				while (edits.size() > before) {
					edits.remove(edits.size() - 1).undo();
					held.remove(held.size() - 1);
				}
				return parent;
			}
		}
		return null;
	}

	/** @return which table couldn't be calculated with the bins from the copy the last time, or null if something else was in the way */
	public NumericModelException getTrouble() {
		return trouble;
	}

	private boolean giveBack(Node node, NumericPart then) {
		NumericPart now = NumericNodes.part(node);
		if (now == null || !now.isNumeric() || then == null || !then.isNumeric()
				|| now.getWantedBins() != then.getWantedBins() || !now.getUserEdges().equals(then.getUserEdges())
				|| hasTypedInChild(node)) {
			return false;
		}
		held.add((ProbabilisticNode) node);
		try {
			edits.add(NumericEdit.change(network, Collections.singletonMap((ProbabilisticNode) node, now.withEdges(then.getEdges())),
					held, name, refresh));
			return true;
		} catch (NumericModelException e) { // for example, a child compares it with a number that isn't an edge of these bins
			held.remove(held.size() - 1);
			trouble = e;
			return false;
		}
	}

	private static boolean hasTypedInChild(Node node) {
		for (INode child : node.getChildNodes()) {
			if (child instanceof IRandomVariable && !NumericNodes.isCalculated((Node) child)) {
				return true;
			}
		}
		return false;
	}

	/** @return one step with the changes of the bins and then the paste, or the paste itself if no bins changed */
	public UndoableEdit before(UndoableEdit paste) {
		if (edits.isEmpty()) {
			return paste;
		}
		List<UndoableEdit> all = new ArrayList<UndoableEdit>(edits);
		all.add(paste);
		return NumericNodes.together(name, all);
	}
}
