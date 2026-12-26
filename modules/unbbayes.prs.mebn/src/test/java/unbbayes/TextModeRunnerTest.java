package unbbayes;

import java.io.File;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.Test;

import junit.framework.TestCase;
import unbbayes.TextModeRunner.QueryNodeNameAndArguments;
import unbbayes.io.NetIO;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 *
 */
public class TextModeRunnerTest extends TestCase {

	private TextModeRunner textModeRunner;
	private KnowledgeBase kb;
	private MultiEntityBayesianNetwork mebn;

	/**
	 * @param name
	 */
	public TextModeRunnerTest(String name) {
		super(name);
	}

	/* (non-Javadoc)
	 * @see junit.framework.TestCase#setUp()
	 */
	protected void setUp() throws Exception {
		super.setUp();
		

		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters(); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true"); 
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true"); 
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());
		
		// prepare the facade to run reasoning
		textModeRunner = new TextModeRunner();
		textModeRunner.setSSBNgenerator(ssbngenerator);
		ssbngenerator.setBuilderStructure(BuilderStructureImpl.newInstance());
		
		
		// load ubf/owl
		
		UbfIO ubf = UbfIO.getInstance();
		mebn = ubf.loadMebn(new File("src/test/resources/mebn/VehicleIdentification.ubf"));

		
		// initialize kb
		
		kb = PowerLoomKB.getNewInstanceKB();
		kb = textModeRunner.createKnowledgeBase(kb, mebn);
		// load kb
		kb.loadModule(new File("src/test/resources/mebn/knowledgeBase/VehicleIdentification.plm"), true);
		
		
		kb = textModeRunner.fillFindings(mebn,kb);
		
	}

	/* (non-Javadoc)
	 * @see junit.framework.TestCase#tearDown()
	 */
	protected void tearDown() throws Exception {
		super.tearDown();
	}
	
	private boolean isBoolean(String label) {
		return label.equalsIgnoreCase(mebn.getBooleanStatesEntityContainer().getFalseStateEntity().getName())
				|| label.equalsIgnoreCase(mebn.getBooleanStatesEntityContainer().getTrueStateEntity().getName())
				|| label.equalsIgnoreCase(mebn.getBooleanStatesEntityContainer().getAbsurdStateEntity().getName());
	}
	

	/** Specifies the order as {@link #FALSE}, {@link #TRUE}, and {@link #ABSURD} */
	private static final List<String> BOOLEAN_ORDER = new ArrayList<>(3);
	static {
		BOOLEAN_ORDER.add("false");
		BOOLEAN_ORDER.add("true");
		BOOLEAN_ORDER.add("absurd");
	}
	private int compareBooleanLabels(String label1, String label2) {
		return BOOLEAN_ORDER.indexOf(label1) - BOOLEAN_ORDER.indexOf(label2);
	}
	
	/**
	 * Iterates on all nodes and checks whether the (i-1)-th state
	 * is smaller than or equal to i-th state
	 * @param mebn : {@link MultiEntityBayesianNetwork} to look for resident nodes.
	 */
	private void checkStateOrder (MultiEntityBayesianNetwork mebn) {
		
		assertNotNull(mebn);
		List<ResidentNode> residentNodes = mebn.getDomainResidentNodes();
		assertNotNull(residentNodes);
		assertFalse(residentNodes.isEmpty());
		for (ResidentNode resident : mebn.getDomainResidentNodes()) {
			assertNotNull(resident);
			
			Entity prevState = null;
			for (StateLink stateLink : resident.getPossibleValueLinkList()) {
				Entity current = stateLink.getState();
				if (prevState != null) {
					// make sure previous state is always smaller than or equal to current
					assertTrue("Node: " + resident + ", state = " + current + ", previous = " + prevState ,  prevState.compareTo(current) <= 0);
				}
				prevState = current;
			}
			prevState = null;
			for (Entity current : resident.getPossibleValueList()) {
				if (prevState != null) {
					// make sure previous state is always smaller than or equal to current
					assertTrue("Node: " + resident + ", state = " + current + ", previous = " + prevState ,  prevState.compareTo(current) <= 0);
				}
				prevState = current;
			}
			prevState = null;
			for (Entity current : resident.getPossibleValueListIncludingEntityInstances()) {
				if (prevState != null) {
					// make sure previous state is always smaller than or equal to current
					assertTrue("Node: " + resident + ", state = " + current + ", previous = " + prevState ,  prevState.compareTo(current) <= 0);
				}
				prevState = current;
			}
		}
	}
	
	/**
	 * Iterates on all nodes and checks whether the (i-1)-th state
	 * is smaller than or equal to i-th state
	 * @param net : network to look for nodes.
	 */
	private void checkStateOrder (ProbabilisticNetwork net) {
		assertNotNull(net);
		ArrayList<Node> nodes = net.getNodes();
		assertNotNull(nodes);
		assertFalse(nodes.isEmpty());
		
		for (Node node : nodes) {
			assertNotNull(node);
			String previous = null;
			for (int stateIndex = 0; stateIndex < node.getStatesSize(); stateIndex++) {
				String current = node.getStateAt(stateIndex);
				if (previous != null) {
					// make sure previous state is always smaller than or equal to current
					if (isBoolean(current)) {
						assertTrue("Node: " + node + ", state = " + current + ", previous = " + previous , compareBooleanLabels(previous, current) <= 0);
					} else {
						assertTrue("Node: " + node + ", state = " + current + ", previous = " + previous ,  previous.compareTo(current) <= 0);
					}
				}
				
				previous = current;
			}
		}
		
	}
	

	/**
	 * Test method for {@link unbbayes.TextModeRunner#executeQueryLaskeyAlgorithm(java.util.List, unbbayes.prs.mebn.kb.KnowledgeBase, unbbayes.prs.mebn.MultiEntityBayesianNetwork)}.
	 * @throws Exception 
	 */
	public final void testCallLaskeyAlgorithm() throws Exception {
		
		checkStateOrder(this.mebn);
		
		String nameOfResidentNodeInQuery = "ObjectType";
		String argument = "Obj1";
		
		ProbabilisticNetwork net = null;
		// single query
		net = this.textModeRunner.callLaskeyAlgorithm(mebn, kb, Collections.singletonList(textModeRunner.new QueryNodeNameAndArguments(nameOfResidentNodeInQuery, argument)));
		
		checkStateOrder(net);
		
		// the name of generated node shall be nameOfResidentNodeInQuery + "__" + argument
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(nameOfResidentNodeInQuery + "__" + argument);
		assertNotNull("Could not find node " + nameOfResidentNodeInQuery + "__" + argument, node);
		
		// check states and marginals
		assertEquals(3, node.getStatesSize());
		assertEquals(3.28, node.getMarginalAt(0)*100, .01);
		assertEquals(94.91, node.getMarginalAt(1)*100, .01);
		assertEquals(1.81, node.getMarginalAt(2)*100, .01);
//		assertTrue(node + "." + node.getStateAt(0) + " is " +  node.getMarginalAt(0)*100 + ", but expected 1.81", 1.80f < node.getMarginalAt(0)*100 && node.getMarginalAt(0) < 1.82f);
//		assertTrue(node + "." + node.getStateAt(1) + " is " +  node.getMarginalAt(1)*100 + ", but expected 3.28", 3.27f < node.getMarginalAt(1)*100 && node.getMarginalAt(1) < 3.29f);
//		assertTrue(node + "." + node.getStateAt(2) + " is " +  node.getMarginalAt(2)*100 + ", but expected 94.91", 94.90f < node.getMarginalAt(2)*100 && node.getMarginalAt(2) < 94.92f);
		
	}
	
	/**
	 * Test method for {@link unbbayes.TextModeRunner#executeQueryLaskeyAlgorithm(java.util.List, unbbayes.prs.mebn.kb.KnowledgeBase, unbbayes.prs.mebn.MultiEntityBayesianNetwork)}.
	 * @throws Exception 
	 */
	public final void testCallLaskeyAlgorithmMultipleQuery() throws Exception {

		checkStateOrder(this.mebn);
		
		String nameOfResidentNodeInQuery = "ObjectType";	
		String argument1 = "Obj1";	// query 1 = ObjectType(Obj1)
		String argument2 = "Obj2";	// query 2 = ObjectType(Obj2); we know that this is disconnected to query 1
		
		// generate set of queries
		Set<QueryNodeNameAndArguments> queries = new HashSet<TextModeRunner.QueryNodeNameAndArguments>();
		queries.add(textModeRunner.new QueryNodeNameAndArguments(nameOfResidentNodeInQuery, argument1));	// ObjectType(Obj1)
		queries.add(textModeRunner.new QueryNodeNameAndArguments(nameOfResidentNodeInQuery, argument2));	// ObjectType(Obj2)

		// this is the return
		ProbabilisticNetwork net = null;
		// multiple query (2 query nodes)
		net = this.textModeRunner.callLaskeyAlgorithm(mebn, kb, queries);

		checkStateOrder(net);
		
		// check query 1
		// the name of generated node shall be nameOfResidentNodeInQuery + "__" + argument
		ProbabilisticNode node = (ProbabilisticNode) net.getNode(nameOfResidentNodeInQuery + "__" + argument1);
		assertNotNull("Could not find node " + nameOfResidentNodeInQuery + "__" + argument1, node);
		
		// check states and marginals of query 1
		assertEquals(3, node.getStatesSize());
		assertEquals(3.28, node.getMarginalAt(0)*100, .01);
		assertEquals(94.91, node.getMarginalAt(1)*100, .01);
		assertEquals(1.81, node.getMarginalAt(2)*100, .01);
//		assertTrue(node + "." + node.getStateAt(0) + " is " +  node.getMarginalAt(0)*100 + ", but expected 1.81", 1.80f < node.getMarginalAt(0)*100 && node.getMarginalAt(0) < 1.82f);
//		assertTrue(node + "." + node.getStateAt(1) + " is " +  node.getMarginalAt(1)*100 + ", but expected 3.28", 3.27f < node.getMarginalAt(1)*100 && node.getMarginalAt(1) < 3.29f);
//		assertTrue(node + "." + node.getStateAt(2) + " is " +  node.getMarginalAt(2)*100 + ", but expected 94.91", 94.90f < node.getMarginalAt(2)*100 && node.getMarginalAt(2) < 94.92f);
		
		// do the same check for query 2
		node = (ProbabilisticNode) net.getNode(nameOfResidentNodeInQuery + "__" + argument2);
		assertNotNull("Could not find node " + nameOfResidentNodeInQuery + "__" + argument2, node);
		
		// check states and marginals of query 2
		assertEquals(3, node.getStatesSize());
		assertEquals(11.91, node.getMarginalAt(0)*100, .01);
		assertEquals(1.19, node.getMarginalAt(1)*100, .01);
		assertEquals(86.9, node.getMarginalAt(2)*100, .01);
//		assertTrue(node + "." + node.getStateAt(0) + " is " +  node.getMarginalAt(0)*100 + ", but expected 86.9", 86.8f < node.getMarginalAt(0)*100 && node.getMarginalAt(0) < 87.0f);
//		assertTrue(node + "." + node.getStateAt(1) + " is " +  node.getMarginalAt(1)*100 + ", but expected 11.91", 11.90f < node.getMarginalAt(1)*100 && node.getMarginalAt(1) < 11.92f);
//		assertTrue(node + "." + node.getStateAt(2) + " is " +  node.getMarginalAt(2)*100 + ", but expected 1.19", 1.18f < node.getMarginalAt(2)*100 && node.getMarginalAt(2) < 1.20f);
		
		
	}
	
	/**
	 * This method checks if multiplexor nodes (which implements some sort of reference uncertainty in context nodes)
	 * are not duplicated when same context nodes happens in 2 MFrags.
	 * @throws Exception 
	 */
	public final void testDuplicateMultiplexor() throws Exception {

		checkStateOrder(mebn);
		
		TextModeRunner textModeRunner = new TextModeRunner();
		
		// load ubf/owl
		UbfIO ubf = UbfIO.getInstance();
		MultiEntityBayesianNetwork mebn = ubf.loadMebn(new File("src/test/resources/duplicateMultiplexor2.ubf"));
		
		// initialize kb
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb = textModeRunner.createKnowledgeBase(kb, mebn);
		
		// make a query to Main(E1)
		
		// check that the node and entity instance to be queried are present
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("E1"));
		assertNotNull(mebn.getDomainResidentNode("Main"));
		
		// single query
		ProbabilisticNetwork returnedNet = this.textModeRunner.callLaskeyAlgorithm(
				mebn, 
				kb, 
				Collections.singletonList(textModeRunner.new QueryNodeNameAndArguments("Main", "E1"))
			);
		assertNotNull(returnedNet);
		
		checkStateOrder(returnedNet);
		
		// the multiplexor is the node of the unknown link itself, and no other node stands for it (#4173)
		assertNull(returnedNet.getNode("CX2"));
		assertNull(returnedNet.getNode("CX1"));
		assertNull(returnedNet.getNode("MyEntity_equals_Reference_E1"));
		
		
		// make sure the CPT of the multiplexed node (child of multiplexor) is correct
		
		// load the ground truth network for comparison
		ProbabilisticNetwork groundTruth = (ProbabilisticNetwork) new NetIO().load(new File("src/test/resources/singleMultiplexor.net"));
		assertNotNull(groundTruth);
		
		// extract the multiplexor node from generated network
		ProbabilisticNode multiplexorNode = (ProbabilisticNode) returnedNet.getNode("Reference__E1");
		assertNotNull(multiplexorNode);
		
		// extract the children of multiplexor nodes from generated network
		ProbabilisticNode node1 = (ProbabilisticNode) returnedNet.getNode("Resident1__E1");
		assertNotNull(node1);
		ProbabilisticNode node2 = (ProbabilisticNode) returnedNet.getNode("Resident2__E1");
		assertNotNull(node2);
		
		// extract the multiplexor node from ground truth network
		ProbabilisticNode groundTruthMultiplexorNode = (ProbabilisticNode) groundTruth.getNode("MyEntity_equals_Reference_E1");
		assertNotNull(groundTruthMultiplexorNode);
		groundTruthMultiplexorNode.setName("Reference__E1");

		// extract the children of multiplexor nodes from ground truth
		ProbabilisticNode groundTruthNode1 = (ProbabilisticNode) groundTruth.getNode("Resident1__E1");
		assertNotNull(groundTruthNode1);
		ProbabilisticNode groundTruthNode2 = (ProbabilisticNode) groundTruth.getNode("Resident2__E1");
		assertNotNull(groundTruthNode2);
		
		// make sure the CPTs are the same
		assertEquals(groundTruthNode1.getProbabilityFunction().tableSize(), node1.getProbabilityFunction().tableSize());
		for (int i = 0; i < groundTruthNode1.getProbabilityFunction().tableSize(); i++) {
			// 0.00005 is the error margin for comparing two float numbers
			int translatedIndex = node1.getProbabilityFunction().translateTableIndex(groundTruthNode1.getProbabilityFunction(), i);
			assertEquals("[" + i + "]", groundTruthNode1.getProbabilityFunction().getValue(i), node1.getProbabilityFunction().getValue(translatedIndex), 0.000005);	
		}
		
		assertEquals(groundTruthNode2.getProbabilityFunction().tableSize(), node2.getProbabilityFunction().tableSize());
		for (int i = 0; i < groundTruthNode2.getProbabilityFunction().tableSize(); i++) {
			// 0.00005 is the error margin for comparing two float numbers
			int translatedIndex = node2.getProbabilityFunction().translateTableIndex(groundTruthNode2.getProbabilityFunction(), i);
			assertEquals("[" + i + "]", groundTruthNode2.getProbabilityFunction().getValue(i), node2.getProbabilityFunction().getValue(translatedIndex), 0.000005);
		}
		
		
		assertEquals(groundTruthMultiplexorNode.getProbabilityFunction().tableSize(), multiplexorNode.getProbabilityFunction().tableSize());
		for (int i = 0; i < groundTruthMultiplexorNode.getProbabilityFunction().tableSize(); i++) {
			// 0.00005 is the error margin for comparing two float numbers
			int translatedIndex = multiplexorNode.getProbabilityFunction().translateTableIndex(groundTruthMultiplexorNode.getProbabilityFunction(), i);
			assertEquals("[" + i + "]", groundTruthMultiplexorNode.getProbabilityFunction().getValue(i), multiplexorNode.getProbabilityFunction().getValue(translatedIndex), 0.000005);
		}
		
		// if multiplexor is not duplicated, then the returned network must have 9 nodes (10 if duplicated)
		assertEquals(9, returnedNet.getNodeCount());
		
	}
	

	/**
	 * Regression test of query to a MTheory with only 1 node with finding.
	 * @throws Exception
	 */
	@Test
	public void testSingleNodeFinding() throws Exception {

		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());
		File kbFile = new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// it has only 1 resident node
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 1, mebn.getDomainResidentNodes().size());

		// make sure the resident node is RX1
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
		TextModeRunner textModeRunner = new TextModeRunner();
		textModeRunner.setLogEnabled(Debug.isDebugMode());

		// initialize kb
		KnowledgeBase knowledgeBase = PowerLoomKB.getNewInstanceKB();
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
		knowledgeBase.loadModule(kbFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query RX1(a, b, c)
		ProbabilisticNetwork net = textModeRunner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(textModeRunner.new QueryNodeNameAndArguments("RX1", "a", "b", "c")));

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
	 * Regression test to check that default LPD distribution will be used if a
	 * context node is failing.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testDefaultDistribution() throws Exception {

		File mebnFile = new File(getClass().getResource("/defaultDistributionTest.ubf").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);
		assertNotNull(mebn);

		// it has only 2 resident nodes
		assertEquals("Resident nodes = " + mebn.getDomainResidentNodes(), 2, mebn.getDomainResidentNodes().size());
		assertNotNull(mebn.getDomainResidentNode("Main"));
		assertNotNull(mebn.getDomainResidentNode("isValid"));

		// make sure there is an entity called MyEntity
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity"));

		// make sure there are instances a and b
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getEntityInstanceByName("b"));
		// make sure they are instances of MyEntity
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity").getInstanceByName("a"));
		assertNotNull(mebn.getObjectEntityContainer().getObjectEntityByName("MyEntity").getInstanceByName("b"));

		// set up the facade for reasoning
		TextModeRunner textModeRunner = new TextModeRunner();
		textModeRunner.setLogEnabled(true);

		// initialize kb
		KnowledgeBase knowledgeBase = PowerLoomKB.getNewInstanceKB();
		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query Main(a)
		ProbabilisticNetwork net = textModeRunner.callLaskeyAlgorithm(mebn, knowledgeBase,
				Collections.singletonList(textModeRunner.new QueryNodeNameAndArguments("Main", "a")));

		// expected: Main(a) = absurd(100%)
		// because the context node isValid fails.
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("Main__a");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("absurd");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);

	}
	

	/**
	 * Performs something similar to {@link #testCallLaskeyAlgorithm()}, but
	 * findings will be inserted "manually" instead of loading such findings from a
	 * PLM file.
	 * 
	 * @throws Exception
	 */
	public final void testManualFindings() throws Exception {

		// Let's explicitly load a different instance of MEBN
		// without starting up the knowledge base
		// (i.e., do not use attributes from #setUp).

		// Prepare the facade to run reasoning.
		// Skip all the algorithm parameter setup,
		// so that we can use default configurations only...
		TextModeRunner runner = new TextModeRunner();

		// Load the MEBN model from a UBF/OWL file
		MultiEntityBayesianNetwork mebn = UbfIO.getInstance()
				.loadMebn(new File("src/test/resources/mebn/VehicleIdentification.ubf"));

		// Clean-up instances/individuals present in the OWL file.
		// (we want to start from clean instances instead)
		for (ObjectEntity entity : mebn.getObjectEntityContainer().getListEntity()) {
			mebn.getObjectEntityContainer().clearAllInstances(entity);
		}

		// First, let's add findings about instances/individuals of entities...

		// Specify instances/individuals of object entities (a.k.a. classes):

		// Object entity instance: MYOBJECT isA Object
		mebn.getObjectEntityContainer().addEntityInstance(
				mebn.getObjectEntityContainer().getObjectEntityByName("Object").addInstance("MYOBJECT"));

		// Object entity instance: MYREGION isA Region
		mebn.getObjectEntityContainer().addEntityInstance(
				mebn.getObjectEntityContainer().getObjectEntityByName("Region").addInstance("MYREGION"));

		// Object entity instance: MYREPORT isA Report
		mebn.getObjectEntityContainer().addEntityInstance(
				mebn.getObjectEntityContainer().getObjectEntityByName("Report").addInstance("MYREPORT"));

		// Object entity instance: NOW isA TimeStep
		mebn.getObjectEntityContainer().addEntityInstance(
				mebn.getObjectEntityContainer().getObjectEntityByName("TimeStep").addInstance("NOW"));

		// Now, let's start inserting the findings about resident nodes...

		// Insert findings -- values of predicates/functions:

		// Finding: P(ReportedObject(MYREPORT) = MYOBJECT)) = 100%
		// Find the resident node to add finding...
		ResidentNode nodeToAddFinding = mebn.getDomainResidentNode("ReportedObject");
		// Add the finding...
		nodeToAddFinding.addRandomVariableFinding(new RandomVariableFinding(
				// Reference to the original resident node:
				nodeToAddFinding,
				// Arguments of the finding (it must be an array):
				new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName("MYREPORT") },
				// Value/state of the finding: instance of object entity.
				mebn.getObjectEntityContainer().getEntityInstanceByName("MYOBJECT"),
				// Reference to the original MEBN model:
				mebn));

		// Finding: P(ReportedRegion(MYREPORT) = MYREGION)) = 100%
		// Find the resident node to add finding...
		nodeToAddFinding = mebn.getDomainResidentNode("ReportedRegion");
		// Add the finding...
		nodeToAddFinding.addRandomVariableFinding(new RandomVariableFinding(
				// Reference to the original resident node:
				nodeToAddFinding,
				// Arguments of the finding (it must be an array):
				new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName("MYREPORT") },
				// Value/state of the finding: instance of object entity.
				mebn.getObjectEntityContainer().getEntityInstanceByName("MYREGION"),
				// Reference to the original MEBN model:
				mebn));

		// Finding: P(Location(MYOBJECT) = MYREGION)) = 100%
		// Find the resident node to add finding...
		nodeToAddFinding = mebn.getDomainResidentNode("Location");
		// Add the finding...
		nodeToAddFinding.addRandomVariableFinding(new RandomVariableFinding(
				// Reference to the original resident node:
				nodeToAddFinding,
				// Arguments of the finding (it must be an array):
				new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName("MYOBJECT") },
				// Value/state of the finding: instance of object entity.
				mebn.getObjectEntityContainer().getEntityInstanceByName("MYREGION"),
				// Reference to the original MEBN model:
				mebn));

		// Finding: P(MTI(MYREPORT, NOW) = SLOW)) = 100%
		// Find the resident node to add finding...
		nodeToAddFinding = mebn.getDomainResidentNode("MTI");
		// Add the finding...
		nodeToAddFinding.addRandomVariableFinding(new RandomVariableFinding(
				// Reference to the original resident node:
				nodeToAddFinding,
				// Arguments of the finding (it must be an array):
				new ObjectEntityInstance[] {
						// 1st argument
						mebn.getObjectEntityContainer().getEntityInstanceByName("MYREPORT"),
						// 2nd argument
						mebn.getObjectEntityContainer().getEntityInstanceByName("NOW") },
				// Value/state of the finding: categorical entity.
				nodeToAddFinding.getPossibleValueByName("SLOW").getState(),
				// Reference to the original MEBN model:
				mebn));

		// Finding: P(TerrainType(MYREGION) = VERYROUGH)) = 100%
		// Find the resident node to add finding...
		nodeToAddFinding = mebn.getDomainResidentNode("TerrainType");
		// Add the finding...
		nodeToAddFinding.addRandomVariableFinding(new RandomVariableFinding(
				// Reference to the original resident node:
				nodeToAddFinding,
				// Arguments of the finding (it must be an array):
				new ObjectEntityInstance[] { mebn.getObjectEntityContainer().getEntityInstanceByName("MYREGION") },
				// Value/state of the finding: categorical entity.
				nodeToAddFinding.getPossibleValueByName("VERYROUGH").getState(),
				// Reference to the original MEBN model:
				mebn));

		// Startup a Knowledge Base (KB) to use.
		// This shall also ensure our manually-generated findings are loaded into the
		// KB.
		KnowledgeBase kb = runner.createKnowledgeBase(PowerLoomKB.getNewInstanceKB(), mebn);

		// Do NOT load findings from PLM file now
		// because we want to only use the manually-inserted ones...

		// Make sure only the desired entity instances were loaded...
		assertEquals(1, kb.getEntityByType("OBJECT_LABEL").size());
		assertEquals(1, kb.getEntityByType("REGION_LABEL").size());
		assertEquals(1, kb.getEntityByType("REPORT_LABEL").size());
		assertEquals(1, kb.getEntityByType("TIMESTEP_LABEL").size());

		// Start the MEBN reasoning by querying a node...
		// The returned ProbabilisticNetwork is a classic Bayes net
		// specifying the probability distribution of P(ObjectType(MYOBJECT))
		// given findings (evidence) and its dependencies (parents and ancestor nodes).
		ProbabilisticNetwork net = runner.callLaskeyAlgorithm(
				// The MEBN model to query
				mebn,
				// The Knowledge base to look for findings & entity instances
				kb,
				// Single query: ObjectType(MYOBJECT)
				Collections.singletonList(runner.new QueryNodeNameAndArguments("ObjectType", "MYOBJECT")));

		// The names of the generated nodes are in the following format:
		// <Name of the resident node> + "_" + ["_" + <Name of argument>]+
		// (e.g., ObjectType__MYOBJECT; MTI__MYREPORT_NOW, etc.)

		/*
		 * Expected SSBN:
		 * 
		 * ObjectType__MYOBJECT: [NonVehicle: 4.25, Tracked: 92.8, Wheeled: 2.95];
		 * 
		 * MTI__MYREPORT_NOW: [Fast: 0, Medium: 0, NoReport: 0, Slow: 100];
		 * 
		 * TerrainType__MYREGION: [OffRoad: 0, Road: 0, VeryRough: 100];
		 * 
		 * Speed__MYOBJECT_NOW: [Fast: 0.05, Medium: 3.86, Slow: 95.93, Stationary:
		 * 0.15, VeryFast: 0.01].
		 */
		assertEquals(4, net.getNodeCount());

		// Check states and marginals...

		// Note: ProbabilisticNetwork#getNode(String) is case sensitive...
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("ObjectType__MYOBJECT");
		assertEquals(3, node.getStatesSize());
		assertEquals(4.25, node.getMarginalAt(0) * 100, .01);
		assertEquals(92.8, node.getMarginalAt(1) * 100, .01);
		assertEquals(2.95, node.getMarginalAt(2) * 100, .01);

		node = (ProbabilisticNode) net.getNode("MTI__MYREPORT_NOW");
		assertEquals(4, node.getStatesSize());
		assertEquals(0, node.getMarginalAt(0) * 100, .01);
		assertEquals(0, node.getMarginalAt(1) * 100, .01);
		assertEquals(0, node.getMarginalAt(2) * 100, .01);
		assertEquals(100, node.getMarginalAt(3) * 100, .01);

		node = (ProbabilisticNode) net.getNode("TerrainType__MYREGION");
		assertEquals(3, node.getStatesSize());
		assertEquals(0, node.getMarginalAt(0) * 100, .01);
		assertEquals(0, node.getMarginalAt(1) * 100, .01);
		assertEquals(100, node.getMarginalAt(2) * 100, .01);

		// Let's use streams to find node by name (case insensitive).
		node = (ProbabilisticNode) net.getNodes().stream()
				.filter(n -> n.getName().equalsIgnoreCase("Speed__MYOBJECT_NOW")).findAny()
				.orElseThrow(() -> new NullPointerException("Speed__MYOBJECT_NOW not found"));
		assertEquals(5, node.getStatesSize());
		assertEquals(.05, node.getMarginalAt(0) * 100, .01);
		assertEquals(3.86, node.getMarginalAt(1) * 100, .01);
		assertEquals(95.93, node.getMarginalAt(2) * 100, .01);
		assertEquals(0.15, node.getMarginalAt(3) * 100, .01);
		assertEquals(0.01, node.getMarginalAt(4) * 100, .01);
	}

}
