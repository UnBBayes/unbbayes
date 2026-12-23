package unbbayes.learning;

/**
 * How long a structure learner may run (issue #1090): a deadline, plus the {@link CancelFlag} that
 * stops it at once.
 * <p>
 * The two end a run differently:
 * <ul>
 * <li><b>The deadline passes:</b> the learner stops at its next check and returns the best network it
 * has so far, marked as stopped early. That network is always valid: acyclic, with the required arcs
 * kept and no forbidden one. A deadline that has already passed (a zero budget) gives the start
 * structure.</li>
 * <li><b>The flag is cancelled, or the running thread is interrupted:</b> the learner gives no network
 * and throws {@link LearningCancelledException}, as #1687 does.</li>
 * </ul>
 * Learners check the budget once per unit of work (one candidate move, one scored operator, one test,
 * one resample), so a run usually overshoots its deadline by about one such unit. Work between the
 * checks is not bounded by it: GES's operator enumeration and the closing steps (applying the
 * constraints' orientations, the final score) still run, and the bootstrap's first resample always
 * runs in full.
 * <pre>
 * LearningBudget budget = LearningBudget.ofSeconds(30).withCancelFlag(flag);
 * SearchResult result = new HillClimbingSearch(score).setBudget(budget).search();
 * if (result.isStoppedEarly()) { ... }
 * </pre>
 * The deadline is fixed when the budget is made, so one budget shared by several steps (a bootstrap's
 * resamples, say) bounds them all together. Immutable and safe to share across threads.
 */
public final class LearningBudget {

	private static final LearningBudget UNLIMITED = new LearningBudget(Long.MAX_VALUE, false, null);

	/** The deadline in {@link System#nanoTime()} units; unused when {@link #timed} is false. */
	private final long deadlineNanos;

	/** Whether there is a deadline at all. */
	private final boolean timed;

	/** The switch that cancels the run; null for none. */
	private final CancelFlag cancelFlag;

	private LearningBudget(long deadlineNanos, boolean timed, CancelFlag cancelFlag) {
		this.deadlineNanos = deadlineNanos;
		this.timed = timed;
		this.cancelFlag = cancelFlag;
	}

	/** @return a budget with no deadline and no flag; an interrupt still cancels the run. */
	public static LearningBudget unlimited() {
		return UNLIMITED;
	}

	/**
	 * @param seconds how long the run may take from now; 0 means stop at the first check.
	 * @return a budget whose deadline is that far from now.
	 * @throws IllegalArgumentException if {@code seconds} is negative, NaN or infinite.
	 */
	public static LearningBudget ofSeconds(double seconds) {
		if (Double.isNaN(seconds) || Double.isInfinite(seconds) || seconds < 0) {
			throw new IllegalArgumentException("a time budget needs a finite number of seconds, at least 0: " + seconds);
		}
		return ofNanos((long) Math.min(seconds * 1e9, Long.MAX_VALUE / 2));
	}

	/**
	 * @param millis how long the run may take from now; 0 means stop at the first check.
	 * @return a budget whose deadline is that far from now.
	 * @throws IllegalArgumentException if {@code millis} is negative.
	 */
	public static LearningBudget ofMillis(long millis) {
		if (millis < 0) {
			throw new IllegalArgumentException("a time budget needs at least 0 ms: " + millis);
		}
		return ofNanos(Math.min(millis, Long.MAX_VALUE / 2_000_000L) * 1_000_000L);
	}

	private static LearningBudget ofNanos(long nanos) {
		return new LearningBudget(System.nanoTime() + nanos, true, null);
	}

	/**
	 * @param flag the switch that cancels the run; null for none.
	 * @return a budget with this deadline and that flag.
	 */
	public LearningBudget withCancelFlag(CancelFlag flag) {
		return new LearningBudget(deadlineNanos, timed, flag);
	}

	/** @return the flag that cancels the run, or null. */
	public CancelFlag getCancelFlag() {
		return cancelFlag;
	}

	/** @return whether this budget has a deadline. */
	public boolean hasDeadline() {
		return timed;
	}

	/** @return whether the deadline has passed; false when there is none. */
	public boolean isExpired() {
		// compare by difference, as System.nanoTime's contract asks
		return timed && System.nanoTime() - deadlineNanos >= 0;
	}

	/**
	 * @return the milliseconds left before the deadline, 0 once it has passed, or
	 *         {@link Long#MAX_VALUE} when there is none.
	 */
	public long remainingMillis() {
		if (!timed) {
			return Long.MAX_VALUE;
		}
		long left = deadlineNanos - System.nanoTime();
		return left <= 0 ? 0 : left / 1_000_000L;
	}

	/**
	 * Throws if the run was cancelled: the flag was set or the running thread was interrupted (its
	 * interrupt status is left as it is).
	 *
	 * @throws LearningCancelledException if the run was cancelled.
	 */
	public void checkCancelled() {
		if ((cancelFlag != null && cancelFlag.isCancelled()) || Thread.currentThread().isInterrupted()) {
			throw new LearningCancelledException();
		}
	}

	/**
	 * The check a learner makes once per unit of work.
	 *
	 * @return true if the deadline has passed and the learner should stop with what it has.
	 * @throws LearningCancelledException if the run was cancelled, which takes precedence.
	 */
	public boolean shouldStop() {
		checkCancelled();
		return isExpired();
	}

	@Override
	public String toString() {
		return timed ? "LearningBudget[" + remainingMillis() + " ms left]" : "LearningBudget[unlimited]";
	}
}
