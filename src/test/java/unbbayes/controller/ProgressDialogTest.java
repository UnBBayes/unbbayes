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

	@Test
	public void aShortJobClosesTheDialogAtOnce() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		Steps steps = new Steps(2000);	// over NEED_DIALOG_VALUE (1,000), so the dialog is shown
		ProgressDialog dialog = new ProgressDialog("test", steps);
		long start = System.nanoTime();
		boolean completed = dialog.load();
		long millis = (System.nanoTime() - start) / 1000000L;
		dialog.dispose();
		assertTrue("the job completes", completed);
		assertEquals("every step ran", 2000, steps.done);
		// the old floor was one 500 ms monitor tick; a slow machine still opens and closes a dialog well under it
		assertTrue("load() took " + millis + " ms", millis < 400);
	}

	/** Several in a row: the window-opened check also closes a dialog whose job ended before it appeared. */
	@Test
	public void manyShortJobsInARow() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		long start = System.nanoTime();
		for (int i = 0; i < 5; i++) {
			ProgressDialog dialog = new ProgressDialog("test " + i, new Steps(1001));
			assertTrue(dialog.load());
			dialog.dispose();
		}
		long millis = (System.nanoTime() - start) / 1000000L;
		assertTrue("5 loads took " + millis + " ms", millis < 2000);	// at least 2,500 ms before the fix
	}
}
