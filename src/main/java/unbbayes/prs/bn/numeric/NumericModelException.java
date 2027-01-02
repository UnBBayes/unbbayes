package unbbayes.prs.bn.numeric;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/** Something in a numeric node's type, edges or distribution that cannot be used, with a message for its author. */
public class NumericModelException extends IllegalArgumentException {

	private static final long serialVersionUID = 1L;

	/**
	 * What is wrong, for a program that says it in its own words (#4095). Only reasons that are easy to meet have one.
	 * A bin is an interval of <code>bins { ... }</code>.
	 */
	public enum Reason {
		/** a node below uses the number's value, which isn't known inside a bin; about: that node */
		VALUE_IN_BINS,
		/** a node below needs an edge inside a bin; about: that node, and the edge */
		LIMIT_IN_BIN,
		/** the probabilities of the bins don't add up to 1; about: their sum */
		BINS_SUM,
		/** a bin is outside the range of the number; about: nothing */
		BINS_OUTSIDE,
		/** a normal distribution has almost no probability where it is kept; about: the two ends, which can be infinite */
		FAR_AWAY,
		/** a standard deviation is 0 or less; about: its value */
		DEVIATION,
		/** a formula alone fixes the value; about: the formula, and the {@link NumericType} of the number */
		ONE_VALUE,
		/** the width of a uniform range is above the largest number; about: nothing */
		TOO_WIDE
	}

	private final int position;
	private final Reason reason;
	private final transient List<Object> about;

	public NumericModelException(String message) {
		this(message, -1);
	}

	/** @param position where in the text the problem is, from 0, or -1 if it is in no text */
	public NumericModelException(String message, int position) {
		this(message, position, null);
	}

	/** @param about what {@link Reason} says for this reason */
	NumericModelException(String message, int position, Reason reason, Object... about) {
		super(message);
		this.position = position;
		this.reason = reason;
		this.about = Collections.unmodifiableList(Arrays.asList(about));
	}

	/** @return what is wrong, or null if only the message says it */
	public Reason getReason() {
		return reason;
	}

	/** @return the names, as String, and the numbers, as Double, that {@link Reason} lists for the reason; else empty */
	public List<Object> getAbout() {
		return about == null ? Collections.<Object>emptyList() : about;
	}

	/** @return where in the text the problem is, from 0, or -1 */
	public int getPosition() {
		return position;
	}
}
