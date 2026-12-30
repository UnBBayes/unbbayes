package unbbayes.gui.mebn.extension.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.junit.Before;
import org.junit.Test;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import unbbayes.gui.mebn.plugin.ontology.ExampleFact;
import unbbayes.gui.mebn.plugin.ontology.OwlProperty;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;

/** What the panel of a node asks of the ontology of a PR-OWL 2 model (#4794). */
public class Prowl2OntologyTest {

	private MultiEntityBayesianNetwork model;

	@Before
	public void load() throws Exception {
		File file = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		model = (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
	}

	/** As the panel of a node matches an argument: what was said before goes, whichever side it was. */
	@Test
	public void anArgumentIsTheSubjectOrTheValueAndNotBoth() {
		Prowl2Ontology tabs = Prowl2Ontology.of(model);
		ResidentNode node = model.getDomainResidentNodes().stream().filter(one -> !one.getArgumentList().isEmpty()).findFirst().get();
		Argument argument = node.getArgumentList().get(0);
		tabs.setSubjectOf(argument, "http://example.org/a#one");
		tabs.setObjectOf(argument, "http://example.org/a#two");
		assertTrue(tabs.getSubjectOf(argument) == null || tabs.getSubjectOf(argument).isEmpty());
		assertEquals("[http://example.org/a#two]", tabs.getObjectOf(argument).toString());
		tabs.setSubjectOf(argument, "http://example.org/a#three");
		assertEquals("[http://example.org/a#three]", tabs.getSubjectOf(argument).toString());
		assertTrue(tabs.getObjectOf(argument) == null || tabs.getObjectOf(argument).isEmpty());
		tabs.clear(argument);
	}

	/** The panel shows one fact of the file when it suggests how an argument fits. */
	@Test
	public void theExampleFactIsTheFirstOne() {
		Prowl2Ontology tabs = Prowl2Ontology.of(model);
		OWLOntology ontology = ((IOWLAPIStorageImplementorDecorator) model.getStorageImplementor()).getAdaptee();
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();
		OWLObjectProperty carries = factory.getOWLObjectProperty(IRI.create("http://example.org/a#carries"));
		OWLDataProperty weighs = factory.getOWLDataProperty(IRI.create("http://example.org/a#weighs"));
		assertNull(tabs.getExample(carries.getIRI().toString()));
		List<OWLAxiom> facts = new ArrayList<OWLAxiom>();
		for (String truck : new String[] {"b", "a"}) {
			OWLNamedIndividual subject = factory.getOWLNamedIndividual(IRI.create("http://example.org/a#" + truck));
			facts.add(factory.getOWLObjectPropertyAssertionAxiom(carries, subject,
					factory.getOWLNamedIndividual(IRI.create("http://example.org/a#load_" + truck))));
			facts.add(factory.getOWLDataPropertyAssertionAxiom(weighs, subject, 7));
		}
		try {
			facts.forEach(fact -> manager.addAxiom(ontology, fact));
			assertEquals(new ExampleFact("http://example.org/a#a", "http://example.org/a#load_a"), tabs.getExample(carries.getIRI().toString()));
			assertEquals(new ExampleFact("http://example.org/a#a", "7"), tabs.getExample(weighs.getIRI().toString()));
		} finally {
			facts.forEach(fact -> manager.removeAxiom(ontology, fact));
		}
	}

	/** The file's facts about its own random variables and nodes are no example of the user's (#4794). */
	@Test
	public void theExampleOfRdfTypeIsNotTheModelsOwnBookkeeping() throws Exception {
		File file = new File(getClass().getResource("/rdfType/rdfType.owl").toURI());
		MultiEntityBayesianNetwork typed = (MultiEntityBayesianNetwork) OWLAPICompatiblePROWL2IO.newInstance().load(file);
		ExampleFact fact = Prowl2Ontology.of(typed).getExample(OwlProperty.rdfType(null).getAddress());
		// the file also says that #CX1 is a ContextNode, which comes earlier
		assertTrue(fact.toString(), fact.getSubject().endsWith("#another") && fact.getValue().endsWith("#AnotherEntity"));
	}
}
