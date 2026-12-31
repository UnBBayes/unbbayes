package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Point;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import javax.swing.AbstractButton;
import javax.swing.JDesktopPane;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.controller.SENController;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * A compilation started with the compile button cannot be started again, and the network
 * cannot be edited, until it ends (issue #121). The compile button and the editing actions
 * are disabled while it runs, and enabled again when it succeeds or fails.
 * <p>
 * The compilation is held in the middle of its inference algorithm with a latch, so the
 * test can look at the window while it runs.
 */
public class CompileOnceTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	/** Junction tree that waits for the test before it runs, and may fail instead. */
	private static class HeldAlgorithm extends JunctionTreeAlgorithm {
		final CountDownLatch started = new CountDownLatch(1);
		final CountDownLatch release = new CountDownLatch(1);
		volatile boolean fail;

		@Override
		public void run() throws IllegalStateException {
			started.countDown();
			try {
				release.await();
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				throw new IllegalStateException(e);
			}
			if (fail) {
				throw new IllegalStateException("compilation failed on purpose");
			}
			super.run();
		}
	}

	private JFrame frame;
	private NetworkWindow window;
	private HeldAlgorithm algorithm;
	/** Every compilation thread the test started, to wait for them in {@link #close()}. */
	private final List<Thread> compilations = Collections.synchronizedList(new ArrayList<Thread>());

	@Before
	public void openAsia() throws Throwable {
		// a real window needs a screen; headless runs skip this test (#403)
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(input));
				algorithm = new HeldAlgorithm();
				window.getNetworkController().getSENController().setInferenceAlgorithm(algorithm);
				JDesktopPane desktop = new JDesktopPane();
				desktop.setPreferredSize(new Dimension(1000, 700));
				frame = new JFrame("CompileOnceTest");
				frame.setContentPane(desktop);
				frame.pack();
				desktop.add(window);
				window.setBounds(0, 0, 1000, 700);
				frame.setVisible(true);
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
		for (Thread compilation : new ArrayList<Thread>(compilations)) {
			long deadline = System.currentTimeMillis() + 60000;
			while (compilation.isAlive() && System.currentTimeMillis() < deadline) {
				closeDialogs(); // a failed compilation waits for its error dialog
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
	}

	@Test
	public void editingIsDisabledWhileCompilingAndEnabledAfterSuccess() throws Throwable {
		final List<Component> enabledBefore = enabledEditingControls();
		assertTrue("found the editing controls", enabledBefore.size() > 10);
		Thread compilation = startCompilationAndCheckItBlocksEditing();

		algorithm.release.countDown();
		compilation.join(60000);
		assertTrue("compilation finished", !compilation.isAlive());
		EdtTestSupport.settle();

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("window switched to the compiled pane", window.isCompiled());
				window.changeToPNEditionPane();
			}
		});
		EdtTestSupport.settle();
		assertEditingEnabledAgain(enabledBefore);
	}

	@Test
	public void editingIsEnabledAgainAfterFailure() throws Throwable {
		// report the error without the modal dialog, which would block the test
		final List<String> reported = Collections.synchronizedList(new ArrayList<String>());
		window.getNetworkController().getSENController().setErrorReporter(
				new SENController.ErrorReporter() {
					public void showError(String title, String message) {
						reported.add(message + (SwingUtilities.isEventDispatchThread() ? "" : " (off the EDT)"));
					}
				});
		final List<Component> enabledBefore = enabledEditingControls();
		assertTrue("found the editing controls", enabledBefore.size() > 10);
		Thread compilation = startCompilationAndCheckItBlocksEditing();

		algorithm.fail = true;
		algorithm.release.countDown();
		compilation.join(60000);
		assertTrue("compilation finished", !compilation.isAlive());
		EdtTestSupport.settle();

		assertEquals("error reported once, on the EDT", "[compilation failed on purpose]",
				reported.toString());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("window stays in edit mode", !window.isCompiled());
			}
		});
		assertEditingEnabledAgain(enabledBefore);
	}

	/**
	 * Clicks compile, waits until the inference algorithm runs and checks that, meanwhile,
	 * the compile button and the editing controls are disabled, a second click starts no
	 * second compilation and the canvas does not get the mouse.
	 */
	private Thread startCompilationAndCheckItBlocksEditing() throws Throwable {
		final Thread[] started = new Thread[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("compile button enabled before compiling",
						window.getNetWindowEdition().getBtnCompile().isEnabled());
				window.getNetWindowEdition().getBtnCompile().doClick();
				started[0] = CompilationThread.t;
			}
		});
		assertNotNull("the compile button starts a compilation thread", started[0]);
		compilations.add(started[0]);
		assertTrue("inference started", algorithm.started.await(60, TimeUnit.SECONDS));
		EdtTestSupport.settle();

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				assertEquals("editing controls enabled while compiling", "[]",
						describe(enabledEditingControls()));

				window.getNetWindowEdition().getBtnCompile().doClick();
				if (CompilationThread.t != started[0]) {
					compilations.add(CompilationThread.t);
				}
				assertSame("a second click starts no second compilation", started[0],
						CompilationThread.t);

				GraphPane canvas = window.getGraphPane();
				Point middle = SwingUtilities.convertPoint(canvas,
						canvas.getVisibleRect().x + canvas.getVisibleRect().width / 2,
						canvas.getVisibleRect().y + canvas.getVisibleRect().height / 2,
						window.getLayeredPane());
				Component underMouse = SwingUtilities.getDeepestComponentAt(
						window.getLayeredPane(), middle.x, middle.y);
				assertTrue("the canvas gets the mouse while compiling: " + underMouse,
						underMouse != null && !SwingUtilities.isDescendingFrom(underMouse, canvas));
			}
		});
		return started[0];
	}

	private void assertEditingEnabledAgain(final List<Component> enabledBefore) throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				List<Component> disabled = new ArrayList<Component>();
				for (Component control : enabledBefore) {
					if (!control.isEnabled()) {
						disabled.add(control);
					}
				}
				assertEquals("editing controls still disabled", "[]", describe(disabled));
				assertTrue("compile button enabled again",
						window.getNetWindowEdition().getBtnCompile().isEnabled());

				GraphPane canvas = window.getGraphPane();
				Point middle = SwingUtilities.convertPoint(canvas,
						canvas.getVisibleRect().x + canvas.getVisibleRect().width / 2,
						canvas.getVisibleRect().y + canvas.getVisibleRect().height / 2,
						window.getLayeredPane());
				Component underMouse = SwingUtilities.getDeepestComponentAt(
						window.getLayeredPane(), middle.x, middle.y);
				assertTrue("the canvas gets the mouse again: " + underMouse,
						SwingUtilities.isDescendingFrom(underMouse, canvas));
			}
		});
	}

	/**
	 * The enabled buttons and text fields of the edit pane's tool bars (compile, evaluate,
	 * node and edge tools, name, description, states...).
	 */
	private List<Component> enabledEditingControls() throws Throwable {
		final List<Component> controls = new ArrayList<Component>();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				Container toolBars = window.getNetWindowEdition().getBtnCompile().getParent().getParent();
				collectEnabledControls(toolBars, controls);
			}
		});
		return controls;
	}

	private static void collectEnabledControls(Container root, List<Component> controls) {
		for (Component child : root.getComponents()) {
			if ((child instanceof AbstractButton || child instanceof JTextComponent)
					&& child.isEnabled() && child.isVisible()) {
				controls.add(child);
			}
			if (child instanceof Container) {
				collectEnabledControls((Container) child, controls);
			}
		}
	}

	private static String describe(List<Component> controls) {
		List<String> names = new ArrayList<String>();
		for (Component control : controls) {
			String tip = control instanceof AbstractButton ? ((AbstractButton) control).getToolTipText() : null;
			names.add(control.getClass().getSimpleName() + (tip == null ? "" : "(" + tip + ")"));
		}
		return names.toString();
	}

	private static void closeDialogs() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						window.dispose();
					}
				}
			}
		});
	}
}
