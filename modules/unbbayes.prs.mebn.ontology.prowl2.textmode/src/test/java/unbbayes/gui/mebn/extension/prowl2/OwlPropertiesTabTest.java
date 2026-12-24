package unbbayes.gui.mebn.extension.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;

import java.awt.datatransfer.DataFlavor;
import java.awt.datatransfer.StringSelection;
import java.awt.event.KeyEvent;
import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLProperty;

import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
import unbbayes.gui.mebn.plugin.EditorContext;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.prowl2.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.prowl2.OWLPropertyDTO;

/** The <i>OWL properties</i> tab without a window: what it lists, and what a drop on the canvas makes (#2217). */
public class OwlPropertiesTabTest {

	private MultiEntityBayesianNetwork model;
	@Rule
	public final EnglishRule english = new EnglishRule();

	private final FakeEditor editor = new FakeEditor();

	@Before
	public void load() throws Exception {
		File file = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		model = (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
	}

	private EditorContext context() {
		return editor.context(model);
	}

	private OwlPropertiesTab.View view() {
		return new OwlPropertiesTab.View(context(), new PropertyDrop(context()));
	}

	private static List<String> names(OwlPropertiesTab.View view) {
		List<String> names = new ArrayList<String>();
		for (int i = 0; i < view.list.getModel().getSize(); i++) {
			names.add(Ontologies.name(view.list.getModel().getElementAt(i).getIRI()));
		}
		return names;
	}

	private List<OWLProperty> ofTheModel() {
		List<OWLProperty> found = new ArrayList<OWLProperty>();
		for (OWLProperty property : Ontologies.properties(model)) {
			if (!Ontologies.isProwlItself(property)) {
				found.add(property);
			}
		}
		return found;
	}

	/** @return the model's properties whose name no node has yet */
	private List<OWLProperty> free() {
		List<OWLProperty> found = ofTheModel();
		for (ResidentNode node : Ontologies.nodes(model)) {
			found.removeIf(property -> Ontologies.name(property.getIRI()).equals(node.getName()));
		}
		return found;
	}

	@Test
	public void onlyAModelInAnOntologyHasTheTab() {
		assertTrue(new OwlPropertiesTab().isFor(model));
		assertFalse(new OwlPropertiesTab().isFor(new MultiEntityBayesianNetwork("NoOntology")));
	}

	@Test
	public void theListShowsTheModelsPropertiesAndPrOwlsOnlyWhenAsked() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			OwlPropertiesTab.View view = view();
			List<String> own = names(view);
			assertFalse(own.isEmpty());
			assertFalse(own.contains("hasArgument"));
			assertEquals("without rdfs:range and owl:topObjectProperty, which the file names too", 16, own.size());
			List<String> sorted = new ArrayList<String>(own);
			sorted.sort(String.CASE_INSENSITIVE_ORDER);
			assertEquals("by name", sorted, own);

			view.prowlItself.doClick(0);
			assertTrue(names(view).contains("hasArgument"));
			assertTrue(names(view).containsAll(own));
			view.prowlItself.doClick(0);
			assertEquals(own, names(view));

			view.filter.setText(own.get(0).toUpperCase());
			assertTrue(names(view).contains(own.get(0)));
			view.filter.setText("no property has this name");
			assertEquals(Collections.emptyList(), names(view));
		});
	}

	@Test
	public void rdfTypeIsThereWhenTheOptionsSaySo() {
		assertFalse(Ontologies.properties(model).stream().anyMatch(p -> Ontologies.name(p.getIRI()).equals("rdf:type")));
		model.addProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY, true);
		assertTrue(Ontologies.properties(model).stream().anyMatch(p -> Ontologies.name(p.getIRI()).equals("rdf:type")));
	}

	@Test
	public void aDroppedPropertyBecomesALinkedYesOrNoNode() throws Exception {
		OWLProperty property = free().get(0);
		PropertyDrop drop = new PropertyDrop(context());
		assertTrue(drop.accepts(OWLPropertyDTO.DEFAULT_DATA_FLAVORS));
		assertTrue(drop.drop(OWLPropertyDTO.newInstance(Collections.singleton(property)), 120, 80));
		ResidentNode node = editor.added.get(0);
		assertEquals(Ontologies.name(property.getIRI()), node.getName());
		assertEquals(IResidentNode.BOOLEAN_RV_STATES, node.getTypeOfStates());
		assertEquals(3, node.getPossibleValueLinkList().size());
		assertEquals(120, node.getPosition().getX(), 0);
		assertEquals(80, node.getPosition().getY(), 0);
		assertEquals(property.getIRI(), IRIAwareMultiEntityBayesianNetwork.getDefineUncertaintyFromMEBN(model, node));
		assertEquals("the link is an edit, so the model counts as changed", 1, editor.edits);
	}

	/** One that can't be a node doesn't stop the others; one note tells the user why, and the first new node is selected. */
	@Test
	public void severalLandBelowEachOther() throws Exception {
		List<OWLProperty> three = free().subList(0, 3);
		String other = Ontologies.name(three.get(1).getIRI());
		editor.refused = other;
		assertTrue(new PropertyDrop(context()).drop(OWLPropertyDTO.newInstance(three), 100, 50));
		assertEquals(2, editor.added.size());
		assertEquals(50 + PropertyDrop.STEP, editor.added.get(1).getPosition().getY(), 0);
		assertSame(editor.added.get(0), editor.selected);
		String mfrag = context().getCurrentMFrag().getName();
		assertEquals("2 nodes added to " + mfrag + ". 1 wasn't.", editor.said);
		assertEquals("2 of the 3 nodes were added. " + other + " wasn't: taken", editor.note);
	}

	@Test
	public void theNoteSaysWhichMFragHasTheName() throws Exception {
		List<OWLProperty> two = free().subList(0, 2);
		String name = Ontologies.name(two.get(0).getIRI());
		MFrag elsewhere = model.getDomainMFragList().get(1);
		elsewhere.addResidentNode(new ResidentNode(name, elsewhere));
		PropertyDrop drop = new PropertyDrop(context());
		assertEquals(1, drop.addAll(two, null));
		assertEquals("1 of the 2 nodes was added. " + name + " wasn't: there is already a node with this name, in " + elsewhere.getName() + ".",
				editor.note);
		assertEquals(0, drop.addAll(two.subList(0, 1), null));
		assertTrue(editor.note, editor.note.startsWith("The node wasn't added. " + name));
		assertEquals(1, drop.addAll(free().subList(2, 3), null));
		assertNull("the note was about an earlier drop", editor.note);
	}

	/** A note with all of a long selection would hide the canvas. */
	@Test
	public void theNoteNamesOnlyTheFirstOfMany() throws Exception {
		List<OWLProperty> taken = ofTheModel();
		taken.removeAll(free());
		assertTrue(taken.size() > PropertyDrop.NAMED + 1);
		assertEquals(0, new PropertyDrop(context()).addAll(taken, null));
		assertTrue(editor.note, editor.note.startsWith("None of the " + taken.size() + " nodes was added. "));
		assertTrue(editor.note, editor.note.endsWith("And " + (taken.size() - PropertyDrop.NAMED) + " more weren't."));
		assertEquals(PropertyDrop.NAMED, editor.note.split("there is already").length - 1);
	}

	@Test
	public void enterAddsTheSelectedOnesUnlessEditingIsPaused() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			OwlPropertiesTab.View view = view();
			for (OWLProperty property : free().subList(0, 2)) {
				view.list.addSelectionInterval(ofTheModel().indexOf(property), ofTheModel().indexOf(property));
			}
			Object key = view.list.getInputMap().get(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));
			editor.paused = true;
			view.list.getActionMap().get(key).actionPerformed(null);
			assertTrue(editor.added.isEmpty());
			editor.paused = false;
			view.list.getActionMap().get(key).actionPerformed(null);
			assertEquals(2, editor.added.size());
		});
	}

	@Test
	public void theFilterCountsWhatTheListHasAndAPropertyWithANodeSaysSo() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			OwlPropertiesTab.View view = view();
			int own = view.list.getModel().getSize();
			assertEquals("Filter " + own + " properties", view.filter.getClientProperty("JTextField.placeholderText"));
			view.filter.setText("no property has this name");
			assertEquals("Filter " + own + " properties", view.filter.getClientProperty("JTextField.placeholderText"));
			view.filter.setText("");
			view.prowlItself.doClick(0);
			int all = view.list.getModel().getSize();
			assertEquals("Show PR-OWL's own (" + (all - own) + ")", view.prowlItself.getText());
			assertEquals("Filter " + all + " properties", view.filter.getClientProperty("JTextField.placeholderText"));

			java.util.Set<org.semanticweb.owlapi.model.IRI> linked = Ontologies.linked(model);
			assertFalse(linked.isEmpty());
			for (int i = 0; i < all; i++) {
				OWLProperty property = view.list.getModel().getElementAt(i);
				String kind = view.list.getCellRenderer().getListCellRendererComponent(view.list, property, i, false, false)
						.getAccessibleContext().getAccessibleDescription();
				assertEquals(property.toString(), linked.contains(property.getIRI()), kind.endsWith("has a node"));
			}
		});
	}

	@Test
	public void whatIsNotAPropertyIsLeftToOthers() throws Exception {
		PropertyDrop drop = new PropertyDrop(context());
		assertFalse(drop.accepts(new DataFlavor[] {DataFlavor.stringFlavor}));
		assertFalse(drop.accepts(new StringSelection("x").getTransferDataFlavors()));
		assertFalse(drop.drop(OWLPropertyDTO.newInstance(Arrays.asList("x")), 0, 0));
		assertTrue(editor.added.isEmpty());
	}
}
