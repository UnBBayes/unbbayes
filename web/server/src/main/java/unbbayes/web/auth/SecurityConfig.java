package unbbayes.web.auth;

import java.util.Set;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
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
import org.springframework.security.web.util.matcher.RequestMatcher;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;

/**
 * The security baseline (login ADR docs/design/web-login.md §2 and rollout item 1, #1351).
 *
 * <ul>
 * <li>{@code auth.mode=off} (the default): the chain lets every request through and adds nothing: no CSRF
 *     check, no security headers, no session, no cookie. Every endpoint and the editor behave as they did before
 *     Spring Security was added ({@code AuthModeOffTest} checks it, headers included).</li>
 * <li>{@code auth.mode=on}: CSRF protection for state changes that a browser's cookie authenticates (the
 *     {@code XSRF-TOKEN} cookie, echoed by the editor in {@code X-XSRF-TOKEN}); a request with
 *     {@code Authorization: Bearer} ignores cookies and is exempt, which is what makes the exemption safe.
 *     Headers: {@code X-Frame-Options: DENY} and {@code X-Content-Type-Options: nosniff}; the cache headers stay
 *     as the static assets, the gallery and the REST v1 ETags set them. Who may do what comes with #1349.</li>
 * </ul>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

	/** The cookie names this server sets for a signed-in or guest browser (design §2). */
	static final String COOKIE_PREFIX = "__Host-ubb_";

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

	@Bean
	SecurityFilterChain securityFilterChain(HttpSecurity http, AuthProperties auth) throws Exception {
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
		// a null attribute name loads the token on every request, so the XSRF-TOKEN cookie is set on the first
		// response and the editor can echo it (Spring Security's single-page-app recipe)
		handler.setCsrfRequestAttributeName(null);
		http.csrf(c -> c.csrfTokenRepository(CookieCsrfTokenRepository.withHttpOnlyFalse())
				.csrfTokenRequestHandler(handler)
				.requireCsrfProtectionMatcher(cookieAuthenticatedStateChange()))
				.headers(h -> h.cacheControl(cc -> cc.disable()).frameOptions(f -> f.deny())
						.contentTypeOptions(Customizer.withDefaults()))
				.sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED));
		return http.build();
	}

	/**
	 * True for a state-changing request that a cookie of ours authenticates and that carries no bearer token:
	 * those need the CSRF token. A request with {@code Authorization: Bearer} is authenticated by the token alone
	 * (every cookie is ignored), and one with no cookie of ours has nothing for an attacker's page to ride on.
	 */
	static RequestMatcher cookieAuthenticatedStateChange() {
		return SecurityConfig::needsCsrf;
	}

	/** See {@link #cookieAuthenticatedStateChange()}. */
	static boolean needsCsrf(HttpServletRequest request) {
		if (SAFE_METHODS.contains(request.getMethod()) || HttpMethod.GET.matches(request.getMethod())) {
			return false;
		}
		String authorization = request.getHeader("Authorization");
		if (authorization != null && authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
			return false;
		}
		Cookie[] cookies = request.getCookies();
		if (cookies == null) {
			return false;
		}
		for (Cookie cookie : cookies) {
			if (cookie.getName().startsWith(COOKIE_PREFIX)) {
				return true;
			}
		}
		return false;
	}
}
