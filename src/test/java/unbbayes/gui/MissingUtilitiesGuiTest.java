package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.gui.assistant.EditorWorkspace;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;

/**
 * The window and the Assistant leave out expected utilities that can be wrong (#3528). The order is easy or hard and Second sees it;
 * with a good review, the engine gives First 78.16 and 70.87, although no utility is above 60.
 */
public class MissingUtilitiesGuiTest {

	private static final String REASON = "No expected utilities for First yet. Decide Second, add evidence on Order, or remove the evidence on"
			+ " Review.";

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("Orders");
	private DecisionNode first;
	private DecisionNode second;
	private ProbabilisticNode order;
	private ProbabilisticNode review;
	private NetworkWindow window;

	private <T extends Node> T add(T node, String name, String[] states, Node[] parents, float... cells) throws Exception {
		node.setName(name);
		node.setLabel(name);
		for (String state : states) {
			node.appendState(state);
		}
		net.addNode(node);
		if (!(node instanceof DecisionNode)) {
			((PotentialTable) ((IRandomVariable) node).getProbabilityFunction()).addVariable(node);
		}
		for (Node parent : parents) {
			net.addEdge(new Edge(parent, node));
		}
		for (int i = 0; i < cells.length; i++) {
			((PotentialTable) ((IRandomVariable) node).getProbabilityFunction()).setValue(i, cells[i]);
		}
		return node;
	}

	@Before
	public void setUp() throws Exception {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		order = add(new ProbabilisticNode(), "Order", new String[] { "easy", "hard" }, new Node[0], .5f, .5f);
		first = add(new DecisionNode(), "First", new String[] { "a", "b" }, new Node[0]);
		second = add(new DecisionNode(), "Second", new String[] { "ship", "check" }, new Node[] { first, order });
		review = add(new ProbabilisticNode(), "Review", new String[] { "good", "bad" }, new Node[] { order, second }, .9f, .1f, .01f, .99f,
				.9f, .1f, .8f, .2f);
		add(new UtilityNode(), "U", new String[0], new Node[] { order, second }, 60, 0, 50, 40);
		add(new UtilityNode(), "V", new String[0], new Node[] { first }, 0, -5);
		inTheWindow(() -> window = new NetworkWindow(net));
	}

	@After
	public void tearDown() throws Exception {
		if (window != null) {
			SwingUtilities.invokeAndWait(window::dispose);
		}
	}

	private static <T> T inTheWindow(Callable<T> work) throws Exception {
		FutureTask<T> task = new FutureTask<T>(work);
		SwingUtilities.invokeAndWait(task);
		return task.get();
	}

	/** What each option of the decision shows, and its tooltip. */
	private List<String> rows(Node node) {
		EvidenceTree tree = window.getEvidenceTree();
		List<String> rows = new ArrayList<String>();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) tree.getModel().getRoot();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode row = (DefaultMutableTreeNode) root.getChildAt(i);
			for (int j = 0; tree.getNodeMap(row) == node && j < row.getChildCount(); j++) {
				Component cell = tree.getCellRenderer().getTreeCellRendererComponent(tree, row.getChildAt(j), false, false, true, 0, false);
				rows.add(row.getChildAt(j) + " | " + ((JComponent) cell).getToolTipText());
			}
		}
		return rows;
	}

	@Test
	public void theWindow() throws Exception {
		inTheWindow(() -> {
			assertTrue(window.getController().compileNetwork());
			window.changeToPNCompilationPane();
			String before = rows(first).toString();
			review.addFinding(0);
			window.getController().propagate();
			assertEquals(Arrays.asList("a: ? | " + REASON, "b: ? | " + REASON), rows(first));
			assertEquals(REASON, window.getStatus().getText());
			assertEquals("the numbers of the other decision stay", 2, rows(second).stream().filter(row -> !row.contains("?")).count());

			first.addFinding(0);
			window.getController().propagate();
			assertEquals("a: ? | " + REASON, rows(first).get(0));
			assertTrue(rows(first).get(1), rows(first).get(1).startsWith("b: " + EvidenceTree.NOT_CHOSEN + " | "));
			window.getController().removeEvidence(first);

			order.addFinding(0);
			window.getController().propagate();
			assertEquals(Arrays.asList("a: 60 | a: 60", "b: 55 | b: 55"), rows(first));
			assertTrue(window.getStatus().getText(), !window.getStatus().getText().contains("First"));

			window.getController().initialize();
			assertEquals(before, rows(first).toString());
			return null;
		});
	}

	private static JSONObject posterior(ActionResult shown, String node) {
		for (Object posterior : shown.getData().getJSONArray("posteriors")) {
			if (((JSONObject) posterior).getString("node").equals(node)) {
				return (JSONObject) posterior;
			}
		}
		throw new AssertionError(node + " isn't in " + shown);
	}

	@Test
	public void theAssistant() throws Exception {
		EditorWorkspace workspace = new EditorWorkspace(window, ActionRegistry.standard());
		ActionResult shown = workspace.show(new JSONObject("{'evidence': {'Review': 'good'}}"));
		assertTrue(shown.toString(), shown.isOk());
		assertEquals("[null,null]", posterior(shown, "First").getJSONArray("probabilities").toString());
		assertTrue(posterior(shown, "Second").toString(), posterior(shown, "Second").getJSONArray("probabilities").getDouble(0) > 0);
		assertEquals("Evidence Review = good shown in the window, propagated. " + REASON + " No best option for Second: the evidence on Review"
				+ " depends on this decision. The numbers answer a what-if. They don't say which option to choose.", shown.getSummary());
	}

	/** The evidence can rule an option out: then it has no number either (#3522). */
	@Test
	public void theAssistantAndAnImpossibleOption() throws Exception {
		PotentialTable table = (PotentialTable) review.getProbabilityFunction();
		float[] never = { 0, 1, 0, 1 };
		for (int i = 0; i < never.length; i++) {
			table.setValue(i, never[i]);
		}
		ActionResult shown = new EditorWorkspace(window, ActionRegistry.standard())
				.show(new JSONObject("{'evidence': {'Review': 'good', 'Order': 'easy'}, 'targets': ['Second']}"));
		assertEquals("[null,50]", posterior(shown, "Second").getJSONArray("probabilities").toString());
		assertTrue("only one option is left, so nothing is said about the best one: " + shown.getSummary(),
				shown.getSummary().endsWith(" shown in the window, propagated."));
	}
}
