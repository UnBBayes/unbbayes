package unbbayes.web.network;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Each network's append-only op log (design D7). The in-memory {@link InMemoryOpLog} comes
 * first; PostgreSQL follows (issue #715, slice 3).
 * <p>
 * Implementations are thread-safe. {@link #append} is the commit point: an op is acknowledged
 * to its client only after it returns.
 */
public interface OpLog {

	/**
	 * Registers a new, empty network (version 0).
	 *
	 * @throws OpLogException if it exists already, or the log cannot be written
	 */
	void create(String networkId);

	/** True if the network was created. */
	boolean exists(String networkId);

	/**
	 * Appends an accepted op.
	 *
	 * @throws OpLogException if the network does not exist, if the record's version is not the
	 *                        latest plus one (another writer got there first), if its author
	 *                        and client op id are already logged, or if the log cannot be
	 *                        written. Nothing is appended then.
	 */
	void append(OpRecord record);

	/** The ops after {@code afterVersion}, in version order; empty for an unknown network. */
	List<OpRecord> read(String networkId, long afterVersion);

	/** The logged op with this author and client op id, if any. */
	Optional<OpRecord> find(String networkId, String author, String clientOpId);

	/** The latest version; 0 for a new or unknown network. */
	long latestVersion(String networkId);

	/**
	 * A network as a list shows it (#904): when it was created, its latest version and when that
	 * was logged, and its first op, which names it.
	 *
	 * @param networkId  the network
	 * @param created    when it was created
	 * @param version    its latest version; 0 while empty
	 * @param lastChange when its latest op was logged; {@code created} while empty
	 * @param first      its first op; null while empty
	 */
	record Entry(String networkId, Instant created, long version, Instant lastChange, OpRecord first) {
	}

	/** The networks, the most recently changed first, at most {@code limit} of them. */
	List<Entry> list(int limit);

	/** How many networks exist (#1263: the cap on networks). */
	long count();

	/**
	 * About how many bytes the logged ops take: the text of their arguments and results (#1263: the
	 * cap on storage). A database may answer from a short-lived cache.
	 */
	long storedBytes();

	/**
	 * Deletes a network and every op of it (#1261), and in a database also anything that refers to
	 * it (its snapshots), so the delete never fails on a reference. It cannot be undone.
	 *
	 * @return false if there was no such network
	 */
	boolean delete(String networkId);
}
