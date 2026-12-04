package unbbayes.metaphor.afin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.DefaultTreeModel;
import javax.swing.tree.TreeModel;

import org.junit.Test;

import unbbayes.metaphor.MetaphorResult;
import unbbayes.metaphor.MetaphorTree;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The AFIN metaphor reuses the medical metaphor's tree and report (issue #382), and keeps its own
 * choices: which variables it shows, and the report's texts.
 */
public class AFINMetaphorSharedImplementationTest {

	/** D (description) and E (explanation) are in the hierarchic tree; O is not. */
	private static ProbabilisticNetwork network() throws Exception {
		ProbabilisticNetwork net = new ProbabilisticNetwork("test");
		node(net, "D", Node.DESCRIPTION_TYPE, true);
		node(net, "E", Node.EXPLANATION_TYPE, true);
		node(net, "O", Node.DESCRIPTION_TYPE, false);
		net.compile();
		return net;
	}

	private static void node(ProbabilisticNetwork net, String name, int informationType,
			boolean inHierarchy) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setDescription(name);
		node.appendState("yes");
		node.appendState("no");
		node.getProbabilityFunction().addVariable(node);
		node.getProbabilityFunction().setValue(0, 0.3f);
		node.getProbabilityFunction().setValue(1, 0.7f);
		node.setInformationType(informationType);
		net.addNode(node);
		if (inHierarchy) {
			DefaultTreeModel model = (DefaultTreeModel) net.getHierarchicTree().getModel();
			((DefaultMutableTreeNode) model.getRoot()).add(new DefaultMutableTreeNode(name));
		}
	}

	/** Top-level row name to its number of state rows. */
	private static String rows(MetaphorTree tree) {
		TreeModel model = tree.getModel();
		DefaultMutableTreeNode root = (DefaultMutableTreeNode) model.getRoot();
		StringBuilder rows = new StringBuilder();
		for (int i = 0; i < root.getChildCount(); i++) {
			DefaultMutableTreeNode child = (DefaultMutableTreeNode) root.getChildAt(i);
			rows.append(child.getUserObject()).append('=').append(child.getChildCount()).append(' ');
		}
		return rows.toString().trim();
	}

	@Test
	public void theAfinClassesExtendTheMedicalOnes() {
		assertTrue(MetaphorTree.class.isAssignableFrom(AFINMetaphorTree.class));
		assertTrue(MetaphorResult.class.isAssignableFrom(AFINMetaphorResult.class));
	}

	@Test
	public void medicalTreeShowsDescriptionNodesAndNodesOutsideTheHierarchy() throws Exception {
		// E is an explanation node: listed (it is in the hierarchy) but not checkable; O is added
		assertEquals("D=2 E=0 O=0", rows(new MetaphorTree(network())));
	}

	@Test
	public void afinTreeShowsEveryNodeInTheHierarchyAndNothingElse() throws Exception {
		AFINMetaphorTree tree = new AFINMetaphorTree(network());
		assertEquals("D=2 E=2", rows(tree));
		ProbabilisticNetwork net = tree.getProbabilisticNetwork();
		assertTrue(tree.hasNode(net.getNode("E")));
		assertFalse(tree.hasNode(net.getNode("O")));
	}

	@Test
	public void afinReportUsesItsResourcesAndNoPhraseHeaders() {
		AFINMetaphorResult result = new AFINMetaphorResult() {
			private static final long serialVersionUID = 1L;
			{
				assertNull(getPhraseGroupHeader("(Frase Trigger)"));
				assertEquals(getReportTabTitle(true), getReportTabTitle(false));
				assertEquals(unbbayes.util.ResourceController.newInstance().getBundle(
						unbbayes.metaphor.afin.resources.AFINMetaphorResources.class.getName())
						.getString("HighestProb"), getLikelyListTitle());
			}
		};
		assertTrue(result.getComponentCount() > 0);
		MetaphorResult medical = new MetaphorResult() {
			private static final long serialVersionUID = 1L;
			{
				assertEquals("(Frase Trigger)", getPhraseGroupHeader("(Frase Trigger)"));
				assertFalse(getReportTabTitle(true).equals(getReportTabTitle(false)));
			}
		};
		assertTrue(medical.getComponentCount() > 0);
	}
}
