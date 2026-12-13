package unbbayes.prs.bn.inference.extension.edge;

import javax.swing.SwingUtilities;

/**
 * Runs a test's GUI steps on the event dispatch thread (#1603).
 * <p>
 * The edge-strength tests build a {@code NetworkWindow}, switch it to the compilation pane and paint its viewport.
 * Swing rebuilds the graph pane's children on the event thread while it handles the events those steps queue, so
 * doing them on the test thread raced with that rebuild and failed now and then in CI with component-index errors
 * ("No such child", "illegal component position"). The same cause as #887.
 */
final class OnEdt {

	/** A block of GUI steps that may throw, like a JUnit test body. */
	interface Steps {
		/**
		 * Runs the steps.
		 * @throws Exception whatever the steps throw; the caller's test sees it unchanged
		 */
		void run() throws Exception;
	}

	private OnEdt() {
	}

	/**
	 * Runs {@code steps} on the event dispatch thread and waits for them, after the events already queued there.
	 * A failure inside (an exception or an {@link AssertionError}) is rethrown on the calling thread as it was.
	 *
	 * @param steps the GUI steps
	 * @throws Exception what the steps threw, or an interruption while waiting
	 */
	static void run(Steps steps) throws Exception {
		if (SwingUtilities.isEventDispatchThread()) {
			steps.run();
			return;
		}
		Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				steps.run();
			} catch (Throwable t) {
				failure[0] = t;
			}
		});
		if (failure[0] instanceof Exception) {
			throw (Exception) failure[0];
		}
		if (failure[0] instanceof Error) {
			throw (Error) failure[0];
		}
	}
}
