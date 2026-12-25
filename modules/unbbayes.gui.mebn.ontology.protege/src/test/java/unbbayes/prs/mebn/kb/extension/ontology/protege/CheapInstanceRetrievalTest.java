package unbbayes.prs.mebn.kb.extension.ontology.protege;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.HashSet;
import java.util.Set;

import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.UbfIO2;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.Debug;

/**
 * {@link CheapInstanceRetrieval} gives exactly the answer of HermiT's {@code getInstances} for the shapes it takes
 * over, and leaves the others to the reasoner (#2617). The expressions are the ones a PR-OWL 2 query of the
 * VehicleIdentification example asks (ProtegeGuiQueryPathTest), plus the shapes around them.
 */
public class CheapInstanceRetrievalTest {

	private static PROWL2KnowledgeBase kb;
	private static OWLReasoner reasoner;

	@BeforeClass
	public static void load() throws Exception {
		// HermiT throws AssertionErrors under -ea, as in ProtegeGuiQueryPathTest
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader().setClassAssertionStatus(
				org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		Debug.setDebug(false);
		File ubf = new File(CheapInstanceRetrievalTest.class.getResource("/VehicleIdentification/VehicleIdentification.ubf").toURI());
		MultiEntityBayesianNetwork mtheory = (MultiEntityBayesianNetwork) UbfIO2.getInstance().load(ubf);
		kb = (PROWL2KnowledgeBase) new PROWL2KnowledgeBaseBuilder().buildKB(mtheory, null);
		reasoner = kb.getDefaultOWLReasoner();
	}

	/**
	 * The answer by the reasoner's own tests: it confirms each individual, and it confirms that nobody else has to be an instance
	 * ({@link JointInstanceCheck}, which doesn't use the lookups that are tested here). HermiT's list says the same, but it takes seconds
	 * for each question, 94% of this class's time (#3628).
	 */
	private static Set<OWLNamedIndividual> byReasoner(OWLClassExpression expression) {
		Set<OWLNamedIndividual> ret = JointInstanceCheck.instances(expression, reasoner);
		assertNotNull("settled by the reasoner: " + expression, ret);
		return ret;
	}

	private static void assertSameAsReasoner(String expression) {
		OWLClassExpression parsed = kb.parseExpression(expression);
		assertNotNull(expression, parsed);
		Set<OWLNamedIndividual> cheap = CheapInstanceRetrieval.instances(parsed, reasoner);
		assertNotNull("handled: " + expression, cheap);
		assertEquals(expression, byReasoner(parsed), new HashSet<OWLNamedIndividual>(cheap));
	}

	/** Compares with the names that HermiT's own list gives (written down on 2026-12-24, because the list takes a second or more). */
	private static void assertAnswer(String expression, String names) {
		assertNotNull("handled: " + expression, CheapInstanceRetrieval.instances(kb.parseExpression(expression), reasoner));
		assertEquals(expression, names, names(expression));
	}

	/** {@code P value i} and {@code inverse P value i}: the property values of the individual. */
	@Test
	public void propertyValuesAreTheReasonersAnswer() {
		for (String e : new String[] { "inverse ReportedObject value Rpt1", "inverse ObjectType value Obj1",
				"inverse Location value Obj1", "inverse PreviousTime value T1", "inverse reportsVehicleType value Rpt1",
				"ReportedObject value Obj1", "ReportedRegion value Rgn1" }) {
			assertSameAsReasoner(e);
		}
	}

	/** A nominal alone, and conjoined with a data value (checked for the one candidate, not for every individual). */
	@Test
	public void nominalsAndDataValuesAreTheReasonersAnswer() {
		assertAnswer("{T0}", "[T0]");
		assertAnswer("{T0} that isFirstTimeStep value false", "[]");
		assertAnswer("{T0} that isFirstTimeStep value true", "[T0]");
		assertAnswer("{T1} that isFirstTimeStep value false", "[T1]");
	}

	/** A named class conjoined with a value restriction: the class's instances are the candidates. */
	@Test
	public void classAndValueRestrictionIsTheReasonersAnswer() {
		assertAnswer("Object that ( inverse ReportedObject value Rpt1 )", "[Obj1]");
		assertAnswer("Report that ( ReportedRegion value Rgn1 )", "[Rpt1]");
	}

	/** Shapes that need the reasoner's tableau are left to it: the caller then asks HermiT. */
	@Test
	public void otherShapesAreLeftToTheReasoner() {
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("Location some Thing"), reasoner));
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("inverse MTI some ( MTI_hasReport value Rpt1 and MTI_hasTimeStep value T0 )"), reasoner));
		assertNull(CheapInstanceRetrieval.instances(null, reasoner));
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("Location some Thing"), null));
	}

	/** The names of the individuals that the program finds, sorted. */
	private static String names(String expression) {
		java.util.TreeSet<String> ret = new java.util.TreeSet<String>();
		for (OWLNamedIndividual found : CheapInstanceRetrieval.allInstances(kb.parseExpression(expression), reasoner)) {
			ret.add(found.getIRI().getFragment());
		}
		return ret.toString();
	}

	/**
	 * One test for all individuals together (#3628). HermiT gives the same names, but it needs seconds for each of these questions, so
	 * they are written down here; {@link JointInstanceCheckTest} compares many more questions on ontologies that are small.
	 */
	@Test
	public void questionsThatNeedOneTestForAllIndividuals() {
		String[][] questions = { { "Location some Thing", "[Obj1, Obj2]" }, { "isFirstTimeStep value true", "[T0]" },
				{ "inverse MTI some ( MTI_hasReport value Rpt1 and MTI_hasTimeStep value T0 )", "[Slow]" } };
		for (String[] question : questions) {
			assertNotNull("answered without HermiT's slow way: " + question[0], JointInstanceCheck.instances(kb.parseExpression(question[0]), reasoner));
			assertEquals(question[0], question[1], names(question[0]));
		}
	}

	/** What the reader of .owl files asks for each random variable that a node names: the class has few instances to test (#3628). */
	@Test
	public void theReadersQuestionNeedsNoTestForEachIndividual() {
		String question = "DomainResidentNode that hasMExpression some (typeOfMExpression value RV_Location)";
		assertNotNull(CheapInstanceRetrieval.instances(kb.parseExpression(question), reasoner));
		assertEquals("[Domain_Res.Location]", names(question));
	}

	/** The knowledge base's own entry point gives the same individuals as the reasoner. */
	@Test
	public void theKnowledgeBaseAnswersLikeTheReasoner() {
		String expression = "inverse ReportedObject value Rpt1";
		Set<Object> viaKb = new HashSet<Object>(kb.getOWLIndividuals(expression, reasoner, reasoner.getRootOntology()));
		assertFalse(viaKb.isEmpty());
		assertTrue(viaKb.equals(new HashSet<Object>(byReasoner(kb.parseExpression(expression)))));
	}

	/**
	 * No unique name assumption: a functional property with two values makes them the same individual, and then
	 * {i} and {@code P value i} hold for both names, as HermiT's own {@code getInstances} says (review of #2661).
	 */
	@Test
	public void entailedSameIndividualsAreInstancesToo() throws Exception {
		org.semanticweb.owlapi.model.OWLOntologyManager manager = org.semanticweb.owlapi.apibinding.OWLManager.createOWLOntologyManager();
		org.semanticweb.owlapi.model.OWLDataFactory f = manager.getOWLDataFactory();
		String ns = "http://example.org/same#";
		org.semanticweb.owlapi.model.OWLOntology ontology = manager.createOntology(org.semanticweb.owlapi.model.IRI.create("http://example.org/same"));
		org.semanticweb.owlapi.model.OWLNamedIndividual a = f.getOWLNamedIndividual(org.semanticweb.owlapi.model.IRI.create(ns + "a"));
		org.semanticweb.owlapi.model.OWLNamedIndividual b = f.getOWLNamedIndividual(org.semanticweb.owlapi.model.IRI.create(ns + "b"));
		org.semanticweb.owlapi.model.OWLNamedIndividual c = f.getOWLNamedIndividual(org.semanticweb.owlapi.model.IRI.create(ns + "c"));
		org.semanticweb.owlapi.model.OWLNamedIndividual x = f.getOWLNamedIndividual(org.semanticweb.owlapi.model.IRI.create(ns + "x"));
		org.semanticweb.owlapi.model.OWLObjectProperty p = f.getOWLObjectProperty(org.semanticweb.owlapi.model.IRI.create(ns + "p"));
		org.semanticweb.owlapi.model.OWLObjectProperty q = f.getOWLObjectProperty(org.semanticweb.owlapi.model.IRI.create(ns + "q"));
		manager.addAxiom(ontology, f.getOWLFunctionalObjectPropertyAxiom(p));
		manager.addAxiom(ontology, f.getOWLObjectPropertyAssertionAxiom(p, a, b)); // p is functional, so b = c
		manager.addAxiom(ontology, f.getOWLObjectPropertyAssertionAxiom(p, a, c));
		manager.addAxiom(ontology, f.getOWLObjectPropertyAssertionAxiom(q, x, b)); // x q b, hence x q c
		OWLReasoner same = new org.semanticweb.HermiT.Reasoner(ontology);
		for (OWLClassExpression e : new OWLClassExpression[] { f.getOWLObjectOneOf(b), f.getOWLObjectOneOf(c),
				f.getOWLObjectHasValue(q, b), f.getOWLObjectHasValue(q, c), f.getOWLObjectHasValue(p.getInverseProperty(), a),
				f.getOWLObjectIntersectionOf(f.getOWLObjectOneOf(b), f.getOWLObjectHasValue(p.getInverseProperty(), a)) }) {
			Set<OWLNamedIndividual> cheap = CheapInstanceRetrieval.instances(e, same);
			assertNotNull(e.toString(), cheap);
			assertEquals(e.toString(), new HashSet<OWLNamedIndividual>(same.getInstances(e, false).getFlattened()), new HashSet<OWLNamedIndividual>(cheap));
		}
		// the two names really are one individual here, so the test would fail without getSameIndividuals
		assertTrue(CheapInstanceRetrieval.instances(f.getOWLObjectOneOf(b), same).contains(c));
		assertTrue(CheapInstanceRetrieval.instances(f.getOWLObjectHasValue(q, c), same).contains(x));
	}
}
