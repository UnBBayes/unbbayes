package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Before;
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
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/** What the network window shows for findings that can't all be true, with each algorithm of the plug-in (issue #4239). */
public class ContradictingFindingsWindowTest {

	@Before
	public void needsADisplay() {
		Assume.assumeFalse(GraphicsEnvironment.isHeadless());
	}

	/** Propagates, and closes the message that it may show at once: the message holds up the event thread. */
	private static void propagate(SENController controller, List<String> messages) {
		SwingUtilities.invokeLater(() -> {
			for (Window each : Window.getWindows()) {
				if (each instanceof JDialog && each.isShowing() && ((JDialog) each).getContentPane().getComponent(0) instanceof JOptionPane) {
					messages.add("" + ((JOptionPane) ((JDialog) each).getContentPane().getComponent(0)).getMessage());
					each.dispose();
				}
			}
		});
		controller.propagate();
	}

	/** In this network, heavy lung cancer without "tuberculosis or cancer" is impossible. */
	private static void check(IInferenceAlgorithm algorithm) throws Exception {
		OnEdt.run(() -> {
			ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
					.load(new File(ContradictingFindingsWindowTest.class.getResource("/ChestClinic2.net").toURI()));
			NetworkWindow window = new NetworkWindow(net);
			SENController controller = window.getController().getSENController();
			List<String> messages = new ArrayList<String>();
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
			propagate(controller, messages);
			assertEquals("[]", messages.toString());
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				assertFalse("no strengths", ((IEdgeStrengthAlgorithm) algorithm).getAllStrength().isEmpty());
			}

			either.addFinding(0);
			propagate(controller, messages);
			assertEquals(messages.toString(), 1, messages.size());
			assertTrue(messages.toString(), messages.get(0).contains("can't all be true"));
			TreeVariable smoker = (TreeVariable) net.getNode("Smoker");
			assertTrue("zeros are shown", smoker.getMarginalAt(0) > 0 && smoker.getMarginalAt(1) > 0);
			if (algorithm instanceof IEdgeStrengthAlgorithm) {
				for (Edge edge : net.getEdges()) {
					assertEquals("" + edge, null, ((IEdgeStrengthAlgorithm) algorithm).getStrength(edge));
				}
			}

			controller.removeEvidence(net.getNode("TuberculosisOrCancer"));
			assertEquals(messages.toString(), 1, messages.size());
			propagate(controller, messages);
			assertEquals(messages.toString(), 1, messages.size());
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
