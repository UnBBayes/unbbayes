package unbbayes.gui.option;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;

import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.gui.NetworkWindow;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.extension.bn.inference.InferenceAlgorithmOptionPanel;

/**
 * Another algorithm chosen in a compiled window calculates the network and its evidence at once (#4295). The numbers and messages
 * have to be those of a window that was compiled with it from the start.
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
			expected = compiled(second.get(), expectedMessages);
			boolean stays = before == expected.getController().getInferenceAlgorithm().takesNewProbabilities();
			enter(expected, uncertain && stays);
			assertEquals(pair, expectedMessages, messages);
			assertEquals(pair, wanted.getInferenceAlgorithm(), window.getController().getInferenceAlgorithm());
			for (String name : NAMES) {
				for (int state = 0; state < 2; state++) {
					assertEquals(pair + ", " + name, in(expected, name).getMarginalAt(state), in(window, name).getMarginalAt(state), delta);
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
		all.put("sampler: Gibbs", GibbsSamplingOptionPanel::new);
		for (Map.Entry<String, Supplier<InferenceAlgorithmOptionPanel>> first : all.entrySet()) {
			for (Map.Entry<String, Supplier<InferenceAlgorithmOptionPanel>> second : all.entrySet()) {
				check(first.getKey() + " > " + second.getKey(), first.getValue(), second.getValue(), uncertain,
						second.getKey().startsWith("sampler") ? .04 : 1e-4);
			}
		}
	}

	@Test
	public void statesStay() throws Throwable {
		onEdt(() -> checkAll(false));
	}

	@Test
	public void uncertainEvidenceStaysIfItMeansTheSame() throws Throwable {
		onEdt(() -> checkAll(true));
	}

	private interface Check {
		void run() throws Exception;
	}

	private static void onEdt(Check check) throws Throwable {
		Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				check.run();
			} catch (Throwable t) {
				failure[0] = t;
			}
		});
		if (failure[0] != null) {
			throw failure[0];
		}
	}
}
