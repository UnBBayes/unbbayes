package unbbayes.assistant;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

/**
 * Tests {@link Transport#DEFAULT} against a server on this machine (issue #488): the request
 * method, headers and body, and error bodies. No outside network.
 */
public class TransportTest {

	private HttpServer server;
	private String base;

	@Before
	public void start() throws IOException {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/echo", exchange -> {
			ByteArrayOutputStream body = new ByteArrayOutputStream();
			InputStream in = exchange.getRequestBody();
			byte[] buffer = new byte[1024];
			for (int n; (n = in.read(buffer)) > 0;) {
				body.write(buffer, 0, n);
			}
			String reply = exchange.getRequestMethod() + "|" + exchange.getRequestHeaders().getFirst("Authorization")
					+ "|" + exchange.getRequestHeaders().getFirst("Content-Type") + "|"
					+ new String(body.toByteArray(), StandardCharsets.UTF_8);
			send(exchange, 200, reply);
		});
		server.createContext("/denied", exchange -> send(exchange, 401, "{\"error\": \"no\"}"));
		server.start();
		base = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	private static void send(com.sun.net.httpserver.HttpExchange exchange, int status, String text)
			throws IOException {
		byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
		exchange.sendResponseHeaders(status, bytes.length);
		OutputStream out = exchange.getResponseBody();
		out.write(bytes);
		out.close();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	@Test
	public void postsJsonWithHeaders() throws IOException {
		Transport.Response response = Transport.DEFAULT.send("POST", base + "/echo",
				Collections.singletonMap("Authorization", "Bearer k"), "{\"a\": \"ação\"}", 5000);
		assertEquals(200, response.getStatus());
		assertEquals("POST|Bearer k|application/json; charset=utf-8|{\"a\": \"ação\"}", response.getBody());
	}

	@Test
	public void getsAndReadsErrorBodies() throws IOException {
		assertEquals("GET|null|null|",
				Transport.DEFAULT.send("GET", base + "/echo", Collections.<String, String>emptyMap(), null, 5000)
						.getBody());
		Transport.Response denied = Transport.DEFAULT.send("GET", base + "/denied",
				Collections.<String, String>emptyMap(), null, 5000);
		assertEquals(401, denied.getStatus());
		assertEquals("{\"error\": \"no\"}", denied.getBody());
	}

	@Test
	public void noServerIsAnIOException() {
		server.stop(0);
		try {
			Transport.DEFAULT.send("GET", base + "/echo", Collections.<String, String>emptyMap(), null, 2000);
			fail();
		} catch (IOException e) {
			assertTrue(e.getMessage() != null);
		}
	}
}
