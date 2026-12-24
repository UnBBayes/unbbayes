package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.gui.mebn.MEBNNetworkWindow;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.Network;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;

/**
 * Two classic editors share one engine (#2959): while one runs a query, the other can't query, load, save, clear or
 * change its knowledge base; it learns who has the engine, and what it had stays.
 */
public class TwoEditorsOneEngineTest {

	private final CountDownLatch started = new CountDownLatch(1);
	private final CountDownLatch finish = new CountDownLatch(1);
	private final ExecutorService firstWindow = Executors.newSingleThreadExecutor();
	private MEBNController first;
	private MEBNController second;

	@Before
	public void openTwoEditors() throws Exception {
		assumeFalse("needs a display (use xvfb-run)", GraphicsEnvironment.isHeadless());
		first = open();
		first.getMultiEntityBayesianNetwork().setName("FirstModel");
		second = open();
	}

	@After
	public void endTheFirstQuery() {
		finish.countDown();
		firstWindow.shutdownNow();
	}

	private File file(String resource) throws Exception {
		return new File(getClass().getResource(resource).toURI());
	}

	private MEBNController open() throws Exception {
		MultiEntityBayesianNetwork model = (MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(file("/SingleNodeWithFindings.owl"));
		MEBNController controller = new MEBNController(model, new MEBNNetworkWindow(model));
		controller.loadFindingsFile(file("/SingleNodeWithFindings.plm"));
		return controller;
	}

	private static List<Query> question(MEBNController controller) {
		return Collections.singletonList(new MEBNQueryService()
				.createQuery(controller.getMultiEntityBayesianNetwork(), "RX1", "a", "b", "c"));
	}

	private interface Action {
		void run() throws Exception;
	}

	private static void assertBusy(String what, Action action) throws Exception {
		try {
			action.run();
			fail(what + " ran while the first window had the engine");
		} catch (EngineBusyException busy) {
			assertTrue(what + ": " + busy.getMessage(), busy.getMessage().contains("FirstModel"));
		}
	}

	@Test
	public void theSecondWindowLearnsWhoHasTheEngineAndChangesNothing() throws Exception {
		LaskeyAlgorithmParameters parameters = new LaskeyAlgorithmParameters();
		for (int step : new int[] { LaskeyAlgorithmParameters.DO_INITIALIZATION, LaskeyAlgorithmParameters.DO_BUILDER,
				LaskeyAlgorithmParameters.DO_PRUNE, LaskeyAlgorithmParameters.DO_CPT_GENERATION }) {
			parameters.setParameterValue(step, "true");
		}
		// a query of the first window that stays in the engine until the test lets it end
		first.setSSBNGenerator(new LaskeySSBNGenerator(parameters) {
			@Override
			public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase) {
				started.countDown();
				try {
					finish.await(60, TimeUnit.SECONDS);
					return super.generateSSBN(queries, knowledgeBase);
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			}
		});
		Future<Network> running = firstWindow.submit(() -> first.executeQuery(question(first)));
		assertTrue(started.await(30, TimeUnit.SECONDS));

		List<Query> question = question(second);
		KnowledgeBase before = second.getKnowledgeBase();
		int findings = second.getMultiEntityBayesianNetwork().getDomainResidentNode("RX1")
				.getRandomVariableFindingList().size();
		assertTrue(findings > 0);
		File unwritten = new File(System.getProperty("java.io.tmpdir"), "two-editors-one-engine.plm");
		assertBusy("a query", () -> second.executeQuery(question));
		assertBusy("a load", () -> second.loadFindingsFile(file("/SingleNodeWithFindings.plm")));
		assertBusy("a save", () -> second.saveFindingsFile(unwritten));
		assertBusy("a clear", () -> second.clearFindingsIntoGUI());
		assertBusy("another knowledge base", () -> second.setKnowledgeBase(null));
		assertSame(before, second.getKnowledgeBase());
		assertEquals(findings, second.getMultiEntityBayesianNetwork().getDomainResidentNode("RX1")
				.getRandomVariableFindingList().size());
		assertTrue("nothing was saved", !unwritten.exists());

		finish.countDown();
		assertNotNull(running.get(60, TimeUnit.SECONDS));
		assertNull(EngineLock.getInstance().getHolder());
		assertNotNull("the second window's turn", second.executeQuery(question));
	}
}
