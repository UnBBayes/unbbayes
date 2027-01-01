package unbbayes.io.mebn.prowl2rl;

import static org.junit.Assert.assertEquals;

import java.io.File;
import java.nio.file.Files;
import java.util.Collections;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.util.SimpleIRIMapper;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.util.Debug;

/** PR-OWL 2 RL has its own copy of the save, which must take removed observations out too (#4947, #5022). */
public class RemovedObservationsRLTest {

	/** HermiT throws AssertionErrors under {@code -ea}. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
	}

	private MultiEntityBayesianNetwork model;
	private ModelController controller;
	private File folder;

	@Before
	public void openWithTheOntologysFacts() throws Exception {
		folder = Files.createTempDirectory("rl").toFile();
		File from = new File("../unbbayes.gui.mebn.ontology.protege/src/test/resources/VehicleIdentification");
		for (File file : from.listFiles()) {
			Files.copy(file.toPath(), new File(folder, file.getName()).toPath());
		}
		model = (MultiEntityBayesianNetwork) UbfIO2.getInstance()
				.load(new File(folder, "VehicleIdentification.ubf"));
		controller = new ModelController(model);
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
		controller.setKnowledgeBase(knowledgeBase);
		MEBNQueryService service = new MEBNQueryService(); // a query reads the facts into the model
		service.executeQuery(model, knowledgeBase, new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1")));
	}

	@Test
	public void aRemovedObservationIsNotWritten() throws Exception {
		int before = statements("before.owl");
		ResidentNode terrain = model.getDomainResidentNode("TerrainType");
		controller.removeFinding(terrain.getRandomVariableFindingList().get(0));
		assertEquals(before - 1, statements("after.owl"));
	}

	/** Facts that only stopped being used stay in the file, as with PR-OWL 2. */
	@Test
	public void clearingKeepsTheOntologysFacts() throws Exception {
		int before = statements("before.owl");
		controller.clearFindings();
		controller.takeOutRemovedFindings(); // as a question does
		assertEquals(before, statements("after.owl"));
	}

	/** @return how many statements with an object property the saved file has */
	private int statements(String saveAs) throws Exception {
		File owl = new File(folder, saveAs);
		new OWLAPICompatiblePROWL2RLIO().saveMebn(owl, model);
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		for (String name : new String[] {"pr-owl", "pr-owl2", "pr-owl2rl"}) { // the copies here, not the web
			manager.addIRIMapper(new SimpleIRIMapper(IRI.create("http://www.pr-owl.org/" + name + ".owl"),
					IRI.create(new File("src/test/resources/pr-owl/" + name + ".owl").getAbsoluteFile())));
		}
		return manager.loadOntologyFromOntologyDocument(owl)
				.getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION).size();
	}
}
