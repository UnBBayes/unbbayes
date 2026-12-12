package unbbayes.web.store;

import javax.sql.DataSource;

import org.flywaydb.core.Flyway;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * One PostgreSQL in Docker for the store tests, started once per test JVM and migrated with the
 * service's own Flyway scripts. Tests use fresh network ids, so they can share it.
 */
final class PostgresTestDatabase {

	static final String IMAGE = "postgres:17-alpine";

	private static PostgresTestDatabase instance;

	final PostgreSQLContainer container;
	final JdbcTemplate jdbc;
	final DataSourceTransactionManager transactions;

	private PostgresTestDatabase() {
		container = new PostgreSQLContainer(IMAGE);
		container.start();
		DataSource dataSource = new DriverManagerDataSource(container.getJdbcUrl(), container.getUsername(),
				container.getPassword());
		Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
		jdbc = new JdbcTemplate(dataSource);
		transactions = new DataSourceTransactionManager(dataSource);
	}

	static synchronized PostgresTestDatabase get() {
		if (instance == null) {
			instance = new PostgresTestDatabase();
		}
		return instance;
	}
}
