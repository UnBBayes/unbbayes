package unbbayes.web.auth;

import org.springframework.core.annotation.Order;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.stereotype.Component;

import unbbayes.web.HourlyCleanUp;

/** Deletes the sessions that ended, together with the other hourly jobs; Spring Session's own timer is off ({@link SessionConfig}). */
@Component
@ConditionalOnSignIn
@Order(HourlyCleanUp.SESSIONS)
class EndedSessions implements HourlyCleanUp.Task {

	private final JdbcIndexedSessionRepository sessions;

	EndedSessions(JdbcIndexedSessionRepository sessions) {
		this.sessions = sessions;
	}

	@Override
	public void cleanUp() {
		sessions.cleanUpExpiredSessions();
	}
}
