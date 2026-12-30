package unbbayes.web.gallery;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;

/** The gallery's addresses on a server without sign-in (#1339). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.gallery.enabled=true")
class GalleryRestTest {

	@LocalServerPort
	private int port;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> send(String method, String path, String json) throws Exception {
		HttpRequest.Builder request = HttpRequest.newBuilder(URI.create("http://localhost:" + port + path))
				.method(method, json == null ? HttpRequest.BodyPublishers.noBody() : HttpRequest.BodyPublishers.ofString(json));
		if (json != null) {
			request.header("Content-Type", "application/json");
		}
		return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private HttpResponse<String> get(String path) throws Exception {
		return send("GET", path, null);
	}

	@Test
	void theAddressWithoutAVersionLeadsToTheNewestForNow() throws Exception {
		HttpResponse<String> response = get("/g/asia?copy=1");
		assertEquals(302, response.statusCode());
		assertEquals("/g/asia@1?copy=1", response.headers().firstValue("location").orElse(""));
		assertEquals("no-cache", response.headers().firstValue("cache-control").orElse(""));
		assertEquals(404, get("/g/nothing").statusCode());
	}

	@Test
	void aModelIsTheSameForEverybodyAndMayBeKept() throws Exception {
		for (String base : new String[] { "/api/gallery", "/api/v1/gallery" }) {
			HttpResponse<String> response = get(base + "/asia@1");
			assertEquals(200, response.statusCode(), response.body());
			// not for good: the form of the document can change with a release
			assertEquals("max-age=300, public", response.headers().firstValue("cache-control").orElse(""));
			JSONObject model = new JSONObject(response.body());
			assertEquals("Asia (chest clinic)", model.getString("name"));
			assertFalse(model.getString("licence").isBlank());
			assertEquals(8, model.getJSONObject("network").getJSONArray("nodes").length());
			assertEquals(8, model.getJSONObject("tables").length());
			for (String secret : new String[] { "publishedBy", "ownerToken", "networkId" }) {
				assertFalse(response.body().contains(secret), secret);
			}
		}
		assertEquals(404, get("/api/gallery/asia@2").statusCode());
		assertEquals(10, new JSONArray(get("/api/gallery").body()).length());
	}

	/** Oil wildcatter has decisions, which have no table: every model opens all the same. */
	@Test
	void everyModelOpensWithItsResults() throws Exception {
		JSONArray models = new JSONArray(get("/api/gallery").body());
		for (int i = 0; i < models.length(); i++) {
			String ref = models.getJSONObject(i).getString("ref");
			assertEquals(200, get("/api/gallery/" + ref).statusCode(), ref);
			assertEquals(200, get("/api/gallery/" + ref + "/actions/query").statusCode(), ref);
		}
	}

	@Test
	void resultsComeWithTheStartingEvidenceOnly() throws Exception {
		assertTrue(get("/api/gallery/base-rate@1/actions/query").body().contains("0.077"));
		assertEquals(200, get("/api/gallery/oil@1/actions/expected_utilities").statusCode());
		assertEquals(400, get("/api/gallery/asia@1/actions/expected_utilities").statusCode());
		assertEquals(400, get("/api/gallery/asia@1/actions/query?args=%7B%22targets%22%3A%5B%5D%7D").statusCode());
		assertEquals(400, get("/api/gallery/asia@1/actions/add_node").statusCode());
	}

	/** Without sign-in the server can't tell whose a copy is: it never reuses one and lists none. */
	@Test
	void withoutSignInEveryRequestMakesACopyAndNoneIsListed() throws Exception {
		HttpResponse<String> first = send("POST", "/api/networks", "{\"from\":\"asia@1\"}");
		HttpResponse<String> second = send("POST", "/api/v1/networks", "{\"from\":\"asia@1\"}");
		assertEquals(201, first.statusCode(), first.body());
		assertEquals(201, second.statusCode(), second.body());
		assertNotEquals(new JSONObject(first.body()).getString("id"), new JSONObject(second.body()).getString("id"));
		assertTrue(new JSONObject(first.body()).has("ownerToken"));
		assertEquals("[]", get("/api/networks?scope=mine&from=*").body());
		assertEquals(400, send("POST", "/api/networks", "{\"from\":\"asia@9\"}").statusCode());
	}
}
