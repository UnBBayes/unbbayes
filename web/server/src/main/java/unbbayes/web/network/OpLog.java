package unbbayes.web.network;

import java.time.Instant;
import java.util.Collection;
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

	/** Registers a new, empty network that anyone with its id may open ({@link Ownership#LEGACY}). */
	default void create(String networkId) {
		create(networkId, Ownership.LEGACY);
	}

	/**
	 * Registers a new, empty network (version 0) with its owner, in one step: there is no moment when it
	 * exists without its owner (#1349).
	 *
	 * @throws OpLogException if it exists already, or the log cannot be written
	 */
	void create(String networkId, Ownership ownership);

	/** Who the network belongs to (#1349), soft-deleted or not; empty if there is no such network. */
	Optional<Ownership> ownership(String networkId);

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

	/**
	 * The logged ops with one of these client op ids, whoever their authors are, in version order (#3809). Two authors can
	 * have used the same id, so there can be more than one for an id.
	 */
	List<OpRecord> findByIds(String networkId, Collection<String> clientOpIds);

	/** The latest version; 0 for a new or unknown network. */
	long latestVersion(String networkId);

	/**
	 * A network as a list shows it (#904): when it was created, its latest version and when that
	 * was logged, and the op that gave it its name now: its latest {@value #RENAME} if it was
	 * renamed (#1262), else its first op (new_network or an import).
	 *
	 * @param networkId  the network
	 * @param created    when it was created
	 * @param version    its latest version; 0 while empty
	 * @param lastChange when its latest op was logged; {@code created} while empty
	 * @param named      the op that named it; null while empty
	 * @param deletedAt  when it was soft-deleted; null for a live network
	 * @param onlyOwnerEdits as {@link #isOnlyOwnerEdits}
	 */
	record Entry(String networkId, Instant created, long version, Instant lastChange, OpRecord named, Instant deletedAt,
			boolean onlyOwnerEdits) {
	}

	/** The action that renames a network (#1262); a list takes the name from the latest one. */
	String RENAME = "rename_network";

	/** The networks, the most recently changed first, at most {@code limit} of them. */
	List<Entry> list(int limit);

	/** As {@link #list(int)}, only the {@link Ownership.State#LEGACY} networks (#2968). */
	List<Entry> listLegacy(int limit);

	/** As {@link #list(int)}, only the networks this account owns (#1349). */
	List<Entry> listOwned(java.util.UUID user, int limit);

	/** As {@link #list(int)}, only the networks of others that this account is a member of (#1349). */
	List<Entry> listJoined(java.util.UUID user, int limit);

	/** As {@link #list(int)}, only the networks this guest owns (#1348). */
	List<Entry> listOwnedByGuest(String principal, int limit);

	/**
	 * This account's or guest's soft-deleted networks (#3434), the most recently deleted first.
	 *
	 * @param owner an ownership with an account or a guest in it
	 * @param since leaves out what was deleted before then
	 */
	List<Entry> listDeleted(Ownership owner, Instant since, int limit);

	/**
	 * How many live networks this account or guest has (#1348); soft-deleted ones do not count.
	 *
	 * @param owner an ownership with an account or a guest in it
	 */
	long countOwned(Ownership owner);

	/**
	 * Whether this network is a student's copy of a homework (#3892), which doesn't count towards what a guest may keep.
	 * Homework needs the database, so a log in memory has none.
	 */
	default boolean isHomeworkCopy(String networkId) {
		return false;
	}

	/** How many networks exist (#1263: the cap on networks). */
	long count();

	/**
	 * About how many bytes the logged ops take: the text of their arguments and results (#1263: the
	 * cap on storage). A database may answer from a short-lived cache.
	 */
	long storedBytes();

	/**
	 * Purges a network and every op of it (#1261, #1283), deleted or not, and in a database also
	 * anything that refers to it (its snapshots), so the purge never fails on a reference. It cannot
	 * be undone: the service calls it only after the recovery window of a soft delete.
	 *
	 * @return false if there was no such network
	 */
	boolean delete(String networkId);

	/**
	 * Purges the network as {@link #delete} does, but only if it is still deleted, and was deleted
	 * before {@code cutoff}, checked in the same step as the purge (#1286). A network restored
	 * after the purge listed it is then left alone.
	 *
	 * @return true if it was purged
	 */
	boolean purgeDeletedBefore(String networkId, Instant cutoff);

	/**
	 * Soft-deletes a network (#1283): from now on {@link #exists} is false, {@link #list} leaves it
	 * out and {@link #append} refuses it, but its ops stay until {@link #delete} purges it, and
	 * {@link #restore} brings it back as it was. It still counts in {@link #count}.
	 *
	 * @return false if there is no such network, or it is deleted already
	 */
	boolean markDeleted(String networkId, Instant at);

	/**
	 * Undoes {@link #markDeleted} (#1283).
	 *
	 * @param at when, which counts as a change for {@link #unchangedSince}
	 * @return false if there is no such network, or it is not deleted
	 */
	boolean restore(String networkId, Instant at);

	/**
	 * The live networks of one kind that nobody has edited or restored since {@code cutoff}.
	 *
	 * @param state {@link Ownership.State#GUEST} for those a guest holds (#1348); one with no guest is not among them:
	 *              only its owner token opens it, and it has no such lifetime. {@link Ownership.State#LEGACY} for those
	 *              from before accounts (#1349)
	 * @throws IllegalArgumentException for {@link Ownership.State#PRIVATE}: an account's networks are never unused
	 */
	List<String> unchangedSince(Ownership.State state, Instant cutoff);

	/**
	 * Soft-deletes a network as {@link #markDeleted} does, but only if it is still one of
	 * {@link #unchangedSince}, checked in the same step: an edit that comes first keeps it, and so does
	 * an account that claims it.
	 *
	 * @return true if it was deleted
	 */
	boolean expire(String networkId, Ownership.State state, Instant cutoff, Instant at);

	/** When the network was soft-deleted (#1283); empty if it is live or does not exist. */
	Optional<Instant> deletedAt(String networkId);

	/** The networks soft-deleted before {@code cutoff}, which the purge removes (#1283). */
	List<String> deletedBefore(Instant cutoff);

	/**
	 * Gives a network to an account and forgets its owner token, in one step and only if it still belongs to
	 * {@code from} (#1349): of two people claiming at once, one gets it.
	 *
	 * @param evenDeleted whether a soft-deleted network may be claimed too, which restores it in the same step
	 * @return false if it was given away, deleted or purged in the meantime
	 */
	boolean claim(String networkId, Ownership from, java.util.UUID user, boolean evenDeleted);

	/** Whether nobody but the owner may edit the network now (#3888); false for an unknown one. */
	boolean isOnlyOwnerEdits(String networkId);

	/**
	 * Switches editing off or on for everybody but the owner (#3888). It stays with the network while that is deleted.
	 *
	 * @return false if there is no such live network, or no account owns it
	 */
	boolean setOnlyOwnerEdits(String networkId, boolean onlyOwner);

	/** Keeps the SHA-256 of a network's owner token (#1283); null clears it. */
	void setOwnerHash(String networkId, String hash);

	/** The SHA-256 of the network's owner token (#1283); empty when it has none (older networks). */
	Optional<String> ownerHash(String networkId);

	/**
	 * A network copied from a gallery model (#1339).
	 *
	 * @param from   the model's version, such as {@code asia@1}
	 * @param shared whether it has share links or members
	 */
	record Copy(String networkId, String from, long version, Instant lastChange, boolean shared) {

		/** Still as it was made: no edit, and nobody else can open it. */
		public boolean untouched() {
			return version == 1 && !shared;
		}
	}

	/** Records which gallery model's version the network was copied from (#1339), such as {@code asia@1}. */
	void setFromGallery(String networkId, String ref);

	/** The gallery model's version the network was copied from; empty if it is not a copy. */
	Optional<String> fromGallery(String networkId);

	/** The live copies of this guest or account, the most recently changed first; none for any other owner. */
	List<Copy> copies(Ownership owner);

	/** Starts a guest's days without an edit again (#1339): the copy was handed back to them. */
	void keep(String networkId, Instant at);
}
