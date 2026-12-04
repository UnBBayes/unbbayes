package unbbayes.gui.util;

import java.lang.reflect.InvocationTargetException;
import java.util.concurrent.Callable;

import javax.swing.SwingUtilities;

/**
 * Runs code on the event dispatch thread (EDT) from a background thread and waits for it,
 * for background tasks that must show their progress or result in Swing (issue #117).
 */
public final class SwingThreads {

	private SwingThreads() {
	}

	/**
	 * Runs {@code step} on the EDT and waits for it; runs it directly when already on the
	 * EDT. A runtime exception or error thrown by {@code step} is rethrown unchanged.
	 *
	 * @throws IllegalStateException if the calling thread is interrupted while waiting
	 */
	public static void runAndWait(Runnable step) {
		if (SwingUtilities.isEventDispatchThread()) {
			step.run();
			return;
		}
		try {
			SwingUtilities.invokeAndWait(step);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException("Interrupted while waiting for the EDT", e);
		} catch (InvocationTargetException e) {
			Throwable cause = e.getCause();
			if (cause instanceof RuntimeException) {
				throw (RuntimeException) cause;
			}
			if (cause instanceof Error) {
				throw (Error) cause;
			}
			throw new IllegalStateException(cause);
		}
	}

	/**
	 * Like {@link #runAndWait(Runnable)}, returning what {@code step} returns. A checked
	 * exception thrown by {@code step} is wrapped in an {@link IllegalStateException}.
	 */
	public static <T> T callAndWait(final Callable<T> step) {
		final Object[] result = new Object[1];
		runAndWait(new Runnable() {
			public void run() {
				try {
					result[0] = step.call();
				} catch (RuntimeException e) {
					throw e;
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			}
		});
		@SuppressWarnings("unchecked")
		T value = (T) result[0];
		return value;
	}
}
