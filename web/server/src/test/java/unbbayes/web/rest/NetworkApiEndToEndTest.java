package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;

/**
 * The REST API (#747) on the real network service and the in-memory op log: import Asia, query it,
 * edit it, read it at an earlier version, export it, import the export, and reload it from the log.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
		properties = "unbbayes.web.limits.create-per-minute=1000")
class NetworkApiEndToEndTest {

	/** Asia's P(L = yes) with no evidence: 0.5 * 0.1 + 0.5 * 0.01. */
	private static final double P_CANCER = 0.055;
	/** Asia's P(L = yes | S = yes). */
	private static final double P_CANCER_SMOKER = 0.1;
	private static final double EPS = 1e-4;

	@Autowired
	private Environment environment;

	@Autowired
	private NetworkService networks;

	private final HttpClient http = HttpClient.newHttpClient();

	private URI uri(String path) {
		return URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path);
	}

	private HttpResponse<String> get(String path) throws Exception {
		return http.send(HttpRequest.newBuilder(uri(path)).GET().build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> postJson(String path, String json) throws Exception {
		return http.send(HttpRequest.newBuilder(uri(path)).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(json)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> importFile(String fileName, byte[] content) throws Exception {
		return importFile(fileName, content, null);
	}

	/** Imports a file, with the start page's {@code example} part when not null (#1260). */
	private HttpResponse<String> importFile(String fileName, byte[] content, String example) throws Exception {
		String boundary = "----unbbayes-e2e";
		String examplepart = example == null ? ""
				: "--" + boundary + "\r\nContent-Disposition: form-data; name=\"example\"\r\n\r\n" + example + "\r\n";
		byte[] head = (examplepart + "--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + fileName
				+ "\"\r\nContent-Type: application/octet-stream\r\n\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] tail = ("\r\n--" + boundary + "--\r\n").getBytes(StandardCharsets.UTF_8);
		byte[] body = new byte[head.length + content.length + tail.length];
		System.arraycopy(head, 0, body, 0, head.length);
		System.arraycopy(content, 0, body, head.length, content.length);
		System.arraycopy(tail, 0, body, head.length + content.length, tail.length);
		return http.send(HttpRequest.newBuilder(uri("/api/networks/import"))
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofByteArray(body)).build(), HttpResponse.BodyHandlers.ofString());
	}

	private static byte[] asia() throws Exception {
		try (InputStream in = NetworkApiEndToEndTest.class.getResourceAsStream("/networks/asia.net")) {
			return in.readAllBytes();
		}
	}

	private String importAsia() throws Exception {
		HttpResponse<String> response = importFile("asia.net", asia());
		assertEquals(201, response.statusCode(), response.body());
		JSONObject body = new JSONObject(response.body());
		assertEquals(1, body.getLong("version"));
		assertEquals("/api/networks/" + body.getString("id"), response.headers().firstValue("Location").orElse(null));
		return body.getString("id");
	}

	/**
	 * The start page's examples (#1260, #1879): every open of Asia is a new network of its own, answered 201
	 * with its own owner token; the 200 "reopened" answer is gone (the start page reopens the visitor's own copy).
	 */
	@Test
	void anExampleOpenedTwiceIsTwoNetworks() throws Exception {
		HttpResponse<String> first = importFile("asia.net", asia(), "asia");
		assertEquals(201, first.statusCode(), first.body());
		HttpResponse<String> again = importFile("asia.net", asia(), "asia");
		assertEquals(201, again.statusCode(), again.body());
		String id = new JSONObject(first.body()).getString("id");
		String other = new JSONObject(again.body()).getString("id");
		assertNotEquals(id, other);
		assertEquals("/api/networks/" + other, again.headers().firstValue("Location").orElse(null));
		// each visitor gets an owner token of their own (#1283)
		assertTrue(new JSONObject(first.body()).has("ownerToken"));
		assertTrue(new JSONObject(again.body()).has("ownerToken"), again.body());
		assertEquals(400, importFile("asia.net", asia(), "Not An Id").statusCode());
	}

	/** P(node = first state) from a query answer. */
	private static double probability(JSONObject answer, String node) {
		JSONArray posteriors = answer.getJSONObject("data").getJSONArray("posteriors");
		for (int i = 0; i < posteriors.length(); i++) {
			JSONObject posterior = posteriors.getJSONObject(i);
			if (posterior.getString("node").equals(node)) {
				return posterior.getJSONArray("probabilities").getDouble(0);
			}
		}
		throw new AssertionError(node + " not in " + posteriors);
	}

	private JSONObject query(String id, String body, String version) throws Exception {
		HttpResponse<String> response = postJson(
				"/api/networks/" + id + "/query" + (version == null ? "" : "?version=" + version), body);
		assertEquals(200, response.statusCode(), response.body());
		return new JSONObject(response.body());
	}

	@Test
	void importedNetworkReadsAndQueriesLikeTheDesktop() throws Exception {
		String id = importAsia();

		HttpResponse<String> read = get("/api/networks/" + id);
		assertEquals(200, read.statusCode(), read.body());
		JSONObject network = new JSONObject(read.body());
		assertEquals(1, network.getLong("version"));
		assertEquals(8, network.getJSONObject("data").getJSONArray("nodes").length());
		assertTrue(network.getJSONObject("data").isNull("file"), "no server path leaks: " + read.body());

		assertEquals(P_CANCER, probability(query(id, "{\"targets\":[\"L\"]}", null), "L"), EPS);
		assertEquals(P_CANCER_SMOKER,
				probability(query(id, "{\"targets\":[\"L\"],\"evidence\":{\"S\":\"yes\"}}", null), "L"), EPS);
		// the what-if evidence was not kept
		assertEquals(P_CANCER, probability(query(id, "{}", null), "L"), EPS);
	}

	@Test
	void stateAtAnEarlierVersionIgnoresLaterOps() throws Exception {
		String id = importAsia();
		OpResult edit = networks.submit(id, new Op("tester", "op-1", 1, "set_evidence",
				new JSONObject().put("evidence", new JSONObject().put("S", "yes")))).get();
		assertTrue(edit.isAccepted(), edit.toJSON().toString());
		assertEquals(2, edit.version());

		JSONObject now = query(id, "{\"targets\":[\"L\"]}", null);
		assertEquals(2, now.getLong("version"));
		assertEquals(P_CANCER_SMOKER, probability(now, "L"), EPS);

		JSONObject before = query(id, "{\"targets\":[\"L\"]}", "1");
		assertEquals(1, before.getLong("version"));
		assertEquals(P_CANCER, probability(before, "L"), EPS);

		HttpResponse<String> readBefore = get("/api/networks/" + id + "?version=1");
		assertEquals(200, readBefore.statusCode(), readBefore.body());
		assertEquals(1, new JSONObject(readBefore.body()).getLong("version"));

		HttpResponse<String> future = get("/api/networks/" + id + "?version=9");
		assertEquals(400, future.statusCode(), future.body());
		assertEquals(NetworkService.INVALID_OP, new JSONObject(future.body()).getString("code"));
	}

	@Test
	void aClosedNetworkReloadsFromTheLog() throws Exception {
		String id = importAsia();
		networks.close(id);
		assertFalse(networks.isOpen(id));

		assertEquals(P_CANCER, probability(query(id, "{\"targets\":[\"L\"]}", null), "L"), EPS);
		assertTrue(networks.isOpen(id));
	}

	@Test
	void exportedFilesImportAgainWithTheSamePosteriors() throws Exception {
		String id = importAsia();
		for (String format : new String[] { "net", "net.gz", "xml", "dne" }) {
			HttpResponse<byte[]> export = http.send(
					HttpRequest.newBuilder(uri("/api/networks/" + id + "/export?format=" + format)).GET().build(),
					HttpResponse.BodyHandlers.ofByteArray());
			assertEquals(200, export.statusCode(), format);
			assertEquals("1", export.headers().firstValue("X-Network-Version").orElse(null));
			String disposition = export.headers().firstValue("Content-Disposition").orElse("");
			assertTrue(disposition.contains("." + format), disposition);

			HttpResponse<String> again = importFile("again." + format, export.body());
			assertEquals(201, again.statusCode(), format + ": " + again.body());
			String copy = new JSONObject(again.body()).getString("id");
			assertEquals(P_CANCER, probability(query(copy, "{\"targets\":[\"L\"]}", null), "L"), EPS, format);
		}
	}

	@Test
	void listsNetworksByNameTheLatestChangeFirst() throws Exception {
		String asia = importAsia();
		HttpResponse<String> created = postJson("/api/networks", "{\"name\":\"Listed\"}");
		assertEquals(201, created.statusCode(), created.body());
		String empty = new JSONObject(created.body()).getString("id");

		HttpResponse<String> response = get("/api/networks?limit=200");
		assertEquals(200, response.statusCode(), response.body());
		JSONArray list = new JSONArray(response.body());
		int asiaAt = -1;
		int emptyAt = -1;
		for (int i = 0; i < list.length(); i++) {
			JSONObject entry = list.getJSONObject(i);
			if (entry.getString("id").equals(asia)) {
				asiaAt = i;
				assertEquals("Chest-clinic", entry.getString("name"));
				assertEquals(1, entry.getLong("version"));
				assertTrue(entry.getString("lastChange").endsWith("Z"), entry.toString());
			} else if (entry.getString("id").equals(empty)) {
				emptyAt = i;
				assertEquals("Listed", entry.getString("name"));
			}
		}
		assertTrue(emptyAt >= 0 && asiaAt > emptyAt, "the newer network comes first: " + response.body());

		assertEquals(400, get("/api/networks?limit=0").statusCode());
		assertEquals(400, get("/api/networks?limit=201").statusCode());
	}

	@Test
	void createdNetworkCanBeExported() throws Exception {
		HttpResponse<String> created = postJson("/api/networks", "{\"name\":\"Empty\"}");
		assertEquals(201, created.statusCode(), created.body());
		JSONObject body = new JSONObject(created.body());
		assertEquals(1, body.getLong("version"));
		assertEquals("Empty", body.getJSONObject("data").getString("name"));

		HttpResponse<String> export = get("/api/networks/" + body.getString("id") + "/export");
		assertEquals(200, export.statusCode(), export.body());
		assertTrue(export.headers().firstValue("Content-Disposition").orElse("").contains("Empty.net"));
	}

	@Test
	void badFilesAndUnknownNetworksGetErrors() throws Exception {
		HttpResponse<String> wrongType = importFile("notes.txt", "hello".getBytes(StandardCharsets.UTF_8));
		assertEquals(400, wrongType.statusCode(), wrongType.body());
		assertEquals("unsupported_format", new JSONObject(wrongType.body()).getString("code"));

		HttpResponse<String> garbage = importFile("broken.net", "this is not a network {".getBytes(StandardCharsets.UTF_8));
		assertEquals(400, garbage.statusCode(), garbage.body());
		assertEquals("io_error", new JSONObject(garbage.body()).getString("code"));

		assertEquals(404, get("/api/networks/no-such-id").statusCode());
		assertEquals(404, get("/api/networks/no-such-id/export").statusCode());
		assertEquals(404, postJson("/api/networks/no-such-id/query", "{}").statusCode());

		String id = importAsia();
		HttpResponse<String> unknownNode = postJson("/api/networks/" + id + "/query", "{\"targets\":[\"Nope\"]}");
		assertEquals(400, unknownNode.statusCode(), unknownNode.body());
		assertEquals("unknown_node", new JSONObject(unknownNode.body()).getString("code"));
	}

	@Test
	void clientsCannotSendTheImportOp() throws Exception {
		String id = importAsia();
		OpResult result = networks.submit(id, new Op("tester", "op-x", 1, NetworkService.IMPORT,
				new JSONObject().put("fileName", "a.net").put("content", ""))).get();
		assertEquals(OpResult.Status.REJECTED, result.status());
		assertEquals(NetworkService.NOT_ALLOWED, result.code());
	}
}
