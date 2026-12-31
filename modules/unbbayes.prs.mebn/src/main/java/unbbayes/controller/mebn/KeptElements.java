package unbbayes.controller.mebn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import unbbayes.prs.Edge;
import unbbayes.prs.extension.IPluginNode;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.context.NodeFormulaTree;

/**
 * Nodes, variables and arcs that one step of Undo deletes or adds (#4820). {@link #delete()} takes them out as
 * {@link ModelController#delete(Object)} does and {@link #restore()} puts the same objects back, any number of times in turn.
 * <ul>
 * <li>To delete: {@link #keep} while they are there, then {@link #delete()}. Undo restores, Redo deletes.</li>
 * <li>To add: {@link #added} right after they were added. Undo deletes, Redo restores.</li>
 * </ul>
 * A step holds what differs in the model between the two ({@link KeptModel}), so steps are undone and redone in order. A
 * context node's formula needs nothing from the caller, which must not call {@code forget()} on it. If a call throws, the model
 * is half changed: drop all steps and tell the user. After a call, the caller redraws and sets the selection: no listener is
 * told.
 */
public final class KeptElements {

	private final ModelController controller;
	private final List<Object> elements;
	private final KeptModel there;
	private KeptModel gone;

	private KeptElements(MultiEntityBayesianNetwork model, Collection<?> elements) {
		controller = new ModelController(model);
		this.elements = new ArrayList<Object>(elements);
		there = KeptModel.of(model);
	}

	/** @return the elements, which are in the model now, with all that links to them */
	public static KeptElements keep(MultiEntityBayesianNetwork model, Collection<?> elements) {
		return new KeptElements(model, elements);
	}

	/**
	 * For nodes and arcs just added: takes them out and puts them back, so that the step doesn't hold the whole model until it
	 * is undone. Those that {@link #isRestorable()} refuses are left alone.
	 *
	 * @return the elements, which are in the model
	 */
	public static KeptElements added(MultiEntityBayesianNetwork model, Collection<?> elements) {
		KeptElements kept = keep(model, elements);
		if (kept.isRestorable()) {
			kept.delete();
			kept.restore();
		}
		return kept;
	}

	/**
	 * @return whether all of them can be put back. A plug-in's node can't: what its class holds isn't kept, so the question
	 *         before deleting keeps <i>This can't be undone.</i>
	 */
	public boolean isRestorable() {
		for (Object element : elements) {
			boolean known = element instanceof ResidentNode || element instanceof InputNode || element instanceof ContextNode
					|| element instanceof OrdinaryVariable || element instanceof Edge;
			if (!known || element instanceof IPluginNode) {
				return false;
			}
		}
		return true;
	}

	/** Takes the elements out of the model. The first time, an arc is taken from the current MFrag, as the editor shows it. */
	public void delete() {
		if (gone != null) {
			gone.restore();
			return;
		}
		for (Object element : elements) {
			if (element instanceof Edge) {
				controller.delete(element); // first: deleting a node takes its arcs
			}
		}
		for (Object element : elements) {
			if (!(element instanceof Edge)) {
				NodeFormulaTree formula = element instanceof ContextNode ? ((ContextNode) element).getFormulaTree() : null;
				controller.delete(element);
				if (formula != null) {
					formula.forget(); // the nodes and variables that it names stop counting it (#3580)
				}
			}
		}
		gone = there.again();
	}

	/** Puts the same objects back where they were. */
	public void restore() {
		there.restore();
	}
}
