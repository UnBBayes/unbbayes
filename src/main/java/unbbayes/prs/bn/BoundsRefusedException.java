package unbbayes.prs.bn;

/**
 * Thrown by {@link PosteriorBounds} when it refuses a request, with the {@link Reason} and a
 * message that names the cause (the node, the row, what to change). Interval answers (issue
 * #2587, design: {@code docs/design/interval-answers.md}) never return a number they cannot
 * stand behind, so every refusal is an exception, not a result.
 * <p>
 * It extends {@link IllegalArgumentException} because every refusal is about the request: a
 * range, the evidence, or the network handed in.
 */
public class BoundsRefusedException extends IllegalArgumentException {

	private static final long serialVersionUID = 1L;

	/** Why a request was refused. */
	public enum Reason {
		/** A row's ranges cannot sum to 1: the credal set is empty. */
		EMPTY_RANGE_SET,
		/** The network has a decision or utility node, or a node that is not a chance node. */
		UNSUPPORTED_NODE,
		/** The evidence may have probability 0 under some tables inside the ranges. */
		EVIDENCE_PROBABILITY_ZERO,
		/** A table or an intermediate result would need too many cells. */
		TOO_LARGE,
		/** Anything else wrong with the arguments (evidence on the query node, a bad row, ...). */
		BAD_ARGUMENT
	}

	private final Reason reason;

	/**
	 * @param reason  why the request was refused
	 * @param message what the caller sees; it should name the node and the row where there is one
	 */
	public BoundsRefusedException(Reason reason, String message) {
		super(message);
		this.reason = reason;
	}

	/** @return why the request was refused */
	public Reason getReason() {
		return reason;
	}
}
