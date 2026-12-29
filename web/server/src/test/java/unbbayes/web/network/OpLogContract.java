package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;

/**
 * The rules every {@link OpLog} keeps (issue #746). Each implementation's test extends this, so
 * the PostgreSQL log is held to exactly what the in-memory log does.
 */
public abstract class OpLogContract {

	/** The log under test; it may hold other tests' networks, so each test uses fresh ids. */
	protected abstract OpLog log();

	protected static String newId() {
		return "net-" + UUID.randomUUID();
	}

	protected static OpRecord op(String network, long version, String author, String clientOpId) {
		return new OpRecord(network, version, author, clientOpId, version - 1, "add_node",
				"{\"name\":\"N" + version + "\",\"states\":[\"a\",\"b\"]}", "{\"ok\":true}",
				Instant.now().truncatedTo(ChronoUnit.MICROS));
	}

	@Test
	void aNewNetworkExistsAtVersionZero() {
		String id = newId();
		assertFalse(log().exists(id));
		log().create(id);
		assertTrue(log().exists(id));
		assertEquals(0, log().latestVersion(id));
		assertEquals(List.of(), log().read(id, 0));
	}

	/** An account a network can belong to; a database needs its row. */
	protected UUID newUser() {
		return UUID.randomUUID();
	}

	@Test
	void anOwnerIsKeptFromTheStartAndWhileDeleted() {
		UUID ana = newUser();
		for (Ownership ownership : List.of(Ownership.LEGACY, Ownership.TOKEN_ONLY, Ownership.ofUser(ana),
				Ownership.ofGuest("ab12"))) {
			String id = newId();
			assertTrue(log().ownership(id).isEmpty());
			log().create(id, ownership);
			assertEquals(ownership, log().ownership(id).orElseThrow());
			log().markDeleted(id, Instant.now());
			assertEquals(ownership, log().ownership(id).orElseThrow());
		}
		String plain = newId();
		log().create(plain);
		assertEquals(Ownership.LEGACY, log().ownership(plain).orElseThrow());
	}

	@Test
	void aClaimMovesANetworkOnceAndDropsItsOwnerToken() {
		UUID ana = newUser();
		UUID bia = newUser();
		for (Ownership from : List.of(Ownership.LEGACY, Ownership.TOKEN_ONLY, Ownership.ofGuest("ab12"))) {
			String id = newId();
			log().create(id, from);
			log().setOwnerHash(id, "hash");
			assertFalse(log().claim(id, Ownership.ofGuest("other"), ana, false), "it is not theirs to give");
			assertTrue(log().claim(id, from, ana, false));
			assertEquals(Ownership.ofUser(ana), log().ownership(id).orElseThrow());
			assertTrue(log().ownerHash(id).isEmpty());
			assertFalse(log().claim(id, from, bia, false), "too late");
			assertEquals(Ownership.ofUser(ana), log().ownership(id).orElseThrow());
		}
		String deleted = newId();
		log().create(deleted);
		log().markDeleted(deleted, Instant.now());
		assertFalse(log().claim(deleted, Ownership.LEGACY, ana, false));
		assertFalse(log().claim(newId(), Ownership.LEGACY, ana, false));
	}

	@Test
	void listOwnedHasOnlyThatAccountsLiveNetworksLatestChangeFirst() {
		UUID ana = newUser();
		UUID bia = newUser();
		String first = newId();
		String second = newId();
		String deleted = newId();
		for (String id : List.of(first, second, deleted)) {
			log().create(id, Ownership.ofUser(ana));
		}
		log().create(newId(), Ownership.ofUser(bia));
		log().create(newId());
		log().markDeleted(deleted, Instant.now());
		// well ahead: a network's creation is dated by the database, whose clock may differ from this one's
		log().append(new OpRecord(first, 1, "a", "c1", 0, "compile", null, null,
				Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(3600)));
		assertEquals(List.of(first, second), log().listOwned(ana, 10).stream().map(OpLog.Entry::networkId).toList());
		assertEquals(1, log().listOwned(ana, 1).size());
		assertEquals(List.of(), log().listOwned(newUser(), 10));
	}

	/** What a server with sign-in off may list: nothing that was made with it on (#2968). */
	@Test
	void listLegacyLeavesOutEveryOwnedNetwork() {
		String plain = newId();
		String deleted = newId();
		log().create(plain);
		log().create(deleted);
		log().markDeleted(deleted, Instant.now());
		List<String> owned = List.of(newId(), newId(), newId());
		log().create(owned.get(0), Ownership.ofUser(newUser()));
		log().create(owned.get(1), Ownership.ofGuest("0123456789abcdef"));
		log().create(owned.get(2), Ownership.TOKEN_ONLY);
		List<String> listed = log().listLegacy(Integer.MAX_VALUE).stream().map(OpLog.Entry::networkId).toList();
		assertTrue(listed.contains(plain));
		assertTrue(!listed.contains(deleted));
		assertTrue(listed.stream().noneMatch(owned::contains));
		assertEquals(1, log().listLegacy(1).size());
	}

	@Test
	void creatingANetworkTwiceFails() {
		String id = newId();
		log().create(id);
		assertThrows(OpLogException.class, () -> log().create(id));
	}

	@Test
	void appendedOpsReadBackInOrderAndUnchanged() {
		String id = newId();
		log().create(id);
		List<OpRecord> ops = List.of(op(id, 1, "ana", "c1"), op(id, 2, "bia", "c1"), op(id, 3, "ana", "c2"));
		for (OpRecord r : ops) {
			log().append(r);
		}
		assertEquals(3, log().latestVersion(id));
		assertEquals(ops, log().read(id, 0));
		assertEquals(ops.subList(1, 3), log().read(id, 1));
		assertEquals(List.of(), log().read(id, 3));
	}

	@Test
	void nullArgsAndResultAreKept() {
		String id = newId();
		log().create(id);
		OpRecord r = new OpRecord(id, 1, "ana", "c1", 0, "compile", null, null,
				Instant.now().truncatedTo(ChronoUnit.MICROS));
		log().append(r);
		assertEquals(List.of(r), log().read(id, 0));
	}

	@Test
	void findsAnOpByAuthorAndClientOpId() {
		String id = newId();
		log().create(id);
		OpRecord r = op(id, 1, "ana", "c1");
		log().append(r);
		assertEquals(r, log().find(id, "ana", "c1").orElseThrow());
		assertTrue(log().find(id, "bia", "c1").isEmpty());
		assertTrue(log().find(newId(), "ana", "c1").isEmpty());
	}

	/** By id alone, whoever the author is (#3809): in version order, and only in this network. */
	@Test
	void findsOpsByTheirIdsWhoeverMadeThem() {
		String id = newId();
		String other = newId();
		log().create(id);
		log().create(other);
		OpRecord first = op(id, 1, "guest:1", "c1");
		OpRecord second = op(id, 2, "user:7", "c2");
		OpRecord sameId = op(id, 3, "user:7", "c1");
		for (OpRecord r : List.of(first, second, sameId, op(other, 1, "guest:1", "c3"))) {
			log().append(r);
		}
		assertEquals(List.of(first, sameId), log().findByIds(id, List.of("c1")));
		assertEquals(List.of(first, second, sameId), log().findByIds(id, List.of("c2", "c3", "c1")));
		assertEquals(List.of(), log().findByIds(id, List.of("c3")));
		assertEquals(List.of(), log().findByIds(id, List.of()));
		assertEquals(List.of(), log().findByIds(newId(), List.of("c1")));
	}

	@Test
	void refusesAnOpForAnUnknownNetwork() {
		String id = newId();
		assertThrows(OpLogException.class, () -> log().append(op(id, 1, "ana", "c1")));
		assertFalse(log().exists(id));
	}

	@Test
	void refusesAGapOrAnOldVersion() {
		String id = newId();
		log().create(id);
		assertThrows(OpLogException.class, () -> log().append(op(id, 2, "ana", "c1")));
		log().append(op(id, 1, "ana", "c1"));
		assertThrows(OpLogException.class, () -> log().append(op(id, 1, "ana", "c2")));
		assertThrows(OpLogException.class, () -> log().append(op(id, 3, "ana", "c2")));
		assertEquals(1, log().latestVersion(id));
	}

	@Test
	void refusesTheSameClientOpIdOfOneAuthorTwice() {
		String id = newId();
		log().create(id);
		OpRecord first = op(id, 1, "ana", "c1");
		log().append(first);
		assertThrows(OpLogException.class, () -> log().append(op(id, 2, "ana", "c1")));
		assertEquals(List.of(first), log().read(id, 0));
	}

	@Test
	void networksDoNotShareVersionsOrClientOpIds() {
		String a = newId();
		String b = newId();
		log().create(a);
		log().create(b);
		log().append(op(a, 1, "ana", "c1"));
		log().append(op(b, 1, "ana", "c1"));
		assertEquals(1, log().latestVersion(a));
		assertEquals(1, log().latestVersion(b));
	}

	/**
	 * Several writers race for each next version, as two server instances owning one network
	 * would: exactly one append wins each version and the log has no gaps.
	 */
	@Test
	void racingWritersGetOneOpPerVersion() throws Exception {
		String id = newId();
		log().create(id);
		int writers = 4;
		int versions = 25;
		ExecutorService pool = Executors.newFixedThreadPool(writers);
		try {
			List<String> winners = Collections.synchronizedList(new ArrayList<>());
			for (long v = 1; v <= versions; v++) {
				CountDownLatch start = new CountDownLatch(1);
				List<Future<?>> futures = new ArrayList<>();
				for (int w = 0; w < writers; w++) {
					long version = v;
					String author = "writer" + w;
					futures.add(pool.submit(() -> {
						start.await();
						try {
							log().append(op(id, version, author, "c" + version));
							winners.add(author);
						} catch (OpLogException expected) {
							// another writer got this version
						}
						return null;
					}));
				}
				start.countDown();
				for (Future<?> f : futures) {
					f.get(30, TimeUnit.SECONDS);
				}
			}
			assertEquals(versions, winners.size());
			List<OpRecord> ops = log().read(id, 0);
			assertEquals(versions, ops.size());
			for (int i = 0; i < ops.size(); i++) {
				assertEquals(i + 1, ops.get(i).version());
			}
		} finally {
			pool.shutdownNow();
		}
	}

	@Test
	void listsNetworksTheLatestChangeFirstWithTheirFirstOp() {
		String older = newId();
		String newer = newId();
		String empty = newId();
		log().create(older);
		log().create(newer);
		Instant start = Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(3600);
		log().append(new OpRecord(older, 1, "ana", "o1", 0, "new_network", "{\"name\":\"Old\"}", null, start));
		log().append(new OpRecord(newer, 1, "ana", "n1", 0, "new_network", "{\"name\":\"New\"}", null,
				start.plusSeconds(1)));
		log().append(new OpRecord(older, 2, "ana", "o2", 1, "add_node", null, null, start.plusSeconds(2)));
		log().create(empty);

		List<OpLog.Entry> all = log().list(Integer.MAX_VALUE);
		List<String> ours = all.stream().map(OpLog.Entry::networkId)
				.filter(id -> id.equals(older) || id.equals(newer)).toList();
		assertEquals(List.of(older, newer), ours); // older changed last, so it comes first
		OpLog.Entry first = all.stream().filter(e -> e.networkId().equals(older)).findFirst().orElseThrow();
		assertEquals(2, first.version());
		assertEquals(start.plusSeconds(2), first.lastChange());
		assertEquals("{\"name\":\"Old\"}", first.named().args());
		OpLog.Entry none = all.stream().filter(e -> e.networkId().equals(empty)).findFirst().orElseThrow();
		assertEquals(0, none.version());
		assertEquals(null, none.named());
		assertEquals(none.created(), none.lastChange());

		assertEquals(1, log().list(1).size());
		assertEquals(List.of(), log().list(0));
	}

	@Test
	void deletesANetworkWithItsOpsForGood() {
		String id = newId();
		log().create(id);
		long bytesBefore = log().storedBytes();
		log().append(op(id, 1, "ana", "c1"));
		long count = log().count();
		assertTrue(log().delete(id));
		assertFalse(log().exists(id));
		assertEquals(count - 1, log().count());
		assertTrue(log().read(id, 0).isEmpty());
		assertEquals(0, log().latestVersion(id));
		assertTrue(log().storedBytes() <= bytesBefore, "its ops no longer count as stored");
		assertFalse(log().delete(id), "a second delete finds nothing");
		// the id can be used again: nothing of the old network is left
		log().create(id);
		assertEquals(0, log().latestVersion(id));
	}

	@Test
	void theListStillFollowsRenamesAfterADelete() {
		String kept = newId();
		String doomed = newId();
		log().create(kept);
		log().create(doomed);
		Instant start = Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(7300);
		log().append(new OpRecord(kept, 1, "ana", "k1", 0, "new_network", "{\"name\":\"Kept\"}", null, start));
		log().append(new OpRecord(doomed, 1, "ana", "d1", 0, "new_network", "{\"name\":\"Doomed\"}", null,
				start.plusSeconds(1)));
		assertTrue(log().delete(doomed));
		log().append(new OpRecord(kept, 2, "bia", "k2", 1, "rename_network", "{\"name\":\"Renamed\"}", null,
				start.plusSeconds(2)));

		List<OpLog.Entry> listed = log().list(Integer.MAX_VALUE);
		assertTrue(listed.stream().noneMatch(e -> e.networkId().equals(doomed)));
		OpLog.Entry entry = listed.stream().filter(e -> e.networkId().equals(kept)).findFirst().orElseThrow();
		assertEquals(2, entry.version());
		assertEquals("{\"name\":\"Renamed\"}", entry.named().args());
	}

	@Test
	void aSoftDeleteHidesTheNetworkUntilARestoreOrThePurge() {
		String id = newId();
		log().create(id);
		log().append(op(id, 1, "ana", "s1"));
		long count = log().count();
		Instant at = Instant.now().truncatedTo(ChronoUnit.MICROS);

		assertTrue(log().markDeleted(id, at));
		assertFalse(log().markDeleted(id, at), "deleted already");
		assertFalse(log().exists(id));
		assertEquals(at, log().deletedAt(id).orElseThrow());
		assertTrue(log().list(Integer.MAX_VALUE).stream().noneMatch(e -> e.networkId().equals(id)));
		assertEquals(count, log().count(), "still counted until the purge");
		assertThrows(OpLogException.class, () -> log().append(op(id, 2, "ana", "s2")), "no ops while deleted");
		assertTrue(log().deletedBefore(at.plusSeconds(1)).contains(id));
		assertFalse(log().deletedBefore(at).contains(id), "deleted at, not before");

		assertTrue(log().restore(id, Instant.now()));
		assertFalse(log().restore(id, Instant.now()), "not deleted");
		assertTrue(log().exists(id));
		assertTrue(log().deletedAt(id).isEmpty());
		assertEquals(1, log().latestVersion(id), "its ops came back");
		log().append(op(id, 2, "ana", "s2"));

		assertTrue(log().markDeleted(id, at));
		assertTrue(log().delete(id), "the purge");
		assertTrue(log().deletedAt(id).isEmpty());
		assertFalse(log().restore(id, Instant.now()));
		assertFalse(log().markDeleted("no-such-network", at));
	}

	@Test
	void thePurgeTakesOnlyANetworkStillDeletedBeforeTheCutoff() {
		String id = newId();
		log().create(id);
		log().append(op(id, 1, "ana", "s1"));
		Instant at = Instant.now().truncatedTo(ChronoUnit.MICROS);
		assertFalse(log().purgeDeletedBefore(id, at.plusSeconds(1)), "live: never purged");
		assertTrue(log().markDeleted(id, at));
		assertFalse(log().purgeDeletedBefore(id, at), "deleted at the cutoff, not before");
		// restored after the purge listed it (#1286): the purge leaves it alone
		assertTrue(log().restore(id, Instant.now()));
		assertFalse(log().purgeDeletedBefore(id, at.plusSeconds(1)));
		assertTrue(log().exists(id));
		assertEquals(1, log().latestVersion(id));

		assertTrue(log().markDeleted(id, at));
		long count = log().count();
		assertTrue(log().purgeDeletedBefore(id, at.plusSeconds(1)));
		assertEquals(count - 1, log().count());
		assertTrue(log().deletedAt(id).isEmpty());
		assertFalse(log().purgeDeletedBefore(id, at.plusSeconds(1)), "gone already");

		// a far-future cutoff, up to Instant.MAX, means any deleted network (#1286)
		String other = newId();
		log().create(other);
		assertTrue(log().markDeleted(other, at));
		assertTrue(log().purgeDeletedBefore(other, Instant.MAX));
		assertTrue(log().deletedAt(other).isEmpty());
	}

	/** A network of this owner's, last changed then. */
	private String owned(Ownership owner, Instant changed) {
		String id = newId();
		log().create(id, owner);
		OpRecord op = op(id, 1, "ana", "c1");
		log().append(new OpRecord(id, 1, op.author(), op.clientOpId(), 0, op.action(), op.args(), op.result(), changed));
		return id;
	}

	@Test
	void anOwnersDeletedNetworksAreListedTheLastDeletedFirst() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Instant weekAgo = now.minus(7, ChronoUnit.DAYS);
		for (Ownership owner : List.of(Ownership.ofUser(newUser()), Ownership.ofGuest("guest-" + UUID.randomUUID()))) {
			owned(owner, now);
			String last = owned(owner, now.minusSeconds(60));
			String first = owned(owner, now);
			String gone = owned(owner, now);
			log().markDeleted(last, now);
			log().markDeleted(first, weekAgo);
			log().markDeleted(gone, weekAgo.minusSeconds(1));
			List<OpLog.Entry> listed = log().listDeleted(owner, weekAgo, 10);
			assertEquals(List.of(last, first), listed.stream().map(OpLog.Entry::networkId).toList());
			assertEquals(List.of(now, weekAgo), listed.stream().map(OpLog.Entry::deletedAt).toList());
			assertEquals(1, log().listDeleted(owner, weekAgo, 1).size());
		}
		assertEquals(List.of(), log().listDeleted(Ownership.ofUser(newUser()), weekAgo, 10));
		assertThrows(IllegalArgumentException.class, () -> log().listDeleted(Ownership.LEGACY, weekAgo, 10), "strangers' networks");
	}

	@Test
	void anOwnersLiveNetworksAreCountedAndAGuestsAreListed() {
		Ownership guest = Ownership.ofGuest("guest-" + UUID.randomUUID());
		Ownership ana = Ownership.ofUser(newUser());
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		assertEquals(0, log().countOwned(guest));
		String older = owned(guest, now.minusSeconds(60));
		String newer = owned(guest, now);
		String deleted = owned(guest, now);
		log().markDeleted(deleted, now);
		owned(ana, now);
		owned(Ownership.ofGuest("another-" + UUID.randomUUID()), now);
		assertEquals(2, log().countOwned(guest));
		assertEquals(1, log().countOwned(ana));
		assertEquals(List.of(newer, older),
				log().listOwnedByGuest(guest.ownerGuest(), 10).stream().map(OpLog.Entry::networkId).toList());
		assertEquals(1, log().listOwnedByGuest(guest.ownerGuest(), 1).size());
		// nobody's networks are not one owner's
		assertThrows(IllegalArgumentException.class, () -> log().countOwned(Ownership.TOKEN_ONLY));
		assertThrows(IllegalArgumentException.class, () -> log().countOwned(Ownership.LEGACY));
	}

	@Test
	void onlyAGuestsNetworkExpiresAndOnlyWhenNothingChangedIt() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Instant cutoff = now.minus(7, ChronoUnit.DAYS);
		Instant old = cutoff.minusSeconds(1);
		Ownership guest = Ownership.ofGuest("guest-" + UUID.randomUUID());
		String unused = owned(guest, old);
		List<String> kept = new ArrayList<>(List.of(owned(guest, cutoff), owned(Ownership.ofUser(newUser()), old),
				owned(Ownership.TOKEN_ONLY, old), owned(Ownership.LEGACY, old)));
		String empty = newId();
		log().create(empty, guest); // made just now, with no edit yet
		kept.add(empty);

		List<String> due = log().unchangedSince(Ownership.State.GUEST, cutoff);
		assertTrue(due.contains(unused));
		for (String id : kept) {
			assertFalse(due.contains(id));
			assertFalse(log().expire(id, Ownership.State.GUEST, cutoff, now));
			assertTrue(log().exists(id));
		}

		// an edit after it was listed keeps it
		String edited = owned(guest, old);
		assertTrue(log().unchangedSince(Ownership.State.GUEST, cutoff).contains(edited));
		log().append(op(edited, 2, "ana", "c2"));
		assertFalse(log().expire(edited, Ownership.State.GUEST, cutoff, now));

		assertTrue(log().expire(unused, Ownership.State.GUEST, cutoff, now));
		assertEquals(now, log().deletedAt(unused).orElseThrow());
		assertFalse(log().expire(unused, Ownership.State.GUEST, cutoff, now), "deleted already");
		// a guest who restores it has it for the whole time again
		assertTrue(log().restore(unused, now));
		assertFalse(log().unchangedSince(Ownership.State.GUEST, cutoff).contains(unused));
		assertFalse(log().expire(unused, Ownership.State.GUEST, cutoff, now));
		assertTrue(log().unchangedSince(Ownership.State.GUEST, now.plusSeconds(60)).contains(unused), "until that has passed too");
		assertFalse(log().expire("no-such-network", Ownership.State.GUEST, cutoff, now));
	}

	@Test
	void unusedLegacyNetworksExpireApartFromGuests() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Instant cutoff = now.minus(7, ChronoUnit.DAYS);
		Instant old = cutoff.minusSeconds(1);
		String unused = owned(Ownership.LEGACY, old);
		for (String other : List.of(owned(Ownership.LEGACY, cutoff), owned(Ownership.ofGuest("ab12"), old),
				owned(Ownership.TOKEN_ONLY, old), owned(Ownership.ofUser(newUser()), old))) {
			assertFalse(log().unchangedSince(Ownership.State.LEGACY, cutoff).contains(other));
			assertFalse(log().expire(other, Ownership.State.LEGACY, cutoff, now));
		}
		assertTrue(log().unchangedSince(Ownership.State.LEGACY, cutoff).contains(unused));

		// a claim that comes first keeps it
		String claimed = owned(Ownership.LEGACY, old);
		assertTrue(log().claim(claimed, Ownership.LEGACY, newUser(), true));
		assertFalse(log().expire(claimed, Ownership.State.LEGACY, cutoff, now));

		assertTrue(log().expire(unused, Ownership.State.LEGACY, cutoff, now));
		assertEquals(now, log().deletedAt(unused).orElseThrow());
		assertThrows(IllegalArgumentException.class, () -> log().unchangedSince(Ownership.State.PRIVATE, cutoff));
		assertThrows(IllegalArgumentException.class, () -> log().expire(unused, Ownership.State.PRIVATE, cutoff, now));
	}

	@Test
	void aClaimMayRestoreADeletedNetworkUntilThePurge() {
		UUID ana = newUser();
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		String id = owned(Ownership.LEGACY, now);
		log().markDeleted(id, now);
		assertFalse(log().claim(id, Ownership.LEGACY, ana, false));
		assertTrue(log().claim(id, Ownership.LEGACY, ana, true));
		assertTrue(log().exists(id));
		assertEquals(Ownership.ofUser(ana), log().ownership(id).orElseThrow());
		assertFalse(log().purgeDeletedBefore(id, now.plusSeconds(1)), "the purge had listed it");
		String purged = owned(Ownership.LEGACY, now);
		log().markDeleted(purged, now);
		assertTrue(log().purgeDeletedBefore(purged, now.plusSeconds(1)));
		assertFalse(log().claim(purged, Ownership.LEGACY, ana, true));
	}

	/** Guests (#1348) and claims (#1349) together: an account's network has no end, wherever it came from. */
	@Test
	void aGuestsNetworkThatAnAccountClaimedDoesNotExpire() {
		Instant now = Instant.now().truncatedTo(ChronoUnit.MICROS);
		Instant cutoff = now.minus(7, ChronoUnit.DAYS);
		Ownership guest = Ownership.ofGuest("guest-" + UUID.randomUUID());
		Ownership ana = Ownership.ofUser(newUser());
		String id = owned(guest, cutoff.minusSeconds(1));
		// the clean-up has listed it as due when the claim comes in
		assertTrue(log().unchangedSince(Ownership.State.GUEST, cutoff).contains(id));
		assertTrue(log().claim(id, guest, ana.ownerUser(), false));
		assertFalse(log().expire(id, Ownership.State.GUEST, cutoff, now));
		assertFalse(log().unchangedSince(Ownership.State.GUEST, cutoff).contains(id));
		assertTrue(log().exists(id));
		assertEquals(ana, log().ownership(id).orElseThrow());
		assertEquals(0, log().countOwned(guest), "it no longer counts for the guest");
		assertEquals(1, log().countOwned(ana));

		// the other way round: what the clean-up deleted first is not claimed
		String gone = owned(guest, cutoff.minusSeconds(1));
		assertTrue(log().expire(gone, Ownership.State.GUEST, cutoff, now));
		assertFalse(log().claim(gone, guest, ana.ownerUser(), false));
	}

	/** Class mode (#3888). */
	@Test
	void onlyAnAccountsLiveNetworkCanBeForItsOwnerToEditAlone() {
		Ownership ana = Ownership.ofUser(newUser());
		String id = newId();
		log().create(id, ana);
		assertFalse(log().isOnlyOwnerEdits(id));
		assertTrue(log().setOnlyOwnerEdits(id, true));
		assertTrue(log().isOnlyOwnerEdits(id));
		assertTrue(log().listOwned(ana.ownerUser(), 10).getFirst().onlyOwnerEdits());
		assertTrue(log().markDeleted(id, Instant.now()));
		assertFalse(log().setOnlyOwnerEdits(id, false), "a deleted network keeps it");
		assertTrue(log().restore(id, Instant.now()));
		assertTrue(log().isOnlyOwnerEdits(id));
		assertTrue(log().setOnlyOwnerEdits(id, false));
		assertFalse(log().isOnlyOwnerEdits(id));
		for (Ownership nobodys : List.of(Ownership.LEGACY, Ownership.ofGuest("g"), Ownership.TOKEN_ONLY)) {
			String other = newId();
			log().create(other, nobodys);
			assertFalse(log().setOnlyOwnerEdits(other, true), "nobody could switch it off again");
		}
		assertFalse(log().setOnlyOwnerEdits(newId(), true));
		assertFalse(log().isOnlyOwnerEdits(newId()));
	}

	@Test
	void keepsTheOwnerTokensHash() {
		String id = newId();
		log().create(id);
		assertTrue(log().ownerHash(id).isEmpty(), "networks start without an owner");
		log().setOwnerHash(id, "ab12");
		assertEquals("ab12", log().ownerHash(id).orElseThrow());
		assertThrows(OpLogException.class, () -> log().setOwnerHash("no-such-network", "ab12"));
	}

	@Test
	void countsTheNetworks() {
		long before = log().count();
		log().create(newId());
		log().create(newId());
		assertEquals(before + 2, log().count());
	}

	@Test
	void storedBytesGrowWithEveryOp() {
		String id = newId();
		log().create(id);
		long before = log().storedBytes();
		OpRecord first = op(id, 1, "ana", "c1");
		log().append(first);
		long grown = log().storedBytes() - before;
		// a database may answer from a short-lived cache: either the new size, or the old one
		assertTrue(grown == 0 || grown == first.args().length() + first.result().length(), "grew by " + grown);
	}

	@Test
	void listsARenamedNetworkUnderItsLatestRename() {
		String id = newId();
		log().create(id);
		Instant start = Instant.now().truncatedTo(ChronoUnit.MICROS).plusSeconds(7200);
		log().append(new OpRecord(id, 1, "ana", "r1", 0, "new_network", "{\"name\":\"First\"}", null, start));
		log().append(new OpRecord(id, 2, "ana", "r2", 1, "rename_network", "{\"name\":\"Second\"}", null,
				start.plusSeconds(1)));
		log().append(new OpRecord(id, 3, "bia", "r3", 2, "rename_network", "{\"name\":\"Third\"}", null,
				start.plusSeconds(2)));
		log().append(new OpRecord(id, 4, "ana", "r4", 3, "add_node", "{\"name\":\"A\"}", null, start.plusSeconds(3)));

		OpLog.Entry entry = log().list(Integer.MAX_VALUE).stream().filter(e -> e.networkId().equals(id)).findFirst()
				.orElseThrow();
		assertEquals(4, entry.version());
		assertEquals(3, entry.named().version());
		assertEquals("bia", entry.named().author());
		assertEquals("{\"name\":\"Third\"}", entry.named().args());
	}
}
