package unbbayes.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import unbbayes.actions.NumericNodes;
import unbbayes.controller.Observation;
import unbbayes.prs.Node;

/**
 * An {@link Observation} by the names of the states instead of their indexes, so that it survives edits of the network
 * between <i>Beliefs</i> and <i>Model</i> (#2999; decision D9 of {@code docs/design/core-5.md}).
 */
final class KeptObservation {

	/** The state, or the states that the node is not in; null for uncertain evidence. */
	private final Set<String> states;
	private final boolean not;
	/** Whether it was one state that the node isn't in, held as weights and not as a finding (#2989). */
	private final boolean oneAsWeights;
	/** The number of each state, or null if the evidence isn't uncertain. */
	private final Map<String, Float> numbers;
	/** What was observed of a number; else null. An edit of its scale can leave it without an answer, and then the next update refuses it. */
	private final Observation number;

	KeptObservation(Node node, Observation observation) {
		float[] likelihood = observation.getLikelihood();
		not = observation.isNot();
		oneAsWeights = observation.getExcluded().size() == 1 && !observation.equals(Observation.isNot(observation.getState()));
		number = observation.getNumber() == null ? null : observation;
		if (number != null) {
			states = null;
			numbers = null;
		} else if (likelihood == null) {
			states = new LinkedHashSet<String>();
			for (int state : not ? observation.getExcluded() : Collections.singletonList(observation.getState())) {
				states.add(node.getStateAt(state));
			}
			numbers = null;
		} else {
			states = null;
			numbers = new LinkedHashMap<String, Float>();
			for (int i = 0; i < likelihood.length; i++) {
				numbers.put(node.getStateAt(i), likelihood[i]);
			}
		}
	}

	private KeptObservation(Set<String> states, boolean not, boolean oneAsWeights, Map<String, Float> numbers) {
		this.states = states;
		this.not = not;
		this.oneAsWeights = oneAsWeights;
		this.numbers = numbers;
		this.number = null;
	}

	/** @return whether it is entered as numbers, whose meaning depends on the algorithm: likelihoods or new probabilities (#2989) */
	boolean isWithNumbers() {
		return numbers != null || number == null && (states.size() > 1 || oneAsWeights);
	}

	/** @return the same observation after the node's states got other names, from the old name to the new one (#3814) */
	KeptObservation renamed(Map<String, String> names) {
		if (number != null) {
			return this;
		}
		if (numbers == null) {
			Set<String> renamed = new LinkedHashSet<String>();
			states.forEach(state -> renamed.add(names.getOrDefault(state, state)));
			return new KeptObservation(renamed, not, oneAsWeights, null);
		}
		Map<String, Float> renamed = new LinkedHashMap<String, Float>();
		numbers.forEach((name, number) -> renamed.put(names.getOrDefault(name, name), number));
		return new KeptObservation(null, not, oneAsWeights, renamed);
	}

	/**
	 * @return the observation for the node as it is now, or null if it has lost its meaning there. A state that the node wasn't in can be gone:
	 *         the others still say the same
	 */
	Observation on(Node node) {
		if (number != null) {
			return NumericNodes.isNumber(node) ? number : null; // it can have got states since
		}
		if (numbers == null) {
			List<Integer> found = new ArrayList<Integer>();
			Set<String> names = new HashSet<String>();
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (states.contains(node.getStateAt(i))) {
					if (!names.add(node.getStateAt(i))) {
						return null; // two states have the name, and nobody can tell which one is meant
					}
					found.add(i);
				}
			}
			if (found.isEmpty() || not && found.size() == node.getStatesSize()) {
				return null;
			}
			if (!oneAsWeights) {
				return not ? Observation.isNoneOf(found) : Observation.is(found.get(0));
			}
			float[] ruledOut = new float[node.getStatesSize()];
			Arrays.fill(ruledOut, 1);
			found.forEach(state -> ruledOut[state] = 0);
			return Observation.ofWeights(ruledOut);
		}
		float[] likelihood = new float[node.getStatesSize()];
		Set<String> names = new HashSet<String>();
		for (int i = 0; i < likelihood.length; i++) {
			Float number = numbers.get(node.getStateAt(i));
			if (number == null || !names.add(node.getStateAt(i))) {
				return null; // nobody gave a number for this state, or two states have the name
			}
			likelihood[i] = number;
		}
		return likelihood.length == numbers.size() ? Observation.uncertain(likelihood) : null;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof KeptObservation && Objects.equals(states, ((KeptObservation) other).states)
				&& not == ((KeptObservation) other).not && oneAsWeights == ((KeptObservation) other).oneAsWeights && Objects.equals(numbers, ((KeptObservation) other).numbers)
				&& Objects.equals(number, ((KeptObservation) other).number);
	}

	@Override
	public int hashCode() {
		return Objects.hash(states, not, oneAsWeights, numbers, number);
	}

	@Override
	public String toString() {
		return number != null ? number.toString() : numbers != null ? numbers.toString() : (not ? "not " : "") + String.join(", ", states);
	}
}
