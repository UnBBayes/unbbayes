package unbbayes.learning.mebn;

import java.lang.reflect.Method;

/**
 * One use of the MEBN engine by MEBN Learning (#2959). It waits for the engine's lock,
 * {@code unbbayes.prs.mebn.ssbn.EngineLock}, so it never runs together with a query in an editor's window. Call it off
 * the interface thread, and close it in the same thread.
 *
 * <p>The lock is found by name: the Python bridge compiles this module against the released MEBN plug-in, which may not
 * have it. Without it there is nothing to wait for, as before.</p>
 */
public final class EngineUse implements AutoCloseable {

	/** The lock's hold, or null when the MEBN plug-in has no lock. */
	private final AutoCloseable hold;

	private EngineUse(AutoCloseable hold) {
		this.hold = hold;
	}

	/**
	 * Takes the engine, waiting while something else has it.
	 *
	 * @param holder who takes it, as a user reads it in "The MEBN engine is busy with [holder]"
	 * @return the use, to be closed when the engine ends
	 */
	public static EngineUse begin(String holder) {
		Class<?> lock;
		try {
			lock = Class.forName("unbbayes.prs.mebn.ssbn.EngineLock", true, EngineUse.class.getClassLoader());
		} catch (ClassNotFoundException e) {
			return new EngineUse(null); // a MEBN plug-in from before the lock
		}
		try {
			Method acquire = lock.getMethod("acquire", String.class);
			return new EngineUse((AutoCloseable) acquire.invoke(lock.getMethod("getInstance").invoke(null), holder));
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException("The MEBN engine's lock could not be taken", e);
		}
	}

	/** Lets others use the engine. */
	@Override
	public void close() {
		if (hold == null) {
			return;
		}
		try {
			hold.close();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException("The MEBN engine's lock could not be released", e);
		}
	}
}
