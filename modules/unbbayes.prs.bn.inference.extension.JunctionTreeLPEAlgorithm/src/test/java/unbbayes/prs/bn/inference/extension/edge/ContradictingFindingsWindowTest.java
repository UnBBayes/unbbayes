package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Window;
import java.io.File;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** What the network window shows for findings that can't all be true, with each algorithm of the plug-in (issue #4239). */
public class ContradictingFindingsWindowTest {

	/** Ends a test that waits for a window (#5119): after two minutes, closes the dialogs that show and names them. */
	@org.junit.Rule
	public final org.junit.rules.ExternalResource windowLimit = new org.junit.rules.ExternalResource() {
		private final java.util.List<String> closed = new java.util.concurrent.CopyOnWriteArrayList<String>();
		private javax.swing.Timer timer;

		@Override
		protected void before() {
			// a Swing timer also runs while a modal window waits
			timer = new javax.swing.Timer(1000, event -> {
				for (java.awt.Window window : java.awt.Window.getWindows()) {
					if (window instanceof java.awt.Dialog && window.isShowing()) {
						closed.add(((java.awt.Dialog) window).getTitle());
						window.dispose();
					}
				}
			});
			timer.setInitialDelay(120000);
			timer.start();
		}

		@Override
		protected void after() {
			timer.stop();
			org.junit.Assert.assertEquals("still open after the time limit", java.util.Collections.emptyList(), closed);
		}
	};

	/**
	 * Propagates, and closes the message that this may open, which would hold up the event thread.
	 * @return whether the window says that it shows the probabilities without findings
	 */
	private static boolean isRefused(NetworkWindow window) {
		SwingUtilities.invokeLater(() -> {
			for (Window each : Window.getWindows()) {
				if (each instanceof JDialog && each.isShowing() && ((JDialog) each).getContentPane().getComponent(0) instanceof JOptionPane) {
					each.dispose();
				}
			}
		});
		window.getStatus().setText("");
		String expected = ResourceController.newInstance().getBundle(BnResources.class.getName()).getString("statusWithoutFindings");
		try {
			window.getController().getSENController().propagate();
		} catch (UnsupportedOperationException e) {
			// without a display, the message itself can't open; the status line was written before
			assertEquals(expected, window.getStatus().getText());
		}
		return expected.equals(window.getStatus().getText());
	}

	/** In this network, heavy lung cancer without "tuberculosis or cancer" is impossible. */
	private static void check(IInferenceAlgorithm algorithm) throws Exception {
		OnEdt.run(() -> {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
					.load(new File(ContradictingFindingsWindowTest.class.getResource("/ChestClinic2.net").toURI()));
			NetworkWindow window = new NetworkWindow(net);
			SENController controller = window.getController().getSENController();
			controller.setInferenceAlgorithm(algorithm);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			if (algorithm instanceof BayesFactorEdgeStrengthAlgorithm) {
				// it has strengths only for the arcs between the findings and this node
				((BayesFactorEdgeStrengthAlgorithm) algorithm).setMainVariable(net.getNode("Dyspnoea"));
			}

			TreeVariable cancer = (TreeVariable) net.getNode("LungCancer");
			TreeVariable either = (TreeVariable) net.getNode("TuberculosisOrCancer");
			cancer.addFinding(2);
			assertFalse(isRefused(window));
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				assertFalse("no strengths", ((IEdgeStrengthAlgorithm) algorithm).getAllStrength().isEmpty());
			}

			either.addFinding(0);
			assertTrue(isRefused(window));
			TreeVariable smoker = (TreeVariable) net.getNode("Smoker");
			assertTrue("zeros are shown", smoker.getMarginalAt(0) > 0 && smoker.getMarginalAt(1) > 0);
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				for (Edge edge : net.getEdges()) {
					assertEquals("" + edge, null, ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge));
				}
			}

			controller.removeEvidence(net.getNode("TuberculosisOrCancer"));
			assertFalse(isRefused(window));
			assertEquals(0, either.getMarginalAt(0), 1e-4);
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				assertFalse("no strengths", ((IEdgeStrengthAlgorithm) algorithm).getAllStrength().isEmpty());
			}
		});
	}

	@Test
	public void mutualInformation() throws Exception {
		check(new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	@Test
	public void bayesFactor() throws Exception {
		check(new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm()));
	}

	@Test
	public void mostProbableExplanation() throws Exception {
		check(new JunctionTreeMAPAlgorithm());
	}

	@Test
	public void leastProbableExplanation() throws Exception {
		check(new JunctionTreeLPEAlgorithm());
	}
}
