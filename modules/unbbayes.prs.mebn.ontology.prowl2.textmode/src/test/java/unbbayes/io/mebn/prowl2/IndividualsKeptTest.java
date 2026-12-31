package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.mebn.ModelController;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import unbbayes.io.mebn.exceptions.IOMebnException;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.AxiomType;
import org.semanticweb.owlapi.model.parameters.Imports;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** What the user does with individuals is there after saving and opening (#5018). */
public class IndividualsKeptTest {

	private File ubf;
	private MultiEntityBayesianNetwork model;

	@Before
	public void open() throws Exception {
		File folder = Files.createTempDirectory("individuals").toFile();
		for (File file : new File(getClass().getResource("/VehicleIdentification").toURI()).listFiles()) {
			Files.copy(file.toPath(), new File(folder, file.getName()).toPath());
		}
		ubf = new File(folder, "VehicleIdentification.ubf");
		reopen();
	}

	@Test
	public void aRenamedIndividualHasItsNewNameAfterOpening() throws Exception {
		Set<String> before = individuals();

		rename("Rpt1", "Rpt1b");
		saveAndOpen();

		assertEquals(renamed(before), individuals());
		assertEquals("saved and opened again", renamed(before), saveAndOpen());
	}

	@Test
	public void twoIndividualsCanTradeNames() throws Exception {
		Set<String> before = individuals();

		rename("Rgn1", "Spare");
		rename("Rgn2", "Rgn1");
		rename("Spare", "Rgn2");

		assertEquals(before, saveAndOpen());
	}

	@Test
	public void anAddedIndividualStaysAndADeletedOneDoesNotComeBack() throws Exception {
		ObjectEntity region = model.getObjectEntityContainer().getObjectEntityByName("Region");
		new ModelController(model).createEntityInstance(region, "RgnNew");
		Set<String> added = individuals();
		assertEquals(added, saveAndOpen());

		new ModelController(model).removeEntityInstance(individual("Rgn2"));
		added.remove("Region: Rgn2");

		assertEquals(added, saveAndOpen());
	}

	@Test
	public void clearingDeletesNothingFromTheOntology() throws Exception {
		Set<String> before = individuals();

		new ModelController(model).clearFindings();

		assertEquals(before, saveAndOpen());
	}

	/** The facts of the ontology, the groups of observations among them, and the answer of one question (#5018). */
	@Test
	public void theObservationsAndTheAnswerStayWithTheRenamedIndividual() throws Exception {
		Set<String> facts = facts();
		String answer = ask();

		rename("Rpt1", "Rpt1b");
		saveAndOpen();

		Set<String> expected = new TreeSet<>();
		facts.forEach(fact -> expected.add(fact.replaceAll("(?<=[#_])Rpt1(?=[_>])", "Rpt1b")));
		assertEquals(expected, facts());
		assertEquals(answer, ask());
	}

	/** A question before any save follows a renamed individual, like after saving (#5107). */
	@Test
	public void aQuestionFollowsARenamedIndividualBeforeAnySave() throws Exception {
		String answer = ask();
		rename("Rpt1", "Rpt1b");

		assertEquals("asked, renamed, asked", answer, ask());

		open();
		rename("Rpt1", "Rpt1b");
		assertEquals("renamed, first question", answer, ask());

		saveAndOpen();
		assertEquals("saved and opened", answer, ask());
	}

	/** A deleted individual no longer counts in a question, and Undo brings back what the ontology said about it (#5107). */
	@Test
	public void aQuestionFollowsADeletedIndividualBeforeAnySave() throws Exception {
		Set<String> facts = facts();
		String with = ask();
		ObjectEntityInstance report = individual("Rpt1");
		new ModelController(model).removeEntityInstance(report);

		String without = ask();
		saveAndOpen();
		assertEquals("as after saving and opening", ask(), without);
		assertTrue("the report no longer counts", !with.equals(without));

		open();
		ask();
		KeptModel before = KeptModel.of(model);
		new ModelController(model).removeEntityInstance(individual("Rpt1"));
		ask();
		before.restore(); // as Undo does it: the individual and its observations
		ask();
		saveAndOpen();
		// an observation that is written again has its group named in capitals
		Set<String> got = facts().stream().map(String::toUpperCase).collect(Collectors.toCollection(TreeSet::new));
		facts = facts.stream().map(String::toUpperCase).collect(Collectors.toCollection(TreeSet::new));
		Set<String> lost = new TreeSet<>(facts);
		lost.removeAll(got);
		got.removeAll(facts);
		assertEquals("", (lost + " " + got).replaceAll("(?i)http[^#]*#", "").replace("[] []", ""));
	}

	/** Undo of a delete brings back the facts, also for an individual renamed before it, and what is noted on it (#5107). */
	@Test
	public void undoOfADeleteBringsBackWhatTheOntologySaid() throws Exception {
		String answer = ask();
		OWLDataFactory data = knowledgeBase().getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager()
				.getOWLDataFactory();
		OWLOntology ontology = knowledgeBase().getDefaultOWLReasoner().getRootOntology();
		IRI report = ontology.individualsInSignature().map(one -> one.getIRI())
				.filter(iri -> iri.toString().endsWith("#Rpt1")).findFirst().get();
		ontology.getOWLOntologyManager().addAxiom(ontology,
				data.getOWLAnnotationAssertionAxiom(report, data.getOWLAnnotation(data.getRDFSComment(), data.getOWLLiteral("kept-note-5107"))));

		rename("Rpt1", "Rpt1b");
		KeptModel before = KeptModel.of(model);
		new ModelController(model).removeEntityInstance(individual("Rpt1b"));
		ask();
		before.restore();

		assertEquals(answer, ask());
		saveAndOpen();
		assertEquals("saved and opened", answer, ask());
		assertTrue(new String(Files.readAllBytes(new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath()),
				StandardCharsets.UTF_8).contains("kept-note-5107"));
	}

	/** The classic editor deletes an individual and nothing else: its observations go with it, also where it is the value (#5107). */
	@Test
	public void afterADeleteOfAnObservedIndividualEvidenceAndQuestionsStillWork() throws Exception {
		ask();
		// as after its name is typed in the classic window: the observation holds an instance of its own
		RandomVariableFinding terrain = model.getDomainResidentNode("TerrainType").getRandomVariableFindingList().stream()
				.filter(one -> one.getArguments()[0] == individual("Rgn1")).findFirst().get();
		terrain.getArguments()[0] = new ObjectEntityInstance("rgn1", individual("Rgn1").getInstanceOf());
		new ModelController(model).removeEntityInstance(individual("Rgn1"));
		assertTrue("its observations are gone", model.getDomainResidentNode("TerrainType").getRandomVariableFindingList()
				.stream().noneMatch(one -> one.getArguments()[0].getName().equalsIgnoreCase("Rgn1")));
		String answer = ask();
		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase());
		File evidence = new File(ubf.getParentFile(), "evidence.owl");

		controller.saveFindings(evidence);
		assertTrue(controller.loadFindings(evidence));

		assertEquals(answer, ask());
		saveAndOpen();
		assertEquals("saved and opened", answer, ask());
	}

	/** Two related individuals, deleted together and brought back one at a time, keep their facts (#5107). */
	@Test
	public void twoRelatedIndividualsComeBackWithTheirFacts() throws Exception {
		Set<String> facts = facts();
		for (String[] order : new String[][] { { "Rpt1", "Rgn1" }, { "Rgn1", "Rpt1" } }) {
			open();
			KeptModel both = KeptModel.of(model);
			new ModelController(model).removeEntityInstance(individual(order[0]));
			KeptModel one = KeptModel.of(model);
			new ModelController(model).removeEntityInstance(individual(order[1]));
			knowledgeBase().createGenerativeKnowledgeBase(model);
			one.restore();
			knowledgeBase().createGenerativeKnowledgeBase(model);
			both.restore();
			knowledgeBase().createGenerativeKnowledgeBase(model);
			saveAndOpen();

			assertEquals(order[0] + " first", facts, facts());
		}
	}

	/** An individual that the user adds under a deleted one's name is a new one, with none of its facts (#5107). */
	@Test
	public void aNewIndividualUnderADeletedNameHasNoneOfItsFacts() throws Exception {
		for (boolean saveFirst : new boolean[] { false, true }) {
			open();
			String entity = individual("Rpt1").getInstanceOf().getName();
			new ModelController(model).removeEntityInstance(individual("Rpt1"));
			ask();
			if (saveFirst) {
				saveAndOpen();
			}
			new ModelController(model).createEntityInstance(model.getObjectEntityContainer().getObjectEntityByName(entity),
					"Rpt1");
			ask();
			saveAndOpen();

			assertTrue(saveFirst + " " + facts(), facts().stream().noneMatch(fact -> fact.matches(".*#Rpt1>.*")));
		}
	}

	/** What an imported ontology says can't be changed from the model, so the save says so and writes nothing. */
	@Test
	public void anIndividualThatAnImportStatesIsNotRenamed() throws Exception {
		OWLOntology ontology = knowledgeBase().getDefaultOWLReasoner().getRootOntology();
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory data = manager.getOWLDataFactory();
		OWLNamedIndividual individual = ontology.individualsInSignature()
				.filter(one -> one.getIRI().toString().endsWith("#Rpt1")).findFirst().get();
		IRI imported = IRI.create("http://example.org/reports");
		manager.addAxiom(manager.createOntology(imported), data.getOWLDeclarationAxiom(individual));
		manager.applyChange(new AddImport(ontology, data.getOWLImportsDeclaration(imported)));
		byte[] before = Files.readAllBytes(new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath());

		rename("Rpt1", "Rpt1b");
		IOMebnException refused = assertThrows(IOMebnException.class, () -> UbfIO2Simple.getInstance().saveMebn(ubf, model));

		assertTrue(refused.getMessage(), refused.getMessage().contains("Rpt1"));
		assertArrayEquals(before, Files.readAllBytes(new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath()));
	}

	@Test
	public void theNameOfADeletedIndividualCanBeGivenToAnother() throws Exception {
		Set<String> expected = individuals();
		expected.remove("Region: Rgn2");

		new ModelController(model).removeEntityInstance(individual("Rgn2"));
		rename("Rgn1", "Rgn2");
		saveAndOpen();

		expected.remove("Region: Rgn1");
		expected.add("Region: Rgn2");
		assertEquals(expected, individuals());
	}

	/** The answer of a question stays in the session, and names the individual as it was. */
	@Test
	public void anAnswerOfTheSessionDoesNotBringAnIndividualBack() throws Exception {
		for (boolean renaming : new boolean[] { true, false }) {
			for (int saves = 1; saves <= 2; saves++) {
				open();
				ask();
				if (renaming) {
					rename("Rpt1", "Rpt1b");
				} else {
					new ModelController(model).removeEntityInstance(individual("Rpt1"));
				}
				for (int save = 1; save < saves; save++) {
					UbfIO2Simple.getInstance().saveMebn(ubf, model);
				}

				Set<String> after = saveAndOpen();

				assertTrue(renaming + " " + saves + " " + after,
						after.stream().noneMatch(one -> one.endsWith(": Rpt1")));
			}
		}
	}

	@Test
	public void anAnswerThatNamesOnlyWhatIsThereIsStillSaved() throws Exception {
		File owl = new File(ubf.getParentFile(), "VehicleIdentification.owl");
		assertTrue(!new String(Files.readAllBytes(owl.toPath()), StandardCharsets.UTF_8).contains("SSBN_ObjectType__Obj1"));
		ask();

		UbfIO2Simple.getInstance().saveMebn(ubf, model);

		assertTrue(new String(Files.readAllBytes(owl.toPath()), StandardCharsets.UTF_8).contains("SSBN_ObjectType__Obj1"));
	}

	/** Renaming an entity, an MFrag and a node is there after opening, too. */
	@Test
	public void renamedPartsOfTheModelStayRenamed() throws Exception {
		ModelController controller = new ModelController(model);
		controller.renameObjectEntity(model.getObjectEntityContainer().getObjectEntityByName("Region"), "Zone");
		controller.renameMFrag(model.getMFragByName("Speed_MFrag"), "Pace_MFrag");
		controller.renameResidentNode(model.getMFragByName("Pace_MFrag").getResidentNodeList().get(0), "Pace");
		String names = names();

		saveAndOpen();

		assertEquals(names, names());
	}

	private String names() {
		Set<String> names = new TreeSet<>();
		model.getDomainMFragList().forEach(mfrag -> mfrag.getResidentNodeList()
				.forEach(node -> names.add(mfrag.getName() + "." + node.getName())));
		model.getObjectEntityContainer().getListEntity().forEach(entity -> names.add(entity.getName()));
		return names.toString();
	}

	private PROWL2KnowledgeBase knowledgeBase() throws Exception {
		return (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
	}

	private Set<String> facts() throws Exception {
		Set<String> facts = new TreeSet<>();
		for (OWLAxiom axiom : knowledgeBase().getDefaultOWLReasoner().getRootOntology().getABoxAxioms(Imports.EXCLUDED)) {
			if ((axiom.getAxiomType() == AxiomType.OBJECT_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.DATA_PROPERTY_ASSERTION
					|| axiom.getAxiomType() == AxiomType.NEGATIVE_OBJECT_PROPERTY_ASSERTION)
					&& !axiom.toString().contains("hasUID") && !axiom.toString().contains("<http://www.pr-owl.org/pr-owl")) { // not the model itself
				facts.add(axiom.toString());
			}
		}
		return facts;
	}

	private String ask() throws Exception {
		ModelController controller = new ModelController(model);
		controller.setKnowledgeBase(knowledgeBase());
		controller.setSSBNGenerator(new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()));
		ProbabilisticNetwork net = controller
				.query(Collections.singletonList(new MEBNQueryService().createQuery(model, "ObjectType", "Obj1")))
				.getProbabilisticNetwork();
		ProbabilisticNode query = (ProbabilisticNode) net.getNode("ObjectType__Obj1");
		StringBuilder line = new StringBuilder(net.getNodes().size() + " nodes:");
		for (int i = 0; i < query.getStatesSize(); i++) {
			line.append(String.format(" %s=%.4f", query.getStateAt(i), query.getMarginalAt(i)));
		}
		return line.toString();
	}

	private ObjectEntityInstance individual(String name) {
		return model.getObjectEntityContainer().getEntityInstanceByName(name);
	}

	private void rename(String from, String to) throws Exception {
		new ModelController(model).renameEntityInstance(individual(from), to);
	}

	private static Set<String> renamed(Set<String> before) {
		Set<String> after = new TreeSet<>();
		before.forEach(text -> after.add(text.replaceAll("(?<=[ _])Rpt1(?=_|$)", "Rpt1b")));
		return after;
	}

	private Set<String> saveAndOpen() throws Exception {
		UbfIO2Simple.getInstance().saveMebn(ubf, model);
		reopen();
		return individuals();
	}

	private void reopen() throws Exception {
		model = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(ubf);
	}

	private Set<String> individuals() {
		Set<String> names = new TreeSet<>();
		for (ObjectEntity entity : model.getObjectEntityContainer().getListEntity()) {
			for (ObjectEntityInstance instance : entity.getInstanceList()) {
				if (instance.getName().matches("CX\\d+_\\d+_inner.*|.*_Table")) {
					continue; // parts of the model, which the writer names anew
				}
				names.add(entity.getName() + ": " + instance.getName());
			}
		}
		return names;
	}
}
