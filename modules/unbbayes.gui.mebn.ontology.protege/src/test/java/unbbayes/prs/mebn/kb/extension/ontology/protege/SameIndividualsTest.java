package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.HermiT.Reasoner;
import org.semanticweb.owlapi.apibinding.OWLManager;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLAnonymousIndividual;
import org.semanticweb.owlapi.model.OWLAxiom;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.InconsistentOntologyException;

/**
 * The names of one individual are found, and always with an end (#3807). {@link JointInstanceCheckTest} compares them with HermiT's own
 * tests for random ontologies.
 */
public class SameIndividualsTest {

	/** The order in which HermiT visits the names depends on them, so what has no end for one address can have one for another. */
	private static final int ADDRESSES = 60;

	private String name = "http://example.org/same#";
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
		ontology = manager.createOntology(IRI.create("http://example.org/same" + System.nanoTime()));
	}

	private OWLNamedIndividual individual(String local) {
		return f.getOWLNamedIndividual(IRI.create(name + local));
	}

	private OWLObjectProperty property(String local) {
		return f.getOWLObjectProperty(IRI.create(name + local));
	}

	private OWLDataProperty data(String local) {
		return f.getOWLDataProperty(IRI.create(name + local));
	}

	private void add(OWLAxiom... axioms) {
		for (OWLAxiom axiom : axioms) {
			manager.addAxiom(ontology, axiom);
		}
	}

	private Set<OWLNamedIndividual> set(String... names) {
		Set<OWLNamedIndividual> ret = new HashSet<OWLNamedIndividual>();
		for (String one : names) {
			ret.add(individual(one));
		}
		return ret;
	}

	/** The domain of p1 leaves i0 or i2 for i1, and i2 is i3, which has no value of p2. So i0 and i1 are one individual. */
	private Reasoner example(int address) throws Exception {
		name = "http://example.org/same" + address + "#";
		newOntology();
		OWLNamedIndividual i0 = individual("i0"), i1 = individual("i1"), i2 = individual("i2"), i3 = individual("i3"), i4 = individual("i4");
		add(f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(f.getOWLObjectSomeValuesFrom(property("p2"), f.getOWLThing())), i3),
				f.getOWLObjectPropertyDomainAxiom(property("p1"), f.getOWLObjectOneOf(i0, i2)),
				f.getOWLObjectPropertyAssertionAxiom(property("p1"), i1, i3), f.getOWLObjectPropertyAssertionAxiom(property("p1"), i4, i0),
				f.getOWLObjectPropertyAssertionAxiom(property("p2"), i1, i4), f.getOWLSameIndividualAxiom(i2, i3));
		return new Reasoner(ontology);
	}

	@Test(timeout = 60000)
	public void dataValuesHaveAnEnd() throws Exception {
		for (int address = 0; address < ADDRESSES; address++) {
			Reasoner reasoner = example(address);
			for (int i = 0; i < 5; i++) {
				assertEquals(Collections.emptySet(), DataValues.of(individual("i" + i), data("d1"), reasoner));
			}
		}
	}

	@Test(timeout = 60000)
	public void jointInstanceCheckHasAnEnd() throws Exception {
		for (int address = 0; address < ADDRESSES; address++) {
			Reasoner reasoner = example(address);
			assertEquals(Collections.emptySet(), JointInstanceCheck.instances(f.getOWLDataHasValue(data("d1"), f.getOWLLiteral(false)), reasoner));
		}
	}

	@Test(timeout = 60000)
	public void cheapInstanceRetrievalHasAnEnd() throws Exception {
		for (int address = 0; address < ADDRESSES; address++) {
			Reasoner reasoner = example(address);
			for (int i = 0; i < 5; i++) {
				OWLClassExpression one = f.getOWLObjectOneOf(individual("i" + i));
				Set<OWLNamedIndividual> expected = i < 2 ? set("i0", "i1") : i < 4 ? set("i2", "i3") : null;
				if (expected != null) {
					assertEquals(expected, CheapInstanceRetrieval.instances(one, reasoner));
				} else {
					CheapInstanceRetrieval.instances(one, reasoner);
				}
				CheapInstanceRetrieval.instances(f.getOWLObjectHasValue(property("p1"), individual("i" + i)), reasoner);
			}
		}
	}

	/** q has one value, so what a has for it is one individual, whatever its names are. */
	@Test
	public void impliedNamesCount() {
		OWLObjectProperty q = property("q");
		add(f.getOWLFunctionalObjectPropertyAxiom(q), f.getOWLObjectPropertyAssertionAxiom(q, individual("a"), individual("b")),
				f.getOWLObjectPropertyAssertionAxiom(q, individual("a"), individual("c")), f.getOWLSameIndividualAxiom(individual("c"), individual("d")),
				f.getOWLDataPropertyAssertionAxiom(data("p"), individual("d"), 5));
		Reasoner reasoner = new Reasoner(ontology);
		for (String one : Arrays.asList("b", "c", "d")) {
			assertEquals(set("b", "c", "d"), SameIndividuals.of(individual(one), reasoner));
			assertEquals(Collections.singleton(f.getOWLLiteral(5)), DataValues.of(individual(one), data("p"), reasoner));
		}
		assertEquals(set("a"), SameIndividuals.of(individual("a"), reasoner));
	}

	/** One model makes a the same as b or as c, but the ontology says neither. */
	@Test
	public void possibleNamesDoNotCount() {
		add(f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(individual("b"), individual("c")), individual("a")));
		Reasoner reasoner = new Reasoner(ontology);
		for (String one : Arrays.asList("a", "b", "c")) {
			assertEquals(set(one), SameIndividuals.of(individual(one), reasoner));
		}
	}

	/** Changes count when the reasoner has read them, and a name that no statement has is its own, unless there is only one individual. */
	@Test
	public void changesAndNewNames() {
		add(f.getOWLClassAssertionAxiom(f.getOWLThing(), individual("a")), f.getOWLClassAssertionAxiom(f.getOWLThing(), individual("b")));
		Reasoner reasoner = new Reasoner(ontology);
		assertEquals(set("a"), SameIndividuals.of(individual("a"), reasoner));
		assertEquals(set("new"), SameIndividuals.of(individual("new"), reasoner));
		add(f.getOWLSubClassOfAxiom(f.getOWLThing(), f.getOWLObjectOneOf(individual("a"))));
		assertEquals("not read yet", set("a"), SameIndividuals.of(individual("a"), reasoner));
		reasoner.flush();
		assertEquals(set("a", "b"), SameIndividuals.of(individual("a"), reasoner));
		assertEquals(set("a", "b", "new"), SameIndividuals.of(individual("new"), reasoner));
	}

	/** HermiT keeps the axioms of a question until the next one, and then answers that a is b. Here nothing says so. */
	@Test
	public void theQuestionBeforeDoesNotCount() {
		OWLClassExpression value = f.getOWLObjectHasValue(property("p"), individual("b"));
		add(f.getOWLObjectPropertyAssertionAxiom(property("p"), individual("b"), individual("b")),
				f.getOWLClassAssertionAxiom(f.getOWLThing(), individual("a")), f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(individual("b"), individual("a")), individual("c")));
		Reasoner reasoner = new Reasoner(ontology);
		assertFalse(reasoner.isEntailed(f.getOWLClassAssertionAxiom(value, individual("c"))));
		assertEquals(set("c"), SameIndividuals.of(individual("c"), reasoner));
		assertEquals(set("a"), SameIndividuals.of(individual("a"), reasoner));
	}

	/** What is stated for an individual without a name counts for the one that it is. It isn't among the names. */
	@Test
	public void statementsForAnAnonymousIndividualCount() {
		OWLObjectProperty q = property("q");
		OWLAnonymousIndividual x = f.getOWLAnonymousIndividual();
		add(f.getOWLFunctionalObjectPropertyAxiom(q), f.getOWLObjectPropertyAssertionAxiom(q, individual("a"), individual("b")),
				f.getOWLObjectPropertyAssertionAxiom(q, individual("a"), x), f.getOWLDataPropertyAssertionAxiom(data("p"), x, 5),
				f.getOWLObjectPropertyAssertionAxiom(property("r"), individual("c"), x));
		Reasoner reasoner = new Reasoner(ontology);
		assertEquals(set("b"), SameIndividuals.of(individual("b"), reasoner));
		assertEquals(Collections.singleton(f.getOWLLiteral(5)), DataValues.of(individual("b"), data("p"), reasoner));
		assertEquals(set("c"), CheapInstanceRetrieval.instances(f.getOWLObjectHasValue(property("r"), individual("b")), reasoner));
	}

	@Test(expected = InconsistentOntologyException.class)
	public void aContradictionHasNoNames() {
		add(f.getOWLSameIndividualAxiom(individual("a"), individual("b")), f.getOWLDifferentIndividualsAxiom(individual("a"), individual("b")));
		SameIndividuals.of(individual("a"), new Reasoner(ontology));
	}
}
