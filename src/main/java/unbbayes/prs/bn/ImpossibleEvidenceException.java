package unbbayes.prs.bn;

/**
 * Thrown by {@link JunctionTreeAlgorithm#checkEvidence(unbbayes.util.extension.bn.inference.IInferenceAlgorithm)} when
 * there is no answer to give for the findings: they can't all be true, or together they are too improbable for the numbers of the engine (#2923). Before,
 * the network window showed only zeros, with no message.
 * <p>
 * The findings stay entered, so the user can remove or change one and propagate again. The probabilities of the other
 * nodes are the ones of the compiled network without findings.
 */
public class ImpossibleEvidenceException extends IllegalStateException {

	private static final long serialVersionUID = 1L;

	/** See {@link #isTooImprobable()}. */
	private final boolean tooImprobable;

	/**
	 * @param message : what to tell the user.
	 * @param tooImprobable : see {@link #isTooImprobable()}.
	 */
	public ImpossibleEvidenceException(String message, boolean tooImprobable) {
		super(message);
		this.tooImprobable = tooImprobable;
	}

	/**
	 * @return false if the findings have probability 0, so they contradict each other or a 0 in a table; true if they
	 *         may be possible, but are too improbable to compute with.
	 */
	public boolean isTooImprobable() {
		return tooImprobable;
	}
}
