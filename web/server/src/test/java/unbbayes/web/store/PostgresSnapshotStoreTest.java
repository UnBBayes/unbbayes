package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.Instant;

import org.junit.jupiter.api.Test;

import unbbayes.web.network.OpLogException;
import unbbayes.web.network.Snapshot;
import unbbayes.web.network.SnapshotStore;
import unbbayes.web.network.SnapshotStoreContract;

/** {@link PostgresSnapshotStore} keeps the snapshot rules on a real PostgreSQL (issue #746). Needs Docker. */
class PostgresSnapshotStoreTest extends SnapshotStoreContract {

	private final PostgresTestDatabase db = PostgresTestDatabase.get();
	private final PostgresSnapshotStore store = new PostgresSnapshotStore(db.jdbc);
	private final PostgresOpLog log = new PostgresOpLog(db.jdbc, db.transactions);

	@Override
	protected SnapshotStore store() {
		return store;
	}

	@Override
	protected void createNetwork(String networkId) {
		log.create(networkId);
	}

	@Test
	void refusesASnapshotOfAnUnknownNetwork() {
		assertThrows(OpLogException.class,
				() -> store.save(new Snapshot("no-such-network", 1, "test", "x", Instant.now())));
	}
}
