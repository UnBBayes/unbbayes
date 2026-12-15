package unbbayes.learning;

/**
 * A switch another thread flips to stop a running search (issue #1687). Pass it to the constructor of
 * {@link HillClimbing} or {@link K2}, which run their whole search in the constructor, and call
 * {@link #cancel()} from any thread: the search stops at its next score (well under a step) and the
 * constructor throws {@link LearningCancelledException}.
 * <p>
 * Interrupting the thread that runs the search has the same effect, so a caller that already owns a
 * worker thread (an executor with a timeout, for example) needs no flag.
 */
public final class CancelFlag {

	private volatile boolean cancelled;

	/** Asks the search that holds this flag to stop. Safe to call from any thread, and more than once. */
	public void cancel() {
		cancelled = true;
	}

	/** @return whether {@link #cancel()} was called. */
	public boolean isCancelled() {
		return cancelled;
	}
}
