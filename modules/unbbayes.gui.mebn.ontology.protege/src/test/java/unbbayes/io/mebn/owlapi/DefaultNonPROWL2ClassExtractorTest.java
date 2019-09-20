package unbbayes.io.mebn.owlapi;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.Collection;

import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.UbfIO2;
import unbbayes.io.mebn.UbfIO2Test;
import unbbayes.io.mebn.protege.IProtegeStorageImplementorDecorator;
import unbbayes.prs.Graph;
import unbbayes.prs.mebn.IRIAwareMultiEntityBayesianNetwork;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.Debug;
import unbbayes.util.IBridgeImplementor;
import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import junit.textui.TestRunner;

public class DefaultNonPROWL2ClassExtractorTest extends TestCase {
	
	INonPROWLClassExtractor extractor;

	public DefaultNonPROWL2ClassExtractorTest(String name) {
		super(name);
	}

	protected void setUp() throws Exception {
		super.setUp();
		extractor = DefaultNonPROWL2ClassExtractor.getInstance();
	}


	public final void testGetPROWLClasses() throws LoadException, IOException, URISyntaxException {

		// This is so the JUnit test does not die on AssertionError thrown by the HermiT
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
				.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		
		UbfIO2 io = UbfIO2.getInstance();
		Debug.setDebug(true);
		
		File input = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.ubf").toURI());
		assertTrue(input.exists());
		
		IRIAwareMultiEntityBayesianNetwork mebn = (IRIAwareMultiEntityBayesianNetwork) io.load(input);
		assertNotNull(mebn);
		
		IBridgeImplementor bridge = mebn.getStorageImplementor();
		assertNotNull(bridge);
		
		assertTrue(IProtegeStorageImplementorDecorator.class.isAssignableFrom(bridge.getClass()));
		IProtegeStorageImplementorDecorator decorator = (IProtegeStorageImplementorDecorator) bridge;
		
		OWLReasoner reasoner = decorator.getOWLReasoner();
		assertNotNull(reasoner);
		
		OWLOntology ontology = reasoner.getRootOntology();
		assertNotNull(ontology);
		
		Collection<OWLClassExpression> owlClasses = extractor.getPROWLClasses(ontology);
		assertNotNull(owlClasses);
		assertFalse(owlClasses.isEmpty());
		for (OWLClassExpression classExpression : owlClasses) {
			String iri = classExpression.asOWLClass().getIRI().toString();
			assertTrue(iri, iri.contains("http://www.pr-owl.org/pr-owl"));
		}
		
		owlClasses = extractor.getNonPROWLClasses(ontology);
		assertNotNull(owlClasses);
		assertFalse(owlClasses.isEmpty());
		for (OWLClassExpression classExpression : owlClasses) {
			String iri = classExpression.asOWLClass().getIRI().toString();
			assertFalse(iri, iri.contains("http://www.pr-owl.org/pr-owl"));
		}
		
		
		
		
		
		
	}
	
	

	/**
	 * New versions of eclipse seem to cause conflicts between multi-thread instances of protege/owlapi
	 * when executing JUnit.
	 * Please, run this suite (see {@link #main(String[])}) in case you find such problems.
	 * @return
	 */
	public static Test suite() {
		TestSuite suite = new TestSuite(DefaultNonPROWL2ClassExtractorTest.class.getName());
		//$JUnit-BEGIN$
		suite.addTestSuite(UbfIO2Test.class);
		//$JUnit-END$
		return suite;
	}
	
	public static void main(String[] args) {
		TestRunner runner = new TestRunner(System.out);
		runner.run(suite());
		System.exit(0);
	}

}
