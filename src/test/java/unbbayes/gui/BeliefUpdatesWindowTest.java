package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.beans.PropertyVetoException;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JDialog;
import javax.swing.JLayeredPane;
import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.gui.util.SwingThreads;
import unbbayes.io.NetIO;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;

/** The network window while the beliefs are updated in the background (#2988). */
public class BeliefUpdatesWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	private NetworkWindow window;

	@Before
	public void openAsia() throws Throwable {
		Assume.assumeFalse("Needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(() -> window = new NetworkWindow(
				(ProbabilisticNetwork) new NetIO().load(new File("examples/bn/net/asia.net"))));
	}

	@After
	public void close() throws Throwable {
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	@Test
	public void theWindowTakesNoInputDuringAnUpdate() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			int layers = window.getLayeredPane().getComponentCountInLayer(JLayeredPane.MODAL_LAYER);
			window.setUpdating(true);
			assertTrue("nothing else may start", window.isCompiling());
			assertEquals("a layer takes the input", layers + 1,
					window.getLayeredPane().getComponentCountInLayer(JLayeredPane.MODAL_LAYER));
			assertFalse(window.getNetWindowEdition().getBtnCompile().isEnabled());
			try {
				window.setCompiling(true);
				fail("it can't be compiled");
			} catch (IllegalStateException expected) {
				assertTrue(window.isCompiling());
			}

			window.setUpdating(false);
			assertFalse(window.isCompiling());
			assertEquals(layers, window.getLayeredPane().getComponentCountInLayer(JLayeredPane.MODAL_LAYER));
			assertTrue(window.getNetWindowEdition().getBtnCompile().isEnabled());
			assertFalse(window.hasUnsavedChanges());
		});
	}

	/** As while it compiles, it is refused with a message. */
	@Test
	public void theWindowCannotBeClosedDuringAnUpdate() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			window.setUpdating(true);
			try {
				window.setClosed(true);
				fail("it can't be closed");
			} catch (PropertyVetoException expected) {
				assertFalse(window.isClosed());
			}
		});
		int messages = 0;
		long deadline = System.currentTimeMillis() + 60000;
		while (messages == 0) {
			assertTrue("the message", System.currentTimeMillis() < deadline);
			messages = SwingThreads.callAndWait(() -> {
				int closed = 0;
				for (Window each : Window.getWindows()) {
					if (each instanceof JDialog && each.isShowing()) {
						each.dispose();
						closed++;
					}
				}
				return closed;
			});
			Thread.sleep(5);
		}
		EdtTestSupport.runOnEdt(() -> {
			window.setUpdating(false);
			window.setClosed(true);
			assertTrue(window.isClosed());
		});
	}

	/** The status label is Swing, so an update must set it on the event dispatch thread. */
	@Test
	public void theStatusLineIsWrittenOnTheInterfaceThread() throws Throwable {
		List<String> wrong = Collections.synchronizedList(new ArrayList<String>());
		BeliefUpdates[] updates = new BeliefUpdates[1];
		TreeVariable[] node = new TreeVariable[1];
		EdtTestSupport.runOnEdt(() -> {
			JunctionTreeOptionPanel options = new JunctionTreeOptionPanel(); // as the options dialog selects it
			options.setMediator(window.getController());
			window.getController().setInferenceAlgorithm(options.getInferenceAlgorithm());
			assertTrue(window.getController().compileNetwork());
			window.getStatus().addPropertyChangeListener("text", e -> {
				if (!SwingUtilities.isEventDispatchThread()) {
					wrong.add(String.valueOf(e.getNewValue()));
				}
			});
			updates[0] = new BeliefUpdates(window.getSingleEntityNetwork(),
					() -> window.getController().getInferenceAlgorithm(), new Quiet());
			updates[0].compiled(1);
			node[0] = (TreeVariable) window.getSingleEntityNetwork().getNode("A");
			assertTrue(updates[0].observe(node[0], Observation.is(0)));
		});
		long deadline = System.currentTimeMillis() + 60000;
		while (SwingThreads.callAndWait(updates[0]::isRunning)) {
			assertTrue(System.currentTimeMillis() < deadline);
			Thread.sleep(5);
		}
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			assertTrue(window.getStatus().getText(), window.getStatus().getText().startsWith(
					unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.controller.resources.ControllerResources.class.getName())
							.getString("statusEvidenceProbabilistic") + "1.0"));
			assertEquals(1, updates[0].getBeliefs(node[0])[0], 1e-6);
		});
		assertEquals(Arrays.asList(), wrong);
	}

	private static class Quiet implements BeliefUpdates.Window {
		public void setClosedToInput(boolean closed) {
		}

		public void showWait(BeliefUpdates.Wait wait) {
		}

		public void beliefsChanged() {
		}

		public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
			throw new AssertionError(why);
		}

		public void failed(Throwable why) {
			throw new AssertionError(why);
		}
	}
}
