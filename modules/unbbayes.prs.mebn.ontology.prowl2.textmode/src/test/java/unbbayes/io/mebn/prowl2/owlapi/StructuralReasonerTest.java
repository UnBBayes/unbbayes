package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLClass;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasonerFactory;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegator;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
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
	 * @throws Exception 
	 */
	@Test
	public void test() throws Exception {
		
		// turn on traces and debug to console
		Debug.setDebug(true);
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
//		io.setReasonerFactory(new StructuralDecompositionReasonerFactory());
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory(".*MTI.*",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/VehicleIdentification/VehicleIdentification.owl").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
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
		

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);
		
		// associate kb with the abox file
		knowledgeBase.loadModule(mebnFile, true);
		
		// make sure mebn instance is associated with same OWL reasoner instance
		assertTrue(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator);
		assertTrue(knowledgeBase instanceof PROWL2KnowledgeBase);
		assertEquals(((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getOWLReasoner(), ((PROWL2KnowledgeBase)knowledgeBase).getDefaultOWLReasoner());
		assertTrue(((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getOWLReasoner() instanceof PatternMatchReasonerDelegator);
		
		// check that we can query for owl:Thing with this reasoner
		OWLClassExpression owlThing = ((PROWL2KnowledgeBase)knowledgeBase).getDefaultOWLReasoner().getRootOntology().getOWLOntologyManager().getOWLDataFactory().getOWLThing();
		assertFalse(((PROWL2KnowledgeBase)knowledgeBase).getDefaultOWLReasoner().getInstances(owlThing, false).isEmpty());
		
		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn,knowledgeBase);
		
		// Query ObjectType(Obj1) just for the purpose of testing a query (to make sure that the finding is considered)
		String[] queryParam = {"Obj1"};
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "ObjectType", queryParam)), 
				knowledgeBase, mebn);
		assertNotNull(net);

		assertEquals(7, net.getNodeCount());
		assertNotNull(net.getNode("MTI__Rpt1_T1"));
		assertNotNull(net.getNode("TerrainType__Rgn1"));
		assertNotNull(net.getNode("ImageTypeReport__Rpt1"));
		assertNotNull(net.getNode("Speed__Obj1_T1"));
		assertNotNull(net.getNode("Speed__Obj1_T0"));
		assertNotNull(net.getNode("Weather__Rgn1"));
		
		// by the way, this query should contain the queried node...
		assertNotNull(net.getNode("ObjectType__Obj1"));
		
		// basic sanity check about states and probabilities
		for (Node node : net.getNodes()) {
			assertNotNull(node);
			assertNotNull(node.getName());	// the node name
			assertFalse(node.getName().trim().isEmpty());
			assertTrue(node.toString(), node.getStatesSize() > 0);
			for (int state = 0; state < node.getStatesSize(); state++) {
				// the node state
				assertNotNull(node.getName() + ", state " + state , node.getStateAt(state));	
				assertFalse(node.getName() + ", state " + state , node.getStateAt(state).trim().isEmpty());
				assertTrue(node.getName() + ", class = " + node.getClass(), node instanceof ProbabilisticNode);
				if (node instanceof ProbabilisticNode) {
					// extract probability of current state
					float prob = ((ProbabilisticNode)node).getMarginalAt(state);
					// assert probability is above 0 (with some error margin)
					assertTrue(node.getName() + ", state " + state , prob >= -0.00005);
					// assert probability is below 1 (with some error margin)
					assertTrue(node.getName() + ", state " + state , prob <= 1.00005);
				}
			}
			
		}
		
	}

}
