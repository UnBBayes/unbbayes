package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.Base64;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;

import org.json.JSONObject;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import unbbayes.actions.ActionException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/**
 * The REST API (#747) against a mocked network service: each endpoint calls the service as agreed
 * with slice 2, and each kind of failure gets its status and an {@code {code, message, hint}} body.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class NetworkControllerTest {

	private static final String ID = "n1";

	@Autowired
	private Environment environment;

	@MockitoBean
	private NetworkService networks;

	/** The network the tests use exists; the access check asks that first (#2968). */
	@BeforeEach
	void theNetworkExists() {
		when(networks.ownership(ID)).thenReturn(Optional.of(Ownership.LEGACY));
		// reads count against an address's rate (#3778); the real service always names one
		when(networks.clientOf(any(), any())).thenReturn("127.0.0.1");
	}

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

	private HttpResponse<String> postFile(String path, String fileName, String content) throws Exception {
		String boundary = "----unbbayes-test";
		String body = "--" + boundary + "\r\n" + "Content-Disposition: form-data; name=\"file\"; filename=\""
				+ fileName + "\"\r\n" + "Content-Type: application/octet-stream\r\n\r\n" + content + "\r\n--"
				+ boundary + "--\r\n";
		return http.send(HttpRequest.newBuilder(uri(path))
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString());
	}

	/** The same answer, as logged: a new import is logged, a reused example copy (#1260) is not. */
	private static OpResult logged(OpResult r) {
		return new OpResult(r.status(), r.networkId(), r.version(), r.clientOpId(), true, r.duplicate(), r.result(),
				r.code(), r.message(), r.hint());
	}

	private static CompletableFuture<OpResult> accepted(long version, String action, String summary, JSONObject data) {
		JSONObject result = new JSONObject().put("ok", true).put("action", action).put("summary", summary)
				.put("data", data).put("undoable", false);
		return CompletableFuture.completedFuture(
				new OpResult(OpResult.Status.ACCEPTED, ID, version, null, false, false, result, null, null, null));
	}

	private static CompletableFuture<OpResult> rejected(String code, String message, String hint) {
		return CompletableFuture.completedFuture(
				new OpResult(OpResult.Status.REJECTED, ID, 3, null, false, false, null, code, message, hint));
	}

	private static CompletableFuture<OpResult> exported(long version, String fileName, byte[] content) {
		return accepted(version, "export_network", "Exported", new JSONObject().put("fileName", fileName)
				.put("content", Base64.getEncoder().encodeToString(content)));
	}

	private static Op opNamed(String action) {
		return org.mockito.ArgumentMatchers.argThat(op -> op != null && action.equals(op.action()));
	}

	private static void assertError(HttpResponse<String> response, int status, String code) {
		assertEquals(status, response.statusCode(), response.body());
		JSONObject error = new JSONObject(response.body());
		assertEquals(code, error.getString("code"), response.body());
		assertTrue(error.has("message"), response.body());
	}

	@Test
	void createStartsANamedNetworkAndReturnsIt() throws Exception {
		when(networks.create(any(), eq(Ownership.LEGACY))).thenReturn(ID);
		when(networks.submit(eq(ID), opNamed("new_network")))
				.thenReturn(accepted(1, "new_network", "Started", new JSONObject().put("name", "Diagnosis")));
		when(networks.submit(eq(ID), opNamed("describe_network"))).thenReturn(accepted(1, "describe_network",
				"Diagnosis has 0 nodes and 0 arcs.", new JSONObject().put("name", "Diagnosis")));

		HttpResponse<String> response = postJson("/api/networks", "{\"name\":\"Diagnosis\"}");

		assertEquals(201, response.statusCode(), response.body());
		assertEquals("/api/networks/" + ID, response.headers().firstValue("Location").orElse(null));
		JSONObject body = new JSONObject(response.body());
		assertEquals(ID, body.getString("id"));
		assertEquals(1, body.getLong("version"));
		assertEquals("Diagnosis", body.getJSONObject("data").getString("name"));
		ArgumentCaptor<Op> op = ArgumentCaptor.forClass(Op.class);
		verify(networks, org.mockito.Mockito.times(2)).submit(eq(ID), op.capture());
		Op create = op.getAllValues().get(0);
		assertEquals("new_network", create.action());
		assertEquals("Diagnosis", create.args().getString("name"));
		assertEquals(NetworkController.AUTHOR, create.author());
		assertTrue(create.clientOpId() != null && !create.clientOpId().isEmpty());
		assertEquals(null, op.getAllValues().get(1).clientOpId(), "a read-only action is not logged");
	}

	@Test
	void createWithoutABodyUsesTheDefaultName() throws Exception {
		when(networks.create(any(), eq(Ownership.LEGACY))).thenReturn(ID);
		when(networks.submit(eq(ID), any())).thenReturn(accepted(1, "new_network", "Started", new JSONObject()));

		HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/networks"))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.noBody()).build(),
				HttpResponse.BodyHandlers.ofString());

		assertEquals(201, response.statusCode(), response.body());
		ArgumentCaptor<Op> op = ArgumentCaptor.forClass(Op.class);
		verify(networks, org.mockito.Mockito.times(2)).submit(eq(ID), op.capture());
		assertEquals(NetworkController.DEFAULT_NAME, op.getAllValues().get(0).args().getString("name"));
	}

	@Test
	void createWithABadNameIsABadRequest() throws Exception {
		when(networks.create(any(), eq(Ownership.LEGACY))).thenReturn(ID);
		when(networks.submit(eq(ID), opNamed("new_network")))
				.thenReturn(rejected(ActionException.INVALID_ARGUMENTS, "bad name", "Use letters."));

		HttpResponse<String> response = postJson("/api/networks", "{\"name\":\"1 bad\"}");

		assertError(response, 400, ActionException.INVALID_ARGUMENTS);
		assertEquals("Use letters.", new JSONObject(response.body()).getString("hint"));
	}

	@Test
	void importSendsTheFileToTheServiceAndReturnsTheNetwork() throws Exception {
		String net = "net { }\nnode A { states = (\"yes\" \"no\"); }\n";
		when(networks.importNetwork(anyString(), anyString(), any(), any(), any(), eq(Ownership.LEGACY)))
				.thenReturn(accepted(1, "import_network", "Imported asia.net", new JSONObject().put("name", "asia"))
						.thenApply(NetworkControllerTest::logged));

		HttpResponse<String> response = postFile("/api/networks/import", "asia.net", net);

		assertEquals(201, response.statusCode(), response.body());
		assertEquals("/api/networks/" + ID, response.headers().firstValue("Location").orElse(null));
		assertEquals(1, new JSONObject(response.body()).getLong("version"));
		ArgumentCaptor<byte[]> content = ArgumentCaptor.forClass(byte[].class);
		verify(networks).importNetwork(eq(NetworkController.AUTHOR), eq("asia.net"), content.capture(), any(), isNull(),
				eq(Ownership.LEGACY));
		assertArrayEquals(net.getBytes(StandardCharsets.UTF_8), content.getValue());
	}

	@Test
	void importOfAnUnreadableFileGivesTheServiceError() throws Exception {
		when(networks.importNetwork(anyString(), anyString(), any(), any(), any(), eq(Ownership.LEGACY))).thenReturn(CompletableFuture.completedFuture(
				new OpResult(OpResult.Status.REJECTED, null, -1, null, false, false, null,
						ActionException.UNSUPPORTED_FORMAT, "cannot read a.txt", "Send a .net file.")));

		HttpResponse<String> response = postFile("/api/networks/import", "a.txt", "hello");

		assertError(response, 400, ActionException.UNSUPPORTED_FORMAT);
		assertEquals("Send a .net file.", new JSONObject(response.body()).getString("hint"));
	}

	@Test
	void importWithoutAFileIsABadRequest() throws Exception {
		HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/networks/import"))
				.header("Content-Type", "multipart/form-data; boundary=x")
				.POST(HttpRequest.BodyPublishers.ofString("--x--\r\n")).build(), HttpResponse.BodyHandlers.ofString());

		assertError(response, 400, ActionException.INVALID_ARGUMENTS);
		verify(networks, never()).importNetwork(any(), any(), any(), any(), any(), any());
	}

	@Test
	void readDescribesTheCurrentVersion() throws Exception {
		when(networks.submit(eq(ID), opNamed("describe_network"))).thenReturn(
				accepted(7, "describe_network", "asia has 8 nodes.", new JSONObject().put("nodeCount", 8)));

		HttpResponse<String> response = get("/api/networks/" + ID);

		assertEquals(200, response.statusCode(), response.body());
		JSONObject body = new JSONObject(response.body());
		assertEquals(7, body.getLong("version"));
		assertEquals("asia has 8 nodes.", body.getString("summary"));
		assertEquals(8, body.getJSONObject("data").getInt("nodeCount"));
		verify(networks, never()).readAt(anyString(), anyLong(), anyString(), any());
	}

	@Test
	void readAtAnEarlierVersionReplays() throws Exception {
		when(networks.readAt(eq(ID), eq(2L), eq("describe_network"), any()))
				.thenReturn(accepted(2, "describe_network", "asia has 2 nodes.", new JSONObject()));

		HttpResponse<String> response = get("/api/networks/" + ID + "?version=2");

		assertEquals(200, response.statusCode(), response.body());
		assertEquals(2, new JSONObject(response.body()).getLong("version"));
		verify(networks, never()).submit(anyString(), any());
	}

	@Test
	void readOfANegativeOrNonNumericVersionIsABadRequest() throws Exception {
		assertError(get("/api/networks/" + ID + "?version=-1"), 400, ActionException.INVALID_ARGUMENTS);
		assertError(get("/api/networks/" + ID + "?version=abc"), 400, ActionException.INVALID_ARGUMENTS);
	}

	@Test
	void readOfAnUnknownNetworkIsNotFound() throws Exception {
		when(networks.submit(eq("nope"), any()))
				.thenReturn(rejected(ErrorCodes.UNKNOWN_NETWORK, "no network nope", null));

		assertError(get("/api/networks/nope"), 404, ErrorCodes.UNKNOWN_NETWORK);
	}

	@Test
	void queryPassesTargetsAndWhatIfEvidence() throws Exception {
		when(networks.submit(eq(ID), opNamed("query"))).thenReturn(accepted(4, "query", "P(Cancer = yes) = 0.1",
				new JSONObject().put("posteriors", new org.json.JSONArray())));

		HttpResponse<String> response = postJson("/api/networks/" + ID + "/query",
				"{\"targets\":[\"Cancer\"],\"evidence\":{\"Smoker\":\"yes\"}}");

		assertEquals(200, response.statusCode(), response.body());
		assertEquals(4, new JSONObject(response.body()).getLong("version"));
		ArgumentCaptor<Op> op = ArgumentCaptor.forClass(Op.class);
		verify(networks).submit(eq(ID), op.capture());
		assertEquals("query", op.getValue().action());
		assertEquals(null, op.getValue().clientOpId());
		assertEquals("Cancer", op.getValue().args().getJSONArray("targets").getString(0));
		assertEquals("yes", op.getValue().args().getJSONObject("evidence").getString("Smoker"));
	}

	@Test
	void patchRenamesThroughRenameNetworkAndAnswersWithTheNetwork() throws Exception {
		when(networks.version(ID)).thenReturn(4L);
		when(networks.submit(eq(ID), opNamed("rename_network"))).thenReturn(accepted(5, "rename_network", "Renamed.", new JSONObject().put("name", "Chest clinic")));
		when(networks.submit(eq(ID), opNamed("describe_network"))).thenReturn(accepted(5, "describe_network", "", new JSONObject().put("name", "Chest clinic")));

		HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/networks/" + ID))
				.header("Content-Type", "application/json").method("PATCH", HttpRequest.BodyPublishers.ofString("{\"name\":\"Chest clinic\"}")).build(),
				HttpResponse.BodyHandlers.ofString());

		assertEquals(200, response.statusCode(), response.body());
		assertEquals("Chest clinic", new JSONObject(response.body()).getJSONObject("data").getString("name"));
		ArgumentCaptor<Op> op = ArgumentCaptor.forClass(Op.class);
		verify(networks, org.mockito.Mockito.times(2)).submit(eq(ID), op.capture());
		Op rename = op.getAllValues().get(0);
		assertEquals("rename_network", rename.action());
		assertEquals("Chest clinic", rename.args().getString("name"));
		assertTrue(rename.clientOpId() != null && rename.baseVersion() == 4);
	}

	@Test
	void queryWithoutABodyAsksForAllNodes() throws Exception {
		when(networks.submit(eq(ID), opNamed("query"))).thenReturn(accepted(4, "query", "", new JSONObject()));

		HttpResponse<String> response = http.send(HttpRequest.newBuilder(uri("/api/networks/" + ID + "/query"))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.noBody()).build(),
				HttpResponse.BodyHandlers.ofString());

		assertEquals(200, response.statusCode(), response.body());
		ArgumentCaptor<Op> op = ArgumentCaptor.forClass(Op.class);
		verify(networks).submit(eq(ID), op.capture());
		assertEquals(0, op.getValue().args().length());
	}

	@Test
	void queryAtAnEarlierVersionReplays() throws Exception {
		when(networks.readAt(eq(ID), eq(3L), eq("query"), any())).thenReturn(accepted(3, "query", "", new JSONObject()));

		HttpResponse<String> response = postJson("/api/networks/" + ID + "/query?version=3", "{\"targets\":[\"A\"]}");

		assertEquals(200, response.statusCode(), response.body());
		ArgumentCaptor<JSONObject> args = ArgumentCaptor.forClass(JSONObject.class);
		verify(networks).readAt(eq(ID), eq(3L), eq("query"), args.capture());
		assertEquals("A", args.getValue().getJSONArray("targets").getString(0));
	}

	@Test
	void queryErrorsGetTheirStatuses() throws Exception {
		when(networks.submit(eq(ID), opNamed("query")))
				.thenReturn(rejected(ActionException.UNKNOWN_NODE, "no node X", "describe_network lists them."))
				.thenReturn(rejected(ActionException.IMPOSSIBLE_EVIDENCE, "impossible", null))
				.thenReturn(CompletableFuture.completedFuture(
						new OpResult(OpResult.Status.BUSY, ID, 3, null, false, false, null, null, null, null)))
				.thenReturn(CompletableFuture.failedFuture(new RejectedExecutionException("full")))
				.thenReturn(rejected(ActionException.TOO_LARGE, "too large", null));

		assertError(postJson("/api/networks/" + ID + "/query", "{}"), 400, ActionException.UNKNOWN_NODE);
		assertError(postJson("/api/networks/" + ID + "/query", "{}"), 422, ActionException.IMPOSSIBLE_EVIDENCE);
		assertError(postJson("/api/networks/" + ID + "/query", "{}"), 503, ErrorCodes.BUSY);
		assertError(postJson("/api/networks/" + ID + "/query", "{}"), 503, ErrorCodes.BUSY);
		assertError(postJson("/api/networks/" + ID + "/query", "{}"), 413, ActionException.TOO_LARGE);
	}

	@Test
	void queryWithMalformedJsonIsABadRequest() throws Exception {
		assertError(postJson("/api/networks/" + ID + "/query", "{\"targets\":"), 400,
				ActionException.INVALID_ARGUMENTS);
	}

	@Test
	void exportReturnsTheFileWithItsVersion() throws Exception {
		byte[] content = "net { }\n".getBytes(StandardCharsets.UTF_8);
		when(networks.exportNetwork(ID, "net")).thenReturn(exported(5, "asia.net", content));

		HttpResponse<byte[]> response = http.send(HttpRequest.newBuilder(uri("/api/networks/" + ID + "/export"))
				.GET().build(), HttpResponse.BodyHandlers.ofByteArray());

		assertEquals(200, response.statusCode());
		assertArrayEquals(content, response.body());
		assertEquals("5", response.headers().firstValue("X-Network-Version").orElse(null));
		assertTrue(response.headers().firstValue("Content-Disposition").orElse("").contains("asia.net"));
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("text/plain"));
	}

	@Test
	void exportAsXml() throws Exception {
		when(networks.exportNetwork(ID, "xml"))
				.thenReturn(exported(5, "asia.xml", "<BIF/>".getBytes(StandardCharsets.UTF_8)));

		HttpResponse<String> response = get("/api/networks/" + ID + "/export?format=XML");

		assertEquals(200, response.statusCode(), response.body());
		assertEquals("<BIF/>", response.body());
		assertTrue(response.headers().firstValue("Content-Type").orElse("").startsWith("application/xml"));
	}

	@Test
	void exportInAnUnknownFormatIsABadRequest() throws Exception {
		assertError(get("/api/networks/" + ID + "/export?format=bif"), 400, ActionException.UNSUPPORTED_FORMAT);
		verify(networks, never()).exportNetwork(anyString(), anyString());
	}

	@Test
	void exportOfAnUnknownNetworkIsNotFound() throws Exception {
		when(networks.exportNetwork("nope", "net"))
				.thenReturn(rejected(ErrorCodes.UNKNOWN_NETWORK, "no network nope", null));

		assertError(get("/api/networks/nope/export"), 404, ErrorCodes.UNKNOWN_NETWORK);
	}

	@Test
	void theOpenApiDocumentListsTheEndpoints() throws Exception {
		HttpResponse<String> response = get("/v3/api-docs");

		assertEquals(200, response.statusCode(), response.body());
		JSONObject paths = new JSONObject(response.body()).getJSONObject("paths");
		assertTrue(paths.getJSONObject("/api/networks").has("post"), paths.keySet().toString());
		assertTrue(paths.getJSONObject("/api/networks/import").has("post"), paths.keySet().toString());
		assertTrue(paths.getJSONObject("/api/networks/{id}").has("get"), paths.keySet().toString());
		assertTrue(paths.getJSONObject("/api/networks/{id}/query").has("post"), paths.keySet().toString());
		assertTrue(paths.getJSONObject("/api/networks/{id}/export").has("get"), paths.keySet().toString());
		int ui = get("/swagger-ui.html").statusCode();
		assertTrue(ui == 200 || ui == 302, "Swagger UI: " + ui);
	}
}
