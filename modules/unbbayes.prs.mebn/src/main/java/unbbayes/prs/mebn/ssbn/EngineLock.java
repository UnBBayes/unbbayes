package unbbayes.prs.mebn.ssbn;

/**
 * The one lock of the MEBN engine (#2959). PowerLoom is a single engine for the whole program, so two queries, or a
 * query and a change of a knowledge base, must not run at the same time, whichever window or plug-in starts them.
 * <p>
 * Whoever uses the engine says who they are, takes the lock for as long as the engine works, and releases it when the
 * engine ends:
 *
 * <pre>
 * try (EngineLock.Hold hold = EngineLock.getInstance().acquireNow("a query on StarTrek")) {
 * 	// fill the knowledge base, generate the network
 * }
 * </pre>
 *
 * Code on the interface thread uses {@link #acquireNow(String)}, which never waits, so the window can say who has the
 * engine. Code without a window can wait, with {@link #acquire(String)}.
 * <p>
 * The lock belongs to a thread. A thread that has it can take it again, for example when a query loads a knowledge
 * base, and keeps it until its first hold is closed. While it does, {@link #getHolder()} stays the first name.
 */
public final class EngineLock {

	private static final EngineLock INSTANCE = new EngineLock();

	/** The thread that has the lock, or null. This and the two below are guarded by {@code this}. */
	private Thread owner;
	/** How many holds the owner has open. */
	private int depth;
	/** The name given with the owner's first hold. */
	private String holder;

	/** Only for {@link #getInstance()} and for tests: the engine is one, so the program needs only one lock. */
	EngineLock() {
	}

	/** @return the program's lock */
	public static EngineLock getInstance() {
		return INSTANCE;
	}

	/**
	 * Takes the lock if it is free, without waiting.
	 *
	 * @param name who takes it, in words a user understands: "The MEBN engine is busy with [name]"
	 * @return the hold, to be closed by the same thread
	 * @throws EngineBusyException if another thread has the lock; it names the holder
	 */
	public synchronized Hold acquireNow(String name) {
		checkName(name);
		if (isTakenByAnother()) {
			throw new EngineBusyException(holder);
		}
		return take(name);
	}

	/**
	 * Takes the lock, waiting as long as another thread has it. Never call it on the interface thread, because every
	 * window would freeze until the engine is free: a line on standard error then names the code that did. An
	 * interrupt doesn't end the wait, as with {@code synchronized}; the thread stays interrupted.
	 *
	 * @param name who takes it, as in {@link #acquireNow(String)}
	 * @return the hold, to be closed by the same thread
	 */
	public synchronized Hold acquire(String name) {
		checkName(name);
		// also when the lock is free now, so that such code is found before it freezes someone's window
		if (owner != Thread.currentThread() && isInterfaceThread()) {
			System.err.println("[EngineLock] " + findCaller(new Throwable().getStackTrace()) + " waits for the MEBN "
					+ "engine on the interface thread (" + name + "): every window freezes until the engine is free. "
					+ "Run it on another thread.");
		}
		boolean interrupted = false;
		while (isTakenByAnother()) {
			try {
				wait();
			} catch (InterruptedException e) {
				interrupted = true;
			}
		}
		if (interrupted) {
			Thread.currentThread().interrupt();
		}
		return take(name);
	}

	/** @return who has the lock, or null if it is free */
	public synchronized String getHolder() {
		return holder;
	}

	private static void checkName(String name) {
		if (name == null || name.trim().isEmpty()) {
			throw new IllegalArgumentException("Say who takes the engine's lock");
		}
	}

	/**
	 * Tells by the class's name, because {@code SwingUtilities.isEventDispatchThread()} starts the window toolkit,
	 * which a program without windows must not do.
	 */
	private static boolean isInterfaceThread() {
		return "java.awt.EventDispatchThread".equals(Thread.currentThread().getClass().getName());
	}

	/**
	 * @return the first caller outside the engine's own package, such as a plug-in that runs a headless query.
	 *         Java's own calls are left out, because MEBN Learning takes the lock by reflection
	 */
	static StackTraceElement findCaller(StackTraceElement[] stack) {
		String enginePackage = EngineLock.class.getPackage().getName() + ".";
		for (StackTraceElement call : stack) {
			String name = call.getClassName();
			if (!name.startsWith(enginePackage) && !name.startsWith("java.") && !name.startsWith("jdk.")
					&& !name.startsWith("sun.")) {
				return call;
			}
		}
		return stack[stack.length - 1];
	}

	private boolean isTakenByAnother() {
		return owner != null && owner != Thread.currentThread();
	}

	private Hold take(String name) {
		if (owner == null) {
			owner = Thread.currentThread();
			holder = name;
		}
		depth++;
		return new Hold(this);
	}

	private synchronized void release(Hold hold) {
		if (hold.closed) {
			return;
		}
		if (owner != Thread.currentThread()) {
			throw new IllegalMonitorStateException("Only the thread that took the engine's lock can release it");
		}
		hold.closed = true;
		depth--;
		if (depth == 0) {
			owner = null;
			holder = null;
			notifyAll();
		}
	}

	/** One use of the engine. Closing it a second time does nothing. */
	public static final class Hold implements AutoCloseable {

		private final EngineLock lock;
		private boolean closed;

		private Hold(EngineLock lock) {
			this.lock = lock;
		}

		/**
		 * Ends this use of the engine.
		 *
		 * @throws IllegalMonitorStateException if another thread took the lock
		 */
		@Override
		public void close() {
			lock.release(this);
		}
	}
}
