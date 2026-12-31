package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.EdtTestSupport;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The Cancel button of the evaluation pane (issue #121): it stops the running evaluation
 * cooperatively (it used to call {@code Thread.stop()}, which throws
 * {@code UnsupportedOperationException} since Java 20, so the evaluation kept running), and
 * the pane goes back to the ready state, with no results and no error dialog.
 */
public class EvaluationCancelButtonTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	/** Large enough that the evaluation is still running when Cancel is clicked. */
	private static final long SAMPLE_SIZE = 2000000;

	private ProbabilisticNetwork net;
	private EvaluationController controller;
	private Thread worker;

	@Before
	public void openAsia() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				net = (ProbabilisticNetwork) new NetIO().load(input);
				JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
				jt.setNetwork(net);
				jt.run();
				controller = new EvaluationController(net);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void waitForWorker() throws Throwable {
		if (worker != null) {
			worker.join(120000); // do not let a run that was not stopped leak into other tests
		}
		closeDialogs();
		EdtTestSupport.settle();
	}

	@Test
	public void cancelStopsTheEvaluationAndResetsThePane() throws Throwable {
		final JPanel pane = controller.getView();
		final JTable[] output = new JTable[1];
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				TableModel input = find(pane, JTable.class, 0).getModel();
				for (int row = 0; row < input.getRowCount(); row++) {
					Object node = input.getValueAt(row, 0);
					if ("D".equals(node)) {
						input.setValueAt(Boolean.TRUE, row, 1); // target
					} else if ("S".equals(node) || "X".equals(node)) {
						input.setValueAt(Boolean.TRUE, row, 2); // evidence
					}
				}
				find(pane, JFormattedTextField.class, 0).setValue(Long.valueOf(SAMPLE_SIZE));
				output[0] = find(pane, JTable.class, 1);
				button(pane, "Run").doClick();
			}
		});
		worker = EvaluationThread.t;
		assertNotNull("the Run button starts an evaluation thread", worker);

		// wait until the evaluation reports progress, so Cancel hits a running evaluation
		final int[] progress = new int[1];
		long deadline = System.currentTimeMillis() + 60000;
		while (progress[0] == 0 && worker.isAlive() && System.currentTimeMillis() < deadline) {
			Thread.sleep(20);
			EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
				public void run() {
					progress[0] = find(pane, JProgressBar.class, 0).getValue();
				}
			});
		}
		assertTrue("evaluation still running when Cancel is clicked", worker.isAlive());

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				JButton cancel = button(pane, "Cancel");
				assertTrue("Cancel is enabled while the evaluation runs", cancel.isEnabled());
				cancel.doClick();
			}
		});
		worker.join(10000);
		assertTrue("evaluation stopped within 10 s of Cancel", !worker.isAlive());
		EdtTestSupport.settle();

		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertTrue("Run is enabled again", button(pane, "Run").isEnabled());
				assertTrue("Cancel is disabled again", !button(pane, "Cancel").isEnabled());
				assertEquals("progress bar reset", 0, find(pane, JProgressBar.class, 0).getValue());
				assertEquals("no results after Cancel", 0, output[0].getRowCount());
				assertEquals("no dialog after Cancel", "[]", showingDialogs());
				for (Node node : net.getNodes()) {
					assertTrue("finding of " + node.getName() + " removed",
							!((TreeVariable) node).hasEvidence());
				}
			}
		});
	}

	private static String showingDialogs() {
		StringBuilder titles = new StringBuilder("[");
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()) {
				titles.append(((JDialog) window).getTitle()).append(' ');
			}
		}
		return titles.append(']').toString().replace(" ]", "]");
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

	private static JButton button(Container root, String text) {
		for (int i = 0;; i++) {
			JButton button = find(root, JButton.class, i);
			if (text.equals(button.getText())) {
				return button;
			}
		}
	}

	/** The {@code index}-th component of {@code type} in {@code root}, depth first. */
	private static <T extends Component> T find(Container root, Class<T> type, int index) {
		int[] left = { index };
		T found = find(root, type, left);
		if (found == null) {
			throw new AssertionError("no " + type.getSimpleName() + " #" + index);
		}
		return found;
	}

	private static <T extends Component> T find(Container root, Class<T> type, int[] left) {
		for (Component child : root.getComponents()) {
			if (type.isInstance(child)) {
				if (left[0]-- == 0) {
					return type.cast(child);
				}
			}
			if (child instanceof Container) {
				T found = find((Container) child, type, left);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}
}
