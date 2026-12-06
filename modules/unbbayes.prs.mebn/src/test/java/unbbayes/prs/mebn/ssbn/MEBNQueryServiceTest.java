package unbbayes.prs.mebn.ssbn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.util.Collections;
import java.util.List;

import org.junit.Test;

import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.kb.powerloom.PowerLoomKB;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.prs.mebn.ssbn.polymorphism.AliasNodeBuilderStructure;
import unbbayes.util.Debug;

/**
 * Issue #346: MEBN queries run through {@link MEBNQueryService}, without a GUI (no window,
 * controller or Swing class is created here).
 */
public class MEBNQueryServiceTest {

	private static LaskeySSBNGenerator newGenerator() {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true");
		parameters.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true");
		LaskeySSBNGenerator generator = new LaskeySSBNGenerator(parameters);
		generator.setBuilderStructure(BuilderStructureImpl.newInstance());
		return generator;
	}

	@Test
	public void runsAQueryHeadless() throws Exception {
		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());
		File kbFile = new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);

		MEBNQueryService service = new MEBNQueryService();
		KnowledgeBase kb = service.fillKnowledgeBase(mebn, PowerLoomKB.getNewInstanceKB());
		// the findings (and the instances a, b, c) are in the PowerLoom module
		kb.loadModule(kbFile, true);

		Query query = service.createQuery(mebn, "RX1", "a", "b", "c");
		SSBN ssbn = service.generateSSBN(Collections.singletonList(query), kb, newGenerator());

		assertNotNull(ssbn);
		Network net = ssbn.getNetwork();
		assertNotNull(net);
		assertEquals("Nodes = " + net.getNodes(), 1, net.getNodeCount());
		ProbabilisticNode node = (ProbabilisticNode) net.getNode("RX1__a_b_c");
		assertNotNull(node);
		int stateIndex = node.getStateIndex("true");
		assertTrue(stateIndex >= 0);
		assertEquals(1f, node.getMarginalAt(stateIndex), 0.00005f);
	}

	/** Issue #557: with debug off, generating an SSBN must not write to standard output. */
	@Test
	public void generationIsQuietOnStandardOutput() throws Exception {
		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());
		File kbFile = new File(getClass().getResource("/SingleNodeWithFindings.plm").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);
		MEBNQueryService service = new MEBNQueryService();
		KnowledgeBase kb = service.fillKnowledgeBase(mebn, PowerLoomKB.getNewInstanceKB());
		kb.loadModule(kbFile, true);
		Query query = service.createQuery(mebn, "RX1", "a", "b", "c");

		boolean oldDebug = Debug.isDebugMode();
		PrintStream oldOut = System.out;
		ByteArrayOutputStream captured = new ByteArrayOutputStream();
		Debug.setDebug(false);
		System.setOut(new PrintStream(captured, true));
		try {
			service.generateSSBN(Collections.singletonList(query), kb, newGenerator());
		} finally {
			System.setOut(oldOut);
			Debug.setDebug(oldDebug);
		}
		assertEquals("Unexpected output: " + captured, 0, captured.size());
	}

	@Test
	public void createQueryRejectsUnknownNodesAndWrongArity() throws Exception {
		File mebnFile = new File(getClass().getResource("/SingleNodeWithFindings.owl").toURI());
		MultiEntityBayesianNetwork mebn = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(mebnFile);
		MEBNQueryService service = new MEBNQueryService();
		try {
			service.createQuery(mebn, "NoSuchNode");
			fail("Unknown node accepted");
		} catch (IllegalArgumentException expected) {
			// expected
		}
		try {
			service.createQuery(mebn, "RX1", "a");
			fail("Wrong number of arguments accepted");
		} catch (IllegalArgumentException expected) {
			// expected
		}
	}

	@Test
	public void polymorphismSwitchIsRestoredEvenWhenGenerationFails() {
		final IBuilderStructure original = BuilderStructureImpl.newInstance();
		final IBuilderStructure[] seen = new IBuilderStructure[1];
		LaskeySSBNGenerator failing = new LaskeySSBNGenerator(new LaskeyAlgorithmParameters()) {
			@Override
			public SSBN generateSSBN(List<Query> queryList, KnowledgeBase knowledgeBase) {
				seen[0] = getBuilderStructure();
				throw new IllegalStateException("generation failed");
			}
		};
		failing.setBuilderStructure(original);

		MEBNQueryService service = new MEBNQueryService();
		service.setPolymorphismEnabled(true);
		try {
			service.generateSSBN(Collections.<Query>emptyList(), null, failing);
			fail("The generator's exception should propagate");
		} catch (Exception expected) {
			assertEquals("generation failed", expected.getMessage());
		}
		assertTrue("polymorphic builder used during generation", seen[0] instanceof AliasNodeBuilderStructure);
		assertSame("builder restored", original, failing.getBuilderStructure());
	}
}
