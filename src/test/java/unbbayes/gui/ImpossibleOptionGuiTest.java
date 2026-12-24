package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.GraphicsEnvironment;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;

import javax.swing.JComponent;
import javax.swing.SwingUtilities;
import javax.swing.tree.DefaultMutableTreeNode;

import org.junit.Assume;
import org.junit.Test;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.ResourceController;

/** What the evidence tree and the status line show for an option under which the findings are impossible (#3490). */
public class ImpossibleOptionGuiTest {

	private static final ResourceBundle TEXTS = ResourceController.RS_GUI;

	private final ProbabilisticNetwork net = new ProbabilisticNetwork("Drug");
	private DecisionNode drug;
	private ProbabilisticNode reaction;

	private <T extends Node> T add(T node, String name, String[] states, Node[] parents, float... cells) throws Exception {
		node.setName(name);
		node.setLabel(name);
		for (String state : states) {
			node.appendState(state);
		}
		net.addNode(node);
		if (!(node instanceof DecisionNode)) {
			PotentialTable table = (PotentialTable) ((IRandomVariable) node).getProbabilityFunction();
			table.addVariable(node);
			for (Node parent : parents) {
				net.addEdge(new Edge(parent, node));
			}
			for (int i = 0; i < cells.length; i++) {
				table.setValue(i, cells[i]);
			}
		}
		return node;
	}

	/** The example of the issue, with a third option: like "no", it never gives the reaction. */
	private void build() throws Exception {
		drug = add(new DecisionNode(), "Drug", new String[] { "yes", "no", "later" }, null);
		ProbabilisticNode sick = add(new ProbabilisticNode(), "Sick", new String[] { "yes", "no" }, new Node[0], .5f, .5f);
		reaction = add(new ProbabilisticNode(), "Reaction", new String[] { "seen", "mild", "none" }, new Node[] { drug }, .5f, .3f, .2f,
				0, .5f, .5f, 0, 0, 1);
		add(new UtilityNode(), "Cost", new String[0], new Node[] { drug, sick }, -50, -50, -50, -10, -10, -10);
	}

	/** The rows of the decision: what each shows, and its tooltip. */
	private static List<String> rows(EvidenceTree tree, Node node) {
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

	private static String text(String key, Object... values) {
		return MessageFormat.format(TEXTS.getString(key), values);
	}

	private static String row(String state, String shown, String tooltip) {
		return state + ": " + shown + " | " + tooltip;
	}

	@Test
	public void theWindow() throws Throwable {
		Assume.assumeFalse("needs a display", GraphicsEnvironment.isHeadless());
		build();
		final AtomicReference<Throwable> failure = new AtomicReference<Throwable>();
		SwingUtilities.invokeAndWait(() -> {
			NetworkWindow window = new NetworkWindow(net);
			try {
				check(window);
			} catch (Throwable e) {
				failure.set(e);
			} finally {
				window.dispose();
			}
		});
		if (failure.get() != null) {
			throw failure.get();
		}
	}

	private void check(NetworkWindow window) {
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
		EvidenceTree tree = window.getEvidenceTree();
		String impossible = TEXTS.getString("optionImpossible");
		String yes = row("yes", "-30", "yes: -30");
		String no = row("no", impossible, text("optionImpossibleTooltip", "Drug", "no"));
		String later = row("later", impossible, text("optionImpossibleTooltip", "Drug", "later"));
		String ready = window.getStatus().getText();

		reaction.addFinding(0);
		tree.updateTree(false); // entered, but not propagated: the numbers are the old ones
		assertEquals(yes, rows(tree, drug).get(0));
		assertEquals(row("no", "-30", "no: -30"), rows(tree, drug).get(1));

		window.getController().propagate();
		assertEquals(java.util.Arrays.asList(yes, no, later), rows(tree, drug));
		assertEquals(text("optionsImpossibleStatus", 2), window.getStatus().getText());

		reaction.addFinding(1);
		window.getController().propagate();
		assertEquals(java.util.Arrays.asList(yes, row("no", "-30", "no: -30"), later), rows(tree, drug));
		assertEquals(text("optionImpossibleTooltip", "Drug", "later"), window.getStatus().getText());

		window.getController().initialize();
		assertEquals(row("later", "-30", "later: -30"), rows(tree, drug).get(2));
		assertFalse(window.getStatus().getText().equals(text("optionImpossibleTooltip", "Drug", "later")));

		// a choice that is made: the others aren't impossible, they are not chosen
		reaction.addFinding(0);
		drug.addFinding(0);
		window.getController().propagate();
		String notChosen = text("optionNotChosenTooltip", "Drug", "yes");
		assertEquals(java.util.Arrays.asList(yes, row("no", EvidenceTree.NOT_CHOSEN, notChosen),
				row("later", EvidenceTree.NOT_CHOSEN, notChosen)), rows(tree, drug));
		assertFalse(window.getStatus().getText().contains(impossible));

		// the choice is taken back, and the finding stays
		window.getController().removeEvidence(drug);
		assertEquals(java.util.Arrays.asList(yes, no, later), rows(tree, drug));

		// an option that the user rules out (#3675): the others stay open
		window.getController().removeEvidence(reaction);
		drug.addFinding(0, true);
		window.getController().propagate();
		String ruledOut = row("yes", impossible, text("optionImpossibleTooltip", "Drug", "yes"));
		assertEquals(java.util.Arrays.asList(ruledOut, row("no", "-30", "no: -30"), row("later", "-30", "later: -30")), rows(tree, drug));
		assertEquals(text("optionImpossibleTooltip", "Drug", "yes"), window.getStatus().getText());
		assertEquals(.75, reaction.getMarginalAt(2), 1e-6);

		// compiling again starts without findings
		assertTrue(window.getController().compileNetwork());
		window.changeToPNCompilationPane();
		assertEquals(row("later", "-30", "later: -30"), rows(tree, drug).get(2));
		assertFalse(ready.isEmpty());
	}
}
