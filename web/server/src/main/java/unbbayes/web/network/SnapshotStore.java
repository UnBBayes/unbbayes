package unbbayes.web.network;

import java.util.Optional;

/**
 * Each network's snapshots (design D7). The in-memory {@link InMemorySnapshotStore} is the
 * default; the postgres profile stores them in PostgreSQL. Implementations are thread-safe.
 */
public interface SnapshotStore {

	/**
	 * Stores a snapshot. Saving a second snapshot at the same version keeps the first one: both
	 * describe the same state.
	 *
	 * @throws OpLogException if the network does not exist in the op log (PostgreSQL), or the
	 *                        store cannot be written
	 */
	void save(Snapshot snapshot);

	/** The snapshot with the highest version, if any. */
	Optional<Snapshot> latest(String networkId);

	/** The snapshot with the highest version not above {@code version}, if any. */
	Optional<Snapshot> latestAtOrBefore(String networkId, long version);

	/** Deletes every snapshot of a network (#1261); nothing happens if it has none. */
	void delete(String networkId);
}
