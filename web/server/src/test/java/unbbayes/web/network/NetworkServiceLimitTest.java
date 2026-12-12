package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.actions.ActionException;
import unbbayes.actions.NetworkSession;
import unbbayes.web.CoreSetup;

/**
 * The web's node limit (#960): larger than the action layer's default of 200, so the desktop's
 * larger networks open, and the same limit on import, on edits and when a network loads again.
 */
class NetworkServiceLimitTest {

	private final List<NetworkService> services = new ArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(OpLog log, int maxNodes) {
		NetworkService service = new NetworkService(log, new InMemorySnapshotStore(), new CoreSetup(), 64, 0, maxNodes);
		services.add(service);
		return service;
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(60, TimeUnit.SECONDS);
	}

	/** A chain of {@code n} two-state nodes as a Hugin .net file. */
	static byte[] chain(int n) {
		StringBuilder net = new StringBuilder("net\n{\n}\n");
		for (int i = 0; i < n; i++) {
			net.append("node N").append(i).append("\n{\n  states = (\"a\" \"b\");\n  position = (")
					.append(100 + (i % 20) * 200).append(' ').append(100 + (i / 20) * 150).append(");\n}\n");
		}
		net.append("potential ( N0 )\n{\n  data = ( 0.3 0.7 );\n}\n");
		for (int i = 1; i < n; i++) {
			net.append("potential ( N").append(i).append(" | N").append(i - 1)
					.append(" )\n{\n  data = (( 0.9 0.1 ) ( 0.2 0.8 ));\n}\n");
		}
		return net.toString().getBytes(StandardCharsets.UTF_8);
	}

	@Test
	void defaultLimitIsAboveTheActionLayers() {
		assertEquals(1000, NetworkService.DEFAULT_MAX_NODES);
		assertEquals(200, NetworkSession.DEFAULT_MAX_NODES);
	}

	@Test
	void importsEditsAndReloadsANetworkAboveTwoHundredNodes() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		NetworkService service = service(log, NetworkService.DEFAULT_MAX_NODES);
		OpResult imported = await(service.importNetwork("ana", "chain.net", chain(500)));
		assertEquals(OpResult.Status.ACCEPTED, imported.status(), imported.message());
		String id = imported.networkId();

		OpResult added = await(service.submit(id, new Op("ana", "op-1", service.version(id), "add_node",
				new JSONObject().put("name", "Extra").put("states", new org.json.JSONArray().put("y").put("n")))));
		assertEquals(OpResult.Status.ACCEPTED, added.status(), added.message());

		OpResult query = await(service.submit(id, new Op(null, null, 0, "query", new JSONObject().put("targets",
				new org.json.JSONArray().put("N499")))));
		assertEquals(OpResult.Status.ACCEPTED, query.status(), query.message());

		// a new service on the same log loads it again from its ops, under the same limit
		NetworkService again = service(log, NetworkService.DEFAULT_MAX_NODES);
		OpResult state = await(again.state(id));
		assertEquals(OpResult.Status.ACCEPTED, state.status(), state.message());
		assertEquals(501, state.result().getJSONArray("nodes").length());
	}

	@Test
	void theLimitHoldsOnImportAndOnEdits() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), 5);
		OpResult tooMany = await(service.importNetwork("ana", "chain.net", chain(6)));
		assertEquals(OpResult.Status.REJECTED, tooMany.status());
		assertEquals(ActionException.TOO_LARGE, tooMany.code());

		OpResult five = await(service.importNetwork("ana", "chain.net", chain(5)));
		assertEquals(OpResult.Status.ACCEPTED, five.status(), five.message());
		String id = five.networkId();
		OpResult sixth = await(service.submit(id, new Op("ana", "op-1", service.version(id), "add_node",
				new JSONObject().put("name", "Sixth").put("states", new org.json.JSONArray().put("y").put("n")))));
		assertEquals(OpResult.Status.REJECTED, sixth.status());
		assertEquals(ActionException.TOO_LARGE, sixth.code());
	}
}
