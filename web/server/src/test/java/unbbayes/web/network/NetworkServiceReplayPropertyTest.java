package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * Property tests for op-log replay (issue #1338). Many seeded random edit sequences are applied to
 * a network; for every snapshot interval, a restarted service (latest snapshot plus the ops after
 * it) must end in the same state and version as a service that replays the whole log. The seeds are
 * fixed, so a failure names the seed and reproduces.
 */
class NetworkServiceReplayPropertyTest {

	private static final int SEEDS = 25;
	private static final int[] INTERVALS = { 1, 2, 3, 7 };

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

	private OpResult edit(NetworkService service, String id, String action, JSONObject args) throws Exception {
		CompletableFuture<OpResult> future = service
				.submit(id, new Op("ana", "op-" + (++nextOp), service.version(id), action, args));
		OpResult result = future.get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), action + " " + args + ": " + result.toJSON());
		return result;
	}

	/** Random valid edits: nodes, edges that keep the graph acyclic (low index to high), renames, removals. */
	private int randomEdits(NetworkService service, String id, Random random, int count) throws Exception {
		List<String> nodes = new ArrayList<>();
		Set<String> edges = new HashSet<>();
		int nodeCounter = 0;
		edit(service, id, "new_network", new JSONObject().put("name", "Prop"));
		int done = 1;
		while (done < count) {
			int pick = random.nextInt(10);
			if (nodes.size() < 2 || pick < 3) {
				String name = "N" + (nodeCounter++);
				edit(service, id, "add_node", new JSONObject().put("name", name).put("states",
						new org.json.JSONArray(random.nextBoolean() ? List.of("a", "b") : List.of("x", "y", "z"))));
				nodes.add(name);
			} else if (pick < 6) {
				int a = random.nextInt(nodes.size() - 1);
				int b = a + 1 + random.nextInt(nodes.size() - a - 1);
				String key = nodes.get(a) + ">" + nodes.get(b);
				if (!edges.add(key)) {
					continue;
				}
				edit(service, id, "add_edge", new JSONObject().put("from", nodes.get(a)).put("to", nodes.get(b)));
			} else if (pick < 8) {
				String name = nodes.get(random.nextInt(nodes.size()));
				edit(service, id, "set_node_color", new JSONObject().put("name", name).put("color",
						String.format("#%06x", random.nextInt(0x1000000))));
			} else {
				String name = nodes.get(random.nextInt(nodes.size()));
				edit(service, id, "move_node",
						new JSONObject().put("name", name).put("x", random.nextInt(500)).put("y", random.nextInt(500)));
			}
			done++;
		}
		return done;
	}

	/**
	 * The state with the order of edges and children ignored; parents stay in order, because it fixes the layout of the node's table. A restart from a snapshot
	 * (a .net file) lists a node's children in file order, not in the order the edges were added;
	 * the order carries no meaning, everything else must match exactly.
	 */
	private static String state(NetworkService service, String id) throws Exception {
		JSONObject state = new JSONObject(service.state(id).get(30, TimeUnit.SECONDS).result().toString());
		sorted(state.getJSONArray("edges"), true);
		org.json.JSONArray nodes = state.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject node = nodes.getJSONObject(i);
			sorted(node.getJSONArray("children"), false);
		}
		return state.toString();
	}

	private static void sorted(org.json.JSONArray array, boolean edges) {
		List<Object> items = new ArrayList<>(array.toList());
		items.sort(java.util.Comparator.comparing(Object::toString));
		for (int i = 0; i < items.size(); i++) {
			array.put(i, edges ? new JSONObject((java.util.Map<?, ?>) items.get(i)) : items.get(i));
		}
	}

	@Test
	void aRestartFromASnapshotEqualsAFullReplayForManyRandomHistories() throws Exception {
		for (int seed = 0; seed < SEEDS; seed++) {
			for (int every : INTERVALS) {
				InMemoryOpLog log = new InMemoryOpLog();
				InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
				NetworkService writer = service(log, snapshots, every);
				String id = writer.create();
				Random random = new Random(seed);
				int count = 3 + random.nextInt(25);
				int ops = randomEdits(writer, id, random, count);
				String label = "seed " + seed + ", every " + every + ", " + ops + " ops";
				String live = state(writer, id);
				assertEquals(ops, writer.version(id), label);
				writer.shutdown();

				NetworkService fromSnapshot = service(log, snapshots, every);
				NetworkService fullReplay = service(log, new InMemorySnapshotStore(), 0);
				assertEquals(ops, fromSnapshot.version(id), label);
				assertEquals(ops, fullReplay.version(id), label);
				assertEquals(live, state(fromSnapshot, id), label + ": snapshot restart");
				assertEquals(live, state(fullReplay, id), label + ": full replay");
			}
		}
	}

	@Test
	void replayingTwiceGivesTheSameStateAndEditingGoesOnFromTheReplay() throws Exception {
		for (int seed = 100; seed < 100 + SEEDS; seed++) {
			InMemoryOpLog log = new InMemoryOpLog();
			InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
			NetworkService writer = service(log, snapshots, 3);
			String id = writer.create();
			int ops = randomEdits(writer, id, new Random(seed), 12);
			writer.shutdown();

			NetworkService first = service(log, snapshots, 3);
			String once = state(first, id);
			first.shutdown();
			NetworkService second = service(log, snapshots, 3);
			assertEquals(once, state(second, id), "seed " + seed);
			edit(second, id, "add_node", new JSONObject().put("name", "Late").put("states",
					new org.json.JSONArray(List.of("p", "q"))));
			assertEquals(ops + 1, second.version(id), "seed " + seed);
		}
	}
}
