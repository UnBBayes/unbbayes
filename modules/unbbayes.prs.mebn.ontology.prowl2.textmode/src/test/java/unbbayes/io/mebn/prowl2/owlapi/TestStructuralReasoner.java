package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;

import org.junit.After;
import org.junit.Before;
import org.junit.Ignore;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasonerFactory;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.util.Debug;

/**
 *  Tests related to usage of structural reasoners
 * created with {@link StructuralReasonerFactory}
 * @author cardialfly
 */
public class TestStructuralReasoner {

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {}

	/**
	 * Performs a simple test which attempts to load an MTheory
	 * from ontology by using only explicit statements (structural reasoner)
	 */
	@Test
	@Ignore("Still needs to be implemented.")
	public void test() throws OWLOntologyCreationException, URISyntaxException, IOException {
		
		// turn on traces and debug to console
		Debug.setDebug(true);
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
		io.setReasonerFactory(new StructuralReasonerFactory());
		
		// make sure load can be performed with no exception
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(
				new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI()));
		assertNotNull(mebn);
	
	}

}
