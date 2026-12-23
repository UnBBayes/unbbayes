package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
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
	/** What the histories covered, so that a change to the mix cannot quietly stop testing it. */
	private int tablesWithSeveralParents;
	private int removals;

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

	/**
	 * Random valid edits: nodes, edges that keep the graph acyclic (an earlier node to a later one), tables for nodes
	 * with any number of parents, evidence, removals of nodes, edges and evidence, colours and positions.
	 */
	private int randomEdits(NetworkService service, String id, Random random, int count) throws Exception {
		List<String> nodes = new ArrayList<>();
		Map<String, List<String>> states = new HashMap<>();
		// each node's parents, in the order the edges were added
		Map<String, List<String>> parents = new HashMap<>();
		Set<String> observed = new TreeSet<>();
		int nodeCounter = 0;
		edit(service, id, "new_network", new JSONObject().put("name", "Prop"));
		int done = 1;
		while (done < count) {
			int pick = random.nextInt(20);
			String node = nodes.isEmpty() ? null : nodes.get(random.nextInt(nodes.size()));
			if (nodes.size() < 2 || pick < 4) {
				String name = "N" + (nodeCounter++);
				states.put(name, random.nextBoolean() ? List.of("a", "b") : List.of("x", "y", "z"));
				edit(service, id, "add_node",
						new JSONObject().put("name", name).put("states", new JSONArray(states.get(name))));
				nodes.add(name);
				parents.put(name, new ArrayList<>());
			} else if (pick < 9) {
				int a = random.nextInt(nodes.size() - 1);
				int b = a + 1 + random.nextInt(nodes.size() - a - 1);
				List<String> of = parents.get(nodes.get(b));
				if (of.contains(nodes.get(a)) || of.size() == 3) {
					continue; // there already, or the table would only get big
				}
				edit(service, id, "add_edge", new JSONObject().put("from", nodes.get(a)).put("to", nodes.get(b)));
				of.add(nodes.get(a));
			} else if (pick < 13) {
				// mostly a node with several parents, when there is one: their order lays out the table
				List<String> several = nodes.stream().filter(n -> parents.get(n).size() > 1).toList();
				if (!several.isEmpty() && random.nextInt(4) > 0) {
					node = several.get(random.nextInt(several.size()));
				}
				int rows = 1;
				for (String parent : parents.get(node)) {
					rows *= states.get(parent).size();
				}
				JSONArray table = new JSONArray();
				for (int row = 0; row < rows; row++) {
					table.put(randomRow(random, states.get(node).size()));
				}
				edit(service, id, "set_cpt", new JSONObject().put("node", node).put("probabilities",
						parents.get(node).isEmpty() ? table.getJSONArray(0) : table));
				if (parents.get(node).size() > 1) {
					tablesWithSeveralParents++;
				}
			} else if (pick < 15) {
				String state = states.get(node).get(random.nextInt(states.get(node).size()));
				edit(service, id, "set_evidence",
						new JSONObject().put("evidence", new JSONObject().put(node, state)));
				observed.add(node);
			} else if (pick == 15 && !observed.isEmpty()) {
				String first = observed.iterator().next();
				edit(service, id, "clear_evidence", new JSONObject().put("nodes", new JSONArray(List.of(first))));
				observed.remove(first);
			} else if (pick == 16 && !parents.get(node).isEmpty()) {
				String parent = parents.get(node).remove(random.nextInt(parents.get(node).size()));
				edit(service, id, "remove_edge", new JSONObject().put("from", parent).put("to", node));
				removals++;
			} else if (pick == 17 && nodes.size() > 3) {
				edit(service, id, "remove_node", new JSONObject().put("name", node));
				nodes.remove(node);
				observed.remove(node);
				parents.remove(node);
				for (List<String> of : parents.values()) {
					of.remove(node);
				}
				removals++;
			} else if (pick == 18) {
				edit(service, id, "set_node_color", new JSONObject().put("name", node).put("color",
						String.format("#%06x", random.nextInt(0x1000000))));
			} else {
				edit(service, id, "move_node",
						new JSONObject().put("name", node).put("x", random.nextInt(500)).put("y", random.nextInt(500)));
			}
			done++;
		}
		return done;
	}

	/** One row of a table: positive hundredths that add up to 1. */
	private static JSONArray randomRow(Random random, int size) {
		JSONArray row = new JSONArray();
		int left = 100;
		for (int i = 0; i < size - 1; i++) {
			int part = 1 + random.nextInt(left - (size - 1 - i));
			row.put(part / 100.0);
			left -= part;
		}
		return row.put(left / 100.0);
	}

	/**
	 * The state with the order of edges and children ignored; parents stay in order, because it fixes the layout of
	 * the node's table. A restart from a snapshot (a .net file) lists a node's children in file order, not in the order the edges were added;
	 * the order carries no meaning, everything else must match exactly.
	 */
	private static String state(NetworkService service, String id) throws Exception {
		JSONObject state = new JSONObject(service.state(id).get(30, TimeUnit.SECONDS).result().toString());
		sorted(state.getJSONArray("edges"), true);
		JSONArray nodes = state.getJSONArray("nodes");
		for (int i = 0; i < nodes.length(); i++) {
			JSONObject node = nodes.getJSONObject(i);
			sorted(node.getJSONArray("children"), false);
		}
		return state.toString();
	}

	private static void sorted(JSONArray array, boolean edges) {
		List<Object> items = new ArrayList<>(array.toList());
		items.sort(java.util.Comparator.comparing(Object::toString));
		for (int i = 0; i < items.size(); i++) {
			array.put(i, edges ? new JSONObject((Map<?, ?>) items.get(i)) : items.get(i));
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
				int count = 3 + random.nextInt(80);
				int ops = randomEdits(writer, id, random, count);
				String label = "seed " + seed + ", every " + every + ", " + ops + " ops";
				String live = state(writer, id);
				assertEquals(ops, writer.version(id), label);
				writer.shutdown();
				// without its snapshot, the restart below would quietly be a second full replay (#2953)
				long due = ops / every * every;
				assertEquals(due, snapshots.latest(id).map(Snapshot::version).orElse(0L), label + ": latest snapshot");

				NetworkService fromSnapshot = service(log, snapshots, every);
				NetworkService fullReplay = service(log, new InMemorySnapshotStore(), 0);
				assertEquals(ops, fromSnapshot.version(id), label);
				assertEquals(ops, fullReplay.version(id), label);
				assertEquals(live, state(fromSnapshot, id), label + ": snapshot restart");
				assertEquals(live, state(fullReplay, id), label + ": full replay");
			}
		}
		assertTrue(tablesWithSeveralParents > 100, "tables with several parents: " + tablesWithSeveralParents);
		assertTrue(removals > 100, "removals: " + removals);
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
					new JSONArray(List.of("p", "q"))));
			assertEquals(ops + 1, second.version(id), "seed " + seed);
		}
	}
}
