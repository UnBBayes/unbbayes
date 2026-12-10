package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;
import unbbayes.web.limits.Limits;

/** Deleting a network (#1261): its log, its snapshots and its open copy go, and listeners hear of it. */
class NetworkServiceDeleteTest {

	private final List<NetworkService> services = new CopyOnWriteArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private static OpResult edit(NetworkService service, String id, String action, String args) throws Exception {
		return service.submit(id, new Op("ana", UUID.randomUUID().toString(), service.version(id), action,
				new JSONObject(args.replace('\'', '"')))).get(60, TimeUnit.SECONDS);
	}

	@Test
	void aDeletedNetworkIsGoneEverywhere() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		// a snapshot after every op, so there is one to delete
		NetworkService service = new NetworkService(log, snapshots, new CoreSetup(), 64, 1, 1000, Limits.DEFAULTS);
		services.add(service);
		List<String> heard = new CopyOnWriteArrayList<>();
		service.addDeleteListener(heard::add);
		String id = service.create();
		String other = service.create();
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		assertTrue(edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}").isAccepted());
		assertTrue(snapshots.latest(id).isPresent());
		assertTrue(service.isOpen(id));
		long count = log.count();

		assertTrue(service.delete(id));
		assertFalse(log.exists(id));
		assertFalse(snapshots.latest(id).isPresent());
		assertFalse(service.isOpen(id));
		assertEquals(count - 1, log.count(), "it no longer counts against the network cap");
		assertEquals(List.of(id), heard);
		assertTrue(service.list(50).stream().noneMatch(listed -> listed.id().equals(id)));
		// an op for it now finds no network
		OpResult after = edit(service, id, "add_node", "{'name': 'B', 'states': ['y', 'n']}");
		assertEquals(NetworkService.UNKNOWN_NETWORK, after.code());
		// the other network is untouched; a second delete and an unknown id answer false
		assertTrue(log.exists(other));
		assertFalse(service.delete(id));
		assertFalse(service.delete("no-such-network"));
		assertFalse(service.delete(null));
		assertEquals(1, heard.size());
	}
}
