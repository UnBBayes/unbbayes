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
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/**
 * The /api/v1 OpenAPI document (ADR #1315 §1 and §4, #1463) is checked in at
 * {@code web/server/api/openapi-v1.json}, written with sorted keys and two-space indents, and must equal
 * what this server generates: an API change shows in the PR as a change to that file, and CI's oasdiff
 * check compares it with the base branch's (a breaking change fails).
 * <p>
 * After an intended change, regenerate it: {@code mvn -f web/server/pom.xml test
 * -Dtest=OpenApiV1DocumentTest -Dunbbayes.openapi.update=true}.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class OpenApiV1DocumentTest {

	/** The checked-in document, relative to web/server (Maven's working directory for this module). */
	static final Path CHECKED_IN = Path.of("api", "openapi-v1.json");

	@Autowired
	private Environment environment;

	@Test
	void theCheckedInDocumentIsTheGeneratedOne() throws Exception {
		HttpResponse<String> response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(URI.create(
				"http://localhost:" + environment.getRequiredProperty("local.server.port") + "/api/v1/openapi.json"))
				.GET().build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(200, response.statusCode(), response.body());
		JSONObject document = new JSONObject(response.body());

		// only the v1 paths, and a relative server, so the file does not depend on where it was generated
		for (String path : document.getJSONObject("paths").keySet()) {
			assertTrue(path.startsWith(ApiV1.PREFIX + "/"), "not a v1 path: " + path);
		}
		assertEquals("/", document.getJSONArray("servers").getJSONObject(0).getString("url"));

		String generated = canonical(document, "") + "\n";
		if (Boolean.getBoolean("unbbayes.openapi.update")) {
			Files.writeString(CHECKED_IN, generated, StandardCharsets.UTF_8);
		}
		assertTrue(Files.exists(CHECKED_IN), "missing " + CHECKED_IN + "; generate it with -Dunbbayes.openapi.update=true");
		assertEquals(Files.readString(CHECKED_IN, StandardCharsets.UTF_8), generated,
				"web/server/api/openapi-v1.json is not the generated document; after an intended API change, "
						+ "regenerate it with -Dunbbayes.openapi.update=true and commit it");
	}

	/** JSON with object keys sorted and two-space indents: the same document always gives the same text. */
	static String canonical(Object value, String indent) {
		String inner = indent + "  ";
		if (value instanceof JSONObject object) {
			if (object.isEmpty()) {
				return "{}";
			}
			List<String> keys = new ArrayList<>(object.keySet());
			Collections.sort(keys);
			StringBuilder out = new StringBuilder("{\n");
			for (int i = 0; i < keys.size(); i++) {
				out.append(inner).append(JSONObject.quote(keys.get(i))).append(": ")
						.append(canonical(object.get(keys.get(i)), inner)).append(i + 1 < keys.size() ? ",\n" : "\n");
			}
			return out.append(indent).append('}').toString();
		}
		if (value instanceof JSONArray array) {
			if (array.isEmpty()) {
				return "[]";
			}
			StringBuilder out = new StringBuilder("[\n");
			for (int i = 0; i < array.length(); i++) {
				out.append(inner).append(canonical(array.get(i), inner)).append(i + 1 < array.length() ? ",\n" : "\n");
			}
			return out.append(indent).append(']').toString();
		}
		if (value instanceof String string) {
			return JSONObject.quote(string);
		}
		return JSONObject.valueToString(value);
	}
}
