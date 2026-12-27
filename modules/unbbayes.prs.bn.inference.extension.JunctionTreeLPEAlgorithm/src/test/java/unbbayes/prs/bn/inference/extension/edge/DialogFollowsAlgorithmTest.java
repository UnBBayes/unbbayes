package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.function.Supplier;

import org.junit.Test;

import unbbayes.gui.NetworkWindow;
import unbbayes.gui.SoftEvidenceDialogBuilder;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.option.LikelihoodWeightingOptionPanel;
import unbbayes.gui.option.extension.AssetAwareJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.AutomaticAbsortionJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.IncrementalJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeLPEComplementOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeLPEOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeMAPOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeMPEOptionPanel;
import unbbayes.gui.option.extension.edge.BayesFactorEdgeStrengthOptionPanel;
import unbbayes.gui.option.extension.edge.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * After soft evidence for the junction tree, the options change to an algorithm of this plug-in or to likelihood weighting. The
 * window for uncertain evidence then asks for the numbers that this algorithm counts (issue #4289).
 */
public class DialogFollowsAlgorithmTest {

	private static ProbabilisticNode add(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static void choose(NetworkWindow window, InferenceAlgorithmOptionPanel options) {
		options.setMediator(window.getController());
		options.commitChanges();
		window.getController().setInferenceAlgorithm(options.getInferenceAlgorithm());
	}

	private static void chooseJunctionTree(NetworkWindow window, boolean softEvidence) {
		JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
		options.getUseSoftEvidenceCheckBox().setSelected(softEvidence);
		choose(window, options);
	}

	private static boolean asksForNewProbabilities(NetworkWindow window) {
		return window.getEvidenceTree().getLikelihoodEvidenceDialogBuilder() instanceof SoftEvidenceDialogBuilder;
	}

	/**
	 * @param expected of Effect, which has 0.42 before, for the numbers 0.7 and 0.3: 0.7 as new probabilities, and 0.628 as
	 *            likelihoods. NaN if the algorithm shows something else than probabilities
	 */
	private static void check(Supplier<InferenceAlgorithmOptionPanel> panel, boolean newProbabilities, double expected, double delta)
			throws Exception {
		OnEdt.run(() -> {
			for (boolean softEvidence : new boolean[] { true, false }) {
				ProbabilisticNetwork net = new ProbabilisticNetwork("net");
				ProbabilisticNode cause = add(net, "Cause");
				ProbabilisticNode effect = add(net, "Effect");
				net.addEdge(new Edge(cause, effect));
				cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
				effect.getProbabilityFunction().setValues(new float[] { .9f, .1f, .3f, .7f });
				NetworkWindow window = new NetworkWindow(net);
				try {
					chooseJunctionTree(window, softEvidence);
					assertEquals("the junction tree", softEvidence, asksForNewProbabilities(window));
					choose(window, panel.get());
					assertEquals("the algorithm after it", newProbabilities, asksForNewProbabilities(window));
					if (!Double.isNaN(expected)) {
						assertTrue(window.getController().compileNetwork());
						window.changeToPNCompilationPane();
						effect.addLikeliHood(new float[] { .7f, .3f });
						window.getController().getInferenceAlgorithm().propagate(); // throws, and opens no message
						assertEquals("the calculation means the same", expected, effect.getMarginalAt(0), delta);
						window.changeToPNEditionPane();
					}
					chooseJunctionTree(window, softEvidence);
					assertEquals("the junction tree again", softEvidence, asksForNewProbabilities(window));
				} finally {
					window.dispose();
				}
			}
		});
	}

	@Test
	public void likelihoodWeighting() throws Exception {
		check(LikelihoodWeightingOptionPanel::new, false, .628, .03);
	}

	@Test
	public void arcStrengths() throws Exception {
		check(MutualInfoEdgeStrengthOptionPanel::new, false, .628, .001);
		check(BayesFactorEdgeStrengthOptionPanel::new, false, .628, .001);
	}

	/** The arc strengths hand the evidence to another algorithm, and that one decides. */
	@Test
	public void arcStrengthsWithSoftEvidence() throws Exception {
		check(() -> {
			JunctionTreeAlgorithm soft = new JunctionTreeAlgorithm();
			soft.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
			return new MutualInfoEdgeStrengthOptionPanel(new MutualInfoEdgeStrengthAlgorithm(soft));
		}, true, .7, .001);
	}

	/** They show how probable each explanation is and not the probability of each state. */
	@Test
	public void explanations() throws Exception {
		check(JunctionTreeMAPOptionPanel::new, false, Double.NaN, 0);
		check(JunctionTreeMPEOptionPanel::new, false, Double.NaN, 0);
		check(JunctionTreeLPEOptionPanel::new, false, Double.NaN, 0);
		check(JunctionTreeLPEComplementOptionPanel::new, false, Double.NaN, 0);
	}

	@Test
	public void incrementalJunctionTree() throws Exception {
		check(IncrementalJunctionTreeOptionPanel::new, false, .628, .001);
	}

	/** Its tick for soft evidence is always set. */
	@Test
	public void absorption() throws Exception {
		check(AutomaticAbsortionJunctionTreeOptionPanel::new, true, .7, .001);
	}

	@Test
	public void assets() throws Exception {
		for (boolean softEvidence : new boolean[] { true, false }) {
			check(() -> {
				AssetAwareJunctionTreeOptionPanel options = new AssetAwareJunctionTreeOptionPanel();
				options.getUseSoftEvidenceCheckBox().setSelected(softEvidence);
				return options;
			}, softEvidence, Double.NaN, 0);
		}
	}
}
