package unbbayes.gui;

import static org.junit.Assert.assertEquals;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.SwingUtilities;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/**
 * The compilation pane's "remove evidence" (of the selected node) and "reset beliefs"
 * must remove the virtual nodes that likelihood evidence adds to the network (issue #142).
 */
public class LikelihoodEvidenceRetractGuiTest {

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
}
