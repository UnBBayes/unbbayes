package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.Test;

import unbbayes.web.network.OpLog;
import unbbayes.web.network.OpLogContract;
import unbbayes.web.network.OpLogException;
import unbbayes.web.network.OpRecord;

/** {@link PostgresOpLog} keeps the op log rules on a real PostgreSQL (issue #746). Needs Docker. */
class PostgresOpLogTest extends OpLogContract {

	private final PostgresTestDatabase db = PostgresTestDatabase.get();
	private final PostgresOpLog log = new PostgresOpLog(db.jdbc, db.transactions);

	@Override
	protected java.util.UUID newUser() {
		java.util.UUID id = java.util.UUID.randomUUID();
		db.jdbc.update("INSERT INTO users (id, display_name, created_at, last_seen_at) VALUES (?, 'Test', now(), now())", id);
		return id;
	}

	@Override
	protected OpLog log() {
		return log;
	}

	/** What one instance wrote, a second instance (a restart) reads back. */
	@Test
	void anotherInstanceReadsTheCommittedLog() {
		String id = newId();
		log.create(id);
		OpRecord r = op(id, 1, "ana", "c1");
		log.append(r);
		PostgresOpLog restarted = new PostgresOpLog(db.jdbc, db.transactions);
		assertEquals(List.of(r), restarted.read(id, 0));
		assertEquals(1, restarted.latestVersion(id));
	}

	/** The database itself refuses a second op at a version, whatever the code checks. */
	@Test
	void theSchemaRefusesTwoOpsAtOneVersion() {
		String id = newId();
		log.create(id);
		log.append(op(id, 1, "ana", "c1"));
		assertThrows(org.springframework.dao.DuplicateKeyException.class,
				() -> db.jdbc.update("INSERT INTO op (network_id, version, author, client_op_id, base_version, action,"
						+ " created_at) VALUES (?, 1, 'bia', 'c9', 0, 'x', now())", id));
	}

	/** A database that cannot be reached is an {@link OpLogException}, so the op is not acknowledged. */
	@Test
	void anUnreachableDatabaseIsAnOpLogException() {
		org.springframework.jdbc.datasource.DriverManagerDataSource dead =
				new org.springframework.jdbc.datasource.DriverManagerDataSource(
						"jdbc:postgresql://127.0.0.1:1/none?connectTimeout=2", "x", "x");
		PostgresOpLog down = new PostgresOpLog(new org.springframework.jdbc.core.JdbcTemplate(dead),
				new org.springframework.jdbc.datasource.DataSourceTransactionManager(dead));
		assertThrows(OpLogException.class, () -> down.append(op(newId(), 1, "ana", "c1")));
		assertThrows(OpLogException.class, () -> down.create(newId()));
	}
}
