package unbbayes.io.mebn.protege;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

import org.junit.Test;

/**
 * Tests {@link Protege41CompatiblePROWL2RLIO#waitUntil(BooleanSupplier, long, long)}, which replaced the PR-OWL 2 RL
 * reader's plain 8 s sleep while waiting for the reasoner (#2694): it must end as soon as the condition holds, and
 * still wait the whole time when it never does.
 */
public class WaitUntilTest {

	/** A condition that already holds is not waited for at all. */
	@Test
	public void aConditionThatHoldsAtOnceIsNotWaitedFor() {
		long start = System.nanoTime();
		assertTrue(Protege41CompatiblePROWL2RLIO.waitUntil(new BooleanSupplier() {
			public boolean getAsBoolean() {
				return true;
			}
		}, 8000, 25));
		assertTrue("took " + elapsedMillis(start) + " ms", elapsedMillis(start) < 1000);
	}

	/** The wait ends soon after the condition starts to hold, not at the end of the step. */
	@Test
	public void theWaitEndsWhenTheConditionStartsToHold() {
		final long holdsFrom = System.nanoTime() + 100 * 1000000L;
		long start = System.nanoTime();
		assertTrue(Protege41CompatiblePROWL2RLIO.waitUntil(new BooleanSupplier() {
			public boolean getAsBoolean() {
				return System.nanoTime() >= holdsFrom;
			}
		}, 8000, 25));
		long took = elapsedMillis(start);
		assertTrue("took " + took + " ms", took >= 100 && took < 4000);
	}

	/** A condition that never holds is read again and again for the whole time, then reported as not holding. */
	@Test
	public void aConditionThatNeverHoldsWaitsTheWholeTime() {
		final AtomicInteger reads = new AtomicInteger();
		long start = System.nanoTime();
		assertFalse(Protege41CompatiblePROWL2RLIO.waitUntil(new BooleanSupplier() {
			public boolean getAsBoolean() {
				reads.incrementAndGet();
				return false;
			}
		}, 300, 25));
		long took = elapsedMillis(start);
		assertTrue("took " + took + " ms", took >= 300);
		assertTrue("read " + reads.get() + " times", reads.get() >= 3);
	}

	/** An interrupt ends the wait without leaving the thread interrupted, as the plain sleep's catch did. */
	@Test
	public void anInterruptEndsTheWaitAndIsNotKept() {
		Thread.currentThread().interrupt();
		long start = System.nanoTime();
		assertFalse(Protege41CompatiblePROWL2RLIO.waitUntil(new BooleanSupplier() {
			public boolean getAsBoolean() {
				return false;
			}
		}, 8000, 25));
		assertTrue("took " + elapsedMillis(start) + " ms", elapsedMillis(start) < 1000);
		assertFalse(Thread.interrupted());
	}

	private static long elapsedMillis(long startNanos) {
		return (System.nanoTime() - startNanos) / 1000000L;
	}
}
