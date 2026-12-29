package unbbayes.controller;

import java.util.Arrays;

import unbbayes.prs.bn.TreeVariable;

/**
 * What the user observed about one node: it is in a state, it is not in a state, or how likely each state is (Core 5.0,
 * #2988). It doesn't change, so it can be kept and entered again. The node can't give this back, because uncertain evidence
 * is no longer in it after an update.
 * <p>
 * Not yet public API: it can still change until Core 5.0.
 */
public final class Observation {

	private final int state;
	private final boolean not;
	private final float[] likelihood;

	private Observation(int state, boolean not, float[] likelihood) {
		this.state = state;
		this.not = not;
		this.likelihood = likelihood;
	}

	/** @return the node is in the state with this index */
	public static Observation is(int state) {
		return new Observation(state, false, null);
	}

	/** @return the node is in any state but the one with this index */
	public static Observation isNot(int state) {
		return new Observation(state, true, null);
	}

	/** @return uncertain evidence, with a number for each state */
	public static Observation uncertain(float... likelihood) {
		return new Observation(-1, false, likelihood.clone());
	}

	/** @return the index of the state, or -1 for uncertain evidence */
	public int getState() {
		return state;
	}

	/** @return whether it says that the node is <b>not</b> in {@link #getState()} */
	public boolean isNot() {
		return not;
	}

	/** @return the number for each state, or null if the evidence isn't uncertain */
	public float[] getLikelihood() {
		return likelihood == null ? null : likelihood.clone();
	}

	/** Enters it into a node without a finding. The beliefs change with the next propagation. */
	void enterInto(TreeVariable node) {
		if (likelihood != null) {
			node.addLikeliHood(likelihood.clone());
		} else {
			node.addFinding(state, not);
		}
	}

	@Override
	public boolean equals(Object other) {
		return other instanceof Observation && state == ((Observation) other).state && not == ((Observation) other).not
				&& Arrays.equals(likelihood, ((Observation) other).likelihood);
	}

	@Override
	public int hashCode() {
		return 31 * (31 * state + (not ? 1 : 0)) + Arrays.hashCode(likelihood);
	}

	@Override
	public String toString() {
		return likelihood != null ? "uncertain " + Arrays.toString(likelihood) : (not ? "not " : "") + state;
	}
}
