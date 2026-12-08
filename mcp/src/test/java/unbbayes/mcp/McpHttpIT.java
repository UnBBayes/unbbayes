package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

/**
 * End to end over HTTP (#724): starts the packaged jar with {@code --http 0}, reads the endpoint
 * and the generated token from stderr, as a user would, and runs initialize, open_network and
 * query with the JDK's HTTP client. Also checks that stdout stays empty: with HTTP the protocol
 * does not use it, and nothing else may write there. Runs in {@code mvn verify} (failsafe).
 */
public class McpHttpIT {

	private static final Pattern ENDPOINT = Pattern.compile("serving Streamable HTTP at (http://\\S+/mcp);");
	private static final Pattern TOKEN = Pattern.compile("Authorization: Bearer (\\S+)");

	private Process process;
	private final ByteArrayOutputStream stdout = new ByteArrayOutputStream();
	private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();

	@After
	public void stop() {
		if (process != null) {
			process.destroyForcibly();
		}
	}

	private void pump(InputStream in, ByteArrayOutputStream sink) {
		Thread thread = new Thread(() -> {
			byte[] buffer = new byte[8192];
			int read;
			try {
				while ((read = in.read(buffer)) >= 0) {
					synchronized (sink) {
						sink.write(buffer, 0, read);
					}
				}
			} catch (Exception e) {
				// the process ended
			}
		});
		thread.setDaemon(true);
		thread.start();
	}

	private static String text(ByteArrayOutputStream sink) {
		synchronized (sink) {
			return new String(sink.toByteArray(), StandardCharsets.UTF_8);
		}
	}

	/** Waits up to 30 s for the pattern on stderr and returns its first group. */
	private String awaitStderr(Pattern pattern) throws InterruptedException {
		for (int i = 0; i < 300; i++) {
			Matcher matcher = pattern.matcher(text(stderr));
			if (matcher.find()) {
				return matcher.group(1);
			}
			assertTrue("the server stopped; stderr:\n" + text(stderr), process.isAlive());
			Thread.sleep(100);
		}
		throw new AssertionError("not on stderr: " + pattern + "\n" + text(stderr));
	}

	@Test
	public void testJarOverHttp() throws Exception {
		String jar = System.getProperty("unbbayes.mcp.jar", "target/unbbayes-mcp.jar");
		assertTrue("build the jar first (mvn verify): " + jar, new File(jar).isFile());
		List<String> command = new ArrayList<String>();
		command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
		command.add("-Djava.awt.headless=true");
		command.add("-jar");
		command.add(jar);
		command.add("--root");
		command.add(Fixtures.root().toString());
		command.add("--http");
		command.add("0");
		command.add("--debug"); // the core's debug output must not reach stdout either
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.environment().remove(ServerConfig.TOKEN_ENV); // so the server makes a token
		builder.environment().remove("JAVA_TOOL_OPTIONS");
		process = builder.start();
		process.getOutputStream().close();
		pump(process.getInputStream(), stdout);
		pump(process.getErrorStream(), stderr);

		URI endpoint = URI.create(awaitStderr(ENDPOINT));
		String token = awaitStderr(TOKEN);
		assertEquals(43, token.length());

		HttpClient client = HttpClient.newHttpClient();
		JSONObject init = post(client, endpoint, token, new JSONObject().put("jsonrpc", "2.0").put("id", 1)
				.put("method", "initialize").put("params", new JSONObject().put("protocolVersion", "2025-11-25")));
		assertEquals("2025-11-25", init.getJSONObject("result").getString("protocolVersion"));
		JSONObject opened = post(client, endpoint, token, toolCall(2, "open_network",
				new JSONObject().put("path", "asia.net")));
		assertFalse(opened.toString(), opened.getJSONObject("result").getBoolean("isError"));
		JSONObject query = post(client, endpoint, token, toolCall(3, "query", new JSONObject()
				.put("evidence", new JSONObject().put("A", "yes")).put("targets", new JSONArray().put("T"))));
		assertEquals(0.05, query.getJSONObject("result").getJSONObject("structuredContent").getJSONObject("data")
				.getJSONArray("posteriors").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);

		// without the token: refused
		HttpResponse<String> refused = client.send(HttpRequest.newBuilder(endpoint).header("Content-Type",
				"application/json").POST(HttpRequest.BodyPublishers.ofString("{}")).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(401, refused.statusCode());

		assertEquals("stdout must stay empty with --http", "", text(stdout).replaceAll("(?m)^Picked up .*\\R", ""));
	}

	private static JSONObject toolCall(int id, String name, JSONObject arguments) {
		return new JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", "tools/call")
				.put("params", new JSONObject().put("name", name).put("arguments", arguments));
	}

	private static JSONObject post(HttpClient client, URI endpoint, String token, JSONObject message) throws Exception {
		HttpResponse<String> response = client.send(HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(60))
				.header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream")
				.header("Authorization", "Bearer " + token).POST(HttpRequest.BodyPublishers.ofString(message.toString()))
				.build(), HttpResponse.BodyHandlers.ofString());
		assertEquals(response.body(), 200, response.statusCode());
		JSONObject json = new JSONObject(response.body());
		assertNotNull(json);
		return json;
	}
}
