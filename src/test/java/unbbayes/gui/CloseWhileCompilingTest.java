package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.WindowEvent;
import java.beans.PropertyVetoException;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.controller.MainController;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Closing the network window, or the main window, while the network compiles (issue #125).
 * The compilation cannot be stopped half way, and used to go on and then update a disposed
 * window. Closing is now refused with a message until the compilation ends; afterwards the
 * window closes as usual and nothing throws.
 * <p>
 * The compilation is held in the middle of its inference algorithm with a latch, as in
 * {@link CompileOnceTest}.
 */
public class CloseWhileCompilingTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	/** Junction tree that waits for the test before it runs. */
	private static class HeldAlgorithm extends JunctionTreeAlgorithm {
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);

		@Override
		public void run() throws IllegalStateException {
			started.countDown();
			try {
				release.await();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(e);
			}
			super.run();
		}
	}

	private UnBBayesFrame frame;
	private NetworkWindow window;
	private HeldAlgorithm algorithm;
	private Thread compilation;
	/** Titles of the dialogs shown, closed by {@link #closeDialogs()}. */
	private final List<String> dialogs = Collections.synchronizedList(new ArrayList<String>());
	/** Exceptions no one caught, on any thread. */
	private final List<Throwable> uncaught = Collections.synchronizedList(new ArrayList<Throwable>());
	private Thread.UncaughtExceptionHandler previousHandler;

	@Before
	public void openAsia() throws Throwable {
		previousHandler = Thread.getDefaultUncaughtExceptionHandler();
		// a real window needs a screen; headless runs skip this test (#403)
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		Thread.setDefaultUncaughtExceptionHandler(new Thread.UncaughtExceptionHandler() {
			public void uncaughtException(Thread t, Throwable e) {
				uncaught.add(e);
			}
		});
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				frame = new MainController().getScreen();
				// should the test fail, closing the main window must not end the test's JVM
				frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(input));
				algorithm = new HeldAlgorithm();
				window.getNetworkController().getSENController().setInferenceAlgorithm(algorithm);
				frame.addWindow(window);
				window.setVisible(true);
				window.setSelected(true);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		if (algorithm != null) {
			algorithm.release.countDown();
		}
		if (compilation != null) {
			long deadline = System.currentTimeMillis() + 60000;
			while (compilation.isAlive() && System.currentTimeMillis() < deadline) {
				closeDialogs();
				compilation.join(100);
			}
		}
		closeDialogs();
		EdtTestSupport.disposeAndSettle(window);
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				if (frame != null) {
					frame.dispose();
				}
			}
		});
		EdtTestSupport.settle();
		Thread.setDefaultUncaughtExceptionHandler(previousHandler);
	}

	@Test
	public void closingTheNetworkWindowIsRefusedWhileCompiling() throws Throwable {
		startCompilation();

		later(new Runnable() {
			public void run() {
				window.doDefaultCloseAction(); // the close button of the window
			}
		});
		assertEquals("one message tells why the window does not close", 1, waitForDialogs(1));
		assertWindowOpen();

		finishCompilationAndCheckTheWindowCloses();
	}

	@Test
	public void closingTheNetworkWindowFromCodeIsVetoedWhileCompiling() throws Throwable {
		startCompilation();

		final List<String> vetoed = Collections.synchronizedList(new ArrayList<String>());
		later(new Runnable() {
			public void run() {
				try {
					window.setClosed(true);
				} catch (PropertyVetoException e) {
					vetoed.add("vetoed");
				}
			}
		});
		assertEquals("one message tells why the window does not close", 1, waitForDialogs(1));
		EdtTestSupport.settle();
		assertEquals("setClosed(true) vetoed", "[vetoed]", vetoed.toString());
		assertWindowOpen();

		finishCompilationAndCheckTheWindowCloses();
	}

	@Test
	public void closingTheMainWindowIsRefusedWhileCompiling() throws Throwable {
		startCompilation();

		later(new Runnable() {
			public void run() {
				frame.dispatchEvent(new WindowEvent(frame, WindowEvent.WINDOW_CLOSING));
			}
		});
		assertEquals("one message tells why the main window does not close", 1, waitForDialogs(1));
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("main window still open", frame.isDisplayable());
				assertEquals("main window closes as before once the compilation ends",
						JFrame.DISPOSE_ON_CLOSE, frame.getDefaultCloseOperation());
			}
		});
		assertWindowOpen();

		algorithm.release.countDown();
		compilation.join(60000);
		assertTrue("compilation finished", !compilation.isAlive());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("network compiled", window.isCompiled());
			}
		});
		assertEquals("uncaught exceptions", "[]", uncaught.toString());
	}

	private void startCompilation() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				window.getNetWindowEdition().getBtnCompile().doClick();
				compilation = CompilationThread.t;
			}
		});
		assertNotNull("the compile button starts a compilation thread", compilation);
		assertTrue("inference started", algorithm.started.await(60, TimeUnit.SECONDS));
		EdtTestSupport.settle();
	}

	private void assertWindowOpen() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("network window not closed", !window.isClosed());
				assertTrue("network window not disposed", window.isDisplayable());
				assertTrue("still compiling", window.isCompiling());
			}
		});
	}

	/** Lets the compilation end, then closes the window, which works now. */
	private void finishCompilationAndCheckTheWindowCloses() throws Throwable {
		algorithm.release.countDown();
		compilation.join(60000);
		assertTrue("compilation finished", !compilation.isAlive());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("network compiled", window.isCompiled());
			}
		});

		later(new Runnable() {
			public void run() {
				window.doDefaultCloseAction();
			}
		});
		EdtTestSupport.settle();
		closeDialogs();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("network window closed after the compilation", window.isClosed());
			}
		});
		assertEquals("only the message while compiling", 1, dialogs.size());
		assertEquals("uncaught exceptions", "[]", uncaught.toString());
	}

	/** Runs {@code task} on the EDT later, so a modal dialog it shows does not block the test. */
	private static void later(Runnable task) {
		SwingUtilities.invokeLater(task);
	}

	/**
	 * Waits up to 5 s until {@code count} dialogs were shown, closing them.
	 * @return how many were shown
	 */
	private int waitForDialogs(int count) throws Throwable {
		long deadline = System.currentTimeMillis() + 5000;
		while (dialogs.size() < count && System.currentTimeMillis() < deadline) {
			closeDialogs();
			Thread.sleep(50);
		}
		EdtTestSupport.settle();
		closeDialogs();
		return dialogs.size();
	}

	private void closeDialogs() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				for (Window shown : Window.getWindows()) {
					if (shown instanceof JDialog && shown.isShowing()) {
						dialogs.add(((JDialog) shown).getTitle());
						shown.dispose();
					}
				}
			}
		});
	}
}
