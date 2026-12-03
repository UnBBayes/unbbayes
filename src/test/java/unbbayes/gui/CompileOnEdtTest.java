package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.CompilationThread;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Compiling from the edit pane's compile button (issue #117): the compilation runs on a
 * background thread, and every Swing change it makes (evidence tree, status bar, switch to
 * the compiled pane) must run on the event dispatch thread (EDT).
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
	}

	private RecordingWindow window;
	private EdtCheckingRepaintManager checker;

	@Before
	public void openAsia() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				window = new RecordingWindow((ProbabilisticNetwork) new NetIO().load(input));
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
		assertTrue(checker.describeViolations(), checker.getViolations().isEmpty());
		assertEquals("window methods called off the EDT", "[]", window.offEdtCalls.toString());
	}
}
