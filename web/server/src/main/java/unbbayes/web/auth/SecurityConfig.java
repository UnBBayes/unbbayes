package unbbayes.web.auth;

import java.util.Arrays;
import java.util.Set;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.firewall.DefaultHttpFirewall;
import org.springframework.security.web.firewall.HttpFirewall;
import org.springframework.security.web.firewall.StrictHttpFirewall;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

import jakarta.servlet.http.HttpServletRequest;

/**
 * The security baseline (login ADR docs/design/web-login.md §2 and rollout item 1, #1351).
 *
 * <ul>
 * <li>{@code auth.mode=off} (the default): the chain lets every request through and adds nothing: no CSRF
 *     check, no security headers, no session, no cookie. Every endpoint and the editor behave as they did before
 *     Spring Security was added ({@code AuthModeOffTest} checks it, headers included).</li>
 * <li>{@code auth.mode=on}: CSRF protection for state changes that a browser's cookie authenticates, and for signing in (the
 *     {@code __Host-XSRF-TOKEN} cookie, echoed by the editor in {@code X-XSRF-TOKEN}); a request with
 *     {@code Authorization: Bearer} ignores cookies and is exempt, which is what makes the exemption safe.
 *     Headers: {@code X-Frame-Options: DENY} and {@code X-Content-Type-Options: nosniff}; the cache headers stay
 *     as the static assets, the gallery and the REST v1 ETags set them. Signing in and out is {@link SignInConfig}'s.
 *     Who may do what comes with #1349.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	/** The cookie names this server sets for a signed-in or guest browser (design §2). */
	static final String COOKIE_PREFIX = "__Host-ubb_";

	/** The CSRF token's cookie, which the editor echoes in {@code X-XSRF-TOKEN} (web/client/src/csrf.ts). */
	static final String CSRF_COOKIE = "__Host-XSRF-TOKEN";

	/** The header the editor echoes it in. */
	static final String CSRF_HEADER = "X-XSRF-TOKEN";

	private static final Set<String> SAFE_METHODS = Set.of("GET", "HEAD", "OPTIONS", "TRACE");

	/**
	 * With sign-in off, a request URL is judged by the same rules as before Spring Security: its default
	 * {@code StrictHttpFirewall} would answer 400 to a path such as {@code /api/networks;x=1}, which the limits'
	 * own tests send to check that a path parameter does not dodge a limit. With sign-in on the strict firewall stays.
	 */
	@Bean
	HttpFirewall httpFirewall(AuthProperties auth) {
		return auth.enabled() ? new StrictHttpFirewall() : new DefaultHttpFirewall();
	}

	/** @param signIn {@link SignInConfig}'s part of the chain; there is one only with sign-in on */
	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, AuthProperties auth,
			ObjectProvider<Customizer<HttpSecurity>> signIn) throws Exception {
		http.authorizeHttpRequests(a -> a.anyRequest().permitAll());
		if (!auth.enabled()) {
			// today's behaviour exactly: nothing added to a request or a response
			http.csrf(c -> c.disable())
					.headers(h -> h.disable())
					.requestCache(r -> r.disable())
					.anonymous(a -> a.disable())
					.logout(l -> l.disable())
					.securityContext(s -> s.disable())
					.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS));
			return http.build();
		}
		CsrfTokenRequestAttributeHandler handler = new CsrfTokenRequestAttributeHandler();
		// a null attribute name loads the token on every request, so the token's cookie is set on the first
		// response and the editor can echo it (Spring Security's single-page-app recipe)
		handler.setCsrfRequestAttributeName(null);
		http.csrf(c -> c.csrfTokenRepository(csrfTokens())
				.csrfTokenRequestHandler(handler)
				.requireCsrfProtectionMatcher(SecurityConfig::needsCsrf))
				.headers(h -> h.cacheControl(cc -> cc.disable()).frameOptions(f -> f.deny())
						.contentTypeOptions(Customizer.withDefaults()))
				.exceptionHandling(e -> e.accessDeniedHandler((request, response, denied) -> {
					if (SignInStartFilter.isStart(request)) {
						SignInStartFilter.refuse(request, response, auth.baseUrl(), SignInOutcome.EXPIRED, 403);
					} else {
						response.sendError(403);
					}
				}))
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
		signIn.getObject().customize(http);
		return http.build();
	}

	/**
	 * The CSRF token's cookie, {@link #CSRF_COOKIE}. A browser takes a {@code __Host-} cookie only from this very host
	 * over a secure connection, so another site under the same domain cannot plant a token it knows and then send it
	 * along with a forged request. The editor's script reads it, so it is not {@code HttpOnly}.
	 */
	private static CookieCsrfTokenRepository csrfTokens() {
		CookieCsrfTokenRepository tokens = new CookieCsrfTokenRepository();
		tokens.setCookieName(CSRF_COOKIE);
		tokens.setHeaderName(CSRF_HEADER);
		tokens.setCookieCustomizer(c -> c.httpOnly(false).secure(true).path("/").sameSite("Lax"));
		return tokens;
	}

	/**
	 * True for a state-changing request that needs the CSRF token: every one, except an API or MCP call that no
	 * cookie of ours authenticates. A call with {@code Authorization: Bearer} is authenticated by the token alone
	 * ({@link BearerRequests} hides its cookies), and one with no cookie of ours has nothing for an attacker's page to
	 * ride on. Signing in is not excepted, even from a browser with no cookie yet: a forged sign-in would leave the
	 * visitor working in the attacker's account.
	 */
	static boolean needsCsrf(HttpServletRequest request) {
		if (SAFE_METHODS.contains(request.getMethod())) {
			return false;
		}
		// the decoded path, which is what the handlers match: /%61pi/ is /api/ here too
		String path = request.getServletPath();
		if (!path.startsWith("/api/") && !path.equals("/mcp")) {
			return true;
		}
		if (BearerRequests.isBearer(request) || request.getCookies() == null) {
			return false;
		}
		return Arrays.stream(request.getCookies()).anyMatch(c -> c.getName().startsWith(COOKIE_PREFIX));
	}
}
