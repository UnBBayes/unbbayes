package unbbayes.web.editing;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.CallerHandshakeInterceptor;
import unbbayes.web.auth.SignedOut;

/** The order of events around a sign-out (#1349), which a test over real sockets cannot force. */
class SignedInSocketsTest {

	private static final UUID ANA = UUID.randomUUID();

	private final Set<String> live = ConcurrentHashMap.newKeySet();
	private final SignedInSockets sockets = new SignedInSockets(live::contains);

	@AfterEach
	void shutDown() {
		sockets.shutdown();
	}

	private static WebSocketSession socket(String session) {
		Map<String, Object> attributes = new HashMap<>();
		if (session != null) {
			attributes.put(CallerHandshakeInterceptor.SESSION_ID, session);
			attributes.put(CallerFilter.ATTRIBUTE, new Caller(Caller.Kind.USER, ANA.toString(), "Ana", "a", Set.of()));
		}
		WebSocketSession socket = mock(WebSocketSession.class);
		when(socket.getAttributes()).thenReturn(attributes);
		return socket;
	}

	private static void assertClosed(WebSocketSession socket) throws Exception {
		assertTrue(SignedInSockets.ended(socket));
		verify(socket, timeout(5000)).close(argThat((CloseStatus s) -> s.getCode() == EditingHandler.SIGN_IN));
	}

	private static void assertNotClosed(WebSocketSession socket) throws Exception {
		assertFalse(SignedInSockets.ended(socket));
		verify(socket, after(100).never()).close(any());
	}

	/** The handshake knew the caller, the sign-out came next, and only then did the socket get here. */
	@Test
	void aSocketThatArrivesAfterItsSignOutIsRefused() {
		sockets.signedOut(new SignedOut(ANA, "s1"));
		assertFalse(sockets.add(socket("s1")));
	}

	/** The sign-out lands between adding the socket and checking its session. */
	@Test
	void aSignOutWhileASocketIsBeingAddedIsNotMissed() {
		SignedInSockets[] self = new SignedInSockets[1];
		self[0] = new SignedInSockets((String id) -> {
			self[0].signedOut(new SignedOut(ANA, id));
			return true; // as if the session had been read just before it was deleted
		});
		assertFalse(self[0].add(socket("s1")));
		self[0].shutdown();
	}

	@Test
	void onlyTheSessionThatSignedOutIsClosed() throws Exception {
		live.addAll(Set.of("s1", "s2"));
		WebSocketSession one = socket("s1");
		WebSocketSession two = socket("s2");
		assertTrue(sockets.add(one));
		assertTrue(sockets.add(two));
		sockets.signedOut(new SignedOut(UUID.randomUUID(), null));
		assertNotClosed(one);
		sockets.signedOut(new SignedOut(ANA, "s1"));
		assertClosed(one);
		assertNotClosed(two);
		sockets.signedOut(new SignedOut(ANA, null));
		assertClosed(two);
	}

	@Test
	void expiredSessionsAreFoundButAStoreThatFailsCutsNobodyOff() throws Exception {
		boolean[] down = new boolean[1];
		SignedInSockets checked = new SignedInSockets((String id) -> {
			if (down[0]) {
				throw new IllegalStateException("database down");
			}
			return live.contains(id);
		});
		live.addAll(Set.of("s1", "s2"));
		WebSocketSession one = socket("s1");
		WebSocketSession two = socket("s2");
		checked.add(one);
		checked.add(two);
		live.remove("s1");
		down[0] = true;
		checked.closeExpired();
		assertNotClosed(one);
		// but a new socket is not let in unchecked
		assertThrows(IllegalStateException.class, () -> checked.add(socket("s2")));
		down[0] = false;
		checked.closeExpired();
		assertClosed(one);
		assertNotClosed(two);
		checked.shutdown();
	}

	/** One session that cannot be read does not keep the check from the others. */
	@Test
	void aSessionThatCannotBeReadDoesNotStopTheCheck() throws Exception {
		boolean[] damaged = new boolean[1];
		SignedInSockets checked = new SignedInSockets((String id) -> {
			if (damaged[0] && id.startsWith("bad")) {
				throw new IllegalStateException("cannot read it");
			}
			return live.contains(id);
		});
		live.add("s1");
		WebSocketSession one = socket("s1");
		checked.add(one);
		// many, since they are looked at in no set order
		WebSocketSession[] bad = new WebSocketSession[20];
		for (int i = 0; i < bad.length; i++) {
			live.add("bad" + i);
			bad[i] = socket("bad" + i);
			checked.add(bad[i]);
		}
		damaged[0] = true;
		live.clear();
		checked.closeExpired();
		assertClosed(one);
		for (WebSocketSession socket : bad) {
			assertFalse(SignedInSockets.ended(socket));
		}
		checked.shutdown();
	}

	@Test
	void socketsNobodySignedInForAreLeftAlone() throws Exception {
		WebSocketSession anonymous = socket(null);
		assertTrue(sockets.add(anonymous));
		sockets.remove(anonymous);
		SignedInSockets off = new SignedInSockets((java.util.function.Predicate<String>) null);
		assertTrue(off.add(anonymous));
		off.signedOut(new SignedOut(ANA, null));
		off.shutdown();
		verify(anonymous, never()).close(any());
	}

	@Test
	void aClosedSocketIsForgotten() throws Exception {
		live.add("s1");
		WebSocketSession socket = socket("s1");
		sockets.add(socket);
		sockets.remove(socket);
		sockets.signedOut(new SignedOut(ANA, null));
		assertNotClosed(socket);
	}
}
