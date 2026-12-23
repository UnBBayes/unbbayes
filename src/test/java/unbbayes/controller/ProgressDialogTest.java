package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;

import org.junit.Assume;
import org.junit.Test;

/**
 * {@link ProgressDialog#load()} returns as soon as its activity ends (#2694). Before, the dialog closed only at the next
 * tick of its 500 ms monitor, so every save of more than {@code NEED_DIALOG_VALUE} rows took at least half a second: 13
 * saves were half of DiscretizationTest's time on CI. Needs a display (xvfb on CI); skipped when headless.
 */
public class ProgressDialogTest {

	/** A job of {@code count} steps that does nothing in each. */
	private static final class Steps implements IProgress {
		private final int count;
		private int done;

		Steps(int count) {
			this.count = count;
		}

		public boolean next() {
			return ++done < count;
		}

		public void cancel() {
		}

		public int maxCount() {
			return count;
		}
	}

	/** One load: the dialog is shown, since the job is over {@code NEED_DIALOG_VALUE} (1,000) steps. */
	private static void load(int steps) {
		Steps job = new Steps(steps);
		ProgressDialog dialog = new ProgressDialog("test", job);
		try {
			assertTrue("the job completes", dialog.load());
			assertEquals("every step ran", steps, job.done);
		} finally {
			dialog.dispose();
		}
	}

	/**
	 * Ten loads in a row take well under ten monitor ticks. Before the fix each load waited for at least one 500 ms tick,
	 * so ten took 5 s or more; 4 s leaves 400 ms a dialog for a slow runner. The first dialog of a JVM also pays for the
	 * toolkit's start-up (almost 0.9 s under xvfb on Java 25), so one untimed load comes first. Alternating job sizes
	 * cover a job that ends before its dialog appears (the window-opened check) and one that ends after.
	 */
	@Test
	public void shortJobsCloseTheirDialogsAtOnce() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		load(1001);	// warm-up, not timed
		long start = System.nanoTime();
		for (int i = 0; i < 10; i++) {
			load(i % 2 == 0 ? 1001 : 200000);
		}
		long millis = (System.nanoTime() - start) / 1000000L;
		assertTrue("10 loads took " + millis + " ms", millis < 4000);
	}
}
