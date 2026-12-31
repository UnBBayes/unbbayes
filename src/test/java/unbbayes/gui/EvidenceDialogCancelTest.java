package unbbayes.gui;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.WindowEvent;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.KeyStroke;
import javax.swing.Timer;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Closing a dialog for uncertain evidence without OK leaves the node as it was: its conditions, its numbers and so the
 * probabilities after the next propagation (#4466).
 */
public class EvidenceDialogCancelTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	/** The ways to close one of the dialogs without OK. */
	private enum Close { CANCEL, ESCAPE, CLOSE_BUTTON }

	private NetworkWindow window;
	private ProbabilisticNode cause, effect;
	private final List<Throwable> uncaught = new ArrayList<Throwable>();
	private Thread.UncaughtExceptionHandler handlerBefore;
	private final List<String> messages = new ArrayList<String>();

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
		ProbabilisticNetwork network = new ProbabilisticNetwork("two");
		cause = node(network, "Cause");
		effect = node(network, "Effect");
		network.addEdge(new Edge(cause, effect));
		cause.getProbabilityFunction().setValues(new float[] { .2f, .8f });
		effect.getProbabilityFunction().setValues(new float[] { .9f, .1f, .3f, .7f });
		handlerBefore = Thread.getDefaultUncaughtExceptionHandler();
		Thread.setDefaultUncaughtExceptionHandler((thread, thrown) -> uncaught.add(thrown));
		EdtTestSupport.runOnEdt(() -> {
			window = new NetworkWindow(network);
			window.getController().getSENController().setErrorReporter(new SENController.ErrorReporter() {
				@Override
				public void showError(String title, String message) {
					messages.add("error: " + message.replace('\n', ' '));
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
		Thread.setDefaultUncaughtExceptionHandler(handlerBefore);
		if (window != null) {
			EdtTestSupport.disposeAndSettle(window);
		}
	}

	private void compile(boolean newProbabilities) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			if (newProbabilities) {
				JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
				algorithm.setLikelihoodExtractor(JeffreyRuleLikelihoodExtractor.newInstance());
				window.getController().setInferenceAlgorithm(algorithm);
			}
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
	}

	private static <T extends Component> T find(Container parent, Class<T> type) {
		for (Component child : parent.getComponents()) {
			if (type.isInstance(child)) {
				return type.cast(child);
			}
			if (child instanceof Container) {
				T found = find((Container) child, type);
				if (found != null) {
					return found;
				}
			}
		}
		return null;
	}

	/** Presses the button that adds a condition and chooses Cause in the question that it asks. */
	private void addCause(SoftOrLikelihood dialog) {
		Timer answer = new Timer(50, null);
		answer.addActionListener(e -> {
			for (Window open : Window.getWindows()) {
				JOptionPane question = open.isShowing() && open instanceof JDialog
						? find((JDialog) open, JOptionPane.class) : null;
				if (question != null) {
					answer.stop();
					question.setInputValue(cause);
					question.setValue(Integer.valueOf(JOptionPane.OK_OPTION));
				}
			}
		});
		answer.start();
		dialog.add.run();
		answer.stop();
	}

	/** One of the two dialogs, with its buttons. */
	private static final class SoftOrLikelihood {
		JDialog window;
		Runnable add, remove, cancel;
	}

	private SoftOrLikelihood open(boolean newProbabilities) {
		SoftOrLikelihood ret = new SoftOrLikelihood();
		if (newProbabilities) {
			SoftEvidenceDialogBuilder builder = new SoftEvidenceDialogBuilder();
			ret.window = builder.buildDialog(window.getSingleEntityNetwork(), effect, window);
			ret.add = () -> builder.getAddNodeButton().doClick(0);
			ret.remove = () -> builder.getRemoveNodeButton().doClick(0);
			ret.cancel = () -> builder.getCancelButton().doClick(0);
		} else {
			ConditionalLikelihoodEvidenceDialogBuilder builder = new ConditionalLikelihoodEvidenceDialogBuilder();
			ret.window = builder.buildDialog(window.getSingleEntityNetwork(), effect, window);
			ret.add = () -> builder.getAddNodeButton().doClick(0);
			ret.remove = () -> builder.getRemoveNodeButton().doClick(0);
			ret.cancel = () -> builder.getCancelButton().doClick(0);
		}
		ret.window.setModal(false); // the test goes on while it is open
		ret.window.setVisible(true);
		return ret;
	}

	private static void close(SoftOrLikelihood dialog, Close how) {
		JComponent root = dialog.window.getRootPane();
		switch (how) {
		case CANCEL:
			dialog.cancel.run();
			break;
		case ESCAPE:
			Object key = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
					.get(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
			Action action = key == null ? null : root.getActionMap().get(key);
			ActionEvent pressed = new ActionEvent(root, ActionEvent.ACTION_PERFORMED, null);
			if (action != null) {
				action.actionPerformed(pressed);
			} else if (root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)) != null) {
				root.getActionForKeyStroke(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0)).actionPerformed(pressed);
			}
			break;
		default:
			dialog.window.dispatchEvent(new WindowEvent(dialog.window, WindowEvent.WINDOW_CLOSING));
		}
		assertTrue(how + " closes the dialog", !dialog.window.isShowing());
	}

	private float[] propagatedCause() {
		window.getController().propagate();
		return new float[] { cause.getMarginalAt(0), effect.getMarginalAt(0) };
	}

	/** What the node has when the dialog opens. */
	private enum Earlier { NOTHING, WAITING, PROPAGATED }

	/**
	 * @param remove whether to take away the condition of the earlier evidence, instead of adding one
	 */
	private void check(boolean newProbabilities, Earlier earlier, boolean remove) throws Throwable {
		compile(newProbabilities);
		Runnable enter = () -> {
			if (remove) {
				effect.addLikeliHood(new float[] { .7f, .2f, .3f, .8f }, Arrays.<INode>asList(cause));
			} else if (earlier != Earlier.NOTHING) {
				effect.addLikeliHood(new float[] { .7f, .3f });
			}
		};
		float[] expected = new float[2];
		EdtTestSupport.runOnEdt(() -> {
			enter.run();
			System.arraycopy(propagatedCause(), 0, expected, 0, 2);
			window.getController().initialize();
		});
		for (Close how : Close.values()) {
			EdtTestSupport.runOnEdt(() -> {
				enter.run();
				if (earlier == Earlier.PROPAGATED) {
					propagatedCause();
				}
				float[] numbers = effect.getLikelihood() == null ? null : effect.getLikelihood().clone();
				List<INode> conditions = new ArrayList<INode>(effect.getLikelihoodParents());
				SoftOrLikelihood dialog = open(newProbabilities);
				if (remove) {
					dialog.remove.run();
					assertEquals(Arrays.asList(), effect.getLikelihoodParents());
				} else {
					addCause(dialog);
					assertEquals(Arrays.<INode>asList(cause), effect.getLikelihoodParents());
				}
				close(dialog, how);
				assertEquals(how + ": conditions", conditions, effect.getLikelihoodParents());
				assertArrayEquals(how + ": numbers", numbers, effect.getLikelihood(), 0);
				assertArrayEquals(how + ": probabilities", expected, propagatedCause(), 1e-4f);
				window.getController().initialize();
			});
		}
		EdtTestSupport.runOnEdt(() -> {
			assertEquals(Arrays.asList(), uncaught);
			assertEquals(Arrays.asList(), messages);
		});
	}

	@Test
	public void newProbabilitiesAddedCondition() throws Throwable {
		check(true, Earlier.NOTHING, false);
	}

	@Test
	public void newProbabilitiesAddedConditionToWaitingEvidence() throws Throwable {
		check(true, Earlier.WAITING, false);
	}

	@Test
	public void newProbabilitiesRemovedConditionOfWaitingEvidence() throws Throwable {
		check(true, Earlier.WAITING, true);
	}

	@Test
	public void newProbabilitiesAddedConditionToPropagatedEvidence() throws Throwable {
		check(true, Earlier.PROPAGATED, false);
	}

	@Test
	public void likelihoodAddedCondition() throws Throwable {
		check(false, Earlier.NOTHING, false);
	}

	@Test
	public void likelihoodAddedConditionToWaitingEvidence() throws Throwable {
		check(false, Earlier.WAITING, false);
	}

	@Test
	public void likelihoodRemovedConditionOfWaitingEvidence() throws Throwable {
		check(false, Earlier.WAITING, true);
	}

	@Test
	public void likelihoodAddedConditionToPropagatedEvidence() throws Throwable {
		check(false, Earlier.PROPAGATED, false);
	}

	@Test
	public void newProbabilitiesAfterPropagatedConditionalEvidence() throws Throwable {
		check(true, Earlier.PROPAGATED, true);
	}

	@Test
	public void likelihoodAfterPropagatedConditionalEvidence() throws Throwable {
		check(false, Earlier.PROPAGATED, true);
	}
}
