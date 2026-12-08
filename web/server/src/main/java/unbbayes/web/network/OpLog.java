package unbbayes.web.network;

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
}
