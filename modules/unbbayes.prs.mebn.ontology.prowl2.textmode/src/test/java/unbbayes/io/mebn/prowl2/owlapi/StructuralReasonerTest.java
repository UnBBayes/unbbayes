package unbbayes.io.mebn.prowl2.owlapi;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.FileWriter;
import java.net.URI;
import java.util.Collections;
import java.util.List;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.model.OWLClassExpression;
import org.semanticweb.owlapi.reasoner.structural.StructuralReasonerFactory;

import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegator;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.wrapper.PatternMatchReasonerDelegatorFactory;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.TypeContainer;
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
	 * Performs a simple test which attempts to load an MTheory
	 * from ontology by using only explicit statements (structural reasoner)
	 * @throws Exception 
	 */
	@Test
	public void test() throws Exception {
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
//		io.setReasonerFactory(new StructuralDecompositionReasonerFactory());
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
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
		
		
		/* Make sure KB has loaded all following instances:
		    Region = {Rgn1, Rgn2}
		    TimeStep = {T0, T1, T2}
		    Object = {Obj1, Obj2}
		    Report = {Rpt1, Rpt2, Rpt3, Rpt4}
		 */
		ObjectEntity objectEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Region");
		assertNotNull(objectEntity);
		assertNotNull(objectEntity.getInstanceByName("Rgn1"));
		assertNotNull(objectEntity.getInstanceByName("Rgn2"));
		objectEntity = mebn.getObjectEntityContainer().getObjectEntityByName("TimeStep");
		assertNotNull(objectEntity);
		assertNotNull(objectEntity.getInstanceByName("T0"));
		assertNotNull(objectEntity.getInstanceByName("T1"));
		assertNotNull(objectEntity.getInstanceByName("T2"));
		objectEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Object");
		assertNotNull(objectEntity);
		assertNotNull(objectEntity.getInstanceByName("Obj1"));
		assertNotNull(objectEntity.getInstanceByName("Obj2"));
		objectEntity = mebn.getObjectEntityContainer().getObjectEntityByName("Report");
		assertNotNull(objectEntity);
		assertNotNull(objectEntity.getInstanceByName("Rpt1"));
		assertNotNull(objectEntity.getInstanceByName("Rpt2"));
		assertNotNull(objectEntity.getInstanceByName("Rpt3"));
		assertNotNull(objectEntity.getInstanceByName("Rpt4"));
		
		// Make sure KB has loaded evidence
		// ImageTypeReport(Rpt1) = Tracked
		ResidentNode residentWithFinding = mebn.getDomainResidentNode("ImageTypeReport");
		assertNotNull(residentWithFinding);
		List<RandomVariableFinding> findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertFalse(findings.isEmpty());
		assertEquals(residentWithFinding.getName(),findings.get(0).getNode().getName());
		assertEquals("Tracked",findings.get(0).getState().getName());
		assertEquals(1,findings.get(0).getArguments().length);
		assertEquals("Rpt1",findings.get(0).getArguments()[0].getName());
		// Location(Obj1) = Rgn1
		// Location(Obj2) = Rgn2
		residentWithFinding = mebn.getDomainResidentNode("Location");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(2, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals("Region", finding.getState().getType().getName().split("_label", 2)[0]);
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("Object",finding.getArguments()[0].getInstanceOf().getName());
		}
		// PreviousTime(T0) = T0
		// PreviousTime(T1) = T0
		// PreviousTime(T2) = T1
		residentWithFinding = mebn.getDomainResidentNode("PreviousTime");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(3, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals("TimeStep", finding.getState().getType().getName().split("_label", 2)[0]);
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("TimeStep",finding.getArguments()[0].getInstanceOf().getName());
		}
		// ReportedObject(Rpt1) = Obj1
		// ReportedObject(Rpt2) = Obj2
		residentWithFinding = mebn.getDomainResidentNode("ReportedObject");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(2, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals("Object", finding.getState().getType().getName().split("_label", 2)[0]);
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("Report",finding.getArguments()[0].getInstanceOf().getName());
		}
		// ReportedRegion(Rpt1) = Rgn1
		// ReportedRegion(Rpt2) = Rgn2
		residentWithFinding = mebn.getDomainResidentNode("ReportedRegion");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(2, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals("Region", finding.getState().getType().getName().split("_label", 2)[0]);
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("Report",finding.getArguments()[0].getInstanceOf().getName());
		}
		// TerrainType(Rgn1) = VeryRough
		// TerrainType(Rgn2) = Road
		residentWithFinding = mebn.getDomainResidentNode("TerrainType");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(2, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals(TypeContainer.typeCategoryLabel.getName(), finding.getState().getType().getName());
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("Region",finding.getArguments()[0].getInstanceOf().getName());
		}
		// isFirstTimeStep(T0) = true
		// isFirstTimeStep(T1) = false
		// isFirstTimeStep(T2) = false
		residentWithFinding = mebn.getDomainResidentNode("isFirstTimeStep");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(3, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals(TypeContainer.typeBoolean.getName(), finding.getState().getType().getName());
			assertNotNull(finding.getArguments());
			assertEquals(1,finding.getArguments().length);
			assertEquals("TimeStep",finding.getArguments()[0].getInstanceOf().getName());
		}
		// MTI(Rpt1,T0) = Slow
		// MTI(Rpt1,T1) = Slow
		// MTI(Rpt3,T0) = Medium
		// MTI(Rpt2,T1) = Fast
		// MTI(Rpt2,T0) = Medium
		residentWithFinding = mebn.getDomainResidentNode("MTI");
		assertNotNull(residentWithFinding);
		findings = residentWithFinding.getRandomVariableFindingList();
		assertNotNull(findings);
		assertEquals(5, findings.size());
		for (RandomVariableFinding finding : findings) {
			assertNotNull(finding.getState());
			assertEquals(TypeContainer.typeCategoryLabel.getName(), finding.getState().getType().getName());
			assertNotNull(finding.getArguments());
			assertEquals(2,finding.getArguments().length);
			assertEquals("Report",finding.getArguments()[0].getInstanceOf().getName());
			assertEquals("TimeStep",finding.getArguments()[1].getInstanceOf().getName());
		}
		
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
	
	/**
	 * A test to check if URI mappers loaded from catalog-v001.xml
	 * are working.
	 * @throws Exception
	 */
	@Test
	public void testCatalogXML() throws Exception {
		
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
		// load an owl file which imports a file not in same folder
		// catalog-v001.xml should specify where is the import.
		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/VehicleIdentificationTBox/bkp/VehicleIdentificationABoxBlank.owl").toURI());
		
		
		// create a catalog file from scratch
		String catalogContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><catalog xmlns=\"urn:oasis:names:tc:entity:xmlns:xml:catalog\" prefer=\"public\">\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentificationTBox.owl\" uri=\"../VehicleIdentificationTBox.owl\"/>\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/pr-owl2.owl\" uri=\"../../pr-owl2.owl\"/>\r\n" + 
				"</catalog>\r\n";
		File catalogFile = new File(mebnFile.getParentFile(), "catalog-v001.xml");
		assertTrue(catalogFile.delete());
		FileWriter writer = new FileWriter(catalogFile);
		writer.write(catalogContent);
		writer.close();
		assertTrue(catalogFile.exists());
		
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);
		
		// check that at least one resident node was loaded,
		// and all resident nodes have possible states
		assertTrue(mebn.getDomainResidentNodes().size() > 0);
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
		
	}
	
	/**
	 * A test to check if URI mappers loaded from catalog-v001.xml
	 * are working. This one checks absolute path
	 * @throws Exception
	 */
	@Test
	public void testCatalogXMLAbsolutePath() throws Exception {
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
		// load an owl file which imports a file not in same folder
		// catalog-v001.xml should specify where is the import.
		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/VehicleIdentificationTBox/bkp/VehicleIdentificationABoxBlank.owl").toURI());
		
		
		// create a catalog file from scratch
		String catalogContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><catalog xmlns=\"urn:oasis:names:tc:entity:xmlns:xml:catalog\" prefer=\"public\">\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentificationTBox.owl\" uri=\"" +
				new File(mebnFile.getParentFile().getParentFile(), "VehicleIdentificationTBox.owl").getAbsolutePath() +
				"\"/>\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/pr-owl2.owl\" uri=\"../../pr-owl2.owl\"/>\r\n" + 
				"</catalog>\r\n";
		File catalogFile = new File(mebnFile.getParentFile(), "catalog-v001.xml");
		assertTrue(catalogFile.delete());
		FileWriter writer = new FileWriter(catalogFile);
		writer.write(catalogContent);
		writer.close();
		assertTrue(catalogFile.exists());
		
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);
		
		// check that at least one resident node was loaded,
		// and all resident nodes have possible states
		assertTrue(mebn.getDomainResidentNodes().size() > 0);
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
		
	}
	
	/**
	 * A test to check if URI mappers loaded from catalog-v001.xml
	 * are working. This one checks file:// uri
	 * @throws Exception
	 */
	@Test
	public void testCatalogXMLFileURI() throws Exception {
		
		
		// use PR-OWL 2 I/O with OWL api
		OWLAPICompatiblePROWL2IO io = (OWLAPICompatiblePROWL2IO) OWLAPICompatiblePROWL2IO.newInstance();
		assertNotNull(io);
		
		// change io to use structural reasoner
		// reasoner that performs delegation based on string pattern occurrence
		io.setReasonerFactory(new PatternMatchReasonerDelegatorFactory("",
				new org.semanticweb.HermiT.ReasonerFactory(),	// delegate to HermiT if pattern is found
				new StructuralDecompositionReasonerFactory()));	// use structural reasoning by default
		
		// load an owl file which imports a file not in same folder
		// catalog-v001.xml should specify where is the import.
		// make sure load can be performed with no exception
		File mebnFile = new File(getClass().getResource("/VehicleIdentificationTBox/bkp/VehicleIdentificationABoxBlank.owl").toURI());
		
		
		// create a catalog file from scratch
		String catalogContent = "<?xml version=\"1.0\" encoding=\"UTF-8\"?><catalog xmlns=\"urn:oasis:names:tc:entity:xmlns:xml:catalog\" prefer=\"public\">\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentificationTBox.owl\" uri=\"" +
				URI.create("file://" + new File(mebnFile.getParentFile().getParentFile(), "VehicleIdentificationTBox.owl").getAbsolutePath().replace('\\', '/')).toString() +
				"\"/>\r\n" + 
				"<uri id=\"User Entered Import Resolution\" name=\"http://www.pr-owl.org/pr-owl2.owl\" uri=\"../../pr-owl2.owl\"/>\r\n" + 
				"</catalog>\r\n";
		File catalogFile = new File(mebnFile.getParentFile(), "catalog-v001.xml");
		assertTrue(catalogFile.delete());
		FileWriter writer = new FileWriter(catalogFile);
		writer.write(catalogContent);
		writer.close();
		assertTrue(catalogFile.exists());
		
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
		assertNotNull(mebn);
		
		// check that at least one resident node was loaded,
		// and all resident nodes have possible states
		assertTrue(mebn.getDomainResidentNodes().size() > 0);
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
		
	}

}
