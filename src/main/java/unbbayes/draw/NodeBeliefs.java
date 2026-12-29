package unbbayes.draw;

import java.util.List;

import unbbayes.prs.Node;

/**
 * What the belief parts show of a node (Core 5.0, #2989; MEBN editor 2.0, #2881): the {@linkplain BeliefCard card} on
 * the canvas, the list of evidence and the bars of one node. The window that has the network says it, so the parts know
 * nothing of how the numbers were calculated or of what the states mean.
 * <p>
 * <b>Not yet public API:</b> nothing in Core 4.x uses it, and it may change until MEBN 2.0 ships.
 */
public interface NodeBeliefs {

	/** @return the name to show */
	String getName(Node node);

	/** @return the states to show, in the order to show them */
	List<Integer> getStates(Node node);

	/** @return the probability of a state, from 0 to 1 */
	double getBelief(Node node, int state);

	/** @return whether this state was observed */
	boolean isObserved(Node node, int state);

	/** @return whether something was learned about the node that doesn't settle its state: uncertain evidence */
	default boolean isUncertain(Node node) {
		return false;
	}

	/** @return whether a click on a state means anything; without, the numbers can only be read */
	default boolean isObservable(Node node) {
		return true;
	}

	/** @return whether the state is written in the warning colour, because something is wrong when it is possible */
	default boolean isWarning(Node node, int state) {
		return false;
	}

	/** @return the probability to compare with, for the mark on a bar; NaN for none */
	default double getBeliefBefore(Node node, int state) {
		return Double.NaN;
	}

	/** @return more about the node, for its tooltip; null for none */
	default String getHint(Node node) {
		return null;
	}

	/** @return the most likely of the states to show, the first one of several; -1 if there are none */
	default int getMostLikely(Node node) {
		int best = -1;
		for (int state : getStates(node)) {
			if (best < 0 || getBelief(node, state) > getBelief(node, best)) {
				best = state;
			}
		}
		return best;
	}

	/** @return whether one of the node's states was observed */
	default boolean isObserved(Node node) {
		for (int state : getStates(node)) {
			if (isObserved(node, state)) {
				return true;
			}
		}
		return false;
	}
}
