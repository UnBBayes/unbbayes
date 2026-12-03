package unbbayes.prs.mebn.kb.prowl2;

import static org.junit.Assert.*;

import java.io.File;
import java.util.Collections;

import org.junit.After;
import org.junit.AfterClass;
import org.junit.Before;
import org.junit.BeforeClass;
import org.junit.Test;

import unbbayes.io.mebn.prowl2.UbfIO2Simple;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.prowl2.PROWL2TextModeRunner;
import unbbayes.prs.mebn.prowl2.kb.extension.owlapi.PROWL2KnowledgeBaseBuilder;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

/**
 * <p>
 * Regression test that checks that a bug will not reappear.
 * </p>
 * 
 * <p>
 * The bug was causing the {@link Compiler} not to appropriately consider node
 * aliases (of MEBN polymorphism) to be considered as the same node. In other
 * words, if the LPD script states something like "if any x have (parent =
 * true)" and the parent has aliases (with MEBN polymorphism), then instances of
 * aliases of "parent" were not considered the same as "parent" by the script
 * parser and by the CPT generator.
 * </p>
 * 
 * @author cardialfly
 */
public class LPDScriptPolymorphismRegressionTest {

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
	 * <p>
	 * This is a regression test of a bug in the LPD script that happened when the
	 * script made references to alias/polymorphism nodes. The bug was causing the
	 * LPD compiler to only consider one out of 3 alias nodes, so the CARDINALITY
	 * function was always returning 1.
	 * </p>
	 * 
	 * <p>
	 * This test loads a PR-OWL 2 model comprising a main node with 3 polymorphic
	 * parents. The LPD script of the main node must consider all 3 polymorphic
	 * parents as if they were the same resident node.
	 * </p>
	 */
	@Test
	public final void testLPDScriptPolymorphismRegression() throws Exception {

		File mebnFile = new File(getClass().getResource("/GoalAchievementPolymorphismLPDScript.owl").toURI());

		// load the model
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO2Simple.getInstance().load(mebnFile);

		// set up the facade for reasoning
		PROWL2TextModeRunner runner = new PROWL2TextModeRunner();
		runner.setLogEnabled(true);

		// use an ssbn algorithm which uses the AliasNodeBuilderStructure
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator ssbngenerator = new LaskeySSBNGenerator(parameters);
		ssbngenerator.setBuilderStructure(AliasNodeBuilderStructure.newInstance());
		runner.setSSBNgenerator(ssbngenerator);

		// initialize kb
		KnowledgeBase knowledgeBase = new PROWL2KnowledgeBaseBuilder().buildKB(mebn,
				// no GUI controller/mediator to use
				null);
		knowledgeBase = runner.createKnowledgeBase(knowledgeBase, mebn);

		// associate kb with the abox file.
		// in this example, the tbox and abox are in the same file
		knowledgeBase.loadModule(mebnFile, true);

		// copy findings from blank KB to mebn instance
		knowledgeBase = runner.fillFindings(mebn, knowledgeBase);

		// Query AssessMissionGoalAchievement(sampleCOA)
		ProbabilisticNetwork net = runner.executeQueryLaskeyAlgorithm(
				Collections.singletonList(runner.buildQuery(mebn, "AssessMissionGoalAchievement", "sampleCOA")),
				knowledgeBase, mebn);

		// expected 4 nodes:
		// AssessMissionGoalAchievement__sampleCOA;
		// isNeutralized__sampleGEO_T2;
		// isNeutralized__sampleMEO_T2;
		// isNeutralized__sampleNEO_T2;
		assertEquals("Nodes = " + net.getNodes(), 4, net.getNodeCount());
		assertNotNull("Nodes = " + net.getNodes(), net.getNode("AssessMissionGoalAchievement__sampleCOA"));
		assertNotNull("Nodes = " + net.getNodes(), net.getNode("isNeutralized__sampleGEO_T2"));
		assertNotNull("Nodes = " + net.getNodes(), net.getNode("isNeutralized__sampleMEO_T2"));
		assertNotNull("Nodes = " + net.getNodes(), net.getNode("isNeutralized__sampleNEO_T2"));

		// The bug was causing the LPD to only consider 1 node,
		// so CARDINALITY was only returning 1.
		// With the fix, the CPT must also contain values like 1/3, 2/3, 1/2
		// which are values resulting from the expression:
		// CARDINALITY(asset)/CARDINALITY(t).
		PotentialTable cpt = ((ProbabilisticNode) net.getNode("AssessMissionGoalAchievement__sampleCOA"))
				.getProbabilityFunction();
		assertEquals(3 * 3 * 3 * 3, cpt.tableSize());

		boolean hasOneThird = false;
		boolean hasTwoThird = false;
		boolean hasHalf = false;
		for (int i = 0; i < cpt.tableSize(); i++) {
			if (Math.abs(cpt.getValue(i) - 1f / 3f) < 0.00005) {
				hasOneThird = true;
			} else if (Math.abs(cpt.getValue(i) - 2f / 3f) < 0.00005) {
				hasTwoThird = true;
			} else if (Math.abs(cpt.getValue(i) - 1f / 2f) < 0.00005) {
				hasHalf = true;
			}
		}

		assertTrue("The CPT did not contain 1/3...", hasOneThird);
		assertTrue("The CPT did not contain 2/3...", hasTwoThird);
		assertTrue("The CPT did not contain 1/2...", hasHalf);

	}

}
