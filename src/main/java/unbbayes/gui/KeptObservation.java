package unbbayes.gui;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import unbbayes.controller.Observation;
import unbbayes.prs.Node;

/**
 * An {@link Observation} by the names of the states instead of their indexes, so that it survives edits of the network
 * between <i>Beliefs</i> and <i>Model</i> (#2999; decision D9 of {@code docs/design/core-5.md}).
 */
final class KeptObservation {

	/** The state, or null for uncertain evidence. */
	private final String state;
	private final boolean not;
	/** The number of each state, or null if the evidence isn't uncertain. */
	private final Map<String, Float> numbers;

	KeptObservation(Node node, Observation observation) {
		float[] likelihood = observation.getLikelihood();
		not = observation.isNot();
		if (likelihood == null) {
			state = node.getStateAt(observation.getState());
			numbers = null;
		} else {
			state = null;
			numbers = new LinkedHashMap<String, Float>();
			for (int i = 0; i < likelihood.length; i++) {
				numbers.put(node.getStateAt(i), likelihood[i]);
			}
		}
	}

	/** @return the observation for the node as it is now, or null if it has lost its meaning there */
	Observation on(Node node) {
		if (numbers == null) {
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (state.equals(node.getStateAt(i))) {
					return not ? Observation.isNot(i) : Observation.is(i);
				}
			}
			return null;
		}
		float[] likelihood = new float[node.getStatesSize()];
		for (int i = 0; i < likelihood.length; i++) {
			Float number = numbers.get(node.getStateAt(i));
			if (number == null) {
				return null; // nobody gave a number for this state
			}
			likelihood[i] = number;
		}
		return likelihood.length == numbers.size() ? Observation.uncertain(likelihood) : null;
	}

	String getState() {
		return state;
	}

	boolean isNot() {
		return not;
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof KeptObservation && Objects.equals(state, ((KeptObservation) other).state)
				&& not == ((KeptObservation) other).not && Objects.equals(numbers, ((KeptObservation) other).numbers);
	}

	@Override
	public int hashCode() {
		return Objects.hash(state, not, numbers);
	}

	@Override
	public String toString() {
		return numbers != null ? numbers.toString() : (not ? "not " : "") + state;
	}
}
