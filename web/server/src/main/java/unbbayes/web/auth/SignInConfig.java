package unbbayes.web.auth;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.DefaultOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestRedirectFilter;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;
import org.springframework.security.web.context.RequestAttributeSecurityContextRepository;
import org.springframework.transaction.PlatformTransactionManager;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * Signing in and out with OAuth 2.0 and OpenID Connect providers, with sign-in on only (login ADR
 * docs/design/web-login.md §1, #1347):
 *
 * <ul>
 * <li>{@code POST /auth/login/<provider>} sends the browser to the provider, with {@code state}, PKCE and, for
 *     OpenID Connect, a {@code nonce};</li>
 * <li>{@code GET /auth/callback/<provider>} is the fixed address it comes back to;</li>
 * <li>{@code POST /auth/logout} ends the session and answers 204.</li>
 * </ul>
 *
 * Spring Security keeps nothing of the result: its security context lives only for the callback request and the
 * provider's tokens are not stored anywhere. {@link SignInOutcome} writes the account's id into a new session.
 */
@Configuration
@ConditionalOnSignIn
class SignInConfig {

	@Bean
	@ConditionalOnMissingBean // a test replaces the providers' addresses
	SignInProviders signInProviders(AuthProperties auth) {
		return SignInProviders.of(auth);
	}

	@Bean
	UserStore userStore(JdbcTemplate jdbc, PlatformTransactionManager transactions) {
		return new UserStore(jdbc, transactions);
	}

	/** Adds sign-in and sign-out to the filter chain of {@link SecurityConfig}. */
	@Bean
	Customizer<HttpSecurity> signIn(AuthProperties auth, SignInProviders providers, UserStore users,
			@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy) {
		var registrations = new InMemoryClientRegistrationRepository(providers.registrations());
		SignInOutcome outcome = new SignInOutcome(users, providers, auth.baseUrl());
		return http -> http.securityContext(s -> s.securityContextRepository(new RequestAttributeSecurityContextRepository()))
				// SignInOutcome alone replaces the session. Spring Security's own step, before it, only renames the
				// session in memory: invalidating it would then delete the new, unsaved id, and the next getSession
				// would find the old one through the browser's cookie and sign the person in under the planted id
				.sessionManagement(s -> s.sessionFixation(f -> f.none()))
				.addFilterBefore(new SignInStartFilter(providers, trustProxy), OAuth2AuthorizationRequestRedirectFilter.class)
				.oauth2Login(o -> o.clientRegistrationRepository(registrations)
						.authorizedClientRepository(new NoTokens())
						// this server's own page has the sign-in dialog: no generated login page
						.loginPage("/")
						.authorizationEndpoint(a -> a.authorizationRequestResolver(new PostOnly(registrations)))
						.redirectionEndpoint(r -> r.baseUri(SignInProviders.CALLBACK + "*"))
						.successHandler(outcome).failureHandler(outcome))
				.logout(l -> l.logoutUrl("/auth/logout")
						.logoutSuccessHandler((request, response, a) -> response.setStatus(HttpServletResponse.SC_NO_CONTENT)));
	}

	/** Turns a request into a redirect to a provider, with PKCE, and only a {@code POST} that names one. */
	private static final class PostOnly implements OAuth2AuthorizationRequestResolver {
		private final DefaultOAuth2AuthorizationRequestResolver resolver;

		PostOnly(InMemoryClientRegistrationRepository registrations) {
			resolver = new DefaultOAuth2AuthorizationRequestResolver(registrations,
					SignInStartFilter.START.substring(0, SignInStartFilter.START.length() - 1));
			// Spring turns PKCE on by itself only for clients without a secret
			resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
		}

		@Override
		public OAuth2AuthorizationRequest resolve(HttpServletRequest request) {
			return SignInStartFilter.isStart(request) ? resolver.resolve(request) : null;
		}

		@Override
		public OAuth2AuthorizationRequest resolve(HttpServletRequest request, String registrationId) {
			return SignInStartFilter.isStart(request) ? resolver.resolve(request, registrationId) : null;
		}
	}

	/** Forgets the provider's tokens: they were used once, to learn who signed in. */
	private static final class NoTokens implements OAuth2AuthorizedClientRepository {
		@Override
		public <T extends OAuth2AuthorizedClient> T loadAuthorizedClient(String registrationId, Authentication principal,
				HttpServletRequest request) {
			return null;
		}

		@Override
		public void saveAuthorizedClient(OAuth2AuthorizedClient client, Authentication principal,
				HttpServletRequest request, HttpServletResponse response) {
			// not kept
		}

		@Override
		public void removeAuthorizedClient(String registrationId, Authentication principal, HttpServletRequest request,
				HttpServletResponse response) {
			// nothing was kept
		}
	}
}
