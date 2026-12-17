package unbbayes.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Map;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.info.BuildProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/** The service starts on a real port, is healthy, and runs on the core's action layer (#715). */
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebServerApplicationTest {

	@Autowired
	private Environment environment;

	private final HttpClient http = HttpClient.newHttpClient();

	private HttpResponse<String> get(String path) throws Exception {
		String port = environment.getRequiredProperty("local.server.port");
		return http.send(HttpRequest.newBuilder(URI.create("http://localhost:" + port + path)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
	}

	/**
	 * A user who starts the jar alone sees no WARN or ERROR line at start-up that they did not cause (#2103): the
	 * missing plug-in folder is information, and SpringDoc's two settings are explicit.
	 */
	@Test
	void startsWithoutWarnings(CapturedOutput output) {
		String log = output.getAll();
		assertTrue(log.contains("Started WebServerApplicationTest"), "the log should show the start: " + log);
		for (String line : log.split("\\R")) {
			// Spring's test harness (not the service) warns when two org.json jars are on the test class path; a user's jar has one
			if (line.contains("DuplicateJsonObjectContextCustomizer")) {
				continue;
			}
			assertFalse(line.contains(" WARN ") || line.contains(" ERROR ") || line.contains("[WARNING]"), "start-up logged: " + line);
		}
	}

	@Test
	void healthIsUp() throws Exception {
		HttpResponse<String> response = get("/actuator/health");
		assertEquals(200, response.statusCode());
		assertEquals("UP", new JSONObject(response.body()).getString("status"));
	}

	@Test
	void infoListsTheActionLayerAndBuffersAreOff() throws Exception {
		HttpResponse<String> response = get("/api/info");
		assertEquals(200, response.statusCode());
		JSONObject info = new JSONObject(response.body());
		JSONArray actions = info.getJSONArray("actions");
		assertTrue(actions.toList().contains("query"), actions.toString());
		assertTrue(actions.toList().contains("set_evidence"), actions.toString());
		assertTrue(info.getBoolean("staticBuffersOff"));
		// the versions come from META-INF/build-info.properties (#973)
		assertEquals(WebVersionTest.pomVersion(), info.getString("version"));
		assertTrue(info.getString("coreVersion").startsWith("4."), info.toString());
	}

	/**
	 * The build's commit (#1392): a short sha, or "unknown" for a build without git. The endpoint
	 * needs no sign-in and no per-client limit: a monitor polling it many times is never refused.
	 */
	@Test
	void infoShowsTheBuildCommitAndIsNeverRateLimited() throws Exception {
		for (int i = 0; i < 200; i++) {
			HttpResponse<String> response = get("/api/info");
			assertEquals(200, response.statusCode(), "poll " + i);
			assertEquals(null, response.headers().firstValue("Retry-After").orElse(null));
			JSONObject info = new JSONObject(response.body());
			assertTrue(info.getString("version").length() > 0, info.toString());
			assertTrue(info.getString("commit").matches("[0-9a-f]{4,40}|unknown"), info.toString());
		}
	}

	/** A commit that is not a plain token is never echoed, whatever the build put there. */
	@Test
	void aBuildCommitThatIsNotAPlainTokenShowsAsUnknown() {
		for (String odd : new String[] { "abc\" <script>", "", "x".repeat(41) }) {
			java.util.Properties properties = new java.util.Properties();
			properties.setProperty("commit", odd);
			StaticListableBeanFactory beans = new StaticListableBeanFactory(Map.of("build", new BuildProperties(properties)));
			InfoController controller = new InfoController(beans.getBeanProvider(BuildProperties.class),
					new StaticListableBeanFactory().getBeanProvider(NetworkService.class), "", true);
			assertEquals("unknown", controller.info().get("commit"), odd);
		}
		java.util.Properties good = new java.util.Properties();
		good.setProperty("commit", "dffde0edc");
		StaticListableBeanFactory beans = new StaticListableBeanFactory(Map.of("build", new BuildProperties(good)));
		assertEquals("dffde0edc", new InfoController(beans.getBeanProvider(BuildProperties.class),
				new StaticListableBeanFactory().getBeanProvider(NetworkService.class), "", true).info().get("commit"));
	}
}
