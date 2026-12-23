package unbbayes.learning;

/**
 * Thrown by {@link HillClimbing} and {@link K2} when their search is cancelled, through a
 * {@link CancelFlag} or by interrupting the thread that runs it (issue #1687).
 * <p>
 * A cancelled search returns no result: the learner's constructor throws, and before it does it puts
 * every variable's parent list back as it was at the start, so a network that is only half learned
 * never looks finished. Unchecked, so the learners' signatures do not change.
 */
public class LearningCancelledException extends RuntimeException {

	private static final long serialVersionUID = 1L;

	/** Creates the exception with the standard message. */
	public LearningCancelledException() {
		super("The learning was cancelled");
	}
}
