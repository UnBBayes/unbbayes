package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.IntStream;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;

import unbbayes.web.CoreSetup;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.limits.Limits;

/**
 * What a guest and an account may have (#1348), through the real action layer, so a change in its words for "too large"
 * fails here.
 */
class GuestLimitsTest {

	private static final Ownership GUEST = Ownership.ofGuest("aa11");
	private static final Ownership USER = Ownership.ofUser(UUID.randomUUID());
	private static final long DAY = Duration.ofDays(1).toMillis();

	private final InMemoryOpLog log = new InMemoryOpLog();
	private final AtomicLong now = new AtomicLong(System.currentTimeMillis());
	private NetworkService service = service(limits(3, 4, 1_000_000, 100_000, 100));

	private static AccountLimits limits(int networks, int nodes, long cells, int importBytes, int perMinute) {
		return new AccountLimits(new AccountLimits.Guest(networks, nodes, cells, importBytes, perMinute, 5, 20,
				Duration.ofDays(7)), 5);
	}

	/** Another server on the same log. */
	private NetworkService service(AccountLimits accounts) {
		NetworkService ret = new NetworkService(log, new InMemorySnapshotStore(), new CoreSetup(), 64, 0, 1000,
				Limits.DEFAULTS.withCreatePerMinute(6));
		ret.setAccountLimits(accounts);
		ret.setClock(now::get);
		return ret;
	}

	private void restart(AccountLimits accounts) {
		service.shutdown();
		service = service(accounts);
	}

	@AfterEach
	void shutDown() {
		service.shutdown();
	}

	private static OpResult await(CompletableFuture<OpResult> future) throws Exception {
		return future.get(60, TimeUnit.SECONDS);
	}

	private OpResult run(String id, String action, String args) throws Exception {
		return await(service.submit(id, new Op("ana", UUID.randomUUID().toString(), service.version(id), action,
				new JSONObject(args.replace('\'', '"')))));
	}

	/** A network with this many nodes that have five states each. */
	private String network(Ownership owner, int nodes) throws Exception {
		String id = service.create(null, owner);
		assertTrue(run(id, "new_network", "{'name': 'N'}").isAccepted());
		for (int i = 0; i < nodes; i++) {
			assertTrue(node(id, "P" + i).isAccepted());
		}
		return id;
	}

	private OpResult node(String id, String name) throws Exception {
		return run(id, "add_node", "{'name': '" + name + "', 'states': ['a','b','c','d','e']}");
	}

	private static void assertMet(GuestLimit limit, OpResult result) {
		assertEquals(OpResult.Status.REJECTED, result.status());
		assertEquals(NetworkService.LOGIN_REQUIRED, result.code(), result.message());
		assertEquals(limit, result.guestLimit());
		assertEquals(limit.wire(), result.toJSON().getJSONObject("error").getString("guestLimit"));
		assertTrue(result.hint().startsWith("Sign in"), result.hint());
	}

	private static void assertMet(GuestLimit limit, Executable refused) {
		LimitExceededException e = assertThrows(LimitExceededException.class, refused);
		assertEquals(NetworkService.LOGIN_REQUIRED, e.getCode(), e.getMessage());
		assertEquals(limit, e.getGuestLimit());
		assertTrue(e.getHint().startsWith("Sign in"), e.getHint());
	}

	private static String code(Executable refused) {
		LimitExceededException e = assertThrows(LimitExceededException.class, refused);
		assertNull(e.getGuestLimit());
		return e.getCode();
	}

	@Test
	void aGuestsNetworkHasSoManyNodes() throws Exception {
		String id = network(GUEST, 4);
		long version = service.version(id);
		assertMet(GuestLimit.NODES, node(id, "OneTooMany"));
		assertMet(GuestLimit.NODES, run(id, "batch",
				"{'actions': [{'action': 'add_node', 'args': {'name': 'X', 'states': ['a','b']}}]}"));
		assertEquals(version, service.version(id), "nothing was logged");
		// nothing was left behind, and there is room again after a removal
		assertTrue(run(id, "remove_node", "{'name': 'P0'}").isAccepted());
		assertTrue(node(id, "Another").isAccepted());
		// not a limit: an ordinary mistake keeps its own code
		assertNull(run(id, "remove_node", "{'name': 'nobody'}").guestLimit());
	}

	@Test
	void anAccountsAndALegacyNetworkHaveTheServersOwnSize() throws Exception {
		for (Ownership owner : new Ownership[] { USER, Ownership.LEGACY, Ownership.TOKEN_ONLY }) {
			network(owner, 6);
		}
	}

	@Test
	void aGuestCompilesSoMuch() throws Exception {
		restart(limits(3, 50, 100, 100_000, 100));
		for (Ownership owner : new Ownership[] { GUEST, USER }) {
			String id = network(owner, 3);
			assertTrue(node(id, "C").isAccepted());
			for (int i = 0; i < 3; i++) {
				assertTrue(run(id, "add_edge", "{'from': 'P" + i + "', 'to': 'C'}").isAccepted()); // 625 cells
			}
			OpResult compiled = run(id, "compile", "{}");
			OpResult queried = run(id, "query", "{'targets': ['C']}");
			OpResult earlier = await(service.readAt(id, service.version(id), "query", new JSONObject("{\"targets\":[\"C\"]}")));
			if (owner == GUEST) {
				assertMet(GuestLimit.COMPILE, compiled);
				assertMet(GuestLimit.COMPILE, queried);
				assertMet(GuestLimit.COMPILE, earlier);
			} else {
				assertTrue(compiled.isAccepted() && queried.isAccepted() && earlier.isAccepted());
			}
		}
	}

	@Test
	void aGuestKeepsSoManyNetworks() throws Exception {
		String first = service.create(null, GUEST);
		service.create(null, GUEST);
		service.create(null, GUEST);
		assertMet(GuestLimit.NETWORKS, () -> service.create(null, GUEST));
		assertMet(GuestLimit.NETWORKS,
				() -> service.importNetwork("ana", "a.net", NetworkServiceLimitTest.chain(2), null, null, GUEST));
		assertEquals(3, service.guestNetworkCount("aa11"));
		assertEquals(3, service.listOwnedByGuest("aa11", 10).size());
		service.create(null, Ownership.ofGuest("bb22")); // another guest has their own

		// a deleted one makes room, and comes back only if there is room
		assertTrue(log.markDeleted(first, Instant.ofEpochMilli(now.get())));
		String fourth = service.create(null, GUEST);
		assertMet(GuestLimit.NETWORKS, () -> service.restoreAsOwner(first));
		assertTrue(log.markDeleted(fourth, Instant.ofEpochMilli(now.get())));
		assertTrue(service.restoreAsOwner(first));
	}

	@Test
	void anAccountKeepsSoManyNetworks() {
		for (int i = 0; i < 5; i++) {
			service.create(null, USER);
		}
		assertEquals(NetworkService.NETWORK_LIMIT, code(() -> service.create(null, USER)));
	}

	@Test
	void twoCreationsAtOnceDoNotPassTheLimit() {
		AtomicInteger made = new AtomicInteger();
		IntStream.range(0, 32).parallel().forEach(i -> {
			try {
				service.create(null, GUEST);
				made.incrementAndGet();
			} catch (LimitExceededException e) {
				assertEquals(GuestLimit.NETWORKS, e.getGuestLimit());
			}
		});
		assertEquals(3, made.get());
	}

	@Test
	void aGuestImportsSoMuch() throws Exception {
		assertTrue(await(service.importNetwork("ana", "a.net", NetworkServiceLimitTest.chain(4), null, null, GUEST)).isAccepted());
		assertMet(GuestLimit.NODES,
				() -> service.importNetwork("ana", "a.net", NetworkServiceLimitTest.chain(5), null, null, GUEST));
		byte[] large = new byte[100_001];
		assertMet(GuestLimit.IMPORT, () -> service.importNetwork("ana", "a.net", large, null, null, GUEST));
		assertEquals(1, service.guestNetworkCount("aa11"), "a refused import leaves no network");
		assertTrue(await(service.importNetwork("ana", "a.net", NetworkServiceLimitTest.chain(5), null, null, USER)).isAccepted());
		// an imported network keeps the guest's limits
		String id = service.listOwnedByGuest("aa11", 1).get(0).id();
		assertMet(GuestLimit.NODES, node(id, "OneTooMany"));
	}

	@Test
	void creationRatesAreTheGuestsTheirAddressesAndTheAccounts() {
		restart(limits(100, 50, 1_000_000, 100_000, 2));
		// one guest, however many addresses
		service.create("10.0.0.1", GUEST);
		service.create("10.0.0.2", GUEST);
		assertEquals(NetworkService.RATE_LIMITED, code(() -> service.create("10.0.0.3", GUEST)));
		// one address, however many guests: 6 a minute, one of them used above
		for (int i = 0; i < 5; i++) {
			service.create("10.0.0.1", Ownership.ofGuest("guest" + i));
		}
		assertEquals(NetworkService.RATE_LIMITED, code(() -> service.create("10.0.0.1", Ownership.ofGuest("guest9"))));
		// an account does not share its address's rate
		service.create("10.0.0.1", USER);
	}

	@Test
	void aLowerLimitDoesNotLockAGuestOut() throws Exception {
		String id = network(GUEST, 4);
		restart(limits(3, 2, 1_000_000, 100_000, 100));
		assertTrue(run(id, "describe_network", "{}").isAccepted());
		assertMet(GuestLimit.NODES, node(id, "X"));
		assertTrue(run(id, "remove_node", "{'name': 'P0'}").isAccepted());
	}

	@Test
	void aGuestsNetworkIsDeletedSoLongAfterItsLastEdit() throws Exception {
		String id = network(GUEST, 1);
		String accounts = network(USER, 1);
		AtomicInteger told = new AtomicInteger();
		service.addDeleteListener(deleted -> told.incrementAndGet());
		now.addAndGet(6 * DAY);
		assertEquals(0, service.expireGuestNetworks());
		// an edit at the test's time; the service stamps its own with the real one
		log.append(new OpRecord(id, 3, "ana", "later", 2, "add_node", "{}", "{}", Instant.ofEpochMilli(now.get())));
		now.addAndGet(6 * DAY);
		assertEquals(0, service.expireGuestNetworks(), "kept from its last edit, not from when it was made");
		now.addAndGet(DAY + 1);
		assertEquals(1, service.expireGuestNetworks());
		assertEquals(1, told.get(), "its open editors are told");
		assertTrue(service.isDeleted(id));
		assertFalse(service.isDeleted(accounts));
		assertEquals(0, service.guestNetworkCount("aa11"));

		// a soft delete: the guest can still have it back, for the whole time again
		assertTrue(service.restoreAsOwner(id));
		assertEquals(0, service.expireGuestNetworks());
		now.addAndGet(7 * DAY + 1);
		assertEquals(1, service.expireGuestNetworks());
	}

	/** After the grace period (#1349): a week from its end, and a week from a network's own last change. */
	@Test
	void networksFromBeforeAccountsGoAWeekAfterTheirGracePeriod() throws Exception {
		String id = network(Ownership.LEGACY, 1);
		String accounts = network(USER, 1);
		now.addAndGet(100 * DAY);
		Instant graceEnd = Instant.ofEpochMilli(now.get());
		assertEquals(0, service.expireLegacyNetworks(graceEnd.plusSeconds(1)), "the grace period is not over");
		now.addAndGet(6 * DAY);
		assertEquals(0, service.expireLegacyNetworks(graceEnd));
		// one made or edited meanwhile, with sign-in off for example, has its own week
		log.append(new OpRecord(id, 3, "ana", "later", 2, "add_node", "{}", "{}", Instant.ofEpochMilli(now.get())));
		now.addAndGet(2 * DAY);
		assertEquals(0, service.expireLegacyNetworks(graceEnd));
		now.addAndGet(5 * DAY + 1);
		assertEquals(0, service.expireGuestNetworks(), "it is no guest's");
		assertEquals(1, service.expireLegacyNetworks(graceEnd));
		assertTrue(service.isDeleted(id));
		assertFalse(service.isDeleted(accounts));
	}
}
