package unbbayes.prs.mebn.kb.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collection;
import java.util.Collections;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.TextModeRunner;
import unbbayes.TextModeRunner.QueryNodeNameAndArguments;
import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKBBuilder;
import unbbayes.util.Debug;


/**
 * This will test a scenario when
 * MTheory is loaded from PR-OWL 2 ontology
 * and instance base (KnowledgeBase)
 * is saved to and loaded from PowerLoom 
 * KIF (Knowledge Interchange Format) file.
 * 
 * This is a special case, because
 * usually PR-OWL 2 ontologies are
 * designed to be used in combination
 * with Description Logic reasoners
 * instead of KIF/Powerloom
 * 
 * @author cardialfly
 * 
 * @see PowerLoomKB
 * @see Protege41CompatiblePROWL2IO
 * @see unbbayes.prs.mebn.kb.powerloom.PowerLoomKBTest
 * @see unbbayes.TestPROWL2TextModeRunner
 * @see unbbayes.io.mebn.UbfIO2Test
 */
public class PowerLoomKBWithPROWL2Test {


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
	 * Main test. It will load an MTheory from a PR-OWL 2 ontology,
	 * save entity instances and findings to PowerLoom file,
	 * and then load the PowerLoom file again
	 * and performs some sanity checks.
	 * <br/>
	 * <br/>
	 * The loaded ontology can be found in the src/test/resources directory of
	 * <a href="https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.gui.mebn.ontology.protege">
	 * unbbayes.gui.mebn.ontology.protege
	 * </a>
	 * plug-in project, or directly in the following link: 
	 * <br/>
	 * <br/>
	 * <a href="https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.gui.mebn.ontology.protege/src/test/resources/VehicleIdentificationTBox/VehicleIdentificationTBox.owl">
	 * https://sourceforge.net/p/unbbayes/code/HEAD/tree/trunk/unbbayes.gui.mebn.ontology.protege/src/test/resources/VehicleIdentificationTBox/VehicleIdentificationTBox.owl
	 * </a>
	 * @throws Exception 
	 */
	@Test
	public final void test() throws Exception {
		
		// Use protege classes to load mebn from PR-OWL 2
		MebnIO io = OWLAPICompatiblePROWL2IO.newInstance();
		
		// load prowl 2 ontology from file
		File ontologyFile = 
				new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());
		MultiEntityBayesianNetwork mebn = io.loadMebn(ontologyFile);
		assertNotNull(mebn);
		
		
		// Entity instances and findings are handled in mebn object,
		// so we can start creating/adding them before.
		// Reasoning and save/load of such instances/findings
		// are performed by a MEBN instance database (KnowledgeBase),
		// which will be created and executed later in this method.
		
		// extrac the container of object entities (aka classes) and their instances
		ObjectEntityContainer container = mebn.getObjectEntityContainer();
		
		// Search an object entity by name and add instance to it
		String entityName = "Object";
		String instanceName = "myObject";
		ObjectEntity entity = container.getObjectEntityByName(entityName);
		assertNotNull(entity);
		assertEquals(entityName, entity.getName());
		// make sure instance name was not used previously
		assertNull(container.getEntityInstanceByName(instanceName));
		// Add entity instance to container
		container.addEntityInstance(entity.addInstance(instanceName));
		// make sure container recognizes instance name after inclusion
		assertNotNull(container.getEntityInstanceByName(instanceName));
		// keep track of names, just to make sure names of instances are unique
		mebn.getNamesUsed().add(entityName);
		
		// Repeat for another object entity: Region
		entityName = "Region";
		instanceName = "myRegion";
		entity = container.getObjectEntityByName(entityName);
		assertNotNull(entity);
		assertEquals(entityName, entity.getName());
		// make sure instance name was not used previously
		assertNull(container.getEntityInstanceByName(instanceName));
		// Add entity instance to container
		container.addEntityInstance(entity.addInstance(instanceName));
		// make sure container recognizes instance name after inclusion
		assertNotNull(container.getEntityInstanceByName(instanceName));
		// keep track of names, just to make sure names of instances are unique
		mebn.getNamesUsed().add(entityName);
		
		// Repeat for another object entity: Report
		entityName = "Report";
		instanceName = "myReport";
		entity = container.getObjectEntityByName(entityName);
		assertNotNull(entity);
		assertEquals(entityName, entity.getName());
		// make sure instance name was not used previously
		assertNull(container.getEntityInstanceByName(instanceName));
		// Add entity instance to container
		container.addEntityInstance(entity.addInstance(instanceName));
		// make sure container recognizes instance name after inclusion
		assertNotNull(container.getEntityInstanceByName(instanceName));
		// keep track of names, just to make sure names of instances are unique
		mebn.getNamesUsed().add(entityName);
		
		// Repeat for another object entity: TimeStep
		entityName = "TimeStep";
		instanceName = "T0";
		entity = container.getObjectEntityByName(entityName);
		assertNotNull(entity);
		assertEquals(entityName, entity.getName());
		// make sure instance name was not used previously
		assertNull(container.getEntityInstanceByName(instanceName));
		// Add entity instance to container
		container.addEntityInstance(entity.addInstance(instanceName));
		// make sure container recognizes instance name after inclusion
		assertNotNull(container.getEntityInstanceByName(instanceName));
		// keep track of names, just to make sure names of instances are unique
		mebn.getNamesUsed().add(entityName);
		
		// start adding findings (i.e., known fact about resident node)
		
		// obtain the resident node, so that we can add the finding: GisReport(myReport) = Road
		ResidentNode resident = mebn.getDomainResidentNode("GISReport");
		assertNotNull(resident);
		// obtain instance to fill the argument of the node
		entity = container.getObjectEntityByName("Report");	// type of the argument
		assertNotNull(entity);
		ObjectEntityInstance argValue = entity.getInstanceByName("myReport");	// value of the argument
		assertNotNull(argValue);
		// finally, create and add the finding
		resident.addRandomVariableFinding(new RandomVariableFinding (
				resident, 	// the node to add finding
				Collections.singletonList(argValue).toArray(new ObjectEntityInstance[1]), // array of arguments of finding (this node has only 1 argument)
				resident.getPossibleValueByName("Road").getState(), // value/state of the node to set
				mebn));	// MEBN instance containing the node);
		
		// Repeat the process for the finding: ReportedObject(myReport) = myObject
		resident = mebn.getDomainResidentNode("ReportedObject");
		assertNotNull(resident);
		// obtain instance to fill the argument of the node
		entity = container.getObjectEntityByName("Report");	// type of the argument
		assertNotNull(entity);
		argValue = entity.getInstanceByName("myReport");	// value of the argument
		assertNotNull(argValue);
		// finally, create and add the finding
		resident.addRandomVariableFinding(new RandomVariableFinding (
				resident, 	// the node to add finding
				Collections.singletonList(argValue).toArray(new ObjectEntityInstance[1]), // array of arguments of finding (this node has only 1 argument)
				resident.getPossibleValueByName("myObject").getState(), // value/state of the node to set
				mebn));	// MEBN instance containing the node);
		
		// Repeat the process for the finding: ReportedRegion(myReport) = myRegion
		resident = mebn.getDomainResidentNode("ReportedRegion");
		assertNotNull(resident);
		// obtain instance to fill the argument of the node
		entity = container.getObjectEntityByName("Report");	// type of the argument
		assertNotNull(entity);
		argValue = entity.getInstanceByName("myReport");	// value of the argument
		assertNotNull(argValue);
		// finally, create and add the finding
		resident.addRandomVariableFinding(new RandomVariableFinding (
				resident, 	// the node to add finding
				Collections.singletonList(argValue).toArray(new ObjectEntityInstance[1]), // array of arguments of finding (this node has only 1 argument)
				resident.getPossibleValueByName("myRegion").getState(), // value/state of the node to set
				mebn));	// MEBN instance containing the node);
		
		// Repeat the process for the finding: Location(myObject) = myRegion
		resident = mebn.getDomainResidentNode("Location");
		assertNotNull(resident);
		// obtain instance to fill the argument of the node
		entity = container.getObjectEntityByName("Object");	// type of the argument
		assertNotNull(entity);
		argValue = entity.getInstanceByName("myObject");	// value of the argument
		assertNotNull(argValue);
		// finally, create and add the finding
		resident.addRandomVariableFinding(new RandomVariableFinding (
				resident, 	// the node to add finding
				Collections.singletonList(argValue).toArray(new ObjectEntityInstance[1]), // array of arguments of finding (this node has only 1 argument)
				resident.getPossibleValueByName("myRegion").getState(), // value/state of the node to set
				mebn));	// MEBN instance containing the node);

		// Repeat the process for the finding: ImageTypeReport(myReport) = Wheeled
		resident = mebn.getDomainResidentNode("ImageTypeReport");
		assertNotNull(resident);
		// obtain instance to fill the argument of the node
		entity = container.getObjectEntityByName("Report");	// type of the argument
		assertNotNull(entity);
		argValue = entity.getInstanceByName("myReport");	// value of the argument
		assertNotNull(argValue);
		// finally, create and add the finding
		resident.addRandomVariableFinding(new RandomVariableFinding (
				resident, 	// the node to add finding
				Collections.singletonList(argValue).toArray(new ObjectEntityInstance[1]), // array of arguments of finding (this node has only 1 argument)
				resident.getPossibleValueByName("Wheeled").getState(), // value/state of the node to set
				mebn));	// MEBN instance containing the node);
		
		
		
		
		// The instance database (KnowledgeBase) is responsible for deterministic (FOL) reasoning
		// and also for saving/loading findings and entity instances in some format.
		// Instantiate instance database (KnowledgeBase) which uses PowerLoom and KIF language
		PowerLoomKBBuilder builder = new PowerLoomKBBuilder();
		KnowledgeBase db = builder.buildKB(mebn, null);
		
		// reuse methods in TextModeRunner to initialize database
		TextModeRunner runner = new TextModeRunner();
		// fill db with data in mebn
		db = runner.createKnowledgeBase(db, mebn);
		
		
		// save data to temporary file
		File tempFile = File.createTempFile("TestPROWL2KB", ".plm");
		tempFile.deleteOnExit();	// just to make sure
		runner.saveKnowledgeBase(tempFile, db, mebn);
		assertTrue(tempFile.isFile());
		assertTrue(tempFile.exists());
		assertTrue(tempFile.length() > 0);
		
		// now, in order to check if the PLM was correctly saved, let's re-load it in a clean MEBN
		
		// re-load the MEBN, to make sure it is strictly clean (e.g., no cache)
		mebn = io.loadMebn(ontologyFile);
		
		// make sure entity instances are clean
		container = mebn.getObjectEntityContainer();
		assertNull(container.getEntityInstanceByName("myObject"));
		assertNull(container.getEntityInstanceByName("myReport"));
		assertNull(container.getEntityInstanceByName("myRegion"));
		assertNull(container.getEntityInstanceByName("T0"));
		
		// make sure findings are clean
		assertTrue(mebn.getDomainResidentNode("GisReport").getRandomVariableFindingList().isEmpty());
		assertTrue(mebn.getDomainResidentNode("ReportedObject").getRandomVariableFindingList().isEmpty());
		assertTrue(mebn.getDomainResidentNode("ReportedRegion").getRandomVariableFindingList().isEmpty());
		assertTrue(mebn.getDomainResidentNode("Location").getRandomVariableFindingList().isEmpty());
		assertTrue(mebn.getDomainResidentNode("ImageTypeReport").getRandomVariableFindingList().isEmpty());
		
		// Re-instantiate and initialize database, to make sure it is strictly clean too
		db = runner.createKnowledgeBase(builder.buildKB(mebn, null), mebn);
		
		// load content of database from the temp file we saved before
		db.loadModule(tempFile, true);
		
		// fill mebn with data in db (this is the inverse of runner.createKnowledgeBase)
		runner.fillFindings(mebn, db);
		
		// make sure entity instances were loaded
		container = mebn.getObjectEntityContainer();
		assertNotNull(container.getEntityInstanceByName("myObject"));
		assertNotNull(container.getEntityInstanceByName("myReport"));
		assertNotNull(container.getEntityInstanceByName("myRegion"));
		assertNotNull(container.getEntityInstanceByName("T0"));
		
		// make sure findings were loaded
		assertTrue(mebn.getDomainResidentNode("GisReport").getRandomVariableFindingList().size() >= 1);
		assertTrue(mebn.getDomainResidentNode("ReportedObject").getRandomVariableFindingList().size() >= 1);
		assertTrue(mebn.getDomainResidentNode("ReportedRegion").getRandomVariableFindingList().size() >= 1);
		assertTrue(mebn.getDomainResidentNode("Location").getRandomVariableFindingList().size() >= 1);
		assertTrue(mebn.getDomainResidentNode("ImageTypeReport").getRandomVariableFindingList().size() >= 1);
		
		
		// query ObjectType(myObject) to check that it generates expected SSBN
		Collection<QueryNodeNameAndArguments> query =
				Collections.singletonList(runner.new QueryNodeNameAndArguments("ObjectType", "myObject"));
		ProbabilisticNetwork bn = runner.callLaskeyAlgorithm(mebn, db, query);
		assertNotNull(bn);
		
		// once we get the ProbabilisticNetwork, we can use it just like any classic Bayes net
		// perform some sanity checks;
		assertEquals(5, bn.getNodeCount());
		boolean hasObjectType = false;
		for (Node node : bn.getNodes()) {
			
			assertNotNull(node);
			
			// check name is present
			assertNotNull(node.getName());
			assertFalse(node.getName().trim().isEmpty());
			
			// check that queried node is present
			if (node.getName().equalsIgnoreCase("ObjectType__myObject")) {
				hasObjectType = true;
			}
			
			// check for states
			assertTrue(node.getName() , node.getStatesSize() > 0); // assert it has at least 1 state
			float sumProb = 0f;
			for (int state = 0; state < node.getStatesSize(); state++) {
				// make sure name of states are OK
				assertNotNull(node.getName() + ", state " + state , node.getStateAt(state));
				assertFalse(node.getName() + ", state " + state, node.getStateAt(state).trim().isEmpty());
				
				// check basic probability assertion
				if (node instanceof ProbabilisticNode) {
					ProbabilisticNode probNode = (ProbabilisticNode) node;
					// probability must be above 0, with some error margin
					assertTrue(node.getName() + ", state " + node.getStateAt(state),
							probNode.getMarginalAt(state) >= -0.00005);
					// probability must be below 1, with some error margin
					assertTrue(node.getName() + ", state " + node.getStateAt(state),
							probNode.getMarginalAt(state) <= 1.00005);

					sumProb += probNode.getMarginalAt(state);	// update sum of probabilities
				} else {
					sumProb = 1f;	// ignore test of sum of probability
				}
			}
			
			// make sure sum of probabilities was 1 (with error margin)
			assertEquals(node.getName() , 1f,  sumProb, 0.00005f);
			
		}
		
		// make sure queried node was found
		assertTrue(hasObjectType);
		
	}
	


//	/**
//	 * New versions of eclipse seem to cause conflicts between multi-thread instances
//	 * when executing JUnit.
//	 * Please, run this main method in case you find such problems.
//	 */
//	public static void main(String[] args) {
//		JUnitCore junit = new JUnitCore();
//		junit.addListener(new TextListener(System.out));
//		junit.run(PowerLoomKBWithPROWL2Test.class);
//	}

}
