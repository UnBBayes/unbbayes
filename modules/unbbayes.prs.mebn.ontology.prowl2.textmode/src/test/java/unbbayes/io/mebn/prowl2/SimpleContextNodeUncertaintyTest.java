package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.util.Collections;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.io.mebn.prowl2.owlapi.OWLAPICompatiblePROWL2IO;
import unbbayes.io.mebn.prowl2.owlapi.reasoner.StructuralDecompositionReasonerFactory;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.util.Debug;

/**
 * Test method that will check whether a context node whose its formula contains
 * only a boolean resident node (and does not use any other operands) can be
 * virtually considered as input nodes (parents of all resident nodes in the
 * same MFrag).
 * 
 * @author Shou Matsumoto
 */
public class SimpleContextNodeUncertaintyTest {

	private static boolean debugMode;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debugMode = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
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
	 * Test method that will check whether a context node whose its formula contains
	 * only a boolean resident node (and does not use any other operands) can be
	 * virtually considered as input nodes (parents of all resident nodes in the
	 * same MFrag).
	 * 
	 * The file src/test/resources/defaultDistributionTest.ubf will be used as the
	 * MTheory because it has a MFrag with a context node whose formula is just
	 * "isValid(ov)" (i.e., the formula just uses a single predicate only).
	 */
	@Test
	public final void testExecuteDefaultDistributionModel() throws Exception {

		File mebnFile = new File(getClass().getResource("/DefaultDistributionTest.ubf").toURI());

		// set up the I/O to load the model
		UbfIO io = UbfIO2Simple.getInstance();

		// use a simple reasoner that does not perform full DL reasoning
		StructuralDecompositionReasonerFactory reasonerFactory = new StructuralDecompositionReasonerFactory();
		((OWLAPICompatiblePROWL2IO) io.getProwlIO()).setReasonerFactory(reasonerFactory);

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);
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
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(true);

		// make sure simple context node uncertainty is enabled
		textModeRunner.enableSimpleContextNodeUncertainty(true);

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);

		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query Main(a)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "Main", "a")), knowledgeBase, mebn);

		// 2 expected nodes: isValid(a) and Main(a)
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 2, net.getNodeCount());

		// check isValid(a) = true(70%), false(30%)
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("isValid__a");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(0.7f, node.getMarginalAt(stateIndex), 0.00005f);
		stateIndex = node.getStateIndex("false");
		assertTrue(stateIndex >= 0);
		assertEquals(0.3f, node.getMarginalAt(stateIndex), 0.00005f);

		// check Main(a) = true(56%), false(14%), absurd(30%)
		node = (ProbabilisticNode) net.getNode("Main__a");
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(0.56f, node.getMarginalAt(stateIndex), 0.00005f);
		stateIndex = node.getStateIndex("false");
		assertTrue(stateIndex >= 0);
		assertEquals(0.14f, node.getMarginalAt(stateIndex), 0.00005f);
		stateIndex = node.getStateIndex("absurd");
		assertTrue(stateIndex >= 0);
		assertEquals(0.30f, node.getMarginalAt(stateIndex), 0.00005f);

	}

	/**
	 * Test method that will check whether a context node whose its formula contains
	 * only a boolean resident node (and does not use any other operands) can be
	 * virtually considered as input nodes (parents of all resident nodes in the
	 * same MFrag).
	 * 
	 * The file src/test/resources/simplePredicateUncertaintyTest.ubf will be used
	 * as the MTheory because it has a MFrag with a context node whose formula is
	 * just "isValid(ov2)" (i.e., the formula just uses a single predicate only) and
	 * ov2 is not bound by any other context node.
	 */
	@Test
	public final void testExecuteReferenceUncertaintyModel() throws Exception {

		File mebnFile = new File(getClass().getResource("/SimpleContextUncertainty.owl").toURI());

		// set up the I/O to load the model
		UbfIO io = UbfIO2Simple.getInstance();

		// use a simple reasoner that does not perform full DL reasoning
		StructuralDecompositionReasonerFactory reasonerFactory = new StructuralDecompositionReasonerFactory();
		((OWLAPICompatiblePROWL2IO) io.getProwlIO()).setReasonerFactory(reasonerFactory);

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(true);
		unbbayes.util.Debug.setDebug(true);

		// make sure simple context node uncertainty is enabled
		textModeRunner.enableSimpleContextNodeUncertainty(true);

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);

		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query Main(a)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "Main", "a")), knowledgeBase, mebn);

		// 3 expected nodes: isValid(b) , isValid(a) and Main(a)
		assertEquals("Nodes = " + net.getNodes(), 3, net.getNodeCount());

		// check isValid(b) = false(70%), true(30%)
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("isValid__b");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("false");
		assertTrue(stateIndex >= 0);
		assertEquals(0.7f, node.getMarginalAt(stateIndex), 0.00005f);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(0.3f, node.getMarginalAt(stateIndex), 0.00005f);

		// check isValid(a) = true(70%), false(30%)
		node = (ProbabilisticNode) net.getNode("isValid__a");
		assertNotNull(node);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(0.7f, node.getMarginalAt(stateIndex), 0.00005f);
		stateIndex = node.getStateIndex("false");
		assertTrue(stateIndex >= 0);
		assertEquals(0.3f, node.getMarginalAt(stateIndex), 0.00005f);

		// check Main(a) = false(4.2%), true(16.8%), absurd(79%)
		node = (ProbabilisticNode) net.getNode("Main__a");
		assertNotNull(node);
		stateIndex = node.getStateIndex("false");
		assertTrue(stateIndex >= 0);
		assertEquals(0.042f, node.getMarginalAt(stateIndex), 0.0005f);
		stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(0.168f, node.getMarginalAt(stateIndex), 0.0005f);
		stateIndex = node.getStateIndex("absurd");
		assertTrue(stateIndex >= 0);
		assertEquals(0.79f, node.getMarginalAt(stateIndex), 0.005f);

	}

	/**
	 * Test method that will check whether a context node whose its formula contains
	 * only a boolean resident node (and does not use any other operands) can be
	 * virtually considered as input nodes (parents of all resident nodes in the
	 * same MFrag), but this should happen only in 1 instantiation and not in the
	 * other instances of the MFrag (i.e., context nodes fail in 1 instance, but not
	 * in another instance of the same MFrag).
	 * 
	 * The file src/test/resources/simplePredicateUncertaintyTest2.ubf will be used
	 * as the MTheory. It contains a Trigger(x) node that will create 2 instances of
	 * the same MFrag containing nodes RX4(y) (the child) and RX3(y) (the parent).
	 * This MFrag has the context node isOK(x) and isFine(y) which will be true for
	 * isOK(b) and isFine(b), but unknown for other instances.
	 */
	@Test
	public final void testExecuteReferenceUncertaintyModelWithEvidence() throws Exception {

		File mebnFile = new File(getClass().getResource("/SimpleContextUncertainty2.owl").toURI());

		// set up the I/O to load the model
		UbfIO io = UbfIO2Simple.getInstance();

		// use a simple reasoner that does not perform full DL reasoning
		StructuralDecompositionReasonerFactory reasonerFactory = new StructuralDecompositionReasonerFactory();
		((OWLAPICompatiblePROWL2IO) io.getProwlIO()).setReasonerFactory(reasonerFactory);

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) io.load(mebnFile);

		// set up the facade for reasoning
		PROWL2TextModeRunner textModeRunner = new PROWL2TextModeRunner();
		textModeRunner.setLogEnabled(true);
		unbbayes.util.Debug.setDebug(true);

		// make sure simple context node uncertainty is enabled
		textModeRunner.enableSimpleContextNodeUncertainty(true);

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn, null);

		knowledgeBase = textModeRunner.createKnowledgeBase(knowledgeBase, mebn);
		assertNotNull(knowledgeBase);

		// associate kb with the a-box file.
		knowledgeBase.loadModule(
				// this a-box is stored in the same file of MTheory
				mebnFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = textModeRunner.fillFindings(mebn, knowledgeBase);

		// Query Main(a)
		ProbabilisticNetwork net = textModeRunner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(textModeRunner.buildQuery(mebn, "Trigger", "a")), knowledgeBase, mebn);

		// 7 expected nodes:
		// Trigger(a) , RX4(A), RX3(A), isOK(A), isFine(A), RX4(B), RX3(B)
		assertEquals("Nodes = " + net.getNodes(), 7, net.getNodeCount());
		assertNotNull(net.getNode("Trigger__a"));
		assertNotNull(net.getNode("RX4__a"));
		assertNotNull(net.getNode("RX3__a"));
		assertNotNull(net.getNode("isOK__a"));
		assertNotNull(net.getNode("isFine__a"));
		assertNotNull(net.getNode("RX4__b"));
		assertNotNull(net.getNode("RX3__b"));

		// RX4(B) should NOT have the default distribution [absurd = 1]
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX4__b");
		int stateIndex = node.getStateIndex("absurd");
		assertTrue(stateIndex >= 0);
		assertTrue("P(absurd) = " + node.getMarginalAt(stateIndex), node.getMarginalAt(stateIndex) < 1f - 0.005f);
	}

}
