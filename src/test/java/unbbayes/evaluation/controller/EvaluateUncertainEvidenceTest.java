package unbbayes.evaluation.controller;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JFormattedTextField;
import javax.swing.JTable;
import javax.swing.table.TableModel;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.SENController;
import unbbayes.evaluation.gui.EvaluationPane;
import unbbayes.gui.EdtTestSupport;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.resources.GuiResources;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.LikelihoodExtractor;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.AbstractInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * <i>Evaluate</i> counts the uncertain evidence of the compiled view, whichever algorithm calculated it (#4342). The junction tree
 * moves that evidence to a node that it adds, and the way back to edit mode removes this node.
 * <p>
 * A &rarr; B &rarr; C with the tables of #4279, the target A and the evidence node C. The right numbers are sums over all combinations.
 */
public class EvaluateUncertainEvidenceTest {

	/** the first row of the matrix without evidence, with .2, .3, .5 on B as weights, and with them as new probabilities */
	private static final double[] NONE = { .5529, .4537, .4372 };
	private static final double[] WEIGHTS = { .4564, .3774, .3541 };
	private static final double[] NEW_PROBABILITIES = { .4017, .3413, .3196 };

	private static final String RUN = ResourceController.newInstance().getBundle(GuiResources.class.getName()).getString("evaluationRun");

	private ProbabilisticNetwork net;
	private ProbabilisticNode a, b, c;
	private NetworkWindow window;
	/** what the window said */
	private final List<String> messages = new ArrayList<String>();

	@Before
	public void open() throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			net = new ProbabilisticNetwork("net");
			a = node("A", 3, null, .5f, .3f, .2f);
			b = node("B", 3, a, .7f, .2f, .1f, .1f, .6f, .3f, .2f, .2f, .6f);
			c = node("C", 2, b, .9f, .1f, .5f, .5f, .2f, .8f);
			window = new NetworkWindow(net);
			window.getController().getSENController().setErrorReporter(new SENController.ErrorReporter() {
				@Override
				public void showError(String title, String message) {
					messages.add("error: " + message);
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
		EdtTestSupport.disposeAndSettle(window);
	}

	private ProbabilisticNode node(String name, int states, ProbabilisticNode parent, float... table) throws Exception {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		for (int i = 0; i < states; i++) {
			node.appendState("s" + i);
		}
		PotentialTable values = node.getProbabilityFunction();
		values.addVariable(node);
		net.addNode(node);
		if (parent != null) {
			net.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < table.length; i++) {
			values.setValue(i, table[i]);
		}
		return node;
	}

	@Test
	public void withTheJunctionTree() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		assertFirstRow(WEIGHTS);
	}

	/** A sampler leaves the evidence in the user's node. */
	@Test
	public void withASampler() throws Throwable {
		compile(new Sampler());
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		assertFirstRow(WEIGHTS);
	}

	/** The same numbers mean something else here, and the matrix follows the compiled view. */
	@Test
	public void withNewProbabilities() throws Throwable {
		compile(junctionTree(true));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		assertFirstRow(NEW_PROBABILITIES);
	}

	/** Evidence that was replaced or taken back doesn't come back. */
	@Test
	public void onlyWhatCountsNow() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .9f, .1f, .1f }));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		assertFirstRow(WEIGHTS);

		compile(junctionTree(false)); // compiling takes the evidence back
		assertFirstRow(NONE);

		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		EdtTestSupport.runOnEdt(() -> window.getController().getSENController().initialize());
		assertFirstRow(NONE);
	}

	/** A state that was chosen later on the same node takes the place of the numbers. */
	@Test
	public void aStateStays() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		enter(() -> b.addFinding(1));
		edit();
		assertEquals(1, b.getEvidence());
		assertFalse(b.hasLikelihood());
	}

	/** <i>Not this state</i>, entered later on the same node, counts together with the numbers, as in the compiled view. */
	@Test
	public void notThisStateAfterTheNumbers() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		enter(() -> b.addFinding(0, true));
		assertFirstRow(new double[] { .2451, .2451, .2402 });
	}

	/** Evaluate can't count what depends on other nodes, and says so; it used to leave it out without a word. */
	@Test
	public void whatDependsOnOtherNodes() throws Throwable {
		compile(junctionTree(false));
		float[] numbers = { .2f, .3f, .5f, .5f, .3f, .2f, .1f, .1f, .8f };
		enter(() -> b.addLikeliHood(numbers.clone(), Collections.<INode>singletonList(a)));
		edit();
		assertArrayEquals(numbers, b.getLikelihood(), 1e-6f);
		assertEquals(Collections.<INode>singletonList(a), b.getLikelihoodParents());
	}

	/** What depends on other nodes still says something about them after a state is chosen on its own node, so it stays. */
	@Test
	public void aStateAfterWhatDependsOnOtherNodes() throws Throwable {
		compile(junctionTree(false));
		float[] numbers = { .2f, .3f, .5f, .5f, .3f, .2f, .1f, .1f, .8f };
		enter(() -> b.addLikeliHood(numbers.clone(), Collections.<INode>singletonList(a)));
		enter(() -> b.addFinding(1));
		edit();
		assertArrayEquals(numbers, b.getLikelihood(), 1e-6f);
		assertEquals(Collections.<INode>singletonList(a), b.getLikelihoodParents());
	}

	/** Edit mode has only the user's nodes (#3972), and the next Compile has no evidence. */
	@Test
	public void nothingElseChanges() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		assertEquals(4, net.getNodeCount());
		edit();
		assertEquals(3, net.getNodeCount());
		compile(junctionTree(false));
		assertEquals(3, net.getNodeCount());
		assertFalse(b.hasEvidence());
		assertEquals(.5, a.getMarginalAt(0), 1e-6);
	}

	/** The numbers are for the old states, so they are taken back, with a message that names the node. */
	@Test
	public void aStateWasAdded() throws Throwable {
		assertTakenBack(() -> window.getController().insertState(b));
		assertFirstRow(NONE); // the new state has the probability 0
	}

	@Test
	public void aStateWasRemoved() throws Throwable {
		assertTakenBack(() -> window.getController().removeState(b));
	}

	/** One state goes and another comes: the count is right again, the numbers are for other states (#4705). */
	@Test
	public void oneStateWasRemovedAndAnotherAdded() throws Throwable {
		assertTakenBack(() -> {
			window.getController().removeState(b, 0);
			window.getController().insertState(b);
		});
	}

	@Test
	public void theLastStateWasRemovedAndAnotherAdded() throws Throwable {
		assertTakenBack(() -> {
			window.getController().removeState(b);
			window.getController().insertState(b);
		});
	}

	/** The same for a node that the evidence depends on: C's numbers are a row for each state of B. */
	@Test
	public void aStateOfANodeTheEvidenceDependsOnCameInPlaceOfAnother() throws Throwable {
		compile(junctionTree(false));
		enter(() -> c.addLikeliHood(new float[] { .2f, .8f, .5f, .5f, .4f, .6f }, Collections.<INode>singletonList(b)));
		edit();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().removeState(b, 0);
			window.getController().insertState(b);
			window.getController().evaluateNetwork();
		});
		assertFalse(c.hasEvidence());
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.toString(), messages.get(0).contains(" C "));
	}

	@Test
	public void aRenamedStateKeepsTheEvidence() throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		edit();
		EdtTestSupport.runOnEdt(() -> {
			b.setStateAt("other", 0);
			window.getController().evaluateNetwork();
		});
		assertTrue(b.hasLikelihood());
		assertEquals(Collections.<String>emptyList(), messages);
	}

	private void assertTakenBack(Runnable change) throws Throwable {
		compile(junctionTree(false));
		enter(() -> b.addLikeliHood(new float[] { .2f, .3f, .5f }));
		enter(() -> c.addLikeliHood(new float[] { .5f, .5f })); // changes no number, and stays
		edit();
		assertEquals(Collections.<String>emptyList(), messages);
		EdtTestSupport.runOnEdt(() -> {
			change.run();
			window.getController().evaluateNetwork();
		});
		assertFalse(b.hasEvidence());
		assertTrue(c.hasLikelihood());
		assertEquals(messages.toString(), 1, messages.size());
		assertTrue(messages.toString(), messages.get(0).contains(" B ") && !messages.get(0).contains(" C "));
	}

	/** Without any evidence: the probabilities from before the new state were read by the new number of states, and nothing came. */
	@Test
	public void aStateWasAddedAfterCompiling() throws Throwable {
		compile(junctionTree(false));
		edit();
		EdtTestSupport.runOnEdt(() -> window.getController().insertState(b));
		assertFirstRow(NONE);
		assertEquals(Collections.<String>emptyList(), messages);
	}

	/** The same if a node is deleted that the evidence depends on. */
	@Test
	public void theConditionWasDeleted() throws Throwable {
		compile(junctionTree(false));
		enter(() -> c.addLikeliHood(new float[] { .2f, .8f, .5f, .5f, .4f, .6f }, Collections.<INode>singletonList(b)));
		edit();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().deleteSelected(b);
			window.getController().evaluateNetwork();
		});
		assertFalse(c.hasEvidence());
		assertEquals(messages.toString(), 1, messages.size());
	}

	// ---- what the user does

	private static JunctionTreeAlgorithm junctionTree(boolean isNewProbabilities) {
		JunctionTreeAlgorithm algorithm = new JunctionTreeAlgorithm();
		algorithm.setLikelihoodExtractor(isNewProbabilities ? JeffreyRuleLikelihoodExtractor.newInstance() : LikelihoodExtractor.newInstance());
		return algorithm;
	}

	private void compile(IInferenceAlgorithm algorithm) throws Throwable {
		edit();
		EdtTestSupport.runOnEdt(() -> {
			window.getController().getSENController().setInferenceAlgorithm(algorithm);
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
		});
		EdtTestSupport.settle();
	}

	private void enter(Runnable evidence) throws Throwable {
		EdtTestSupport.runOnEdt(() -> {
			evidence.run();
			window.getController().getSENController().getInferenceAlgorithm().propagate();
		});
	}

	private void edit() throws Throwable {
		EdtTestSupport.runOnEdt(() -> window.changeToPNEditionPane());
		EdtTestSupport.settle();
	}

	private void assertFirstRow(double[] right) throws Throwable {
		edit();
		double[] shown = new double[3];
		EvaluationPane[] pane = new EvaluationPane[1];
		EdtTestSupport.runOnEdt(() -> {
			window.getController().evaluateNetwork();
			pane[0] = last(window.getContentPane(), EvaluationPane.class);
			TableModel input = first(pane[0], JTable.class).getModel();
			for (int row = 0; row < input.getRowCount(); row++) {
				input.setValueAt("A".equals(input.getValueAt(row, 0)), row, 1); // target
				input.setValueAt("C".equals(input.getValueAt(row, 0)), row, 2); // evidence
			}
			first(pane[0], JFormattedTextField.class).setValue(Long.valueOf(200000));
			runButton(pane[0]).doClick();
		});
		Thread worker = EvaluationThread.t;
		assertNotNull(worker);
		worker.join(60000);
		assertFalse(worker.isAlive());
		EdtTestSupport.settle();
		EdtTestSupport.runOnEdt(() -> {
			TableModel matrix = matrix(pane[0]);
			for (int i = 0; i < 3; i++) {
				shown[i] = ((Number) matrix.getValueAt(0, i)).doubleValue();
			}
		});
		assertArrayEquals(Arrays.toString(shown), right, shown, .01);
	}

	private static JButton runButton(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JButton && RUN.equals(((JButton) child).getText())) {
				return (JButton) child;
			}
			JButton found = child instanceof Container ? runButton((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return the table with three rows and three columns */
	private static TableModel matrix(Container root) {
		for (Component child : root.getComponents()) {
			if (child instanceof JTable && ((JTable) child).getColumnCount() == 3 && ((JTable) child).getRowCount() == 3) {
				return ((JTable) child).getModel();
			}
			TableModel found = child instanceof Container ? matrix((Container) child) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	private static <T extends Component> T first(Container root, Class<T> type) {
		for (Component child : root.getComponents()) {
			T found = type.isInstance(child) ? type.cast(child) : child instanceof Container ? first((Container) child, type) : null;
			if (found != null) {
				return found;
			}
		}
		return null;
	}

	/** @return the last one: the window keeps the panes of the evaluations before */
	private static <T extends Component> T last(Container root, Class<T> type) {
		T last = null;
		for (Component child : root.getComponents()) {
			T found = type.isInstance(child) ? type.cast(child) : child instanceof Container ? last((Container) child, type) : null;
			last = found != null ? found : last;
		}
		return last;
	}

	/** Stands for the sampling plug-ins; it calculates nothing. */
	private static final class Sampler extends AbstractInferenceAlgorithm {
		@Override
		public void run() {
		}

		@Override
		public void reset() {
		}

		@Override
		public void propagate() {
		}

		@Override
		public String getName() {
			return "sampler";
		}

		@Override
		public String getDescription() {
			return "sampler";
		}
	}
}
