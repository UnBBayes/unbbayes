package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Collections;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;
import org.semanticweb.owlapi.reasoner.OWLReasoner;

import unbbayes.gui.mebn.extension.OWLPropertyViewerPanel;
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
 */
public class PROWL2TextModeRunnerTest {

	private static boolean debugMode = true;

	/**
	 * Force {@link Debug#setDebug(boolean)} to true.
	 * 
	 * @throws Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * Restore {@link Debug#isDebugMode()} to backup obtained in
	 * {@link #setUpBeforeClass()}
	 * 
	 * @throws Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debugMode);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@Before
	public void setUp() throws Exception {
	}

	/**
	 * @throws java.lang.Exception
	 */
	@After
	public void tearDown() throws Exception {
	}

	/**
	 * Test method for
	 * {@link unbbayes.prs.mebn.kb.extension.ontology.protege.OWL2KnowledgeBase#saveFindings(unbbayes.prs.mebn.MultiEntityBayesianNetwork, java.io.File)}
	 * to save KB in a file other than the one containing the MTheory.
	 * 
	 * @throws Exception
	 */
	@Test
	public final void testSaveFindingsSeparateOWLFile() throws Exception {

		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// load owl (content in ubf is not needed when not using GUI)
		MebnIO mebnIO = OWLAPICompatiblePROWL2IO.newInstance();
		File owlFile = new File(
				getClass().getResource("/VehicleIdentificationTBox/VehicleIdentificationTBox.owl").toURI());

		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(mebnIO);
		assertNotNull(owlFile);
		assertTrue(owlFile.exists());

		// load TBox (MTheory without findings nor entity instances)
		MultiEntityBayesianNetwork mebn = mebnIO.loadMebn(owlFile);

		// copy blank ABox file (to be filled later with evidences and entity instances)
		// to same directory of ubf file
		Files.copy(getClass().getResourceAsStream("/VehicleIdentificationTBox/bkp/VehicleIdentificationABoxBlank.owl"), // blank
																														// source
																														// to
																														// copy
				new File(owlFile.getParentFile(), "VehicleIdentificationABox.owl").toPath(), // destination directory
																								// and new file name
				StandardCopyOption.REPLACE_EXISTING); // overwrite existing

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

		// this is a tweak to make sure the mebn instance is associated with new OWL
		// reasoner instance
		OWLReasoner reasoner = ((PROWL2KnowledgeBase) knowledgeBase).getDefaultOWLReasoner();
		OWLAPIStorageImplementorDecorator storageImpl = OWLAPIStorageImplementorDecorator
				.newInstance(reasoner.getRootOntology());
		storageImpl.setOWLReasoner(reasoner);
		mebn.setStorageImplementor(storageImpl);

		// (optional) copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// create new instance of entity "Object"
		ObjectEntity entity = mebn.getObjectEntityContainer().getObjectEntityByName("Object");
		String instanceName = "O1"; // I'm calling it O1 (this is o-one, not zero-one). Instance names must not
									// start with numbers.
		ObjectEntityInstance instance = entity.addInstance(instanceName);
		mebn.getObjectEntityContainer().addEntityInstance(instance);
		mebn.getNamesUsed().add(instanceName); // (optional) keep track of names that are already present in mebn

		// create a finding ObjectType(O1) == Tracked
		ResidentNode residentNode = mebn.getDomainResidentNode("ObjectType");
		CategoricalStateEntity categoricalState = mebn.getCategoricalStatesEntityContainer()
				.getCategoricalState("Tracked");
		ObjectEntityInstance[] arguments = { instance };
		RandomVariableFinding finding = new RandomVariableFinding(residentNode, arguments, categoricalState, mebn);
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
		// this should save O1 and ObjectType(O1) == Tracked in
		// VehicleIdentificationABox.owl
		textModeRunner.saveKnowledgeBase(aboxFile, knowledgeBase, mebn);

		// Query ObjectType(O1) just for the purpose of testing a query (to make sure
		// that the finding is considered)
		String[] queryParam = { "O1" };

		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "ObjectType", queryParam)), knowledgeBase,
				mebn);

		// JUnit assertions. Ignore them if not using JUnit
		assertNotNull(net);

		// basic sanity check about states and probabilities
		for (Node node : net.getNodes()) {
			assertNotNull(node);
			assertNotNull(node.getName()); // the node name
			assertFalse(node.getName().trim().isEmpty());
			assertTrue(node.toString(), node.getStatesSize() > 0);
			for (int state = 0; state < node.getStatesSize(); state++) {
				// the node state
				assertNotNull(node.getName() + ", state " + state, node.getStateAt(state));
				assertFalse(node.getName() + ", state " + state, node.getStateAt(state).trim().isEmpty());
				assertTrue(node.getName() + ", class = " + node.getClass(), node instanceof ProbabilisticNode);
				if (node instanceof ProbabilisticNode) {
					// extract probability of current state
					float prob = ((ProbabilisticNode) node).getMarginalAt(state);
					// assert probability is above 0 (with some error margin)
					assertTrue(node.getName() + ", state " + state, prob >= -0.00005);
					// assert probability is below 1 (with some error margin)
					assertTrue(node.getName() + ", state " + state, prob <= 1.00005);
				}
			}

		}

		// this query should just result in 1 node with 100% probability
		// or such node with a context node parent (if reference uncertainty is enabled)
		assertTrue(net.getNodeCount() == 1 || net.getNodeCount() == 2);
		assertNotNull(net.getNode("ObjectType__O1"));
		int indexTrackedState = 0;
		for (indexTrackedState = 0; indexTrackedState < net.getNode("ObjectType__O1")
				.getStatesSize(); indexTrackedState++) {
			if (net.getNode("ObjectType__O1").getStateAt(indexTrackedState).equalsIgnoreCase("Tracked")) {
				break;
			}
		}
		assertTrue(indexTrackedState < net.getNode("ObjectType__O1").getStatesSize());
		assertEquals(1f, ((TreeVariable) net.getNode("ObjectType__O1")).getMarginalAt(indexTrackedState), 0.00005f);

	}

	/**
	 * Most basic test
	 * 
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
		assertEquals(((IOWLAPIStorageImplementorDecorator) mebn.getStorageImplementor()).getOWLReasoner(),
				((PROWL2KnowledgeBase) knowledgeBase).getDefaultOWLReasoner());

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query ObjectType(Obj1) just for the purpose of testing a query (to make sure
		// that the finding is considered)
		String[] queryParam = { "Obj1" };
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "ObjectType", queryParam)), knowledgeBase,
				mebn);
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
			assertNotNull(node.getName()); // the node name
			assertFalse(node.getName().trim().isEmpty());
			assertTrue(node.toString(), node.getStatesSize() > 0);
			for (int state = 0; state < node.getStatesSize(); state++) {
				// the node state
				assertNotNull(node.getName() + ", state " + state, node.getStateAt(state));
				assertFalse(node.getName() + ", state " + state, node.getStateAt(state).trim().isEmpty());
				assertTrue(node.getName() + ", class = " + node.getClass(), node instanceof ProbabilisticNode);
				if (node instanceof ProbabilisticNode) {
					// extract probability of current state
					float prob = ((ProbabilisticNode) node).getMarginalAt(state);
					// assert probability is above 0 (with some error margin)
					assertTrue(node.getName() + ", state " + state, prob >= -0.00005);
					// assert probability is below 1 (with some error margin)
					assertTrue(node.getName() + ", state " + state, prob <= 1.00005);
				}
			}

		}

	}

	/**
	 * <p>
	 * This is a test that loads a model containing resident nodes containing the
	 * mapping "pr-owl:definesUncertaintyOf -> rdf:type" and checks that the PR-OWL
	 * reasoner can handle these mappings as queries to types of instances (or
	 * queries to instances with specific types).
	 * </p>
	 * <p>
	 * Load src/test/resources/rdfType/rdfType.owl and runs some reasoning on
	 * rdf:type property.
	 * </p>
	 */
	@Test
	public void testRDFType() throws Exception {

		File mebnFile = new File(getClass().getResource("/rdfType/rdfType.owl").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// force support for rdf:type
		mebn.addProperty(OWLPropertyViewerPanel.SHOW_RDF_TYPE_AS_PROPERTY, "true");

		// extract the main resident nodes

		// ParentMFrag:
		// ParentParent(ent:Thing):boolean ->Parent(type:Thing):boolean
		ResidentNode parentparent = mebn.getDomainResidentNode("ParentParent");
		assertNotNull(parentparent);
		ResidentNode parent = mebn.getDomainResidentNode("Parent");
		assertNotNull(parent);

		// FunctionReferenceMFrag:
		// typeOf(ent:Thing):Thing
		ResidentNode typeOf = mebn.getDomainResidentNode("typeOf");
		assertNotNull(typeOf);

		// PredicateReferenceMFrag:
		// hasType(ent:Thing, typeLabelPun:Thing):boolean
		ResidentNode hasType = mebn.getDomainResidentNode("hasType");
		assertNotNull(hasType);

		// MainPredicateMFrag:
		// Parent(type:Thing):boolean -> ChildPredicate(ent:Thing):boolean
		// Context: hasType(ent:Thing, type:Thing)
		ResidentNode childPredicate = mebn.getDomainResidentNode("ChildPredicate");
		assertNotNull(childPredicate);

		// MainFunctionMFrag:
		// Parent(type):boolean -> ChildFunction(ent):boolean
		// Context: type:Thing = typeOf(ent:Thing)
		ResidentNode childFunction = mebn.getDomainResidentNode("ChildFunction");
		assertNotNull(childFunction);

		// make sure some default entities and individuals are present
		ObjectEntity thing = mebn.getObjectEntityContainer().getObjectEntityByName("Thing");
		assertNotNull(thing);
		ObjectEntityInstance root = thing.getInstanceByName("root");
		assertNotNull(root);

		ObjectEntity myEntity = mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity");
		assertNotNull(myEntity);
		ObjectEntityInstance my = myEntity.getInstanceByName("my");
		assertNotNull(my);

		ObjectEntity childEntity = mebn.getObjectEntityContainer().getObjectEntityByName("ChildEntity");
		assertNotNull(childEntity);
		ObjectEntityInstance child = childEntity.getInstanceByName("child");
		assertNotNull(child);

		ObjectEntity anotherEntity = mebn.getObjectEntityContainer().getObjectEntityByName("AnotherEntity");
		assertNotNull(anotherEntity);
		ObjectEntityInstance another = anotherEntity.getInstanceByName("another");
		assertNotNull(another);

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
		knowledgeBase.loadModule(mebnFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query typeOf(root)
		ObjectEntityInstance queryInstance = root;
		ResidentNode queryNode = typeOf;
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections
						.singletonList(textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName())),
				knowledgeBase, mebn);
		// expected: typeOf(root) = Thing(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName());
		assertNotNull(node);
		int stateIndex = node.getStateIndex("Thing");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query typeOf(another)
		queryInstance = another;
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections
						.singletonList(textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName())),
				knowledgeBase, mebn);
		// expected: typeOf(another) = AnotherEntity(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName());
		assertNotNull(node);
		stateIndex = node.getStateIndex("AnotherEntity");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query typeOf(my)
		queryInstance = my;
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections
						.singletonList(textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName())),
				knowledgeBase, mebn);
		// expected: typeOf(my) = MyEntity(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName());
		assertNotNull(node);
		stateIndex = node.getStateIndex("MyEntity");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query typeOf(child)
		queryInstance = child;
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections
						.singletonList(textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName())),
				knowledgeBase, mebn);
		// expected: typeOf(child) = ChildEntity, MyEntity
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName());
		assertNotNull(node);
		assertTrue(node.getStateIndex("ChildEntity") >= 0);
		assertTrue(node.getStateIndex("MyEntity") >= 0);
		// The behavior for functions having 2 values is undefined,
		// but the probability of at least one of the asserted states must be non-zero.
		assertTrue(node.getMarginalAt(node.getStateIndex("ChildEntity")) > 0f
				|| node.getMarginalAt(node.getStateIndex("MyEntity")) > 0f);

		// Query hasType(root, Thing)
		queryNode = hasType;
		queryInstance = root;
		String queryLabel = "Thing";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(root, AnotherEntity)
		queryLabel = "AnotherEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(root, MyEntity)
		queryLabel = "MyEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(root, ChildEntity)
		queryLabel = "ChildEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(my, Thing)
		// queries to owl:Thing are limited.
//		queryNode = hasType;
//		queryInstance = my;
//		queryLabel = "Thing";
//		net = textModeRunner.executeQueryLaskeyAlgorithm(
//				Collections.singletonList(
//						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
//				knowledgeBase, mebn);
//		assertNotNull(net);
//		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
//		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
//		assertNotNull(node);
//		stateIndex = node.getStateIndex("true");
//		assertTrue(stateIndex >= 0);
//		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(my, AnotherEntity)
		queryNode = hasType;
		queryInstance = my;
		queryLabel = "AnotherEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(my, MyEntity)
		queryLabel = "MyEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(my, ChildEntity)
		queryLabel = "ChildEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(child, Thing)
		// queries to owl:Thing are limited.
//		queryNode = hasType;
//		queryInstance = child;
//		queryLabel = "Thing";
//		net = textModeRunner.executeQueryLaskeyAlgorithm(
//				Collections.singletonList(
//						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
//				knowledgeBase, mebn);
//		assertNotNull(net);
//		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
//		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
//		assertNotNull(node);
//		stateIndex = node.getStateIndex("true");
//		assertTrue(stateIndex >= 0);
//		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(child, AnotherEntity)
		queryNode = hasType;
		queryInstance = child;
		queryLabel = "AnotherEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(child, MyEntity)
		queryLabel = "MyEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(child, ChildEntity)
		queryLabel = "ChildEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(another, Thing)
		// queries to owl:Thing are limited.
//		queryNode = hasType;
//		queryInstance = another;
//		queryLabel = "Thing";
//		net = textModeRunner.executeQueryLaskeyAlgorithm(
//				Collections.singletonList(
//						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
//				knowledgeBase, mebn);
//		assertNotNull(net);
//		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
//		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
//		assertNotNull(node);
//		stateIndex = node.getStateIndex("true");
//		assertTrue(stateIndex >= 0);
//		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(another, AnotherEntity)
		queryNode = hasType;
		queryInstance = another;
		queryLabel = "AnotherEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(another, MyEntity)
		queryLabel = "MyEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query hasType(another, ChildEntity)
		queryLabel = "ChildEntity";
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(
						textModeRunner.buildQuery(mebn, queryNode.getName(), queryInstance.getName(), queryLabel)),
				knowledgeBase, mebn);
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		node = (ProbabilisticNode) net.getNode(queryNode.getName() + "__" + queryInstance.getName() + "_" + queryLabel);
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f / 3f, node.getMarginalAt(stateIndex), 0.00005f);

		// Query ChildFunction(my)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childFunction.getName(), my.getName())),
				knowledgeBase, mebn);
		// expected:
		// [ParentParent__my,ParentParent__child]->Parent__MyEntity->ChildFunction__my
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 4, net.getNodeCount());
		assertNotNull(net.getNode("ChildFunction__my"));
		assertNotNull(net.getNode("Parent__MyEntity"));
		assertNotNull(net.getNode("ParentParent__child"));
		assertNotNull(net.getNode("ParentParent__my"));
		assertNotNull(net.getEdge(net.getNode("Parent__MyEntity"), net.getNode("ChildFunction__my")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__MyEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__my"), net.getNode("Parent__MyEntity")));

		// Query ChildPredicate(my)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childPredicate.getName(), my.getName())),
				knowledgeBase, mebn);
		// expected:
		// [ParentParent__my,ParentParent__child]->Parent__MyEntity->ChildPredicate__my
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 4, net.getNodeCount());
		assertNotNull(net.getNode("ChildPredicate__my"));
		assertNotNull(net.getNode("Parent__MyEntity"));
		assertNotNull(net.getNode("ParentParent__child"));
		assertNotNull(net.getNode("ParentParent__my"));
		assertNotNull(net.getEdge(net.getNode("Parent__MyEntity"), net.getNode("ChildPredicate__my")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__MyEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__my"), net.getNode("Parent__MyEntity")));

		// Query ChildFunction(child)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childFunction.getName(), child.getName())),
				knowledgeBase, mebn);
		/**
		 * Expected:
		 * 
		 * <pre>
		 * ParentParent__child -> Parent__ChildEntity -> ChildFunction__child
		 *                 |                                ^
		 *                 V                                |
		 *              Parent__MyEntity -------------------|
		 *                ^
		 *                |
		 *          ParentParent__my
		 * </pre>
		 */
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 5, net.getNodeCount());
		assertNotNull(net.getNode("ChildFunction__child"));
		assertNotNull(net.getNode("Parent__ChildEntity"));
		assertNotNull(net.getNode("Parent__MyEntity"));
		assertNotNull(net.getNode("ParentParent__child"));
		assertNotNull(net.getNode("ParentParent__my"));
		assertNotNull(net.getEdge(net.getNode("Parent__ChildEntity"), net.getNode("ChildFunction__child")));
		assertNotNull(net.getEdge(net.getNode("Parent__MyEntity"), net.getNode("ChildFunction__child")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__ChildEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__MyEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__my"), net.getNode("Parent__MyEntity")));

		// Query ChildPredicate(child)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childPredicate.getName(), child.getName())),
				knowledgeBase, mebn);
		/**
		 * Expected:
		 * 
		 * <pre>
		 * ParentParent__child -> Parent__ChildEntity -> ChildPredicate__child
		 *                 |                                ^
		 *                 V                                |
		 *              Parent__MyEntity -------------------|
		 *                ^
		 *                |
		 *          ParentParent__my
		 * </pre>
		 */
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 5, net.getNodeCount());
		assertNotNull(net.getNode("ChildPredicate__child"));
		assertNotNull(net.getNode("Parent__ChildEntity"));
		assertNotNull(net.getNode("Parent__MyEntity"));
		assertNotNull(net.getNode("ParentParent__child"));
		assertNotNull(net.getNode("ParentParent__my"));
		assertNotNull(net.getEdge(net.getNode("Parent__ChildEntity"), net.getNode("ChildPredicate__child")));
		assertNotNull(net.getEdge(net.getNode("Parent__MyEntity"), net.getNode("ChildPredicate__child")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__ChildEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__child"), net.getNode("Parent__MyEntity")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__my"), net.getNode("Parent__MyEntity")));

		// Query ChildFunction(another)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childFunction.getName(), another.getName())),
				knowledgeBase, mebn);
		// expected:
		// ParentParent__another->Parent__AnotherEntity->ChildFunction__another
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 3, net.getNodeCount());
		assertNotNull(net.getNode("ChildFunction__another"));
		assertNotNull(net.getNode("Parent__AnotherEntity"));
		assertNotNull(net.getNode("ParentParent__another"));
		assertNotNull(net.getEdge(net.getNode("Parent__AnotherEntity"), net.getNode("ChildFunction__another")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__another"), net.getNode("Parent__AnotherEntity")));

		// Query ChildPredicate(another)
		net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, childPredicate.getName(), another.getName())),
				knowledgeBase, mebn);
		// expected:
		// ParentParent__another->Parent__AnotherEntity->ChildPredicate__another
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 3, net.getNodeCount());
		assertNotNull(net.getNode("ChildPredicate__another"));
		assertNotNull(net.getNode("Parent__AnotherEntity"));
		assertNotNull(net.getNode("ParentParent__another"));
		assertNotNull(net.getEdge(net.getNode("Parent__AnotherEntity"), net.getNode("ChildPredicate__another")));
		assertNotNull(net.getEdge(net.getNode("ParentParent__another"), net.getNode("Parent__AnotherEntity")));

	}
	
	/**
	 * Test a query to a MEBN with only 1 node and it has findings.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testSingleNodeFinding() throws Exception {

		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// it has 2 resident nodes: RX1(OX1, OX2, OX3):boolean ; RX2(OX1, OX2):EX2
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 2, mebn.getDomainResidentNodes().size());

		// make sure the resident node RX1 exists
		assertNotNull(mebn.getDomainResidentNode("RX1"));

		// make sure there is an entity called EX2
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2"));

		// make sure there are instances a, b, and c
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("c"));
		// make sure they are instances of EX1
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("c"));

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
		knowledgeBase.loadModule(mebnFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query RX1(a, b, c)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "RX1", "a", "b", "c")), knowledgeBase, mebn);

		// expected: RX1(a, b, c) = true(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX1__a_b_c");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

	}
	
	/**
	 * Save a finding to a boolean node with 3 arguments.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testSaveNTupleBoolean() throws Exception {

		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// it has 2 resident nodes: RX1(OX1, OX2, OX3):boolean ; RX2(OX1, OX2):EX2
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 2, mebn.getDomainResidentNodes().size());

		// make sure the resident node RX1 exists
		assertNotNull(mebn.getDomainResidentNode("RX1"));

		// make sure there is an entity called EX2
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2"));

		// make sure there are instances a, b, and c
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("c"));
		// make sure they are instances of EX1
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("c"));

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
//		knowledgeBase.loadModule(mebnFile, true);

		// copy findings from blank KB to mebn instance
//		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// insert finding RX1(c, a, b) = true
		ResidentNode findingNode = mebn.getDomainResidentNode("RX1");
		assertNotNull(findingNode);
		// (c, a, b)
		ObjectEntityInstance[] arguments = new ObjectEntityInstance[3];
		arguments[0] = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("c");
		arguments[1] = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("a");
		arguments[2] = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("b");

		knowledgeBase.insertRandomVariableFinding(new RandomVariableFinding(findingNode, arguments,
				mebn.getBooleanStatesEntityContainer().getTrueStateEntity(), mebn));

		File tempFile = File.createTempFile(mebnFile.getName(), ".owl");
		tempFile.deleteOnExit();
		knowledgeBase.saveFindings(mebn, tempFile);
		
		// force reset of findings
		findingNode.cleanRandomVariableFindingList();

		// load a new KB
		knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the new abox file.
		knowledgeBase.loadModule(tempFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query RX1(c, a, b)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "RX1", "c", "a", "b")), knowledgeBase, mebn);

		// expected: RX1(c, a, b) = true(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX1__c_a_b");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		tempFile.delete();

	}

	/**
	 * Save a finding to a function node with 2 arguments.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testSaveNTupleFunction() throws Exception {

		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// it has 2 resident nodes: RX1(OX1, OX2, OX3):boolean ; RX2(OX1, OX2):EX2
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 2, mebn.getDomainResidentNodes().size());

		// make sure the resident node RX2 exists
		assertNotNull(mebn.getDomainResidentNode("RX2"));

		// make sure there is an entity called EX2
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2"));

		// make sure there are instances a, b, and c
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("c"));
		// make sure they are instances of EX1
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("b"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("c"));

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
//		knowledgeBase.loadModule(mebnFile, true);

		// copy findings from blank KB to mebn instance
//		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// insert finding RX2(c, a) = b
		ResidentNode findingNode = mebn.getDomainResidentNode("RX2");
		assertNotNull(findingNode);
		// (c, a)
		ObjectEntityInstance[] arguments = new ObjectEntityInstance[2];
		arguments[0] = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("c");
		arguments[1] = mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("a");

		knowledgeBase.insertRandomVariableFinding(new RandomVariableFinding(findingNode, arguments,
				mebn.getObjectEntityContainer().getObjectEntityByName("EX2").getInstanceByName("b"), mebn));

		File tempFile = File.createTempFile(mebnFile.getName(), ".owl");
		tempFile.deleteOnExit();
		knowledgeBase.saveFindings(mebn, tempFile);

		// force reset of findings
		findingNode.cleanRandomVariableFindingList();

		// load a new KB
		knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the new abox file.
		knowledgeBase.loadModule(tempFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query RX2(c, a)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "RX2", "c", "a")), knowledgeBase, mebn);

		// expected: RX2(c, a) = b(100%)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX2__c_a");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("b");
		if (stateIndex < 0) {
			stateIndex = node.getStateIndex("B");
		}
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

		tempFile.delete();

	}

}
