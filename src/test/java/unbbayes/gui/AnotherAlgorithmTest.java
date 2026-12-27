package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ApproximateMutualInformationAlgorithmWrapper;
import unbbayes.prs.bn.EqualWeightHeuristicsJunctionTreeAlgorithm;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.DistributionRefusedTest;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.hybridbn.GaussianMixture;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.extension.bn.inference.CPTMutualInformationAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Another algorithm chosen in a compiled window calculates the network and its evidence at once (#4295). The numbers have to be
 * those of a window that was compiled with it from the start. The plug-ins have such a test for their algorithms.
 */
public class AnotherAlgorithmTest {

	private final List<NetworkWindow> windows = new ArrayList<NetworkWindow>();
	private final List<String> messages = Collections.synchronizedList(new ArrayList<String>());

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	@After
	public void close() throws Throwable {
		for (NetworkWindow window : windows) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	private static ProbabilisticNode node(ProbabilisticNetwork network, String name, int states) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		node.getProbabilityFunction().addVariable(node);
		network.addNode(node);
		return node;
	}

	/** Cause has the children Effect, Other (three states) and Last. */
	private NetworkWindow open() throws Exception {
		ProbabilisticNetwork network = new ProbabilisticNetwork("four");
		ProbabilisticNode cause = node(network, "Cause", 2), effect = node(network, "Effect", 2), other = node(network, "Other", 3),
				last = node(network, "Last", 2);
		for (Node child : new Node[] { effect, other, last }) {
			network.addEdge(new Edge(cause, child));
		}
		cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
		effect.getProbabilityFunction().setValues(new float[] { .9f, .1f, .3f, .7f });
		other.getProbabilityFunction().setValues(new float[] { .6f, .3f, .1f, .2f, .3f, .5f });
		last.getProbabilityFunction().setValues(new float[] { .5f, .5f, .1f, .9f });
		NetworkWindow window = new NetworkWindow(network);
		windows.add(window);
		window.getController().getSENController().setErrorReporter((title, message) -> messages.add(String.valueOf(message).replace('\n', ' ')));
		return window;
	}

	private NetworkWindow compiled(IInferenceAlgorithm algorithm) throws Exception {
		NetworkWindow window = open();
		window.getController().setInferenceAlgorithm(algorithm);
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
		return window;
	}

	private static TreeVariable in(NetworkWindow window, String name) {
		return (TreeVariable) window.getSingleEntityNetwork().getNode(name);
	}

	private static float[] beliefs(NetworkWindow window) {
		float[] all = new float[9];
		int next = 0;
		for (String name : new String[] { "Cause", "Effect", "Other", "Last" }) {
			TreeVariable node = in(window, name);
			for (int i = 0; i < node.getStatesSize(); i++) {
				all[next++] = node.getMarginalAt(i);
			}
		}
		return all;
	}

	/** The numbers in the list of nodes, which have to be those of the nodes. */
	private static void assertShown(NetworkWindow window) {
		javax.swing.tree.TreeNode root = (javax.swing.tree.TreeNode) window.getEvidenceTree().getModel().getRoot();
		java.text.NumberFormat format = java.text.NumberFormat.getInstance(java.util.Locale.getDefault());
		format.setMaximumFractionDigits(4);
		int rows = 0;
		for (int i = 0; i < root.getChildCount(); i++) {
			TreeVariable node = in(window, root.getChildAt(i).toString());
			if (((ProbabilisticNetwork) window.getSingleEntityNetwork()).isEvidenceNode(node)) {
				continue;
			}
			for (int j = 0; j < node.getStatesSize(); j++) {
				String row = root.getChildAt(i).getChildAt(j).toString();
				try {
					double shown = format.parse(row.substring(row.indexOf(": ") + 2)).doubleValue();
					assertEquals(row, node.getMarginalAt(j) * 100, shown, .01);
				} catch (java.text.ParseException e) {
					throw new AssertionError(row, e);
				}
				rows++;
			}
		}
		assertEquals(9, rows);
	}

	private static JunctionTreeAlgorithm soft() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
		return algorithm;
	}

	private static void enterAll(NetworkWindow window) {
		in(window, "Last").addFinding(0);
		in(window, "Other").addFinding(1, true);
		in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
	}

	/** Each of them after each other one, in one window (a window for each pair takes long), against a new window for each. */
	private void check(List<Supplier<IInferenceAlgorithm>> algorithms, Consumer<NetworkWindow> evidence) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = compiled(algorithms.get(0).get());
			for (Supplier<IInferenceAlgorithm> second : algorithms) {
				NetworkWindow expected = compiled(second.get());
				evidence.accept(expected);
				expected.getController().propagate();
				if (!(expected.getController().getInferenceAlgorithm() instanceof GaussianMixture)) {
					assertShown(expected);
				}
				for (Supplier<IInferenceAlgorithm> first : algorithms) {
					for (boolean propagated : new boolean[] { true, false }) {
						if (!propagated && first != algorithms.get(0)) {
							continue; // before Propagate, the evidence is the same with each algorithm
						}
						window.getController().setInferenceAlgorithm(first.get());
						window.getController().initialize(); // no evidence
						evidence.accept(window);
						if (propagated) {
							window.getController().propagate();
						}
						IInferenceAlgorithm wanted = second.get();
						window.getController().setInferenceAlgorithm(wanted);
						String pair = first.get().getClass().getSimpleName() + " > " + wanted.getClass().getSimpleName() + " " + propagated;
						assertArrayEquals(pair, beliefs(expected), beliefs(window), 1e-4f);
						if (!(wanted instanceof GaussianMixture)) { // it calculates continuous nodes only, and has no numbers for these
							assertShown(window);
						}
						assertEquals(pair, wanted, window.getController().getInferenceAlgorithm());
						assertTrue(pair, window.isCompiled());
						assertEquals("Not this state", in(expected, "Other").isNegativeFinding(), in(window, "Other").isNegativeFinding());
						window.getController().propagate(); // and it goes on from there
						assertArrayEquals(pair, beliefs(expected), beliefs(window), 1e-4f);
						assertEquals(expected.getSingleEntityNetwork().getNodeCount(), window.getSingleEntityNetwork().getNodeCount());
					}
				}
			}
		});
		EdtTestSupport.runOnEdt(() -> assertEquals(Collections.emptyList(), messages));
	}

	private static List<Supplier<IInferenceAlgorithm>> withLikelihoods() {
		return Arrays.asList(JunctionTreeAlgorithm::new, EqualWeightHeuristicsJunctionTreeAlgorithm::new, GaussianMixture::new,
				() -> new CPTMutualInformationAlgorithm(new JunctionTreeAlgorithm()),
				() -> new ApproximateMutualInformationAlgorithmWrapper(new JunctionTreeAlgorithm()));
	}

	@Test
	public void eachAfterEachOther() throws Throwable {
		check(withLikelihoods(), AnotherAlgorithmTest::enterAll);
	}

	/** The second-order algorithm isn't in the test before: it can't calculate with uncertain evidence. */
	@Test
	public void statesOrNothing() throws Throwable {
		List<Supplier<IInferenceAlgorithm>> all = new ArrayList<Supplier<IInferenceAlgorithm>>(withLikelihoods());
		all.add(IterativeSecondOrderJunctionTreeAlgorithm::new);
		check(all.subList(all.size() - 2, all.size()), window -> { });
		check(all, window -> {
			in(window, "Last").addFinding(0);
			in(window, "Other").addFinding(1, true);
		});
	}

	/** The added nodes hold only what followed from the new probabilities. */
	@Test
	public void newProbabilitiesStayNewProbabilities() throws Throwable {
		check(Arrays.asList(AnotherAlgorithmTest::soft, () -> new CPTMutualInformationAlgorithm(soft()),
				() -> new ApproximateMutualInformationAlgorithmWrapper(soft())), AnotherAlgorithmTest::enterAll);
	}

	@Test
	public void likelihoodsWithAnotherNode() throws Throwable {
		check(Arrays.asList(JunctionTreeAlgorithm::new, () -> new CPTMutualInformationAlgorithm(new JunctionTreeAlgorithm())),
				window -> in(window, "Effect").addLikeliHood(new float[] { .7f, .3f, .2f, .9f },
						Collections.<INode>singletonList(in(window, "Cause"))));
	}

	/** The options change the object that is in use, and then set it. */
	@Test
	public void theSameObjectCalculatesAgain() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			int[] runs = new int[1];
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm() {
				@Override
				public void run() {
					runs[0]++;
					super.run();
				}
			};
			NetworkWindow window = compiled(algorithm);
			enterAll(window);
			window.getController().propagate();
			float[] before = beliefs(window);
			assertEquals(1, runs[0]);
			window.getController().setInferenceAlgorithm(algorithm);
			assertEquals(2, runs[0]);
			assertArrayEquals(before, beliefs(window), 1e-4f);
			assertTrue("Undo still has the step before", window.getController().getSENController().canUndoEvidence());
		});
	}

	@Test
	public void undoGoesBackToNoEvidence() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = compiled(new GaussianMixture());
			SENController controller = window.getController().getSENController();
			in(window, "Last").addFinding(0);
			window.getController().propagate();
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm());
			float[] with = beliefs(window);
			controller.undoEvidence();
			assertFalse(in(window, "Last").hasEvidence());
			assertEquals(.2f, in(window, "Cause").getMarginalAt(0), 1e-4f);
			controller.redoEvidence();
			assertArrayEquals(with, beliefs(window), 1e-4f);
		});
	}

	/** What was observed of a number isn't in its node, but it is evidence too. */
	@Test
	public void anObservedNumberStays() throws Throwable {
		ProbabilisticNetwork oven = DistributionRefusedTest.oven();
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = new NetworkWindow(oven);
			windows.add(window);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			SENController controller = window.getController().getSENController();
			assertNull(controller.observe((ProbabilisticNode) oven.getNode("Temperature"), NumericFinding.value(70)));
			assertEquals(1, in(window, "Alarm").getMarginalAt(0), 1e-4);
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm()); // the only one that can calculate it
			assertEquals(1, controller.getAnswer().getObserved().size());
			assertEquals(1, in(window, "Alarm").getMarginalAt(0), 1e-4);
		});
	}

	/** There, a junction tree enters likelihoods without an added node. */
	@Test
	public void aNetworkWithADecision() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			for (boolean soft : new boolean[] { false, true }) {
				NetworkWindow window = open();
				ProbabilisticNetwork network = (ProbabilisticNetwork) window.getSingleEntityNetwork();
				DecisionNode act = new DecisionNode();
				act.setName("Act");
				act.appendState("yes");
				act.appendState("no");
				network.addNode(act);
				UtilityNode payoff = new UtilityNode();
				payoff.setName("Payoff");
				payoff.appendState("u");
				payoff.getProbabilityFunction().addVariable(payoff);
				network.addNode(payoff);
				network.addEdge(new Edge(act, payoff));
				network.addEdge(new Edge(network.getNode("Cause"), payoff));
				((PotentialTable) payoff.getProbabilityFunction()).setValues(new float[] { 10, 0, -5, 1 });
				window.getController().setInferenceAlgorithm(soft ? soft() : new JunctionTreeAlgorithm());
				assertTrue(window.getController().compileNetwork());
				window.changeToPNCompilationPane();
				in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
				window.getController().propagate();
				float[] before = beliefs(window);
				float yes = act.getMarginalAt(0);
				assertEquals(soft ? .7f : .628f, in(window, "Effect").getMarginalAt(0), 1e-3f);
				window.getController().setInferenceAlgorithm(soft ? soft() : new EqualWeightHeuristicsJunctionTreeAlgorithm());
				assertArrayEquals(before, beliefs(window), 1e-4f);
				assertEquals(yes, act.getMarginalAt(0), 1e-3f);
			}
		});
		EdtTestSupport.runOnEdt(() -> assertEquals(Collections.emptyList(), messages));
	}

	/** As MEBN's editor and PRM do. Setting the algorithm that calculated the network must change nothing. */
	@Test
	public void aNetworkThatAProgramCompiled() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = open();
			JunctionTreeAlgorithm own = new JunctionTreeAlgorithm((ProbabilisticNetwork) window.getSingleEntityNetwork());
			own.run();
			enterAll(window);
			own.propagate();
			float[] before = beliefs(window);
			window.getController().setInferenceAlgorithm(own);
			window.changeToPNCompilationPane();
			assertArrayEquals(before, beliefs(window), 0);
			window.getController().setInferenceAlgorithm(new EqualWeightHeuristicsJunctionTreeAlgorithm());
			assertArrayEquals(before, beliefs(window), 1e-4f);
			window.getController().setInferenceAlgorithm(soft());
			assertFalse(in(window, "Effect").hasEvidence());
		});
		EdtTestSupport.runOnEdt(() -> assertEquals("the likelihoods were taken back", 1, messages.size()));
	}

	/** It can't compile the network: the window goes back to edit mode, and doesn't show the numbers of the other algorithm. */
	@Test
	public void noNumbersIfItCannotCompile() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = compiled(new JunctionTreeAlgorithm());
			enterAll(window);
			window.getController().propagate();
			JunctionTreeAlgorithm broken = new JunctionTreeAlgorithm() {
				@Override
				public void run() {
					throw new IllegalStateException("not this network");
				}
			};
			window.getController().setInferenceAlgorithm(broken);
			assertEquals(Collections.singletonList("not this network"), messages);
			assertFalse(window.isCompiled());
			assertTrue(window.getNetWindowEdition().isVisible());
			assertEquals("no added node stays", 4, window.getSingleEntityNetwork().getNodeCount());
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm());
			assertTrue("and it goes on", window.getController().compileNetwork());
		});
	}

	/** It can't calculate this evidence: its message comes, and the window shows its numbers without the evidence. */
	@Test
	public void noOldNumbersIfItRefusesTheEvidence() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			NetworkWindow window = compiled(new JunctionTreeAlgorithm());
			enterAll(window);
			window.getController().propagate();
			assertTrue(Math.abs(in(window, "Cause").getMarginalAt(0) - .2f) > .1f);
			window.getController().setInferenceAlgorithm(new JunctionTreeAlgorithm() {
				@Override
				public void propagate() {
					throw new IllegalStateException("not this evidence");
				}
			});
			assertEquals(Collections.singletonList("not this evidence"), messages);
			assertTrue(window.isCompiled());
			assertEquals(.2f, in(window, "Cause").getMarginalAt(0), 1e-4f);
			assertShown(window);
		});
	}
}
