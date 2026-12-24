package unbbayes.gui.mebn.plugin.ontology;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingUtilities;

import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.extension.prowl2.Prowl2Tabs;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;

/** The <i>Imports</i> tab without a window (#2217). */
public class ImportsTabTest {

	private static final String NEW = "http://example.org/new.owl";

	@Rule
	public final EnglishRule english = new EnglishRule();
	@Rule
	public final TemporaryFolder folder = new TemporaryFolder();

	private final FakeEditor editor = new FakeEditor();
	private MultiEntityBayesianNetwork model;
	private File file;
	private String address;

	@Before
	public void load() throws Exception {
		File owl = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		model = (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(owl);
		file = folder.newFile("new.owl");
		Files.write(file.toPath(), ("<?xml version=\"1.0\"?>\n<rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
				+ "xmlns:owl=\"http://www.w3.org/2002/07/owl#\"><owl:Ontology rdf:about=\"" + NEW + "\"/>"
				+ "<owl:ObjectProperty rdf:about=\"" + NEW + "#hasColor\"/></rdf:RDF>").getBytes(StandardCharsets.UTF_8));
	}

	private ModelOntology ontology() {
		OntologyTab tab = new Prowl2Tabs.Imports();
		return tab.ontologyOf(model);
	}

	private ImportsTab.View view() {
		return new ImportsTab.View(editor.context(model), ontology()) {
			private static final long serialVersionUID = 1L;

			@Override
			File askFile() {
				return file;
			}

			@Override
			String askAddress() {
				return address;
			}
		};
	}

	private static List<String> rows(ImportsTab.View view) {
		List<String> rows = new ArrayList<String>();
		for (int i = 0; i < view.tree.getRowCount(); i++) {
			rows.add(view.tree.getPathForRow(i).getLastPathComponent().toString());
		}
		return rows;
	}

	@Test
	public void anImportIsAddedAndRemoved() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ImportsTab.View view = view();
			List<String> before = rows(view);
			assertTrue(before.toString(), before.get(0).endsWith("VehicleIdentificationTBox.owl"));
			assertTrue(before.toString(), before.contains("http://www.pr-owl.org/pr-owl2.owl"));
			assertFalse("nothing is selected", view.remove.isEnabled());

			view.addFile.doClick(0);
			assertEquals("", view.problem.getText());
			assertEquals(1, editor.edits);
			assertTrue(rows(view).toString(), rows(view).contains(NEW));
			assertTrue("its properties are the model's to use",
					OntologyTab.properties(ontology()).stream().anyMatch(p -> p.getAddress().equals(NEW + "#hasColor")));

			view.tree.setSelectionRow(0);
			assertFalse("the model's own ontology is no import", view.remove.isEnabled());
			view.tree.setSelectionRow(rows(view).indexOf(NEW));
			view.remove.doClick(0);
			assertEquals(before, rows(view));
			assertFalse(OntologyTab.properties(ontology()).stream().anyMatch(p -> p.getAddress().equals(NEW + "#hasColor")));
		});
	}

	@Test
	public void whatCantBeImportedIsSaidInOneLine() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ImportsTab.View view = view();
			List<String> before = rows(view);
			view.addAddress.doClick(0);
			assertEquals("cancelled", 0, editor.edits);
			address = "not an address";
			view.addAddress.doClick(0);
			assertEquals("not an address isn't an address.", view.problem.getText());
			file = new File(folder.getRoot(), "missing.owl");
			view.addFile.doClick(0);
			assertTrue(view.problem.getText(), view.problem.getText().contains("missing.owl wasn't imported. "));
			assertFalse(view.problem.getText().contains("\n"));
			assertEquals(before, rows(view));
		});
	}

	@Test
	public void aPauseTurnsTheButtonsOff() throws Exception {
		SwingUtilities.invokeAndWait(() -> {
			ImportsTab.View view = view();
			view.tree.setSelectionRow(1);
			assertTrue(view.addFile.isEnabled() && view.addAddress.isEnabled() && view.remove.isEnabled());
			editor.paused = true;
			editor.listeners.forEach(listener -> listener.editingPausedChanged());
			assertFalse(view.addFile.isEnabled() || view.addAddress.isEnabled() || view.remove.isEnabled());
		});
	}
}
