package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;

import com.zaxxer.hikari.HikariDataSource;

import unbbayes.web.HourlyCleanUp;
import unbbayes.web.WebServerApplication;
import unbbayes.web.auth.MockProvider.Person;
import unbbayes.web.network.NetworkService;

/**
 * A hosted database sleeps after some minutes without a query, so nothing asks it while an open editor is unused, and what
 * must be deleted still is (#3875). On a server with a database of its own, that no other test asks. Needs Docker.
 */
class IdleDatabaseTest {

	private static final SignInServer SERVER = SignInServer.get();
	/** How the server under test names itself to the database; the test's own questions have another name. */
	private static final String NAME = "idle-test";

	private static String newDatabase() {
		String name = "idle_" + UUID.randomUUID().toString().replace("-", "");
		SERVER.context.getBean(JdbcTemplate.class).execute("CREATE DATABASE " + name);
		return name;
	}

	private static ConfigurableApplicationContext server(String database, String... more) {
		String url = SERVER.db.getJdbcUrl().replaceFirst("/" + SERVER.db.getDatabaseName() + "\\b", "/" + database);
		List<String> arguments = new ArrayList<>(List.of(more));
		arguments.add("--spring.datasource.url=" + url + (url.contains("?") ? "&" : "?") + "ApplicationName=" + NAME);
		return new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres")
				.run(SERVER.arguments(arguments.toArray(String[]::new)));
	}

	/** Every connection of the server, and when each was last asked something. */
	private static List<String> asked(String database) {
		return SERVER.context.getBean(JdbcTemplate.class).queryForList(
				"SELECT pid || ' ' || query_start || ' ' || query FROM pg_stat_activity WHERE application_name = ? AND datname = ? ORDER BY pid",
				String.class, NAME, database);
	}

	@Test
	void anUnusedEditorAsksTheDatabaseNothing() throws Exception {
		String database = newDatabase();
		// what runs by itself runs often here, but the clean-ups, which are the only ones that may ask
		try (ConfigurableApplicationContext context = server(database, "--unbbayes.web.ws-ping-ms=100", "--unbbayes.web.grace-check-ms=100",
				"--unbbayes.web.clean-up.first=PT1H")) {
			String base = "http://localhost:" + context.getEnvironment().getRequiredProperty("local.server.port");
			SERVER.provider.deny = false;
			SERVER.provider.person = new Person("idle-" + UUID.randomUUID(), "Ana", null, null);
			TestBrowser browser = new TestBrowser(base);
			browser.signIn("mock", "/");
			assertTrue(browser.account().getBoolean("signedIn"));
			var made = browser.script("POST", "/api/v1/networks", "{\"name\":\"Mine\"}");
			assertEquals(201, made.statusCode(), made.body());
			TestSocket socket = ShareLinkTest.open(browser, base, new JSONObject(made.body()).getString("id"));
			socket.next("ready");
			TimeUnit.SECONDS.sleep(1);

			List<String> before = asked(database);
			assertFalse(before.isEmpty(), "the pool still holds a connection, whose last question shows");
			TimeUnit.SECONDS.sleep(5);
			assertEquals(before, asked(database));
			assertFalse(socket.closed.isDone());
			socket.ws.abort();
		}
	}

	/** The pool holds a connection for less than the 5 minutes after which a database sleeps, and asks nothing on it. */
	@Test
	void thePoolLetsGoOfTheDatabase() {
		HikariDataSource pool = SERVER.context.getBean(HikariDataSource.class);
		assertEquals(0, pool.getKeepaliveTime(), "a keep-alive is a query");
		assertEquals(0, pool.getMinimumIdle(), "a connection kept in stock is replaced by a new one, again and again");
		assertTrue(pool.getIdleTimeout() > 0 && pool.getIdleTimeout() < Duration.ofMinutes(5).toMillis());
	}

	/** A host stops an unused server, so one that waited an hour for its first clean-up might never do any. */
	@Test
	void aServerCleansUpSoonAfterItsStart() throws Exception {
		String database = newDatabase();
		String kept;
		String old;
		try (ConfigurableApplicationContext context = server(database, "--unbbayes.web.clean-up.first=PT1H")) {
			NetworkService networks = context.getBean(NetworkService.class);
			kept = networks.create();
			old = networks.create();
			JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
			jdbc.update("UPDATE network SET deleted_at = now() - interval '6 days' WHERE id = ?", kept);
			jdbc.update("UPDATE network SET deleted_at = now() - interval '8 days' WHERE id = ?", old);
			jdbc.update("INSERT INTO spring_session (primary_id, session_id, creation_time, last_access_time, max_inactive_interval,"
					+ " expiry_time) VALUES ('p-old', 's-old', 0, 0, 1, 1000)");
		}
		try (ConfigurableApplicationContext context = server(database, "--unbbayes.web.clean-up.first=PT1S")) {
			JdbcTemplate jdbc = context.getBean(JdbcTemplate.class);
			String left = "SELECT (SELECT count(*) FROM spring_session) + (SELECT count(*) FROM network)";
			for (int i = 0; i < 300 && jdbc.queryForObject(left, Integer.class) > 1; i++) {
				TimeUnit.MILLISECONDS.sleep(100);
			}
			assertEquals(List.of(kept), jdbc.queryForList("SELECT id FROM network", String.class));
			assertEquals(0, jdbc.queryForObject("SELECT count(*) FROM spring_session", Integer.class));
		}
	}

	/** An account's row goes only after its networks, and a session's editors only after the session. */
	@Test
	void allCleanUpsRunTogetherInOrder() {
		assertEquals(List.of("NetworkPurge", "GuestRetention", "EndedSessions", "SignedInSockets"),
				SERVER.context.getBeanProvider(HourlyCleanUp.Task.class).orderedStream().map(t -> t.getClass().getSimpleName())
						.toList());
	}
}
