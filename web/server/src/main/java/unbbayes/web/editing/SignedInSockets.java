package unbbayes.web.editing;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import jakarta.annotation.PreDestroy;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.CallerHandshakeInterceptor;
import unbbayes.web.auth.LiveSessions;
import unbbayes.web.auth.SignedOut;

/**
 * The open editing sockets of signed-in people, so that a sign-out ends them too (#1349, login ADR
 * docs/design/web-login.md §2): a socket is authenticated once, when it opens, and would otherwise go on for as long
 * as the tab does. They are closed with {@link EditingHandler#SIGN_IN}. Empty with {@code auth.mode=off}.
 *
 * <p>It knows the sockets of this server process only, which is right while there is one (ADR §2).
 */
@Component
public class SignedInSockets {

	private static final Logger log = LoggerFactory.getLogger(SignedInSockets.class);

	/** The reason a socket is closed with when its sign-in ended. */
	static final String SIGNED_OUT = "signed out";
	/**
	 * The reason when the account was deleted (#3824). The editor reads it: signing in again cannot bring back the edits that
	 * were not sent, so it does not offer that.
	 */
	static final String ACCOUNT_DELETED = "account deleted";

	/** Set on a socket whose sign-in ended, so that nothing more is taken from it while it closes. */
	private static final String ENDED = SignedInSockets.class.getName() + ".ended";

	/**
	 * How often sockets of sessions that expired are looked for: a session that expires announces nothing. Hourly, like
	 * the session cleanup, so that one forgotten tab does not keep a database awake that sleeps when idle.
	 */
	private static final long EXPIRY_CHECK_MINUTES = 60;

	/** By account id. */
	private final Map<String, Set<WebSocketSession>> open = new ConcurrentHashMap<>();
	private final Predicate<String> signedIn;
	private final ScheduledExecutorService expiry;

	@Autowired
	public SignedInSockets(ObjectProvider<LiveSessions> sessions) {
		this(live(sessions.getIfAvailable()));
	}

	/** @param signedIn whether a session id still signs someone in; null with {@code auth.mode=off} */
	SignedInSockets(Predicate<String> signedIn) {
		this.signedIn = signedIn;
		if (signedIn == null) {
			this.expiry = null;
			return;
		}
		this.expiry = Executors.newSingleThreadScheduledExecutor(runnable -> {
			Thread thread = new Thread(runnable, "signed-in-sockets");
			thread.setDaemon(true);
			return thread;
		});
		expiry.scheduleWithFixedDelay(this::closeExpired, EXPIRY_CHECK_MINUTES, EXPIRY_CHECK_MINUTES, TimeUnit.MINUTES);
	}

	private static Predicate<String> live(LiveSessions sessions) {
		return sessions == null ? null : sessions::isSignedIn;
	}

	@PreDestroy
	void shutdown() {
		if (expiry != null) {
			expiry.shutdownNow();
		}
	}

	/**
	 * Keeps a socket that has just opened, if somebody signed in opened it.
	 *
	 * @return false if their session ended in the meantime: the caller closes the socket
	 * @throws RuntimeException if the session store cannot be read; the socket is not kept
	 */
	boolean add(WebSocketSession socket) {
		String session = sessionOf(socket);
		if (session == null || signedIn == null) {
			return true;
		}
		open.compute(accountOf(socket), (id, sockets) -> {
			Set<WebSocketSession> ret = sockets == null ? ConcurrentHashMap.newKeySet() : sockets;
			ret.add(socket);
			return ret;
		});
		// Checked after it was added, not before. A sign-out deletes the session and then calls signedOut(): if it did
		// that before the add, the session is gone here; if after, signedOut() finds the socket
		boolean live = false;
		try {
			live = signedIn.test(session);
		} finally {
			if (!live) {
				remove(socket);
			}
		}
		return live && !ended(socket);
	}

	/** Forgets a socket that closed. */
	void remove(WebSocketSession socket) {
		if (sessionOf(socket) != null) {
			open.computeIfPresent(accountOf(socket), (id, sockets) -> {
				sockets.remove(socket);
				return sockets.isEmpty() ? null : sockets;
			});
		}
	}

	/** Whether the sign-in that opened this socket is over. */
	static boolean ended(WebSocketSession socket) {
		return socket.getAttributes().containsKey(ENDED);
	}

	/** Closes the sockets of the session that signed out, or of every session of the account. */
	@EventListener
	public void signedOut(SignedOut event) {
		for (WebSocketSession socket : open.getOrDefault(event.userId().toString(), Set.of())) {
			if (event.sessionId() == null || event.sessionId().equals(sessionOf(socket))) {
				end(socket, event.accountDeleted() ? ACCOUNT_DELETED : SIGNED_OUT);
			}
		}
	}

	/** Closes the sockets whose session idled out or passed its age limit. */
	void closeExpired() {
		Map<String, Boolean> live = new HashMap<>(); // one look per session, however many tabs it has
		RuntimeException[] failure = new RuntimeException[1];
		for (Set<WebSocketSession> sockets : open.values()) {
			for (WebSocketSession socket : sockets) {
				boolean signed = live.computeIfAbsent(sessionOf(socket), session -> {
					try {
						return signedIn.test(session);
					} catch (RuntimeException e) {
						failure[0] = e;
						return true; // not knowing is no reason to cut anyone off: the next round looks again
					}
				});
				if (!signed) {
					end(socket, SIGNED_OUT);
				}
			}
		}
		if (failure[0] != null) {
			log.warn("could not check whether every open editor is still signed in: {}", failure[0].toString());
		}
	}

	private void end(WebSocketSession socket, String reason) {
		socket.getAttributes().put(ENDED, true);
		// a close waits for a browser that stopped reading; the sign-out, and the other sockets, must not
		Thread.ofVirtual().name("close-signed-out").start(() -> {
			try {
				socket.close(new CloseStatus(EditingHandler.SIGN_IN, reason));
			} catch (IOException | RuntimeException e) {
				// already closing: nothing more to tell it
			}
		});
	}

	private static String sessionOf(WebSocketSession socket) {
		return (String) socket.getAttributes().get(CallerHandshakeInterceptor.SESSION_ID);
	}

	private static String accountOf(WebSocketSession socket) {
		Caller caller = Authorizer.callerOf(socket.getAttributes().get(CallerFilter.ATTRIBUTE));
		return caller.principalId();
	}
}
