package unbbayes.web.auth;

import java.time.Instant;

import org.springframework.session.FindByIndexNameSessionRepository;
import org.springframework.session.Session;
import org.springframework.stereotype.Component;

/** Whether a session still signs someone in, for what outlives the request that carried it (#1349). */
@Component
@ConditionalOnSignIn
public class LiveSessions {

	private final FindByIndexNameSessionRepository<?> sessions;

	LiveSessions(FindByIndexNameSessionRepository<?> sessions) {
		this.sessions = sessions;
	}

	/** False once the session was signed out, idled out or passed its age limit. Reading it does not count as use. */
	public boolean isSignedIn(String sessionId) {
		Session session = sessions.findById(sessionId);
		return session != null && !session.isExpired() && SignedInSession.holds(session, Instant.now());
	}
}
