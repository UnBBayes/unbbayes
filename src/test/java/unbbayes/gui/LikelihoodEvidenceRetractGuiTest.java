package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;

/**
 * The compilation pane's "remove evidence" (of the selected node) and "reset beliefs"
 * must remove the virtual nodes that likelihood evidence adds to the network (issue #142).
 */
public class LikelihoodEvidenceRetractGuiTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private static ProbabilisticNetwork loadAsia() throws Exception {
		File asia = new File(LikelihoodEvidenceRetractGuiTest.class.getResource("/testCases/asia.net").toURI());
		return (ProbabilisticNetwork) new NetIO().load(asia);
	}

	private static List<String> names(ProbabilisticNetwork net) {
		List<String> names = new ArrayList<String>();
		for (Node node : net.getNodes()) {
			names.add(node.getName());
		}
		return names;
	}

	private static Map<String, float[]> marginals(ProbabilisticNetwork net, List<String> names) {
		Map<String, float[]> marginals = new LinkedHashMap<String, float[]>();
		for (String name : names) {
			TreeVariable node = (TreeVariable) net.getNode(name);
			float[] values = new float[node.getStatesSize()];
			for (int i = 0; i < values.length; i++) {
				values[i] = node.getMarginalAt(i);
			}
			marginals.put(name, values);
		}
		return marginals;
	}

	private static void assertSameMarginals(String message, Map<String, float[]> expected,
			Map<String, float[]> actual) {
		assertEquals(message, expected.keySet(), actual.keySet());
		for (String name : expected.keySet()) {
			for (int i = 0; i < expected.get(name).length; i++) {
				assertEquals(message + " (" + name + "[" + i + "])", expected.get(name)[i], actual.get(name)[i],
						1e-5f);
			}
		}
	}

	/** Runs the given code in the event dispatch thread, rethrowing its failure. */
	private static void onEdt(final ThrowingRunnable code) throws Throwable {
		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(new Runnable() {
			public void run() {
				try {
					code.run();
				} catch (Throwable t) {
					failure.set(t);
				}
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
	}

	/**
	 * Runs code that opens a message window, and closes the window as soon as it shows. Call it on the event dispatch
	 * thread: the timer runs while the message window waits.
	 * @return the text of the message, or null if there was none.
	 */
	private static String messageOf(Runnable code) {
		final AtomicReference<String> message = new AtomicReference<String>();
		Timer timer = new Timer(50, new ActionListener() {
			public void actionPerformed(ActionEvent event) {
				for (Window window : Window.getWindows()) {
					if (window instanceof JDialog && window.isShowing()
							&& ((JDialog) window).getContentPane().getComponentCount() > 0
							&& ((JDialog) window).getContentPane().getComponent(0) instanceof JOptionPane) {
						message.set(String.valueOf(((JOptionPane) ((JDialog) window).getContentPane().getComponent(0)).getMessage()));
						window.dispose();
					}
				}
			}
		});
		timer.start();
		try {
			code.run();
		} finally {
			timer.stop();
		}
		return message.get();
	}

	private interface ThrowingRunnable {
		void run() throws Exception;
	}

	/**
	 * Compiles asia in a window, enters likelihood evidence on X and a finding on A, then
	 * removes the evidence of X as the "remove evidence" button does.
	 */
	@Test
	public void removeEvidenceOfLikelihoodNodeRemovesItsVirtualNode() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = loadAsia();
		final List<String> originalNames = names(net);
		final AtomicReference<Map<String, float[]>> afterRemove = new AtomicReference<Map<String, float[]>>();
		onEdt(new ThrowingRunnable() {
			public void run() throws Exception {
				NetworkWindow window = new NetworkWindow(net);
				try {
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					((TreeVariable) net.getNode("X")).addLikeliHood(new float[] { 0.8f, 0.2f });
					window.getController().propagate();
					((TreeVariable) net.getNode("A")).addFinding(0);
					window.getController().propagate();

					window.getController().removeEvidence(net.getNode("X"));
					assertEquals("nodes after removing the evidence of X", originalNames, names(net));
					afterRemove.set(marginals(net, originalNames));

					window.getController().initialize();
					assertEquals("nodes after reset beliefs", originalNames, names(net));
				} finally {
					window.dispose();
				}
			}
		});

		// reference: only the finding on A
		ProbabilisticNetwork reference = loadAsia();
		unbbayes.prs.bn.JunctionTreeAlgorithm algorithm = new unbbayes.prs.bn.JunctionTreeAlgorithm(reference);
		algorithm.run();
		((TreeVariable) reference.getNode("A")).addFinding(0);
		algorithm.propagate();
		assertSameMarginals("posteriors after removing the evidence of X", marginals(reference, originalNames),
				afterRemove.get());
	}

	/** "Reset beliefs" after a likelihood query leaves the original nodes only. */
	@Test
	public void resetBeliefsRemovesVirtualNodes() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = loadAsia();
		final List<String> originalNames = names(net);
		onEdt(new ThrowingRunnable() {
			public void run() throws Exception {
				NetworkWindow window = new NetworkWindow(net);
				try {
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					for (int i = 0; i < 3; i++) {
						((TreeVariable) net.getNode("X")).addLikeliHood(new float[] { 0.8f, 0.2f });
						window.getController().propagate();
						window.getController().initialize();
						assertEquals("nodes after reset beliefs " + (i + 1), originalNames, names(net));
					}
				} finally {
					window.dispose();
				}
			}
		});
	}

	/**
	 * In an influence diagram a likelihood stays what it is when another finding is entered later (#3049). It turned
	 * into certainty in the first state.
	 */
	@Test
	public void likelihoodInInfluenceDiagramSurvivesAnotherPropagation() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO()
				.load(new File("examples/bn/net/oil-wildcatter.net"));
		onEdt(new ThrowingRunnable() {
			public void run() throws Exception {
				NetworkWindow window = new NetworkWindow(net);
				try {
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					TreeVariable oil = (TreeVariable) net.getNode("Oil");
					oil.addLikeliHood(new float[] { .8f, .5f, .2f });
					window.getController().propagate();
					window.getController().propagate();
					((TreeVariable) net.getNode("Test")).addFinding(0);
					window.getController().propagate();
					assertEquals(.67797f, oil.getMarginalAt(0), 1e-4f);
					assertEquals(.17797f, ((TreeVariable) net.getNode("Seismic")).getMarginalAt(0), 1e-4f);
				} finally {
					window.dispose();
				}
			}
		});
	}

	/**
	 * The steps of #2923: an observation that contradicts the ones before is entered and then removed. The numbers must
	 * be the ones from before it; they were those for "not lung cancer".
	 */
	@Test
	public void removingAContradictingObservationRestoresTheNumbers() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = loadAsia();
		final List<String> names = names(net);
		onEdt(new ThrowingRunnable() {
			public void run() throws Exception {
				final NetworkWindow window = new NetworkWindow(net);
				try {
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					((TreeVariable) net.getNode("L")).addFinding(0);
					window.getController().propagate();
					Map<String, float[]> before = marginals(net, names);
					// E is "tuberculosis or cancer", so E = no is impossible now
					((TreeVariable) net.getNode("E")).addFinding(1);
					String message = messageOf(new Runnable() {
						public void run() {
							window.getController().propagate();
						}
					});
					ResourceBundle texts = unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.bn.resources.BnResources.class.getName());
					assertEquals("the window says why there is no answer, and what the bars show",
							texts.getString("impossibleEvidence") + "\n" + texts.getString("numbersWithoutFindings"), message);
					assertEquals("the window keeps saying it", texts.getString("statusWithoutFindings"), window.getStatus().getText());
					assertEquals("the finding of L stays", 0, ((TreeVariable) net.getNode("L")).getEvidence());
					assertEquals("the finding of E stays", 1, ((TreeVariable) net.getNode("E")).getEvidence());
					window.getController().removeEvidence(net.getNode("E"));
					assertSameMarginals("after removing E", before, marginals(net, names));
					assertNotEquals("the numbers include the findings again", texts.getString("statusWithoutFindings"), window.getStatus().getText());
				} finally {
					window.dispose();
				}
			}
		});
	}

	/**
	 * After findings that can't all be true, the user switches to an algorithm that doesn't use the junction tree, and
	 * enters possible ones. The window must not show the message of the last propagation again, nor replace the numbers.
	 */
	@Test
	public void anotherAlgorithmDoesNotGetTheMessage() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		final ProbabilisticNetwork net = loadAsia();
		onEdt(new ThrowingRunnable() {
			public void run() throws Exception {
				final NetworkWindow window = new NetworkWindow(net);
				final Runnable propagate = new Runnable() {
					public void run() {
						window.getController().propagate();
					}
				};
				try {
					if (!window.getController().compileNetwork()) {
						throw new IllegalStateException("Could not compile " + net);
					}
					window.changeToPNCompilationPane();
					final TreeVariable lung = (TreeVariable) net.getNode("L");
					lung.addFinding(0);
					((TreeVariable) net.getNode("E")).addFinding(1);
					assertNotNull("the junction tree says that they can't all be true", messageOf(propagate));

					window.getController().setInferenceAlgorithm(new AbstractInferenceAlgorithm() {
						{
							setNetwork(net);
						}

						public void run() {
						}

						public void reset() {
						}

						/** Stands for the sampling plug-ins: writes its numbers and leaves the junction tree alone. */
						public void propagate() {
							((TreeVariable) net.getNode("X")).setMarginalAt(0, .98f);
						}

						public String getName() {
							return "sampling";
						}

						public String getDescription() {
							return "sampling";
						}
					});
					((TreeVariable) net.getNode("E")).resetEvidence();
					lung.addFinding(0);
					assertNull("no message", messageOf(propagate));
					assertEquals("the algorithm's own number stays", .98f, ((TreeVariable) net.getNode("X")).getMarginalAt(0), 0f);
				} finally {
					window.dispose();
				}
			}
		});
	}
}
