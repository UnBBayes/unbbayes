package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import unbbayes.actions.AbstractAction;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.Args;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.Schema;

/**
 * A call that times out leaves its thread running (the core cannot cancel an inference): no other
 * call may run until that thread ends, since two propagations at once can corrupt each other
 * (issue #812). The slow call is an action that blocks on a latch, so the test needs no sleeps
 * and no large network.
 */
public class McpToolsTimeoutTest {

	/** How long the tests wait for something that should happen at once; never reached when they pass. */
	private static final long WAIT_SECONDS = 30;

	/** Released by the test to let the blocked call finish. */
	private final CountDownLatch release = new CountDownLatch(1);
	/** Counted down when the blocking action starts. */
	private final CountDownLatch started = new CountDownLatch(1);
	/** How many actions run at this moment, and the most seen at once. */
	private final AtomicInteger running = new AtomicInteger();
	private final AtomicInteger mostAtOnce = new AtomicInteger();

	private McpTools tools;

	/** An action that waits until the test releases it, ignoring interrupts like an inference does. */
	private class Block extends AbstractAction {
		Block() {
			super("block", "Test only: waits until the test releases it.", Schema.object(), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) {
			mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
			try {
				started.countDown();
				boolean interrupted = false;
				while (true) {
					try {
						if (release.await(WAIT_SECONDS, TimeUnit.SECONDS)) {
							break;
						}
					} catch (InterruptedException e) {
						// shutdownNow interrupts; inference would go on regardless, and so does this
						interrupted = true;
					}
				}
				if (interrupted) {
					Thread.currentThread().interrupt();
				}
				return ok("released", new JSONObject(), false);
			} finally {
				running.decrementAndGet();
			}
		}
	}

	/** Counts the actions running beside it, like any action that touches the core. */
	private class Probe extends AbstractAction {
		Probe() {
			super("probe", "Test only: records how many actions run at once.", Schema.object(), true);
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) {
			mostAtOnce.accumulateAndGet(running.incrementAndGet(), Math::max);
			running.decrementAndGet();
			return ok("probed", new JSONObject(), false);
		}
	}

	@Before
	public void setUp() throws Exception {
		ActionRegistry registry = ActionRegistry.standard();
		registry.register(new Block());
		registry.register(new Probe());
		// a short limit: the blocking call times out quickly, and every other call is instant
		tools = new McpTools(ServerConfig.of(Fixtures.root()).withTimeoutMillis(200), registry);
	}

	@After
	public void tearDown() throws Exception {
		release.countDown();
		tools.awaitAbandoned(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
	}

	private static String code(JSONObject result) {
		assertFalse(result.toString(), result.getBoolean("ok"));
		return result.getJSONObject("error").getString("code");
	}

	/** While the timed-out call still runs, every call is refused as busy, on any network. */
	@Test
	public void testCallsAreRefusedWhileTimedOutCallRuns() throws Exception {
		JSONObject first = tools.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
		assertTrue(first.toString(), first.getBoolean("ok"));
		JSONObject second = tools.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
		assertTrue(second.toString(), second.getBoolean("ok"));
		String other = second.getString("network");

		JSONObject timedOut = tools.call("block", new JSONObject().put("network", first.getString("network")));
		assertEquals(McpTools.TIMEOUT, code(timedOut));
		assertTrue(started.await(WAIT_SECONDS, TimeUnit.SECONDS));

		// the abandoned thread is still blocked: nothing else may run, not even on another network
		JSONObject query = tools.call("query", new JSONObject().put("network", other));
		assertEquals(McpTools.BUSY, code(query));
		assertTrue(query.getJSONObject("error").getString("hint").contains("restart"));
		assertEquals(other, query.getString("network"));
		assertEquals(McpTools.BUSY, code(tools.call("probe", new JSONObject().put("network", other))));
		assertEquals(McpTools.BUSY, code(tools.call("new_network", new JSONObject().put("name", "fresh"))));
		assertEquals(McpTools.BUSY, code(tools.call("open_network",
				new JSONObject().put("path", Fixtures.path("asia.net")))));
		assertNull(tools.readResource(McpTools.RESOURCE_SCHEME + other));
		assertEquals("nothing ran beside the blocked call", 1, mostAtOnce.get());
		// the refused calls left the other network open
		assertTrue(tools.openIds().contains(other));
	}

	/** Once the timed-out call ends, calls run again, on the networks that were not closed. */
	@Test
	public void testCallsRunAgainWhenTimedOutCallEnds() throws Exception {
		JSONObject first = tools.call("new_network", new JSONObject().put("name", "slow"));
		assertTrue(first.toString(), first.getBoolean("ok"));
		JSONObject second = tools.call("open_network", new JSONObject().put("path", Fixtures.path("asia.net")));
		assertTrue(second.toString(), second.getBoolean("ok"));
		String other = second.getString("network");
		assertEquals(McpTools.TIMEOUT, code(tools.call("block", new JSONObject().put("network", first.getString("network")))));
		assertFalse("the timed-out network is closed", tools.openIds().contains(first.getString("network")));

		release.countDown();
		assertTrue(tools.awaitAbandoned(TimeUnit.SECONDS.toMillis(WAIT_SECONDS)));

		JSONObject query = tools.call("query", new JSONObject().put("network", other));
		assertTrue(query.toString(), query.getBoolean("ok"));
		assertTrue(tools.call("probe", new JSONObject().put("network", other)).getBoolean("ok"));
		assertNotNull(tools.readResource(McpTools.RESOURCE_SCHEME + other));
		JSONObject fresh = tools.call("new_network", new JSONObject().put("name", "fresh"));
		assertTrue(fresh.toString(), fresh.getBoolean("ok"));
		assertEquals(1, mostAtOnce.get());
	}
}
