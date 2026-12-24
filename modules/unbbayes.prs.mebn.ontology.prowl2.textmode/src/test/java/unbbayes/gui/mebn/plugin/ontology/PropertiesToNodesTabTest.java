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
import org.semanticweb.owlapi.model.IRI;

import unbbayes.gui.mebn.extension.prowl2.Prowl2Tabs;
import unbbayes.gui.mebn.plugin.ontology.PropertiesToNodesTab.Row;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;

/** The <i>Properties to nodes</i> tab without a window: what the table says, and what its buttons change (#2217). */
public class PropertiesToNodesTabTest {

	private static final IRI OTHER = IRI.create("http://example.org/other#hasReport");

	@Rule
	public final EnglishRule english = new EnglishRule();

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

			view.remove.doClick(0);
			assertEquals("Remove the link between " + node.getName() + " and the property " + property
					+ "? How its arguments fit is removed too. This can't be undone.", question);
			assertEquals("cancelled", 2, editor.edits);
			yes = true;
			view.remove.doClick(0);
			assertNull(IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node));
			assertTrue(IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, one) == null
					|| IRIAwareMultiEntityBayesianNetwork.getIsSubjectFromMEBN(model, one).isEmpty());
		});
	}
}
