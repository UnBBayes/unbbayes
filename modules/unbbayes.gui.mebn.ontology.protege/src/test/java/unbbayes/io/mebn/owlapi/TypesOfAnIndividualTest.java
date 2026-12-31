package unbbayes.io.mebn.owlapi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;
import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

/** The reader's types of an individual are those that follow from the ontology (#4271). */
public class TypesOfAnIndividualTest {

	/** i2 is i0 or i1, and i2 is in C: neither i0 nor i1 has to be in C, but HermiT's lists can say that one is. */
	@Test(timeout = 60000)
	public void aClassThatIsOnlyPossibleIsNotAType() throws Exception {
		OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
		OWLDataFactory factory = manager.getOWLDataFactory();
		OWLNamedIndividual[] i = new OWLNamedIndividual[3];
		for (int k = 0; k < i.length; k++) {
			i[k] = factory.getOWLNamedIndividual(IRI.create("urn:t#i" + k));
		}
		OWLClass type = factory.getOWLClass(IRI.create("urn:t#C"));
		OWLOntology ontology = manager.createOntology();
		manager.addAxiom(ontology, factory.getOWLClassAssertionAxiom(factory.getOWLObjectOneOf(i[0], i[1]), i[2]));
		manager.addAxiom(ontology, factory.getOWLClassAssertionAxiom(type, i[2]));
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		io.setLastOWLReasoner(new Reasoner(ontology));

		for (int k = 0; k < 2; k++) {
			assertFalse("i" + k, io.isOfType(i[k], type));
			assertTrue("i" + k, io.isOfNoClass(i[k]));
		}
		assertTrue(io.isOfType(i[2], type));
		assertTrue("one class only, as before the types were tested", io.isOfNoClass(i[2]));
		OWLClass other = factory.getOWLClass(IRI.create("urn:t#D"));
		manager.addAxiom(ontology, factory.getOWLClassAssertionAxiom(other, i[2]));
		io.setLastOWLReasoner(new Reasoner(ontology));
		assertFalse("two classes", io.isOfNoClass(i[2]));
	}
}
