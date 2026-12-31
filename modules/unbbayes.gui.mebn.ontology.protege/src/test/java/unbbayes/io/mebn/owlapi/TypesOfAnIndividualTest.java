package unbbayes.io.mebn.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.TreeSet;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;

/** The reader's types of an individual are those that follow from the ontology (#4271). */
public class TypesOfAnIndividualTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The same through the reader: i0 and i1 of the model go to owl:Thing, and only i2 to its class (#4271). */
	@Test(timeout = 60000)
	public void theReaderLosesNoneOfThem() throws Exception {
		File sample = new File(getClass()
				.getResource("/VehicleIdentificationTBox/VehicleIdentificationTBoxHierarchySample.owl").toURI());
		StringBuilder axioms = new StringBuilder("<Declaration><Class IRI=\"#Cart\"/></Declaration>\n");
		for (int k = 0; k < 3; k++) {
			axioms.append("<Declaration><NamedIndividual IRI=\"#zz" + k + "\"/></Declaration>\n");
		}
		axioms.append("<ClassAssertion><ObjectOneOf><NamedIndividual IRI=\"#zz0\"/><NamedIndividual IRI=\"#zz1\"/></ObjectOneOf>"
				+ "<NamedIndividual IRI=\"#zz2\"/></ClassAssertion>\n"
				+ "<ClassAssertion><Class IRI=\"#Cart\"/><NamedIndividual IRI=\"#zz2\"/></ClassAssertion>\n");
		File file = folder.newFile();
		Files.write(file.toPath(), new String(Files.readAllBytes(sample.toPath()), StandardCharsets.UTF_8)
				.replace("</Ontology>", axioms + "</Ontology>").getBytes(StandardCharsets.UTF_8));
		// HermiT reads, and one of its own assertions, only on in tests, fails on valid models
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
				.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		io.setToInitializeReasoner(true);
		ObjectEntityContainer entities = io.loadMebn(file).getObjectEntityContainer();

		assertEquals("[zz0, zz1]", instances(entities, "Thing"));
		assertEquals("[zz2]", instances(entities, "Cart"));
	}

	private static String instances(ObjectEntityContainer entities, String name) {
		TreeSet<String> ret = new TreeSet<String>();
		for (ObjectEntityInstance instance : entities.getObjectEntityByName(name).getInstanceList()) {
			if (instance.getName().startsWith("zz")) {
				ret.add(instance.getName());
			}
		}
		return ret.toString();
	}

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
		assertFalse(io.isOfNoClass(i[2]));
	}
}
