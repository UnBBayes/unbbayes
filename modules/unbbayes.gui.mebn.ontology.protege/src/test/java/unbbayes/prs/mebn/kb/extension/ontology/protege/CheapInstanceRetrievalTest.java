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

	private static Set<OWLNamedIndividual> byReasoner(OWLClassExpression expression) {
		return new HashSet<OWLNamedIndividual>(reasoner.getInstances(expression, false).getFlattened());
	}

	private static void assertSameAsReasoner(String expression) {
		OWLClassExpression parsed = kb.parseExpression(expression);
		assertNotNull(expression, parsed);
		Set<OWLNamedIndividual> cheap = CheapInstanceRetrieval.instances(parsed, reasoner);
		assertNotNull("handled: " + expression, cheap);
		assertEquals(expression, byReasoner(parsed), new HashSet<OWLNamedIndividual>(cheap));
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
		assertSameAsReasoner("{T0}");
		assertSameAsReasoner("{T0} that isFirstTimeStep value false");
		assertSameAsReasoner("{T0} that isFirstTimeStep value true");
		assertSameAsReasoner("{T1} that isFirstTimeStep value false");
	}

	/** A named class conjoined with a value restriction: the class's instances are the candidates. */
	@Test
	public void classAndValueRestrictionIsTheReasonersAnswer() {
		assertSameAsReasoner("Object that ( inverse ReportedObject value Rpt1 )");
		assertSameAsReasoner("Report that ( ReportedRegion value Rgn1 )");
	}

	/** Shapes that need the reasoner's tableau are left to it: the caller then asks HermiT. */
	@Test
	public void otherShapesAreLeftToTheReasoner() {
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("Location some Thing"), reasoner));
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("inverse MTI some ( MTI_hasReport value Rpt1 and MTI_hasTimeStep value T0 )"), reasoner));
		assertNull(CheapInstanceRetrieval.instances(null, reasoner));
		assertNull(CheapInstanceRetrieval.instances(kb.parseExpression("Location some Thing"), null));
	}

	/** The knowledge base's own entry point gives the same individuals as the reasoner. */
	@Test
	public void theKnowledgeBaseAnswersLikeTheReasoner() {
		String expression = "inverse ReportedObject value Rpt1";
		Set<Object> viaKb = new HashSet<Object>(kb.getOWLIndividuals(expression, reasoner, reasoner.getRootOntology()));
		assertFalse(viaKb.isEmpty());
		assertTrue(viaKb.equals(new HashSet<Object>(byReasoner(kb.parseExpression(expression)))));
	}
}
