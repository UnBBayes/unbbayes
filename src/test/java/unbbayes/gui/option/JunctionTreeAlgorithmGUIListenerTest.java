package unbbayes.gui.option;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.Collections;
import java.util.List;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.controller.NetworkController;
import unbbayes.controller.resources.ControllerResources;
import unbbayes.util.ResourceController;
import unbbayes.gui.NetworkWindow;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.hybridbn.GaussianMixture;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * Tests {@link JunctionTreeAlgorithmGUIListener}, which holds the GUI code
 * moved out of {@link JunctionTreeAlgorithm} (issue #40).
 */
public class JunctionTreeAlgorithmGUIListenerTest {

	private static String text(String key) {
		return ResourceController.newInstance().getBundle(ControllerResources.class.getName()).getString(key);
	}

	/**
	 * A junction tree that no option panel made has no window of its own: the controller that compiles it gives its window
	 * to the listener (#54). Needs a display.
	 */
	@Test
	public void testCompileGivesTheWindow() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());

		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/testCases/asia.net").toURI()));
		NetworkWindow window = new NetworkWindow(net);
		try {
			NetworkController controller = window.getController();
			JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
			JunctionTreeAlgorithmGUIListener.install(algorithm, () -> null); // one that knows no window yet
			controller.setInferenceAlgorithm(algorithm);
			window.getContentPane().remove(window.getNetWindowCompilation());

			assertTrue("Compilation failed", controller.compileNetwork());
			assertTrue("Compilation pane was not re-added to the window",
					window.getContentPane().getComponentZOrder(window.getNetWindowCompilation()) >= 0);
			assertEquals(1, countGUIListeners(algorithm));
			((TreeVariable) algorithm.getNet().getNode("A")).addFinding(0);
			algorithm.propagate();
			assertTrue(window.getStatus().getText(), window.getStatus().getText().startsWith(text("statusEvidenceProbabilistic")));
		} finally {
			window.dispose();
		}
	}

	/**
	 * @return how many {@link JunctionTreeAlgorithmGUIListener} are registered in the algorithm.
	 */
	private static int countGUIListeners(JunctionTreeAlgorithm algorithm) {
		int count = 0;
		for (IInferenceAlgorithmListener listener : algorithm.getInferenceAlgorithmListeners()) {
			if (listener instanceof JunctionTreeAlgorithmGUIListener) {
				count++;
			}
		}
		return count;
	}

	/**
	 * The listener is installed once, as the first listener, only on junction tree algorithms,
	 * even if the algorithm's listener list is unmodifiable.
	 */
	@Test
	public void testInstall() {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		int listenersBefore = algorithm.getInferenceAlgorithmListeners().size();

		assertTrue(JunctionTreeAlgorithmGUIListener.install(algorithm, () -> null));
		assertFalse("Second install adds nothing", JunctionTreeAlgorithmGUIListener.install(algorithm, () -> null));
		assertEquals(1, countGUIListeners(algorithm));
		assertEquals(listenersBefore + 1, algorithm.getInferenceAlgorithmListeners().size());
		// must be the first one, because the former inline code ran before any listener
		assertTrue(algorithm.getInferenceAlgorithmListeners().get(0) instanceof JunctionTreeAlgorithmGUIListener);

		// unmodifiable list
		JunctionTreeAlgorithm algorithm2 = new JunctionTreeAlgorithm();
		algorithm2.setInferenceAlgorithmListeners(Collections.<IInferenceAlgorithmListener>emptyList());
		assertTrue(JunctionTreeAlgorithmGUIListener.install(algorithm2, () -> null));
		assertEquals(1, countGUIListeners(algorithm2));

		// other algorithms and null are ignored
		assertFalse(JunctionTreeAlgorithmGUIListener.install(new GaussianMixture(), () -> null));
		assertFalse(JunctionTreeAlgorithmGUIListener.install(null, () -> null));
	}

	/**
	 * With no window, the listener must do nothing, so that the algorithm
	 * can run headless even if the listener was registered.
	 */
	@Test
	public void testNoMediatorIsNoOp() throws Exception {
		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/testCases/asia.net").toURI()));
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm(net);
		JunctionTreeAlgorithmGUIListener.install(algorithm, () -> null);
		algorithm.run();
		((TreeVariable) net.getNode("A")).addFinding(0);
		algorithm.propagate();
		algorithm.reset();
	}

	/**
	 * When the algorithm is configured from the GUI (option panel with mediator),
	 * compiling must (re)add the compilation pane to the window, and propagating/resetting
	 * must update the status label, as {@link JunctionTreeAlgorithm} used to do. Needs a display.
	 */
	@Test
	public void testGuiUpdatesWithMediator() throws Exception {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());

		ProbabilisticNetwork net = (ProbabilisticNetwork) new NetIO().load(
				new File(getClass().getResource("/testCases/asia.net").toURI()));
		NetworkWindow window = new NetworkWindow(net);
		try {
			NetworkController controller = window.getController();

			// select the junction tree algorithm the same way the "global options" dialog does
			JunctionTreeOptionPanel panel = new JunctionTreeOptionPanel();
			panel.setMediator(controller);
			JunctionTreeAlgorithm algorithm = (JunctionTreeAlgorithm) panel.getInferenceAlgorithm();
			assertEquals("setMediator must register the GUI listener", 1, countGUIListeners(algorithm));
			controller.setInferenceAlgorithm(algorithm);

			// simulate another algorithm plug-in having removed the compilation pane
			window.getContentPane().remove(window.getNetWindowCompilation());
			assertTrue(window.getContentPane().getComponentZOrder(window.getNetWindowCompilation()) < 0);

			assertTrue("Compilation failed", controller.compileNetwork());
			assertTrue("Compilation pane was not re-added to the window",
					window.getContentPane().getComponentZOrder(window.getNetWindowCompilation()) >= 0);
			window.changeToPNCompilationPane();

			// propagation updates the status label with the probability of evidence
			((TreeVariable) algorithm.getNet().getNode("A")).addFinding(0);
			algorithm.propagate();
			String text = window.getStatus().getText();
			assertNotNull(text);
			assertTrue("Unexpected status after propagation: " + text, text.startsWith(
					text("statusEvidenceProbabilistic")));

			// reset sets the status to "ready"
			algorithm.reset();
			assertEquals(text("statusReady"), window.getStatus().getText());

			// the listener is registered only once, even after several compilations
			assertTrue(controller.compileNetwork());
			List<IInferenceAlgorithmListener> listeners = algorithm.getInferenceAlgorithmListeners();
			assertEquals(1, countGUIListeners(algorithm));
			assertTrue("it is the first one", listeners.get(0) instanceof JunctionTreeAlgorithmGUIListener);
		} finally {
			window.dispose();
		}
	}

	/** The status line shows a probability too small for a float from its logarithm, and others as before (#2916). */
	@Test
	public void testPercentText() {
		assertEquals("50.0%", JunctionTreeAlgorithmGUIListener.percentText(0.5f, Math.log(0.5)));
		assertEquals("0.0%", JunctionTreeAlgorithmGUIListener.percentText(0f, Double.NEGATIVE_INFINITY));
		assertEquals("1.29E-60%", JunctionTreeAlgorithmGUIListener.percentText(0f, Math.log(1.29) - 62 * Math.log(10)));
		assertEquals("2.00E-998%", JunctionTreeAlgorithmGUIListener.percentText(0f, Math.log(2) - 1000 * Math.log(10)));
	}
}
