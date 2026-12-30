package unbbayes.web.network;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.stereotype.Component;

/**
 * An {@link OpLog} in memory: it lasts as long as the process. It enforces the same rules as
 * the PostgreSQL log will: one op per {@code (network, version)}, versions without gaps, and
 * one op per {@code (network, author, clientOpId)}.
 */
@Component
public class InMemoryOpLog implements OpLog {

	private static final class NetworkLog {
		final List<OpRecord> ops = new ArrayList<>();
		final Map<String, OpRecord> byClientOp = new HashMap<>();
		final Instant created = Instant.now();
		volatile Ownership ownership;
		/** When it was soft-deleted (#1283); null while live. */
		volatile Instant deletedAt;
		/** When it was last restored (#1348); null if never. */
		Instant restoredAt;
		/** SHA-256 of its owner token (#1283); null when it has none. */
		volatile String ownerHash;
		/** Whether nobody but its owner may edit it (#3888). */
		boolean onlyOwnerEdits;
		/** The gallery model's version it was copied from (#1339); null if it is not a copy. */
		volatile String fromGallery;
		/** When it was last handed back as a copy (#1339); null if never. */
		Instant keptFrom;

		NetworkLog(Ownership ownership) {
			this.ownership = java.util.Objects.requireNonNull(ownership, "ownership");
		}
	}

	private final ConcurrentHashMap<String, NetworkLog> networks = new ConcurrentHashMap<>();
	/** The characters of every logged op's args and result (#1263). */
	private final java.util.concurrent.atomic.AtomicLong stored = new java.util.concurrent.atomic.AtomicLong();

	private static String key(String author, String clientOpId) {
		return author + '\u0000' + clientOpId;
	}

	@Override
	public void create(String networkId, Ownership ownership) {
		if (networks.putIfAbsent(networkId, new NetworkLog(ownership)) != null) {
			throw new OpLogException("network " + networkId + " exists already");
		}
	}

	@Override
	public Optional<Ownership> ownership(String networkId) {
		return Optional.ofNullable(networks.get(networkId)).map(log -> log.ownership);
	}

	@Override
	public boolean isOnlyOwnerEdits(String networkId) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			return log.onlyOwnerEdits;
		}
	}

	@Override
	public boolean setOnlyOwnerEdits(String networkId, boolean onlyOwner) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			if (log.deletedAt != null || log.ownership.ownerUser() == null) {
				return false;
			}
			log.onlyOwnerEdits = onlyOwner;
			return true;
		}
	}

	/** The characters an op takes: its arguments and its result. */
	static long size(OpRecord record) {
		return (record.args() == null ? 0 : record.args().length()) + (record.result() == null ? 0 : record.result().length());
	}

	@Override
	public long count() {
		return networks.size();
	}

	@Override
	public long storedBytes() {
		return stored.get();
	}

	@Override
	public boolean delete(String networkId) {
		NetworkLog log = networks.remove(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			// its ops no longer count against the storage cap
			long size = 0;
			for (OpRecord record : log.ops) {
				size += size(record);
			}
			stored.addAndGet(-size);
		}
		return true;
	}

	@Override
	public boolean purgeDeletedBefore(String networkId, Instant cutoff) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		// restore and markDeleted change deletedAt under this lock, so the check and the removal
		// see one state (#1286)
		synchronized (log) {
			if (log.deletedAt == null || !log.deletedAt.isBefore(cutoff) || !networks.remove(networkId, log)) {
				return false;
			}
			long size = 0;
			for (OpRecord record : log.ops) {
				size += size(record);
			}
			stored.addAndGet(-size);
			return true;
		}
	}

	@Override
	public boolean exists(String networkId) {
		NetworkLog log = networks.get(networkId);
		return log != null && log.deletedAt == null;
	}

	@Override
	public boolean markDeleted(String networkId, Instant at) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			if (log.deletedAt != null) {
				return false;
			}
			log.deletedAt = at;
			return true;
		}
	}

	@Override
	public void setFromGallery(String networkId, String ref) {
		NetworkLog log = networks.get(networkId);
		if (log != null) {
			log.fromGallery = ref;
		}
	}

	@Override
	public Optional<String> fromGallery(String networkId) {
		return Optional.ofNullable(networks.get(networkId)).map(log -> log.fromGallery);
	}

	/** Without a database there is no sharing, so no copy here is shared. */
	@Override
	public List<Copy> copies(Ownership owner) {
		List<Copy> ret = new ArrayList<>();
		if (owner.needsToken()) {
			return ret;
		}
		networks.forEach((id, log) -> {
			synchronized (log) {
				if (log.fromGallery != null && log.deletedAt == null && !log.ops.isEmpty() && log.ownership.equals(owner)) {
					ret.add(new Copy(id, log.fromGallery, log.ops.get(log.ops.size() - 1).version(),
							log.ops.get(log.ops.size() - 1).time(), false));
				}
			}
		});
		ret.sort(java.util.Comparator.comparing(Copy::lastChange).reversed().thenComparing(Copy::networkId));
		return ret;
	}

	@Override
	public void keep(String networkId, Instant at) {
		NetworkLog log = networks.get(networkId);
		if (log != null) {
			synchronized (log) {
				log.keptFrom = at;
			}
		}
	}

	@Override
	public List<String> unchangedSince(Ownership.State state, Instant cutoff) {
		requireExpiring(state);
		List<String> ids = new ArrayList<>();
		networks.forEach((id, log) -> {
			synchronized (log) {
				if (isUnchangedSince(log, state, cutoff)) {
					ids.add(id);
				}
			}
		});
		return ids;
	}

	@Override
	public boolean expire(String networkId, Ownership.State state, Instant cutoff, Instant at) {
		requireExpiring(state);
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			if (!isUnchangedSince(log, state, cutoff)) {
				return false;
			}
			log.deletedAt = at;
			return true;
		}
	}

	private static void requireExpiring(Ownership.State state) {
		if (state == Ownership.State.PRIVATE) {
			throw new IllegalArgumentException("an account's networks do not expire");
		}
	}

	/** Call it holding the log's lock. */
	private static boolean isUnchangedSince(NetworkLog log, Ownership.State state, Instant cutoff) {
		Instant changed = log.ops.isEmpty() ? log.created : log.ops.get(log.ops.size() - 1).time();
		return log.deletedAt == null && log.ownership.state() == state
				&& (state == Ownership.State.LEGACY || log.ownership.ownerGuest() != null) && changed.isBefore(cutoff)
				&& (log.restoredAt == null || log.restoredAt.isBefore(cutoff))
				&& (log.keptFrom == null || log.keptFrom.isBefore(cutoff));
	}

	@Override
	public boolean restore(String networkId, Instant at) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			if (log.deletedAt == null) {
				return false;
			}
			log.deletedAt = null;
			log.restoredAt = at;
			return true;
		}
	}

	@Override
	public Optional<Instant> deletedAt(String networkId) {
		NetworkLog log = networks.get(networkId);
		return log == null ? Optional.empty() : Optional.ofNullable(log.deletedAt);
	}

	@Override
	public List<String> deletedBefore(Instant cutoff) {
		List<String> ids = new ArrayList<>();
		networks.forEach((id, log) -> {
			Instant at = log.deletedAt;
			if (at != null && at.isBefore(cutoff)) {
				ids.add(id);
			}
		});
		return ids;
	}

	@Override
	public boolean claim(String networkId, Ownership from, java.util.UUID user, boolean evenDeleted) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return false;
		}
		synchronized (log) {
			if (log.deletedAt != null && !evenDeleted || !log.ownership.equals(from)) {
				return false;
			}
			log.ownership = Ownership.ofUser(user);
			log.deletedAt = null;
			log.ownerHash = null;
			return true;
		}
	}

	@Override
	public void setOwnerHash(String networkId, String hash) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			throw new OpLogException("no network " + networkId);
		}
		log.ownerHash = hash;
	}

	@Override
	public Optional<String> ownerHash(String networkId) {
		NetworkLog log = networks.get(networkId);
		return log == null ? Optional.empty() : Optional.ofNullable(log.ownerHash);
	}

	@Override
	public void append(OpRecord record) {
		NetworkLog log = networks.get(record.networkId());
		if (log == null || log.deletedAt != null) {
			throw new OpLogException("no network " + record.networkId());
		}
		synchronized (log) {
			if (log.deletedAt != null) {
				throw new OpLogException("network " + record.networkId() + " is deleted");
			}
			long expected = log.ops.size() + 1L;
			if (record.version() != expected) {
				throw new OpLogException("network " + record.networkId() + ": version " + record.version()
						+ " is not the next one (" + expected + ")");
			}
			String key = key(record.author(), record.clientOpId());
			if (log.byClientOp.containsKey(key)) {
				throw new OpLogException("network " + record.networkId() + ": op " + record.clientOpId() + " of "
						+ record.author() + " is logged already");
			}
			log.ops.add(record);
			log.byClientOp.put(key, record);
			stored.addAndGet(size(record));
		}
	}

	@Override
	public List<OpRecord> read(String networkId, long afterVersion) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return Collections.emptyList();
		}
		synchronized (log) {
			int from = (int) Math.max(0, Math.min(afterVersion, log.ops.size()));
			return new ArrayList<>(log.ops.subList(from, log.ops.size()));
		}
	}

	@Override
	public Optional<OpRecord> find(String networkId, String author, String clientOpId) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return Optional.empty();
		}
		synchronized (log) {
			return Optional.ofNullable(log.byClientOp.get(key(author, clientOpId)));
		}
	}

	@Override
	public List<OpRecord> findByIds(String networkId, java.util.Collection<String> clientOpIds) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return List.of();
		}
		java.util.Set<String> ids = new java.util.HashSet<>(clientOpIds);
		synchronized (log) {
			return log.ops.stream().filter(op -> ids.contains(op.clientOpId())).toList();
		}
	}

	@Override
	public long latestVersion(String networkId) {
		NetworkLog log = networks.get(networkId);
		if (log == null) {
			return 0;
		}
		synchronized (log) {
			return log.ops.size();
		}
	}

	/** The latest rename of these ops, else the first op; null when there are none (#1262). */
	private static OpRecord named(List<OpRecord> ops) {
		for (int i = ops.size() - 1; i > 0; i--) {
			if (RENAME.equals(ops.get(i).action())) {
				return ops.get(i);
			}
		}
		return ops.isEmpty() ? null : ops.get(0);
	}

	@Override
	public List<Entry> list(int limit) {
		return list(limit, owner -> true);
	}

	@Override
	public List<Entry> listLegacy(int limit) {
		return list(limit, owner -> owner.state() == Ownership.State.LEGACY);
	}

	@Override
	public List<Entry> listOwned(java.util.UUID user, int limit) {
		java.util.Objects.requireNonNull(user, "user");
		return list(limit, owner -> user.equals(owner.ownerUser()));
	}

	/** None: members are kept in PostgreSQL only. */
	@Override
	public List<Entry> listJoined(java.util.UUID user, int limit) {
		return List.of();
	}

	@Override
	public List<Entry> listOwnedByGuest(String principal, int limit) {
		java.util.Objects.requireNonNull(principal, "principal");
		return list(limit, owner -> principal.equals(owner.ownerGuest()));
	}

	@Override
	public List<Entry> listDeleted(Ownership owner, Instant since, int limit) {
		requireOwner(owner);
		return list(limit, log -> log.deletedAt != null && !log.deletedAt.isBefore(since) && log.ownership.equals(owner),
				Comparator.comparing(Entry::deletedAt));
	}

	@Override
	public long countOwned(Ownership owner) {
		requireOwner(owner);
		return networks.values().stream().filter(log -> log.deletedAt == null && log.ownership.equals(owner)).count();
	}

	/** Refuses an ownership with nobody in it: counting those networks would count strangers'. */
	private static void requireOwner(Ownership owner) {
		if (owner.needsToken()) {
			throw new IllegalArgumentException("nobody owns these networks");
		}
	}

	/** @param listed which networks to list, by who they belong to */
	private List<Entry> list(int limit, java.util.function.Predicate<Ownership> listed) {
		return list(limit, log -> log.deletedAt == null && listed.test(log.ownership), Comparator.comparing(Entry::lastChange));
	}

	/**
	 * @param listed which networks to list
	 * @param age    their order, the last one first
	 */
	private List<Entry> list(int limit, java.util.function.Predicate<NetworkLog> listed, Comparator<Entry> age) {
		List<Entry> entries = new ArrayList<>();
		networks.forEach((id, log) -> {
			synchronized (log) {
				if (!listed.test(log)) {
					return;
				}
				OpRecord latest = log.ops.isEmpty() ? null : log.ops.get(log.ops.size() - 1);
				entries.add(new Entry(id, log.created, log.ops.size(), latest == null ? log.created : latest.time(),
						named(log.ops), log.deletedAt, log.onlyOwnerEdits));
			}
		});
		entries.sort(age.reversed().thenComparing(Entry::networkId));
		return new ArrayList<>(entries.subList(0, Math.min(Math.max(limit, 0), entries.size())));
	}
}
