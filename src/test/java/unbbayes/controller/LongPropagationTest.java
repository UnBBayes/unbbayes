package unbbayes.controller;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.CancellationException;

import javax.imageio.ImageIO;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithmListener;

/**
 * The window with new probabilities on several nodes (#3494): the texts, and the dialog with <i>Cancel</i>. With
 * <code>-Dlong.propagation.pictures=folder</code> it also paints what it shows into that folder.
 */
public class LongPropagationTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final unbbayes.gui.WindowTimeLimit windowLimit = new unbbayes.gui.WindowTimeLimit();

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("Fit");
	private ProbabilisticNode a, b;

	@Before
	public void needsADisplay() {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
	}

	private ProbabilisticNode node(String name, float[] table, ProbabilisticNode... parents) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		net.addNode(node);
		for (ProbabilisticNode parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		node.getProbabilityFunction().setValues(table);
		return node;
	}

	/** A → B; B's table given A. */
	private void network(float... table) throws Exception {
		a = node("A", new float[] { .5f, .5f });
		b = node("B", table, a);
	}

	private interface Step {
		void run(NetworkWindow window, JunctionTreeAlgorithm algorithm) throws Exception;
	}

	private void inAWindow(Step step) throws Throwable {
		Throwable[] failure = new Throwable[1];
		SwingUtilities.invokeAndWait(() -> {
			NetworkWindow window = new NetworkWindow(net);
			try {
				// as the app does it: the status line needs the mediator
				JunctionTreeOptionPanel options = new JunctionTreeOptionPanel();
				options.setMediator(window.getController());
				JunctionTreeAlgorithm algorithm = (JunctionTreeAlgorithm) options.getInferenceAlgorithm();
				window.getController().setInferenceAlgorithm(algorithm);
				algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
				assertTrue(window.getController().compileNetwork());
				window.changeToPNCompilationPane();
				step.run(window, algorithm);
			} catch (Throwable e) {
				failure[0] = e;
			} finally {
				window.dispose();
			}
		});
		if (failure[0] != null) {
			throw failure[0];
		}
	}

	private static String text(Class<?> bundle, String key) {
		ResourceBundle texts = ResourceController.newInstance().getBundle(bundle.getName());
		return texts.getString(key);
	}

	private static void give(ProbabilisticNode node, double yes) {
		node.addLikeliHood(new float[] { (float) yes, (float) (1 - yes) });
	}

	/** Both nodes end on their numbers, and the status line has the probability of the other evidence: none, so 100%. */
	@Test
	public void bothNodesEndOnTheirNumbers() throws Throwable {
		network(.8f, .2f, .2f, .8f);
		inAWindow((window, algorithm) -> {
			give(a, .68);
			give(b, .8);
			assertTrue(algorithm.isFitOfSeveralNodes());
			window.getController().propagate();
			assertEquals(.68, a.getMarginalAt(0), 2e-5);
			assertEquals(.8, b.getMarginalAt(0), 2e-5);
			assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith("100.0%"));
			window.getController().removeEvidence(b);
			assertEquals(.68, a.getMarginalAt(0), 2e-5);
			assertFalse(algorithm.isFitOfSeveralNodes());
		});
	}

	/** B is yes whenever A is, and both get the same number: only just possible. */
	@Test
	public void onlyJustFit() throws Throwable {
		network(1, 0, .5f, .5f);
		inAWindow((window, algorithm) -> {
			give(a, .3);
			give(b, .3);
			window.getController().propagate();
			assertEquals(text(BnResources.class, "onlyJustFit"), window.getStatus().getText());
			paint(window.getStatus(), "only-just-fit");
			window.getController().removeEvidence(b);
			assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith("100.0%"));
		});
	}

	/** B is a copy of A. The message names both, and says what the bars show. */
	@Test
	public void refused() throws Throwable {
		network(1, 0, 0, 1);
		inAWindow((window, algorithm) -> {
			give(a, .6);
			give(b, .3);
			String[] message = new String[1];
			Timer closer = new Timer(50, e -> {
				for (JDialog dialog : dialogs()) {
					for (Component each : dialog.getContentPane().getComponents()) {
						if (each instanceof JOptionPane && dialog.isShowing()) {
							message[0] = String.valueOf(((JOptionPane) each).getMessage());
							paint(dialog.getRootPane(), "refused");
							dialog.dispose();
						}
					}
				}
			});
			closer.start();
			window.getController().propagate();
			closer.stop();
			assertEquals(text(BnResources.class, "noFit").replace("{0}", "A = yes 60%, B = yes 30%") + " " + text(BnResources.class, "noFitHint")
					+ "\n" + text(BnResources.class, "numbersWithoutFindings"), message[0]);
			assertEquals(text(BnResources.class, "statusWithoutFindings"), window.getStatus().getText());
			assertEquals(.5, a.getMarginalAt(0), 1e-6);
		});
	}

	private abstract static class BeforePropagation implements IInferenceAlgorithmListener {
		public void onBeforeRun(IInferenceAlgorithm algorithm) { }

		public void onAfterRun(IInferenceAlgorithm algorithm) { }

		public void onBeforeReset(IInferenceAlgorithm algorithm) { }

		public void onAfterReset(IInferenceAlgorithm algorithm) { }

		public void onAfterPropagate(IInferenceAlgorithm algorithm) { }
	}

	/** Holds the propagation until the dialog shows, then uses it. */
	private static void whenShown(JunctionTreeAlgorithm algorithm, java.util.function.Consumer<JDialog> use) {
		algorithm.addInferencceAlgorithmListener(new BeforePropagation() {
			public void onBeforePropagate(IInferenceAlgorithm same) {
				boolean[] isUsed = new boolean[1];
				for (int i = 0; i < 400 && !isUsed[0]; i++) {
					try {
						Thread.sleep(25);
						SwingUtilities.invokeAndWait(() -> {
							for (JDialog dialog : dialogs()) {
								if (dialog.isShowing() && !isUsed[0]) {
									isUsed[0] = true;
									use.accept(dialog);
								}
							}
						});
					} catch (Exception e) {
						throw new IllegalStateException(e);
					}
				}
			}
		});
	}

	@Test
	public void canceledInTheDialog() throws Throwable {
		network(.8f, .2f, .2f, .8f);
		inAWindow((window, algorithm) -> {
			give(a, .68);
			window.getController().propagate();
			float before = b.getMarginalAt(0);
			give(b, .8);
			JLabel[] label = new JLabel[1];
			String[] texts = new String[2];
			// first in the list, so that it waits before the listener that fits
			whenShown(algorithm, dialog -> {
				label[0] = find(dialog, JLabel.class);
				texts[0] = label[0].getText();
				paint(dialog.getRootPane(), "fitting");
				JButton cancel = find(dialog, JButton.class);
				assertEquals(text(ControllerResources.class, "cancel"), cancel.getText());
				cancel.doClick(0);
				texts[1] = label[0].getText();
				paint(dialog.getRootPane(), "stopping");
				assertFalse(cancel.isEnabled());
			});
			algorithm.getInferenceAlgorithmListeners().add(0,
					algorithm.getInferenceAlgorithmListeners().remove(algorithm.getInferenceAlgorithmListeners().size() - 1));
			try {
				LongPropagation.propagate(algorithm, window, 0);
				fail("it was canceled");
			} catch (CancellationException e) {
				// as asked
			}
			assertEquals(text(ControllerResources.class, "fitting").replace("{0}", "1"), texts[0]);
			assertEquals(text(ControllerResources.class, "fitStopping"), texts[1]);
			assertTrue("the dialog is gone", dialogs().stream().noneMatch(Window::isShowing));
			assertEquals(.68, a.getMarginalAt(0), 2e-5);
			assertEquals(before, b.getMarginalAt(0), 0);
			assertTrue("still entered", b.hasLikelihood());
		});
	}

	/** The calculation ends while the dialog shows. */
	@Test
	public void theDialogClosesWhenItIsDone() throws Throwable {
		network(.8f, .2f, .2f, .8f);
		inAWindow((window, algorithm) -> {
			give(a, .68);
			give(b, .8);
			String[] shown = new String[1];
			whenShown(algorithm, dialog -> shown[0] = find(dialog, JLabel.class).getText());
			LongPropagation.propagate(algorithm, window, 0);
			assertTrue(shown[0], shown[0].startsWith(text(ControllerResources.class, "fitting").substring(0, 7)));
			assertEquals(.8, b.getMarginalAt(0), 2e-5);
			assertTrue(window.getStatus().getText(), window.getStatus().getText().endsWith("100.0%"));
			assertTrue(dialogs().stream().noneMatch(Window::isShowing));
		});
	}

	/** What the window says after Cancel. */
	@Test
	public void statusAfterCancel() throws Throwable {
		network(.8f, .2f, .2f, .8f);
		inAWindow((window, algorithm) -> {
			give(a, .68);
			give(b, .8);
			algorithm.addInferencceAlgorithmListener(new BeforePropagation() {
				public void onBeforePropagate(IInferenceAlgorithm same) {
					throw new CancellationException();
				}
			});
			window.getController().propagate();
			assertEquals(text(ControllerResources.class, "fitCanceled"), window.getStatus().getText());
			assertNull(message());
		});
	}

	private static String message() {
		return dialogs().stream().anyMatch(Window::isShowing) ? "a dialog shows" : null;
	}

	private static List<JDialog> dialogs() {
		List<JDialog> all = new ArrayList<JDialog>();
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog) {
				all.add((JDialog) window);
			}
		}
		return all;
	}

	private static <T extends Component> T find(Container in, Class<T> type) {
		for (Component each : in.getComponents()) {
			if (type.isInstance(each)) {
				return type.cast(each);
			}
			T inside = each instanceof Container ? find((Container) each, type) : null;
			if (inside != null) {
				return inside;
			}
		}
		return null;
	}

	private static void paint(Component component, String name) {
		String folder = System.getProperty("long.propagation.pictures");
		if (folder == null) {
			return;
		}
		if (component.getWidth() == 0) {
			component.setSize(component.getPreferredSize());
		}
		BufferedImage image = new BufferedImage(2 * component.getWidth(), 2 * component.getHeight(), BufferedImage.TYPE_INT_RGB);
		java.awt.Graphics2D g = image.createGraphics();
		g.scale(2, 2);
		// a status line has no background of its own
		g.setColor(javax.swing.UIManager.getColor("Panel.background"));
		g.fillRect(0, 0, component.getWidth(), component.getHeight());
		component.printAll(g);
		g.dispose();
		try {
			ImageIO.write(image, "png", new File(folder, name + ".png"));
		} catch (java.io.IOException e) {
			throw new java.io.UncheckedIOException(e);
		}
	}
}
