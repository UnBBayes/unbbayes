package unbbayes.evaluation.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFormattedTextField;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.EdtTestSupport;
import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * An evaluation enters the conditions of its input pane as findings on the network while it
 * runs. Whether it succeeds or fails, it must leave the network with the findings (and
 * likelihoods and marginals) it had before the run (issue #125): a failed run used to leave
 * its findings on the network, and a successful one removed every finding, also those the
 * user had entered before.
 */
public class EvaluationFindingsTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	private ProbabilisticNetwork net;
	private EvaluationController controller;
	private Thread worker;
	/** Titles of the dialogs the evaluation showed, closed by {@link #runAndWait()}. */
	private final List<String> dialogs = Collections.synchronizedList(new ArrayList<String>());

	@Before
	public void openAsiaWithFindings() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				File input = new File(getClass().getResource("/testCases/asia.net").toURI());
				net = (ProbabilisticNetwork) new NetIO().load(input);
				JunctionTreeAlgorithm jt = new JunctionTreeAlgorithm();
				jt.setNetwork(net);
				jt.run();
				// findings the user entered before evaluating
				((TreeVariable) net.getNode("A")).addFinding(0);
				((TreeVariable) net.getNode("T")).addFinding(1, true);
				((TreeVariable) net.getNode("B")).addLikeliHood(new float[] { 0.3f, 0.7f });
				controller = new EvaluationController(net);
			}
		});
		EdtTestSupport.settle();
	}

	@After
	public void waitForWorker() throws Throwable {
		if (worker != null) {
			worker.join(120000);
		}
		closeDialogs();
		EdtTestSupport.settle();
	}

	@Test
	public void successfulRunRestoresTheFindings() throws Throwable {
		String before = findings();
		selectTargetEvidenceAndCondition();
		runAndWait();

		assertEquals("no error dialog", "[]", dialogs.toString());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				JTable output = find(controller.getView(), JTable.class, 1);
				assertTrue("results shown", output.getRowCount() > 0);
			}
		});
		assertEquals("findings after a successful run", before, findings());
	}

	@Test
	public void failedRunRestoresTheFindings() throws Throwable {
		// the error dialog it checks needs a screen; headless runs skip this test (#403)
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		String before = findings();
		selectTargetEvidenceAndCondition();
		// the target node disappears from the network (e.g. edited meanwhile): the
		// evaluation fails after the run entered the condition on L as a finding
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				net.removeNode(net.getNode("D"));
			}
		});
		before = before.replaceAll("D=[^;]*; ", "");
		runAndWait();

		assertEquals("the failure was reported", "[Evaluation Error]", dialogs.toString());
		assertEquals("findings after a failed run", before, findings());
	}

	/** After restore, the next propagation gives the numbers from before the evaluation: "not" stays "not" (#2923). */
	@Test
	public void restoredFindingsSurviveThePropagation() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				net.resetEvidences();
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
				algorithm.run();
				((TreeVariable) net.getNode("S")).addFinding(0, true);
				restoreAndPropagate(algorithm, net, "S", 0f);
				assertEquals(.01f, ((TreeVariable) net.getNode("L")).getMarginalAt(0), 1e-4f);
			}
		});
	}

	/** The same for a likelihood in an influence diagram, which has no virtual node (#3049). */
	@Test
	public void restoredLikelihoodOfInfluenceDiagramSurvivesThePropagation() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() throws Throwable {
				ProbabilisticNetwork oil = (ProbabilisticNetwork) new NetIO()
						.load(new File("examples/bn/net/oil-wildcatter.net"));
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(oil);
				algorithm.run();
				((TreeVariable) oil.getNode("Oil")).addLikeliHood(new float[] { .8f, .5f, .2f });
				restoreAndPropagate(algorithm, oil, "Oil", .67797f);
			}
		});
	}

	/** Propagates, saves the findings, resets, restores and propagates again, checking {@code name}'s first state. */
	private static void restoreAndPropagate(JunctionTreeAlgorithm algorithm, ProbabilisticNetwork network, String name,
			float expected) throws Exception {
		algorithm.propagate();
		TreeVariable variable = (TreeVariable) network.getNode(name);
		assertEquals("before the evaluation", expected, variable.getMarginalAt(0), 1e-4f);
		EvaluationController.Findings saved = EvaluationController.Findings.of(network);
		network.resetEvidences();
		algorithm.propagate();
		saved.restore(network);
		algorithm.propagate();
		assertEquals("after restore and propagate", expected, variable.getMarginalAt(0), 1e-4f);
	}

	/** Target D, evidence S and X, condition L = yes. */
	private void selectTargetEvidenceAndCondition() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				TableModel input = find(controller.getView(), JTable.class, 0).getModel();
				for (int row = 0; row < input.getRowCount(); row++) {
					Object node = input.getValueAt(row, 0);
					if ("D".equals(node)) {
						input.setValueAt(Boolean.TRUE, row, 1); // target
					} else if ("S".equals(node) || "X".equals(node)) {
						input.setValueAt(Boolean.TRUE, row, 2); // evidence
					} else if ("L".equals(node)) {
						input.setValueAt("yes", row, 4); // condition
					}
				}
				find(controller.getView(), JFormattedTextField.class, 0).setValue(Long.valueOf(2000));
			}
		});
	}

	/** Clicks Run and waits for the evaluation, closing (and recording) its dialogs. */
	private void runAndWait() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				button(controller.getView(), "Run").doClick();
			}
		});
		worker = EvaluationThread.t;
		assertNotNull("the Run button starts an evaluation thread", worker);
		long deadline = System.currentTimeMillis() + 120000;
		while (worker.isAlive() && System.currentTimeMillis() < deadline) {
			closeDialogs();
			worker.join(50);
		}
		assertTrue("evaluation finished", !worker.isAlive());
		closeDialogs();
		EdtTestSupport.settle();
	}

	/** Evidence, likelihood and marginals of every node, as text. */
	private String findings() throws Throwable {
		final StringBuilder text = new StringBuilder();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				List<Node> nodes = new ArrayList<Node>(net.getNodes());
				Collections.sort(nodes, (a, b) -> a.getName().compareTo(b.getName()));
				for (Node node : nodes) {
					TreeVariable variable = (TreeVariable) node;
					float[] marginals = new float[variable.getStatesSize()];
					for (int i = 0; i < marginals.length; i++) {
						marginals[i] = variable.getMarginalAt(i);
					}
					text.append(node.getName()).append('=')
							.append("evidence ").append(variable.getEvidence())
							.append(" likelihood ").append(Arrays.toString(variable.getLikelihood()))
							.append(" marginals ").append(Arrays.toString(marginals))
							.append("; ");
				}
			}
		});
		return text.toString();
	}

	private void closeDialogs() throws Throwable {
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()) {
						dialogs.add(((JDialog) window).getTitle());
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
