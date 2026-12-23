package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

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

	/**
	 * A dialog whose {@code show()} pauses between becoming visible and starting its modal loop. The JDK's
	 * {@code ModalEventFilter.createFilterForDialog} asks for the modality type exactly there, so the job's end falls in
	 * that gap every time instead of once in thousands of loads.
	 */
	private static final class PausingDialog extends ProgressDialog {
		private static final long serialVersionUID = 1L;
		private final AtomicBoolean paused = new AtomicBoolean();

		PausingDialog(IProgress job) {
			super("test", job);
		}

		@Override
		public ModalityType getModalityType() {
			// null while the superclass constructor runs
			if (paused != null && !paused.get() && isVisible()) {
				for (StackTraceElement frame : new Throwable().getStackTrace()) {
					if ("createFilterForDialog".equals(frame.getMethodName()) && paused.compareAndSet(false, true)) {
						try {
							Thread.sleep(300);
						} catch (InterruptedException e) {
							Thread.currentThread().interrupt();
						}
						break;
					}
				}
			}
			return super.getModalityType();
		}
	}

	/**
	 * {@code load()} on a thread of its own, as the data-mining plug-in's evaluation calls it, returns when the job ends
	 * while the dialog is still opening (#2899). The hide found no modal loop to end, and {@code load()} never returned.
	 */
	@Test
	public void aJobThatEndsWhileTheDialogOpensDoesNotHangTheCaller() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final PausingDialog dialog = new PausingDialog(new Steps(1001));
		final AtomicReference<Boolean> completed = new AtomicReference<Boolean>();
		Thread caller = new Thread(new Runnable() {
			public void run() {
				completed.set(dialog.load());
			}
		}, "evaluation");
		caller.setDaemon(true);
		caller.start();
		caller.join(10000);
		boolean hung = caller.isAlive();
		// also ends the modal loop of a hung load, so a failure here does not block the tests after it
		dialog.dispose();
		assertTrue("the test did not pause the dialog while it opened", dialog.paused.get());
		assertTrue("load() did not return within 10 s", !hung);
		assertEquals("the job completes", Boolean.TRUE, completed.get());
	}

	/** An interrupted caller stops waiting: the job is cancelled, the dialog closes and the interrupt flag stays set (#2899). */
	@Test
	public void anInterruptedCallerCancelsTheJob() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		// far more steps than run before the interrupt
		final ProgressDialog dialog = new ProgressDialog("test", new Steps(Integer.MAX_VALUE));
		final AtomicReference<Boolean> completed = new AtomicReference<Boolean>();
		final AtomicBoolean flag = new AtomicBoolean();
		Thread caller = new Thread(new Runnable() {
			public void run() {
				completed.set(dialog.load());
				flag.set(Thread.currentThread().isInterrupted());
			}
		}, "evaluation");
		caller.setDaemon(true);
		caller.start();
		for (int i = 0; i < 100 && !dialog.isShowing(); i++) {
			Thread.sleep(50);
		}
		assertTrue("the dialog shows", dialog.isShowing());
		caller.interrupt();
		caller.join(10000);
		for (int i = 0; i < 100 && dialog.isShowing(); i++) {
			Thread.sleep(50);
		}
		boolean open = dialog.isShowing();
		dialog.dispose();
		assertEquals("the job is reported as cancelled", Boolean.FALSE, completed.get());
		assertTrue("the interrupt flag stays set", flag.get());
		assertTrue("the dialog closes", !open);
	}
}
