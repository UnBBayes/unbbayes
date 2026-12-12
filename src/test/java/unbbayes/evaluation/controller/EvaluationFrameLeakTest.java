package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.Frame;
import java.io.File;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.EdtTestSupport;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * An evaluation run must not leave a frame behind (issue #121): the progress bar of each
 * run used to create a hidden {@code JFrame} that was never disposed and stayed reachable
 * from the evaluation pane.
 * <p>
 * The frames a run creates are held with weak references only; after the run, with the
 * evaluation pane still open, they must be garbage collected.
 */
public class EvaluationFrameLeakTest {

	private EvaluationController controller;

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

	@Test
	public void runsLeaveNoFrameBehind() throws Throwable {
		final Set<Frame> before = Collections.newSetFromMap(new IdentityHashMap<Frame, Boolean>());
		Collections.addAll(before, Frame.getFrames());

		runEvaluation();
		runEvaluation();

		List<WeakReference<Frame>> created = new ArrayList<WeakReference<Frame>>();
		for (Frame frame : Frame.getFrames()) {
			if (!before.contains(frame)) {
				created.add(new WeakReference<Frame>(frame));
			}
		}
		before.clear();

		List<String> left = new ArrayList<String>();
		for (int attempt = 0; attempt < 20; attempt++) {
			System.gc();
			System.runFinalization();
			Thread.sleep(50);
			left.clear();
			for (WeakReference<Frame> reference : created) {
				Frame frame = reference.get();
				if (frame != null) {
					left.add(frame.getClass().getName() + "[displayable=" + frame.isDisplayable() + "]");
				}
			}
			if (left.isEmpty()) {
				break;
			}
		}
		assertEquals("frames left behind by the evaluation runs", "[]", left.toString());
		assertNotNull("the evaluation pane is still open", controller.getView());
	}

	/** Runs an evaluation of asia with the Run button and waits until it is shown. */
	private void runEvaluation() throws Throwable {
		final JPanel pane = controller.getView();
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
				for (int i = 0;; i++) {
					JButton button = find(pane, JButton.class, i);
					if ("Run".equals(button.getText())) {
						button.doClick();
						return;
					}
				}
			}
		});
		Thread evaluation = EvaluationThread.t;
		assertNotNull("the Run button starts an evaluation thread", evaluation);
		evaluation.join(60000);
		assertTrue("evaluation finished", !evaluation.isAlive());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				assertEquals("results shown", 2, find(pane, JTable.class, 1).getRowCount());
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
