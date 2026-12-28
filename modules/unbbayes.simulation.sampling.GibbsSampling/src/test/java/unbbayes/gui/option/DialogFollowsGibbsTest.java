package unbbayes.gui.option;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.SoftEvidenceDialogBuilder;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/** After soft evidence for the junction tree and then Gibbs, the window asks for likelihoods, which Gibbs counts (#4289). */
public class DialogFollowsGibbsTest {

	private static void choose(NetworkWindow window, InferenceAlgorithmOptionPanel options) {
		options.setMediator(window.getController());
		options.commitChanges();
		window.getController().setInferenceAlgorithm(options.getInferenceAlgorithm());
	}

	private static boolean asksForNewProbabilities(NetworkWindow window) {
		return window.getEvidenceTree().getLikelihoodEvidenceDialogBuilder() instanceof SoftEvidenceDialogBuilder;
	}

	private static void check() {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName("Sick");
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValues(new float[] { .42f, .58f });
		net.addNode(node);
		NetworkWindow window = new NetworkWindow(net);
		try {
			JunctionTreeOptionPanel junctionTree = new JunctionTreeOptionPanel();
			junctionTree.getUseSoftEvidenceCheckBox().setSelected(true);
			choose(window, junctionTree);
			assertTrue(asksForNewProbabilities(window));
			choose(window, new GibbsSamplingOptionPanel());
			assertFalse(asksForNewProbabilities(window));
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			node.addLikeliHood(new float[] { .7f, .3f });
			window.getController().getInferenceAlgorithm().propagate(); // throws, and opens no message
			assertEquals("0.42 * 0.7 / (0.42 * 0.7 + 0.58 * 0.3)", .628, node.getMarginalAt(0), .03);
		} finally {
			window.dispose();
		}
	}

	@Test
	public void gibbsAsksForLikelihoods() throws Throwable {
		AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() -> {
			try {
				check();
			} catch (Throwable t) {
				failure.set(t);
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
	}
}
