package unbbayes.gui.mebn.extension.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.nio.file.Files;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.mebn.plugin.ontology.ImportRefusedException;
import unbbayes.io.mebn.UbfIO2RL;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** What the tabs change in a PR-OWL 2 RL model is still there after saving and opening it (#2217). */
public class Prowl2RlTabsKeptTest {

	private static final String LINK = "http://example.org/a#b";

	@Rule
	public TemporaryFolder temporary = new TemporaryFolder();

	private static MultiEntityBayesianNetwork savedAndOpened(File file, MultiEntityBayesianNetwork model) throws Exception {
		UbfIO2RL.getInstance().saveMebn(file, model);
		return UbfIO2RL.getInstance().loadMebn(file);
	}

	private File ontology(File folder) throws Exception {
		File file = new File(folder, "other.owl");
		Files.write(file.toPath(), ("<?xml version=\"1.0\"?><rdf:RDF xmlns:rdf=\"http://www.w3.org/1999/02/22-rdf-syntax-ns#\" "
				+ "xmlns:owl=\"http://www.w3.org/2002/07/owl#\"><owl:Ontology rdf:about=\"http://example.org/other\"/></rdf:RDF>")
				.getBytes("UTF-8"));
		return file;
	}

	private static long imports(MultiEntityBayesianNetwork model) {
		return ProtegeOntology.of(model).getOntology().getImports().stream()
				.filter(one -> "http://example.org/other".equals(one.getAddress())).count();
	}

	@Test
	public void linksAndImportsAreKept() throws Exception {
		MultiEntityBayesianNetwork model = new MultiEntityBayesianNetwork("Things");
		MFrag mfrag = new MFrag("Things_MFrag", model);
		model.addDomainMFrag(mfrag);
		ResidentNode node = new ResidentNode("Thing", mfrag);
		mfrag.addResidentNode(node);
		File file = new File(temporary.newFolder("model"), "Things.ubf");
		UbfIO2RL.getInstance().saveMebn(file, model); // the new model is in an ontology from now on
		ProtegeOntology tabs = ProtegeOntology.of(model);
		tabs.setProperty(node, LINK);
		node.setName("Renamed");
		assertEquals(LINK, tabs.getProperty(node));
		try {
			tabs.addImport(tabs.getOntology(), ontology(temporary.newFolder("elsewhere")).toURI());
			fail("it wouldn't be found");
		} catch (ImportRefusedException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(file.getParent()));
		}
		assertEquals(0, imports(model));
		tabs.addImport(tabs.getOntology(), ontology(file.getParentFile()).toURI());

		MultiEntityBayesianNetwork opened = savedAndOpened(file, model);
		assertEquals(LINK, ProtegeOntology.of(opened).getProperty(opened.getDomainResidentNode("Renamed")));
		assertEquals(1, imports(opened));
	}
}
