package unbbayes.gui;

import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;

import javax.swing.JDialog;
import javax.swing.JTextArea;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.PrintPreviewer;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * The print preview of the log (issue #117) used to build its dialog on a new thread; it
 * must build and show it on the event dispatch thread (EDT).
 */
public class PrintPreviewOnEdtTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private NetworkWindow window;
	private EdtCheckingRepaintManager checker;

	@Before
	public void openNetwork() throws Throwable {
		// a real window needs a screen; headless runs skip this test (#403)
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				window = new NetworkWindow((ProbabilisticNetwork) new NetIO().load(input));
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void close() throws Throwable {
		if (checker != null) {
			checker.uninstall();
		}
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				for (Window each : Window.getWindows()) {
					if (each instanceof JDialog && isPreview((JDialog) each)) {
						each.dispose();
					}
				}
			}
		});
		EdtTestSupport.disposeAndSettle(window);
	}

	private static boolean isPreview(JDialog dialog) {
		return dialog.getContentPane().getComponentCount() > 0
				&& dialog.getContentPane().getComponent(0) instanceof PrintPreviewer;
	}

	@Test
	public void previewPrintLogBuildsTheDialogOnTheEdt() throws Throwable {
		checker = EdtCheckingRepaintManager.install();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				window.getNetworkController().previewPrintLog(new JTextArea("log line"), null);
			}
		});
		// the preview is built later; wait until it is showing (at most 10 s)
		final boolean[] shown = new boolean[1];
		for (int i = 0; i < 100 && !shown[0]; i++) {
			EdtTestSupport.settle();
			EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
				public void run() {
					for (Window each : Window.getWindows()) {
						if (each instanceof JDialog && each.isShowing() && isPreview((JDialog) each)) {
							shown[0] = true;
						}
					}
				}
			});
			if (!shown[0]) {
				Thread.sleep(100);
			}
		}
		assertTrue("the preview dialog is showing", shown[0]);
		assertTrue(checker.describeViolations(), checker.getViolations().isEmpty());
	}
}
