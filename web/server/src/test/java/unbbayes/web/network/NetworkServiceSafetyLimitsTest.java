package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.AtomicReference;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;
import unbbayes.web.limits.Limits;

/**
 * The safety limits of the network service (#1263): the cap on networks, on one network's op log, on
 * storage and on compile cost, and unloading the networks that are idle or the least recently used.
 */
class NetworkServiceSafetyLimitsTest {

	private final List<NetworkService> services = new ArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(Limits limits) {
		NetworkService service = new NetworkService(new InMemoryOpLog(), new InMemorySnapshotStore(), new CoreSetup(), 64,
				0, 1000, limits);
		services.add(service);
		return service;
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(60, TimeUnit.SECONDS);
	}

	private static OpResult edit(NetworkService service, String id, String action, String args) throws Exception {
		return await(service.submit(id, new Op("ana", UUID.randomUUID().toString(), service.version(id), action,
				new JSONObject(args.replace('\'', '"')))));
	}

	/** A network with one node, so it is open and has two ops. */
	private static String network(NetworkService service) throws Exception {
		String id = service.create();
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		return id;
	}

	@Test
	void theNumberOfNetworksIsCapped() throws Exception {
		NetworkService service = service(Limits.DEFAULTS.withNetworks(2));
		service.create();
		service.create();
		LimitExceededException e = assertThrows(LimitExceededException.class, service::create);
		assertEquals(NetworkService.NETWORK_LIMIT, e.getCode());
		assertTrue(e.getHint().contains("Delete"), e.getHint());
		// an import needs a new network too
		assertThrows(LimitExceededException.class,
				() -> service.importNetwork("ana", "chain.net", NetworkServiceLimitTest.chain(3)));
	}

	@Test
	void storageIsCapped() throws Exception {
		NetworkService service = service(Limits.DEFAULTS.withStorageBytes(100));
		String id = network(service); // new_network's op is logged: more than 100 characters with its result
		LimitExceededException e = assertThrows(LimitExceededException.class, service::create);
		assertEquals(NetworkService.STORAGE_LIMIT, e.getCode());
		OpResult refused = edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}");
		assertEquals(OpResult.Status.REJECTED, refused.status());
		assertEquals(NetworkService.STORAGE_LIMIT, refused.code());
		// reading is still allowed
		assertTrue(await(service.submit(id, new Op("ana", null, 0, "describe_network", null))).isAccepted());
	}

	@Test
	void theInMemoryLogCountsItsBytes() {
		InMemoryOpLog log = new InMemoryOpLog();
		log.create("a");
		assertEquals(0, log.storedBytes());
		OpRecord record = new OpRecord("a", 1, "ana", "c1", 0, "add_node", "12345", "1234567", java.time.Instant.now());
		log.append(record);
		assertEquals(12, log.storedBytes());
		assertEquals(1, log.count());
	}

	@Test
	void aNetworksLogHasALength() throws Exception {
		NetworkService service = service(Limits.DEFAULTS.withOpsPerNetwork(3));
		String id = network(service); // op 1
		assertTrue(edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}").isAccepted()); // 2
		assertTrue(edit(service, id, "add_node", "{'name': 'B', 'states': ['y', 'n']}").isAccepted()); // 3
		OpResult refused = edit(service, id, "add_node", "{'name': 'C', 'states': ['y', 'n']}");
		assertEquals(OpResult.Status.REJECTED, refused.status());
		assertEquals(NetworkService.OP_LIMIT, refused.code());
		assertTrue(refused.hint().contains("Export"), refused.hint());
		assertEquals(3, service.version(id));
		// a read is not an edit
		assertTrue(await(service.submit(id, new Op("ana", null, 0, "describe_network", null))).isAccepted());
	}

	@Test
	void aTreeTooBigToCompileIsRefusedBeforeItIsBuilt() throws Exception {
		NetworkService service = service(Limits.DEFAULTS.withCompileCells(100));
		String id = network(service);
		StringBuilder calls = new StringBuilder("{'actions': [");
		for (String p : new String[] { "P1", "P2", "P3" }) {
			calls.append("{'action': 'add_node', 'args': {'name': '" + p + "', 'states': ['a','b','c','d','e']}},");
		}
		calls.append("{'action': 'add_node', 'args': {'name': 'C', 'states': ['y','n']}},");
		for (String p : new String[] { "P1", "P2", "P3" }) {
			calls.append("{'action': 'add_edge', 'args': {'from': '" + p + "', 'to': 'C'}},");
		}
		calls.setLength(calls.length() - 1);
		assertTrue(edit(service, id, "batch", calls + "]}").isAccepted());
		OpResult refused = await(service.submit(id, new Op("ana", null, 0, "compile", null)));
		assertEquals(OpResult.Status.REJECTED, refused.status());
		assertEquals("too_large", refused.code());
		assertTrue(refused.message().contains("[C, P1, P2, P3]"), refused.message());
	}

	/** A service whose clock the test moves. */
	private NetworkService serviceWithClock(Limits limits, AtomicLong millis) {
		NetworkService service = service(limits);
		service.setClock(millis::get);
		return service;
	}

	@Test
	void anIdleNetworkIsUnloadedAndComesBackFromItsLog() throws Exception {
		AtomicLong now = new AtomicLong(1_000_000);
		NetworkService service = serviceWithClock(Limits.DEFAULTS.withOpen(50, 30), now);
		String id = network(service);
		assertTrue(edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}").isAccepted());
		assertTrue(service.isOpen(id));
		now.addAndGet(29 * 60_000L);
		service.sweep(now.get());
		assertTrue(service.isOpen(id), "29 minutes is not idle enough");
		now.addAndGet(2 * 60_000L);
		service.sweep(now.get());
		assertFalse(service.isOpen(id), "idle 31 minutes");
		// the next use reloads it: the node is still there
		OpResult described = await(service.submit(id, new Op("ana", null, 0, "describe_network", null)));
		assertTrue(described.isAccepted(), described.toString());
		assertTrue(described.result().toString().contains("\"A\""), described.result().toString());
		assertTrue(service.isOpen(id));
		assertEquals(2, service.version(id));
	}

	@Test
	void theLeastRecentlyUsedNetworksAreUnloadedAboveTheCap() throws Exception {
		AtomicLong now = new AtomicLong(1_000_000);
		NetworkService service = serviceWithClock(Limits.DEFAULTS.withOpen(2, 30), now);
		String a = network(service);
		now.addAndGet(1000);
		String b = network(service);
		now.addAndGet(1000);
		String c = network(service);
		now.addAndGet(1000);
		// creating c went over the cap and asked for a background sweep, which unloads a (the oldest);
		// let it finish, so that it is a that was unloaded and not one used later
		service.awaitSweeps();
		assertFalse(service.isOpen(a), "a was the least recently used when c opened");
		OpResult again = edit(service, a, "add_node", "{'name': 'A', 'states': ['y', 'n']}"); // a reloads, fresh again
		service.awaitSweeps();
		assertTrue(again.isAccepted(), again.toString());
		// the cap's own eviction runs off-thread; this sweep is the same work, done now
		service.sweep(now.get());
		assertFalse(service.isOpen(b), "b was used least recently");
		assertTrue(service.isOpen(a));
		assertTrue((service.isOpen(a) ? 1 : 0) + (service.isOpen(b) ? 1 : 0) + (service.isOpen(c) ? 1 : 0) <= 2);
		// b is reloaded from its log on its next use
		assertTrue(edit(service, b, "add_node", "{'name': 'B', 'states': ['y', 'n']}").isAccepted());
		assertEquals(2, service.version(b));
	}

	/** Holds the network's executor until {@code go}, and starts closing it on another thread. */
	private static CompletableFuture<Void> closing(NetworkService service, String id, CountDownLatch go, Runnable close) throws Exception {
		service.runOnExecutor(id, () -> {
			try {
				go.await(20, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		CompletableFuture<Void> closed = CompletableFuture.runAsync(close);
		for (int i = 0; i < 2000 && !service.isClosing(id); i++) {
			Thread.sleep(5);
		}
		assertTrue(service.isClosing(id));
		return closed;
	}

	@Test
	void editsThatMeetTheUnloadingOfTheirNetworkGoToTheReopenedOneInOrder() throws Exception {
		NetworkService service = service(Limits.DEFAULTS);
		String id = network(service);
		CountDownLatch go = new CountDownLatch(1);
		CompletableFuture<Void> closed = closing(service, id, go, () -> service.close(id));
		CompletableFuture<List<OpResult>> edits = CompletableFuture.supplyAsync(() -> { // one client, one after the other
			CompletableFuture<OpResult> add = service.submit(id, new Op("ana", "c1", 0, "add_node", new JSONObject("{'name': 'A', 'states': ['y', 'n']}")));
			CompletableFuture<OpResult> move = service.submit(id, new Op("ana", "c2", 0, "move_node", new JSONObject("{'name': 'A', 'x': 5, 'y': 6}")));
			return List.of(add.join(), move.join());
		});
		Thread.sleep(100);
		assertFalse(edits.isDone(), "they wait for the network to close");
		go.countDown();
		closed.get(20, TimeUnit.SECONDS);
		for (OpResult edit : edits.get(20, TimeUnit.SECONDS)) {
			assertTrue(edit.isAccepted(), edit.toString());
		}
		assertEquals(3, service.version(id));
	}

	/** Two edits and the closing of a network at the same moment, on new networks: what is taken is also run. */
	@Test
	void anEditIsRefusedOrRunWhenANewNetworkIsClosed() throws Exception {
		int rounds = 20_000;
		AtomicReference<ThreadPoolExecutor> network = new AtomicReference<>();
		List<ThreadPoolExecutor> all = new ArrayList<>();
		CyclicBarrier together = new CyclicBarrier(3, () -> {
			network.set(NetworkService.executor("n", 8));
			all.add(network.get());
		});
		CyclicBarrier done = new CyclicBarrier(3);
		AtomicInteger taken = new AtomicInteger();
		AtomicInteger run = new AtomicInteger();
		Callable<Void> edits = () -> {
			for (int i = 0; i < rounds; i++) {
				together.await(20, TimeUnit.SECONDS);
				try {
					network.get().execute(run::incrementAndGet);
					taken.incrementAndGet();
				} catch (RejectedExecutionException e) {
					// its sender hears of it, and sends it again
				}
				done.await(20, TimeUnit.SECONDS);
			}
			return null;
		};
		Callable<Void> closes = () -> {
			for (int i = 0; i < rounds; i++) {
				together.await(20, TimeUnit.SECONDS);
				network.get().shutdown();
				done.await(20, TimeUnit.SECONDS);
			}
			return null;
		};
		ExecutorService clients = Executors.newFixedThreadPool(3);
		try {
			for (Future<Void> client : clients.invokeAll(List.of(edits, edits, closes))) {
				client.get();
			}
		} finally {
			clients.shutdownNow();
		}
		for (ThreadPoolExecutor one : all) {
			assertTrue(one.awaitTermination(5, TimeUnit.SECONDS), "it never ends: " + one);
		}
		assertEquals(taken.get(), run.get());
	}

	@Test
	void anEditThatMeetsTheServersOwnEndIsRefused() throws Exception {
		NetworkService service = service(Limits.DEFAULTS);
		String id = network(service);
		CountDownLatch go = new CountDownLatch(1);
		CompletableFuture<Void> closed = closing(service, id, go, service::shutdown);
		OpResult refused = edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}");
		assertEquals(NetworkService.CLOSED, refused.code());
		go.countDown();
		closed.get(20, TimeUnit.SECONDS);
		assertFalse(service.isOpen(id));
	}

	@Test
	void eachClientCreatesWithinItsRateWhicheverWayItCalls() throws Exception {
		NetworkService service = service(Limits.DEFAULTS.withCreatePerMinute(2));
		service.create("10.0.0.1");
		service.create("10.0.0.1");
		LimitExceededException fast = assertThrows(LimitExceededException.class, () -> service.create("10.0.0.1"));
		assertEquals(NetworkService.RATE_LIMITED, fast.getCode());
		assertTrue(fast.getRetryAfterMs() > 0);
		// an import from the same client counts against the same bucket
		assertThrows(LimitExceededException.class,
				() -> service.importNetwork("ana", "a.net", "net {}".getBytes(), "10.0.0.1"));
		// another client, and the server's own use, are not affected
		assertNotNull(service.create("10.0.0.2"));
		assertNotNull(service.create());
	}
}
