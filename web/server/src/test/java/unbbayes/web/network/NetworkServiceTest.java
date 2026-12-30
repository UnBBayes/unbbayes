package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/** {@link NetworkService}: ordering, idempotency, busy, refusals and reload from the log (#745). */
class NetworkServiceTest {

	private final List<NetworkService> services = new ArrayList<>();
	private int nextOp;

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(OpLog log, int queueCapacity) {
		NetworkService service = new NetworkService(log, new CoreSetup(), queueCapacity);
		services.add(service);
		return service;
	}

	private static JSONObject json(String text) {
		return new JSONObject(text);
	}

	private static void awaitQuietly(CountDownLatch latch) {
		try {
			latch.await(30, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(30, TimeUnit.SECONDS);
	}

	/** Sends an edit with a new client op id, based on the latest version. */
	private OpResult edit(NetworkService service, String id, String action, String args) throws Exception {
		return await(service.submit(id,
				new Op("ana", "op-" + (++nextOp), service.version(id), action, args == null ? null : json(args))));
	}

	private static OpResult read(NetworkService service, String id, String action, String args) throws Exception {
		return await(service.submit(id, new Op(null, null, 0, action, args == null ? null : json(args))));
	}

	private static void assertAccepted(OpResult result) {
		assertTrue(result.isAccepted(), result.toJSON().toString());
	}

	/** Builds Rain -> WetGrass with real tables: the version is 4 afterwards. */
	private void buildRain(NetworkService service, String id) throws Exception {
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Garden\"}"));
		assertAccepted(edit(service, id, "batch", "{\"actions\":["
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"WetGrass\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"Rain\",\"to\":\"WetGrass\"}}]}"));
		assertAccepted(edit(service, id, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.2,0.8]}"));
		assertAccepted(edit(service, id, "set_cpt",
				"{\"node\":\"WetGrass\",\"probabilities\":[[0.9,0.1],[0.25,0.75]]}"));
	}

	private static JSONArray posteriors(OpResult query) {
		return query.result().getJSONObject("data").getJSONArray("posteriors");
	}

	@Test
	void editsGetConsecutiveVersionsAndQueriesAreNotLogged() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, 64);
		String id = service.create();
		assertEquals(0, service.version(id));

		buildRain(service, id);
		assertEquals(4, service.version(id));
		List<OpRecord> ops = log.read(id, 0);
		assertEquals(List.of(1L, 2L, 3L, 4L), ops.stream().map(OpRecord::version).toList());
		assertEquals("ana", ops.get(0).author());

		OpResult query = read(service, id, "query", "{\"targets\":[\"WetGrass\"]}");
		assertAccepted(query);
		assertFalse(query.logged());
		assertEquals(4, query.version());
		// P(WetGrass = yes) = 0.2 * 0.9 + 0.8 * 0.25 = 0.38
		assertEquals(0.38, posteriors(query).getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
		assertEquals(4, service.version(id));
		assertEquals(4, log.read(id, 0).size());
	}

	/**
	 * Class mode (#3888): an edit is checked when it arrives and runs a little later. One that the switch overtakes is
	 * refused, and made when it is sent again after the switch is off; the listeners are told in the edits' order.
	 */
	@Test
	void anEditOnItsWayIsRefusedOnceOnlyTheOwnerMayEdit() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		UUID owner = UUID.randomUUID();
		String id = service.create("", Ownership.ofUser(owner));
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Class\"}"));
		List<String> order = Collections.synchronizedList(new ArrayList<>());
		service.addListener(op -> order.add(op.author()));
		service.addEditingListener((network, onlyOwner) -> order.add(network.equals(id) + " " + onlyOwner));
		String ana = Ownership.authorOf(owner);
		Op late = new Op("link:b", "b2", 0, "add_node", json("{\"name\":\"B2\",\"states\":[\"x\",\"y\"]}"));

		CountDownLatch go = new CountDownLatch(1);
		service.runOnExecutor(id, () -> awaitQuietly(go));
		CompletableFuture<OpResult> before = service.submit(id, new Op("link:b", "b1", 0, "add_node", json("{\"name\":\"B1\",\"states\":[\"x\",\"y\"]}")));
		CompletableFuture<OpResult> on = service.setOnlyOwnerEdits(id, true);
		CompletableFuture<OpResult> after = service.submit(id, late);
		CompletableFuture<OpResult> owners = service.submit(id, new Op(ana, "a1", 0, "add_node", json("{\"name\":\"A1\",\"states\":[\"x\",\"y\"]}")));
		CompletableFuture<OpResult> operators = service.submit(id, new Op(Ownership.OPERATOR, "o1", 0, "add_node", json("{\"name\":\"O1\",\"states\":[\"x\",\"y\"]}")));
		go.countDown();
		assertAccepted(await(before));
		assertAccepted(await(on));
		assertEquals(NetworkService.FORBIDDEN_ROLE, await(after).code());
		assertAccepted(await(owners));
		assertAccepted(await(operators));
		assertAccepted(read(service, id, "describe_network", null)); // reading is for all
		service.close(id);
		assertEquals(NetworkService.FORBIDDEN_ROLE, await(service.submit(id, late)).code(), "known again after it was unloaded");

		assertAccepted(await(service.setOnlyOwnerEdits(id, false)));
		assertAccepted(await(service.submit(id, late)));
		assertEquals(List.of("link:b", "true true", ana, Ownership.OPERATOR, "true false", "link:b"), order);
		assertEquals(NetworkService.UNKNOWN_NETWORK, await(service.setOnlyOwnerEdits(service.create(), true)).code(), "no account owns it");
	}

	/** rename_network (#1262) is an edit: it gets a version in the log, and a new service on the same log shows the new name. */
	@Test
	void aRenameIsLoggedAndSurvivesAReplay() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, 64);
		String id = service.create();
		buildRain(service, id);
		assertAccepted(edit(service, id, "rename_network", "{\"name\":\"  Rede do jardim \"}"));
		assertEquals(5, service.version(id));
		assertEquals("rename_network", log.read(id, 0).get(4).action());
		assertEquals("Rede do jardim", read(service, id, "describe_network", null).result().getJSONObject("data").getString("name"));
		// a blank name is refused and logs nothing
		assertTrue(edit(service, id, "rename_network", "{\"name\":\"   \"}").status() == OpResult.Status.REJECTED);
		assertEquals(5, service.version(id));
		// the start page's list shows the new name, not the one it was created with
		assertEquals("Rede do jardim", service.list(10).stream().filter(n -> n.id().equals(id)).findFirst().orElseThrow().name());
	}

	@Test
	void aResentOpReturnsItsFirstAnswer() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, 64);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Net\"}"));

		Op add = new Op("ana", "add-a", 1, "add_node", json("{\"name\":\"A\",\"states\":[\"a1\",\"a2\"]}"));
		OpResult first = await(service.submit(id, add));
		OpResult again = await(service.submit(id, add));
		assertAccepted(first);
		assertFalse(first.duplicate());
		assertAccepted(again);
		assertTrue(again.duplicate());
		assertEquals(first.version(), again.version());
		assertEquals(2, log.read(id, 0).size());

		// the same client op id from another author is another op (and A exists now)
		OpResult bob = await(service.submit(id,
				new Op("bob", "add-a", 2, "add_node", json("{\"name\":\"A\",\"states\":[\"a1\",\"a2\"]}"))));
		assertEquals(OpResult.Status.REJECTED, bob.status());
		assertEquals("duplicate_name", bob.code());

		// a rejected op resent gets its first answer, even once it would succeed
		Op arc = new Op("ana", "arc", 2, "add_edge", json("{\"from\":\"B\",\"to\":\"A\"}"));
		OpResult refused = await(service.submit(id, arc));
		assertEquals("unknown_node", refused.code());
		assertAccepted(edit(service, id, "add_node", "{\"name\":\"B\",\"states\":[\"b1\",\"b2\"]}"));
		OpResult refusedAgain = await(service.submit(id, arc));
		assertEquals("unknown_node", refusedAgain.code());
		assertTrue(refusedAgain.duplicate());
		assertEquals(3, service.version(id));
	}

	@Test
	void aRejectedOpLeavesNoTrace() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, 64);
		String id = service.create();
		buildRain(service, id);
		JSONObject before = read(service, id, "describe_network", null).result().getJSONObject("data");

		OpResult cycle = edit(service, id, "add_edge", "{\"from\":\"WetGrass\",\"to\":\"Rain\"}");
		assertEquals(OpResult.Status.REJECTED, cycle.status());
		assertEquals("would_create_cycle", cycle.code());
		assertNotNull(cycle.message());
		assertEquals(4, cycle.version());
		assertFalse(cycle.logged());

		assertEquals(4, service.version(id));
		assertEquals(4, log.read(id, 0).size());
		JSONObject after = read(service, id, "describe_network", null).result().getJSONObject("data");
		assertEquals(before.toString(), after.toString());
	}

	@Test
	void malformedOpsAndUnknownNetworksAreRejected() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Net\"}"));

		assertEquals(NetworkService.UNKNOWN_NETWORK, read(service, "no-such-network", "describe_network", null).code());
		assertEquals(NetworkService.INVALID_OP,
				await(service.submit(id, new Op("ana", null, 1, "add_node", json("{\"name\":\"A\",\"states\":[\"x\",\"y\"]}"))))
						.code());
		assertEquals(NetworkService.INVALID_OP,
				await(service.submit(id, new Op("ana", "future", 7, "add_node", json("{\"name\":\"A\",\"states\":[\"x\",\"y\"]}"))))
						.code());
		assertEquals(NetworkService.INVALID_OP, await(service.submit(id, new Op("ana", "none", 1, null, null))).code());
		assertEquals("unknown_action", edit(service, id, "fly", null).code());
		assertEquals(1, service.version(id));
	}

	@Test
	void fileActionsAndSessionUndoAreRefused() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		buildRain(service, id);

		assertEquals(NetworkService.NOT_ALLOWED, edit(service, id, "open_network", "{\"path\":\"/etc/hosts\"}").code());
		assertEquals(NetworkService.NOT_ALLOWED, edit(service, id, "save_network", "{\"path\":\"/tmp/x.net\"}").code());
		assertEquals(NetworkService.NOT_ALLOWED, edit(service, id, "batch",
				"{\"actions\":[{\"action\":\"save_network\",\"args\":{\"path\":\"/tmp/x.net\"}}]}").code());
		// the list as JSON text, which the core's Args may accept (#656), is refused outright
		OpResult asText = edit(service, id, "batch", new JSONObject().put("actions",
				"[{\"action\":\"undo\"}]").toString());
		assertEquals(NetworkService.INVALID_OP, asText.code());
		assertEquals(NetworkService.NOT_ALLOWED, edit(service, id, "undo", null).code());
		assertEquals(NetworkService.NOT_ALLOWED, edit(service, id, "redo", null).code());
		assertEquals(4, service.version(id));
	}

	/** A node is removed after a query: the next one with evidence is right, and not the one for the node's first state (#4464). */
	@Test
	void aQueryAfterRemovingANodeIsRight() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		buildRain(service, id);
		assertAccepted(edit(service, id, "batch", "{\"actions\":["
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Mud\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"WetGrass\",\"to\":\"Mud\"}}]}"));
		assertAccepted(edit(service, id, "set_cpt", "{\"node\":\"Mud\",\"probabilities\":[[0.7,0.3],[0.1,0.9]]}"));
		assertAccepted(read(service, id, "query", "{\"targets\":[\"Rain\"]}"));
		assertAccepted(edit(service, id, "remove_node", "{\"name\":\"Mud\"}"));
		OpResult query = read(service, id, "query", "{\"targets\":[\"Rain\"],\"evidence\":{\"WetGrass\":\"yes\"}}");
		assertAccepted(query);
		// P(Rain = yes | WetGrass = yes) = 0.2 * 0.9 / 0.38
		assertEquals(0.18 / 0.38, posteriors(query).getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
	}

	/** The fence behind the refusals: the service's registry has no refused action, so no batch reaches one (#749). */
	@Test
	void theRegistryHasNoRefusedAction() {
		NetworkService service = service(new InMemoryOpLog(), 64);
		for (String refused : NetworkService.REFUSED) {
			assertNull(service.actions().get(refused), refused);
		}
		assertNotNull(service.actions().get("batch"));
		assertNotNull(service.actions().get("query"));
	}

	/** Ops find nodes by exact name only, so a replay under newer code finds the same nodes (#749). */
	@Test
	void nodesAreFoundByExactNameOnly() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Clinic\"}"));
		assertAccepted(edit(service, id, "add_node",
				"{\"name\":\"L\",\"states\":[\"yes\",\"no\"],\"description\":\"Has lung cancer\"}"));

		assertAccepted(read(service, id, "query", "{\"targets\":[\"L\"]}"));
		assertEquals("unknown_node", read(service, id, "query", "{\"targets\":[\"Has lung cancer\"]}").code());
		assertEquals("unknown_node", read(service, id, "query", "{\"targets\":[\"l\"]}").code());
		assertEquals("unknown_node", await(service.readAt(id, 2, "query", json("{\"targets\":[\"l\"]}"))).code());
	}

	@Test
	void aFullQueueAnswersBusy() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 1);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Net\"}"));

		CountDownLatch running = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		CompletableFuture<Void> blocker = service.runOnExecutor(id, () -> {
			running.countDown();
			try {
				release.await(30, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		assertTrue(running.await(30, TimeUnit.SECONDS));

		CompletableFuture<OpResult> queued = service.submit(id,
				new Op("ana", "queued", 1, "add_node", json("{\"name\":\"A\",\"states\":[\"x\",\"y\"]}")));
		OpResult busy = await(service.submit(id,
				new Op("ana", "too-many", 1, "add_node", json("{\"name\":\"B\",\"states\":[\"x\",\"y\"]}"))));
		assertEquals(OpResult.Status.BUSY, busy.status());
		assertEquals(NetworkService.BUSY, busy.code());

		release.countDown();
		blocker.get(30, TimeUnit.SECONDS);
		assertAccepted(await(queued));
		assertEquals(2, service.version(id));
		// busy is not remembered: the same op goes through once there is room
		assertAccepted(await(service.submit(id,
				new Op("ana", "too-many", 2, "add_node", json("{\"name\":\"B\",\"states\":[\"x\",\"y\"]}")))));
	}

	@Test
	void concurrentEditsGetEveryVersionOnce() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, 1000);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Net\"}"));

		int threads = 8;
		int perThread = 25;
		ExecutorService clients = Executors.newFixedThreadPool(threads);
		List<CompletableFuture<OpResult>> results = new ArrayList<>();
		CountDownLatch start = new CountDownLatch(1);
		List<CompletableFuture<List<CompletableFuture<OpResult>>>> sent = new ArrayList<>();
		for (int t = 0; t < threads; t++) {
			int thread = t;
			sent.add(CompletableFuture.supplyAsync(() -> {
				List<CompletableFuture<OpResult>> mine = new ArrayList<>();
				try {
					start.await();
				} catch (InterruptedException e) {
					throw new IllegalStateException(e);
				}
				for (int i = 0; i < perThread; i++) {
					String name = "N" + thread + "_" + i;
					mine.add(service.submit(id, new Op("client" + thread, name, 1, "add_node",
							json("{\"name\":\"" + name + "\",\"states\":[\"x\",\"y\"]}"))));
				}
				return mine;
			}, clients));
		}
		start.countDown();
		for (CompletableFuture<List<CompletableFuture<OpResult>>> batch : sent) {
			results.addAll(batch.get(60, TimeUnit.SECONDS));
		}
		clients.shutdown();

		Set<Long> versions = new HashSet<>();
		for (CompletableFuture<OpResult> future : results) {
			OpResult result = await(future);
			assertAccepted(result);
			assertTrue(versions.add(result.version()), "version given twice: " + result.version());
		}
		int edits = threads * perThread;
		assertEquals(edits, versions.size());
		for (long v = 2; v <= edits + 1; v++) {
			assertTrue(versions.contains(v), "missing version " + v);
		}
		assertEquals(edits + 1, log.read(id, 0).size());
		assertEquals(edits, read(service, id, "describe_network", null).result().getJSONObject("data")
				.getJSONArray("nodes").length());
	}

	@Test
	void aRestartRebuildsTheNetworkFromTheLog() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService first = service(log, 64);
		String id = first.create();
		buildRain(first, id);
		assertAccepted(edit(first, id, "set_evidence", "{\"evidence\":{\"WetGrass\":\"yes\"}}"));
		JSONArray before = posteriors(read(first, id, "query", null));
		first.shutdown();

		NetworkService second = service(log, 64);
		assertFalse(second.isOpen(id));
		OpResult query = read(second, id, "query", null);
		assertAccepted(query);
		assertEquals(5, query.version());
		assertEquals(before.toString(), posteriors(query).toString());
		// P(Rain = yes | WetGrass = yes) = 0.18 / 0.38
		assertEquals(0.18 / 0.38, posteriors(query).getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);

		// an op acknowledged before the restart is still recognised when resent
		OpRecord logged = log.read(id, 0).get(1);
		OpResult resent = await(second.submit(id, new Op(logged.author(), logged.clientOpId(), 1, logged.action(),
				json(logged.args()))));
		assertTrue(resent.duplicate());
		assertEquals(2, resent.version());
		assertEquals(5, second.version(id));
	}

	@Test
	void theStateHoldsWhatTheOpsBuilt() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		JSONObject empty = await(service.state(id)).result();
		assertEquals(0, empty.getLong("version"));
		assertTrue(empty.isNull("name"));
		assertEquals(0, empty.getJSONArray("nodes").length());

		buildRain(service, id);
		assertAccepted(edit(service, id, "add_node", "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"],\"x\":300,\"y\":40,\"description\":\"Garden sprinkler\"}"));
		assertAccepted(edit(service, id, "set_evidence", "{\"evidence\":{\"WetGrass\":\"yes\"}}"));
		OpResult result = await(service.state(id));
		assertAccepted(result);
		assertFalse(result.logged());
		JSONObject state = result.result();
		assertEquals(6, state.getLong("version"));
		assertEquals(id, state.getString("networkId"));
		assertEquals("Garden", state.getString("name"));

		JSONArray nodes = state.getJSONArray("nodes");
		assertEquals(3, nodes.length());
		JSONObject wet = nodes.getJSONObject(1);
		assertEquals("WetGrass", wet.getString("name"));
		assertEquals("[\"Rain\"]", wet.getJSONArray("parents").toString());
		JSONArray rows = wet.getJSONObject("table").getJSONArray("rows");
		assertEquals(2, rows.length());
		assertEquals("yes", rows.getJSONObject(0).getJSONObject("given").getString("Rain"));
		assertEquals(0.9, rows.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals(0.25, rows.getJSONObject(1).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertFalse(wet.getJSONObject("table").getBoolean("defaultTable"));

		JSONObject sprinkler = nodes.getJSONObject(2);
		assertEquals(300, sprinkler.getDouble("x"), 1e-9);
		assertEquals(40, sprinkler.getDouble("y"), 1e-9);
		assertEquals("Garden sprinkler", sprinkler.getString("description"));
		assertTrue(sprinkler.getJSONObject("table").getBoolean("defaultTable"));

		assertEquals("[{\"from\":\"Rain\",\"to\":\"WetGrass\"}]", state.getJSONArray("edges").toString());
		assertEquals("yes", state.getJSONObject("evidence").get("WetGrass").toString());
		assertFalse(state.has("file"));
		assertEquals(6, service.version(id));
	}

	@Test
	void readAtShowsAnEarlierVersion() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 64);
		String id = service.create();
		buildRain(service, id);

		// at version 3 WetGrass still has its default (copied, uniform) table
		OpResult atThree = await(service.readAt(id, 3, "query", json("{\"targets\":[\"WetGrass\"]}")));
		assertAccepted(atThree);
		assertEquals(3, atThree.version());
		assertEquals(0.5, posteriors(atThree).getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-4);
		OpResult atOne = await(service.readAt(id, 1, "describe_network", null));
		assertEquals(0, atOne.result().getJSONObject("data").getJSONArray("nodes").length());

		assertEquals(NetworkService.INVALID_OP, await(service.readAt(id, 9, "query", null)).code());
		assertEquals(NetworkService.INVALID_OP,
				await(service.readAt(id, 2, "add_node", json("{\"name\":\"X\",\"states\":[\"x\",\"y\"]}"))).code());
		assertEquals(0.38, posteriors(read(service, id, "query", "{\"targets\":[\"WetGrass\"]}")).getJSONObject(0)
				.getJSONArray("probabilities").getDouble(0), 1e-4);
	}

	@Test
	void anOpThatCannotBeLoggedIsTakenBack() throws Exception {
		AtomicBoolean down = new AtomicBoolean();
		InMemoryOpLog store = new InMemoryOpLog();
		OpLog flaky = new OpLog() {
			@Override
			public void create(String networkId, Ownership ownership) {
				store.create(networkId, ownership);
			}

			@Override
			public java.util.Optional<Ownership> ownership(String networkId) {
				return store.ownership(networkId);
			}

			@Override
			public boolean claim(String networkId, Ownership from, java.util.UUID user, boolean evenDeleted) {
				return store.claim(networkId, from, user, evenDeleted);
			}

			@Override
			public List<Entry> listDeleted(Ownership owner, java.time.Instant since, int limit) {
				return store.listDeleted(owner, since, limit);
			}

			@Override
			public List<Entry> listOwned(java.util.UUID user, int limit) {
				return store.listOwned(user, limit);
			}

			@Override
			public List<Entry> listJoined(java.util.UUID user, int limit) {
				return store.listJoined(user, limit);
			}

			@Override
			public boolean exists(String networkId) {
				return store.exists(networkId);
			}

			@Override
			public void append(OpRecord record) {
				if (down.get()) {
					throw new OpLogException("database down");
				}
				store.append(record);
			}

			@Override
			public List<OpRecord> read(String networkId, long afterVersion) {
				return store.read(networkId, afterVersion);
			}

			@Override
			public java.util.Optional<OpRecord> find(String networkId, String author, String clientOpId) {
				return store.find(networkId, author, clientOpId);
			}

			@Override
			public List<OpRecord> findByIds(String networkId, java.util.Collection<String> clientOpIds) {
				return store.findByIds(networkId, clientOpIds);
			}

			@Override
			public long latestVersion(String networkId) {
				return store.latestVersion(networkId);
			}

			@Override
			public long count() {
				return store.count();
			}

			@Override
			public long storedBytes() {
				return store.storedBytes();
			}

			@Override
			public boolean delete(String networkId) {
				return store.delete(networkId);
			}

			@Override
			public boolean purgeDeletedBefore(String networkId, java.time.Instant cutoff) {
				return store.purgeDeletedBefore(networkId, cutoff);
			}

			@Override
			public boolean markDeleted(String networkId, java.time.Instant at) {
				return store.markDeleted(networkId, at);
			}

			@Override
			public boolean restore(String networkId, java.time.Instant at) {
				return store.restore(networkId, at);
			}

			@Override
			public List<Entry> listOwnedByGuest(String principal, int limit) {
				return store.listOwnedByGuest(principal, limit);
			}

			@Override
			public long countOwned(Ownership owner) {
				return store.countOwned(owner);
			}

			@Override
			public List<String> unchangedSince(Ownership.State state, java.time.Instant cutoff) {
				return store.unchangedSince(state, cutoff);
			}

			@Override
			public boolean expire(String networkId, Ownership.State state, java.time.Instant cutoff, java.time.Instant at) {
				return store.expire(networkId, state, cutoff, at);
			}

			@Override
			public java.util.Optional<java.time.Instant> deletedAt(String networkId) {
				return store.deletedAt(networkId);
			}

			@Override
			public List<String> deletedBefore(java.time.Instant cutoff) {
				return store.deletedBefore(cutoff);
			}

			@Override
			public boolean isOnlyOwnerEdits(String networkId) {
				return store.isOnlyOwnerEdits(networkId);
			}

			@Override
			public boolean setOnlyOwnerEdits(String networkId, boolean onlyOwner) {
				return store.setOnlyOwnerEdits(networkId, onlyOwner);
			}

			@Override
			public void setFromGallery(String networkId, String ref) {
				store.setFromGallery(networkId, ref);
			}

			@Override
			public java.util.Optional<String> fromGallery(String networkId) {
				return store.fromGallery(networkId);
			}

			@Override
			public java.util.List<Copy> copies(Ownership owner) {
				return store.copies(owner);
			}

			@Override
			public void keep(String networkId, java.time.Instant at) {
				store.keep(networkId, at);
			}

			@Override
			public void setOwnerHash(String networkId, String hash) {
				store.setOwnerHash(networkId, hash);
			}

			@Override
			public java.util.Optional<String> ownerHash(String networkId) {
				return store.ownerHash(networkId);
			}

			@Override
			public List<Entry> list(int limit) {
				return store.list(limit);
			}

			@Override
			public List<Entry> listLegacy(int limit) {
				return store.listLegacy(limit);
			}
		};
		NetworkService service = service(flaky, 64);
		String id = service.create();
		assertAccepted(edit(service, id, "new_network", "{\"name\":\"Net\"}"));

		down.set(true);
		Op add = new Op("ana", "add-a", 1, "add_node", json("{\"name\":\"A\",\"states\":[\"x\",\"y\"]}"));
		OpResult failed = await(service.submit(id, add));
		assertEquals(NetworkService.NOT_COMMITTED, failed.code());
		assertEquals(1, service.version(id));

		down.set(false);
		assertEquals(0, read(service, id, "describe_network", null).result().getJSONObject("data")
				.getJSONArray("nodes").length());
		// not remembered as rejected: the resend is applied
		OpResult resent = await(service.submit(id, add));
		assertAccepted(resent);
		assertFalse(resent.duplicate());
		assertEquals(2, resent.version());
	}
}
