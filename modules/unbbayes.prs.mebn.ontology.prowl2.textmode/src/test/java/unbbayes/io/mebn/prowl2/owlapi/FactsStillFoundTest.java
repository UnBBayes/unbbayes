package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;

import java.util.stream.Collectors;

import org.junit.Test;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLEntity;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

/** What the text mode's reasoner does find, so that nothing warns about it: if one of these fails, the warning must say so (#4994). */
public class FactsStillFoundTest {

	private final OWLDataFactory factory = OWLManager.getOWLDataFactory();
	private final OWLNamedIndividual a = factory.getOWLNamedIndividual(IRI.create("urn:t#a"));
	private final OWLNamedIndividual ann = factory.getOWLNamedIndividual(IRI.create("urn:t#ann"));

	@Test(timeout = 60000)
	public void theMembersOfAClassBelow() throws Exception {
		OWLClass car = factory.getOWLClass(IRI.create("urn:t#Car")), vehicle = factory.getOWLClass(IRI.create("urn:t#Vehicle"));
		OWLReasoner reasoner = reasoner(factory.getOWLSubClassOfAxiom(car, vehicle), factory.getOWLClassAssertionAxiom(car, a));
		assertEquals(a, reasoner.getInstances(vehicle, false).entities().findFirst().get());
	}

	@Test(timeout = 60000)
	public void theValuesOfAnInverseProperty() throws Exception {
		OWLObjectProperty owns = factory.getOWLObjectProperty(IRI.create("urn:t#owns"));
		OWLObjectProperty ownedBy = factory.getOWLObjectProperty(IRI.create("urn:t#ownedBy"));
		OWLReasoner reasoner = reasoner(factory.getOWLInverseObjectPropertiesAxiom(owns, ownedBy),
				factory.getOWLObjectPropertyAssertionAxiom(owns, ann, a));
		assertEquals(ann, reasoner.getObjectPropertyValues(a, ownedBy).entities().findFirst().get());
	}

	private OWLReasoner reasoner(OWLAxiom... axioms) throws Exception {
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		OWLOntology ontology = manager.createOntology();
		for (OWLAxiom axiom : axioms) {
			manager.addAxiom(ontology, axiom);
		}
		for (OWLEntity entity : ontology.signature().collect(Collectors.toList())) {
			manager.addAxiom(ontology, factory.getOWLDeclarationAxiom(entity));
		}
		return OWLAPIStorageImplementorDecorator.STRUCTURAL_REASONER_FACTORY.createReasoner(ontology);
	}
}
