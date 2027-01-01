package unbbayes.gui.mebn.plugin.ontology;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JComponent;
import javax.swing.JTable;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.owlapi.model.IRI;

import unbbayes.gui.mebn.extension.prowl2.Prowl2Tabs;
import unbbayes.gui.mebn.plugin.ontology.PropertiesToNodesTab.Row;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/** The <i>Properties to nodes</i> tab without a window: what the table says, and what its buttons change (#2217). */
public class PropertiesToNodesTabTest {

	private static final IRI OTHER = IRI.create("http://example.org/other#hasReport");

	@Rule
	public final EnglishRule english = new EnglishRule();
	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final FakeEditor editor = new FakeEditor();
	private MultiEntityBayesianNetwork model;
	private String chosen;
	private Runnable matching;
	private boolean yes;
	private String question;

	@Before
	public void load() throws Exception {
		File file = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		model = (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
	}

	private ModelOntology ontology() {
		OntologyTab tab = new Prowl2Tabs.Imports();
		return tab.ontologyOf(model);
	}

	private PropertiesToNodesTab.View view() {
		return new PropertiesToNodesTab.View(editor.context(model), ontology()) {
			private static final long serialVersionUID = 1L;

			@Override
			String askProperty() {
				return chosen;
			}

			@Override
			void askArguments(ResidentNode node) {
				matching.run();
			}

			@Override
			boolean confirms(String words) {
				question = words;
				return yes;
			}
		};
	}

	private ResidentNode withArguments(int n) {
		for (ResidentNode node : OntologyTab.nodes(model)) {
			if (node.getArgumentList().size() == n) {
				return node;
			}
		}
		throw new AssertionError("no node with " + n + " arguments");
	}

	private void forget(ResidentNode node) {
		for (Argument argument : node.getArgumentList()) {
			IRIAwareMultiEntityBayesianNetwork.clearSubjectMappingOfMEBN(model, argument);
			IRIAwareMultiEntityBayesianNetwork.clearObjectMappingOfMEBN(model, argument);
		}
	}

	private static int rowOf(JTable table, ResidentNode node) {
		for (int i = 0; i < table.getRowCount(); i++) {
			String words = table.getValueAt(i, 0).toString();
			if (words.equals(node.getName()) || words.startsWith(node.getName() + "(")) {
				return i;
			}
		}
		throw new AssertionError(node + " isn't in the table");
	}

	@Test
	public void theWordsSayHowEachArgumentFits() {
		ResidentNode node = withArguments(2);
		Argument one = node.getArgumentList().get(0), two = node.getArgumentList().get(1);
		String a = one.getOVariable().getName(), b = two.getOVariable().getName();
		IRI property = IRI.create("http://example.org/other#hasSpeed");
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, null);
		forget(node);
		Row row = new Row(ontology(), node);
		assertEquals(node.getName() + "(" + a + ", " + b + ")", row.nodeWords());
		assertEquals("None", row.propertyWords());
		assertEquals("", row.argumentWords());
		assertFalse("a node without a property is no warning", row.isWarning());

		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, property);
		row = new Row(ontology(), node);
		assertEquals("hasSpeed", row.propertyWords());
		assertEquals("Not said", row.argumentWords());
		assertTrue(row.isWarning());

		IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, one, property);
		row = new Row(ontology(), node);
		assertEquals(a + " is the subject", row.said);
		assertEquals(b + ": Not said", row.missing);
		IRIAwareMultiEntityBayesianNetwork.addObjectToMEBN(model, two, property);
		row = new Row(ontology(), node);
		assertEquals(a + " is the subject, " + b + " is the object", row.argumentWords());
		assertFalse(row.isWarning());

		forget(node);
		IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, one, OTHER);
		IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, two, property);
		assertEquals(a + ": hasReport, " + b + " is the subject", new Row(ontology(), node).argumentWords());
	}

	/** Its facts are never read, as those of a node just dropped, which has no arguments yet. */
	@Test
	public void aPropertyWithoutArgumentsIsAWarning() {
		ResidentNode node = withArguments(2);
		new ArrayList<Argument>(node.getArgumentList()).forEach(node::removeArgument);
		assertTrue(node.getArgumentList().isEmpty());
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, OTHER);
		Row row = new Row(ontology(), node);
		assertTrue(row.isWarning());
		assertEquals("No arguments yet", row.argumentWords());
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, null);
		assertFalse(new Row(ontology(), node).isWarning());
	}

	private MultiEntityBayesianNetwork savedAndOpened(MultiEntityBayesianNetwork saved) throws Exception {
		File file = new File(folder.getRoot(), "saved.owl");
		OWLAPICompatiblePROWL2IO.newInstance().saveMebn(file, saved);
		return (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
	}

	/** The link was found by the node's name, which had changed. */
	@Test
	public void aRenamedNodeKeepsItsProperty() throws Exception {
		ResidentNode node = withArguments(2);
		String old = node.getName();
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, OTHER);
		int nodes = OntologyTab.nodes(model).size();
		node.setName("Renamed");
		assertEquals(OTHER.toString(), new Row(ontology(), node).property);
		model = savedAndOpened(model);
		assertEquals(OTHER, IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, model.getDomainResidentNode("Renamed")));
		assertNull(model.getDomainResidentNode(old));
		assertEquals(nodes, OntologyTab.nodes(model).size());
	}

	/** Nodes with the same name are equal, so the new one had the old one's link. */
	@Test
	public void aNewNodeWithTheNameOfADeletedOneHasNoProperty() throws Exception {
		ResidentNode old = withArguments(1);
		MFrag mfrag = old.getMFrag();
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, old, OTHER);
		old.delete();
		ResidentNode fresh = ontology().createNode(old.getName(), mfrag);
		mfrag.addResidentNode(fresh);
		assertNull(new Row(ontology(), fresh).property);
		model = savedAndOpened(model);
		assertNull(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, model.getDomainResidentNode(old.getName())));
	}

	/** A new model isn't of PR-OWL 2's own class, also not after it is saved as one. */
	@Test
	public void theLinksOfAModelThatWasMadeAsPlainMebnFollowTheNodesToo() throws Exception {
		MultiEntityBayesianNetwork plain = new MultiEntityBayesianNetwork("Plain");
		MFrag mfrag = new MFrag("Things_MFrag", plain);
		plain.addDomainMFrag(mfrag);
		ResidentNode node = new ResidentNode("Thing", mfrag);
		mfrag.addResidentNode(node);
		assertNull(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(plain, node));
		IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(plain, node, OTHER);
		node.setName("Renamed");
		assertEquals(OTHER, IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(plain, node));
		assertNull(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(plain, new ResidentNode("Renamed", mfrag)));
		MultiEntityBayesianNetwork again = savedAndOpened(plain);
		assertEquals(OTHER, IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(again, again.getDomainResidentNode("Renamed")));
	}

	@Test
	public void everyResidentNodeHasARowAndTheWarningsAreCounted() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			PropertiesToNodesTab.View view = view();
			List<String> names = new ArrayList<String>();
			int warnings = 0;
			for (ResidentNode node : OntologyTab.nodes(model)) {
				Row row = new Row(ontology(), node);
				names.add(row.nodeWords());
				warnings += row.isWarning() ? 1 : 0;
			}
			assertTrue("the example has some", warnings > 0);
			assertEquals(names.size(), view.table.getRowCount());
			for (int i = 0; i < names.size(); i++) {
				assertEquals(names.get(i), view.table.getValueAt(i, 0));
			}
			assertEquals(names.size() + " nodes, " + warnings + " to look at.", view.count.getText());
			for (ResidentNode node : OntologyTab.nodes(model)) {
				IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, null);
			}
			view.fill();
			assertEquals(names.size() + " nodes.", view.count.getText());
		});
	}

	@Test
	public void theButtonsFollowTheRowAndThePause() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode node = withArguments(2);
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, null);
			PropertiesToNodesTab.View view = view();
			assertFalse(view.choose.isEnabled());
			int row = rowOf(view.table, node);
			view.table.setRowSelectionInterval(row, row);
			assertTrue(view.choose.isEnabled());
			assertFalse(view.match.isEnabled());
			assertFalse(view.remove.isEnabled());
			IRIAwareMultiEntityBayesianNetwork.addDefineUncertaintyToMEBN(model, node, OTHER);
			view.fill();
			assertEquals("the same node stays selected", row, view.table.getSelectedRow());
			assertTrue(view.match.isEnabled() && view.remove.isEnabled());
			editor.paused = true;
			editor.listeners.forEach(listener -> listener.editingPausedChanged());
			assertFalse(view.choose.isEnabled() || view.match.isEnabled() || view.remove.isEnabled());
		});
	}

	@Test
	public void theNodeOfTheEditorIsSelectedAndEnterGoesBackToIt() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode node = OntologyTab.nodes(model).get(2);
			editor.selected = node;
			PropertiesToNodesTab.View view = view();
			assertEquals(rowOf(view.table, node), view.table.getSelectedRow());
			view.table.setRowSelectionInterval(0, 0);
			Object key = view.table.getInputMap(JComponent.WHEN_ANCESTOR_OF_FOCUSED_COMPONENT)
					.get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
			view.table.getActionMap().get(key).actionPerformed(null);
			assertSame(OntologyTab.nodes(model).get(0), editor.selected);
		});
	}

	@Test
	public void theButtonsChangeTheModelOnlyWhenTheUserSaysSo() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ResidentNode node = withArguments(2);
			Argument one = node.getArgumentList().get(0);
			forget(node);
			editor.selected = node;
			PropertiesToNodesTab.View view = view();
			view.choose.doClick(0);
			assertEquals("cancelled", 0, editor.edits);
			chosen = OntologyTab.properties(ontology()).get(0).getAddress();
			view.choose.doClick(0);
			assertEquals(1, editor.edits);
			assertEquals(IRI.create(chosen), IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node));
			String property = OwlProperty.nameOf(chosen);
			assertEquals(property, view.table.getValueAt(view.table.getSelectedRow(), 1));

			matching = () -> { };
			view.match.doClick(0);
			assertEquals("cancelled", 1, editor.edits);
			matching = () -> IRIAwareMultiEntityBayesianNetwork.addSubjectToMEBN(model, one, IRI.create(chosen));
			view.match.doClick(0);
			assertEquals(2, editor.edits);
			assertTrue(view.table.getValueAt(view.table.getSelectedRow(), 2).toString().contains(" is the subject, "));

			String first = chosen;
			chosen = OntologyTab.properties(ontology()).get(1).getAddress();
			view.choose.doClick(0);
			assertEquals("how an argument fits the old property says nothing about the new one", "Not said",
					view.table.getValueAt(view.table.getSelectedRow(), 2));
			chosen = first;
			view.choose.doClick(0);
			assertEquals(4, editor.edits);

			view.remove.doClick(0);
			assertEquals("Remove the link between " + node.getName() + " and the property " + property
					+ "? How its arguments fit is removed too. This can't be undone.", question);
			assertEquals("cancelled", 4, editor.edits);
			yes = true;
			view.remove.doClick(0);
			assertNull(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node));
			assertTrue(IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, one) == null
					|| IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, one).isEmpty());
		});
	}
	@Test
	public void thePanelSuggestsTheOnlyArgumentsPlaceAndFillsItWhenAsked() {
		ResidentNode node = null;
		ModelOntology ontology = ontology();
		for (MFrag mfrag : model.getDomainMFragList()) {
			for (ResidentNode one : mfrag.getResidentNodeList()) {
				if (node == null && one.getArgumentList().size() == 1 && ontology.getProperty(one) != null) {
					node = one;
				}
			}
		}
		ontology.clear(node.getArgumentList().get(0));
		OwlPropertyNodePanel.View panel = new OwlPropertyNodePanel.View(editor.context(model), ontology, node);
		panel.addNotify();
		assertTrue("suggested, not filled in", panel.use.isVisible());
		assertTrue(ontology.getSubjectOf(node.getArgumentList().get(0)) == null
				|| ontology.getSubjectOf(node.getArgumentList().get(0)).isEmpty());
		panel.use.doClick();
		assertTrue(ontology.getSubjectOf(node.getArgumentList().get(0)).contains(ontology.getProperty(node)));
		assertFalse(panel.use.isVisible());
		assertTrue(panel.arguments.getText(), panel.arguments.getText().contains("is the subject"));

		// the window writes to the model itself, so the panel tells the editor; a cancel tells it nothing
		ResidentNode matched = node;
		boolean[] cancel = {true};
		OwlPropertyNodePanel.View asking = new OwlPropertyNodePanel.View(editor.context(model), ontology, node) {
			private static final long serialVersionUID = 1L;

			@Override
			void askArguments() {
				if (!cancel[0]) {
					ontology.clear(matched.getArgumentList().get(0));
				}
			}
		};
		asking.addNotify();
		int before = editor.edits;
		asking.match.doClick();
		assertEquals(before, editor.edits);
		cancel[0] = false;
		asking.match.doClick();
		assertEquals(before + 1, editor.edits);
	}

	@Test
	public void theNodesPanelShowsItsPropertyAndChangesIt() {
		ResidentNode node = model.getDomainMFragList().get(0).getResidentNodeList().get(0);
		ModelOntology ontology = ontology();
		OwlPropertyNodePanel.View panel = new OwlPropertyNodePanel.View(editor.context(model), ontology, node) {
			private static final long serialVersionUID = 1L;

			@Override
			String askProperty() {
				return OTHER.toString();
			}

			@Override
			boolean confirms(String words) {
				return yes;
			}
		};
		panel.addNotify();
		panel.change.doClick();
		assertEquals(OTHER.toString(), ontology.getProperty(node));
		editor.paused = true;
		editor.listeners.forEach(listener -> listener.editingPausedChanged());
		assertFalse("editing is paused", panel.change.isEnabled());
		assertFalse("editing is paused", panel.remove.isEnabled());
		editor.paused = false;
		editor.listeners.forEach(listener -> listener.editingPausedChanged());
		assertTrue(panel.remove.isEnabled());
		yes = false;
		panel.remove.doClick();
		assertEquals("Cancel keeps the link", OTHER.toString(), ontology.getProperty(node));
		yes = true;
		panel.remove.doClick();
		assertEquals(null, ontology.getProperty(node));
		assertEquals("None", panel.value.getText());
		assertFalse(panel.remove.isEnabled());
		assertEquals("one edit each, so the model counts as changed", 2, editor.edits);
	}

	@Test
	public void aNodeIsMadeFromAPropertyWithoutAMouse() {
		MFrag mfrag = model.getDomainMFragList().get(1); // not the one the editor shows
		ModelOntology ontology = ontology();
		PropertiesToNodesTab.View tab = new PropertiesToNodesTab.View(editor.context(model), ontology) {
			private static final long serialVersionUID = 1L;

			@Override
			MFrag askMFrag(java.util.List<MFrag> mfrags) {
				return mfrag;
			}
		};
		assertFalse("no property chosen yet", tab.make.isEnabled());
		List<String> taken = OntologyTab.nodes(model).stream().map(ResidentNode::getName).collect(java.util.stream.Collectors.toList());
		int free = 0; // a property that no node is called after
		while (taken.contains(tab.properties.list.getModel().getElementAt(free).getName().replace(':', '_'))) {
			free++;
		}
		OwlProperty property = tab.properties.list.getModel().getElementAt(free);
		String name = property.getName().replace(':', '_');
		tab.properties.list.setSelectedIndex(free);
		assertTrue(tab.make.isEnabled());
		tab.make.doClick();
		assertTrue(editor.added.stream().anyMatch(node -> node.getName().equals(name) && node.getMFrag() == mfrag
				&& property.getAddress().equals(ontology.getProperty(node))));
	}

	@Test
	public void theNodesPanelIsFilledOnTheInterfaceThreadOnceForManyChanges() throws Exception {
		ResidentNode node = model.getDomainMFragList().get(0).getResidentNodeList().get(0);
		List<Boolean> onInterfaceThread = java.util.Collections.synchronizedList(new java.util.ArrayList<>());
		OwlPropertyNodePanel.View panel = new OwlPropertyNodePanel.View(editor.context(model), ontology(), node) {
			private static final long serialVersionUID = 1L;

			@Override
			void fill() {
				super.fill();
				onInterfaceThread.add(javax.swing.SwingUtilities.isEventDispatchThread());
			}
		};
		onInterfaceThread.clear();
		// the interface thread is held until every change is told
		javax.swing.SwingUtilities.invokeAndWait(() -> {
			Thread question = new Thread(() -> java.util.stream.IntStream.range(0, 100).forEach(i -> panel.ontologyListener.run()));
			question.start();
			try {
				question.join();
			} catch (InterruptedException e) {
				throw new IllegalStateException(e);
			}
		});
		javax.swing.SwingUtilities.invokeAndWait(() -> { });
		assertEquals(java.util.Collections.singletonList(true), onInterfaceThread);
	}
}
