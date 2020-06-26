package unbbayes.io.mebn.prowl2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.net.URL;
import java.util.Collections;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.TextModeRunner;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Edge;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.prs.mebn.ssbn.util.SSBNDescriptionFillerImpl;
import unbbayes.util.Debug;

/**
 * Test unit for {@link SSBNDescriptionFillerImpl} with sentences loaded from
 * comments and labels of PR-OWL 2 files.
 * 
 * @author cardialfly
 *
 */
public class SSBNDescriptionFillerImplTest {

	private static boolean debug = true;

	/**
	 * @throws java.lang.Exception
	 */
	@BeforeClass
	public static void setUpBeforeClass() throws Exception {
		debug = Debug.isDebugMode();
		Debug.setDebug(true);
	}

	/**
	 * @throws java.lang.Exception
	 */
	@AfterClass
	public static void tearDownAfterClass() throws Exception {
		Debug.setDebug(debug);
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
	 * Test description of a consistent SSBN. Description is loaded from PR-OWL
	 * ontology.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testSSBN() throws Exception {

		// generate SSBN
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());

		// prepare the facade to run reasoning
		TextModeRunner textModeRunner = new TextModeRunner();
		textModeRunner.setSSBNgenerator(ssbngenerator);
		ssbngenerator.setBuilderStructure(BuilderStructureImpl.newInstance());

		// load ubf/owl
		URL url = getClass().getResource("/explanationTest.ubf");
		assertNotNull(url);
		File input = new File(url.toURI());
		assertTrue(input.exists());
		UbfIO ubf = UbfIO2Simple.getInstance();
		MultiEntityBayesianNetwork mebn = ubf.loadMebn(input);
		assertNotNull(mebn);

		// initialize kb
		KnowledgeBase kb = PowerLoomKB.getNewInstanceKB();
		kb = textModeRunner.createKnowledgeBase(kb, mebn);
		assertNotNull(kb);
		// load kb
		kb = textModeRunner.fillFindings(mebn, kb);

		// run a query
		ProbabilisticNetwork net = textModeRunner.callLaskeyAlgorithm(mebn, kb,
				Collections.singletonList(textModeRunner.new QueryNodeNameAndArguments("MainNode", "a")));
		assertNotNull(net);
		assertEquals(2, net.getNodeCount());
		assertNotNull(net.getNode("MainNode__a"));
		assertNotNull(net.getNode("AnotherNode__b"));

		// extract the SSBN
		SSBN ssbn = textModeRunner.getLastGeneratedSSBN();
		assertNotNull(ssbn);
		assertEquals(net, ssbn.getNetwork());

		// fill the explanation
		ssbn.fillDescription(SSBNDescriptionFillerImpl.getInstance(mebn));

		// sanity check on the explanation
		net = (ProbabilisticNetwork) ssbn.getNetwork();

		// check alternative label
		assertEquals("Main node(First individual)", net.getNode("MainNode__a").getAlternativeLabel());
		assertEquals("Another node(Second individual)", net.getNode("AnotherNode__b").getAlternativeLabel());

		// check description
		assertEquals("The main node (boolean). Arguments are: "
				+ "Individual of my entity. IRI is <file:/C:/eclipse-workspace/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/explanationTest.owl#a>.",
				net.getNode("MainNode__a").getDescription());
		assertEquals("This is another node whose possible states are individuals of MyEntity. Arguments are: "
				+ "Individual of another entity. IRI is <file:/C:/eclipse-workspace/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/explanationTest.owl#b>.",
				net.getNode("AnotherNode__b").getDescription());

	}

	/**
	 * Test description of an SSBN containing only the {@link SSBN#getNetwork()} and
	 * no more metadata. Description is loaded from PR-OWL ontology.
	 * 
	 * @throws Exception
	 */
	@Test
	public void testBN() throws Exception {

		// load ubf/owl
		URL url = getClass().getResource("/explanationTest.ubf");
		assertNotNull(url);
		File input = new File(url.toURI());
		assertTrue(input.exists());
		UbfIO ubf = UbfIO2Simple.getInstance();
		MultiEntityBayesianNetwork mebn = ubf.loadMebn(input);
		assertNotNull(mebn);

		// Create BN: (AnotherNode__b)--->(MainNode__a_c)
		ProbabilisticNetwork net = new ProbabilisticNetwork("ManuallyCreatedNet");
		ProbabilisticNode mainNode = new ProbabilisticNode();
		mainNode.setName("MainNode__a_c");
		mainNode.appendState("false");
		mainNode.appendState("true");
		mainNode.getProbabilityFunction().addVariable(mainNode);
		net.addNode(mainNode);
		ProbabilisticNode anotherNode = new ProbabilisticNode();
		anotherNode.setName("AnotherNode__b");
		anotherNode.appendState("false");
		anotherNode.appendState("true");
		anotherNode.getProbabilityFunction().addVariable(anotherNode);
		net.addNode(anotherNode);
		net.addEdge(new Edge(anotherNode, mainNode));

		// basic assertions
		assertNotNull(net.getNode("MainNode__a_c"));
		assertNotNull(net.getNode("AnotherNode__b"));
		assertEquals(1, net.getNode("MainNode__a_c").getParents().size());
		assertEquals(0, net.getNode("AnotherNode__b").getParents().size());
		assertTrue(net.getNode("MainNode__a_c").getParents().contains(net.getNode("AnotherNode__b")));

		// create an SSBN object
		SSBN ssbn = new SSBN();
		assertNotNull(ssbn);
		ssbn.setNetwork(net);
		assertEquals(net, ssbn.getNetwork());

		// fill the explanation
		ssbn.fillDescription(SSBNDescriptionFillerImpl.getInstance(mebn));

		// sanity check on the explanation
		net = (ProbabilisticNetwork) ssbn.getNetwork();

		// check alternative label
		assertEquals("Main node(First individual, Child of my entity.)",
				net.getNode("MainNode__a_c").getAlternativeLabel());
		assertEquals("Another node(Second individual)", net.getNode("AnotherNode__b").getAlternativeLabel());

		// check description
		assertEquals("The main node (boolean). Arguments are: "
				+ "Individual of my entity. IRI is <file:/C:/eclipse-workspace/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/explanationTest.owl#a>; "
				+ "This is a sub-entity. IRI is <file:/C:/eclipse-workspace/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/explanationTest.owl#MySubEntity>.",
				net.getNode("MainNode__a_c").getDescription());
		assertEquals("This is another node whose possible states are individuals of MyEntity. Arguments are: "
				+ "Individual of another entity. IRI is <file:/C:/eclipse-workspace/unbbayes.prs.mebn.ontology.prowl2.textmode/src/test/resources/explanationTest.owl#b>.",
				net.getNode("AnotherNode__b").getDescription());

	}

}
