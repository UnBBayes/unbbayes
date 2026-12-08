package unbbayes.web.network;

/** {@link InMemorySnapshotStore} keeps the snapshot rules (issue #746). */
class InMemorySnapshotStoreTest extends SnapshotStoreContract {

	private final InMemorySnapshotStore store = new InMemorySnapshotStore();

	@Override
	protected SnapshotStore store() {
		return store;
	}

	@Override
	protected void createNetwork(String networkId) {
		// the in-memory store needs no network row
	}
}
