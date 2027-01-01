package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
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

import unbbayes.io.mebn.UbfIO2;
import unbbayes.controller.mebn.ModelController;
import org.semanticweb.owlapi.model.AddImport;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import unbbayes.io.mebn.exceptions.IOMebnException;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.AxiomType;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.KeptModel;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/**
 * The same in the Protégé plug-in as in the text mode: what the user does with individuals is followed (#5018, #5107). Only the
 * main cases, which run slowly here; the rest is in the text mode's test of the same name.
 */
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
		IRI report = ontology.getIndividualsInSignature().stream().map(one -> one.getIRI())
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

	/** What an imported ontology says can't be changed from the model, so the save says so and writes nothing. */
	@Test
	public void anIndividualThatAnImportStatesIsNotRenamed() throws Exception {
		OWLOntology ontology = knowledgeBase().getDefaultOWLReasoner().getRootOntology();
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory data = manager.getOWLDataFactory();
		OWLNamedIndividual individual = ontology.getIndividualsInSignature().stream()
				.filter(one -> one.getIRI().toString().endsWith("#Rpt1")).findFirst().get();
		IRI imported = IRI.create("http://example.org/reports");
		// without an address of its own, this OWL API looks for it on the web
		manager.addIRIMapper(new org.semanticweb.owlapi.util.SimpleIRIMapper(imported,
				IRI.create(new File(ubf.getParentFile(), "reports.owl"))));
		manager.addAxiom(manager.createOntology(imported), data.getOWLDeclarationAxiom(individual));
		manager.applyChange(new AddImport(ontology, data.getOWLImportsDeclaration(imported)));
		byte[] before = Files.readAllBytes(new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath());

		rename("Rpt1", "Rpt1b");
		IOMebnException refused = assertThrows(IOMebnException.class, () -> UbfIO2.getInstance().saveMebn(ubf, model));

		assertTrue(refused.getMessage(), refused.getMessage().contains("Rpt1"));
		assertArrayEquals(before, Files.readAllBytes(new File(ubf.getParentFile(), "VehicleIdentification.owl").toPath()));
	}

	/** HermiT throws AssertionErrors under {@code -ea}. */
	@org.junit.BeforeClass
	public static void disableHermiTAssertions() {
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
				.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		unbbayes.util.Debug.setDebug(false);
	}

	private PROWL2KnowledgeBase knowledgeBase() throws Exception {
		return (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(model, null);
	}

	private Set<String> facts() throws Exception {
		Set<String> facts = new TreeSet<>();
		for (OWLAxiom axiom : knowledgeBase().getDefaultOWLReasoner().getRootOntology().getAxioms()) {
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

	private Set<String> saveAndOpen() throws Exception {
		UbfIO2.getInstance().saveMebn(ubf, model);
		reopen();
		return individuals();
	}

	private void reopen() throws Exception {
		model = (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(ubf);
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

	/** This module's JUnit has none. */
	private static <T extends Throwable> T assertThrows(Class<T> expected, Call call) {
		try {
			call.run();
		} catch (Throwable thrown) {
			assertTrue(thrown.toString(), expected.isInstance(thrown));
			return expected.cast(thrown);
		}
		throw new AssertionError("no " + expected.getSimpleName());
	}

	private interface Call {
		void run() throws Throwable;
	}

}
