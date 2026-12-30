package unbbayes.web.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionException;
import org.springframework.transaction.support.TransactionTemplate;

import unbbayes.web.network.OpLog;
import unbbayes.web.network.OpLogException;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.Ownership;

/**
 * The {@link OpLog} in PostgreSQL (design D7, issue #746), used with the postgres profile. The
 * schema is in {@code db/migration}.
 * <p>
 * {@link #append} runs in its own transaction and returns only after it commits, so an op is
 * acknowledged only once it is durable. The transaction locks the network's row, so appends to
 * one network are serialized even across several server instances; the primary key on
 * {@code (network_id, version)} is the last guard if two instances still race. Times are stored
 * to the microsecond, PostgreSQL's precision.
 */
@Component
@Primary
@Profile("postgres")
public class PostgresOpLog implements OpLog {

	private static final RowMapper<OpRecord> OP = PostgresOpLog::op;

	private final JdbcTemplate jdbc;
	private final TransactionTemplate tx;

	public PostgresOpLog(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
		this.jdbc = jdbc;
		this.tx = new TransactionTemplate(transactions);
	}

	@Override
	public void create(String networkId, Ownership ownership) {
		try {
			jdbc.update("INSERT INTO network (id, state, owner_user_id, owner_guest) VALUES (?, ?, ?, ?)", networkId,
					ownership.state().name().toLowerCase(Locale.ROOT), ownership.ownerUser(), ownership.ownerGuest());
		} catch (DuplicateKeyException e) {
			throw new OpLogException("network " + networkId + " exists already", e);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot create network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<Ownership> ownership(String networkId) {
		try {
			return jdbc.query("SELECT state, owner_user_id, owner_guest FROM network WHERE id = ?",
					(rs, row) -> new Ownership(Ownership.State.valueOf(rs.getString("state").toUpperCase(Locale.ROOT)),
							rs.getObject("owner_user_id", UUID.class), rs.getString("owner_guest")),
					networkId).stream().findFirst();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read the owner of " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public boolean isOnlyOwnerEdits(String networkId) {
		try {
			return !jdbc.queryForList("SELECT 1 FROM network WHERE id = ? AND only_owner_edits", Integer.class, networkId).isEmpty();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read who edits " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public boolean setOnlyOwnerEdits(String networkId, boolean onlyOwner) {
		try {
			return jdbc.update("UPDATE network SET only_owner_edits = ? WHERE id = ? AND deleted_at IS NULL AND state = 'private'",
					onlyOwner, networkId) == 1;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot set who edits " + networkId + ": " + e.getMessage(), e);
		}
	}

	/** How long a size read from the database is reused, in milliseconds (the sum scans the table). */
	private static final long SIZE_CACHE_MILLIS = 5_000;
	private volatile long cachedBytes;
	private volatile long cachedAt = Long.MIN_VALUE;

	@Override
	public long count() {
		try {
			Long n = jdbc.queryForObject("SELECT count(*) FROM network", Long.class);
			return n == null ? 0 : n;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot count the networks", e);
		}
	}

	@Override
	public long storedBytes() {
		long now = System.currentTimeMillis();
		if (now - cachedAt < SIZE_CACHE_MILLIS) {
			return cachedBytes;
		}
		try {
			Long n = jdbc.queryForObject(
					"SELECT coalesce(sum(coalesce(octet_length(args), 0) + coalesce(octet_length(result), 0)), 0) FROM op",
					Long.class);
			cachedBytes = n == null ? 0 : n;
			cachedAt = now;
			return cachedBytes;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot measure the op log", e);
		}
	}

	@Override
	public boolean delete(String networkId) {
		try {
			Boolean deleted = tx.execute(status -> {
				// snapshots and ops refer to the network: delete them first, in the same transaction
				jdbc.update("DELETE FROM snapshot WHERE network_id = ?", networkId);
				jdbc.update("DELETE FROM op WHERE network_id = ?", networkId);
				return jdbc.update("DELETE FROM network WHERE id = ?", networkId) > 0;
			});
			cachedAt = Long.MIN_VALUE; // the stored size changed
			return Boolean.TRUE.equals(deleted);
		} catch (DataAccessException | TransactionException e) {
			throw new OpLogException("cannot delete network " + networkId + ": " + e.getMessage(), e);
		}
	}

	/**
	 * The latest cutoff the purge sends to the database: later instants, up to {@link Instant#MAX},
	 * do not fit an {@link OffsetDateTime} and mean "any time" anyway (#1286).
	 */
	private static final Instant LATEST = Instant.parse("9999-12-31T23:59:59Z");

	@Override
	public boolean purgeDeletedBefore(String networkId, Instant cutoff) {
		try {
			Boolean purged = tx.execute(status -> {
				// lock the row and check it is still deleted, so a restore that commits first wins (#1286);
				// one that comes later waits for the lock and then finds no row
				List<String> still = jdbc.queryForList(
						"SELECT id FROM network WHERE id = ? AND deleted_at IS NOT NULL AND deleted_at < ? FOR UPDATE",
						String.class, networkId, OffsetDateTime.ofInstant(cutoff.isAfter(LATEST) ? LATEST : cutoff, ZoneOffset.UTC));
				if (still.isEmpty()) {
					return false;
				}
				jdbc.update("DELETE FROM snapshot WHERE network_id = ?", networkId);
				jdbc.update("DELETE FROM op WHERE network_id = ?", networkId);
				return jdbc.update("DELETE FROM network WHERE id = ?", networkId) > 0;
			});
			cachedAt = Long.MIN_VALUE; // the stored size may have changed
			return Boolean.TRUE.equals(purged);
		} catch (DataAccessException | TransactionException e) {
			throw new OpLogException("cannot purge network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public boolean markDeleted(String networkId, Instant at) {
		try {
			return jdbc.update("UPDATE network SET deleted_at = ? WHERE id = ? AND deleted_at IS NULL",
					OffsetDateTime.ofInstant(at, ZoneOffset.UTC), networkId) > 0;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot delete network " + networkId + ": " + e.getMessage(), e);
		}
	}

	/** A live network with no edit and no restore since the time given twice (#1348). */
	private static final String UNCHANGED = "n.deleted_at IS NULL "
			+ "AND coalesce((SELECT o.created_at FROM op o WHERE o.network_id = n.id ORDER BY o.version DESC LIMIT 1), n.created_at) < ? "
			+ "AND (n.restored_at IS NULL OR n.restored_at < ?) "
			+ "AND (n.kept_from IS NULL OR n.kept_from < ?)";

	/** {@link #UNCHANGED}, for the networks of one kind. */
	private static String unchanged(Ownership.State state) {
		return switch (state) {
			// a copy of a homework that runs isn't deleted for not being edited (#3892)
			case GUEST -> "n.owner_guest IS NOT NULL AND NOT EXISTS (SELECT 1 FROM homework_copy c WHERE c.network_id = n.id "
					+ "AND c.keep_until > now()) AND " + UNCHANGED;
			case LEGACY -> "n.state = 'legacy' AND " + UNCHANGED;
			case PRIVATE -> throw new IllegalArgumentException("an account's networks do not expire");
		};
	}

	@Override
	public List<String> unchangedSince(Ownership.State state, Instant cutoff) {
		OffsetDateTime time = timestamp(cutoff);
		try {
			return jdbc.queryForList("SELECT n.id FROM network n WHERE " + unchanged(state), String.class, time, time, time);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot list unused networks: " + e.getMessage(), e);
		}
	}

	@Override
	public boolean expire(String networkId, Ownership.State state, Instant cutoff, Instant at) {
		OffsetDateTime time = timestamp(cutoff);
		try {
			return Boolean.TRUE.equals(tx.execute(status -> {
				// append takes this lock too: an edit under way is committed before the next statement looks for one
				jdbc.queryForList("SELECT id FROM network WHERE id = ? FOR UPDATE", String.class, networkId);
				return jdbc.update("UPDATE network n SET deleted_at = ? WHERE n.id = ? AND " + unchanged(state),
						timestamp(at), networkId, time, time, time) > 0;
			}));
		} catch (DataAccessException | TransactionException e) {
			throw new OpLogException("cannot delete network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public boolean restore(String networkId, Instant at) {
		try {
			return jdbc.update("UPDATE network SET deleted_at = NULL, restored_at = ? WHERE id = ? AND deleted_at IS NOT NULL",
					timestamp(at), networkId) > 0;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot restore network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public void setFromGallery(String networkId, String ref) {
		try {
			jdbc.update("UPDATE network SET from_gallery = ? WHERE id = ?", ref, networkId);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot record the model of network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<String> fromGallery(String networkId) {
		try {
			return jdbc.queryForList("SELECT from_gallery FROM network WHERE id = ? AND from_gallery IS NOT NULL", String.class,
					networkId).stream().findFirst();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read the model of network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public List<Copy> copies(Ownership owner) {
		if (owner.needsToken()) {
			return List.of();
		}
		Object value = owner.ownerUser() != null ? owner.ownerUser() : owner.ownerGuest();
		// a constant of this class either way
		String whose = owner.ownerUser() != null ? "n.owner_user_id = ?" : "n.owner_guest = ?";
		try {
			return jdbc.query("SELECT n.id, n.from_gallery, l.version, l.created_at AS last_change, "
					+ "EXISTS (SELECT 1 FROM share_links s WHERE s.network_id = n.id AND s.revoked_at IS NULL "
					+ "AND (s.expires_at IS NULL OR s.expires_at > now())) "
					+ "OR EXISTS (SELECT 1 FROM network_members m WHERE m.network_id = n.id) AS shared "
					+ "FROM network n "
					+ "JOIN LATERAL (SELECT version, created_at FROM op WHERE op.network_id = n.id ORDER BY version DESC LIMIT 1) "
					+ "l ON true "
					// a copy of homework is the homework's, not the gallery copy that opening the model again gives back (#3892)
					+ "WHERE n.from_gallery IS NOT NULL AND n.deleted_at IS NULL "
					+ "AND NOT EXISTS (SELECT 1 FROM homework_copy c WHERE c.network_id = n.id) AND " + whose
					+ " ORDER BY l.created_at DESC, n.id",
					(rs, row) -> new Copy(rs.getString("id"), rs.getString("from_gallery"), rs.getLong("version"),
							instant(rs, "last_change"), rs.getBoolean("shared")),
					value);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot list an owner's copies: " + e.getMessage(), e);
		}
	}

	@Override
	public void keep(String networkId, Instant at) {
		try {
			jdbc.update("UPDATE network SET kept_from = ? WHERE id = ?", timestamp(at), networkId);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot keep network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<Instant> deletedAt(String networkId) {
		try {
			List<OffsetDateTime> at = jdbc.queryForList("SELECT deleted_at FROM network WHERE id = ? AND deleted_at IS NOT NULL",
					OffsetDateTime.class, networkId);
			return at.isEmpty() ? Optional.empty() : Optional.of(at.get(0).toInstant());
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public List<String> deletedBefore(Instant cutoff) {
		try {
			return jdbc.queryForList("SELECT id FROM network WHERE deleted_at < ?", String.class,
					OffsetDateTime.ofInstant(cutoff, ZoneOffset.UTC));
		} catch (DataAccessException e) {
			throw new OpLogException("cannot list deleted networks: " + e.getMessage(), e);
		}
	}

	@Override
	public boolean claim(String networkId, Ownership from, UUID user, boolean evenDeleted) {
		try {
			return jdbc.update("UPDATE network SET state = 'private', owner_user_id = ?, owner_guest = NULL, owner_hash = NULL,"
					+ " deleted_at = NULL WHERE id = ? AND (deleted_at IS NULL OR ?) AND state = ? AND owner_user_id IS NOT DISTINCT FROM ?"
					+ " AND owner_guest IS NOT DISTINCT FROM ?", user, networkId, evenDeleted,
					from.state().name().toLowerCase(Locale.ROOT), from.ownerUser(), from.ownerGuest()) == 1;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot claim " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public void setOwnerHash(String networkId, String hash) {
		try {
			if (jdbc.update("UPDATE network SET owner_hash = ? WHERE id = ?", hash, networkId) == 0) {
				throw new OpLogException("no network " + networkId);
			}
		} catch (DataAccessException e) {
			throw new OpLogException("cannot set the owner of " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<String> ownerHash(String networkId) {
		try {
			List<String> hash = jdbc.queryForList("SELECT owner_hash FROM network WHERE id = ? AND owner_hash IS NOT NULL",
					String.class, networkId);
			return hash.isEmpty() ? Optional.empty() : Optional.of(hash.get(0));
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read the owner of " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public boolean exists(String networkId) {
		try {
			return !jdbc.queryForList("SELECT 1 FROM network WHERE id = ? AND deleted_at IS NULL", Integer.class, networkId)
					.isEmpty();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public void append(OpRecord r) {
		try {
			tx.executeWithoutResult(status -> {
				List<String> locked = jdbc.queryForList("SELECT id FROM network WHERE id = ? AND deleted_at IS NULL FOR UPDATE",
						String.class, r.networkId());
				if (locked.isEmpty()) {
					throw new OpLogException("no network " + r.networkId());
				}
				long expected = latest(r.networkId()) + 1;
				if (r.version() != expected) {
					throw new OpLogException("network " + r.networkId() + ": version " + r.version()
							+ " is not the next one (" + expected + ")");
				}
				if (find(r.networkId(), r.author(), r.clientOpId()).isPresent()) {
					throw new OpLogException("network " + r.networkId() + ": op " + r.clientOpId() + " of "
							+ r.author() + " is logged already");
				}
				jdbc.update("INSERT INTO op (network_id, version, author, client_op_id, base_version, action, args,"
						+ " result, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)", r.networkId(), r.version(),
						r.author(), r.clientOpId(), r.baseVersion(), r.action(), r.args(), r.result(),
						timestamp(r.time()));
			});
		} catch (OpLogException e) {
			throw e;
		} catch (DuplicateKeyException e) {
			throw new OpLogException("network " + r.networkId() + ": version " + r.version()
					+ " or op " + r.clientOpId() + " of " + r.author() + " is logged already", e);
		} catch (DataAccessException | TransactionException e) {
			throw new OpLogException("cannot append to network " + r.networkId() + ": " + e.getMessage(), e);
		}
	}

	@Override
	public List<OpRecord> read(String networkId, long afterVersion) {
		try {
			return jdbc.query("SELECT * FROM op WHERE network_id = ? AND version > ? ORDER BY version", OP, networkId,
					afterVersion);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<OpRecord> find(String networkId, String author, String clientOpId) {
		try {
			return jdbc.query("SELECT * FROM op WHERE network_id = ? AND author = ? AND client_op_id = ?", OP,
					networkId, author, clientOpId).stream().findFirst();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	/**
	 * The unique index on (network_id, author, client_op_id) answers it: it reads the entries of this one network, and a network
	 * has a limited number of ops.
	 */
	@Override
	public List<OpRecord> findByIds(String networkId, java.util.Collection<String> clientOpIds) {
		if (clientOpIds.isEmpty()) {
			return List.of();
		}
		try {
			return jdbc.query("SELECT * FROM op WHERE network_id = ? AND client_op_id = ANY (?) ORDER BY version", OP, networkId,
					clientOpIds.toArray(new String[0]));
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public long latestVersion(String networkId) {
		try {
			return latest(networkId);
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId + ": " + e.getMessage(), e);
		}
	}

	@Override
	public List<Entry> list(int limit) {
		return listLive(limit, "");
	}

	@Override
	public List<Entry> listLegacy(int limit) {
		return listLive(limit, "AND n.state = 'legacy' ");
	}

	@Override
	public List<Entry> listOwned(UUID user, int limit) {
		return listLive(limit, "AND n.owner_user_id = ? ", Objects.requireNonNull(user, "user"));
	}

	@Override
	public List<Entry> listJoined(UUID user, int limit) {
		return listLive(limit, "AND n.id IN (SELECT m.network_id FROM network_members m WHERE m.user_id = ?) ",
				Objects.requireNonNull(user, "user"));
	}

	@Override
	public List<Entry> listOwnedByGuest(String principal, int limit) {
		return listLive(limit, "AND n.owner_guest = ? ", Objects.requireNonNull(principal, "principal"));
	}

	@Override
	public List<Entry> listDeleted(Ownership owner, Instant since, int limit) {
		if (owner.needsToken()) {
			throw new IllegalArgumentException("nobody owns these networks"); // they would be strangers'
		}
		boolean user = owner.ownerUser() != null;
		return list(limit, "n.deleted_at >= ? AND " + (user ? "n.owner_user_id" : "n.owner_guest") + " = ? ", "n.deleted_at",
				timestamp(since), user ? owner.ownerUser() : owner.ownerGuest());
	}

	@Override
	public boolean isHomeworkCopy(String networkId) {
		try {
			return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS (SELECT 1 FROM homework_copy WHERE network_id = ?)",
					Boolean.class, networkId));
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read network " + networkId, e);
		}
	}

	@Override
	public long countOwned(Ownership owner) {
		if (owner.needsToken()) {
			// counting those networks would count strangers'
			throw new IllegalArgumentException("nobody owns these networks");
		}
		try {
			Long n = owner.ownerUser() != null
					? jdbc.queryForObject("SELECT count(*) FROM network WHERE deleted_at IS NULL AND owner_user_id = ?",
							Long.class, owner.ownerUser())
					// a guest's copies of homework don't count (#3892)
					: jdbc.queryForObject("SELECT count(*) FROM network n WHERE deleted_at IS NULL AND owner_guest = ? "
							+ "AND NOT EXISTS (SELECT 1 FROM homework_copy c WHERE c.network_id = n.id)",
							Long.class, owner.ownerGuest());
			return n == null ? 0 : n;
		} catch (DataAccessException e) {
			throw new OpLogException("cannot count an owner's networks", e);
		}
	}

	/**
	 * @param condition more SQL for the WHERE clause, a constant of this class; may be empty
	 * @param values    the condition's parameters
	 */
	private List<Entry> listLive(int limit, String condition, Object... values) {
		return list(limit, "n.deleted_at IS NULL " + condition, "coalesce(l.created_at, n.created_at)", values);
	}

	/**
	 * @param condition SQL for the WHERE clause, made of constants of this class
	 * @param age       SQL for the time to sort by, the latest first; a constant of this class
	 * @param values    the condition's parameters
	 */
	private List<Entry> list(int limit, String condition, String age, Object... values) {
		List<Object> args = new ArrayList<>(List.of(RENAME));
		args.addAll(List.of(values));
		args.add(Math.max(limit, 0));
		try {
			// one round trip: each network with its latest op's version and time, and the op that named
			// it: its latest rename (#1262), else its first op
			return jdbc.query("SELECT n.id, n.created_at, n.deleted_at, n.only_owner_edits, l.version, l.created_at AS last_change, "
					+ "f.version AS named_version, f.author, f.client_op_id, f.base_version, f.action, f.args, f.result, "
					+ "f.created_at AS named_at "
					+ "FROM network n "
					+ "LEFT JOIN LATERAL (SELECT version, created_at FROM op WHERE op.network_id = n.id "
					+ "ORDER BY version DESC LIMIT 1) l ON true "
					+ "LEFT JOIN LATERAL (SELECT * FROM op WHERE op.network_id = n.id AND (op.version = 1 OR op.action = ?) "
					+ "ORDER BY version DESC LIMIT 1) f ON true "
					+ "WHERE " + condition + "ORDER BY " + age + " DESC, n.id LIMIT ?", (rs, row) -> {
						String id = rs.getString("id");
						Instant created = instant(rs, "created_at");
						Instant last = instant(rs, "last_change");
						long version = rs.getLong("version");
						OpRecord named = version == 0 ? null
								: new OpRecord(id, rs.getLong("named_version"), rs.getString("author"),
										rs.getString("client_op_id"), rs.getLong("base_version"), rs.getString("action"),
										rs.getString("args"), rs.getString("result"), instant(rs, "named_at"));
						return new Entry(id, created, version, last == null ? created : last, named,
								instant(rs, "deleted_at"), rs.getBoolean("only_owner_edits"));
					}, args.toArray());
		} catch (DataAccessException e) {
			throw new OpLogException("cannot list networks: " + e.getMessage(), e);
		}
	}

	private long latest(String networkId) {
		Long max = jdbc.queryForObject("SELECT max(version) FROM op WHERE network_id = ?", Long.class, networkId);
		return max == null ? 0 : max;
	}

	static OffsetDateTime timestamp(Instant time) {
		return time == null ? null : OffsetDateTime.ofInstant(time.truncatedTo(ChronoUnit.MICROS), ZoneOffset.UTC);
	}

	static Instant instant(ResultSet rs, String column) throws SQLException {
		OffsetDateTime time = rs.getObject(column, OffsetDateTime.class);
		return time == null ? null : time.toInstant();
	}

	private static OpRecord op(ResultSet rs, int row) throws SQLException {
		return new OpRecord(rs.getString("network_id"), rs.getLong("version"), rs.getString("author"),
				rs.getString("client_op_id"), rs.getLong("base_version"), rs.getString("action"), rs.getString("args"),
				rs.getString("result"), instant(rs, "created_at"));
	}
}
