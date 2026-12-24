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
		server.createContext("/events", exchange -> {
			exchange.getResponseHeaders().set("Content-Type", "text/event-stream");
			exchange.sendResponseHeaders(200, 0); // chunked
			OutputStream out = exchange.getResponseBody();
			out.write("data: one\n\ndata: dois ação\n\n".getBytes(StandardCharsets.UTF_8));
			out.close();
		});
		server.createContext("/slow", exchange -> {
			try {
				Thread.sleep(20000); // a model still thinking
			} catch (InterruptedException e) {
				// the server is stopping
			}
			send(exchange, 200, "late");
		});
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> {
			Thread t = new Thread(r);
			t.setDaemon(true); // a /slow handler must not keep the tests' JVM running
			return t;
		}));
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

	/** A text/event-stream answer goes line by line to the reader (issue #723). */
	@Test
	public void streamsEventLines() throws IOException {
		final java.util.List<String> lines = new java.util.ArrayList<String>();
		Transport.Response response = Transport.DEFAULT.stream("POST", base + "/events",
				Collections.<String, String>emptyMap(), "{}", 5000, lines::add);
		assertEquals(200, response.getStatus());
		assertEquals(null, response.getBody());
		assertEquals(java.util.Arrays.asList("data: one", "", "data: dois ação", ""), lines);
	}

	/** Anything else is read whole, as by send. */
	@Test
	public void plainAnswersAreNotStreamed() throws IOException {
		final java.util.List<String> lines = new java.util.ArrayList<String>();
		Transport.Response response = Transport.DEFAULT.stream("POST", base + "/echo",
				Collections.<String, String>emptyMap(), "{}", 5000, lines::add);
		assertTrue(response.getBody().startsWith("POST|"));
		assertTrue(lines.isEmpty());
	}

	/**
	 * An abort from another thread closes the connection of a request waiting for its answer
	 * (issue #913): the waiting call fails at once instead of at the time limit.
	 */
	@Test(timeout = 10000)
	public void anAbortClosesAWaitingRequest() throws Exception {
		final Transport.Abort abort = new Transport.Abort();
		new Thread(() -> {
			try {
				Thread.sleep(300);
			} catch (InterruptedException e) {
				return;
			}
			abort.abort();
		}).start();
		long start = System.currentTimeMillis();
		try {
			Transport.DEFAULT.send("POST", base + "/slow", Collections.<String, String>emptyMap(), "{}", 60000, abort);
			fail("the aborted request answered");
		} catch (IOException e) {
			long took = System.currentTimeMillis() - start;
			assertTrue("took " + took + " ms", took < 3000);
		}
		assertTrue(abort.isAborted());
	}

	/** An abort before the transport registers its action runs the action when it registers. */
	@Test
	public void anEarlyAbortRunsTheActionOnRegistering() {
		Transport.Abort abort = new Transport.Abort();
		abort.abort();
		final int[] ran = { 0 };
		abort.onAbort(() -> ran[0]++);
		abort.abort(); // only once
		assertEquals(1, ran[0]);
	}

	/**
	 * A chat request is not sent on to another server (issue #2940): that server gets nothing, not
	 * even a request without the text, and the error names it. Sent whole and streamed.
	 */
	@Test
	public void aBodyIsNotSentOnToAnotherServer() throws IOException {
		final java.util.List<String> reached = java.util.Collections.synchronizedList(new java.util.ArrayList<String>());
		HttpServer other = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		other.createContext("/", exchange -> {
			reached.add(exchange.getRequestMethod() + " " + exchange.getRequestURI());
			send(exchange, 200, "{}");
		});
		other.start();
		try {
			String target = "http://127.0.0.1:" + other.getAddress().getPort();
			for (int status : new int[] { 301, 302, 303, 307, 308 }) {
				redirect("/away" + status, status, target + "/v1/chat?token=t");
				for (boolean stream : new boolean[] { false, true }) {
					try {
						post("/away" + status, stream);
						fail(status + " was followed");
					} catch (Transport.RedirectException e) {
						assertEquals("no path or query, which can hold a token", target, e.getTarget());
						assertTrue(e.getMessage(), e.getMessage().contains(target));
					}
				}
			}
			assertEquals(new java.util.ArrayList<String>(), reached);
			// a request with no body carries nothing of the user's: followed, as before
			assertEquals(200, Transport.DEFAULT.send("GET", base + "/away302", Collections.<String, String>emptyMap(),
					null, 5000).getStatus());
			assertEquals(1, reached.size());
		} finally {
			other.stop(0);
		}
	}

	/** The same host over another scheme is another server too: the user chose http, not https. */
	@Test
	public void anotherSchemeIsAnotherServer() throws IOException {
		redirect("/secure", 307, "https://127.0.0.1/v1");
		try {
			post("/secure", false);
			fail();
		} catch (Transport.RedirectException e) {
			assertEquals("https://127.0.0.1", e.getTarget());
		}
	}

	/** On the same server a 307 or 308, such as a missing final slash, gets the request again whole. */
	@Test
	public void theSameServerGetsTheRequestAgain() throws IOException {
		redirect("/slash307", 307, "/echo");
		redirect("/slash308", 308, base + "/echo");
		for (String path : new String[] { "/slash307", "/slash308" }) {
			assertEquals("POST|Bearer k|application/json; charset=utf-8|{\"a\": \"ação\"}", post(path, false).getBody());
		}
		redirect("/loop", 307, "/loop");
		redirect("/login", 302, "/echo");
		for (String path : new String[] { "/loop", "/login" }) {
			try {
				post(path, false);
				fail(path);
			} catch (IOException e) {
				assertTrue(e.getMessage(), e.getMessage().contains("redirect"));
			}
		}
	}

	/** Makes {@code path} answer with a redirect. */
	private void redirect(String path, int status, String location) {
		server.createContext(path, exchange -> {
			exchange.getRequestBody().close();
			exchange.getResponseHeaders().set("Location", location);
			exchange.sendResponseHeaders(status, -1);
			exchange.close();
		});
	}

	private Transport.Response post(String path, boolean stream) throws IOException {
		java.util.Map<String, String> key = Collections.singletonMap("Authorization", "Bearer k");
		return stream ? Transport.DEFAULT.stream("POST", base + path, key, "{\"a\": \"ação\"}", 5000, line -> { })
				: Transport.DEFAULT.send("POST", base + path, key, "{\"a\": \"ação\"}", 5000);
	}
}
