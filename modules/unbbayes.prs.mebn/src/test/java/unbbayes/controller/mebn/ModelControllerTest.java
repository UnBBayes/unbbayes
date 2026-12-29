package unbbayes.controller.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertSame;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.Before;
import org.junit.Test;

import unbbayes.controller.INetworkMediator;
import unbbayes.io.mebn.UbfIO;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.ssbn.EngineBusyException;
import unbbayes.prs.mebn.ssbn.EngineLock;
import unbbayes.prs.mebn.ssbn.IMediatorAwareSSBNGenerator;
import unbbayes.prs.mebn.ssbn.MEBNQueryService;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils;

/** A model's findings, knowledge base and query with no window (#2959): nothing here needs a display. */
public class ModelControllerTest {

	private MultiEntityBayesianNetwork model;
	private ModelController controller;

	@Before
	public void loadTheModel() throws Exception {
		model = (MultiEntityBayesianNetwork) UbfIO.getInstance().load(file("/SingleNodeWithFindings.owl"));
		controller = new ModelController(model);
	}

	private File file(String resource) throws Exception {
		return new File(getClass().getResource(resource).toURI());
	}

	private List<Query> question() {
		return Collections.singletonList(new MEBNQueryService().createQuery(model, "RX1", "a", "b", "c"));
	}

	@Test
	public void aQueryGivesTheNetworkWithoutAWindow() throws Exception {
		assertTrue(controller.loadFindings(file("/SingleNodeWithFindings.plm")));

		SSBN answer = controller.query(question());

		ProbabilisticNode node = (ProbabilisticNode) answer.getNetwork().getNode("RX1__a_b_c");
		assertNotNull(node);
		assertEquals(1f, node.getMarginalAt(node.getStateIndex("true")), 0.00005f);
		assertNull("the engine is free again", EngineLock.getInstance().getHolder());
	}

	/** The nodes of a query are one map for the whole program (#2880): a query that is refused leaves the running one's alone. */
	@Test
	public void aRefusedQueryLeavesTheRunningOnesNodes() throws Exception {
		Map<SimpleSSBNNode, SSBNNode> running = new HashMap<SimpleSSBNNode, SSBNNode>();
		CountDownLatch held = new CountDownLatch(1), end = new CountDownLatch(1);
		Thread other = new Thread(() -> {
			try (EngineLock.Hold hold = EngineLock.getInstance().acquire("another question")) {
				held.countDown();
				end.await();
			} catch (InterruptedException e) {
				// the test has ended
			}
		});
		other.start();
		try {
			held.await();
			SimpleSSBNNodeUtils.correspondencyMap = running;
			try {
				controller.query(question());
				fail("The engine is busy");
			} catch (EngineBusyException e) {
				assertSame(running, SimpleSSBNNodeUtils.correspondencyMap);
			}
		} finally {
			SimpleSSBNNodeUtils.correspondencyMap = null;
			end.countDown();
			other.join();
		}
	}

	/** Two controllers ask at the same time: one may be refused, but whoever gets the engine gets the answer. */
	@Test
	public void questionsAtTheSameTimeAreAnsweredOrRefused() throws Exception {
		controller.loadFindings(file("/SingleNodeWithFindings.plm"));
		ModelController second = new ModelController((MultiEntityBayesianNetwork) UbfIO.getInstance()
				.load(file("/SingleNodeWithFindings.owl")));
		second.loadFindings(file("/SingleNodeWithFindings.plm"));
		List<Query> others = Collections.singletonList(new MEBNQueryService().createQuery(second.getModel(), "RX1", "a", "b", "c"));
		AtomicBoolean end = new AtomicBoolean();
		AtomicReference<Throwable> failed = new AtomicReference<Throwable>();
		Thread asker = new Thread(() -> {
			while (!end.get() && failed.get() == null) {
				try {
					second.query(others);
				} catch (EngineBusyException e) {
					// refused, as it should be
				} catch (Throwable e) {
					failed.set(e);
				}
			}
		});
		asker.start();
		try {
			int answered = 0;
			for (int i = 0; answered < 10 && i < 1000000; i++) {
				try {
					assertNotNull(controller.query(question()).getNetwork());
					answered++;
				} catch (EngineBusyException e) {
					Thread.yield();
				}
			}
			assertEquals(10, answered);
		} finally {
			end.set(true);
			asker.join();
		}
		assertNull(String.valueOf(failed.get()), failed.get());
	}

	@Test
	public void clearingRemovesTheFindingsAndTheEntities() throws Exception {
		controller.loadFindings(file("/SingleNodeWithFindings.plm"));
		assertTrue(model.getDomainResidentNode("RX1").getRandomVariableFindingList().size() > 0);

		controller.clearFindings();

		assertEquals(0, model.getDomainResidentNode("RX1").getRandomVariableFindingList().size());
		assertEquals(0, model.getObjectEntityContainer().getListEntityInstances().size());
		assertNull(EngineLock.getInstance().getHolder());
	}

	/** An algorithm that fails, and remembers who had the engine and what mediator it got. */
	private static class FailingGenerator implements IMediatorAwareSSBNGenerator {
		private INetworkMediator mediator;
		private boolean mediatorSet;
		private String holder;

		@Override
		public SSBN generateSSBN(List<Query> queries, KnowledgeBase knowledgeBase) {
			holder = EngineLock.getInstance().getHolder();
			throw new IllegalStateException("generation failed");
		}

		@Override
		public void setMediator(INetworkMediator mediator) {
			this.mediator = mediator;
			mediatorSet = true;
		}

		@Override
		public void setLogEnabled(boolean isLogEnabled) {
			// it logs nothing
		}

		@Override
		public boolean isLogEnabled() {
			return false;
		}

		@Override
		public int getLastIterationCount() {
			return 0;
		}
	}

	@Test
	public void aQueryThatFailsFreesTheEngineAndGetsNoMediator() throws Exception {
		FailingGenerator generator = new FailingGenerator();
		controller.setSSBNGenerator(generator);
		assertSame(generator, controller.getSSBNGenerator());
		try {
			controller.query(question());
			fail("The failure should be reported");
		} catch (MEBNException e) {
			assertEquals("generation failed", e.getCause().getMessage());
		}
		assertTrue(generator.holder, generator.holder.contains(model.getName()));
		assertTrue(generator.mediatorSet);
		assertNull(generator.mediator);
		assertNull(EngineLock.getInstance().getHolder());
	}
}
