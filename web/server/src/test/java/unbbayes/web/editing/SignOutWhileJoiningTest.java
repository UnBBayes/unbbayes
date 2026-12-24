package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import unbbayes.web.CoreSetup;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.AuthProperties;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.CallerHandshakeInterceptor;
import unbbayes.web.auth.SignedOut;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.limits.Limits;
import unbbayes.web.network.InMemoryOpLog;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;

/** A sign-out while a socket waits to join its network, and while its close is still under way (review of #3073). */
class SignOutWhileJoiningTest {

	private static final UUID ANA = UUID.randomUUID();

	private final NetworkService networks = new NetworkService(new InMemoryOpLog(), new CoreSetup(), 64);
	private final SignedInSockets signedIn = new SignedInSockets((String session) -> true);
	private final EditingHandler handler = new EditingHandler(networks,
			new Authorizer(new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", "on")), networks),
			signedIn, 1, 10_000, 524_288, Limits.DEFAULTS, AccountLimits.DEFAULTS);
	private final String network = networks.create();
	/** The types of the messages the socket was sent. */
	private final List<String> sent = new CopyOnWriteArrayList<>();

	@AfterEach
	void shutDown() {
		handler.shutdown();
		signedIn.shutdown();
	}

	/** @param onClose what closing it does, on the closing thread */
	private WebSocketSession socket(java.util.function.Consumer<WebSocketSession> onClose) throws Exception {
		WebSocketSession socket = mock(WebSocketSession.class);
		Map<String, Object> attributes = new ConcurrentHashMap<>(Map.of(CallerHandshakeInterceptor.SESSION_ID, "s1",
				CallerFilter.ATTRIBUTE, new Caller(Caller.Kind.USER, ANA.toString(), "Ana", "a", Set.of())));
		when(socket.getAttributes()).thenReturn(attributes);
		when(socket.getUri()).thenReturn(URI.create("ws://localhost/ws/networks/" + network));
		when(socket.getHandshakeHeaders()).thenReturn(new HttpHeaders());
		when(socket.isOpen()).thenReturn(true);
		doAnswer(call -> sent.add(new JSONObject(call.<TextMessage>getArgument(0).getPayload()).getString("type")))
				.when(socket).sendMessage(any());
		doAnswer(call -> {
			onClose.accept(socket);
			return null;
		}).when(socket).close(any(CloseStatus.class));
		return socket;
	}

	/** An edit by somebody else. */
	private void edit(String action, String args) throws Exception {
		assertTrue(networks.submit(network, new Op("bia", action, networks.version(network), action, new JSONObject(args)))
				.get(20, TimeUnit.SECONDS).isAccepted());
	}

	private Map<?, ?> rooms() {
		return (Map<?, ?>) ReflectionTestUtils.getField(handler, "rooms");
	}

	@Test
	void aSocketThatClosedBeforeItJoinedIsNotLeftInTheRoom() throws Exception {
		CountDownLatch holding = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		CountDownLatch gone = new CountDownLatch(1);
		networks.atCurrentVersion(network, (version, state) -> {
			holding.countDown();
			try {
				release.await(20, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		assertTrue(holding.await(20, TimeUnit.SECONDS));
		WebSocketSession socket = socket(closed -> {
			handler.afterConnectionClosed(closed, new CloseStatus(EditingHandler.SIGN_IN));
			gone.countDown();
		});
		CompletableFuture<Void> connecting = CompletableFuture.runAsync(() -> {
			try {
				handler.afterConnectionEstablished(socket);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		// it is among the signed-in sockets just before it waits for the network
		Map<?, ?> open = (Map<?, ?>) ReflectionTestUtils.getField(signedIn, "open");
		for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20); open.isEmpty() && System.nanoTime() < end;) {
			Thread.sleep(5);
		}
		signedIn.signedOut(new SignedOut(ANA, null));
		assertTrue(gone.await(20, TimeUnit.SECONDS));
		release.countDown();
		connecting.get(20, TimeUnit.SECONDS);
		assertEquals(Map.of(), rooms());
	}

	@Test
	void nothingIsSentWhileTheCloseIsUnderWay() throws Exception {
		edit("new_network", "{\"name\":\"Garden\"}");
		WebSocketSession socket = socket(closed -> { }); // a browser that never answers the close
		handler.afterConnectionEstablished(socket);
		for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20); !sent.contains("beliefs") && System.nanoTime() < end;) {
			Thread.sleep(5);
		}
		assertEquals(List.of("state", "ready", "beliefs"), sent);
		signedIn.signedOut(new SignedOut(ANA, null));
		edit("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		Thread.sleep(500); // the op, and the beliefs a millisecond after it, would be here by now
		assertEquals(List.of("state", "ready", "beliefs"), sent);
		assertFalse(rooms().isEmpty(), "it is still in the room: only its close takes it out");
	}
}
