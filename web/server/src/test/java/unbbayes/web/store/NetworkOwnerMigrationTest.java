package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Map;

import org.flywaydb.core.Flyway;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

/**
 * Migration V5 (#1349) on a database that already has networks: each becomes legacy, with its ops and owner token
 * untouched, and the database itself refuses owners that do not fit a network's state. Needs Docker.
 */
class NetworkOwnerMigrationTest {

	@Test
	void networksFromBeforeAccountsBecomeLegacy() {
		var container = PostgresTestDatabase.get().container;
		String schema = "before_accounts";
		FluentConfiguration flyway = Flyway.configure()
				.dataSource(container.getJdbcUrl(), container.getUsername(), container.getPassword())
				.schemas(schema).locations("classpath:db/migration");
		flyway.target("4").load().migrate();
		JdbcTemplate jdbc = new JdbcTemplate(new DriverManagerDataSource(container.getJdbcUrl()
				+ (container.getJdbcUrl().contains("?") ? "&" : "?") + "currentSchema=" + schema, container.getUsername(),
				container.getPassword()));
		jdbc.update("INSERT INTO network (id, owner_hash) VALUES ('old', 'hash')");
		jdbc.update("INSERT INTO op (network_id, version, author, client_op_id, base_version, action, created_at)"
				+ " VALUES ('old', 1, 'web-1', 'c1', 0, 'new_network', now())");

		flyway.target("5").load().migrate();

		Map<String, Object> old = jdbc.queryForMap("SELECT state, owner_user_id, owner_guest, owner_hash FROM network");
		assertEquals("legacy", old.get("state"));
		assertEquals(null, old.get("owner_user_id"));
		assertEquals(null, old.get("owner_guest"));
		assertEquals("hash", old.get("owner_hash"));
		assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM op WHERE network_id = 'old'", Integer.class));
		// a server from before this version can still insert, during a deploy
		jdbc.update("INSERT INTO network (id) VALUES ('older-server')");

		for (String broken : new String[] { "state = 'private'", "state = 'other'", "owner_guest = 'ab'" }) {
			assertThrows(DataAccessException.class,
					() -> jdbc.update("UPDATE network SET " + broken + " WHERE id = 'old'"), broken);
		}
		// an account that owns networks cannot disappear under them
		String user = "0f8fad5b-d9cb-469f-a165-70867728950e";
		jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at) VALUES (?::uuid, 'Ana', now(), now())", user);
		jdbc.update("UPDATE network SET state = 'private', owner_user_id = ?::uuid WHERE id = 'old'", user);
		assertThrows(DataAccessException.class, () -> jdbc.update("DELETE FROM users"));
	}
}
