package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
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
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLDataFactory;
import org.semanticweb.owlapi.model.OWLDataProperty;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;

/**
 * {@link JointInstanceCheck} gives the answer of HermiT's own tests or none (#3628). The ontologies here are tiny, so HermiT can test every
 * individual by itself. That is what the answers are compared with, and not its getInstances, which misses some individuals here;
 * {@link CheapInstanceRetrievalTest} compares the two on the VehicleIdentification example.
 */
public class JointInstanceCheckTest {

	private static final String NAME = "http://example.org/joint#";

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
		ontology = manager.createOntology(IRI.create("http://example.org/joint" + System.nanoTime()));
	}

	private OWLNamedIndividual individual(String name) {
		return f.getOWLNamedIndividual(IRI.create(NAME + name));
	}

	private OWLObjectProperty property(String name) {
		return f.getOWLObjectProperty(IRI.create(NAME + name));
	}

	private OWLClass type(String name) {
		return f.getOWLClass(IRI.create(NAME + name));
	}

	private void add(OWLAxiom... axioms) {
		for (OWLAxiom axiom : axioms) {
			manager.addAxiom(ontology, axiom);
		}
	}

	private OWLClassExpression has(OWLObjectPropertyExpression property) {
		return f.getOWLObjectSomeValuesFrom(property, f.getOWLThing());
	}

	/** The answer, found with one test for each individual. */
	private Set<OWLNamedIndividual> byReasoner(OWLClassExpression expression, Reasoner reasoner) {
		Set<OWLNamedIndividual> ret = new HashSet<OWLNamedIndividual>();
		for (OWLNamedIndividual individual : reasoner.getInstances(f.getOWLThing(), false).getFlattened()) {
			if (reasoner.isEntailed(f.getOWLClassAssertionAxiom(expression, individual))) {
				ret.add(individual);
			}
		}
		return ret;
	}

	@Test
	public void valuesOfThePropertyAreTheAnswer() {
		OWLNamedIndividual a = individual("a"), b = individual("b"), c = individual("c");
		OWLObjectProperty p = property("p"), q = property("q");
		add(f.getOWLObjectPropertyAssertionAxiom(q, a, b), f.getOWLSubObjectPropertyOfAxiom(q, p),
				f.getOWLClassAssertionAxiom(f.getOWLThing(), c), f.getOWLSubObjectPropertyOfAxiom(property("other"), p));
		Reasoner reasoner = new Reasoner(ontology);
		assertEquals("through the property below it", Collections.singleton(a), JointInstanceCheck.instances(has(p), reasoner));
		assertEquals(Collections.singleton(b), JointInstanceCheck.instances(has(f.getOWLObjectInverseOf(p)), reasoner));
		assertEquals(Collections.singleton(a),
				JointInstanceCheck.instances(f.getOWLObjectSomeValuesFrom(p, f.getOWLObjectHasValue(f.getOWLObjectInverseOf(q), a)), reasoner));
		assertEquals("nobody has one", Collections.emptySet(), JointInstanceCheck.instances(has(property("other")), reasoner));
	}

	/** An individual can have to be an instance without a value that has a name. Then only the reasoner knows. */
	@Test
	public void anInstanceWithoutANamedValueIsLeftToTheReasoner() {
		OWLNamedIndividual a = individual("a"), b = individual("b");
		OWLObjectProperty p = property("p"), q = property("q");
		add(f.getOWLObjectPropertyAssertionAxiom(p, a, b), f.getOWLClassAssertionAxiom(type("A"), b),
				f.getOWLSubClassOfAxiom(type("A"), has(p)), // so b has one too
				f.getOWLClassAssertionAxiom(f.getOWLObjectUnionOf(f.getOWLObjectSomeValuesFrom(q, type("A")),
						f.getOWLObjectSomeValuesFrom(q, type("B"))), a)); // one of the two, so a has a q
		Reasoner reasoner = new Reasoner(ontology);
		for (OWLClassExpression expression : new OWLClassExpression[] {has(p), has(q)}) {
			assertNull(JointInstanceCheck.instances(expression, reasoner));
		}
		assertEquals(new HashSet<OWLNamedIndividual>(java.util.Arrays.asList(a, b)), byReasoner(has(p), reasoner));
		assertEquals(Collections.singleton(a), byReasoner(has(q), reasoner));
		assertTrue("what the test added is gone", reasoner.isConsistent() && !reasoner.isEntailed(
				f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(has(p)), b)));
	}

	/** Only the candidates matter: b has to be an instance too, for a reason that this class doesn't find, but nobody asks about b. */
	@Test
	public void aQuestionAboutSomeIndividualsHasAnAnswerWithoutTheOthers() {
		OWLNamedIndividual a = individual("a"), b = individual("b"), c = individual("c");
		OWLObjectProperty p = property("p");
		add(f.getOWLObjectPropertyAssertionAxiom(p, a, c), f.getOWLClassAssertionAxiom(has(p), b));
		Reasoner reasoner = new Reasoner(ontology);
		assertNull(JointInstanceCheck.instances(has(p), reasoner));
		assertEquals(Collections.singleton(a), JointInstanceCheck.among(new HashSet<OWLNamedIndividual>(java.util.Arrays.asList(a, c)), has(p), reasoner));
		assertNull("b is asked for", JointInstanceCheck.among(new HashSet<OWLNamedIndividual>(java.util.Arrays.asList(a, b)), has(p), reasoner));
		assertEquals(Collections.emptySet(), JointInstanceCheck.among(new HashSet<OWLNamedIndividual>(), has(p), reasoner));
	}

	/**
	 * HermiT 1.3.1's own list misses an individual if the ontology says that whatever isn't an A is a B, although the value is stated and
	 * its own test confirms the individual. If a newer HermiT finds it, the first check can go.
	 */
	@Test
	public void anIndividualThatHermiTsListMissesIsFound() {
		OWLNamedIndividual a = individual("a");
		OWLObjectProperty p = property("p");
		add(f.getOWLSubClassOfAxiom(f.getOWLObjectComplementOf(type("A")), type("B")), f.getOWLObjectPropertyAssertionAxiom(p, a, individual("b")));
		assertEquals("HermiT's list", Collections.emptySet(), new Reasoner(ontology).getInstances(has(p), false).getFlattened());
		assertTrue(new Reasoner(ontology).isEntailed(f.getOWLClassAssertionAxiom(has(p), a)));
		assertEquals(Collections.singleton(a), JointInstanceCheck.instances(has(p), new Reasoner(ontology)));
	}

	/** HermiT lists c among the values of b, although c may also be a: it looks at one of the two possibilities. */
	@Test
	public void aValueThatIsOnlyPossibleIsNotPartOfAnAnswer() {
		OWLNamedIndividual a = individual("a"), b = individual("b"), c = individual("c");
		OWLObjectProperty p = property("p");
		add(f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(a, b), c), f.getOWLObjectPropertyAssertionAxiom(p, b, b),
				f.getOWLClassAssertionAxiom(type("A"), a));
		Reasoner reasoner = new Reasoner(ontology);
		Set<OWLNamedIndividual> joint = JointInstanceCheck.instances(has(p), reasoner);
		assertTrue(String.valueOf(joint), joint == null || joint.equals(Collections.singleton(b)));
	}

	/** The knowledge base writes findings into the ontology and doesn't tell the reasoner, whose answer is still the old one. */
	@Test
	public void changesThatTheReasonerHasNotReadDoNotCount() {
		OWLNamedIndividual a = individual("a"), b = individual("b");
		OWLObjectProperty p = property("p");
		add(f.getOWLObjectPropertyAssertionAxiom(p, a, b));
		Reasoner reasoner = new Reasoner(ontology);
		assertEquals(Collections.singleton(a), JointInstanceCheck.instances(has(p), reasoner));
		add(f.getOWLObjectPropertyAssertionAxiom(p, individual("new"), b));
		assertEquals(byReasoner(has(p), reasoner), JointInstanceCheck.instances(has(p), reasoner));
		reasoner.flush();
		assertEquals(2, JointInstanceCheck.instances(has(p), reasoner).size());
	}

	@Test
	public void otherShapesAndAnInconsistentOntologyAreLeftToTheReasoner() {
		OWLNamedIndividual a = individual("a");
		OWLObjectProperty p = property("p");
		add(f.getOWLObjectPropertyAssertionAxiom(p, a, a));
		Reasoner reasoner = new Reasoner(ontology);
		assertNull(JointInstanceCheck.instances(null, reasoner));
		assertNull(JointInstanceCheck.instances(has(p), null));
		assertNull(JointInstanceCheck.instances(f.getOWLObjectComplementOf(has(p)), reasoner));
		assertNull(JointInstanceCheck.instances(f.getOWLObjectAllValuesFrom(p, type("A")), reasoner));
		add(f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(has(p)), a));
		assertNull(JointInstanceCheck.instances(has(p), new Reasoner(ontology)));
	}

	/** Every answer for random ontologies is HermiT's. Most of them get one, and some don't, so both ways are tested. */
	@Test(timeout = 60000)
	public void answersForRandomOntologiesAreTheReasoners() throws Exception {
		int[] count = compare(new Random(3628), 150);
		assertTrue(count[0] + " answers, " + count[1] + " left", count[0] > 200 && count[1] > 20);
	}

	private int[] compare(Random random, int ontologies) throws Exception {
		int[] count = new int[2];
		for (int i = 0; i < ontologies; i++) {
			newOntology();
			for (int k = 3 + random.nextInt(8); k > 0; k--) {
				add(axiom(random));
			}
			Reasoner reasoner = new Reasoner(ontology);
			if (!reasoner.isConsistent()) {
				continue;
			}
			// the names of each individual (#3807)
			Set<OWLNamedIndividual> all = ontology.getIndividualsInSignature();
			for (OWLNamedIndividual individual : all) {
				Set<OWLNamedIndividual> names = new HashSet<OWLNamedIndividual>();
				for (OWLNamedIndividual other : all) {
					reasoner.getTableau(); // clears what the question before added, which would count here
					if (reasoner.isEntailed(f.getOWLSameIndividualAxiom(individual, other))) {
						names.add(other);
					}
				}
				assertEquals("names of " + individual + " in " + ontology.getAxioms(), names, SameIndividuals.of(individual, reasoner));
				assertEquals("{" + individual + "} in " + ontology.getAxioms(), names,
						CheapInstanceRetrieval.instances(f.getOWLObjectOneOf(individual), reasoner));
			}
			for (int k = 0; k < 6; k++) {
				OWLClassExpression expression = question(random, 2);
				Set<OWLNamedIndividual> joint = JointInstanceCheck.instances(expression, reasoner);
				count[joint == null ? 1 : 0]++;
				if (joint != null) {
					assertEquals(expression + " in " + ontology.getAxioms(), byReasoner(expression, reasoner), joint);
				}
				Set<OWLNamedIndividual> candidates = new HashSet<OWLNamedIndividual>();
				for (OWLNamedIndividual individual : ontology.getIndividualsInSignature()) {
					if (random.nextInt(3) > 0) {
						candidates.add(individual);
					}
				}
				Set<OWLNamedIndividual> among = JointInstanceCheck.among(candidates, expression, reasoner);
				if (among != null) {
					Set<OWLNamedIndividual> tested = byReasoner(expression, reasoner);
					tested.retainAll(candidates);
					assertEquals(expression + " among " + candidates + " in " + ontology.getAxioms(), tested, among);
				}
			}
		}
		return count;
	}

	private OWLObjectPropertyExpression anyProperty(Random random) {
		OWLObjectProperty p = property("p" + random.nextInt(3));
		return random.nextInt(3) == 0 ? f.getOWLObjectInverseOf(p) : p;
	}

	/** What {@link JointInstanceCheck} answers: <i>some</i>, <i>value</i> (of an object or a data property) and <i>and</i>. */
	private OWLClassExpression question(Random random, int depth) {
		switch (random.nextInt(depth == 0 ? 3 : 5)) {
		case 0:
			return has(anyProperty(random));
		case 1:
			return f.getOWLObjectHasValue(anyProperty(random), individual("i" + random.nextInt(4)));
		case 2:
			return f.getOWLDataHasValue(anyData(random), f.getOWLLiteral(random.nextBoolean()));
		case 3:
			return f.getOWLObjectIntersectionOf(question(random, depth - 1), question(random, depth - 1));
		default:
			return f.getOWLObjectSomeValuesFrom(anyProperty(random), question(random, depth - 1));
		}
	}

	private OWLDataProperty anyData(Random random) {
		return f.getOWLDataProperty(IRI.create(NAME + "d" + random.nextInt(2)));
	}

	private OWLClassExpression anyType(Random random) {
		OWLClass named = type("C" + random.nextInt(3));
		switch (random.nextInt(9)) {
		case 0:
			return f.getOWLObjectSomeValuesFrom(anyProperty(random), named);
		case 1:
			return f.getOWLObjectAllValuesFrom(anyProperty(random), named);
		case 2:
			return f.getOWLObjectComplementOf(named);
		case 3:
			return f.getOWLObjectUnionOf(named, has(anyProperty(random)));
		case 4:
			return f.getOWLObjectMaxCardinality(1, anyProperty(random));
		case 5:
			return f.getOWLObjectOneOf(individual("i" + random.nextInt(4)), individual("i" + random.nextInt(4)));
		case 6:
			return f.getOWLDataHasValue(anyData(random), f.getOWLLiteral(random.nextBoolean()));
		default:
			return named;
		}
	}

	private OWLAxiom axiom(Random random) {
		OWLNamedIndividual one = individual("i" + random.nextInt(4)), other = individual("i" + random.nextInt(4));
		switch (random.nextInt(15)) {
		case 0:
			return f.getOWLSubClassOfAxiom(anyType(random), anyType(random));
		case 1:
			return f.getOWLSubObjectPropertyOfAxiom(anyProperty(random), anyProperty(random));
		case 2:
			return f.getOWLFunctionalObjectPropertyAxiom(anyProperty(random));
		case 3:
			return f.getOWLSymmetricObjectPropertyAxiom(anyProperty(random));
		case 4:
			return f.getOWLObjectPropertyDomainAxiom(anyProperty(random), anyType(random));
		case 5:
			return f.getOWLSameIndividualAxiom(one, individual("i" + random.nextInt(4)));
		case 6:
		case 7:
			return f.getOWLClassAssertionAxiom(anyType(random), one);
		case 8:
			return f.getOWLSubDataPropertyOfAxiom(anyData(random), anyData(random));
		case 9:
		case 10:
			return f.getOWLDataPropertyAssertionAxiom(anyData(random), one, random.nextBoolean());
		default:
			return f.getOWLObjectPropertyAssertionAxiom(anyProperty(random), one, other);
		}
	}
}
