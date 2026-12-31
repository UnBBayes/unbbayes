package unbbayes.gui.mebn.editor;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RemovedObservations;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;

/**
 * What a resident node was at one moment: its states or its number, its table and its observations (#4151), with the model's named states. {@link #restore} makes the node
 * the same again. It keeps the states and observations themselves, not copies, so it is right only while nothing else in the model has
 * changed since then: the list of <i>Undo</i> is emptied by every change that isn't a step.
 */
final class NodeState {

	/** One state of the node, with what the model keeps about it. */
	private static final class State {

		private final StateLink link;
		private final boolean exclusive;
		/** Whether the state knows the node. Those of true and false don't. */
		private final boolean known;

		State(StateLink link, ResidentNode node) {
			this.link = link;
			exclusive = link.isGloballyExclusive();
			known = link.getState().isPossibleValueOf(node);
		}

		@Override
		public boolean equals(Object other) {
			return other instanceof State && link == ((State) other).link && exclusive == ((State) other).exclusive
					&& known == ((State) other).known;
		}

		@Override
		public int hashCode() {
			return System.identityHashCode(link);
		}
	}

	private final ResidentNode node;
	private final int typeOfStates;
	private final List<State> states = new ArrayList<State>();
	private final NodeNumber number;
	private final boolean numberWithoutType;
	private final String table;
	private final List<RandomVariableFinding> observations;
	/** The model's list of named states, of all nodes: a step can add to it. */
	private final List<CategoricalStateEntity> named;

	NodeState(ResidentNode node) {
		this.node = node;
		typeOfStates = node.getTypeOfStates();
		for (StateLink link : node.getPossibleValueLinkList()) {
			states.add(new State(link, node));
		}
		number = node.getNumber();
		numberWithoutType = node.isNumberWithoutType();
		table = node.getTableFunction();
		observations = new ArrayList<RandomVariableFinding>(node.getRandomVariableFindingList());
		named = new ArrayList<CategoricalStateEntity>(model(node).getCategoricalStatesEntityContainer().getListEntity());
	}

	private static MultiEntityBayesianNetwork model(ResidentNode node) {
		return node.getMFrag().getMultiEntityBayesianNetwork();
	}

	/** Makes the node what it was. */
	void restore() {
		for (StateLink link : node.getPossibleValueLinkList()) {
			setKnown(link.getState(), false);
		}
		node.removeAllPossibleValues(); // first: a node with states can't become a number
		node.setNumber(number);
		node.setNumberWithoutType(numberWithoutType);
		node.setTypeOfStates(typeOfStates);
		for (State state : states) {
			state.link.setGloballyExclusive(state.exclusive);
			node.getPossibleValueLinkList().add(state.link); // the same link in the same place, which addPossibleValueLink doesn't give
			setKnown(state.link.getState(), state.known);
		}
		if (table != node.getTableFunction()) { // the same object, by which NumberEdits knows the starting distribution
			node.setTableFunction(table);
		}
		for (RandomVariableFinding finding : node.getRandomVariableFindingList()) {
			if (observations.stream().noneMatch(one -> one == finding)) { // what Undo or Redo takes out, the user removes (#4947)
				RemovedObservations.of(node.getMFrag().getMultiEntityBayesianNetwork()).record(finding);
			}
		}
		node.getRandomVariableFindingList().clear();
		node.getRandomVariableFindingList().addAll(observations);
		restoreNamed();
	}

	/**
	 * Gives the model the named states it had: one that came since, and that no node has, is gone with its name, so that it isn't saved;
	 * one that is missing comes back, the same object.
	 */
	private void restoreNamed() {
		MultiEntityBayesianNetwork model = model(node);
		List<CategoricalStateEntity> now = model.getCategoricalStatesEntityContainer().getListEntity();
		for (CategoricalStateEntity state : new ArrayList<CategoricalStateEntity>(now)) {
			if (!isIn(named, state) && !hasIt(model, state)) {
				model.getCategoricalStatesEntityContainer().removeEntity(state);
				model.getNamesUsed().remove(state.getName());
			}
		}
		for (CategoricalStateEntity state : named) {
			if (!isIn(now, state)) {
				now.add(state);
				model.getNamesUsed().add(state.getName());
			}
		}
	}

	private static boolean isIn(List<CategoricalStateEntity> list, CategoricalStateEntity state) {
		return list.stream().anyMatch(one -> one == state);
	}

	private static boolean hasIt(MultiEntityBayesianNetwork model, CategoricalStateEntity state) {
		return model.getMFragList().stream().flatMap(mfrag -> mfrag.getResidentNodeList().stream())
				.anyMatch(one -> state.isPossibleValueOf(one));
	}

	private void setKnown(Entity state, boolean known) {
		if (state.isPossibleValueOf(node) == known) {
			return;
		}
		if (known) {
			state.addNodeToListIsPossibleValueOf(node);
		} else {
			state.removeNodeFromListIsPossibleValueOf(node);
		}
	}

	/** @return whether the node is a number in both, or in none */
	boolean isNumberAs(NodeState other) {
		return (number != null || numberWithoutType) == (other.number != null || other.numberWithoutType);
	}

	boolean hasTableOf(NodeState other) {
		return Objects.equals(table, other.table);
	}

	/** @return whether the node is the same in both. Observations are compared as objects: a new one with the same value is another one */
	boolean isSameAs(NodeState other) {
		return isSameButObservations(other) && sameObjects(observations, other.observations);
	}

	/** @return whether nothing but the node's observations can differ */
	boolean isSameButObservations(NodeState other) {
		return node == other.node && typeOfStates == other.typeOfStates && states.equals(other.states) && Objects.equals(number, other.number)
				&& numberWithoutType == other.numberWithoutType && hasTableOf(other);
	}

	private static boolean sameObjects(List<?> some, List<?> others) {
		boolean same = some.size() == others.size();
		for (int i = 0; same && i < some.size(); i++) {
			same = some.get(i) == others.get(i);
		}
		return same;
	}
}
