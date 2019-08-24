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

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.util.Debug;

/**
 *  Tests related to usage of structural reasoners
 * created with {@link StructuralReasonerFactory}
 * @author cardialfly
 */
public class StructuralReasonerTest {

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
//		io.setReasonerFactory(new StructuralDecompositionReasonerFactory());
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory(".*Speed.*",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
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
		
		// load KB
		
		/*
		    Region = {Rgn1, Rgn2}
		    TimeStep = {T0, T1, T2}
		    Object = {Obj1, Obj2}
		    Report = {Rpt1, Rpt2, Rpt3, Rpt4}
		    
			ImageTypeReport(Rpt1) = Tracked
			Location(Obj1) = Rgn1
			Location(Obj2) = Rgn2
			MTI(Rpt1,T0) = Slow
			MTI(Rpt1,T1) = Slow
			MTI(Rpt3,T0) = Medium
			MTI(Rpt2,T1) = Fast
			MTI(Rpt2,T0) = Medium
			PreviousTime(T0) = T0
			PreviousTime(T1) = T0
			PreviousTime(T2) = T1
			ReportedObject(Rpt1) = Obj1
			ReportedObject(Rpt2) = Obj2
			ReportedRegion(Rpt1) = Rgn1
			ReportedRegion(Rpt2) = Rgn2
			TerrainType(Rgn1) = VeryRough
			TerrainType(Rgn2) = Road
			isFirstTimeStep(T0) = true
			isFirstTimeStep(T1) = false
			isFirstTimeStep(T2) = false
		 */
		
	}

}
