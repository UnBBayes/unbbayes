package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;

import unbbayes.web.network.NetworkService;

/**
 * The WebSocket handshake behind a TLS-ending proxy such as Cloud Run (#1866): the browser's Origin is
 * https, the server sees http, so the hosted copy lists its own origin in {@code unbbayes.web.allowed-origins}
 * ({@code UNBBAYES_WEB_ALLOWED_ORIGINS}). That origin is accepted and any other site's page is still refused.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = { "unbbayes.web.trust-proxy=true", "unbbayes.web.allowed-origins=https://web.unbbayes.org" })
class ProxyHandshakeTest {

	@Autowired
	private Environment environment;
	@Autowired
	private NetworkService service;

	private CompletableFuture<WebSocket> connect(String network, String origin) {
		String port = environment.getRequiredProperty("local.server.port");
		LinkedBlockingQueue<String> inbox = new LinkedBlockingQueue<>();
		return HttpClient.newHttpClient().newWebSocketBuilder().header("Origin", origin)
				.header("X-Forwarded-For", "1.2.3.4, 9.9.9.9")
				.buildAsync(URI.create("ws://localhost:" + port + "/ws/networks/" + network), new WebSocket.Listener() {
					@Override
					public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
						inbox.add(data.toString());
						webSocket.request(1);
						return null;
					}
				});
	}

	/** The page of the hosted copy opens its live channel through the proxy. */
	@Test
	void httpsOriginBehindTheProxyIsAccepted() throws Exception {
		WebSocket socket = connect(service.create(), "https://web.unbbayes.org").get(30, TimeUnit.SECONDS);
		assertFalse(socket.isInputClosed());
		socket.abort();
	}

	/** Another site's page still cannot open it. */
	@Test
	void foreignOriginIsStillRefused() {
		CompletionException refused = assertThrows(CompletionException.class,
				() -> connect(service.create(), "https://evil.example").join());
		assertTrue(refused.getCause() instanceof WebSocketHandshakeException, "got " + refused.getCause());
		assertEquals(403, ((WebSocketHandshakeException) refused.getCause()).getResponse().statusCode());
	}
}
