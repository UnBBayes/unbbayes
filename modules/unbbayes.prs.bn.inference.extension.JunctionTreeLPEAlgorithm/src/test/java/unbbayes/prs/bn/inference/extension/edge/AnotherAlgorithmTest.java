package unbbayes.prs.bn.inference.extension.edge;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.option.LikelihoodWeightingOptionPanel;
import unbbayes.gui.option.extension.AutomaticAbsortionJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.IncrementalJunctionTreeOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeLPEOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeMAPOptionPanel;
import unbbayes.gui.option.extension.JunctionTreeMPEOptionPanel;
import unbbayes.gui.option.extension.edge.BayesFactorEdgeStrengthOptionPanel;
import unbbayes.gui.option.extension.edge.MutualInfoEdgeStrengthOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * Another algorithm chosen in a compiled window calculates the network and its evidence at once (#4295). The numbers and messages
 * have to be those of a window that was compiled with it from the start. Two algorithms of the plug-in aren't here, because they don't
 * work in a window at all: the LPE's complement calls itself for ever, and the options for assets can't be made.
 */
public class AnotherAlgorithmTest {

	private static final String[] NAMES = { "Cause", "Effect", "Other", "Last" };

	private static ProbabilisticNode add(ProbabilisticNetwork net, String name) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		return node;
	}

	private static NetworkWindow open(List<String> messages) throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("net");
		ProbabilisticNode cause = add(net, "Cause");
		cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
		float[][] tables = { { .9f, .1f, .3f, .7f }, { .6f, .4f, .2f, .8f }, { .5f, .5f, .1f, .9f } };
		for (int i = 0; i < tables.length; i++) {
			ProbabilisticNode child = add(net, NAMES[i + 1]);
			net.addEdge(new Edge(cause, child));
			child.getProbabilityFunction().setValues(tables[i]);
		}
		NetworkWindow window = new NetworkWindow(net);
		window.getController().getSENController().setErrorReporter(new SENController.ErrorReporter() {
			@Override
			public void showError(String title, String message) {
				messages.add(message);
			}

			@Override
			public void showInformation(String title, String message) {
				// evidence taken back: the test looks at the numbers
			}
		});
		return window;
	}

	/** As OK in the options does. */
	private static void choose(NetworkWindow window, InferenceAlgorithmOptionPanel options) {
		options.setMediator(window.getController());
		options.commitChanges();
		window.getController().setInferenceAlgorithm(options.getInferenceAlgorithm());
	}

	private static NetworkWindow compiled(InferenceAlgorithmOptionPanel options, List<String> messages) throws Exception {
		NetworkWindow window = open(messages);
		choose(window, options);
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
		return window;
	}

	private static TreeVariable in(NetworkWindow window, String name) {
		return (TreeVariable) window.getSingleEntityNetwork().getNode(name);
	}

	private static void enter(NetworkWindow window, boolean uncertain) {
		in(window, "Last").addFinding(0);
		in(window, "Other").addFinding(1, true);
		if (uncertain) {
			in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
		}
		window.getController().propagate();
	}

	private static InferenceAlgorithmOptionPanel junctionTree(boolean soft) {
		JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
		options.getUseSoftEvidenceCheckBox().setSelected(soft);
		return options;
	}

	private static void check(String pair, Supplier<InferenceAlgorithmOptionPanel> first, Supplier<InferenceAlgorithmOptionPanel> second,
			boolean uncertain, double delta) throws Exception {
		List<String> expectedMessages = new ArrayList<String>(), messages = new ArrayList<String>();
		NetworkWindow window = compiled(first.get(), new ArrayList<String>());
		NetworkWindow expected = null;
		try {
			boolean before = window.getController().getInferenceAlgorithm().takesNewProbabilities();
			enter(window, uncertain);
			window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message));
			InferenceAlgorithmOptionPanel wanted = second.get();
			choose(window, wanted);
			if (second.get() instanceof AutomaticAbsortionJunctionTreeOptionPanel) { // it deletes nodes, but only on Propagate
				for (String name : NAMES) {
					assertTrue(pair, in(window, name) != null);
				}
				assertTrue(pair, in(window, "Last").hasEvidence());
				window.getController().propagate();
			}
			expected = compiled(second.get(), expectedMessages);
			boolean stays = before == expected.getController().getInferenceAlgorithm().takesNewProbabilities();
			enter(expected, uncertain && stays);
			assertEquals(pair, expectedMessages, messages);
			assertEquals(pair, wanted.getInferenceAlgorithm(), window.getController().getInferenceAlgorithm());
			for (String name : NAMES) {
				assertEquals(pair, in(expected, name) == null, in(window, name) == null);
				for (int state = 0; state < 2 && in(window, name) != null; state++) { // absorption takes out nodes with a finding
					assertEquals(pair + ", " + name, in(expected, name).getMarginalAt(state), in(window, name).getMarginalAt(state), delta);
				}
			}
			if (!pair.endsWith("mutual information") && !pair.endsWith("Bayes factor") && !pair.endsWith("absorption")) {
				for (Edge edge : window.getSingleEntityNetwork().getEdges()) { // both strengths change arcs while they show
					if (Arrays.asList(NAMES).contains(edge.getDestinationNode().getName())) { // not a node added for evidence
						assertEquals(pair, "Cause", edge.getOriginNode().getName());
					}
				}
			}
			assertEquals(pair, expected.getSingleEntityNetwork().getNodeCount(), window.getSingleEntityNetwork().getNodeCount());
		} finally {
			window.dispose();
			if (expected != null) {
				expected.dispose();
			}
		}
	}

	/** Each after each other one, and after itself. */
	private static void checkAll(boolean uncertain) throws Exception {
		Map<String, Supplier<InferenceAlgorithmOptionPanel>> all = new LinkedHashMap<String, Supplier<InferenceAlgorithmOptionPanel>>();
		all.put("junction tree", () -> junctionTree(false));
		all.put("junction tree, soft evidence", () -> junctionTree(true));
		all.put("MAP", JunctionTreeMAPOptionPanel::new);
		all.put("MPE", JunctionTreeMPEOptionPanel::new);
		all.put("LPE", JunctionTreeLPEOptionPanel::new);
		all.put("incremental", IncrementalJunctionTreeOptionPanel::new);
		all.put("absorption", AutomaticAbsortionJunctionTreeOptionPanel::new);
		all.put("mutual information", MutualInfoEdgeStrengthOptionPanel::new);
		all.put("Bayes factor", BayesFactorEdgeStrengthOptionPanel::new);
		all.put("sampler: likelihood weighting", LikelihoodWeightingOptionPanel::new);
		for (Map.Entry<String, Supplier<InferenceAlgorithmOptionPanel>> first : all.entrySet()) {
			if (first.getKey().equals("absorption")) {
				continue; // it changes the network: see the last test
			}
			for (Map.Entry<String, Supplier<InferenceAlgorithmOptionPanel>> second : all.entrySet()) {
				check(first.getKey() + " > " + second.getKey(), first.getValue(), second.getValue(), uncertain,
						second.getKey().startsWith("sampler") ? .04 : 1e-4);
			}
		}
	}

	@Test
	public void statesStay() throws Throwable {
		OnEdt.run(() -> checkAll(false));
	}

	@Test
	public void uncertainEvidenceStaysIfItMeansTheSame() throws Throwable {
		OnEdt.run(() -> checkAll(true));
	}

	/** The evidence waits for Propagate, and still counts for an algorithm that is chosen next. */
	@Test
	public void absorptionWaitsForPropagate() throws Throwable {
		OnEdt.run(() -> {
			NetworkWindow window = compiled(junctionTree(true), new ArrayList<String>());
			try {
				enter(window, true);
				double cause = in(window, "Cause").getMarginalAt(0), effect = in(window, "Effect").getMarginalAt(0);
				choose(window, new AutomaticAbsortionJunctionTreeOptionPanel());
				assertTrue("it calculated nothing yet", Math.abs(cause - in(window, "Cause").getMarginalAt(0)) > .1);
				choose(window, junctionTree(true));
				assertEquals(cause, in(window, "Cause").getMarginalAt(0), 1e-4);
				assertEquals(effect, in(window, "Effect").getMarginalAt(0), 1e-4);
			} finally {
				window.dispose();
			}
		});
	}

	/** To enter both, the window would propagate in between, and absorption writes uncertain evidence into the tables for good. */
	@Test
	public void absorptionChangesNoTableWhenItIsChosen() throws Throwable {
		List<String> messages = new ArrayList<String>();
		for (boolean negative : new boolean[] { false, true }) {
			OnEdt.run(() -> {
				NetworkWindow window = compiled(junctionTree(true), new ArrayList<String>());
				try {
					List<float[]> before = tables(window);
					in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
					in(window, "Other").addLikeliHood(new float[] { .4f, .6f });
					window.getController().propagate();
					in(window, "Effect").addFinding(0, negative);
					window.getController().getSENController().setErrorReporter((title, message) -> messages.add(message.replace('\n', ' ')));
					choose(window, new AutomaticAbsortionJunctionTreeOptionPanel());
					List<float[]> after = tables(window);
					for (int i = 0; i < NAMES.length; i++) {
						assertArrayEquals(NAMES[i], before.get(i), after.get(i), 0);
					}
					assertEquals(0, in(window, "Effect").getEvidence());
					assertEquals(negative, in(window, "Effect").isNegativeFinding());
					assertTrue("the evidence of the other node waits", in(window, "Other").hasLikelihood());
				} finally {
					window.dispose();
				}
			});
		}
		OnEdt.run(() -> { // the messages come after what was queued before
			assertEquals(messages.toString(), 2, messages.size());
			for (String message : messages) {
				assertTrue(message, message.contains("Effect") && !message.contains("Other"));
			}
		});
	}

	private static List<float[]> tables(NetworkWindow window) {
		List<float[]> all = new ArrayList<float[]>();
		for (String name : NAMES) {
			PotentialTable table = (PotentialTable) ((ProbabilisticNode) in(window, name)).getProbabilityFunction();
			float[] values = new float[table.tableSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = table.getValue(i);
			}
			all.add(values);
		}
		return all;
	}

	/** Absorption writes its evidence into the network, so there is nothing to enter again, and the beliefs stay. */
	@Test
	public void afterAbsorption() throws Throwable {
		OnEdt.run(() -> {
			for (boolean soft : new boolean[] { true, false }) {
				NetworkWindow window = compiled(new AutomaticAbsortionJunctionTreeOptionPanel(), new ArrayList<String>());
				try {
					in(window, "Last").addFinding(0);
					in(window, "Effect").addLikeliHood(new float[] { .7f, .3f });
					window.getController().propagate();
					double cause = in(window, "Cause").getMarginalAt(0), other = in(window, "Other").getMarginalAt(0);
					assertTrue("the evidence counts", Math.abs(cause - .2) > .1);
					double effect = in(window, "Effect").getMarginalAt(0);
					choose(window, junctionTree(soft));
					assertEquals(cause, in(window, "Cause").getMarginalAt(0), 1e-4);
					assertEquals(other, in(window, "Other").getMarginalAt(0), 1e-4);
					assertEquals(effect, in(window, "Effect").getMarginalAt(0), 1e-4);
				} finally {
					window.dispose();
				}
			}
		});
	}
}
