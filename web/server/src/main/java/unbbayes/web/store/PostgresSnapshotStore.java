package unbbayes.web.store;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Optional;

import org.springframework.context.annotation.Primary;
import org.springframework.context.annotation.Profile;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Component;

import unbbayes.web.network.OpLogException;
import unbbayes.web.network.Snapshot;
import unbbayes.web.network.SnapshotStore;

/** The {@link SnapshotStore} in PostgreSQL (design D7, issue #746), used with the postgres profile. */
@Component
@Primary
@Profile("postgres")
public class PostgresSnapshotStore implements SnapshotStore {

	private static final RowMapper<Snapshot> SNAPSHOT = PostgresSnapshotStore::snapshot;

	private final JdbcTemplate jdbc;

	public PostgresSnapshotStore(JdbcTemplate jdbc) {
		this.jdbc = jdbc;
	}

	@Override
	public void save(Snapshot s) {
		try {
			jdbc.update("INSERT INTO snapshot (network_id, version, format, content, created_at)"
					+ " VALUES (?, ?, ?, ?, ?) ON CONFLICT (network_id, version) DO NOTHING", s.networkId(), s.version(),
					s.format(), s.content(), PostgresOpLog.timestamp(s.time()));
		} catch (DataAccessException e) {
			throw new OpLogException("cannot save a snapshot of network " + s.networkId() + ": " + e.getMessage(), e);
		}
	}

	@Override
	public Optional<Snapshot> latest(String networkId) {
		return latestAtOrBefore(networkId, Long.MAX_VALUE);
	}

	@Override
	public Optional<Snapshot> latestAtOrBefore(String networkId, long version) {
		try {
			return jdbc.query("SELECT * FROM snapshot WHERE network_id = ? AND version <= ?"
					+ " ORDER BY version DESC LIMIT 1", SNAPSHOT, networkId, version).stream().findFirst();
		} catch (DataAccessException e) {
			throw new OpLogException("cannot read snapshots of network " + networkId + ": " + e.getMessage(), e);
		}
	}

	private static Snapshot snapshot(ResultSet rs, int row) throws SQLException {
		return new Snapshot(rs.getString("network_id"), rs.getLong("version"), rs.getString("format"),
				rs.getString("content"), PostgresOpLog.instant(rs, "created_at"));
	}

	@Override
	public void delete(String networkId) {
		jdbc.update("DELETE FROM snapshot WHERE network_id = ?", networkId);
	}
}
