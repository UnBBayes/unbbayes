package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLOntologyCreationException;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasonerFactory;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.StructuralDecompositionReasonerFactory;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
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
	public void test() throws OWLOntologyCreationException, URISyntaxException, IOException {
		
		// turn on traces and debug to console
		Debug.setDebug(true);
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
		io.setReasonerFactory(new StructuralDecompositionReasonerFactory());
		
		// make sure load can be performed with no exception
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(
				new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI()));
		assertNotNull(mebn);
	

		// check that all resident nodes have possible states
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
	}

}
