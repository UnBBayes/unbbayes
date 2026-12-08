package unbbayes.web.store;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.context.ConfigurableApplicationContext;

import unbbayes.web.WebServerApplication;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpLog;
import unbbayes.web.network.OpRecord;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.SnapshotStore;

/**
 * The slice's "done when" (issue #746, #715): with the postgres profile, a restart of the whole
 * service loses nothing. Two Spring Boot runs share one PostgreSQL in Docker; the second has the
 * same ops, version and posteriors as the first. Needs Docker.
 */
class PostgresRestartTest {

	private final PostgresTestDatabase db = PostgresTestDatabase.get();

	private ConfigurableApplicationContext start() {
		return new SpringApplicationBuilder(WebServerApplication.class).profiles("postgres")
				.run("--server.port=0", "--spring.datasource.url=" + db.container.getJdbcUrl(),
						"--spring.datasource.username=" + db.container.getUsername(),
						"--spring.datasource.password=" + db.container.getPassword(),
						"--unbbayes.web.snapshot-every=3");
	}

	private static OpResult send(NetworkService service, String id, String clientOpId, String action, String args)
			throws Exception {
		OpResult result = service.submit(id, new Op("ana", clientOpId, service.version(id), action,
				args == null ? null : new JSONObject(args))).get(30, TimeUnit.SECONDS);
		assertTrue(result.isAccepted(), result.toJSON().toString());
		return result;
	}

	private static String posteriors(NetworkService service, String id) throws Exception {
		OpResult query = service.submit(id,
				new Op(null, null, 0, "query", new JSONObject("{\"targets\":[\"Rain\",\"WetGrass\"]}")))
				.get(30, TimeUnit.SECONDS);
		assertTrue(query.isAccepted(), query.toJSON().toString());
		return query.result().getJSONObject("data").getJSONArray("posteriors").toString();
	}

	@Test
	void aRestartLosesNothing() throws Exception {
		String id;
		String expected;
		List<OpRecord> ops;
		try (ConfigurableApplicationContext first = start()) {
			assertInstanceOf(PostgresOpLog.class, first.getBean(OpLog.class));
			assertInstanceOf(PostgresSnapshotStore.class, first.getBean(SnapshotStore.class));
			NetworkService service = first.getBean(NetworkService.class);
			id = service.create();
			send(service, id, "c1", "new_network", "{\"name\":\"Garden\"}");
			send(service, id, "c2", "batch", "{\"actions\":["
					+ "{\"action\":\"add_node\",\"args\":{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}},"
					+ "{\"action\":\"add_node\",\"args\":{\"name\":\"WetGrass\",\"states\":[\"yes\",\"no\"]}},"
					+ "{\"action\":\"add_edge\",\"args\":{\"from\":\"Rain\",\"to\":\"WetGrass\"}}]}");
			send(service, id, "c3", "set_cpt", "{\"node\":\"Rain\",\"probabilities\":[0.2,0.8]}");
			send(service, id, "c4", "set_cpt",
					"{\"node\":\"WetGrass\",\"probabilities\":[[0.9,0.1],[0.25,0.75]]}");
			send(service, id, "c5", "set_evidence", "{\"evidence\":{\"WetGrass\":\"yes\"}}");
			expected = posteriors(service, id);
			ops = first.getBean(OpLog.class).read(id, 0);
			assertEquals(5, ops.size());
			assertEquals(3, first.getBean(SnapshotStore.class).latest(id).orElseThrow().version());
		}

		try (ConfigurableApplicationContext second = start()) {
			NetworkService service = second.getBean(NetworkService.class);
			assertEquals(5, service.version(id));
			assertEquals(ops, second.getBean(OpLog.class).read(id, 0));
			assertEquals(expected, posteriors(service, id));
			// P(Rain = yes | WetGrass = yes) = 0.18 / 0.38
			JSONObject rain = new org.json.JSONArray(expected).getJSONObject(0);
			assertEquals(0.18 / 0.38, rain.getJSONArray("probabilities").getDouble(0), 1e-4);
			// a resent op still gets its first answer, from the log
			OpResult resent = send(service, id, "c4", "set_cpt",
					"{\"node\":\"WetGrass\",\"probabilities\":[[0.9,0.1],[0.25,0.75]]}");
			assertTrue(resent.duplicate());
			assertEquals(4, resent.version());
			send(service, id, "c6", "add_node", "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}");
			assertEquals(6, service.version(id));
		}
	}
}
