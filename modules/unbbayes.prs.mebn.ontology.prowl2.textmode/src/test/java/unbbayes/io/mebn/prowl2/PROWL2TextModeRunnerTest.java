package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.prowl2.owlapi.IOWLAPIStorageImplementorDecorator;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPIStorageImplementorDecorator;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.CategoricalStateEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBase;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class PROWL2TextModeRunnerTest {


	private static boolean debugMode = true;

	/**
	 * Force {@link Debug#setDebug(boolean)} to true.
	 * @throws Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode   = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * Restore {@link Debug#isDebugMode()} to backup
	 * obtained in {@link #setUpBeforeClass()}
	 * @throws Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}
	

	/**
	 * Test method for {@link unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#saveFindings(unbbayes.prs.mebn.MultiEntityBayesianNetwork, java.io.File)}
	 * to save KB in a file other than the one containing the MTheory.
	 * @throws Exception 
	 */
	@Test
	public final void testSaveFindingsSeparateOWLFile() throws Exception {
		
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());
		
		// load owl (content in ubf is not needed when not using GUI)
		MebnIO mebnIO = OWLAPICompatiblePROWL2IO.newInstance();
		File owlFile = new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		
		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(mebnIO);
		assertNotNull(owlFile);
		assertTrue(owlFile.exists());
		
		// load TBox (MTheory without findings nor entity instances)
		MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);

		// copy blank ABox file (to be filled later with evidences and entity instances) to same directory of ubf file
		Files.copy(
				getClass().getResourceAsStream("/VehicleIdentificationTBox/bkp/VehicleIdentificationABoxBlank.owl"), // blank source to copy
				new File(owlFile.getParentFile(), "VehicleIdentificationABox.owl").toPath(), 	// destination directory and new file name
				StandardCopyOption.REPLACE_EXISTING);	// overwrite existing
		
		// get java.io.File instance of the ABox file I just copied
		File aboxFile = new File(owlFile.getParentFile(), "VehicleIdentificationABox.owl");
		
		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(aboxFile);
		assertTrue(aboxFile.exists());
		
		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		
		// JUnit assertions. Ignore them if not using JUnit
		assertTrue(knowledgeBase instanceof PROWL2KnowledgeBase);
		
		// associate kb with the blank abox file
		knowledgeBase.loadModule(aboxFile, true);
		
		// this is a tweak to make sure the mebn instance is associated with new OWL reasoner instance
		OWLReasoner reasoner = ((PROWL2KnowledgeBase)knowledgeBase).getDefaultOWLReasoner();
		OWLAPIStorageImplementorDecorator storageImpl = OWLAPIStorageImplementorDecorator.newInstance(reasoner.getRootOntology());
		storageImpl.setOWLReasoner(reasoner);
		mebn.setStorageImplementor(storageImpl);
		
		// (optional) copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn,knowledgeBase);
		
		// create new instance of entity "Object"
		ObjectEntity entity = mebn.getObjectEntityContainer().getObjectEntityByName("Object");
		String instanceName = "O1";	// I'm calling it O1 (this is o-one, not zero-one). Instance names must not start with numbers.
		ObjectEntityInstance instance = entity.addInstance(instanceName);
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		mebn.getNamesUsed().add(instanceName); 	// (optional) keep track of names that are already present in mebn
		
		
		// create a finding ObjectType(O1) == Tracked
		ResidentNode residentNode = mebn.getDomainResidentNode("ObjectType");
		CategoricalStateEntity categoricalState = mebn.getCategoricalStatesEntityContainer().getCategoricalState("Tracked");
		ObjectEntityInstance[] arguments = {instance};
		RandomVariableFinding finding = new RandomVariableFinding(
				residentNode, 
				arguments , 
				categoricalState, 
				mebn);
		residentNode.addRandomVariableFinding(finding); 
		
		// also make sure each entity has at least one instance
		for (ObjectEntity ent : mebn.getObjectEntityContainer().getListEntity()) {
			if (ent.getInstanceList().isEmpty()) {
				String name = ent.getName().toLowerCase() + "_0";
				ObjectEntityInstance inst = ent.addInstance(name);
				mebn.getObjectEntityContainer().addEntityInstance(inst);
				// (optional) keep track of names that are already present in mebn
				mebn.getNamesUsed().add(inst.getName()); 	
			}
		}
		
		
		// save the KB (it's associated with a separate file already).
		// this should save O1 and ObjectType(O1) == Tracked in VehicleIdentificationABox.owl
		textModeRunner.saveKnowledgeBase(aboxFile, knowledgeBase, mebn);
		
		
		
		// Query ObjectType(O1) just for the purpose of testing a query (to make sure that the finding is considered)
		String[] queryParam = {"O1"};
		
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "ObjectType", queryParam)), 
				knowledgeBase, mebn);
		
		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(net);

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
		
		// this query should just result in 1 node with 100% probability
		// or such node with a context node parent (if reference uncertainty is enabled)
		assertTrue(net.getNodeCount() == 1 || net.getNodeCount() == 2);
		assertNotNull(net.getNode("ObjectType__O1"));
		int indexTrackedState = 0;
		for (indexTrackedState = 0; indexTrackedState < net.getNode("ObjectType__O1").getStatesSize(); indexTrackedState++) {
			if (net.getNode("ObjectType__O1").getStateAt(indexTrackedState).equalsIgnoreCase("Tracked")) {
				break;
			}
		}
		assertTrue(indexTrackedState < net.getNode("ObjectType__O1").getStatesSize());
		assertEquals(1f, ((TreeVariable)net.getNode("ObjectType__O1")).getMarginalAt(indexTrackedState), 0.00005f);
		
		
	}
	
	/**
	 * Most basic test
	 * @throws Exception
	 */
	@Test
	public void test() throws Exception {
		
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		
		// load owl (content in ubf is not needed when not using GUI)
		MebnIO mebnIO = OWLAPICompatiblePROWL2IO.newInstance();
		File owlFile = new File(getClass().getResource("/VehicleIdentification/VehicleIdentification.owl").toURI());
		
		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(mebnIO);
		assertNotNull(owlFile);
		assertTrue(owlFile.exists());
		
		// load TBox (MTheory without findings nor entity instances)
		MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);
		
		// abox is already present in the file containing MTheory
		File aboxFile = owlFile;
		
		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);
		
		// associate kb with the abox file
		knowledgeBase.loadModule(aboxFile, true);
		
		// make sure mebn instance is associated with same OWL reasoner instance
		assertTrue(mebn.getStorageImplementor() instanceof IOWLAPIStorageImplementorDecorator);
		assertTrue(knowledgeBase instanceof PROWL2KnowledgeBase);
		assertEquals(((IOWLAPIStorageImplementorDecorator)mebn.getStorageImplementor()).getOWLReasoner(), ((PROWL2KnowledgeBase)knowledgeBase).getDefaultOWLReasoner());
		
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
