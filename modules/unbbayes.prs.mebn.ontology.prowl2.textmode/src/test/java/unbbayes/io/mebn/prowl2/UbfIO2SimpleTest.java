package unbbayes.io.mebn.prowl2;

import java.io.File;
import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.junit.AfterClass;
import org.junit.BeforeClass;
import org.semanticweb.owlapi.model.IRI;
import org.semanticweb.owlapi.model.OWLNamedIndividual;
import org.semanticweb.owlapi.model.OWLOntology;
import org.semanticweb.owlapi.model.OWLOntologyManager;
import org.semanticweb.owlapi.reasoner.NodeSet;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import junit.framework.Test;
import junit.framework.TestCase;
import junit.framework.TestSuite;
import junit.textui.TestRunner;
import unbbayes.io.exception.LoadException;
import unbbayes.io.mebn.MebnIO;
import unbbayes.io.mebn.PROWLModelUser;
import unbbayes.io.mebn.prowl2.owlapi.IPROWL2ModelUser;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPIStorageImplementorDecorator;
import unbbayes.prs.Graph;
import unbbayes.prs.Node;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IMultiEntityNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityContainer;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.exception.EntityInstanceAlreadyExistsException;
import unbbayes.prs.mebn.entity.exception.TypeException;
import unbbayes.prs.mebn.exception.ArgumentNodeAlreadySetException;
import unbbayes.prs.mebn.exception.OVariableAlreadyExistsInArgumentList;
import unbbayes.util.Debug;

public class UbfIO2SimpleTest extends TestCase {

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

	public UbfIO2SimpleTest(String name) {
		super(name);
	}


	/**
	 * This will check if creating {@link ObjectEntity} and {@link ObjectEntityInstance}
	 * from a newly created {@link MultiEntityBayesianNetwork}, saving it as PR-OWL 2, and then loading
	 * it again won't sweep  {@link ObjectEntity} and {@link ObjectEntityInstance}.
	 * @throws TypeException 
	 * @throws EntityInstanceAlreadyExistsException 
	 * @throws IOException 
	 */
	public final void testSaveEntitiesFromScratch() throws TypeException, EntityInstanceAlreadyExistsException, IOException {
		MultiEntityBayesianNetwork mebn = new MultiEntityBayesianNetwork("MEBN_From_Scratch");
		
		// create object entities
		ObjectEntityContainer entityContainer = mebn.getObjectEntityContainer();
		
		ObjectEntity myEntity = entityContainer.createObjectEntity("MyEntity");
		ObjectEntity siblingEntity = entityContainer.createObjectEntity("SiblingEntity");
		ObjectEntity childEntity = entityContainer.createObjectEntity("ChildEntity", myEntity);
		
		// create one instance for each entity
		ObjectEntityInstance myInstance = myEntity.addInstance("myInstance");
		mebn.getObjectEntityContainer().addEntityInstance(myInstance);
		ObjectEntityInstance siblingInstance = siblingEntity.addInstance("siblingInstance");
		mebn.getObjectEntityContainer().addEntityInstance(siblingInstance);
		ObjectEntityInstance childInstance = childEntity.addInstance("childInstance");
		mebn.getObjectEntityContainer().addEntityInstance(childInstance);
		
		int numEntities = mebn.getObjectEntityContainer().getListEntity().size();
		int numInstances = mebn.getObjectEntityContainer().getListEntityInstances().size();
		
		// save the project as ubf + PR-OWL 2 file
		
		MebnIO io = UbfIO2Simple.getInstance();
		
		File tempFolder = Files.createTempDirectory(mebn.getName()).toFile();
		tempFolder.deleteOnExit();
		File tempFile = File.createTempFile(mebn.getName(), ".ubf", tempFolder);
		tempFile.deleteOnExit();
		
		io.save(tempFile, mebn);
		
		// load the project again
		mebn = (MultiEntityBayesianNetwork) io.load(tempFile);
		assertNotNull(mebn);
		assertNotNull(mebn.getObjectEntityContainer());
		
		// check if entities are still there
		assertEquals(numEntities, mebn.getObjectEntityContainer().getListEntity().size());
		assertTrue(mebn.getObjectEntityContainer().getObjectEntityByName(myEntity.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(myEntity.getName()).getName(), myEntity.getName());
		assertTrue(mebn.getObjectEntityContainer().getObjectEntityByName(siblingEntity.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(siblingEntity.getName()).getName(), siblingEntity.getName());
		assertTrue(mebn.getObjectEntityContainer().getObjectEntityByName(childEntity.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(childEntity.getName()).getName(), childEntity.getName());
		
		// check if instances are still there
		assertEquals(numInstances, mebn.getObjectEntityContainer().getListEntityInstances().size());
		assertTrue(mebn.getObjectEntityContainer().getEntityInstanceByName(myInstance.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getEntityInstanceByName(myInstance.getName()).getName(), myInstance.getName());
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(myInstance.getInstanceOf().getName()).getInstanceByName( myInstance.getName()).getName(), myInstance.getName());
		assertTrue(mebn.getObjectEntityContainer().getEntityInstanceByName(siblingInstance.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getEntityInstanceByName(siblingInstance.getName()).getName(), siblingInstance.getName());
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(siblingInstance.getInstanceOf().getName()).getInstanceByName( siblingInstance.getName()).getName(), siblingInstance.getName());
		assertTrue(mebn.getObjectEntityContainer().getEntityInstanceByName(childInstance.getName()) != null);
		assertEquals(mebn.getObjectEntityContainer().getEntityInstanceByName(childInstance.getName()).getName(), childInstance.getName());
		assertEquals(mebn.getObjectEntityContainer().getObjectEntityByName(childInstance.getInstanceOf().getName()).getInstanceByName( childInstance.getName()).getName(), childInstance.getName());
		
		
		// delete UBF
		assertTrue(tempFile.exists());
		assertTrue(tempFile.delete());
		
		// delete folder after making sure its content is clean
		File[] listFiles = tempFolder.listFiles();
		assertNotNull(listFiles);
		for (File content : listFiles) {
			assertTrue(content.getPath(), content.delete());
		}
		assertTrue(tempFolder.delete());
	}
	
	/**
	 * Test method for {@link UbfIO2Simple#load(java.io.File)}
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 */
	public final void testLoadFile() throws LoadException, IOException, URISyntaxException {

		MebnIO io = UbfIO2Simple.getInstance();
		assertNotNull(io);
		
		Graph graph = io.load(new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.ubf").toURI()));
		assertNotNull(graph);
		assertTrue(graph instanceof MultiEntityBayesianNetwork);
		
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) graph;
		
		assertNotNull(mebn.getObjectEntityContainer().getRootObjectEntity());
		assertEquals(mebn.getObjectEntityContainer().getRootObjectEntity().getName(), "Thing");
		if (mebn.getObjectEntityContainer().getObjectEntityByName(PROWLModelUser.OBJECT_ENTITY) != null) {
			// if there is an object entity which can be retrieved by searching for ObjectEntity, then such object needs to be the root object entity (owl:Thing)
			assertEquals("Thing", mebn.getObjectEntityContainer().getObjectEntityByName(PROWLModelUser.OBJECT_ENTITY).getName());
		} else {
			// or else, the system shall not return anything with the name ObjectEntity
			assertNull(mebn.getObjectEntityContainer().getObjectEntityByName(PROWLModelUser.OBJECT_ENTITY));
		}
		assertTrue(mebn.getObjectEntityContainer().getListEntity().size() > 2);
		
		assertFalse(mebn.getMFragList().isEmpty());
		assertTrue(mebn.getMFragCount() > 0);
		for (MFrag mfrag : mebn.getMFragList()) {
			assertFalse(mfrag.getName(), mfrag.getResidentNodeList().isEmpty());
			assertFalse(mfrag.getName(), mfrag.getOrdinaryVariableList().isEmpty());
		}
		
		// check that all resident nodes have possible states
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			List<Entity> possibleValues = resident.getPossibleValueList();
			assertNotNull("Node:" + resident.getName(), possibleValues);
			assertFalse("Node:" + resident.getName(), possibleValues.isEmpty());
		}
		
		// check that OVs in arguments are pointing to correct MFrag
		for (MFrag mfrag : mebn.getMFragList()) {
			boolean hasMultiEntityNode = false;
			for (Node node : mfrag.getNodeList()) {
				if (node instanceof IMultiEntityNode) {
					hasMultiEntityNode = true;
					for (Argument arg : ((IMultiEntityNode)node).getArgumentList()) {
						assertEquals(mfrag + "." + node + "." + arg.getOVariable(), mfrag.getOrdinaryVariableByName(arg.getOVariable().getName()), arg.getOVariable());
						assertEquals(mfrag + "." + node + "." + arg.getOVariable(), mfrag, arg.getOVariable().getMFrag());
					}
					// context nodes have different schema
					if (node instanceof ContextNode) {
						for (OrdinaryVariable ov : ((ContextNode) node).getFormulaTree().getVariableList()) {
							assertEquals(mfrag + "." + node + "." + ov, mfrag.getOrdinaryVariableByName(ov.getName()), ov);
							assertEquals(mfrag + "." + node + "." + ov, mfrag, ov.getMFrag());
						}
					}
				}
			}
			assertTrue(mfrag.toString(), hasMultiEntityNode);
		}
	}
	
	/**
	 * Test method for {@link UbfIO2Simple#load(java.io.File)}
	 * and {@link UbfIO2Simple#save(File, Graph)}
	 * @throws URISyntaxException 
	 * @throws IOException 
	 * @throws LoadException 
	 * @throws OVariableAlreadyExistsInArgumentList 
	 * @throws ArgumentNodeAlreadySetException 
	 */
	public final void testSaveLoadedFile() throws Exception {
		
		MebnIO io = UbfIO2Simple.getInstance();
		assertNotNull(io);
		
		Graph graph = io.load(new File(getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.ubf").toURI()));
		assertNotNull(graph);
		assertTrue(graph instanceof MultiEntityBayesianNetwork);
		
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) graph;
		
		// make sure comments are not duplicated when saving
		String expectedComment = "This is a comment";
		String description = mebn.getDescription();
		assertNotNull(description);
		assertFalse(description.trim().isEmpty());
		assertEquals(expectedComment, description);
		
		Map<String, String> commentMap = new HashMap<String, String>();
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			commentMap.put("MFRAG."+mfrag.getName(), mfrag.getDescription());
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				commentMap.put("RESIDENT."+node.getName(), node.getDescription());
			}
			for (InputNode node : mfrag.getInputNodeList()) {
				commentMap.put("INPUT."+node.getName(), node.getDescription());
			}
			for (ContextNode node : mfrag.getContextNodeList()) {
				commentMap.put("CONTEXT."+node.getName(), node.getDescription());
			}
			for (OrdinaryVariable node : mfrag.getOrdinaryVariableList()) {
				commentMap.put("ORDINARYVARIABLE." + node.getMFrag().getName() + "." + node.getName(), node.getDescription());
			}
		}
		
		// insert boolean node, to make sure boolean nodes are properly saved
		MFrag domainMFrag = mebn.getMFragByName("Reference_MFrag");
		ResidentNode resident = new ResidentNode("BoringBooleanNode", domainMFrag);
		domainMFrag.addResidentNode(resident);
		// make it boolean
		resident.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getFalseStateEntity());
		resident.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getTrueStateEntity());
		resident.addPossibleValueLink(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity());
		// add any argument
		OrdinaryVariable ov = domainMFrag.getOrdinaryVariableList().get(0);
		resident.addArgument(ov, true);
		
		File output = File.createTempFile(mebn.getName(), ".ubf");
		output.deleteOnExit();
		
		io.save(output, mebn);
		assertTrue(output.exists());
		
		// load the file we just saved
		io = UbfIO2Simple.getInstance();
		graph = io.load(output);
		assertNotNull(graph);
		assertTrue(graph instanceof MultiEntityBayesianNetwork);
		
		mebn = (MultiEntityBayesianNetwork) graph;
		
		// make sure comment is unchanged
		description = mebn.getDescription();
		assertNotNull(description);
		assertFalse(description.trim().isEmpty());
		assertEquals(expectedComment, description);
		for (MFrag mfrag : mebn.getDomainMFragList()) {
			assertEquals(commentMap.get("MFRAG." + mfrag.getName()), mfrag.getDescription());
			for (ResidentNode node : mfrag.getResidentNodeList()) {
				String expected = commentMap.get("RESIDENT." + node.getName());
				if (expected == null) {
					expected = "";
				}
				assertEquals(expected, node.getDescription());
			}
			for (InputNode node : mfrag.getInputNodeList()) {
				String expected = commentMap.get("INPUT." + node.getName());
				if (expected == null) {
					expected = "";
				}
				assertEquals(expected, node.getDescription());
			}
			for (ContextNode node : mfrag.getContextNodeList()) {
				String expected = commentMap.get("CONTEXT." + node.getName());
				if (expected == null) {
					expected = "";
				}
				assertEquals(expected, node.getDescription());
			}
			for (OrdinaryVariable node : mfrag.getOrdinaryVariableList()) {
				String expected = commentMap.get("ORDINARYVARIABLE." + node.getMFrag().getName() + "." + node.getName());
				if (expected == null) {
					expected = "";
				}
				assertEquals(expected, node.getDescription());
			}
		}
		
		// make sure the new boolean resident node is there
		resident = mebn.getDomainResidentNode("BoringBooleanNode");
		assertNotNull(resident);
		
		// make sure arguments were loaded
		List<Argument> arguments = resident.getArgumentList();
		assertNotNull(arguments);
		assertEquals(1, arguments.size());
		assertEquals(ov.getName(), arguments.get(0).getOVariable().getName());
		
		// make sure boolean states (false, true, absurd) were loaded
		assertEquals(3, resident.getPossibleValueLinkList().size());
		assertTrue(resident.getPossibleValueIndex("false") >= 0);
		assertTrue(resident.getPossibleValueIndex("true") >= 0);
		assertTrue(resident.getPossibleValueIndex("absurd") >= 0);
		
		
		// extract reasoner and manager, so that we can make assertions on stored OWL objects
		OWLAPIStorageImplementorDecorator decorator = (OWLAPIStorageImplementorDecorator) mebn.getStorageImplementor();
		assertNotNull(decorator);
		OWLReasoner reasoner = decorator.getOWLReasoner();
		assertNotNull(reasoner);
		OWLOntology ontology = decorator.getAdaptee();
		assertNotNull(ontology);
		OWLOntologyManager manager = ontology.getOWLOntologyManager();
		assertNotNull(manager);

		assertEquals("http://www.pr-owl.org/examples/pr-owl2/VehicleIdentification/VehicleIdentificationTBox.owl",
				ontology.getOntologyID().getOntologyIRI().get().getIRIString());

		// make sure the instances of prowl2:DeclarativeDistribution
		// have the same namespace of the main ontology
		NodeSet<OWLNamedIndividual> instances = reasoner.getInstances(
				manager.getOWLDataFactory()
						.getOWLClass(IRI.create(
								IPROWL2ModelUser.PROWL2_NAMESPACEURI + "#" + IPROWL2ModelUser.DECLARATIVEDISTRIBUTION)),
				false);
		for (OWLNamedIndividual individual : instances.entities().collect(Collectors.toList())) {
			assertEquals("Ind = " + individual.toString(),
					ontology.getOntologyID().getOntologyIRI().get().getIRIString() + "#", individual.getIRI().getNamespace());
		}
		
		
		// make sure the mexpressions representing inner expressions in context nodes
		// have the same namespace of the main ontology
		instances = reasoner.getInstances(
				manager.getOWLDataFactory()
						.getOWLClass(IRI.create(
								IPROWL2ModelUser.PROWL2_NAMESPACEURI + "#" + IPROWL2ModelUser.MEXPRESSION)),
				false);
		for (OWLNamedIndividual individual : instances.entities().collect(Collectors.toList())) {
			assertEquals("Ind = " + individual.toString(),
					ontology.getOntologyID().getOntologyIRI().get().getIRIString() + "#", individual.getIRI().getNamespace());
		}
		
		
		// make sure we can delete it 
		// (i.e., stream is properly closed)
		output.delete();
		assertFalse(output.exists());
	}
	

	/**
	 * This is a regression test for a bug that happened when loading an ontology containing context node
	 * with a node containing null/empty argument.
	 * @throws Exception 
	 */
	public final void testLoadContextNullArgument() throws Exception {
		
		// load owl (content in ubf is not needed when not using GUI)
		MebnIO mebnIO = UbfIO2Simple.getInstance();
		File owlFile = new File(getClass().getResource("/EmptyArgumentContext.ubf").toURI());
		
		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(mebnIO);
		assertNotNull(owlFile);
		assertTrue(owlFile.exists());
		
		// load TBox (MTheory without findings nor entity instances)
		MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);

		// should load with no problems
		assertNotNull(mebn);
		assertEquals(2, mebn.getDomainMFragList().size());
		assertEquals(1, mebn.getDomainResidentNodes().size());
		assertEquals("RX1", mebn.getDomainResidentNodes().get(0).getName());
		assertNotNull(mebn.getContextNode("CX1"));
		assertTrue(mebn.getContextNode("CX1").getLabel().contains("RX1"));
		
	}
	
	/**
	 * New versions of eclipse seem to cause conflicts between multi-thread instances of protege/owlapi
	 * when executing JUnit.
	 * Please, run this suite (see {@link #main(String[])}) in case you find such problems.
	 * @return
	 */
	public static Test suite() {
		TestSuite suite = new TestSuite(UbfIO2SimpleTest.class.getName());
		//$JUnit-BEGIN$
		suite.addTestSuite(UbfIO2SimpleTest.class);
		//$JUnit-END$
		return suite;
	}
	
	public static void main(String[] args) {
		TestRunner.run(suite());
//		System.exit(0);
	}

}
