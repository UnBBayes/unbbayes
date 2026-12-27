package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.controller.resources.ControllerResources;
import unbbayes.controller.resources.ControllerResources_pt;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.hybridbn.GaussianMixture;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The dialog for uncertain evidence and the calculation mean the same by the numbers, whichever algorithm was chosen before (#4289).
 * The plug-ins have such a test for their algorithms.
 */
public class DialogFollowsAlgorithmTest {

	private NetworkWindow window;
	private ProbabilisticNode cause, effect, other;
	private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	@Before
	public void open() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		ProbabilisticNetwork network = new ProbabilisticNetwork("three");
		cause = node(network, "Cause");
		effect = node(network, "Effect");
		other = node(network, "Other");
		network.addEdge(new Edge(cause, effect));
		network.addEdge(new Edge(cause, other));
		cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
		effect.getProbabilityFunction().setValues(new float[] { .9f, .1f, .3f, .7f });
		other.getProbabilityFunction().setValues(new float[] { .6f, .4f, .5f, .5f });
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network);
			window.getController().getSENController().setErrorReporter(new SENController.ErrorReporter() {
				@Override
				public void showError(String title, String message) {
					messages.add("error: " + message); // nothing here is one
				}

				@Override
				public void showInformation(String title, String message) {
					messages.add(message.replace('\n', ' '));
				}
			});
		});
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	/** Chooses the junction tree in the options, as OK does. */
	private void chooseJunctionTree(JunctionTreeOptionPanel options, boolean softEvidence) {
		options.setMediator(window.getController());
		options.getUseSoftEvidenceCheckBox().setSelected(softEvidence);
		options.commitChanges();
		window.getController().setInferenceAlgorithm(options.getInferenceAlgorithm());
	}

	private void compile() {
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
	}

	private void assertDialogAsksForNewProbabilities(String when, boolean expected) {
		assertEquals(when, expected,
				window.getEvidenceTree().getLikelihoodEvidenceDialogBuilder() instanceof SoftEvidenceDialogBuilder);
	}

	private static JunctionTreeAlgorithm soft() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		return algorithm;
	}

	@Test
	public void theDialogFollowsEachAlgorithmOfTheCore() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
			assertDialogAsksForNewProbabilities("a new window", false);
			for (IInferenceAlgorithm next : new IInferenceAlgorithm[] { new GaussianMixture(), new JunctionTreeAlgorithm(),
					new EqualWeightHeuristicsJunctionTreeAlgorithm(), new CPTMutualInformationAlgorithm(new JunctionTreeAlgorithm()),
					new ApproximateMutualInformationAlgorithmWrapper(new JunctionTreeAlgorithm()) }) {
				chooseJunctionTree(options, true);
				assertDialogAsksForNewProbabilities("soft evidence chosen", true);
				window.getController().setInferenceAlgorithm(next);
				assertDialogAsksForNewProbabilities(next.getClass().getName(), false);
			}
			chooseJunctionTree(options, true);
			chooseJunctionTree(options, false);
			assertDialogAsksForNewProbabilities("the tick taken away", false);
		});
	}

	/** These hand the evidence to a junction tree, which decides what the numbers mean. */
	@Test
	public void theDialogLooksThroughAWrapper() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window.getController().setInferenceAlgorithm(new CPTMutualInformationAlgorithm(soft()));
			assertDialogAsksForNewProbabilities("from the tables", true);
			window.getController().setInferenceAlgorithm(new ApproximateMutualInformationAlgorithmWrapper(soft()));
			assertDialogAsksForNewProbabilities("approximate", true);
		});
	}

	/** The published plug-ins still set the dialog themselves. */
	@Test
	public void settingTheDialogDoesNotChangeWhatTheNumbersMean() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			SoftEvidenceDialogBuilder own = new SoftEvidenceDialogBuilder();
			window.getEvidenceTree().setLikelihoodEvidenceDialogBuilder(own);
			assertDialogAsksForNewProbabilities("likelihoods are counted", false);
			window.getController().setInferenceAlgorithm(soft());
			assertEquals(own, window.getEvidenceTree().getLikelihoodEvidenceDialogBuilder());
		});
	}

	/** The options open in edit mode only. Compile takes all evidence back, whatever was chosen, so nothing is left to be read anew. */
	@Test
	public void compilingLeavesNoNumbersOfTheAlgorithmBefore() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
			for (boolean softEvidence : new boolean[] { true, false }) {
				chooseJunctionTree(options, softEvidence);
				compile();
				effect.addLikeliHood(new float[] { .7f, .3f });
				window.getController().propagate();
				other.addLikeliHood(new float[] { .1f, .9f }); // not propagated
				window.changeToPNEditionPane();
				chooseJunctionTree(options, !softEvidence);
				compile();
				window.getController().propagate();
				assertEquals(.42f, effect.getMarginalAt(0), 1e-4f);
				assertEquals(.52f, other.getMarginalAt(0), 1e-4f);
				window.changeToPNEditionPane();
			}
		});
		EdtTestSupport.runOnEdt(() -> assertEquals(Collections.emptyList(), messages));
	}

	/** Changes the algorithm of a compiled window. The state on Other has to stay. */
	private void checkTakenBack(boolean softFirst, boolean sameObject, boolean propagated, String key) throws Throwable {
		messages.clear();
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
			window.changeToPNEditionPane();
			chooseJunctionTree(options, softFirst);
			compile();
			other.addFinding(0);
			window.getController().propagate();
			float before = effect.getMarginalAt(0);
			effect.addLikeliHood(new float[] { .7f, .3f });
			if (propagated) {
				window.getController().propagate();
				assertTrue(Math.abs(effect.getMarginalAt(0) - before) > .05f);
			}
			chooseJunctionTree(sameObject ? options : new JunctionTreeOptionPanel(), !softFirst);
			assertDialogAsksForNewProbabilities("after the change", !softFirst);
			assertEquals("the numbers don't count any more", before, effect.getMarginalAt(0), 1e-4f);
			assertEquals("the state stays", 1, other.getMarginalAt(0), 1e-4f);
			assertFalse(effect.hasEvidence());
			assertEquals("no added node stays", 3, window.getSingleEntityNetwork().getNodeCount());
		});
		EdtTestSupport.runOnEdt(() -> { // the message comes later, when the window is up to date
			assertEquals("one message", 1, messages.size());
			String pattern = ResourceBundle.getBundle(ControllerResources.class.getName(), Locale.getDefault()).getString(key);
			assertEquals(pattern.replace("{0}", "Effect"), messages.get(0));
		});
	}

	@Test
	public void newProbabilitiesAreTakenBack() throws Throwable {
		checkTakenBack(true, true, true, "newProbabilitiesTakenBack");
		checkTakenBack(true, false, true, "newProbabilitiesTakenBack");
		checkTakenBack(true, true, false, "newProbabilitiesTakenBack");
	}

	@Test
	public void likelihoodsAreTakenBack() throws Throwable {
		checkTakenBack(false, true, true, "likelihoodsTakenBack");
		checkTakenBack(false, false, true, "likelihoodsTakenBack");
		checkTakenBack(false, true, false, "likelihoodsTakenBack");
	}

	/** With only states, or if the numbers keep their meaning, the change says nothing. */
	@Test
	public void otherEvidenceStaysWithoutAMessage() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
			chooseJunctionTree(options, true);
			compile();
			other.addFinding(0);
			window.getController().propagate();
			chooseJunctionTree(options, false);
			assertTrue(other.hasEvidence());
			effect.addLikeliHood(new float[] { .7f, .3f });
			window.getController().propagate();
			int nodes = window.getSingleEntityNetwork().getNodeCount();
			float before = effect.getMarginalAt(0);
			window.getController().setInferenceAlgorithm(new EqualWeightHeuristicsJunctionTreeAlgorithm());
			assertEquals("likelihoods stay likelihoods", nodes, window.getSingleEntityNetwork().getNodeCount());
			assertEquals(before, effect.getMarginalAt(0), 1e-4f);
		});
		EdtTestSupport.runOnEdt(() -> assertEquals(Collections.emptyList(), messages));
	}

	@Test
	public void theMessagesNameTheNodesInBothLanguages() {
		for (ResourceBundle bundle : new ResourceBundle[] { new ControllerResources(), new ControllerResources_pt() }) {
			for (String key : new String[] { "newProbabilitiesTakenBack", "likelihoodsTakenBack", "uncertainBesideStateTakenBack" }) {
				assertTrue(key, bundle.getString(key).contains("{0}"));
				assertFalse("MessageFormat would drop it", bundle.getString(key).contains("'"));
			}
		}
	}
}
