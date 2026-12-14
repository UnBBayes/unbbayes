package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import org.junit.Test;

/**
 * The HTTP options of {@link ServerConfig} (#724) and their safe defaults: loopback address, a
 * token unless {@code --no-auth}, and {@code --no-auth} only on loopback.
 */
public class ServerConfigHttpTest {

	private static final Map<String, String> NO_ENV = Collections.emptyMap();

	private static ServerConfig parse(Map<String, String> env, String... options) {
		String[] args = new String[options.length + 2];
		args[0] = "--root";
		args[1] = Fixtures.root().toString();
		System.arraycopy(options, 0, args, 2, options.length);
		return ServerConfig.parse(args, env);
	}

	private static void assertRefused(String expectedMessagePart, Map<String, String> env, String... options) {
		try {
			parse(env, options);
			fail("accepted " + String.join(" ", options));
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains(expectedMessagePart));
		}
	}

	/** Without --http the server stays on stdio, as before. */
	@Test
	public void testStdioByDefault() {
		ServerConfig config = parse(NO_ENV);
		assertFalse(config.isHttp());
		assertEquals(-1, config.getHttpPort());
		assertNull(config.getToken());
	}

	/** --http alone: loopback, and a random 43-character token that the server must print. */
	@Test
	public void testHttpDefaults() {
		ServerConfig config = parse(NO_ENV, "--http", "0");
		assertTrue(config.isHttp());
		assertEquals(0, config.getHttpPort());
		assertEquals("127.0.0.1", config.getHost());
		assertTrue(config.isTokenGenerated());
		assertEquals(43, config.getToken().length());
		// two servers never share a generated token
		assertFalse(config.getToken().equals(parse(NO_ENV, "--http", "0").getToken()));
	}

	/** The token comes from --token first, then from UNBBAYES_MCP_TOKEN. */
	@Test
	public void testTokenSources() {
		Map<String, String> env = new HashMap<String, String>();
		env.put(ServerConfig.TOKEN_ENV, "from-the-environment-0123");
		ServerConfig fromEnv = parse(env, "--http", "8765");
		assertEquals("from-the-environment-0123", fromEnv.getToken());
		assertFalse(fromEnv.isTokenGenerated());
		assertEquals("from-the-command-line-01", parse(env, "--http", "8765", "--token", "from-the-command-line-01")
				.getToken());
	}

	@Test
	public void testShortTokenRefused() {
		assertRefused("at least 16", NO_ENV, "--http", "8765", "--token", "short");
	}

	/** Token strength (#1014): length alone is not enough, and the message never repeats the token. */
	@Test
	public void testWeakTokensRefused() {
		// long enough, but only one or two different characters, or a well-known word repeated
		assertRefused("different characters", NO_ENV, "--http", "8765", "--token", "aaaaaaaaaaaaaaaa");
		assertRefused("different characters", NO_ENV, "--http", "8765", "--token", "abababababababab");
		assertRefused("different characters", NO_ENV, "--http", "8765", "--token", "passwordpassword");
		// a space (even inside) or a non-ASCII character: the header check trims, clients may re-encode
		assertRefused("printable ASCII", NO_ENV, "--http", "8765", "--token", " abcdefghijklmnopq");
		assertRefused("printable ASCII", NO_ENV, "--http", "8765", "--token", "abcdefgh ijklmnopq");
		assertRefused("printable ASCII", NO_ENV, "--http", "8765", "--token", "abcdefghijklmnopç");
		assertRefused("printable ASCII", NO_ENV, "--http", "8765", "--token", "abcdefghijklmno\tq");
		// the same rules for a token from the environment
		Map<String, String> env = new HashMap<String, String>();
		env.put(ServerConfig.TOKEN_ENV, "xxxxxxxxxxxxxxxxxxxx");
		assertRefused("different characters", env, "--http", "8765");
		// what a person would make with the documented command is fine, and so is a long passphrase
		assertEquals("0f1e2d3c4b5a69788796a5b4c3d2e1f0", parse(NO_ENV, "--http", "8765", "--token",
				"0f1e2d3c4b5a69788796a5b4c3d2e1f0").getToken());
		assertEquals("correct-horse-battery-staple", parse(NO_ENV, "--http", "8765", "--token",
				"correct-horse-battery-staple").getToken());
	}

	/** A refused token is never printed back: the error reaches a terminal, a log or a launcher's dialog. */
	@Test
	public void testRefusalDoesNotEchoTheToken() {
		String secret = "zzzzzzzzzzzzzzzzz";
		try {
			parse(NO_ENV, "--http", "8765", "--token", secret);
			fail("a weak token must be refused");
		} catch (IllegalArgumentException e) {
			assertFalse(e.getMessage(), e.getMessage().contains(secret));
		}
	}

	/** --no-auth is fine on loopback, and wins over a token variable left in the environment. */
	@Test
	public void testNoAuthOnLoopback() {
		assertNull(parse(NO_ENV, "--http", "0", "--no-auth").getToken());
		assertNull(parse(NO_ENV, "--http", "0", "--no-auth", "--host", "localhost").getToken());
		Map<String, String> env = new HashMap<String, String>();
		env.put(ServerConfig.TOKEN_ENV, "from-the-environment-0123");
		assertNull(parse(env, "--http", "0", "--no-auth").getToken());
	}

	/** Other computers could reach a server on 0.0.0.0: it must have a token. */
	@Test
	public void testNoAuthRefusedOffLoopback() {
		assertRefused("loopback", NO_ENV, "--http", "0", "--no-auth", "--host", "0.0.0.0");
		// with a token, listening on every interface is the user's choice
		assertEquals("0.0.0.0", parse(NO_ENV, "--http", "0", "--host", "0.0.0.0").getHost());
	}

	@Test
	public void testNoAuthAndTokenContradict() {
		assertRefused("contradict", NO_ENV, "--http", "0", "--no-auth", "--token", "a-token-of-enough-length");
	}

	/** A --token without --http would be silently ignored: refuse it instead. */
	@Test
	public void testHttpOptionsNeedHttp() {
		assertRefused("need --http", NO_ENV, "--token", "a-token-of-enough-length");
		assertRefused("need --http", NO_ENV, "--no-auth");
		assertRefused("need --http", NO_ENV, "--host", "0.0.0.0");
		assertRefused("need --http", NO_ENV, "--allow-origin", "https://example.org");
	}

	@Test
	public void testBadPort() {
		assertRefused("0 to 65535", NO_ENV, "--http", "65536");
		assertRefused("0 to 65535", NO_ENV, "--http", "-1");
		assertRefused("0 to 65535", NO_ENV, "--http", "web");
	}

	/** Origins are kept lower case without a final slash, so they compare with the Origin header. */
	@Test
	public void testAllowedOrigins() {
		ServerConfig config = parse(NO_ENV, "--http", "0", "--allow-origin", "https://Chat.Example.org/",
				"--allow-origin", "http://localhost:6274");
		assertEquals(java.util.Arrays.asList("https://chat.example.org", "http://localhost:6274"),
				config.getAllowedOrigins());
		assertRefused("scheme://host", NO_ENV, "--http", "0", "--allow-origin", "example.org");
		assertRefused("scheme://host", NO_ENV, "--http", "0", "--allow-origin", "https://example.org/path");
	}

	@Test
	public void testIsLoopback() {
		assertTrue(ServerConfig.isLoopback("127.0.0.1"));
		assertTrue(ServerConfig.isLoopback("::1"));
		assertTrue(ServerConfig.isLoopback("localhost"));
		assertFalse(ServerConfig.isLoopback("0.0.0.0"));
		assertFalse(ServerConfig.isLoopback("192.0.2.1"));
		assertFalse(ServerConfig.isLoopback("no-such-host.invalid"));
	}
}
