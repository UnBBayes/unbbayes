package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assume.assumeTrue;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assume.assumeFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyAssertionAxiom;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.util.SimpleIRIMapper;

import unbbayes.controller.mebn.ModelController;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.util.Debug;

/** An observation that the user removes or changes comes out of the ontology, and nothing else does (#4947). */
public class OntologyFollowsObservationsTest {

	private File ubf;
	private MultiEntityBayesianNetwork model;
	private PROWL2KnowledgeBase knowledgeBase;

	/** HermiT throws AssertionErrors under {@code -ea}. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
	}

	@Before
	public void open() throws Exception {
		File folder = Files.createTempDirectory("vehicles").toFile();
		for (File file : new File(getClass().getResource("/VehicleIdentification").toURI()).listFiles()) {
			Files.copy(file.toPath(), new File(folder, file.getName()).toPath());
		}
		ubf = new File(folder, "VehicleIdentification.ubf");
		reopen();
	}

	/** File, Save, with no question in between: what was removed isn't back on opening, and what the model says is in the file. */
	@Test
	public void fileSaveWritesWhatTheModelSays() throws Exception {
		answer();
		Set<String> facts = observed();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		fileSave();
		assertEquals("removed, in memory too", facts.size() - 1, observed().size());

		controller().addFinding(terrain.getNode(), terrain.getArguments(), terrain.getState());
		fileSave();
		reopen();
		assertEquals("added back after a save", facts, observed());

		answer();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		reopen();
		assertEquals("removed, in the file", facts.size() - 1, observed().size());

		answer();
		RandomVariableFinding was = finding("MTI", "Rpt1", "T0");
		Entity fast = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state.getName().equals("Fast")).findFirst().get();
		controller().removeFinding(was);
		controller().addFinding(was.getNode(), was.getArguments(), fast);
		fileSave();
		reopen();
		answer();
		assertEquals("Fast", finding("MTI", "Rpt1", "T0").getState().getName());
	}

	/** A fact that the user puts back into the ontology by hand, after it was taken out, is theirs: File, Save keeps it. */
	@Test
	public void fileSaveKeepsAFactPutBackByHand() throws Exception {
		answer();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		answer();
		ontology().getOWLOntologyManager().addAxiom(ontology(), stated);
		knowledgeBase.getDefaultOWLReasoner().flush();
		fileSave();
		assertTrue("in memory", ontology().containsAxiom(stated));
		reopen();
		assertTrue("in the file", ontology().containsAxiom(stated));
	}

	/** File, Save takes out too what no question has taken out, and counts it as done: what is put back afterwards stays. */
	@Test
	public void fileSaveKeepsAFactPutBackByHandAfterAnEarlierSave() throws Exception {
		answer();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		assertFalse("taken out", ontology().containsAxiom(stated));
		ontology().getOWLOntologyManager().addAxiom(ontology(), stated);
		fileSave();
		assertTrue("kept", ontology().containsAxiom(stated));
	}

	/** The statements about individuals of the model; PR-OWL's own are written anew by each File, Save. */
	private Set<String> observed() {
		Set<String> observed = facts();
		observed.removeIf(fact -> fact.contains("<http://www.pr-owl.org/pr-owl"));
		return observed;
	}

	/** Save evidence writes a new file beside the old one first, so a save that fails leaves the ontology as it was (#5022). */
	@Test
	public void saveEvidenceThatFailsLeavesTheOntologyFile() throws Exception {
		answer();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		File folder = ubf.getParentFile();
		File owl = new File(folder, "VehicleIdentification.owl");
		byte[] before = Files.readAllBytes(owl.toPath());
		assumeTrue(folder.setWritable(false));
		try {
			assumeFalse(folder.canWrite()); // an administrator can always write
			try {
				save();
				fail("the new file has nowhere to be written");
			} catch (Exception expected) {
				assertArrayEquals(before, Files.readAllBytes(owl.toPath()));
			}
		} finally {
			folder.setWritable(true);
		}
	}

	private void fileSave() throws Exception {
		UbfIO2.getInstance().saveMebn(ubf, model);
	}

	private void reopen() throws Exception {
		model = (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(ubf);
		knowledgeBase = (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
	}

	private ModelController controller() {
		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase);
		return controller;
	}

	private void save() {
		controller().saveFindings(null);
	}

	@Test
	public void askingAndSavingKeepsTheFactsOfTheFile() throws Exception {
		Set<String> facts = facts();
		answer();
		answer();
		save();
		reopen();
		answer();
		assertEquals(facts, facts());
	}

	/** A property with one argument. */
	@Test
	public void aRemovedObservationNoLongerCounts() throws Exception {
		String before = answer();
		Set<String> facts = facts();
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		String without = answer();
		assertNotEquals(before, without);
		reopen();
		ontology().getOWLOntologyManager().removeAxiom(ontology(), statedTerrain()); // as if the file never had it
		knowledgeBase.getDefaultOWLReasoner().flush();
		assertEquals(without, answer());
		reopen();
		answer();
		RandomVariableFinding again = finding("TerrainType", "Rgn1");
		controller().removeFinding(again);
		assertEquals(without, answer());
		save();
		reopen();
		assertEquals(without, answer());
		assertEquals(facts.size() - 1, facts().size());

		ResidentNode node = model.getDomainResidentNode("TerrainType");
		ObjectEntityInstance region = model.getObjectEntityContainer().getEntityInstanceByName("Rgn1");
		Entity state = node.getPossibleValueListIncludingEntityInstances().stream()
				.filter(one -> one.getName().equals("VeryRough")).findFirst().get();
		node.addRandomVariableFinding(new RandomVariableFinding(node, new ObjectEntityInstance[] { region }, state, model));
		assertEquals("added back", before, answer());
		save();
		reopen();
		assertEquals(before, answer());
	}

	/** "Load evidence" reads the facts of the file before the first question. */
	@Test
	public void anObservationRemovedBeforeTheFirstQuestionStaysRemoved() throws Exception {
		Set<String> facts = facts();
		for (ResidentNode resident : model.getDomainResidentNodes()) {
			knowledgeBase.fillFindings(resident);
		}
		assertEquals("reading changes nothing", facts, facts());
		RandomVariableFinding terrain = finding("TerrainType", "Rgn1");
		controller().removeFinding(terrain);
		answer();
		assertEquals(facts.size() - 1, facts().size());
		assertTrue(terrain.getNode().getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("Rgn1")));
	}

	/** One written as a group of statements, under a name that isn't the one the knowledge base gives. */
	@Test
	public void aChangedObservationWithMoreArgumentsIsSavedOnce() throws Exception {
		answer();
		int count = model.getDomainResidentNode("MTI").getRandomVariableFindingList().size();
		RandomVariableFinding was = finding("MTI", "Rpt1", "T0");
		Entity fast = was.getNode().getPossibleValueListIncludingEntityInstances().stream()
				.filter(state -> state.getName().equals("Fast")).findFirst().get();
		controller().removeFinding(was);
		was.getNode().addRandomVariableFinding(new RandomVariableFinding(was.getNode(), was.getArguments(), fast, model));
		String changed = answer();
		save();
		reopen();
		assertEquals(changed, answer());
		assertEquals(count, model.getDomainResidentNode("MTI").getRandomVariableFindingList().size());
		assertEquals("Fast", finding("MTI", "Rpt1", "T0").getState().getName());
	}

	/** Under the user's own name, a group is found only by what is said about it. */
	@Test
	public void aGroupUnderTheUsersOwnNameIsNotWrittenAgainAndComesOut() throws Exception {
		File owl = new File(ubf.getParentFile(), "VehicleIdentification.owl");
		String text = new String(Files.readAllBytes(owl.toPath()), StandardCharsets.UTF_8);
		Files.write(owl.toPath(), text.replace("FINDING_MTI_Rpt1_T0_Slow", "reading1").getBytes(StandardCharsets.UTF_8));
		reopen();
		Set<String> facts = facts();
		assertTrue(facts.toString().contains("#reading1>"));
		answer();
		assertEquals(facts, facts());
		controller().removeFinding(finding("MTI", "Rpt1", "T0"));
		answer();
		save();
		assertTrue(facts().stream().noneMatch(fact -> fact.contains("#reading1>")));
		reopen();
		answer();
		assertTrue(model.getDomainResidentNode("MTI").getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("Rpt1") && one.getArguments()[1].getName().endsWith("T0")));
	}

	/** "Load evidence" from another file after a removal reads what that file states, and it can be removed again. */
	@Test
	public void evidenceFromAnotherFileAfterARemovalCountsAndComesOutAgain() throws Exception {
		assumeFalse("needs a display, as loading into Protégé does", GraphicsEnvironment.isHeadless());
		String before = answer();
		File owl = new File(ubf.getParentFile(), "VehicleIdentification.owl");
		File other = new File(Files.createTempDirectory("evidence").toFile(), "VehicleIdentification.owl");
		Files.copy(owl.toPath(), other.toPath());
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		String without = answer();
		controller().loadFindings(other);
		assertEquals(before, answer());
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		assertEquals(without, answer());
	}

	/** A true-or-false property. */
	@Test
	public void aRemovedTrueOrFalseObservationStaysRemoved() throws Exception {
		answer();
		RandomVariableFinding first = finding("isFirstTimeStep", "T2");
		controller().removeFinding(first);
		save();
		reopen();
		answer();
		assertTrue(model.getDomainResidentNode("isFirstTimeStep").getRandomVariableFindingList().stream()
				.noneMatch(one -> one.getArguments()[0].getName().endsWith("T2")));
	}

	/** A fact that the knowledge base doesn't read, here a negative one, is the user's and stays. */
	@Test
	public void removingEverythingLeavesWhatWasNeverRead() throws Exception {
		answer();
		controller().clearFindings();
		save();
		assertTrue(ontology().getAxioms(AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION).size() > 0);
	}

	@Test
	public void anObservationStatedInAnImportedOntologyIsSaidToCount() throws Exception {
		answer();
		OWLOntologyManager manager = ontology().getOWLOntologyManager();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		IRI imported = IRI.create("http://example.org/terrain");
		// a manager with mappers needs one for an ontology that it makes, or it looks for it on the web
		manager.addIRIMapper(new SimpleIRIMapper(imported, IRI.create(new File(ubf.getParentFile(), "terrain.owl"))));
		manager.addAxiom(manager.createOntology(imported), stated);
		manager.applyChange(new AddImport(ontology(), manager.getOWLDataFactory().getOWLImportsDeclaration(imported)));
		manager.removeAxiom(ontology(), stated);
		assertSaidToCount();
	}

	@Test
	public void anObservationThatStillFollowsIsSaidToCount() throws Exception {
		answer();
		OWLOntology ontology = ontology();
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLObjectProperty seen = factory.getOWLObjectProperty(IRI.create(ontology.getOntologyID().getOntologyIRI() + "#isTerrainOf"));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLInverseObjectPropertiesAxiom(seen, stated.getProperty()));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(seen, stated.getObject(), stated.getSubject()));
		knowledgeBase.getDefaultOWLReasoner().flush();
		assertSaidToCount();
	}

	/** File, Save asks no reasoner, so the question after it still has to say so. */
	@Test
	public void anObservationThatStillFollowsIsSaidToCountAfterFileSave() throws Exception {
		answer();
		OWLOntology ontology = ontology();
		OWLDataFactory factory = ontology.getOWLOntologyManager().getOWLDataFactory();
		OWLObjectPropertyAssertionAxiom stated = statedTerrain();
		OWLObjectProperty seen = factory.getOWLObjectProperty(IRI.create(ontology.getOntologyID().getOntologyIRI() + "#isTerrainOf"));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLInverseObjectPropertiesAxiom(seen, stated.getProperty()));
		ontology.getOWLOntologyManager().addAxiom(ontology,
				factory.getOWLObjectPropertyAssertionAxiom(seen, stated.getObject(), stated.getSubject()));
		knowledgeBase.getDefaultOWLReasoner().flush();
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		fileSave();
		assertQuestionSaysItCounts();
	}

	private void assertSaidToCount() throws Exception {
		controller().removeFinding(finding("TerrainType", "Rgn1"));
		assertQuestionSaysItCounts();
	}

	private void assertQuestionSaysItCounts() throws Exception {
		try {
			answer();
			fail("the observation still holds");
		} catch (IllegalStateException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("TerrainType(Rgn1) = VeryRough"));
		}
		finding("TerrainType", "Rgn1"); // it is back in the model
		answer();
	}

	private OWLObjectPropertyAssertionAxiom statedTerrain() {
		return ontology().getAxioms(AxiomType.OBJECT_PROPERTY_ASSERTION).stream()
				.filter(axiom -> axiom.toString().contains("#TerrainType>") && axiom.getSubject().toString().contains("Rgn1"))
				.findFirst().get();
	}

	private OWLOntology ontology() {
		return knowledgeBase.getDefaultOWLReasoner().getRootOntology();
	}

	/** The statements about individuals, without the names that the knowledge base gives to a group of them. */
	private Set<String> facts() {
		Set<String> facts = new TreeSet<String>();
		for (OWLAxiom axiom : ontology().getAxioms()) {
			if (axiom.getAxiomType() == AxiomType.OBJECT_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.DATA_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION) {
				if (!axiom.toString().contains("hasUID")) {
					facts.add(axiom.toString());
				}
			}
		}
		return facts;
	}

	private RandomVariableFinding finding(String node, String... arguments) {
		return model.getDomainResidentNode(node).getRandomVariableFindingList().stream().filter(finding -> {
			for (int i = 0; i < arguments.length; i++) {
				if (!finding.getArguments()[i].getName().endsWith(arguments[i])) {
					return false;
				}
			}
			return true;
		}).findFirst().get();
	}

	/** The marginal of ObjectType(Obj1), with the nodes it was found with. */
	private String answer() throws Exception {
		controller().takeOutRemovedFindings();
		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		ProbabilisticNetwork net = service.executeQuery(model, knowledgeBase,
				new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()),
				Collections.singletonList(service.createQuery(model, "ObjectType", "Obj1"))).getProbabilisticNetwork();
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		StringBuilder line = new StringBuilder(net.getNodes().size() + " nodes:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}
}
