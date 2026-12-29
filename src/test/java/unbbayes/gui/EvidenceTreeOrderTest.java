package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotSame;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.prefs.Preferences;

import javax.swing.JComboBox;
import javax.swing.JMenu;
import javax.swing.JPanel;
import javax.swing.tree.DefaultMutableTreeNode;
import javax.swing.tree.TreePath;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.io.NetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * Tests for the order of the evidence tree's nodes (issue #57): each
 * {@link EvidenceTreeOrder}, with its ties; the tree sorted again when the order or the
 * evidence changes, keeping row texts, expanded rows, selection and the row-to-node map;
 * the saved preference; and the View submenu and toolbar drop-down.
 * <p>
 * The preference is stored in a throw-away node, so the tests neither depend on nor change
 * the order chosen by whoever runs them.
 */
public class EvidenceTreeOrderTest {

	private static final String BUNDLE = "unbbayes.gui.resources.GuiResources";

	/** ChestClinic2 in file order. */
	private static final List<String> FILE = Arrays.asList("Xray", "Bronchitis", "Dyspnoea", "Asia",
			"Smoker", "LungCancer", "Tuberculosis", "TuberculosisOrCancer");

	/**
	 * ChestClinic2 by graph position. Xray (y 362) and Dyspnoea (y 366) are one row, read
	 * left to right, although Xray is a little higher.
	 */
	private static final List<String> GRAPH = Arrays.asList("Asia", "Smoker", "Tuberculosis", "LungCancer",
			"Bronchitis", "TuberculosisOrCancer", "Xray", "Dyspnoea");

	private static final List<String> ALPHABETICAL = Arrays.asList("Asia", "Bronchitis", "Dyspnoea",
			"LungCancer", "Smoker", "Tuberculosis", "TuberculosisOrCancer", "Xray");

	private Preferences scratch;

	@Before
	public void useScratchPreferences() {
		scratch = Preferences.userRoot().node("unbbayes-tests/tree-order-" + System.nanoTime());
		EvidenceTreeOrder.usePreferencesForTests(scratch);
	}

	@After
	public void restorePreferences() throws Exception {
		EvidenceTreeOrder.usePreferencesForTests(null);
		scratch.removeNode();
	}

	// ------------------------------------------------------------------ helpers

	private static Node node(String name, double x, double y) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setName(name);
		node.setPosition(x, y);
		return node;
	}

	private static List<String> names(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			names.add(node.getName());
		}
		return names;
	}

	/** A compiled ChestClinic2 with its evidence tree. */
	private static final class Fixture {
		ProbabilisticNetwork net;
		JunctionTreeAlgorithm algorithm;
		EvidenceTree tree;

		ProbabilisticNode node(String name) {
			return (ProbabilisticNode) net.getNode(name);
		}

		DefaultMutableTreeNode root() {
			return (DefaultMutableTreeNode) tree.getModel().getRoot();
		}

		/** The network nodes of the node rows, top to bottom, checked against the row texts. */
		List<String> rows() {
			List<String> names = new ArrayList<String>();
			for (int i = 0; i < root().getChildCount(); i++) {
				DefaultMutableTreeNode row = (DefaultMutableTreeNode) root().getChildAt(i);
				Node node = tree.getNodeMap(row);
				assertEquals("row text and mapped node differ", node.getLabel(), row.getUserObject());
				names.add(node.getName());
			}
			return names;
		}

		DefaultMutableTreeNode row(String name) {
			for (int i = 0; i < root().getChildCount(); i++) {
				DefaultMutableTreeNode row = (DefaultMutableTreeNode) root().getChildAt(i);
				if (tree.getNodeMap(row) == net.getNode(name)) {
					return row;
				}
			}
			throw new AssertionError("no row for " + name);
		}

		TreePath path(String name) {
			return new TreePath(row(name).getPath());
		}
	}

	private Fixture compiledTree() throws Exception {
		Fixture f = new Fixture();
		File input = new File(getClass().getResource("/ChestClinic2.net").toURI());
		f.net = (ProbabilisticNetwork) new NetIO().load(input);
		f.algorithm = new JunctionTreeAlgorithm(f.net);
		f.algorithm.run();
		NetworkWindow window = new NetworkWindow(f.net);
		f.tree = new EvidenceTree(f.net, window);
		f.tree.updateTree(false);
		return f;
	}

	// ------------------------------------------------------------------ ordering logic

	@Test
	public void eachOrderOnARealNetwork() throws Exception {
		Fixture f = compiledTree();
		List<Node> nodes = new ArrayList<Node>(f.net.getNodesCopy());
		assertEquals(FILE, names(nodes));
		assertEquals(GRAPH, names(EvidenceTreeOrder.GRAPH_POSITION.sort(nodes)));
		assertEquals(ALPHABETICAL, names(EvidenceTreeOrder.ALPHABETICAL.sort(nodes)));
		assertEquals(GRAPH, names(EvidenceTreeOrder.EVIDENCE_FIRST.sort(nodes)));
		assertEquals(FILE, names(EvidenceTreeOrder.FILE_ORDER.sort(nodes)));
		// the list given is left alone
		assertEquals(FILE, names(nodes));
		assertNotSame(nodes, EvidenceTreeOrder.FILE_ORDER.sort(nodes));
	}

	@Test
	public void graphPositionReadsRowsTopToBottomThenLeftToRight() {
		List<Node> nodes = Arrays.asList(node("c", 300, 100), node("d", 100, 200), node("a", 100, 100),
				node("b", 200, 90));
		// a, b and c are one row (b is 10 px higher than the others)
		assertEquals(Arrays.asList("a", "b", "c", "d"), names(EvidenceTreeOrder.GRAPH_POSITION.sort(nodes)));
	}

	@Test
	public void rowsEndBeyondTheTolerance() {
		double t = EvidenceTreeOrder.ROW_TOLERANCE;
		List<Node> nodes = Arrays.asList(node("right", 300, 0), node("left", 0, t + 1));
		assertEquals(Arrays.asList("right", "left"), names(EvidenceTreeOrder.GRAPH_POSITION.sort(nodes)));
		nodes = Arrays.asList(node("right", 300, 0), node("left", 0, t));
		assertEquals(Arrays.asList("left", "right"), names(EvidenceTreeOrder.GRAPH_POSITION.sort(nodes)));
	}

	@Test
	public void aSlantedChainIsNotOneRow() {
		// each node is within the tolerance of the one before, but rows are measured from
		// their first node: so (n1, n2) and (n3, n4), not one row read right to left
		double step = EvidenceTreeOrder.ROW_TOLERANCE * 0.75;
		List<Node> nodes = Arrays.asList(node("n1", 400, 0), node("n2", 300, step), node("n3", 200, 2 * step),
				node("n4", 100, 3 * step));
		assertEquals(Arrays.asList("n2", "n1", "n4", "n3"), names(EvidenceTreeOrder.GRAPH_POSITION.sort(nodes)));
	}

	@Test
	public void tiesKeepTheFileOrder() {
		List<Node> samePlace = Arrays.asList(node("z", 50, 50), node("y", 50, 50), node("x", 50, 50));
		assertEquals(Arrays.asList("z", "y", "x"), names(EvidenceTreeOrder.GRAPH_POSITION.sort(samePlace)));
		assertEquals(Arrays.asList("z", "y", "x"), names(EvidenceTreeOrder.EVIDENCE_FIRST.sort(samePlace)));

		// labels that differ only in case are equal: file order again, either way round
		Node upper = node("Node", 0, 0);
		Node lower = node("node", 0, 0);
		assertEquals(Arrays.asList(upper, lower), EvidenceTreeOrder.ALPHABETICAL.sort(Arrays.asList(upper, lower)));
		assertEquals(Arrays.asList(lower, upper), EvidenceTreeOrder.ALPHABETICAL.sort(Arrays.asList(lower, upper)));
	}

	@Test
	public void alphabeticalIgnoresCaseAndUsesTheLabel() {
		List<Node> nodes = Arrays.asList(node("zebra", 0, 0), node("Beta", 0, 0), node("alpha", 0, 0));
		assertEquals(Arrays.asList("alpha", "Beta", "zebra"), names(EvidenceTreeOrder.ALPHABETICAL.sort(nodes)));

		// the tree shows the label (e.g. the description) when there is one
		nodes.get(0).setLabel("Aardvark");
		assertEquals(Arrays.asList("zebra", "alpha", "Beta"), names(EvidenceTreeOrder.ALPHABETICAL.sort(nodes)));
	}

	@Test
	public void evidenceFirstFollowsTheFindings() throws Exception {
		Fixture f = compiledTree();
		List<Node> nodes = f.net.getNodesCopy();

		// a hard finding on Dyspnoea and Xray (both in the bottom row)
		f.node("Dyspnoea").addFinding(0);
		f.node("Xray").addFinding(1);
		assertEquals(Arrays.asList("Xray", "Dyspnoea", "Asia", "Smoker", "Tuberculosis", "LungCancer", "Bronchitis",
				"TuberculosisOrCancer"), names(EvidenceTreeOrder.EVIDENCE_FIRST.sort(nodes)));

		// a likelihood counts too, and evidence nodes are by graph position among themselves
		f.node("Smoker").addLikeliHood(new float[] { 0.8f, 0.2f });
		assertEquals(Arrays.asList("Smoker", "Xray", "Dyspnoea", "Asia", "Tuberculosis", "LungCancer", "Bronchitis",
				"TuberculosisOrCancer"), names(EvidenceTreeOrder.EVIDENCE_FIRST.sort(nodes)));

		// no evidence left: graph position again
		for (String name : new String[] { "Dyspnoea", "Xray", "Smoker" }) {
			f.node(name).resetLikelihood();
			f.node(name).resetEvidence();
		}
		assertEquals(GRAPH, names(EvidenceTreeOrder.EVIDENCE_FIRST.sort(nodes)));
	}

	@Test
	public void onlyEvidenceFirstDependsOnEvidence() {
		for (EvidenceTreeOrder order : EvidenceTreeOrder.values()) {
			assertEquals(order == EvidenceTreeOrder.EVIDENCE_FIRST, order.dependsOnEvidence());
		}
	}

	// ------------------------------------------------------------------ the tree

	@Test
	public void treeIsInGraphPositionOrderByDefault() throws Exception {
		Fixture f = compiledTree();
		assertSame(EvidenceTreeOrder.GRAPH_POSITION, f.tree.getOrder());
		assertEquals(GRAPH, f.rows());
	}

	@Test
	public void treeFollowsThePreferenceUnlessItHasItsOwnOrder() throws Exception {
		Fixture f = compiledTree();
		EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.FILE_ORDER);
		f.tree.updateTree(false);
		assertEquals(FILE, f.rows());

		f.tree.setOrder(EvidenceTreeOrder.ALPHABETICAL);
		assertEquals(ALPHABETICAL, f.rows());
		EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.GRAPH_POSITION);
		f.tree.updateTree(false);
		assertEquals("a tree's own order wins", ALPHABETICAL, f.rows());

		f.tree.setOrder(null);
		assertEquals(GRAPH, f.rows());
	}

	@Test
	public void sortingKeepsExpandedRowsSelectionAndStateRows() throws Exception {
		Fixture f = compiledTree();
		// the user collapses Smoker and selects a state of LungCancer
		f.tree.collapsePath(f.path("Smoker"));
		DefaultMutableTreeNode lungCancer = f.row("LungCancer");
		TreePath state = new TreePath(((DefaultMutableTreeNode) lungCancer.getChildAt(1)).getPath());
		f.tree.setSelectionPath(state);

		f.tree.setOrder(EvidenceTreeOrder.ALPHABETICAL);
		assertEquals(ALPHABETICAL, f.rows());
		assertSame("rows are moved, not rebuilt", lungCancer, f.row("LungCancer"));
		assertFalse(f.tree.isExpanded(f.path("Smoker")));
		for (String name : ALPHABETICAL) {
			if (!name.equals("Smoker")) {
				assertTrue(name + " expanded", f.tree.isExpanded(f.path(name)));
			}
		}
		assertEquals(state, f.tree.getSelectionPath());

		// a rebuild (as after propagation) keeps the collapsed row and the selected node
		f.tree.updateTree(false);
		assertFalse(f.tree.isExpanded(f.path("Smoker")));
		assertTrue(f.tree.isExpanded(f.path("Asia")));
		assertEquals(f.path("LungCancer"), f.tree.getSelectionPath());

		// and expand all / collapse all still reach every row, whatever the order
		f.tree.collapseTree();
		f.tree.updateTree(false);
		for (String name : ALPHABETICAL) {
			assertFalse(name + " collapsed", f.tree.isExpanded(f.path(name)));
		}
		f.tree.expandTree();
		f.tree.updateTree(false);
		for (String name : ALPHABETICAL) {
			assertTrue(name + " expanded", f.tree.isExpanded(f.path(name)));
		}
	}

	@Test
	public void evidenceFromTheTreeMovesTheNodeUpAtOnce() throws Exception {
		Fixture f = compiledTree();
		f.tree.setOrder(EvidenceTreeOrder.EVIDENCE_FIRST);
		assertEquals(GRAPH, f.rows());

		// a finding entered as from the canvas or a double-click: "yes" of Dyspnoea
		ProbabilisticNode dyspnoea = f.node("Dyspnoea");
		f.tree.selectTreeItemByState(dyspnoea, dyspnoea.getStateAt(0));
		assertTrue(dyspnoea.hasEvidence());
		assertEquals(0, dyspnoea.getEvidence());
		List<String> expected = new ArrayList<String>(GRAPH);
		expected.remove("Dyspnoea");
		expected.add(0, "Dyspnoea");
		assertEquals(expected, f.rows());

		// the row still shows the finding entered, not yet propagated, on the right state
		DefaultMutableTreeNode row = f.row("Dyspnoea");
		assertEquals(dyspnoea.getStateAt(0) + ": 100", ((DefaultMutableTreeNode) row.getChildAt(0)).getUserObject());
		assertEquals(dyspnoea.getStateAt(1) + ": 0", ((DefaultMutableTreeNode) row.getChildAt(1)).getUserObject());

		// a second finding: the evidence nodes are by graph position among themselves
		ProbabilisticNode asia = f.node("Asia");
		f.tree.selectTreeItemByState(asia, asia.getStateAt(1));
		assertEquals(1, asia.getEvidence());
		assertEquals(Arrays.asList("Asia", "Dyspnoea"), f.rows().subList(0, 2));

		// propagation rebuilds the tree, in the same order
		f.algorithm.propagate();
		f.tree.updateTree(false);
		assertEquals(Arrays.asList("Asia", "Dyspnoea"), f.rows().subList(0, 2));

		// removing the evidence puts them back
		f.algorithm.reset();
		f.tree.updateTree(true);
		assertEquals(GRAPH, f.rows());
	}

	@Test
	public void otherOrdersDoNotMoveRowsOnEvidence() throws Exception {
		Fixture f = compiledTree();
		f.tree.setOrder(EvidenceTreeOrder.GRAPH_POSITION);
		ProbabilisticNode dyspnoea = f.node("Dyspnoea");
		f.tree.selectTreeItemByState(dyspnoea, dyspnoea.getStateAt(0));
		assertEquals(GRAPH, f.rows());
	}

	@Test
	public void selectingByNodeFindsTheRowInAnyOrder() throws Exception {
		Fixture f = compiledTree();
		for (EvidenceTreeOrder order : EvidenceTreeOrder.values()) {
			f.tree.setOrder(order);
			for (Node node : f.net.getNodesCopy()) {
				f.tree.selectTreeItemByNode(node);
				DefaultMutableTreeNode selected = (DefaultMutableTreeNode) f.tree.getSelectionPath()
						.getLastPathComponent();
				assertSame(order + " " + node, node, f.tree.getNodeMap(selected));
			}
		}
	}

	// ------------------------------------------------------------------ preference

	@Test
	public void preferenceDefaultsToGraphPositionAndIsSaved() {
		assertSame(EvidenceTreeOrder.GRAPH_POSITION, EvidenceTreeOrder.DEFAULT);
		assertSame(EvidenceTreeOrder.DEFAULT, EvidenceTreeOrder.getPreferred());
		assertEquals(null, scratch.get(EvidenceTreeOrder.KEY, null));

		EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.EVIDENCE_FIRST);
		assertSame(EvidenceTreeOrder.EVIDENCE_FIRST, EvidenceTreeOrder.getPreferred());
		assertEquals("EVIDENCE_FIRST", scratch.get(EvidenceTreeOrder.KEY, null));

		// read back from the store, as after a restart
		EvidenceTreeOrder.usePreferencesForTests(scratch);
		assertSame(EvidenceTreeOrder.EVIDENCE_FIRST, EvidenceTreeOrder.getPreferred());

		EvidenceTreeOrder.setPreferred(null);
		assertSame(EvidenceTreeOrder.DEFAULT, EvidenceTreeOrder.getPreferred());
	}

	@Test
	public void unknownSavedValueFallsBackToTheDefault() {
		scratch.put(EvidenceTreeOrder.KEY, "SHUFFLED");
		EvidenceTreeOrder.usePreferencesForTests(scratch);
		assertSame(EvidenceTreeOrder.DEFAULT, EvidenceTreeOrder.getPreferred());
		assertSame(EvidenceTreeOrder.DEFAULT, EvidenceTreeOrder.parse(null));
		assertSame(EvidenceTreeOrder.ALPHABETICAL, EvidenceTreeOrder.parse("ALPHABETICAL"));
	}

	// ------------------------------------------------------------------ controls

	@Test
	public void menuAndDropDownHaveEnglishAndPortugueseTexts() {
		ResourceBundle en = ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH);
		ResourceBundle pt = ResourceBundle.getBundle(BUNDLE, new Locale("pt"));

		JMenu menu = EvidenceTreeOrderControls.createMenu(en);
		assertEquals("Evidence Tree Order", menu.getText());
		assertEquals('E', menu.getMnemonic());
		assertEquals(4, menu.getItemCount());
		assertEquals("Graph Position", menu.getItem(0).getText());
		assertEquals("Alphabetical", menu.getItem(1).getText());
		assertEquals("Evidence First", menu.getItem(2).getText());
		assertEquals("File Order", menu.getItem(3).getText());

		JMenu menuPt = EvidenceTreeOrderControls.createMenu(pt);
		assertEquals("Ordem da Árvore de Evidências", menuPt.getText());
		assertEquals("Posição no Grafo", menuPt.getItem(0).getText());
		assertEquals("Alfabética", menuPt.getItem(1).getText());
		assertEquals("Evidências Primeiro", menuPt.getItem(2).getText());
		assertEquals("Ordem do Arquivo", menuPt.getItem(3).getText());

		// every item has a mnemonic of its own, in both languages
		for (JMenu m : new JMenu[] { menu, menuPt }) {
			java.util.Set<Integer> mnemonics = new java.util.HashSet<Integer>();
			for (int i = 0; i < m.getItemCount(); i++) {
				assertTrue(mnemonics.add(m.getItem(i).getMnemonic()));
			}
		}

		JComboBox<EvidenceTreeOrder> box = EvidenceTreeOrderControls.createComboBox(pt);
		assertEquals("Ordem da Árvore de Evidências", box.getToolTipText());
	}

	/** The window of Core 5.0 has <i>Observed nodes on top</i> beside the order (#2989). */
	@Test
	public void theNewWindowHasThreeOrdersAndObservedOnTop() {
		String before = System.getProperty(WindowStyle.PROPERTY);
		System.setProperty(WindowStyle.PROPERTY, "new");
		try {
			EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.EVIDENCE_FIRST); // chosen in today's window
			assertSame(EvidenceTreeOrder.GRAPH_POSITION, EvidenceTreeOrder.getListOrder());
			assertTrue(EvidenceTreeOrder.isObservedOnTop());
			ResourceBundle words = ResourceBundle.getBundle(BUNDLE);
			JMenu menu = EvidenceTreeOrderControls.createMenu(words);
			assertEquals(5, menu.getItemCount());
			assertEquals(words.getString("listOrderCanvas"), menu.getItem(0).getText());
			assertEquals(words.getString("listOrderFile"), menu.getItem(2).getText());
			assertEquals(words.getString("listObservedOnTop"), menu.getItem(4).getText());
			assertTrue(menu.getItem(0).isSelected() && menu.getItem(4).isSelected());

			menu.getItem(1).doClick();
			assertSame(EvidenceTreeOrder.ALPHABETICAL, EvidenceTreeOrder.getPreferred());
			assertTrue("one doesn't change the other", EvidenceTreeOrder.isObservedOnTop());
			menu.getItem(4).doClick();
			assertFalse(EvidenceTreeOrder.isObservedOnTop());
			assertSame(EvidenceTreeOrder.ALPHABETICAL, EvidenceTreeOrder.getPreferred());

			EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.EVIDENCE_FIRST);
			EvidenceTreeOrder.setObservedOnTop(false);
			assertSame("today's window follows too", EvidenceTreeOrder.GRAPH_POSITION, EvidenceTreeOrder.getPreferred());
			assertEquals(3, EvidenceTreeOrderControls.createComboBox(words).getItemCount());
		} finally {
			if (before == null) {
				System.clearProperty(WindowStyle.PROPERTY);
			} else {
				System.setProperty(WindowStyle.PROPERTY, before);
			}
		}
	}

	@Test
	public void menuTicksTheChoiceAndSavesAClick() {
		JMenu menu = EvidenceTreeOrderControls.createMenu(ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH));
		assertTrue(menu.getItem(0).isSelected());

		menu.getItem(1).doClick();
		assertSame(EvidenceTreeOrder.ALPHABETICAL, EvidenceTreeOrder.getPreferred());
		assertEquals("ALPHABETICAL", scratch.get(EvidenceTreeOrder.KEY, null));

		// changed elsewhere (the drop-down): the tick follows when the menu opens
		EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.FILE_ORDER);
		EvidenceTreeOrderControls.syncMenu(menu);
		assertTrue(menu.getItem(3).isSelected());
		assertFalse(menu.getItem(1).isSelected());
	}

	@Test
	public void dropDownShowsTheChoiceAndSortsOpenTrees() throws Exception {
		Fixture f = compiledTree();
		JComboBox<EvidenceTreeOrder> box = EvidenceTreeOrderControls.createComboBox(
				ResourceBundle.getBundle(BUNDLE, Locale.ENGLISH));
		assertSame(EvidenceTreeOrder.GRAPH_POSITION, box.getSelectedItem());

		box.setSelectedItem(EvidenceTreeOrder.FILE_ORDER);
		assertSame(EvidenceTreeOrder.FILE_ORDER, EvidenceTreeOrder.getPreferred());

		// what apply() does for each open window, on a panel holding the tree and a box
		JPanel window = new JPanel();
		window.add(f.tree);
		window.add(box);
		EvidenceTreeOrder.setPreferred(EvidenceTreeOrder.ALPHABETICAL);
		EvidenceTreeOrderControls.refresh(window);
		assertEquals(ALPHABETICAL, f.rows());
		assertSame(EvidenceTreeOrder.ALPHABETICAL, box.getSelectedItem());
	}
}
