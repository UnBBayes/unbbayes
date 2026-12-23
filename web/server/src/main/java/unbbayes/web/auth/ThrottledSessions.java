package unbbayes.web.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.Set;

import org.springframework.session.Session;
import org.springframework.session.SessionRepository;

/**
 * Sessions whose last-access time is written at most once a minute (login ADR docs/design/web-login.md §2). Spring
 * Session writes it on every request, which would be one database write for each read and each asset a signed-in
 * browser asks for. A session therefore may end up to a minute early after its 14 idle days, which nobody notices.
 *
 * @param <S> the wrapped repository's session type
 */
class ThrottledSessions<S extends Session> implements SessionRepository<ThrottledSessions.Throttled<S>> {

	/** The least time between two writes of a session's last-access time. */
	static final Duration INTERVAL = Duration.ofMinutes(1);

	private final SessionRepository<S> sessions;

	ThrottledSessions(SessionRepository<S> sessions) {
		this.sessions = sessions;
	}

	@Override
	public Throttled<S> createSession() {
		return new Throttled<>(sessions.createSession());
	}

	@Override
	public void save(Throttled<S> session) {
		sessions.save(session.session);
	}

	@Override
	public Throttled<S> findById(String id) {
		S session = sessions.findById(id);
		return session == null ? null : new Throttled<>(session);
	}

	@Override
	public void deleteById(String id) {
		sessions.deleteById(id);
	}

	/** A session that skips a last-access time too close to the one it has. */
	static final class Throttled<S extends Session> implements Session {
		private final S session;

		Throttled(S session) {
			this.session = session;
		}

		@Override
		public void setLastAccessedTime(Instant time) {
			if (!time.isBefore(session.getLastAccessedTime().plus(INTERVAL))) {
				session.setLastAccessedTime(time);
			}
		}

		@Override
		public String getId() {
			return session.getId();
		}

		@Override
		public String changeSessionId() {
			return session.changeSessionId();
		}

		@Override
		public <T> T getAttribute(String name) {
			return session.getAttribute(name);
		}

		@Override
		public Set<String> getAttributeNames() {
			return session.getAttributeNames();
		}

		@Override
		public void setAttribute(String name, Object value) {
			session.setAttribute(name, value);
		}

		@Override
		public void removeAttribute(String name) {
			session.removeAttribute(name);
		}

		@Override
		public Instant getCreationTime() {
			return session.getCreationTime();
		}

		@Override
		public Instant getLastAccessedTime() {
			return session.getLastAccessedTime();
		}

		@Override
		public void setMaxInactiveInterval(Duration interval) {
			session.setMaxInactiveInterval(interval);
		}

		@Override
		public Duration getMaxInactiveInterval() {
			return session.getMaxInactiveInterval();
		}

		@Override
		public boolean isExpired() {
			return session.isExpired();
		}
	}
}
