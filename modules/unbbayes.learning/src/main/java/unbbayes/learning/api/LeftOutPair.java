package unbbayes.learning.api;

/**
 * Two variables with no arc between them, although some of the resamples connected them.
 * <p>
 * <b>Preview: may change until Learning 2.0.</b>
 */
public final class LeftOutPair {

	private final String from;
	private final String to;
	private final double strength;

	LeftOutPair(String from, String to, double strength) {
		this.from = from;
		this.to = to;
		this.strength = strength;
	}

	/** @return where the arc started in more of the resamples; if both are equal, the first one in the request's order */
	public String getFrom() {
		return from;
	}

	/** @return the other variable */
	public String getTo() {
		return to;
	}

	/** @return the share of the resamples that connected the two, in either direction, from 0 to 1 */
	public double getStrength() {
		return strength;
	}

	@Override
	public String toString() {
		return from + " -> " + to + " (" + strength + ")";
	}
}
