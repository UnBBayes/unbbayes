package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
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
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLObjectProperty;
import org.semanticweb.owlapi.model.OWLObjectPropertyExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.InconsistentOntologyException;

/**
 * The members of a class and the individuals with a value of a property are those that follow from the ontology, whatever was asked before
 * (#3855, #3856). The right answer is always the definition: "x is in C" follows if the ontology together with "x is not in C"
 * contradicts itself, on a new reasoner.
 */
public class EntailedFactsTest {

	private static final String NAME = "http://example.org/joint#"; // the names that JointInstanceCheckTest makes

	private final OWLOntologyManager manager = OWLManager.createOWLOntologyManager();
	private final OWLDataFactory f = manager.getOWLDataFactory();
	private final OWLNamedIndividual i0 = individual("i0"), i1 = individual("i1"), i2 = individual("i2"), i3 = individual("i3");
	private final OWLObjectProperty p1 = property("p1"), p2 = property("p2");
	private final OWLClass red = f.getOWLClass(IRI.create(NAME + "C0"));
	private OWLOntology ontology;

	/** Some of HermiT's own assertions fail under {@code -ea}, as in {@link ProtegeGuiQueryPathTest}; the program runs without them. */
	@BeforeClass
	public static void disableHermiTAssertions() {
		Reasoner.class.getClassLoader().setPackageAssertionStatus("org.semanticweb.HermiT", false);
	}

	@Before
	public void newOntology() throws Exception {
		ontology = manager.createOntology();
	}

	private OWLNamedIndividual individual(String name) {
		return f.getOWLNamedIndividual(IRI.create(NAME + name));
	}

	private OWLObjectProperty property(String name) {
		return f.getOWLObjectProperty(IRI.create(NAME + name));
	}

	private Reasoner reasoner(OWLAxiom... axioms) {
		for (OWLAxiom axiom : axioms) {
			manager.addAxiom(ontology, axiom);
		}
		return new Reasoner(ontology);
	}

	private static Set<OWLNamedIndividual> set(OWLNamedIndividual... individuals) {
		return new HashSet<OWLNamedIndividual>(Arrays.asList(individuals));
	}

	/** The definition, on a new reasoner for each individual. */
	private Set<OWLNamedIndividual> byDefinition(OWLClassExpression expression) {
		Set<OWLNamedIndividual> ret = new HashSet<OWLNamedIndividual>();
		for (OWLNamedIndividual individual : ontology.getIndividualsInSignature()) {
			OWLAxiom opposite = f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(expression), individual);
			if (ontology.containsAxiom(opposite)) {
				continue; // it is stated: adding it changes nothing, and taking it out afterwards would change the ontology
			}
			manager.addAxiom(ontology, opposite);
			if (!new Reasoner(ontology).isConsistent()) {
				ret.add(individual);
			}
			manager.removeAxiom(ontology, opposite);
		}
		return ret;
	}

	/** #3855: i2 is i0 or i1, nobody knows which. HermiT says that i1 is red too, and its isEntailed repeats it. */
	@Test
	public void anIndividualThatIsOnlyPossiblyAMemberIsNotListed() {
		Reasoner reasoner = reasoner(f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(i0, i1), i2), f.getOWLClassAssertionAxiom(red, i2));
		assertEquals(set(i2), CheapInstanceRetrieval.allInstances(red, reasoner));
	}

	/** #3856: i1 is i0 or i3, so i3 isn't sure to have the value. */
	@Test
	public void anIndividualThatOnlyPossiblyHasTheValueIsNotListed() {
		Reasoner reasoner = reasoner(f.getOWLObjectPropertyAssertionAxiom(p1, i1, i0), f.getOWLSameIndividualAxiom(i0, i2),
				f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(i0, i3), i1), f.getOWLObjectPropertyAssertionAxiom(p2, i1, i3));
		assertEquals(set(i1), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(p1, i2), reasoner));
	}

	/** Only the test finds i2: p1 leads to i0 from i1 or i2, and i1 isn't red. */
	@Test
	public void aMemberThatIsFoundByExclusionIsListed() {
		Reasoner reasoner = reasoner(f.getOWLObjectPropertyDomainAxiom(p1, f.getOWLObjectOneOf(i1, i2)),
				f.getOWLClassAssertionAxiom(f.getOWLObjectSomeValuesFrom(f.getOWLObjectInverseOf(p1), red), i0),
				f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(red), i1));
		assertEquals(set(i2), CheapInstanceRetrieval.allInstances(red, reasoner));
	}

	/** Facts that need no choice: a subclass, a property below another one, an inverse and a second name. */
	@Test
	public void ordinaryStatementsAreListed() {
		OWLClass darkRed = f.getOWLClass(IRI.create(NAME + "C1"));
		Reasoner reasoner = reasoner(f.getOWLSubClassOfAxiom(darkRed, red), f.getOWLClassAssertionAxiom(darkRed, i0),
				f.getOWLSameIndividualAxiom(i0, i3), f.getOWLSubObjectPropertyOfAxiom(p2, p1), f.getOWLObjectPropertyAssertionAxiom(p2, i1, i0));
		assertEquals(set(i0, i3), CheapInstanceRetrieval.allInstances(red, reasoner));
		assertEquals(set(i1), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(p1, i3), reasoner));
		assertEquals(set(i0, i3), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(f.getOWLObjectInverseOf(p1), i1), reasoner));
	}

	/** The same ontology as in {@link #anIndividualThatOnlyPossiblyHasTheValueIsNotListed}, asked from the other side. */
	@Test
	public void theValuesOfAPropertyAreThoseThatFollow() {
		Reasoner reasoner = reasoner(f.getOWLObjectPropertyAssertionAxiom(p1, i1, i0),
				f.getOWLClassAssertionAxiom(f.getOWLObjectOneOf(i0, i3), i1), f.getOWLObjectPropertyAssertionAxiom(p2, i1, i3));
		assertEquals(set(i0), CheapInstanceRetrieval.values(i1, p1, reasoner));
		assertEquals("only possible, if i3 is i1", set(), CheapInstanceRetrieval.values(i3, p1, reasoner));
		assertEquals(set(i1), CheapInstanceRetrieval.values(i0, f.getOWLObjectInverseOf(p1), reasoner));
	}

	/** One name is enough: a finding for each name would contradict the others. */
	@Test
	public void aValueWithTwoNamesIsNotAddedTwice() {
		Reasoner reasoner = reasoner(f.getOWLObjectPropertyAssertionAxiom(p1, i1, i0), f.getOWLSameIndividualAxiom(i0, i2));
		assertEquals(reasoner.getObjectPropertyValues(i1, p1).getFlattened(), CheapInstanceRetrieval.values(i1, p1, reasoner));
	}

	/** HermiT doesn't write the values of these into its model, so each individual is tested. */
	@Test
	public void valuesOfATransitivePropertyAndOfAChainAreListed() {
		Reasoner reasoner = reasoner(f.getOWLTransitiveObjectPropertyAxiom(p1), f.getOWLObjectPropertyAssertionAxiom(p1, i0, i1),
				f.getOWLObjectPropertyAssertionAxiom(p1, i1, i2), f.getOWLSubPropertyChainOfAxiom(Arrays.asList(p1, p1), p2));
		assertEquals(set(i0, i1), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(p1, i2), reasoner));
		assertEquals(set(i0), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(p2, i2), reasoner));
	}

	/** Each value follows, and each one that follows is there under one of its names. */
	private void checkValues(Reasoner reasoner, OWLNamedIndividual individual, OWLObjectPropertyExpression property) {
		if (!ontology.containsObjectPropertyInSignature(property.getNamedProperty().getIRI()) || !ontology.containsIndividualInSignature(individual.getIRI())) {
			return; // the program doesn't ask that, and HermiT has an error for it
		}
		Set<OWLNamedIndividual> values = CheapInstanceRetrieval.values(individual, property, reasoner);
		Set<OWLNamedIndividual> withNames = new HashSet<OWLNamedIndividual>();
		for (OWLNamedIndividual value : values) {
			withNames.addAll(SameIndividuals.of(value, reasoner));
		}
		assertEquals(property + " of " + individual + " in " + ontology.getAxioms(),
				byDefinition(f.getOWLObjectHasValue(f.getOWLObjectInverseOf(property).getSimplified(), individual)), withNames);
	}

	@Test
	public void aChangeOfTheOntologyIsRead() {
		Reasoner reasoner = reasoner(f.getOWLClassAssertionAxiom(red, i0));
		assertEquals(set(i0), CheapInstanceRetrieval.allInstances(red, reasoner));
		manager.addAxiom(ontology, f.getOWLClassAssertionAxiom(red, i1));
		reasoner.flush();
		assertEquals(set(i0, i1), CheapInstanceRetrieval.allInstances(red, reasoner));
	}

	/** As before: the reasoner says what is wrong, instead of an empty answer. */
	@Test(expected = InconsistentOntologyException.class)
	public void anOntologyThatContradictsItselfIsAnError() {
		Reasoner reasoner = reasoner(f.getOWLClassAssertionAxiom(red, i0), f.getOWLClassAssertionAxiom(f.getOWLObjectComplementOf(red), i0));
		CheapInstanceRetrieval.allInstances(red, reasoner);
	}

	@Test
	public void whatIsNotAskedHereIsLeftToTheReasoner() {
		Reasoner reasoner = reasoner(f.getOWLClassAssertionAxiom(red, i0));
		assertNull(EntailedFacts.membersOf(f.getOWLThing(), reasoner));
		assertNull(EntailedFacts.having(f.getOWLTopObjectProperty(), i0, reasoner));
		assertNull("not in the ontology", EntailedFacts.having(p1, i1, reasoner));
		assertEquals(set(), CheapInstanceRetrieval.allInstances(f.getOWLObjectHasValue(p1, i1), reasoner));
		assertEquals(set(i0), CheapInstanceRetrieval.allInstances(f.getOWLThing(), reasoner));
	}

	/**
	 * Random ontologies, all their questions one after the other on one reasoner. Some state a transitive property. HermiT's own lists give
	 * wrong answers here, so this fails without the tests of {@link EntailedFacts}.
	 */
	@Test
	public void randomQuestionsHaveTheRightAnswerInAnyOrder() throws Exception {
		JointInstanceCheckTest generator = new JointInstanceCheckTest();
		generator.newOntology();
		int asked = 0;
		for (int seed = 0; seed < 120; seed++) {
			Random random = new Random(3855L + seed * 7919L);
			ontology = manager.createOntology();
			for (int k = 3 + random.nextInt(8); k > 0; k--) {
				manager.addAxiom(ontology, generator.axiom(random));
			}
			if (random.nextInt(4) == 0) {
				manager.addAxiom(ontology, f.getOWLTransitiveObjectPropertyAxiom(property("p" + random.nextInt(3))));
			}
			Reasoner reasoner;
			try {
				reasoner = new Reasoner(ontology);
				if (!reasoner.isConsistent()) {
					continue;
				}
			} catch (IllegalArgumentException e) {
				continue; // OWL doesn't allow every use of a transitive property, and HermiT refuses those
			}
			for (int k = 0; k < 6; k++) {
				OWLClassExpression question = random.nextInt(3) == 0 ? f.getOWLClass(IRI.create(NAME + "C" + random.nextInt(3)))
						: f.getOWLObjectHasValue(generator.anyProperty(random), individual("i" + random.nextInt(4)));
				assertEquals(question + " in " + ontology.getAxioms(), byDefinition(question),
						new HashSet<OWLNamedIndividual>(CheapInstanceRetrieval.allInstances(question, reasoner)));
				asked++;
				checkValues(reasoner, individual("i" + random.nextInt(4)), generator.anyProperty(random));
			}
		}
		assertTrue("too few questions: " + asked, asked > 300);
	}
}
