package unbbayes.web.auth;

import java.time.Instant;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

/** What is done to an account's sessions, this browser's or all of them. Every sign-out goes through here. */
class AccountSessions {

	private static final Logger LOG = LoggerFactory.getLogger(AccountSessions.class);

	private final FindByIndexNameSessionRepository<?> sessions;
	private final ApplicationEventPublisher events;

	AccountSessions(FindByIndexNameSessionRepository<?> sessions, ApplicationEventPublisher events) {
		this.sessions = sessions;
		this.events = events;
	}

	/** Ends this browser's session, signed in or not, and says so with {@link SignedOut} if it was signed in. */
	void end(HttpServletRequest request) {
		HttpSession session = request.getSession(false);
		if (session == null) {
			return;
		}
		SignedInSession signedIn = SignedInSession.of(request, Instant.now());
		if (signedIn == null) {
			// of() may already have ended it, at its age limit
			session = request.getSession(false);
			if (session != null) {
				session.invalidate();
			}
			return;
		}
		String id = session.getId();
		session.invalidate();
		events.publishEvent(new SignedOut(signedIn.userId(), id));
	}

	/**
	 * Ends every session of an account, this browser's last: if the database fails half-way, the person is still signed
	 * in here and can try again.
	 */
	void endAll(HttpServletRequest request, UUID userId) {
		HttpSession session = request.getSession(false);
		String current = session == null ? null : session.getId();
		sessions.findByPrincipalName(userId.toString()).keySet().stream().filter(id -> !id.equals(current))
				.forEach(sessions::deleteById);
		if (session != null) {
			// through the request, so this browser's cookie is taken back too
			session.invalidate();
		}
		events.publishEvent(new SignedOut(userId, null));
	}

	/**
	 * Ends what is left of a deleted account's sign-ins (#3824): this browser's session and every open editor. The stored
	 * sessions went with the account, so a failure here is logged and not thrown: the account is deleted all the same.
	 */
	void accountDeleted(HttpServletRequest request, UUID userId) {
		try {
			HttpSession session = request.getSession(false);
			if (session != null) {
				session.invalidate();
			}
		} catch (RuntimeException e) {
			LOG.warn("The session of a deleted account could not be ended in the usual way", e);
		} finally {
			events.publishEvent(new SignedOut(userId, null, true));
		}
	}

	/** Gives an account's new display name to all its sessions, which keep a copy of it. */
	void rename(HttpServletRequest request, UUID userId, String name) {
		HttpSession current = request.getSession(false);
		if (current != null) {
			current.setAttribute(SignedInSession.NAME, name);
		}
		rename(sessions, userId, name, current == null ? null : current.getId());
	}

	private static <S extends Session> void rename(FindByIndexNameSessionRepository<S> sessions, UUID userId, String name,
			String except) {
		sessions.findByPrincipalName(userId.toString()).forEach((id, session) -> {
			if (!id.equals(except)) {
				session.setAttribute(SignedInSession.NAME, name);
				sessions.save(session);
			}
		});
	}
}
