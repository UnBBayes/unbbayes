package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;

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
import unbbayes.web.network.OpLogException;
import unbbayes.web.network.Ownership;

/** What sockets do when a sign-out (review of #3073) or a claim (review of #3083) comes at a bad moment. */
class EditingRacesTest {

	private static final UUID ANA = UUID.randomUUID();

	/** How many of the next reads of a network's ownership fail. */
	private final AtomicInteger failures = new AtomicInteger();
	private final NetworkService networks = new NetworkService(new InMemoryOpLog() {
		@Override
		public Optional<Ownership> ownership(String networkId) {
			if (failures.getAndUpdate(n -> Math.max(0, n - 1)) > 0) {
				throw new OpLogException("database down");
			}
			return super.ownership(networkId);
		}
	}, new CoreSetup(), 64);
	private final SignedInSockets signedIn = new SignedInSockets((String session) -> true);
	private final EditingHandler handler = new EditingHandler(networks,
			new Authorizer(new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", "on")), networks),
			signedIn, 1, 10_000, 524_288, Limits.DEFAULTS, new EditRates(Limits.DEFAULTS, AccountLimits.DEFAULTS));
	private final String network = networks.create();
	/** The types of the messages the socket was sent. */
	private final List<String> sent = new CopyOnWriteArrayList<>();
	/** The codes sockets were closed with. */
	private final List<Integer> codes = new CopyOnWriteArrayList<>();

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
			codes.add(call.<CloseStatus>getArgument(0).getCode());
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

	private interface Step {
		void run() throws Exception;
	}

	private static void await(BooleanSupplier condition) throws InterruptedException {
		for (long end = System.nanoTime() + TimeUnit.SECONDS.toNanos(20); !condition.getAsBoolean();) {
			assertTrue(System.nanoTime() < end, "it did not happen in 20 s");
			Thread.sleep(5);
		}
	}

	/** Connects a socket, and runs {@code meanwhile} while it waits for the busy network to join it. */
	private void connectWhile(WebSocketSession socket, Step meanwhile) throws Exception {
		CountDownLatch holding = new CountDownLatch(1);
		CountDownLatch release = new CountDownLatch(1);
		networks.atCurrentVersion(network, (version, state) -> {
			holding.countDown();
			try {
				release.await(20, TimeUnit.SECONDS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
		});
		assertTrue(holding.await(20, TimeUnit.SECONDS));
		CompletableFuture<Void> connecting = CompletableFuture.runAsync(() -> {
			try {
				handler.afterConnectionEstablished(socket);
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		// it is among the signed-in sockets just before it waits for the network
		Map<?, ?> open = (Map<?, ?>) ReflectionTestUtils.getField(signedIn, "open");
		await(() -> !open.isEmpty());
		meanwhile.run();
		release.countDown();
		connecting.get(20, TimeUnit.SECONDS);
	}

	/** Somebody else claims the network. */
	private void claimed() {
		assertTrue(networks.claim(network, Ownership.LEGACY, UUID.randomUUID(), false));
	}

	@Test
	void aSocketThatClosedBeforeItJoinedIsNotLeftInTheRoom() throws Exception {
		CountDownLatch gone = new CountDownLatch(1);
		WebSocketSession socket = socket(closed -> {
			handler.afterConnectionClosed(closed, new CloseStatus(EditingHandler.SIGN_IN));
			gone.countDown();
		});
		connectWhile(socket, () -> {
			signedIn.signedOut(new SignedOut(ANA, null));
			assertTrue(gone.await(20, TimeUnit.SECONDS));
		});
		assertEquals(Map.of(), rooms());
	}

	@Test
	void aSocketThatJoinsWhileItsNetworkIsClaimedIsDisconnected() throws Exception {
		connectWhile(socket(closed -> { }), this::claimed);
		await(() -> !codes.isEmpty());
		assertEquals(List.of(EditingHandler.NO_ACCESS), codes);
		assertEquals(Map.of(), rooms());
	}

	/** Nobody looks at the room again, so whoever could not be checked may not stay, and the others are still checked. */
	@Test
	void aFailedReadDuringAClaimLeavesNobodyConnected() throws Exception {
		handler.afterConnectionEstablished(socket(closed -> { }));
		handler.afterConnectionEstablished(socket(closed -> { }));
		await(() -> Collections.frequency(sent, "beliefs") == 2);
		failures.set(1);
		claimed();
		await(() -> codes.size() == 2);
		assertEquals(Set.of(EditingHandler.TRY_AGAIN_LATER, EditingHandler.NO_ACCESS), Set.copyOf(codes));
		assertEquals(Map.of(), rooms());
	}

	@Test
	void nothingIsSentWhileTheCloseIsUnderWay() throws Exception {
		edit("new_network", "{\"name\":\"Garden\"}");
		WebSocketSession socket = socket(closed -> { }); // a browser that never answers the close
		handler.afterConnectionEstablished(socket);
		await(() -> sent.contains("beliefs"));
		assertEquals(List.of("state", "ready", "beliefs"), sent);
		signedIn.signedOut(new SignedOut(ANA, null));
		edit("add_node", "{\"name\":\"A\",\"states\":[\"x\",\"y\"]}");
		Thread.sleep(500); // the op, and the beliefs a millisecond after it, would be here by now
		assertEquals(List.of("state", "ready", "beliefs"), sent);
		assertFalse(rooms().isEmpty(), "it is still in the room: only its close takes it out");
	}
}
