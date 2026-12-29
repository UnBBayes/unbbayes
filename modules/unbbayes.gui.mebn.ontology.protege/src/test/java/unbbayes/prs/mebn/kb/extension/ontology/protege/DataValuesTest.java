package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.util.Collections;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLLiteral;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.InferenceType;

/** {@link DataValues} finds every value that HermiT's own method finds, and doesn't make it order all data properties (#3628). */
public class DataValuesTest {

	private static final String NAME = "http://example.org/values#";

	private OWLOntologyManager manager;
	private OWLDataFactory f;
	private OWLOntology ontology;

	/** Some of HermiT's own assertions fail under {@code -ea}, as in {@link ProtegeGuiQueryPathTest}; the program runs without them. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		Reasoner.class.getClassLoader().setPackageAssertionStatus("org.semanticweb.HermiT", false);
	}

	@Before
	public void newOntology() throws Exception {
		manager = OWLManager.createOWLOntologyManager();
		f = manager.getOWLDataFactory();
		ontology = manager.createOntology(IRI.create("http://example.org/values" + System.nanoTime()));
	}

	private OWLNamedIndividual individual(String name) {
		return f.getOWLNamedIndividual(IRI.create(NAME + name));
	}

	private OWLDataProperty property(String name) {
		return f.getOWLDataProperty(IRI.create(NAME + name));
	}

	private OWLClass type(String name) {
		return f.getOWLClass(IRI.create(NAME + name));
	}

	private void add(OWLAxiom... axioms) {
		for (OWLAxiom axiom : axioms) {
			manager.addAxiom(ontology, axiom);
		}
	}

	/** Compares with HermiT's method, which misses values of equivalent properties: what it doesn't have must follow from the ontology. */
	private Set<OWLLiteral> compared(OWLNamedIndividual individual, OWLDataProperty property) {
		Reasoner reasoner = new Reasoner(ontology);
		Set<OWLLiteral> ret = DataValues.of(individual, property, reasoner);
		assertFalse("the properties aren't in order yet", reasoner.isPrecomputed(InferenceType.DATA_PROPERTY_HIERARCHY));
		Set<OWLLiteral> more = new HashSet<OWLLiteral>(ret);
		Set<OWLLiteral> hermiTs = reasoner.getDataPropertyValues(individual, property);
		assertTrue(hermiTs + " in " + ret, ret.containsAll(hermiTs));
		more.removeAll(hermiTs);
		for (OWLLiteral value : more) {
			assertTrue(value.toString(), reasoner.isEntailed(f.getOWLDataPropertyAssertionAxiom(property, individual, value)));
		}
		assertTrue(reasoner.isPrecomputed(InferenceType.DATA_PROPERTY_HIERARCHY));
		assertEquals("and with the properties in order", ret, DataValues.of(individual, property, reasoner));
		return ret;
	}

	@Test
	public void valuesOfThePropertyAndOfThoseBelowIt() {
		OWLNamedIndividual a = individual("a");
		OWLDataProperty p = property("p"), below = property("below"), other = property("other");
		add(f.getOWLSubDataPropertyOfAxiom(below, p), f.getOWLDataPropertyAssertionAxiom(p, a, 1),
				f.getOWLDataPropertyAssertionAxiom(below, a, true), f.getOWLDataPropertyAssertionAxiom(other, a, "no"),
				f.getOWLDataPropertyAssertionAxiom(p, individual("b"), 2));
		assertEquals(new HashSet<OWLLiteral>(java.util.Arrays.asList(f.getOWLLiteral(1), f.getOWLLiteral(true))), compared(a, p));
		assertEquals(Collections.singleton(f.getOWLLiteral(true)), compared(a, below));
		assertEquals(Collections.emptySet(), compared(individual("b"), below));
	}

	@Test
	public void valuesOfAnEquivalentPropertyCount() {
		add(f.getOWLEquivalentDataPropertiesAxiom(property("p"), property("q")), f.getOWLDataPropertyAssertionAxiom(property("q"), individual("a"), 5));
		assertEquals(Collections.singleton(f.getOWLLiteral(5)), compared(individual("a"), property("p")));
	}

	@Test
	public void textsKeepTheirLanguage() {
		OWLNamedIndividual a = individual("a");
		OWLDataProperty p = property("p");
		add(f.getOWLDataPropertyAssertionAxiom(p, a, f.getOWLLiteral("casa@home", "pt")), f.getOWLDataPropertyAssertionAxiom(p, a, f.getOWLLiteral("plain", "")),
				f.getOWLDataPropertyAssertionAxiom(p, a, "a string"));
		assertEquals(3, compared(a, p).size());
	}

	@Test
	public void anotherNameOfTheIndividualCounts() {
		OWLDataProperty p = property("p");
		add(f.getOWLSameIndividualAxiom(individual("a"), individual("b")), f.getOWLDataPropertyAssertionAxiom(p, individual("b"), 7));
		assertEquals(Collections.singleton(f.getOWLLiteral(7)), compared(individual("a"), p));
	}

	/** What is below what is remembered for the ontology that the reasoner has read, and no longer. */
	@Test
	public void changesCountOnceTheReasonerHasReadThem() {
		OWLNamedIndividual a = individual("a");
		OWLDataProperty p = property("p"), q = property("q");
		add(f.getOWLDataPropertyAssertionAxiom(q, a, 1), f.getOWLDataPropertyAssertionAxiom(p, individual("b"), 2));
		Reasoner reasoner = new Reasoner(ontology);
		assertEquals(Collections.emptySet(), DataValues.of(a, p, reasoner));
		add(f.getOWLSubDataPropertyOfAxiom(q, p));
		assertEquals("not read yet", Collections.emptySet(), DataValues.of(a, p, reasoner));
		reasoner.flush();
		assertEquals(Collections.singleton(f.getOWLLiteral(1)), DataValues.of(a, p, reasoner));
	}

	/** Properties can also be below another through the classes, for example if all its members have the value. */
	@Test(timeout = 60000)
	public void valuesInRandomOntologiesFollowFromThem() throws Exception {
		Random random = new Random(3628);
		int values = 0;
		for (int i = 0; i < 100; i++) {
			newOntology();
			for (int k = 4 + random.nextInt(9); k > 0; k--) {
				add(axiom(random));
			}
			// HermiT's own method fails for an individual that the ontology doesn't have, so only those it has are asked for
			if (!new Reasoner(ontology).isConsistent()) {
				continue;
			}
			for (OWLNamedIndividual individual : ontology.getIndividualsInSignature()) {
				values += compared(individual, property("p" + random.nextInt(4))).size();
			}
		}
		assertTrue(values + " values", values > 50);
	}

	private OWLAxiom axiom(Random random) {
		OWLDataProperty p = property("p" + random.nextInt(4)), q = property("p" + random.nextInt(4));
		OWLNamedIndividual one = individual("i" + random.nextInt(3));
		OWLLiteral value = random.nextBoolean() ? f.getOWLLiteral(random.nextInt(3)) : f.getOWLLiteral(random.nextBoolean());
		switch (random.nextInt(10)) {
		case 0:
			return f.getOWLSubDataPropertyOfAxiom(p, q);
		case 1:
			return f.getOWLSubClassOfAxiom(type("C" + random.nextInt(2)), f.getOWLDataHasValue(p, value));
		case 2:
			return f.getOWLDataPropertyDomainAxiom(p, type("C" + random.nextInt(2)));
		case 3:
			return f.getOWLDataPropertyRangeAxiom(p, f.getOWLDataOneOf(value));
		case 4:
			return f.getOWLSameIndividualAxiom(one, individual("i" + random.nextInt(3)));
		case 5:
			return f.getOWLEquivalentDataPropertiesAxiom(p, q);
		default:
			return f.getOWLDataPropertyAssertionAxiom(p, one, value);
		}
	}
}
