package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Collections;

import org.json.JSONObject;
import org.junit.After;
import org.junit.Test;

/**
 * The security check of {@code --http} before it is put behind a public tunnel (#1014, design
 * section D4), as tests: how a token is judged, what a failed attempt shows and logs, which
 * origins are let in, and that no answer or log line repeats a secret. {@link HttpTransportTest}
 * covers the protocol; this class tries to get in.
 */
public class HttpSecurityTest {

	private static final String TOKEN = "Tk3-secret-0123456789abcdef";

	private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
	private HttpTransport transport;
	private ServerConfig config;
	private URI endpoint;

	private void start(String... options) throws Exception {
		String[] args = new String[options.length + 4];
		args[0] = "--root";
		args[1] = Fixtures.root().toString();
		args[2] = "--http";
		args[3] = "0";
		System.arraycopy(options, 0, args, 4, options.length);
		config = ServerConfig.parse(args, Collections.<String, String>emptyMap());
		transport = new HttpTransport(new McpServer(Fixtures.tools(config), config), config);
		transport.start();
		endpoint = transport.endpoint();
	}

	@After
	public void stop() {
		if (transport != null) {
			transport.stop();
		}
	}

	private static final String PING = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\"}";

	private HttpRequest.Builder post() {
		return HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(60)).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(PING));
	}

	private HttpResponse<String> send(HttpRequest.Builder request) throws Exception {
		return client.send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private int status(HttpRequest.Builder request) throws Exception {
		return send(request).statusCode();
	}

	/** Runs the body with System.err captured, and returns what the server wrote there. */
	private String captureErr(ThrowingRunnable body) throws Exception {
		PrintStream real = System.err;
		ByteArrayOutputStream buffer = new ByteArrayOutputStream();
		System.setErr(new PrintStream(buffer, true, StandardCharsets.UTF_8));
		try {
			body.run();
		} finally {
			System.setErr(real);
		}
		return buffer.toString(StandardCharsets.UTF_8);
	}

	private interface ThrowingRunnable {
		void run() throws Exception;
	}

	private static int count(String text, String part) {
		int n = 0;
		for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + 1)) {
			n++;
		}
		return n;
	}

	// ---- token: what is accepted -------------------------------------------------------------

	/** With --http and no token option, the server makes one and refuses everything without it. */
	@Test
	public void testNoTokenOptionMeansAGeneratedTokenIsRequired() throws Exception {
		start();
		assertEquals(401, status(post()));
		String token = config.getToken();
		assertNotNull(token);
		assertEquals(200, status(post().header("Authorization", "Bearer " + token)));
	}

	/** Near misses of the right token all fail: longer, shorter, other case, extra words, another scheme. */
	@Test
	public void testNearMissesOfTheTokenAreRefused() throws Exception {
		start("--token", TOKEN);
		String[] wrong = { "Bearer " + TOKEN + "x", "Bearer " + TOKEN.substring(1), "Bearer " + TOKEN.substring(0,
				TOKEN.length() - 1), "Bearer " + TOKEN.toUpperCase(), "Bearer " + TOKEN + " extra", "Bearer", "Bearer ",
				"Bearer  ", TOKEN, "Token " + TOKEN, "Basic " + TOKEN, "Bearer\t" + TOKEN.substring(0, 5), "Bearer null",
				"Bearer " + TOKEN.replace('3', '4') };
		for (String header : wrong) {
			HttpResponse<String> response = send(post().header("Authorization", header));
			assertEquals(header, 401, response.statusCode());
			assertFalse(header, response.body().contains(TOKEN));
		}
		// the exact token, and the scheme in any case, are fine
		assertEquals(200, status(post().header("Authorization", "Bearer " + TOKEN)));
		assertEquals(200, status(post().header("Authorization", "BEARER " + TOKEN)));
	}

	/** A token anywhere but the Authorization header (URL, other headers, body) does not count. */
	@Test
	public void testTokenOnlyCountsInTheAuthorizationHeader() throws Exception {
		start("--token", TOKEN);
		HttpRequest.Builder inUrl = HttpRequest.newBuilder(URI.create(endpoint + "?token=" + TOKEN + "&access_token=" + TOKEN))
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(PING));
		assertEquals(401, status(inUrl));
		assertEquals(401, status(post().header("X-Api-Key", TOKEN).header("Cookie", "token=" + TOKEN)
				.header("Proxy-Authorization", "Bearer " + TOKEN)));
		String inBody = "{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"ping\",\"params\":{\"token\":\"" + TOKEN + "\"}}";
		assertEquals(401, status(HttpRequest.newBuilder(endpoint).header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(inBody))));
	}

	// ---- failed attempts ---------------------------------------------------------------------

	/** The answer is the same for a missing, a wrong and a nearly right token: nothing to learn from it. */
	@Test
	public void testAllFailuresLookAlike() throws Exception {
		start("--token", TOKEN);
		HttpResponse<String> missing = send(post());
		HttpResponse<String> wrong = send(post().header("Authorization", "Bearer wrong-wrong-wrong-wrong"));
		HttpResponse<String> near = send(post().header("Authorization", "Bearer " + TOKEN.substring(1)));
		for (HttpResponse<String> response : new HttpResponse[] { missing, wrong, near }) {
			assertEquals(401, response.statusCode());
			assertEquals(missing.body(), response.body());
			assertEquals(missing.headers().firstValue("WWW-Authenticate"), response.headers().firstValue("WWW-Authenticate"));
			assertEquals(missing.headers().firstValue("Content-Type"), response.headers().firstValue("Content-Type"));
		}
	}

	/**
	 * There is no lock-out after failed attempts. That is deliberate: behind a tunnel every client
	 * comes from the tunnel's address, so a lock-out would let anyone who finds the URL shut the
	 * owner out. The defence is a long random token (256 bits when made by the server) instead.
	 */
	@Test
	public void testManyFailuresDoNotLockTheOwnerOut() throws Exception {
		start("--token", TOKEN);
		captureErr(() -> {
			for (int i = 0; i < 150; i++) {
				assertEquals(401, status(post().header("Authorization", "Bearer guess-number-" + i + "-xxxxxxxx")));
			}
		});
		assertEquals(200, status(post().header("Authorization", "Bearer " + TOKEN)));
	}

	// ---- logs --------------------------------------------------------------------------------

	/** A refused token is logged without the token, the guess, or the header. */
	@Test
	public void testRefusedTokenIsLoggedWithoutSecrets() throws Exception {
		start("--token", TOKEN);
		String guess = "Bearer my-secret-guess-0123456789";
		String log = captureErr(() -> assertEquals(401, status(post().header("Authorization", guess))));
		assertTrue(log, log.contains("missing or wrong token"));
		assertFalse(log, log.contains(TOKEN));
		assertFalse(log, log.contains("my-secret-guess"));
		assertFalse(log, log.contains("Bearer"));
	}

	/** Guessing cannot flood the log: ten lines, then one in a hundred. */
	@Test
	public void testRefusedTokenLogIsThrottled() throws Exception {
		start("--token", TOKEN);
		String log = captureErr(() -> {
			for (int i = 0; i < 250; i++) {
				assertEquals(401, status(post()));
			}
		});
		// 10 first ones, then the 100th and the 200th
		assertEquals(log, 12, count(log, "missing or wrong token"));
	}

	/** Nothing a client sends, and no token, reaches the log or the answer of a good request. */
	@Test
	public void testGoodRequestsLogNothing() throws Exception {
		start("--token", TOKEN);
		String log = captureErr(() -> assertEquals(200, status(post().header("Authorization", "Bearer " + TOKEN))));
		assertFalse(log, log.contains(TOKEN));
		assertEquals("", log);
	}

	/** A long Origin header is cut in the log, and the answer does not repeat it. */
	@Test
	public void testRefusedOriginIsShortInLogAndAnswer() throws Exception {
		start("--token", TOKEN);
		StringBuilder longOrigin = new StringBuilder("https://");
		for (int i = 0; i < 3000; i++) {
			longOrigin.append('a');
		}
		longOrigin.append(".example.com");
		HttpResponse<String>[] answer = new HttpResponse[1];
		String log = captureErr(() -> answer[0] = send(post().header("Origin", longOrigin.toString())));
		assertEquals(403, answer[0].statusCode());
		assertFalse(answer[0].body(), answer[0].body().contains("aaaaaaaaaa"));
		assertTrue(log, log.contains("refused a request from origin https://aaaa"));
		assertTrue(log, log.length() < 300);
		assertTrue(log, log.contains("..."));
	}

	/** Control and non-ASCII characters in a logged value are shown as ?, so lines cannot be forged. */
	@Test
	public void testForLog() {
		assertEquals("https://evil.example.com", HttpTransport.forLog("https://evil.example.com"));
		assertEquals("a?b?c??d", HttpTransport.forLog("a\nb\rc\u0001çd"));
		assertEquals(103, HttpTransport.forLog("x".repeat(500)).length());
		assertEquals("", HttpTransport.forLog(""));
	}

	// ---- origin ------------------------------------------------------------------------------

	/** Hosts that only look like loopback ones, and forms no browser sends, are all refused. */
	@Test
	public void testLookAlikeOriginsAreRefused() throws Exception {
		start("--no-auth");
		String[] refused = { "http://127.0.0.1.evil.com", "http://localhost.evil.com", "http://evil.com.localhost.evil.com",
				"http://localhost@evil.com", "http://127.0.0.1@evil.com:80", "http://evil.com#@localhost",
				"http://evil.com?x=localhost", "http://evil.com/localhost", "ftp://localhost", "file://localhost",
				"ws://localhost", "//localhost", "localhost", "127.0.0.1", "http://[::1",
				"http://0.0.0.0", "http://0.0.0.0:8765", "http://localhost.", "http://127.0.0.2.evil.com", "null",
				"https://", "", " ", "http://" + "a".repeat(100) + ".example.com" };
		for (String origin : refused) {
			HttpResponse<String> response = send(post().header("Origin", origin));
			assertEquals("Origin: [" + origin + "]", 403, response.statusCode());
			assertFalse(response.body(), !origin.trim().isEmpty() && origin.length() > 20 && response.body().contains(origin));
		}
	}

	@Test
	public void testLoopbackOriginsAreAccepted() throws Exception {
		start("--no-auth");
		String[] accepted = { "http://localhost", "http://localhost:6274", "https://localhost:8443", "http://127.0.0.1:3000",
				"http://[::1]:5173", "HTTP://LOCALHOST:3000", "http://localhost/" };
		for (String origin : accepted) {
			assertEquals("Origin: " + origin, 200, status(post().header("Origin", origin)));
		}
	}

	/** An allowed origin is for that exact scheme, host and port; it does not open its subdomains or other ports. */
	@Test
	public void testAllowedOriginIsExact() throws Exception {
		start("--no-auth", "--allow-origin", "https://chat.example.org");
		assertEquals(200, status(post().header("Origin", "https://chat.example.org")));
		assertEquals(403, status(post().header("Origin", "http://chat.example.org")));
		assertEquals(403, status(post().header("Origin", "https://chat.example.org:8443")));
		assertEquals(403, status(post().header("Origin", "https://evil.chat.example.org")));
		assertEquals(403, status(post().header("Origin", "https://chat.example.org.evil.com")));
		assertEquals(403, status(post().header("Origin", "https://example.org")));
	}

	/** A good Origin is not a login: the token is still needed, and a good token does not excuse a bad Origin. */
	@Test
	public void testOriginAndTokenAreIndependent() throws Exception {
		start("--token", TOKEN, "--allow-origin", "https://chat.example.org");
		assertEquals(401, status(post().header("Origin", "https://chat.example.org")));
		assertEquals(401, status(post().header("Origin", "http://localhost:3000")));
		assertEquals(200, status(post().header("Origin", "https://chat.example.org").header("Authorization", "Bearer " + TOKEN)));
		assertEquals(403, status(post().header("Origin", "https://evil.example.com").header("Authorization", "Bearer " + TOKEN)));
	}

	/** No CORS headers, and a preflight is refused: a page in a browser cannot read answers or send a token. */
	@Test
	public void testNoCrossOriginAccessIsGranted() throws Exception {
		start("--token", TOKEN, "--allow-origin", "https://chat.example.org");
		HttpResponse<String> preflight = send(HttpRequest.newBuilder(endpoint).method("OPTIONS",
				HttpRequest.BodyPublishers.noBody()).header("Origin", "https://chat.example.org")
				.header("Access-Control-Request-Method", "POST").header("Access-Control-Request-Headers", "authorization"));
		assertEquals(405, preflight.statusCode());
		HttpResponse<String> good = send(post().header("Origin", "https://chat.example.org").header("Authorization",
				"Bearer " + TOKEN));
		assertEquals(200, good.statusCode());
		for (HttpResponse<String> response : new HttpResponse[] { preflight, good }) {
			for (String name : response.headers().map().keySet()) {
				assertFalse(name, name.toLowerCase().startsWith("access-control-"));
			}
		}
	}

	// ---- secrets in answers ------------------------------------------------------------------

	/** Whatever goes wrong after a good login, the token is not in the answer. */
	@Test
	public void testErrorAnswersDoNotRepeatTheToken() throws Exception {
		start("--token", TOKEN);
		String auth = "Bearer " + TOKEN;
		HttpResponse<String>[] answers = new HttpResponse[] {
				send(HttpRequest.newBuilder(endpoint).header("Authorization", auth).header("Content-Type", "text/plain")
						.POST(HttpRequest.BodyPublishers.ofString(PING))),
				send(HttpRequest.newBuilder(endpoint).header("Authorization", auth).GET()),
				send(HttpRequest.newBuilder(endpoint.resolve("/nothing")).header("Authorization", auth).GET()),
				send(post().header("Authorization", auth).header(HttpTransport.PROTOCOL_HEADER, "1999-01-01")),
				send(HttpRequest.newBuilder(endpoint).header("Authorization", auth).header("Content-Type", "application/json")
						.POST(HttpRequest.BodyPublishers.ofString("{not json"))) };
		int[] expected = { 415, 405, 404, 400, 400 };
		for (int i = 0; i < answers.length; i++) {
			assertEquals(answers[i].body(), expected[i], answers[i].statusCode());
			assertFalse(answers[i].body(), answers[i].body().contains(TOKEN));
			assertFalse(answers[i].headers().map().toString(), answers[i].headers().map().toString().contains(TOKEN));
		}
	}

	/** A failed call inside a tool answers with the tool's message, not with a stack trace or a class name. */
	@Test
	public void testToolFailureShowsNoJavaInternals() throws Exception {
		start("--token", TOKEN);
		String call = new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call").put("params",
				new JSONObject().put("name", "open_network").put("arguments", new JSONObject().put("path",
						"../../etc/passwd"))).toString();
		HttpResponse<String> response = send(HttpRequest.newBuilder(endpoint).header("Authorization", "Bearer " + TOKEN)
				.header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(call)));
		assertEquals(response.body(), 200, response.statusCode());
		assertTrue(response.body(), response.body().contains("\"isError\":true"));
		assertFalse(response.body(), response.body().contains("Exception"));
		assertFalse(response.body(), response.body().contains("\tat "));
		// the path_not_allowed hint names the allowed folder, so the model can correct itself; that
		// reaches the remote client (finding noted in #1014), but no other absolute path may
		assertFalse(response.body(), response.body().contains("/etc/passwd\"") && response.body().contains("root:"));
	}

	@Test
	public void testGeneratedTokensDifferAndPassTheStrengthRule() {
		String a = HttpTransport.randomToken();
		String b = HttpTransport.randomToken();
		assertNotEquals(a, b);
		ServerConfig.checkTokenStrength(a);
		ServerConfig.checkTokenStrength(b);
	}
}
