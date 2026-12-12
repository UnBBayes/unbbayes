package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.io.File;

import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.EdtCheckingRepaintManager;
import unbbayes.gui.EdtTestSupport;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * Running an evaluation from the evaluation pane's Run button (issue #117): the evaluation
 * runs on a background thread, and every Swing change it makes (cursor, progress bar,
 * results) must run on the event dispatch thread (EDT).
 */
public class EvaluationOnEdtTest {

	private EvaluationController controller;
	private EdtCheckingRepaintManager checker;

	@Before
	public void openAsia() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(input);
				JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
				jt.setNetwork(net);
				jt.run();
				controller = new EvaluationController(net);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void uninstall() {
		if (checker != null) {
			checker.uninstall();
		}
	}

	@Test
	public void runButtonTouchesSwingOnlyOnTheEdt() throws Throwable {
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
				find(pane, JFormattedTextField.class, 0).setValue(Long.valueOf(500));
				output[0] = find(pane, JTable.class, 1);
			}
		});
		assertEquals("no results before running", 0, output[0].getRowCount());

		checker = EdtCheckingRepaintManager.install();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				JButton runButton = null;
				for (int i = 0; runButton == null; i++) {
					JButton button = find(pane, JButton.class, i);
					if ("Run".equals(button.getText())) {
						runButton = button;
					}
				}
				runButton.doClick();
			}
		});
		Thread evaluation = EvaluationThread.t;
		assertNotNull("the Run button starts an evaluation thread", evaluation);
		evaluation.join(60000);
		assertTrue("evaluation finished", !evaluation.isAlive());
		EdtTestSupport.settle();

		assertTrue(checker.describeViolations(), checker.getViolations().isEmpty());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertEquals("one result row per evidence node", 2, output[0].getRowCount());
			}
		});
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
