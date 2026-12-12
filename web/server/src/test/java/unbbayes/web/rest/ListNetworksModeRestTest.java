package unbbayes.web.rest;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;
import unbbayes.web.network.NetworkService.ListMode;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;

/**
 * {@code unbbayes.web.list-networks} (#1332): with no login a network is as private as its id, so a
 * public instance must not hand every id out. {@code all} lists everything (your own computer),
 * {@code gallery} only the example copies nobody has edited, {@code none} nothing; whatever the
 * list shows, every network stays reachable by its id, and a typo lists nothing.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ListNetworksModeRestTest {

	private static final Path ASIA = Path.of("../../examples/bn/net/asia.net");

	@Autowired
	private Environment environment;

	@Autowired
	private NetworkService networks;

	private final HttpClient http = HttpClient.newHttpClient();

	@AfterEach
	void backToAll() {
		networks.setListNetworks("all");
	}

	private HttpRequest.Builder request(String path) {
		return HttpRequest.newBuilder(
				URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path));
	}

	private HttpResponse<String> send(HttpRequest request) throws Exception {
		return http.send(request, HttpResponse.BodyHandlers.ofString());
	}

	private String createNetwork(String name) throws Exception {
		HttpResponse<String> created = send(request("/api/networks").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"" + name + "\"}")).build());
		assertEquals(201, created.statusCode(), created.body());
		return new JSONObject(created.body()).getString("id");
	}

	/** Opens the Asia example as the start page does: an import that carries the example's id. */
	private String openExample() throws Exception {
		String boundary = "----ub1332";
		String body = "--" + boundary + "\r\nContent-Disposition: form-data; name=\"example\"\r\n\r\nasia\r\n--" + boundary
				+ "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"asia.net\"\r\nContent-Type: text/plain\r\n\r\n"
				+ Files.readString(ASIA, StandardCharsets.ISO_8859_1) + "\r\n--" + boundary + "--\r\n";
		HttpResponse<String> response = send(request("/api/networks/import")
				.header("Content-Type", "multipart/form-data; boundary=" + boundary)
				.POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.ISO_8859_1)).build());
		assertTrue(response.statusCode() == 201 || response.statusCode() == 200, response.body());
		return new JSONObject(response.body()).getString("id");
	}

	private Set<String> listed() throws Exception {
		HttpResponse<String> response = send(request("/api/networks").GET().build());
		assertEquals(200, response.statusCode(), response.body());
		JSONArray list = new JSONArray(response.body());
		Set<String> ids = new HashSet<>();
		for (int i = 0; i < list.length(); i++) {
			ids.add(list.getJSONObject(i).getString("id"));
		}
		return ids;
	}

	@Test
	void allListsEveryNetworkByDefault() throws Exception {
		String mine = createNetwork("Private_model");
		assertEquals(ListMode.ALL, networks.listMode());
		assertTrue(listed().contains(mine));
	}

	@Test
	void galleryListsOnlyUneditedExampleCopiesAndEveryNetworkStaysReachableById() throws Exception {
		String mine = createNetwork("Private_model");
		String example = openExample();
		networks.setListNetworks("gallery");

		Set<String> ids = listed();
		assertTrue(ids.contains(example), "an unedited example copy is the gallery");
		assertTrue(!ids.contains(mine), "a user's network is not listed");
		// unlisted is not locked: its link still opens it
		assertEquals(200, send(request("/api/networks/" + mine).GET().build()).statusCode());

		// the first edit takes an example's copy off the list too
		OpResult edited = networks.submit(example, new Op("test", "c1", 1, "add_node",
				new JSONObject().put("name", "Extra").put("states", new JSONArray().put("yes").put("no")))).get(30, TimeUnit.SECONDS);
		assertTrue(edited.isAccepted(), String.valueOf(edited.message()));
		assertTrue(!listed().contains(example), "an edited example copy is no longer listed");
	}

	@Test
	void noneListsNothing() throws Exception {
		createNetwork("Private_model");
		networks.setListNetworks("none");
		assertTrue(listed().isEmpty());
	}

	@Test
	void aTypoListsNothingRatherThanEverything() throws Exception {
		createNetwork("Private_model");
		networks.setListNetworks("galery");
		assertEquals(ListMode.NONE, networks.listMode());
		assertTrue(listed().isEmpty());
	}
}
