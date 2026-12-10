package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;

/**
 * Hunt 2026-12-09, web area: replay. Oracle: the network as describe_network showed it right after
 * each accepted op must equal the network replayed at that version (from the log alone, from a
 * snapshot, and after the service closed and reopened the network). Random edits, fixed seeds.
 */
class ReplayHuntTest {

	private NetworkService service;
	private int nextOp;

	@AfterEach
	void shutDown() {
		if (service != null) {
			service.shutdown();
		}
	}

	private OpResult edit(String id, String action, JSONObject args) throws Exception {
		return service.submit(id, new Op("hunt", "op-" + (++nextOp), service.version(id), action, args)).get(60,
				TimeUnit.SECONDS);
	}

	/** describe_network without the fields that belong to the session, not the network. */
	private static String shape(OpResult describe) {
		JSONObject data = new JSONObject(describe.result().getJSONObject("data").toString());
		for (String key : List.of("undo", "redo", "compiled", "file", "dataNotice", "defaultTables", "allTablesSet")) {
			data.remove(key); // the default-table marker is checked by its own test
		}
		data.getJSONArray("nodes").forEach(n -> ((JSONObject) n).remove("defaultTable"));
		// a snapshot (.net) may list nodes and children in another order: cosmetic, compared sorted
		List<String> nodes = new ArrayList<>();
		data.getJSONArray("nodes").forEach(n -> {
			JSONObject node = (JSONObject) n;
			List<String> children = new ArrayList<>();
			node.getJSONArray("children").forEach(c -> children.add(c.toString()));
			java.util.Collections.sort(children);
			node.put("children", new JSONArray(children));
			nodes.add(node.toString());
		});
		java.util.Collections.sort(nodes);
		List<String> edges = new ArrayList<>();
		data.getJSONArray("edges").forEach(e -> edges.add(e.toString()));
		java.util.Collections.sort(edges);
		return nodes + "|" + edges + "|" + data.getString("name") + data.get("evidence");
	}

	private String describeLive(String id) throws Exception {
		return shape(service.submit(id, new Op(null, null, 0, "describe_network", new JSONObject())).get(60,
				TimeUnit.SECONDS));
	}

	private String describeAt(String id, long version) throws Exception {
		OpResult r = service.readAt(id, version, "describe_network", new JSONObject()).get(60, TimeUnit.SECONDS);
		assertTrue(r.isAccepted(), r.toJSON().toString());
		return shape(r);
	}

	private static JSONObject o(String json) {
		return new JSONObject(json);
	}

	private void run(long seed, int snapshotEvery) throws Exception {
		service = new NetworkService(new InMemoryOpLog(), new InMemorySnapshotStore(), new CoreSetup(), 64,
				snapshotEvery);
		String id = service.create();
		assertTrue(edit(id, "new_network", o("{\"name\":\"Hunt\"}")).isAccepted());
		Random random = new Random(seed);
		List<String> live = new ArrayList<>();
		live.add(null); // version 0
		live.add(describeLive(id));
		List<String> names = new ArrayList<>();
		int fresh = 0;
		for (int step = 0; step < 40; step++) {
			JSONObject args;
			String action;
			int pick = names.isEmpty() ? 0 : random.nextInt(8);
			switch (pick) {
			case 0, 1 -> {
				String name = "N" + (fresh++);
				action = "add_node";
				args = new JSONObject().put("name", name).put("states",
						new JSONArray(random.nextBoolean() ? List.of("a", "b") : List.of("a", "b", "c")));
				if (edit(id, action, args).isAccepted()) {
					names.add(name);
					live.add(describeLive(id));
				}
				continue;
			}
			case 2, 3 -> {
				action = "add_edge";
				args = new JSONObject().put("from", names.get(random.nextInt(names.size()))).put("to",
						names.get(random.nextInt(names.size())));
			}
			case 4 -> {
				action = "remove_edge";
				args = new JSONObject().put("from", names.get(random.nextInt(names.size()))).put("to",
						names.get(random.nextInt(names.size())));
			}
			case 5 -> {
				action = "rename_node";
				String from = names.get(random.nextInt(names.size()));
				String to = "R" + (fresh++);
				args = new JSONObject().put("name", from).put("new_name", to);
				if (edit(id, action, args).isAccepted()) {
					names.set(names.indexOf(from), to);
					live.add(describeLive(id));
				}
				continue;
			}
			case 6 -> {
				action = "move_node";
				args = new JSONObject().put("name", names.get(random.nextInt(names.size()))).put("x",
						random.nextInt(500)).put("y", random.nextInt(500));
			}
			default -> {
				action = "remove_node";
				String gone = names.get(random.nextInt(names.size()));
				args = new JSONObject().put("name", gone);
				if (edit(id, action, args).isAccepted()) {
					names.remove(gone);
					live.add(describeLive(id));
				}
				continue;
			}
			}
			if (edit(id, action, args).isAccepted()) {
				live.add(describeLive(id));
			}
		}
		long latest = service.version(id);
		assertEquals(latest + 1, live.size(), "one live description per version");
		// replayed at each version, with snapshots in play
		for (int v = 1; v <= latest; v++) {
			assertEquals(live.get(v), describeAt(id, v), "seed " + seed + ", replay at version " + v + " of " + latest);
		}
		// closed and reopened: loads the latest snapshot then the log
		service.close(id);
		assertEquals(live.get((int) latest), describeLive(id), "seed " + seed + ", after reopening");
	}

	@Test
	void replayEqualsLiveFromTheLogAlone() throws Exception {
		for (long seed = 1; seed <= 5; seed++) {
			run(seed, 0);
		}
	}

	@Test
	void replayEqualsLiveWithSnapshotsEveryFewOps() throws Exception {
		for (long seed = 1; seed <= 5; seed++) {
			run(seed, 3);
		}
	}

	/**
	 * Expected: a node whose table was never set is still reported as a default table
	 * ({@code defaultTables} lists it, {@code allTablesSet} is false, the web inspector shows its
	 * "default table" note) after the network is reloaded from a snapshot, as it is live.
	 * Actual (hunt 2026-12-09): the snapshot does not keep the marker, so after a reload
	 * {@code defaultTables} is empty and {@code allTablesSet} is true.
	 */
	@Test
	@org.junit.jupiter.api.Disabled("#1225")
	void defaultTableMarkerSurvivesASnapshotReload() throws Exception {
		service = new NetworkService(new InMemoryOpLog(), new InMemorySnapshotStore(), new CoreSetup(), 64, 1);
		String id = service.create();
		assertTrue(edit(id, "new_network", o("{\"name\":\"Hunt\"}")).isAccepted());
		assertTrue(edit(id, "add_node", o("{\"name\":\"A\",\"states\":[\"a\",\"b\"]}")).isAccepted());
		JSONObject live = service.submit(id, new Op(null, null, 0, "describe_network", new JSONObject())).get(60,
				TimeUnit.SECONDS).result().getJSONObject("data");
		assertEquals("[\"A\"]", live.getJSONArray("defaultTables").toString());
		service.close(id); // the next op reloads from the latest snapshot
		JSONObject reloaded = service.submit(id, new Op(null, null, 0, "describe_network", new JSONObject())).get(60,
				TimeUnit.SECONDS).result().getJSONObject("data");
		assertEquals("[\"A\"]", reloaded.getJSONArray("defaultTables").toString());
		assertEquals(false, reloaded.getBoolean("allTablesSet"));
	}
}
