package unbbayes.draw;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.function.IntToDoubleFunction;

import unbbayes.actions.NumberAnswer;
import unbbayes.prs.Node;
import unbbayes.prs.bn.numeric.NumericFinding;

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

	/** @return the rows of a decision that show expected values or best choices in the place of the states; null for any other node */
	default List<ChoiceRows.Row> getChoices(Node node) {
		return null;
	}

	/** @return whether the node has a number for each state; false while a decision that changes them is open */
	default boolean hasNumbers(Node node) {
		return true;
	}

	/** @return fewer words than {@link #getTitleNote}, for a card that would get too wide with them */
	default String getShortTitleNote(Node node) {
		return getTitleNote(node);
	}

	/**
	 * @return the sentences among the title notes that the node's card can get, which make way for their short form when they are too long for a
	 *         card
	 */
	default List<String> getPossibleTitleSentences(Node node) {
		return Collections.emptyList();
	}

	/** @return every other title note that the node's card can get, each shown whole, so that it has room for them from the start */
	default List<String> getPossibleTitleNotes(Node node) {
		return Collections.emptyList();
	}

	/** @return rows as long and as many as a decision's card can ever have; null for another node */
	default List<ChoiceRows.Row> getPossibleChoices(Node node) {
		return null;
	}

	/** @return a few words beside the name about what the numbers are, such as <i>expected value</i>; null for none */
	default String getTitleNote(Node node) {
		return null;
	}

	/** @return the probability of a state, from 0 to 1 */
	double getBelief(Node node, int state);

	/** @return whether this state was observed */
	boolean isObserved(Node node, int state);

	/** @return whether something was learned about the node that doesn't settle its state: uncertain evidence */
	default boolean isUncertain(Node node) {
		return false;
	}

	/** @return whether the user said that the node isn't in this state */
	default boolean isRuledOut(Node node, int state) {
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

	/** @return whether the node is a number: then {@link #getNumber} says what is believed about it, and it has no states to show */
	default boolean isNumber(Node node) {
		return false;
	}

	/** @return what the card of a number shows, for an observed one what was believed before any evidence; null while it is calculated */
	default NumberAnswer getNumber(Node node) {
		return null;
	}

	/** @return the value or the range that was observed of a number; null if nothing was */
	default NumericFinding getObservedNumber(Node node) {
		return null;
	}

	/** @return whether the probabilities or the average are close and not exact, because a formula uses the value of a number */
	default boolean isApproximate(Node node) {
		return false;
	}

	/** @return more about the node, for its tooltip; null for none */
	default String getHint(Node node) {
		return null;
	}

	/** @return the most likely of the states to show, the first one of several; -1 if there are none */
	default int getMostLikely(Node node) {
		int best = -1;
		for (int state : getStates(node)) {
			if (best < 0 || getBelief(node, state) - getBelief(node, best) > 1e-6) { // not for rounding
				best = state;
			}
		}
		return best;
	}

	/**
	 * @param rows how many states the card has a row for
	 * @return the states, in the order that decides which ones have a row on a card that can't show all: the most likely first
	 */
	default List<Integer> getRanking(Node node, int rows) {
		return rank(getStates(node), state -> getBelief(node, state));
	}

	/** @return the states, the most likely first; those that are equally likely but for rounding stay in their order */
	static List<Integer> rank(List<Integer> states, IntToDoubleFunction belief) {
		List<Integer> ranked = new ArrayList<Integer>(states);
		ranked.sort(Comparator.comparingDouble(state -> -Math.rint(belief.applyAsDouble(state) * 1e6)));
		return ranked;
	}

	/** @return whether one of the node's states was ruled out */
	default boolean isRuledOut(Node node) {
		for (int state : getStates(node)) {
			if (isRuledOut(node, state)) {
				return true;
			}
		}
		return false;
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
