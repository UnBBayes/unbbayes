package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.CardLayout;
import java.awt.Container;
import java.awt.event.ContainerEvent;
import java.awt.event.ContainerListener;
import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Compiling from the edit pane's compile button (issue #117): the compilation runs on a
 * background thread, and every Swing change it makes (evidence tree, status bar, switch to
 * the compiled pane) must run on the event dispatch thread (EDT).
 * <p>
 * The {@link EdtCheckingRepaintManager} only sees changes that repaint. The window also
 * records off-EDT calls to its content pane, compilation pane and card layout, and a
 * listener on the content pane records components added off the EDT (issue #135):
 * {@code JunctionTreeAlgorithm.run()} looks the compilation pane up in the content pane and
 * adds it there when it is missing. It does so only when it has a mediator, that is, once
 * the algorithm was chosen in the global options dialog, so the test sets the algorithm up
 * the same way.
 * <p>
 * Not run on the EDT as a whole: the test must wait for the compilation thread, which in
 * turn waits for the EDT. Swing work in the test goes through
 * {@link EdtTestSupport#runOnEdt(EdtTestSupport.EdtTask)}.
 */
public class CompileOnEdtTest {

	/** Window that records the thread of the calls the compilation makes on it. */
	private static class RecordingWindow extends NetworkWindow {
		private static final long serialVersionUID = 1L;
		final List<String> offEdtCalls = Collections.synchronizedList(new ArrayList<String>());

		RecordingWindow(ProbabilisticNetwork net) {
			super(net);
		}

		private void record(String method) {
			if (!SwingUtilities.isEventDispatchThread()) {
				offEdtCalls.add(method + " on " + Thread.currentThread().getName());
			}
		}

		@Override
		public void changeToPNCompilationPane() {
			record("changeToPNCompilationPane");
			super.changeToPNCompilationPane();
		}

		@Override
		public void setStatus(String status) {
			record("setStatus");
			super.setStatus(status);
		}

		@Override
		public void setCursor(java.awt.Cursor cursor) {
			record("setCursor");
			super.setCursor(cursor);
		}

		@Override
		public EvidenceTree getEvidenceTree() {
			record("getEvidenceTree");
			return super.getEvidenceTree();
		}

		@Override
		public Container getContentPane() {
			record("getContentPane");
			return super.getContentPane();
		}

		@Override
		public PNCompilationPane getNetWindowCompilation() {
			record("getNetWindowCompilation");
			return super.getNetWindowCompilation();
		}

		@Override
		public CardLayout getCardLayout() {
			record("getCardLayout");
			return super.getCardLayout();
		}
	}

	/** Records the components added to a container off the EDT. */
	private static class OffEdtAddRecorder implements ContainerListener {
		final List<String> offEdtAdds = Collections.synchronizedList(new ArrayList<String>());

		public void componentAdded(ContainerEvent e) {
			if (!SwingUtilities.isEventDispatchThread()) {
				offEdtAdds.add(e.getChild().getClass().getSimpleName() + " on "
						+ Thread.currentThread().getName());
			}
		}

		public void componentRemoved(ContainerEvent e) {
		}
	}

	private RecordingWindow window;
	private EdtCheckingRepaintManager checker;

	@Before
	public void openAsia() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				window = new RecordingWindow((ProbabilisticNetwork) new NetIO().load(input));
				// as GlobalOptionsDialog does: the algorithm reaches the window through its panel
				JunctionTreeOptionPanel panel = new JunctionTreeOptionPanel();
				panel.setMediator(window.getController());
				window.getController().setInferenceAlgorithm(panel.getInferenceAlgorithm());
				assertNotNull("the algorithm has a mediator",
						window.getController().getInferenceAlgorithm().getMediator());
			}
		});
		EdtTestSupport.settle();
		window.offEdtCalls.clear();
	}

	@After
	public void close() throws Throwable {
		if (checker != null) {
			checker.uninstall();
		}
		EdtTestSupport.disposeAndSettle(window);
	}

	@Test
	public void compileButtonTouchesSwingOnlyOnTheEdt() throws Throwable {
		checker = EdtCheckingRepaintManager.install();
		compileWithButton();
		assertTrue(checker.describeViolations(), checker.getViolations().isEmpty());
		assertEquals("window methods called off the EDT", "[]", window.offEdtCalls.toString());
	}

	/**
	 * When the compilation pane is not in the content pane, the junction tree algorithm adds
	 * it back. Adding a component does not repaint, so only the container listener sees the
	 * thread (issue #135).
	 */
	@Test
	public void missingCompilationPaneIsAddedOnTheEdt() throws Throwable {
		final OffEdtAddRecorder recorder = new OffEdtAddRecorder();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				Container contentPane = window.getContentPane();
				contentPane.remove(window.getNetWindowCompilation());
				assertTrue("compilation pane removed",
						contentPane.getComponentZOrder(window.getNetWindowCompilation()) < 0);
				contentPane.addContainerListener(recorder);
			}
		});
		window.offEdtCalls.clear();

		compileWithButton();

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertFalse("compilation pane added back",
						window.getContentPane().getComponentZOrder(window.getNetWindowCompilation()) < 0);
			}
		});
		assertEquals("components added to the content pane off the EDT", "[]",
				recorder.offEdtAdds.toString());
		assertEquals("window methods called off the EDT", "[]", window.offEdtCalls.toString());
	}

	/** Clicks the compile button and waits until the compiled pane shows. */
	private void compileWithButton() throws Throwable {
		final Thread[] compilation = new Thread[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("starts in edit mode", !window.isCompiled());
				window.getNetWindowEdition().getBtnCompile().doClick();
				compilation[0] = CompilationThread.t;
			}
		});
		assertNotNull("the compile button starts a compilation thread", compilation[0]);
		compilation[0].join(60000);
		assertTrue("compilation finished", !compilation[0].isAlive());
		EdtTestSupport.settle();

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("window switched to the compiled pane", window.isCompiled());
			}
		});
	}
}
