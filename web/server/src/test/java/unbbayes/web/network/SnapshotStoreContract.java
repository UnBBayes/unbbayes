package unbbayes.web.network;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import org.junit.jupiter.api.Test;

/** The rules every {@link SnapshotStore} keeps (issue #746). */
public abstract class SnapshotStoreContract {

	protected abstract SnapshotStore store();

	/** Makes the network known where the store needs that (PostgreSQL's foreign key). */
	protected abstract void createNetwork(String networkId);

	private String newNetwork() {
		String id = "net-" + UUID.randomUUID();
		createNetwork(id);
		return id;
	}

	private static Snapshot snapshot(String network, long version, String content) {
		return new Snapshot(network, version, "test", content, Instant.now().truncatedTo(ChronoUnit.MICROS));
	}

	@Test
	void noSnapshotForANewNetwork() {
		String id = newNetwork();
		assertTrue(store().latest(id).isEmpty());
		assertTrue(store().latestAtOrBefore(id, 10).isEmpty());
	}

	@Test
	void latestIsTheHighestVersion() {
		String id = newNetwork();
		Snapshot s0 = snapshot(id, 0, "empty");
		Snapshot s5 = snapshot(id, 5, "five");
		Snapshot s9 = snapshot(id, 9, "nine");
		store().save(s5);
		store().save(s9);
		store().save(s0);
		assertEquals(s9, store().latest(id).orElseThrow());
		assertEquals(s5, store().latestAtOrBefore(id, 8).orElseThrow());
		assertEquals(s5, store().latestAtOrBefore(id, 5).orElseThrow());
		assertEquals(s0, store().latestAtOrBefore(id, 4).orElseThrow());
	}

	@Test
	void aSecondSnapshotAtTheSameVersionKeepsTheFirst() {
		String id = newNetwork();
		Snapshot first = snapshot(id, 3, "first");
		store().save(first);
		store().save(snapshot(id, 3, "second"));
		assertEquals(first, store().latest(id).orElseThrow());
	}

	@Test
	void largeContentIsKept() {
		String id = newNetwork();
		Snapshot big = snapshot(id, 1, "x".repeat(2_000_000) + "ção");
		store().save(big);
		assertEquals(big, store().latest(id).orElseThrow());
	}
}
