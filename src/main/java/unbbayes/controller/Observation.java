package unbbayes.controller;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;

import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.NumericFinding;

/**
 * What the user observed about one node: it is in a state, it is in none of one or more states, or how likely each state is; and about a
 * number, its value or a range (Core 5.0, #2988). It doesn't change, so it can be kept and entered again. The node can't give this back, because uncertain evidence
 * is no longer in it after an update.
 * <p>
 * Not yet public API: it can still change until Core 5.0.
 */
public final class Observation {

	private final int state;
	private final boolean not;
	private final float[] likelihood;
	/** Two or more states that the node isn't in, in their order; else null. */
	private final int[] several;
	/** What was observed of a number, as it was typed; else null. */
	private final NumericFinding number;

	private Observation(int state, boolean not, float[] likelihood) {
		this(state, not, likelihood, null, null);
	}

	private Observation(int state, boolean not, float[] likelihood, int[] several, NumericFinding number) {
		this.number = number;
		this.state = state;
		this.not = not;
		this.likelihood = likelihood;
		this.several = several;
	}

	/** @return the node is in the state with this index */
	public static Observation is(int state) {
		return new Observation(state, false, null);
	}

	/** @return the node is in any state but the one with this index */
	public static Observation isNot(int state) {
		return new Observation(state, true, null);
	}

	/**
	 * @param states one or more indexes; their order means nothing
	 * @return the node is in none of these states
	 */
	public static Observation isNoneOf(Collection<Integer> states) {
		int[] sorted = new TreeSet<Integer>(states).stream().mapToInt(Integer::intValue).toArray();
		if (sorted.length == 0) {
			throw new IllegalArgumentException("No state");
		}
		return sorted.length == 1 ? isNot(sorted[0]) : new Observation(-1, true, null, sorted, null);
	}

	/** @return the number has this value, or is in this range. No node can hold that, so it is calculated on a copy ({@link ObservedNumbers}) */
	public static Observation ofNumber(NumericFinding finding) {
		return new Observation(-1, false, null, null, Objects.requireNonNull(finding));
	}

	/**
	 * What the numbers of uncertain evidence in a network say. When some are 0 and the others are all the same, the node is in none of those
	 * states, with one as with several. It stays weights, as {@link #isNoneOf} of two or more is entered, also when there is only one: those are
	 * the numbers that the node holds (#2989).
	 */
	public static Observation ofWeights(float... weights) {
		float most = 0;
		for (float weight : weights) {
			most = Math.max(most, weight);
		}
		List<Integer> none = new ArrayList<Integer>();
		for (int i = 0; i < weights.length; i++) {
			if (weights[i] == 0) {
				none.add(i);
			} else if (Math.abs(weights[i] / most - 1) > SAME) {
				return uncertain(weights);
			}
		}
		return none.isEmpty() || most == 0 ? uncertain(weights)
				: new Observation(-1, true, null, none.stream().mapToInt(Integer::intValue).toArray(), null);
	}

	/** @return uncertain evidence, with a number for each state */
	public static Observation uncertain(float... likelihood) {
		return new Observation(-1, false, likelihood.clone());
	}

	/** @return the index of the state; -1 for uncertain evidence, for a number, and for more than one state in {@link #getExcluded()} */
	public int getState() {
		return several != null && several.length == 1 ? several[0] : state;
	}

	/** @return the value or the range that was observed of a number; null for a node with states */
	public NumericFinding getNumber() {
		return number;
	}

	/** @return whether it says that the node is <b>not</b> in {@link #getExcluded()} */
	public boolean isNot() {
		return not;
	}

	/** @return the states that the node is not in, in their order; empty if it says something else */
	public List<Integer> getExcluded() {
		return several != null ? Arrays.stream(several).boxed().collect(Collectors.toList())
				: not ? Collections.singletonList(state) : Collections.<Integer>emptyList();
	}

	/**
	 * @return whether the node itself holds it, as a finding. A finding has one state, so uncertain evidence and more than one excluded state are
	 *         entered as weights, for which the algorithm adds a node; and what was observed of a number is in no node at all
	 */
	boolean isFinding() {
		return likelihood == null && several == null && number == null;
	}

	/** @return the weight of each state. @param size how many states the node has */
	float[] getWeights(int size) {
		if (likelihood != null) {
			return likelihood;
		}
		float[] weights = new float[size];
		Arrays.fill(weights, not ? 1 : 0);
		for (int each : several != null ? several : new int[] {state}) {
			if (each < size) {
				weights[each] = not ? 0 : 1;
			}
		}
		return weights;
	}

	/** @return the number for each state, or null if the evidence isn't uncertain */
	public float[] getLikelihood() {
		return likelihood == null ? null : likelihood.clone();
	}

	/** Two numbers of uncertain evidence that differ by less are the same: the engine keeps them as rounded weights. */
	private static final float SAME = 1e-5f;

	/** @return whether it is entered as weights that say the same as these numbers: only their proportions count */
	public boolean hasProportionsOf(float[] numbers) {
		if (isFinding() || number != null || numbers == null || likelihood != null && likelihood.length != numbers.length) {
			return false;
		}
		float[] weights = getWeights(numbers.length);
		float most = 0, othersMost = 0;
		for (int i = 0; i < numbers.length; i++) {
			most = Math.max(most, weights[i]);
			othersMost = Math.max(othersMost, numbers[i]);
		}
		for (int i = 0; i < numbers.length; i++) {
			if (Math.abs(weights[i] / most - numbers[i] / othersMost) > SAME) {
				return false;
			}
		}
		return true;
	}

	/** Enters it into a node without a finding. The beliefs change with the next propagation. A number's node stays as it is. */
	void enterInto(TreeVariable node) {
		if (number != null) {
			return;
		}
		if (!isFinding()) {
			node.addLikeliHood(getWeights(node.getStatesSize()).clone());
		} else {
			node.addFinding(state, not);
		}
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Observation && state == ((Observation) other).state && not == ((Observation) other).not
				&& Arrays.equals(likelihood, ((Observation) other).likelihood) && Arrays.equals(several, ((Observation) other).several)
				&& written(number).equals(written(((Observation) other).number));
	}

	@Override
	public int hashCode() {
		return 31 * (31 * state + (not ? 1 : 0)) + Arrays.hashCode(likelihood) + Arrays.hashCode(several) + written(number).hashCode();
	}

	/** A finding has no equality of its own. */
	private static String written(NumericFinding finding) {
		return finding == null ? "" : finding.isValue() + " " + finding.getLow() + " " + finding.getHigh();
	}

	@Override
	public String toString() {
		return number != null ? number.toString() : likelihood != null ? "uncertain " + Arrays.toString(likelihood) : (not ? "not " : "") + (several != null ? Arrays.toString(several) : state);
	}
}
