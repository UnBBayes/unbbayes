package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;
import unbbayes.web.rest.ErrorCodes;

/**
 * Soft evidence on several nodes is fitted in rounds, and nothing outside can stop that. So a client's action stops by itself
 * after a time limit, and the network's next request is answered (#3886). Rebuilding a network has no limit.
 */
class NetworkServiceSoftEvidenceLimitTest {

	/** No calculation is this fast, so every fit is stopped. */
	private static final Duration VERY_SHORT = Duration.ofNanos(1);
	private static final String BOTH = "{'evidence': {'A': {'soft': [0.3, 0.7]}, 'B': {'soft': [0.6, 0.4]}}}";

	private final InMemoryOpLog log = new InMemoryOpLog();
	private final InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
	private final List<NetworkService> services = new ArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	/** Another service on the same log, as after a restart. */
	private NetworkService service(int snapshotEvery) {
		NetworkService service = new NetworkService(log, snapshots, new CoreSetup(), 64, snapshotEvery);
		services.add(service);
		return service;
	}

	private static OpResult run(NetworkService service, String id, String action, String args) throws Exception {
		return service.submit(id, new Op("ana", UUID.randomUUID().toString(), service.version(id), action,
				new JSONObject(args.replace('\'', '"')))).get(60, TimeUnit.SECONDS);
	}

	private static JSONObject ok(NetworkService service, String id, String action, String args) throws Exception {
		OpResult result = run(service, id, action, args);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result.result().getJSONObject("data");
	}

	/** A -> B, without evidence: three versions. */
	private static String network(NetworkService service) throws Exception {
		String id = service.create();
		ok(service, id, "new_network", "{'name': 'N'}");
		ok(service, id, "batch", "{'actions': [{'action': 'add_node', 'args': {'name': 'A', 'states': ['y', 'n']}},"
				+ "{'action': 'add_node', 'args': {'name': 'B', 'states': ['y', 'n']}},"
				+ "{'action': 'add_edge', 'args': {'from': 'A', 'to': 'B'}}]}");
		ok(service, id, "set_cpt", "{'node': 'B', 'probabilities': [[0.9, 0.1], [0.2, 0.8]]}");
		return id;
	}

	@Test
	void theNextRequestIsAnsweredAfterACallOverTheLimit() throws Exception {
		NetworkService service = service(0);
		String id = network(service);
		ok(service, id, "compile", "{}"); // so that no answer says it was compiled for it
		String before = ok(service, id, "query", "{}").toString();
		long version = service.version(id);
		service.setSoftEvidenceLimit(VERY_SHORT);

		for (String action : List.of("set_evidence", "query")) {
			OpResult refused = run(service, id, action, BOTH);
			assertEquals(OpResult.Status.REJECTED, refused.status(), action);
			assertEquals(ErrorCodes.TIMEOUT, refused.code(), action);
			assertEquals(504, ErrorCodes.status(refused.code()).value());
			assertEquals(before, ok(service, id, "query", "{}").toString(), "the next request, after " + action);
		}
		assertEquals(version, service.version(id), "a refused call is no version");
	}

	/** The limit must not stop a restart: a network whose evidence was accepted once always loads. */
	@Test
	void aNetworkLoadsWithoutTheLimit() throws Exception {
		for (int snapshotEvery : new int[] { 0, 1 }) { // from its log, and from a snapshot
			NetworkService first = service(snapshotEvery);
			String id = network(first);
			ok(first, id, "set_evidence", BOTH);
			String answer = ok(first, id, "query", "{}").toString();
			assertEquals(snapshotEvery == 1, snapshots.latest(id).isPresent());

			NetworkService restarted = service(snapshotEvery);
			restarted.setSoftEvidenceLimit(VERY_SHORT);
			assertEquals(2, ok(restarted, id, "describe_network", "{}").getJSONObject("evidence").length());
			assertEquals(ErrorCodes.TIMEOUT, run(restarted, id, "query", "{}").code(), "a client's question has the limit");
			restarted.setSoftEvidenceLimit(Duration.ZERO);
			assertEquals(answer, ok(restarted, id, "query", "{}").toString());
		}
	}
}
