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
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.ContextFatherSSBNNode;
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
		
		// names of the multiplexor must not be something like CX1 or CX2
		if (ContextFatherSSBNNode.isToGenerateSuggestiveProbabilisticNodeName()) {
			assertNull(returnedNet.getNode("CX2"));
			assertNull(returnedNet.getNode("CX1"));
		}
		
		
		// make sure the CPT of the multiplexed node (child of multiplexor) is correct
		
		// load the ground truth network for comparison
		ProbabilisticNetwork groundTruth = (ProbabilisticNetwork) new NetIO().load(new File("src/test/resources/singleMultiplexor.net"));
		assertNotNull(groundTruth);
		
		// extract the multiplexor node from generated network
		ProbabilisticNode multiplexorNode = (ProbabilisticNode) returnedNet.getNode("MyEntity_equals_Reference_E1");
		assertNotNull(multiplexorNode);
		
		// extract the children of multiplexor nodes from generated network
		ProbabilisticNode node1 = (ProbabilisticNode) returnedNet.getNode("Resident1__E1");
		assertNotNull(node1);
		ProbabilisticNode node2 = (ProbabilisticNode) returnedNet.getNode("Resident2__E1");
		assertNotNull(node2);
		
		// extract the multiplexor node from ground truth network
		ProbabilisticNode groundTruthMultiplexorNode = (ProbabilisticNode) groundTruth.getNode("MyEntity_equals_Reference_E1");
		assertNotNull(groundTruthMultiplexorNode);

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

}
