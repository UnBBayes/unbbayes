package unbbayes.web.mcp;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

/** With no token set (the default) the MCP endpoint is not there: 404, even with a bearer header (#851). */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class McpEndpointOffTest {

	@Autowired
	private Environment environment;

	@Test
	void isOffWithoutAToken() throws Exception {
		HttpRequest request = HttpRequest
				.newBuilder(URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + "/mcp"))
				.header("Content-Type", "application/json").header("Authorization", "Bearer ")
				.POST(HttpRequest.BodyPublishers.ofString("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/list\"}")).build();
		assertEquals(404, HttpClient.newHttpClient().send(request, HttpResponse.BodyHandlers.ofString()).statusCode());
	}
}
