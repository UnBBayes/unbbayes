package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import unbbayes.web.CoreSetup;
import unbbayes.web.limits.Limits;

/**
 * Deleting a network (#1261) and guarding it (#1283): only the owner token deletes or restores, a
 * delete is soft until the purge, an unedited example's copy cannot be deleted, and an op that
 * races a delete gets unknown_network.
 */
class NetworkServiceDeleteTest {

	private final List<NetworkService> services = new CopyOnWriteArrayList<>();

	@AfterEach
	void shutDown() {
		services.forEach(NetworkService::shutdown);
	}

	private NetworkService service(OpLog log, SnapshotStore snapshots, Limits limits) {
		NetworkService service = new NetworkService(log, snapshots, new CoreSetup(), 64, 1, 1000, limits);
		services.add(service);
		return service;
	}

	private static OpResult edit(NetworkService service, String id, String action, String args) throws Exception {
		return service.submit(id, new Op("ana", UUID.randomUUID().toString(), Math.max(service.version(id), 0), action,
				new JSONObject(args.replace('\'', '"')))).get(60, TimeUnit.SECONDS);
	}

	private static String code(Runnable call) {
		return assertThrows(LimitExceededException.class, call::run).getCode();
	}

	@Test
	void onlyTheOwnerDeletesAndRestoresAndTheNetworkComesBackIntact() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService service = service(log, snapshots, Limits.DEFAULTS);
		List<String> heard = new CopyOnWriteArrayList<>();
		service.addDeleteListener(heard::add);
		String id = service.create();
		String token = service.issueOwnerToken(id);
		assertEquals(22, token.length(), "128 bits, base64url");
		assertNotEquals(token, log.ownerHash(id).orElseThrow(), "only the hash is kept");
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		assertTrue(edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}").isAccepted());
		long version = service.version(id);

		assertEquals(NetworkService.NOT_OWNER, code(() -> service.delete(id, "10.0.0.1", null)));
		assertEquals(NetworkService.NOT_OWNER, code(() -> service.delete(id, "10.0.0.1", "wrong")));
		assertTrue(log.exists(id), "a refused delete deletes nothing");

		assertTrue(service.delete(id, "10.0.0.1", token));
		assertEquals(List.of(id), heard);
		assertFalse(log.exists(id));
		assertTrue(service.isDeleted(id));
		assertTrue(service.list(50).stream().noneMatch(l -> l.id().equals(id)));
		assertEquals(NetworkService.DELETED_NETWORK, edit(service, id, "describe_network", "{}").code());
		assertEquals(NetworkService.DELETED_NETWORK, code(() -> service.delete(id, null, token)));

		assertEquals(NetworkService.NOT_OWNER, code(() -> service.restore(id, "wrong")));
		assertTrue(service.restore(id, token));
		assertEquals(NetworkService.NOT_DELETED, code(() -> service.restore(id, token)));
		assertEquals(version, service.version(id));
		assertTrue(snapshots.latest(id).isPresent(), "snapshots stay through a soft delete");
		OpResult described = edit(service, id, "describe_network", "{}");
		assertTrue(described.result().toString().contains("\"A\""), described.toString());
		assertFalse(service.restore("no-such-network", token));
		assertFalse(service.delete("no-such-network", null, token));
	}

	@Test
	void theAdminTokenMayDeleteANetworkWithoutAnOwner() {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(), Limits.DEFAULTS);
		String old = service.create(); // made before #1283: no owner token
		assertEquals(NetworkService.NOT_OWNER, code(() -> service.delete(old, null, "anything")));
		service.setAdminToken("operator-secret");
		assertTrue(service.delete(old, null, "operator-secret"));
	}

	@Test
	void thePurgeRemovesDeletedNetworksAfterTheRetention() throws Exception {
		InMemoryOpLog log = new InMemoryOpLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		NetworkService service = service(log, snapshots, Limits.DEFAULTS);
		AtomicLong now = new AtomicLong(1_000_000_000L);
		service.setClock(now::get);
		service.setRetention(Duration.ofDays(7));
		String id = service.create();
		String token = service.issueOwnerToken(id);
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		long count = log.count();
		assertTrue(service.delete(id, null, token));
		assertEquals(count, log.count(), "a soft delete still counts against the cap");

		now.addAndGet(Duration.ofDays(6).toMillis());
		service.purgeExpired(now.get());
		assertTrue(service.isDeleted(id), "6 days: still restorable");
		now.addAndGet(Duration.ofDays(2).toMillis());
		service.purgeExpired(now.get());
		assertFalse(service.isDeleted(id));
		assertTrue(log.read(id, 0).isEmpty());
		assertFalse(snapshots.latest(id).isPresent());
		assertEquals(count - 1, log.count());
		assertFalse(service.restore(id, token), "purged: nothing to restore");

		// a retention of zero purges at once
		service.setRetention(Duration.ZERO);
		String now0 = service.create();
		String token0 = service.issueOwnerToken(now0);
		assertTrue(service.delete(now0, null, token0));
		assertFalse(service.isDeleted(now0));
		assertTrue(log.read(now0, 0).isEmpty());
	}

	@Test
	void aRestoreBetweenThePurgesListingAndItsDeleteKeepsTheNetwork() throws Exception {
		InMemoryOpLog store = new InMemoryOpLog();
		InMemorySnapshotStore snapshots = new InMemorySnapshotStore();
		AtomicLong now = new AtomicLong(1_000_000_000L);
		NetworkService[] holder = new NetworkService[1];
		String[] token = new String[1];
		// the restore lands right after the purge listed the network and before it purges it (#1286)
		OpLog racing = (OpLog) Proxy.newProxyInstance(OpLog.class.getClassLoader(), new Class<?>[] { OpLog.class },
				(proxy, method, args) -> {
					Object answer;
					try {
						answer = method.invoke(store, args);
					} catch (InvocationTargetException e) {
						throw e.getCause();
					}
					if (method.getName().equals("deletedBefore")) {
						for (Object id : (List<?>) answer) {
							assertTrue(holder[0].restore((String) id, token[0]));
						}
					}
					return answer;
				});
		NetworkService service = service(racing, snapshots, Limits.DEFAULTS);
		holder[0] = service;
		service.setClock(now::get);
		service.setRetention(Duration.ofDays(7));
		String id = service.create();
		token[0] = service.issueOwnerToken(id);
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		assertTrue(edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}").isAccepted());
		long version = service.version(id);
		assertTrue(service.delete(id, null, token[0]));

		now.addAndGet(Duration.ofDays(8).toMillis());
		service.purgeExpired(now.get());

		assertTrue(service.exists(id), "restored, so not purged");
		assertEquals(version, service.version(id));
		assertTrue(snapshots.latest(id).isPresent(), "its snapshots stay too");
		assertTrue(edit(service, id, "describe_network", "{}").isAccepted());
	}

	@Test
	void anUneditedExampleCopyCannotBeDeletedButAnEditedOneCan() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(), Limits.DEFAULTS);
		byte[] net = "net { }\nnode A { states = (\"y\" \"n\"); }\npotential (A) { data = (0.5 0.5); }\n".getBytes();
		OpResult imported = service.importNetwork("ana", "asia.net", net, null, "asia").get(60, TimeUnit.SECONDS);
		assertTrue(imported.isAccepted(), imported.toString());
		String id = imported.networkId();
		String token = service.issueOwnerToken(id);
		assertEquals(NetworkService.EXAMPLE_COPY, code(() -> service.delete(id, null, token)));
		assertTrue(edit(service, id, "add_node", "{'name': 'B', 'states': ['y', 'n']}").isAccepted());
		assertTrue(service.delete(id, null, token), "edited: it is the editor's own now");

		// an ordinary import at version 1 can be deleted
		OpResult file = service.importNetwork("ana", "mine.net", net, null, null).get(60, TimeUnit.SECONDS);
		assertTrue(service.delete(file.networkId(), null, service.issueOwnerToken(file.networkId())));
		assertTrue(Base64.getUrlDecoder().decode(token).length == 16);
	}

	@Test
	void anExampleCopyStaysUndeletableWhileUneditedAndEachOpenIsItsOwnCopy() throws Exception {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(), Limits.DEFAULTS);
		byte[] net = "net { }\nnode A { states = (\"y\" \"n\"); }\npotential (A) { data = (0.5 0.5); }\n".getBytes();
		OpResult first = service.importNetwork("ana", "asia.net", net, null, "asia").get(60, TimeUnit.SECONDS);
		assertTrue(first.logged());
		String token = service.issueOwnerToken(first.networkId());

		// opening the example again is a copy of its own (#1879); its maker still cannot delete it unedited (#1283)
		OpResult again = service.importNetwork("bob", "asia.net", net, null, "asia").get(60, TimeUnit.SECONDS);
		assertTrue(again.logged());
		assertNotEquals(first.networkId(), again.networkId());
		assertEquals(NetworkService.EXAMPLE_COPY, code(() -> service.delete(first.networkId(), null, token)));

		// a copy deleted by the server (or with the admin token) is gone; the other visitor's copy is untouched
		assertTrue(service.delete(first.networkId()));
		assertTrue(service.isDeleted(first.networkId()));
		assertFalse(service.isDeleted(again.networkId()));
	}

	@Test
	void anOpThatRacesADeleteGetsUnknownOrDeletedNetwork() throws Exception {
		InMemoryOpLog store = new InMemoryOpLog();
		AtomicBoolean deleteFirst = new AtomicBoolean();
		// a log on which the delete lands just before the op is logged: in PostgreSQL the insert then
		// finds no live network row; here it fails the same way
		OpLog racing = (OpLog) Proxy.newProxyInstance(OpLog.class.getClassLoader(), new Class<?>[] { OpLog.class },
				(proxy, method, args) -> {
					if (method.getName().equals("append") && deleteFirst.getAndSet(false)) {
						store.delete(((OpRecord) args[0]).networkId());
					}
					try {
						return method.invoke(store, args);
					} catch (InvocationTargetException e) {
						throw e.getCause();
					}
				});
		NetworkService service = service(racing, new InMemorySnapshotStore(), Limits.DEFAULTS);
		String id = service.create();
		assertTrue(edit(service, id, "new_network", "{'name': 'N'}").isAccepted());
		deleteFirst.set(true);
		OpResult raced = edit(service, id, "add_node", "{'name': 'A', 'states': ['y', 'n']}");
		assertEquals(NetworkService.UNKNOWN_NETWORK, raced.code(), raced.toString());
	}

	@Test
	void deletesCanBeTurnedOffAndAreRateLimitedPerClient() {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(),
				Limits.DEFAULTS.withCreatePerMinute(1));
		String a = service.create();
		String b = service.create();
		String ta = service.issueOwnerToken(a);
		String tb = service.issueOwnerToken(b);
		assertTrue(service.delete(a, "10.0.0.1", ta));
		assertEquals(NetworkService.RATE_LIMITED, code(() -> service.delete(b, "10.0.0.1", tb)));
		assertTrue(service.delete(b, "10.0.0.2", tb), "another client has its own budget");

		String c = service.create();
		service.setAllowDelete(false);
		assertFalse(service.isDeleteAllowed());
		assertEquals(NetworkService.DELETES_DISABLED, code(() -> service.delete(c, null, service.issueOwnerToken(c))));
		assertTrue(service.exists(c));
	}

	/** {@code with-sign-in} is what a public server says once and for all (#3434). */
	@Test
	void deletesCanFollowSignIn() {
		NetworkService service = service(new InMemoryOpLog(), new InMemorySnapshotStore(), Limits.DEFAULTS);
		for (String mode : List.of("off", "on")) {
			service.setAllowDelete(" With-Sign-In ", mode);
			assertEquals("on".equals(mode), service.isDeleteAllowed());
			service.setAllowDelete("true", mode);
			assertTrue(service.isDeleteAllowed());
			service.setAllowDelete("false", mode);
			assertFalse(service.isDeleteAllowed());
			assertThrows(IllegalArgumentException.class, () -> service.setAllowDelete("with-signin", mode), "a typo stops the server");
		}
	}
}
