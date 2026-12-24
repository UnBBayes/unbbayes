package unbbayes.learning.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.OptionalDouble;

/**
 * An arc that was learned.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LearnedArc {

	private final String from;
	private final String to;
	private final boolean open;
	private final boolean required;
	private final OptionalDouble strength;

	LearnedArc(String from, String to, boolean open, boolean required, OptionalDouble strength) {
		this.from = from;
		this.to = to;
		this.open = open;
		this.required = required;
		this.strength = strength;
	}

	/** @return the variable where it starts */
	public String getFrom() {
		return from;
	}

	/** @return the variable that it points to */
	public String getTo() {
		return to;
	}

	/** @return whether the data and the facts fit the other direction just as well */
	public boolean isOpen() {
		return open;
	}

	/** @return whether the arc is there because the request says so */
	public boolean isRequired() {
		return required;
	}

	/**
	 * @return the share of the resamples that connected the two variables, in either direction, from 0 to 1. It says nothing
	 *         about the direction. Empty if there are no shares, see {@link LearningResult#getNoShares()}
	 */
	public OptionalDouble getStrength() {
		return strength;
	}

	/** @return the arc between two variables, whichever way it points, or null */
	static LearnedArc find(List<LearnedArc> arcs, String one, String other) {
		for (LearnedArc arc : arcs) {
			if (arc.from.equals(one) && arc.to.equals(other) || arc.from.equals(other) && arc.to.equals(one)) {
				return arc;
			}
		}
		return null;
	}

	/** @return the pairs that none of the arcs connects */
	static List<LeftOutPair> without(List<LeftOutPair> pairs, List<LearnedArc> arcs) {
		List<LeftOutPair> left = new ArrayList<LeftOutPair>();
		for (LeftOutPair pair : pairs) {
			if (find(arcs, pair.getFrom(), pair.getTo()) == null) {
				left.add(pair);
			}
		}
		return Collections.unmodifiableList(left);
	}

	LearnedArc withStrength(OptionalDouble strength) {
		return new LearnedArc(from, to, open, required, strength);
	}

	@Override
	public String toString() {
		return from + " -> " + to + (open ? " (open)" : "")
				+ (strength.isPresent() ? " (" + strength.getAsDouble() + ")" : "");
	}
}
