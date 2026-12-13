package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/**
 * REST v1's action endpoints (ADR #1315 section 2, #1465): the catalogue, running read-only actions and
 * edits, Idempotency-Key replays, If-Match, ?version on reads, the batch cap and refused actions.
 */
// its own context and create limit, so its networks do not spend the shared context's per-address limit
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = { "unbbayes.web.limits.create-per-minute=1000", "unbbayes.web.limits.body-bytes=4194304" })
class ActionsRestTest {

	private static final String RAIN = "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"]}";

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(
				URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path));
	}

	private HttpResponse<String> send(HttpRequest request) throws Exception {
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> post(String path, String json, String... headers) throws Exception {
		HttpRequest.Builder builder = request(path).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json));
		for (int i = 0; i < headers.length; i += 2) {
			builder.header(headers[i], headers[i + 1]);
		}
		return send(builder.build());
	}

	private String network() throws Exception {
		return new JSONObject(post("/api/v1/networks", "{\"name\":\"Actions\"}").body()).getString("id");
	}

	private String action(String id, String name) {
		return "/api/v1/networks/" + id + "/actions/" + name;
	}

	private int nodes(String id) throws Exception {
		JSONObject described = new JSONObject(send(request("/api/v1/networks/" + id).GET().build()).body());
		return described.getJSONObject("data").getJSONArray("nodes").length();
	}

	@Test
	void theCatalogueListsTheActionsTheServerRuns() throws Exception {
		HttpResponse<String> response = send(request("/api/v1/actions").GET().build());
		assertEquals(200, response.statusCode(), response.body());
		JSONArray list = new JSONArray(response.body());
		List<String> names = new ArrayList<>();
		for (int i = 0; i < list.length(); i++) {
			JSONObject entry = list.getJSONObject(i);
			names.add(entry.getString("name"));
			assertTrue(entry.has("argumentsSchema") && entry.has("description"), entry.toString());
			if (entry.getString("name").equals("query")) {
				assertTrue(entry.getBoolean("readOnly"));
			}
			if (entry.getString("name").equals("add_node")) {
				assertFalse(entry.getBoolean("readOnly"));
			}
		}
		List<String> sorted = new ArrayList<>(names);
		sorted.sort(null);
		assertEquals(sorted, names, "sorted by name");
		for (String refused : NetworkService.REFUSED) {
			assertFalse(names.contains(refused), refused);
		}
		for (String making : ActionsController.NOT_ON_A_NETWORK) {
			assertFalse(names.contains(making), making);
		}
		assertTrue(names.contains("batch") && names.contains("set_evidence"), names.toString());
	}

	@Test
	void anEditAppliesOnceUnderItsIdempotencyKey() throws Exception {
		String id = network();
		String key = UUID.randomUUID().toString();
		HttpResponse<String> first = post(action(id, "add_node"), RAIN, "Idempotency-Key", key);
		assertEquals(200, first.statusCode(), first.body());
		long version = new JSONObject(first.body()).getLong("version");
		// the network's ETag form, the same as GET /networks/{id} sends (#1466 follow-up)
		String etag = first.headers().firstValue("ETag").orElse("");
		assertTrue(etag.matches("\"" + version + "\\.[0-9a-f]{8}\""), etag);
		assertEquals(etag, send(request("/api/v1/networks/" + id).GET().build()).headers().firstValue("ETag").orElse(null),
				"an edit and a read of the same version send the same ETag");

		HttpResponse<String> retry = post(action(id, "add_node"), RAIN, "Idempotency-Key", key);
		assertEquals(200, retry.statusCode(), retry.body());
		assertEquals(version, new JSONObject(retry.body()).getLong("version"), "the first result, not a second edit");
		assertEquals(1, nodes(id));

		HttpResponse<String> bad = post(action(id, "add_node"), RAIN, "Idempotency-Key", "not-a-uuid");
		assertEquals(400, bad.statusCode(), bad.body());
		assertEquals("invalid_arguments", new JSONObject(bad.body()).getString("code"));
	}

	@Test
	void aKeyReusedForAnotherCallIsRefusedNotReplayed() throws Exception {
		String id = network();
		String key = UUID.randomUUID().toString();
		assertEquals(200, post(action(id, "add_node"), RAIN, "Idempotency-Key", key).statusCode());

		HttpResponse<String> otherArgs = post(action(id, "add_node"), "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}",
				"Idempotency-Key", key);
		assertEquals(422, otherArgs.statusCode(), otherArgs.body());
		assertEquals("idempotency_key_reused", new JSONObject(otherArgs.body()).getString("code"));
		assertEquals("add_node", new JSONObject(otherArgs.body()).getString("action"));

		HttpResponse<String> otherAction = post(action(id, "rename_node"), "{\"node\":\"Rain\",\"name\":\"Storm\"}",
				"Idempotency-Key", key);
		assertEquals(422, otherAction.statusCode(), otherAction.body());
		assertEquals(1, nodes(id), "neither second call was applied, and neither answered success");

		// the very same call is still a replay
		assertEquals(200, post(action(id, "add_node"), RAIN, "Idempotency-Key", key).statusCode());
	}

	/** Two edits racing with the same If-Match: the network's executor lets exactly one through. */
	@Test
	void concurrentEditsWithTheSameIfMatchGetOneSuccessAndOneStale() throws Exception {
		String id = network();
		long version = new JSONObject(send(request("/api/v1/networks/" + id).GET().build()).body()).getLong("version");
		List<CompletableFuture<HttpResponse<String>>> racing = new ArrayList<>();
		for (String name : new String[] { "Left", "Right" }) {
			racing.add(http.sendAsync(request(action(id, "add_node")).header("Content-Type", "application/json")
					.header("If-Match", "\"" + version + "\"").POST(HttpRequest.BodyPublishers.ofString(
							"{\"name\":\"" + name + "\",\"states\":[\"a\",\"b\"]}")).build(),
					HttpResponse.BodyHandlers.ofString()));
		}
		List<Integer> statuses = new ArrayList<>();
		for (CompletableFuture<HttpResponse<String>> one : racing) {
			statuses.add(one.get().statusCode());
		}
		statuses.sort(null);
		assertEquals(List.of(200, 412), statuses);
		assertEquals(1, nodes(id));
	}

	@Test
	void aBatchIsAllOrNothingAndCannotHoldABatch() throws Exception {
		String id = network();
		long version = new JSONObject(send(request("/api/v1/networks/" + id).GET().build()).body()).getLong("version");
		JSONObject add = new JSONObject().put("action", "add_node").put("args", new JSONObject(RAIN));
		HttpResponse<String> failing = post(action(id, "batch"),
				new JSONObject().put("actions", new JSONArray().put(add).put(add)).toString());
		assertEquals(400, failing.statusCode(), failing.body());
		assertEquals("batch", new JSONObject(failing.body()).getString("action"));
		assertEquals(0, nodes(id), "the first add was taken back");
		assertEquals(version, new JSONObject(send(request("/api/v1/networks/" + id).GET().build()).body()).getLong("version"));

		// 200 batches of 200 calls: refused before it reaches the network, not 40,000 calls in one slot
		JSONArray inner = new JSONArray();
		for (int i = 0; i < ActionsController.BATCH_LIMIT; i++) {
			inner.put(new JSONObject().put("action", "describe_network").put("args", new JSONObject()));
		}
		JSONArray outer = new JSONArray();
		for (int i = 0; i < ActionsController.BATCH_LIMIT; i++) {
			outer.put(new JSONObject().put("action", "batch").put("args", new JSONObject().put("actions", inner)));
		}
		HttpResponse<String> nested = post(action(id, "batch"), new JSONObject().put("actions", outer).toString());
		assertEquals(400, nested.statusCode(), nested.body());
		JSONObject error = new JSONObject(nested.body());
		assertEquals("invalid_arguments", error.getString("code"));
		assertTrue(error.getString("message").contains("inside another batch"), nested.body());
	}

	@Test
	void ifMatchRefusesAStaleEditButNotARetry() throws Exception {
		String id = network();
		long version = new JSONObject(send(request("/api/v1/networks/" + id).GET().build()).body()).getLong("version");
		String key = UUID.randomUUID().toString();
		HttpResponse<String> applied = post(action(id, "add_node"), RAIN, "If-Match", "\"" + version + "\"",
				"Idempotency-Key", key);
		assertEquals(200, applied.statusCode(), applied.body());

		// the same key again, with the now stale If-Match: a retry gets its first result
		HttpResponse<String> retry = post(action(id, "add_node"), RAIN, "If-Match", "\"" + version + "\"",
				"Idempotency-Key", key);
		assertEquals(200, retry.statusCode(), retry.body());

		HttpResponse<String> stale = post(action(id, "add_node"), "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}",
				"If-Match", "\"" + version + "\"");
		assertEquals(412, stale.statusCode(), stale.body());
		JSONObject error = new JSONObject(stale.body());
		assertEquals("stale_version", error.getString("code"));
		assertEquals("add_node", error.getString("action"));
		assertEquals(1, nodes(id));

		assertEquals(200, post(action(id, "add_node"), "{\"name\":\"Sprinkler\",\"states\":[\"on\",\"off\"]}",
				"If-Match", "*").statusCode());
		HttpResponse<String> bad = post(action(id, "add_node"), RAIN, "If-Match", "twelve");
		assertEquals(400, bad.statusCode());
		// the message names both forms (#1466 follow-up)
		String message = new JSONObject(bad.body()).getString("message");
		assertTrue(message.contains("\"<version>\"") && message.contains("\"<version>.<engine tag>\""), message);
	}

	@Test
	void aReadOnlyActionRunsOnAnEarlierVersionAndAnEditCannot() throws Exception {
		String id = network();
		post(action(id, "add_node"), RAIN);
		HttpResponse<String> now = post(action(id, "describe_network"), "");
		assertEquals(200, now.statusCode(), now.body());
		assertEquals(1, new JSONObject(now.body()).getJSONObject("data").getJSONArray("nodes").length());

		HttpResponse<String> before = post(action(id, "describe_network") + "?version=1", "");
		assertEquals(200, before.statusCode(), before.body());
		assertEquals(0, new JSONObject(before.body()).getJSONObject("data").getJSONArray("nodes").length());

		HttpResponse<String> edit = post(action(id, "add_node") + "?version=1", RAIN);
		assertEquals(400, edit.statusCode(), edit.body());
	}

	@Test
	void refusedUnknownAndOversizedCallsAreRefused() throws Exception {
		String id = network();
		HttpResponse<String> undo = post(action(id, "undo"), "");
		assertEquals(400, undo.statusCode(), undo.body());
		assertEquals("not_allowed", new JSONObject(undo.body()).getString("code"));
		HttpResponse<String> unknown = post(action(id, "fly"), "");
		assertEquals("unknown_action", new JSONObject(unknown.body()).getString("code"));
		HttpResponse<String> create = post(action(id, "new_network"), "");
		assertEquals("not_allowed", new JSONObject(create.body()).getString("code"));
		assertEquals(400, post(action(id, "query"), "not json").statusCode());

		JSONArray calls = new JSONArray();
		for (int i = 0; i <= ActionsController.BATCH_LIMIT; i++) {
			calls.put(new JSONObject().put("action", "describe_network").put("args", new JSONObject()));
		}
		HttpResponse<String> batch = post(action(id, "batch"), new JSONObject().put("actions", calls).toString());
		assertEquals(400, batch.statusCode(), batch.body());
		JSONObject error = new JSONObject(batch.body());
		assertEquals("batch_too_long", error.getString("code"));
		assertEquals(ActionsController.BATCH_LIMIT, error.getJSONObject("details").getInt("limit"));

		HttpResponse<String> missing = post(action("no-such-network", "query"), "{\"targets\":[]}");
		assertEquals(404, missing.statusCode(), missing.body());
		assertFalse(new JSONObject(missing.body()).has("action"));

		assertEquals(404, post("/api/networks/" + id + "/actions/query", "{}").statusCode(), "v1 only");
	}
}
