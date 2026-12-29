package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.NodeFormulaTree;

/**
 * What the <i>Map</i> shows of an MTheory (#2882): which MFrags use the nodes of which others. It reads the model once, when it
 * is made, and changes nothing in it. Everything is compared by identity, because nodes with the same name are equal.
 */
final class MTheoryMap {

	/** Some of an MFrag's resident nodes are used in another MFrag: as its inputs, or in its conditions. */
	static final class Arrow {

		final MFrag from, to;
		/** Whether the nodes are used in conditions; if not, they are inputs. */
		final boolean condition;
		/** The nodes it stands for, each one once, in the order of their use. */
		final List<ResidentNode> nodes = new ArrayList<ResidentNode>();

		private Arrow(MFrag from, MFrag to, boolean condition) {
			this.from = from;
			this.to = to;
			this.condition = condition;
		}
	}

	/** All the MFrags, in the model's order. */
	final List<MFrag> mfrags;
	/** Those between two MFrags, at most one of each kind for the same two in the same direction. */
	final List<Arrow> arrows = new ArrayList<Arrow>();
	/** Of the MFrags with an input that is one of their own nodes: which nodes these are. In a model over time it is an earlier step. */
	private final Map<MFrag, Arrow> loops = new IdentityHashMap<MFrag, Arrow>();

	MTheoryMap(List<MFrag> mfrags) {
		this.mfrags = new ArrayList<MFrag>(mfrags);
		for (MFrag mfrag : this.mfrags) {
			for (InputNode input : mfrag.getInputNodeList()) {
				ResidentNodePointer pointer = input.getResidentNodePointer();
				if (pointer != null) { // else it is still empty
					use(pointer.getResidentNode(), mfrag, false);
				}
			}
			for (ContextNode context : mfrag.getContextNodeList()) {
				useAll(context.getFormulaTree(), mfrag);
			}
		}
	}

	private void useAll(NodeFormulaTree formula, MFrag by) {
		if (formula == null) {
			return;
		}
		INode part = formula.getNodeVariable() instanceof ResidentNodePointer
				? ((ResidentNodePointer) formula.getNodeVariable()).getResidentNode() : null;
		if (part instanceof ResidentNode) {
			use((ResidentNode) part, by, true);
		}
		formula.getChildren().forEach(child -> useAll(child, by));
	}

	private void use(ResidentNode node, MFrag by, boolean condition) {
		MFrag home = node == null ? null : homeOf(node);
		if (home == null || home == by && condition) { // its own node in a condition isn't an earlier step
			return;
		}
		Arrow arrow = home == by ? loops.computeIfAbsent(by, one -> new Arrow(by, by, false)) : arrow(home, by, condition);
		if (arrow.nodes.stream().noneMatch(one -> one == node)) {
			arrow.nodes.add(node);
		}
	}

	/** A node that was deleted, or is in a model of its own, has no home here. */
	private MFrag homeOf(ResidentNode node) {
		for (MFrag mfrag : mfrags) {
			if (mfrag == node.getMFrag()) {
				return mfrag;
			}
		}
		return null;
	}

	private Arrow arrow(MFrag from, MFrag to, boolean condition) {
		for (Arrow arrow : arrows) {
			if (arrow.from == from && arrow.to == to && arrow.condition == condition) {
				return arrow;
			}
		}
		Arrow added = new Arrow(from, to, condition);
		arrows.add(added);
		return added;
	}

	/** @return the own nodes that an MFrag has as inputs; empty for none */
	List<ResidentNode> loopOf(MFrag mfrag) {
		Arrow loop = loops.get(mfrag);
		return loop == null ? new ArrayList<ResidentNode>() : loop.nodes;
	}

	/** @return whether an MFrag has no arrow of inputs, but its nodes are used in the conditions of others */
	boolean isOnlyInConditions(MFrag mfrag) {
		return arrows.stream().noneMatch(arrow -> !arrow.condition && (arrow.from == mfrag || arrow.to == mfrag))
				&& arrows.stream().anyMatch(arrow -> arrow.condition && arrow.from == mfrag);
	}

	/** @return the arrows of inputs between these MFrags, and with <code>conditions</code> also those of conditions */
	List<Arrow> arrowsAmong(Collection<MFrag> shown, boolean conditions) {
		List<Arrow> found = new ArrayList<Arrow>(arrows);
		found.removeIf(arrow -> arrow.condition && !conditions || shown.stream().noneMatch(one -> one == arrow.from)
				|| shown.stream().noneMatch(one -> one == arrow.to));
		return found;
	}
}
