package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * {@link NetworkService} with snapshots (issue #746): it takes them every few versions, loads
 * from the latest one plus the later ops, and falls back to the whole log when a snapshot does
 * not load.
 */
class NetworkServiceSnapshotTest {

	/** An op log that remembers from which version each read started. */
	static final class WatchedLog extends InMemoryOpLog {
		final List<Long> readsAfter = new ArrayList<>();

		@Override
		public synchronized List<OpRecord> read(String networkId, long afterVersion) {
			readsAfter.add(afterVersion);
			return super.read(networkId, afterVersion);
		}
	}

	private final List<NetworkService> services = new ArrayList<>();
	private int nextOp;

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(OpLog log, SnapshotStore snapshots, int every) {
		NetworkService service = new NetworkService(log, snapshots, new CoreSetup(), 64, every);
		services.add(service);
		return service;
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(30, TimeUnit.SECONDS);
	}

	private OpResult edit(NetworkService service, String id, String action, String args) throws Exception {
		OpResult result = await(service.submit(id,
				new Op("ana", "op-" + (++nextOp), service.version(id), action, new JSONObject(args))));
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result;
	}

	private static String posteriors(NetworkService service, String id) throws Exception {
		OpResult query = await(service.submit(id,
				new Op(null, null, 0, "query", new JSONObject("{\"targets\":[\"Rain\",\"WetGrass\"]}"))));
		assertTrue(query.isAccepted(), query.toJSON().toString());
		return query.result().getJSONObject("data").getJSONArray("posteriors").toString();
	}

	/** Six versions: Rain -> WetGrass with tables, evidence, then a third node. */
	private void build(NetworkService service, String id) throws Exception {
		edit(service, id, "new_network", "{\"name\":\"Garden\"}");
		edit(service, id, "batch", "{\"actions\":["
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_node\",\"args\":{\"name\":\"WetGrass\",\"states\":[\"yes\",\"no\"]}},"
				+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"Rain\",\"to\":\"WetGrass\"}}]}");
		edit(service, id, "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.2,0.8]}");
		edit(service, id, "set_cpt", "{\"node\":\"WetGrass\",\"probabilities\":[[0.9,0.1],[0.25,0.75]]}");
		edit(service, id, "set_evidence", "{\"evidence\":{\"WetGrass\":\"yes\"}}");
		edit(service, id, "add_node", "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}");
	}

	@Test
	void takesASnapshotEveryFewVersions() throws Exception {
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService service = service(new InMemoryOpLog(), snapshots, 2);
		String id = service.create();
		build(service, id);
		assertEquals(6, snapshots.latest(id).orElseThrow().version());
		assertEquals(4, snapshots.latestAtOrBefore(id, 5).orElseThrow().version());
		assertEquals(2, snapshots.latestAtOrBefore(id, 3).orElseThrow().version());
		assertEquals(NetworkSnapshots.FORMAT, snapshots.latest(id).orElseThrow().format());
	}

	@Test
	void aRestartLoadsTheLatestSnapshotAndTheOpsAfterIt() throws Exception {
		WatchedLog log = new WatchedLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService before = service(log, snapshots, 4);
		String id = before.create();
		build(before, id);
		String expected = posteriors(before, id);
		before.shutdown();

		log.readsAfter.clear();
		NetworkService after = service(log, snapshots, 4);
		assertEquals(expected, posteriors(after, id));
		assertEquals(6, after.version(id));
		assertEquals(List.of(4L), log.readsAfter, "only the ops after the snapshot at 4 are read");
		// and editing goes on from there
		edit(after, id, "add_edge", "{\"from\":\"Sprinkler\",\"to\":\"WetGrass\"}");
		assertEquals(7, after.version(id));
	}

	/** A node colour (#964) is in the state and survives a restart from a snapshot, which is a .net. */
	@Test
	void aNodeColourSurvivesARestartFromASnapshot() throws Exception {
		WatchedLog log = new WatchedLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService before = service(log, snapshots, 2);
		String id = before.create();
		build(before, id);
		edit(before, id, "set_node_color", "{\"name\":\"Rain\",\"color\":\"#336699\"}");
		edit(before, id, "move_node", "{\"name\":\"Rain\",\"x\":10,\"y\":10}");
		assertEquals(8, snapshots.latest(id).orElseThrow().version());
		before.shutdown();

		NetworkService after = service(log, snapshots, 2);
		JSONArray nodes = await(after.state(id)).result().getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject node = nodes.getJSONObject(i);
			assertEquals("Rain".equals(node.getString("name")) ? "#336699" : null, node.optString("color", null),
					node.getString("name"));
		}
	}

	@Test
	void aSnapshotThatDoesNotLoadFallsBackToTheWholeLog() throws Exception {
		WatchedLog log = new WatchedLog();
		InMemorySnapshotStore good = new InMemorySnapshotStore();
		NetworkService before = service(log, good, 0);
		String id = before.create();
		build(before, id);
		String expected = posteriors(before, id);
		before.shutdown();

		InMemorySnapshotStore broken = new InMemorySnapshotStore();
		broken.save(new Snapshot(id, 5, NetworkSnapshots.FORMAT, "{\"net\":\"garbage\"}", Instant.now()));
		log.readsAfter.clear();
		NetworkService after = service(log, broken, 0);
		assertEquals(expected, posteriors(after, id));
		assertEquals(List.of(0L), log.readsAfter);
	}

	@Test
	void anUnknownFormatIsIgnored() throws Exception {
		WatchedLog log = new WatchedLog();
		NetworkService before = service(log, new InMemorySnapshotStore(), 0);
		String id = before.create();
		build(before, id);
		String expected = posteriors(before, id);
		before.shutdown();

		InMemorySnapshotStore other = new InMemorySnapshotStore();
		other.save(new Snapshot(id, 5, "some-future-format/9", "{}", Instant.now()));
		log.readsAfter.clear();
		NetworkService after = service(log, other, 0);
		assertEquals(expected, posteriors(after, id));
		assertEquals(List.of(0L), log.readsAfter);
	}

	@Test
	void aSnapshotStoreThatFailsDoesNotFailTheOp() throws Exception {
		SnapshotStore failing = new SnapshotStore() {
			@Override
			public void save(Snapshot snapshot) {
				throw new OpLogException("database down");
			}

			@Override
			public Optional<Snapshot> latest(String networkId) {
				throw new OpLogException("database down");
			}

			@Override
			public Optional<Snapshot> latestAtOrBefore(String networkId, long version) {
				throw new OpLogException("database down");
			}

			@Override
			public void delete(String networkId) {
				throw new OpLogException("database down");
			}
		};
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, failing, 1);
		String id = service.create();
		build(service, id);
		assertEquals(6, log.latestVersion(id));
		service.close(id);
		posteriors(service, id); // reloads from the whole log
	}

	@Test
	void aReloadFromASnapshotKeepsTheHierarchyAndExplanations() throws Exception {
		WatchedLog log = new WatchedLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService before = service(log, snapshots, 1);
		String id = before.create();
		build(before, id);
		edit(before, id, "set_hierarchy",
				"{\"hierarchy\":[{\"folder\":\"Weather\",\"items\":[\"Rain\"]},\"Sprinkler\"]}");
		edit(before, id, "set_explanation", "{\"name\":\"WetGrass\",\"explanation\":true,\"description\":\"Why\","
				+ "\"phrases\":[{\"node\":\"Rain\",\"type\":\"trigger\",\"phrase\":\"It rained\"}]}");
		JSONObject expected = await(before.state(id)).result();
		assertEquals("[{\"folder\":\"Weather\",\"items\":[\"Rain\"]},\"Sprinkler\"]",
				expected.getJSONArray("hierarchy").toString());
		before.shutdown();

		log.readsAfter.clear();
		NetworkService after = service(log, snapshots, 1);
		JSONObject reloaded = await(after.state(id)).result();
		assertEquals(expected.getJSONArray("hierarchy").toString(), reloaded.getJSONArray("hierarchy").toString());
		assertEquals(expected.getJSONArray("nodes").getJSONObject(1).getJSONObject("explanation").toString(),
				reloaded.getJSONArray("nodes").getJSONObject(1).getJSONObject("explanation").toString());
		assertEquals(List.of(8L), log.readsAfter, "loaded from the snapshot at 8");
	}

	@Test
	void readAtUsesTheSnapshotNotAboveTheVersion() throws Exception {
		WatchedLog log = new WatchedLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService service = service(log, snapshots, 2);
		String id = service.create();
		build(service, id);
		log.readsAfter.clear();
		OpResult at3 = await(service.readAt(id, 3, "describe_network", null));
		assertTrue(at3.isAccepted(), at3.toJSON().toString());
		assertEquals(List.of(2L), log.readsAfter);
		assertEquals(3, at3.version());
	}

	/** A snapshot of the old format cannot say which tables are defaults, so it is skipped: the log is replayed (#1225). */
	@Test
	void aSnapshotOfTheOldFormatIsSkippedAndTheLogIsReplayed() throws Exception {
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService service = service(new InMemoryOpLog(), snapshots, 1);
		String id = service.create();
		edit(service, id, "new_network", "{\"name\":\"Old\"}");
		edit(service, id, "add_node", "{\"name\":\"A\",\"states\":[\"a\",\"b\"]}");
		Snapshot latest = snapshots.latest(id).orElseThrow();
		snapshots.save(new Snapshot(id, latest.version(), "net+evidence/1", latest.content(), Instant.now()));
		service.close(id);
		JSONObject data = service.submit(id, new Op(null, null, 0, "describe_network", new JSONObject()))
				.get(60, java.util.concurrent.TimeUnit.SECONDS).result().getJSONObject("data");
		assertEquals("[\"A\"]", data.getJSONArray("defaultTables").toString());
	}

	/** Two default tables come back in network order after a snapshot reload, not in any other (#1225 review). */
	@Test
	void twoDefaultTablesKeepTheirOrderAfterASnapshotReload() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(), 1);
		String id = service.create();
		edit(service, id, "new_network", "{\"name\":\"Two\"}");
		edit(service, id, "add_node", "{\"name\":\"Zed\",\"states\":[\"a\",\"b\"]}");
		edit(service, id, "add_node", "{\"name\":\"Alpha\",\"states\":[\"a\",\"b\"]}");
		service.close(id);
		JSONObject data = service.submit(id, new Op(null, null, 0, "describe_network", new JSONObject()))
				.get(60, TimeUnit.SECONDS).result().getJSONObject("data");
		assertEquals("[\"Zed\",\"Alpha\"]", data.getJSONArray("defaultTables").toString());
	}
}
