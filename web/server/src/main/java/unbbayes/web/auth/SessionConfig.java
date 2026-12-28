package unbbayes.web.auth;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;
import org.springframework.session.jdbc.config.annotation.web.http.EnableJdbcHttpSession;
import org.springframework.session.web.http.CookieSerializer;
import org.springframework.session.web.http.DefaultCookieSerializer;

/**
 * Server-side sessions in the database, with sign-in on only (login ADR docs/design/web-login.md §2): Spring
 * Session over JDBC, so a session survives a restart and works with several instances. The cookie is
 * {@code __Host-ubb_session}: {@code Secure}, {@code HttpOnly}, {@code SameSite=Lax}, {@code Path=/}, and with no
 * {@code Domain}, which is what the {@code __Host-} prefix requires. A session ends after 14 idle days; the
 * 90-day absolute limit is {@link SignedInSession}'s, since Spring Session has none. Last-access times are written
 * at most once a minute ({@link ThrottledSessions}), and ended sessions are cleaned up once an hour with everything
 * else ({@link EndedSessions}), not Spring Session's once a minute, which would keep a database that sleeps when idle
 * awake all day. The tables are created
 * by Flyway (V3), not by Spring Session, so the schema has one owner; Boot's own session auto-configuration is
 * excluded in {@code application.properties} so that with {@code auth.mode=off} no session store exists at all.
 */
@Configuration
@ConditionalOnSignIn
@EnableJdbcHttpSession(maxInactiveIntervalInSeconds = SessionConfig.IDLE_SECONDS, tableName = "SPRING_SESSION",
		cleanupCron = Scheduled.CRON_DISABLED, // EndedSessions does it
		flushMode = org.springframework.session.FlushMode.ON_SAVE,
		saveMode = org.springframework.session.SaveMode.ON_SET_ATTRIBUTE)
public class SessionConfig {

	/** Idle timeout: 14 days. */
	static final int IDLE_SECONDS = 14 * 24 * 60 * 60;

	/** The session cookie's name. */
	static final String COOKIE_NAME = SecurityConfig.COOKIE_PREFIX + "session";

	/**
	 * Spring Session's own query for the sessions of one account, with an order. The library reads a new session each time the
	 * id differs from the row before, but its query has no {@code ORDER BY}: when the database returned the rows of two
	 * sessions mixed, each was read as several incomplete ones, and saving those failed (#3646).
	 */
	static final String SESSIONS_OF_AN_ACCOUNT = """
			SELECT S.PRIMARY_ID, S.SESSION_ID, S.CREATION_TIME, S.LAST_ACCESS_TIME, S.MAX_INACTIVE_INTERVAL, SA.ATTRIBUTE_NAME, SA.ATTRIBUTE_BYTES
			FROM %TABLE_NAME% S
			LEFT JOIN %TABLE_NAME%_ATTRIBUTES SA ON S.PRIMARY_ID = SA.SESSION_PRIMARY_ID
			WHERE S.PRINCIPAL_NAME = ?
			ORDER BY S.PRIMARY_ID
			""";

	@Bean
	SessionRepositoryCustomizer<JdbcIndexedSessionRepository> sessionsInOrder() {
		return sessions -> sessions.setListSessionsByPrincipalNameQuery(SESSIONS_OF_AN_ACCOUNT);
	}

	@Bean
	@Primary
	ThrottledSessions<?> throttledSessions(JdbcIndexedSessionRepository sessions) {
		return new ThrottledSessions<>(sessions);
	}

	@Bean
	CookieSerializer cookieSerializer() {
		DefaultCookieSerializer serializer = new DefaultCookieSerializer();
		serializer.setCookieName(COOKIE_NAME);
		serializer.setUseSecureCookie(true);
		serializer.setUseHttpOnlyCookie(true);
		serializer.setSameSite("Lax");
		serializer.setCookiePath("/");
		serializer.setDomainName(null);
		// without an age the browser drops the cookie when it closes. The age is the absolute limit, not the 14 idle
		// days: the cookie is written only when the session is new, so a shorter one would end a session in daily use.
		// The server still ends an idle session after 14 days
		serializer.setCookieMaxAge((int) SignedInSession.ABSOLUTE_LIFETIME.toSeconds());
		return serializer;
	}
}
