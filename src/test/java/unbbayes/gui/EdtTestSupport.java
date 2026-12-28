package unbbayes.gui;

import java.awt.EventQueue;
import java.awt.GraphicsEnvironment;
import java.awt.SecondaryLoop;
import java.awt.Toolkit;
import java.lang.reflect.InvocationTargetException;

import javax.swing.JInternalFrame;

import org.junit.runners.BlockJUnit4ClassRunner;
import org.junit.runners.model.FrameworkMethod;
import org.junit.runners.model.InitializationError;
import org.junit.runners.model.Statement;

/**
 * Helpers for tests that drive real Swing components: run code on the event dispatch
 * thread (EDT) and wait until the EDT has nothing left to do.
 * <p>
 * Why (issue #64): Swing posts work to the EDT on its own, e.g. the canvas's scroll bars
 * call {@link GraphPane#update()} whenever the scroll pane lays itself out, and every
 * {@code setLocation} on a shape queues a {@code componentMoved} event. A test that calls
 * Swing from the JUnit thread races with that work: the EDT can redraw every shape while
 * the test holds one of them, or apply an old shape's position to its node in the middle
 * of an undo. Running the test on the EDT, and settling the EDT at the points where the
 * test needs queued events to have run, makes the order of events fixed.
 * <p>
 * Usage: annotate the test class with {@code @RunWith(EdtTestSupport.OnEdt.class)}, build
 * windows in {@code @Before} with {@link #runOnEdt(EdtTask)} followed by {@link #settle()},
 * dispose them in {@code @After} with {@link #disposeAndSettle(JInternalFrame)}, and call
 * {@link #settle()} wherever the test relies on queued events.
 */
public final class EdtTestSupport {

	/**
	 * Upper bound on drain rounds in {@link #settle()}. A javax.swing.Timer (caret blink,
	 * tooltips) can keep the queue from ever being empty; this stops the drain after a
	 * fixed amount of work instead of looping forever. It is not a retry: the work queued
	 * when {@code settle} was called has run after the first round.
	 */
	private static final int MAX_DRAIN_ROUNDS = 50;

	/** Time for the display's answers to reach the event queue, see {@link #waitForDisplay()}. */
	private static final int DISPLAY_EVENTS_MS = 20;

	private EdtTestSupport() {
	}

	/** Code to run on the EDT; may throw, unlike {@link Runnable}. */
	public interface EdtTask {
		void run() throws Throwable;
	}

	/**
	 * Runs {@code task} on the EDT and waits for it. Runs it directly if already on the
	 * EDT. Whatever the task throws (an {@link AssertionError} included) is rethrown
	 * unchanged, so JUnit reports the real failure.
	 */
	public static void runOnEdt(final EdtTask task) throws Throwable {
		if (EventQueue.isDispatchThread()) {
			task.run();
			return;
		}
		final Throwable[] thrown = new Throwable[1];
		try {
			EventQueue.invokeAndWait(new Runnable() {
				public void run() {
					try {
						task.run();
					} catch (Throwable t) {
						thrown[0] = t;
					}
				}
			});
		} catch (InvocationTargetException e) {
			throw e.getCause(); // not reached: the task's throwables are caught above
		}
		if (thrown[0] != null) {
			throw thrown[0];
		}
	}

	/**
	 * Waits until the EDT has processed everything queued so far, and whatever that work
	 * queued in turn (e.g. a shape's {@code componentMoved}, the scroll pane's layout and
	 * the {@code update()} its scroll bars trigger).
	 * <ul>
	 * <li>Off the EDT (e.g. in {@code @Before}): first lets the windowing system answer
	 * ({@link #waitForDisplay()}), then empties the queue with round trips through the
	 * EDT.</li>
	 * <li>On the EDT (e.g. in a test run by {@link OnEdt}): dispatches the queued events
	 * in a {@link SecondaryLoop}, as a modal dialog does, then returns to the caller.</li>
	 * </ul>
	 */
	public static void settle() {
		if (EventQueue.isDispatchThread()) {
			drainOnEdt();
			return;
		}
		waitForDisplay();
		for (int round = 0; round < MAX_DRAIN_ROUNDS; round++) {
			try {
				EventQueue.invokeAndWait(new Runnable() {
					public void run() {
					}
				});
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(e);
			} catch (InvocationTargetException e) {
				throw new IllegalStateException(e.getCause());
			}
			if (queue().peekEvent() == null) {
				return;
			}
		}
	}

	/**
	 * Waits until the windowing system has done what it was asked so far, and gives Java
	 * {@value #DISPLAY_EVENTS_MS} ms to pass its answers (a new window's size, the focus) on
	 * to the event queue. Does nothing without a display.
	 * <p>
	 * Not {@link java.awt.Robot#waitForIdle()}: on Linux it asks the display for a reply
	 * and often doesn't get it, and then it goes on only after 10 seconds. That made tests
	 * with windows stand still for minutes in all (issue #4028).
	 */
	private static void waitForDisplay() {
		if (GraphicsEnvironment.isHeadless()) {
			return;
		}
		Toolkit.getDefaultToolkit().sync();
		try {
			Thread.sleep(DISPLAY_EVENTS_MS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IllegalStateException(e);
		}
	}

	/**
	 * Disposes {@code frame} on the EDT (if not null) and settles, so a test's window and
	 * the events it still has queued do not run during the next test. For {@code @After}.
	 */
	public static void disposeAndSettle(final JInternalFrame frame) throws Throwable {
		runOnEdt(new EdtTask() {
			public void run() {
				if (frame != null) {
					frame.dispose();
				}
			}
		});
		settle();
	}

	/** Dispatches what is queued on the EDT, from the EDT, until the queue is empty. */
	private static void drainOnEdt() {
		for (int round = 0; round < MAX_DRAIN_ROUNDS; round++) {
			final SecondaryLoop loop = queue().createSecondaryLoop();
			// queued behind everything already there, so the loop ends after those events
			EventQueue.invokeLater(new Runnable() {
				public void run() {
					loop.exit();
				}
			});
			loop.enter();
			if (queue().peekEvent() == null) {
				return;
			}
		}
	}

	/** MEASURING BRANCH ONLY (issue #4028): times the wait, and prints every thread when it takes more than a second. */
	private static void measuredWaitForIdle() {
		final Thread waiting = Thread.currentThread();
		final boolean[] done = new boolean[1];
		Thread watch = new Thread("watch-4028") {
			public void run() {
				synchronized (done) {
					try {
						done.wait(1500);
					} catch (InterruptedException e) {
						return;
					}
					if (done[0]) {
						return;
					}
				}
				StringBuilder b = new StringBuilder("M4028 DUMP while " + waiting.getName() + " waits\n");
				for (java.util.Map.Entry<Thread, StackTraceElement[]> t : Thread.getAllStackTraces().entrySet()) {
					String n = t.getKey().getName();
					if (t.getKey() == waiting || n.startsWith("AWT") || n.contains("Toolkit")) {
						b.append("M4028   ").append(n).append(' ').append(t.getKey().getState()).append('\n');
						for (StackTraceElement e : t.getValue()) {
							b.append("M4028      ").append(e).append('\n');
						}
					}
				}
				System.out.println(b);
			}
		};
		watch.setDaemon(true);
		watch.start();
		long start = System.nanoTime();
		Toolkit.getDefaultToolkit().sync();
		try {
			Thread.sleep(20);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
		long ms = (System.nanoTime() - start) / 1000000;
		synchronized (done) {
			done[0] = true;
			done.notifyAll();
		}
		StackTraceElement caller = null;
		for (StackTraceElement e : new Throwable().getStackTrace()) {
			if (!e.getClassName().startsWith(EdtTestSupport.class.getName())) {
				caller = e;
				break;
			}
		}
		System.out.println("M4028 idle " + ms + " ms " + caller);
	}

	private static EventQueue queue() {
		return Toolkit.getDefaultToolkit().getSystemEventQueue();
	}

	/**
	 * JUnit 4 runner that runs each test method on the EDT, as Swing requires. Only the
	 * method itself: {@code @Before} and {@code @After} stay on the JUnit thread, so they
	 * can call {@link #settle()} off the EDT (which also waits for the windowing system).
	 * Inside the test, {@link #settle()} lets queued events run at that point; nothing else
	 * runs on the EDT between two statements of the test.
	 */
	public static class OnEdt extends BlockJUnit4ClassRunner {

		public OnEdt(Class<?> testClass) throws InitializationError {
			super(testClass);
		}

		@Override
		protected Statement methodInvoker(FrameworkMethod method, Object test) {
			final Statement body = super.methodInvoker(method, test);
			return new Statement() {
				@Override
				public void evaluate() throws Throwable {
					runOnEdt(new EdtTask() {
						public void run() throws Throwable {
							body.evaluate();
						}
					});
				}
			};
		}
	}
}
