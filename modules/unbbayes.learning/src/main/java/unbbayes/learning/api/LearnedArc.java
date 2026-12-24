package unbbayes.learning.api;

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

	LearnedArc(String from, String to, boolean open, boolean required) {
		this.from = from;
		this.to = to;
		this.open = open;
		this.required = required;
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

	@Override
	public String toString() {
		return from + " -> " + to + (open ? " (open)" : "");
	}
}
