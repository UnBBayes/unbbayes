/**
 * 
 */
package unbbayes;

import java.io.File;
import java.util.List;

import org.osgi.framework.Bundle;

import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import junit.textui.TestRunner;
import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.protege.Protege41CompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.kb.extension.ontology.protege.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ontology.protege.ProtegeBundleLauncher;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class PROWL2TextModeRunnerTest extends TestCase {

	/**
	 * @param name
	 */
	public PROWL2TextModeRunnerTest(String name) {
		super(name);
	}

	/* (non-Javadoc)
	 * @see junit.framework.TestCase#setUp()
	 */
	protected void setUp() throws Exception {
		super.setUp();
	}

	/* (non-Javadoc)
	 * @see junit.framework.TestCase#tearDown()
	 */
	protected void tearDown() throws Exception {
		super.tearDown();
	}

	/**
	 * Test method for {@link PROWL2TextModeRunner#callLaskeyAlgorithm(MultiEntityBayesianNetwork, KnowledgeBase, String, String...)}
	 * @throws Exception 
	 */
	public final void test() throws Exception {

		// This is so the JUnit test does not die on AssertionError thrown by the HermiT
		org.semanticweb.HermiT.hierarchy.InstanceManager.class.getClassLoader()
				.setClassAssertionStatus(org.semanticweb.HermiT.hierarchy.InstanceManager.class.getName(), false);
		
		Debug.setDebug(true);
		Debug.println("Enabled debug mode");
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		
		// load owl (content in ubf is not needed when not using GUI)
		MebnIO mebnIO = Protege41CompatiblePROWL2IO.newInstance();
		File owlFile = new File(getClass().getResource("/VehicleIdentification/VehicleIdentification.owl").toURI());
		assertNotNull(mebnIO);
		assertNotNull(owlFile);
		assertTrue(owlFile.exists());
		
		// load TBox (MTheory without findings nor entity instances)
		MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);
		assertNotNull(mebn);
		
		// check that all resident nodes have possible states
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
		
		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertTrue(knowledgeBase instanceof PROWL2KnowledgeBase);
		
		// associate kb with the abox file, which is the same of tbox
		knowledgeBase.loadModule(owlFile, true);
		
		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn,knowledgeBase);
		
		/*
		 * Instances expected in abox:
		 * Region = {Rgn1, Rgn2}
		 * TimeStep = {T0, T1, T2}
		 * Object = {Obj1, Obj2}
		 * Report = {Rpt1, Rpt2, Rpt3, Rpt4}
		 */
		ObjectEntity objEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Region");
		assertEquals(2, objEntity.getInstanceList().size());
		objEntity = mebn.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		assertEquals(3, objEntity.getInstanceList().size());
		objEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Object");
		assertEquals(2, objEntity.getInstanceList().size());
		objEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Report");
		assertEquals(4, objEntity.getInstanceList().size());
		
		
		/*
		 * Findings expected in abox:
		 * ImageTypeReport(Rpt1) = Tracked
		 * Location(Obj1) = Rgn1
		 * Location(Obj2) = Rgn2
		 * MTI(Rpt1,T0) = Slow
		 * MTI(Rpt1,T1) = Slow
		 * MTI(Rpt3,T0) = Medium
		 * MTI(Rpt2,T1) = Fast
		 * MTI(Rpt2,T0) = Medium
		 * PreviousTime(T0) = T0
		 * PreviousTime(T1) = T0
		 * PreviousTime(T2) = T1
		 * ReportedObject(Rpt1) = Obj1
		 * ReportedObject(Rpt2) = Obj2
		 * ReportedRegion(Rpt1) = Rgn1
		 * ReportedRegion(Rpt2) = Rgn2
		 * TerrainType(Rgn1) = VeryRough
		 * TerrainType(Rgn2) = Road
		 * isFirstTimeStep(T0) = true
		 * isFirstTimeStep(T1) = false
		 * isFirstTimeStep(T2) = false
		 */
		
		
		// Query ObjectType(Obj1) just for the purpose of testing a query (to make sure that the finding is considered)
		String[] queryParam = {"Obj1"};
		@SuppressWarnings("deprecation")
		ProbabilisticNetwork net = textModeRunner.callLaskeyAlgorithm(
					mebn, 
					knowledgeBase, 
					"ObjectType", 
					queryParam
				);
		
		/*
		 * Net is expected to contain:
		 *   - ObjectType__Obj1
		 *   - MTI__Rpt1_T1
		 *   - TerrainType__Rgn1
		 *   - ImageTypeReport__Rpt1
		 *   - Speed__Obj1_T1
		 *   - Speed__Obj1_T0
		 *   - Weather__Rgn1
		 */
		assertNotNull(net);
		// and since #4183 ReportedObject of Rpt3 and Rpt4, which nobody knows, and what they connect: the same nodes of Obj2
		assertEquals(net.getNodes().toString(), 14, net.getNodeCount());
		assertNotNull(net.getNode("MTI__Rpt1_T1"));
		assertNotNull(net.getNode("TerrainType__Rgn1"));
		assertNotNull(net.getNode("ImageTypeReport__Rpt1"));
		assertNotNull(net.getNode("Speed__Obj1_T1"));
		assertNotNull(net.getNode("Speed__Obj1_T0"));
		assertNotNull(net.getNode("Weather__Rgn1"));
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
		
		try {
			// stop the main protege bundle explicitly
			((Protege41CompatiblePROWL2IO) mebnIO).getProtegeBundleLauncher().getProtegeBundle().stop(0);
		} catch (Exception e) {
			e.printStackTrace();
		}
		for (Bundle bundle : ((ProtegeBundleLauncher)((Protege41CompatiblePROWL2IO) mebnIO).getProtegeBundleLauncher()).getLoadedBundles()) {
			try {
				bundle.stop();
				bundle.uninstall();
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
		
		// dispose all GUI frames
		for (java.awt.Frame frame : java.awt.Frame.getFrames()) {
			frame.dispose();
		}
		
	}
	


	/**
	 * New versions of eclipse seem to cause conflicts between multi-thread instances of protege/owlapi
	 * when executing JUnit.
	 * Please, run this suite (see {@link #main(String[])}) in case you find such problems.
	 * @return
	 */
	public static Test suite() {
		TestSuite suite = new TestSuite(PROWL2TextModeRunnerTest.class.getName());
		//$JUnit-BEGIN$
		suite.addTestSuite(PROWL2TextModeRunnerTest.class);
		//$JUnit-END$
		return suite;
	}
	
	public static void main(String[] args) {
		TestRunner runner = new TestRunner(System.out);
		runner.run(suite());
		System.exit(0);
	}

}
