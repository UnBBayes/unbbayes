package unbbayes.web.auth;

import java.io.IOException;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.client.authentication.OAuth2AuthenticationToken;
import org.springframework.security.oauth2.core.OAuth2AuthenticationException;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.security.oauth2.core.user.OAuth2User;
import org.springframework.security.web.authentication.AuthenticationFailureHandler;
import org.springframework.security.web.authentication.AuthenticationSuccessHandler;
import org.springframework.transaction.TransactionException;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * What happens when the browser comes back from a provider: a new session for the account, or none, and then a
 * redirect to the page the sign-in started from. The editor reads the outcome from the {@code signin} parameter:
 * {@link #DONE}, {@link #FAILED} (cancelled, or the provider's answer did not check out) or {@link #ERROR} (this
 * server could not finish it).
 */
class SignInOutcome implements AuthenticationSuccessHandler, AuthenticationFailureHandler {

	static final String DONE = "done";
	static final String FAILED = "failed";
	static final String ERROR = "error";
	/** The provider now signs in to this account too. */
	static final String LINKED = "linked";
	/** Linking was cancelled, did not check out, or its account is no longer signed in here. */
	static final String LINK_FAILED = "link-failed";
	/** This server could not store the link; nothing changed. */
	static final String LINK_ERROR = "link-error";
	/** Linking needs a more recent sign-in ({@link SignedInSession#RECENT}); nothing was sent to the provider. */
	static final String SIGN_IN_AGAIN = "sign-in-again";
	/** Too many sign-ins were started from this address; nothing was sent to the provider. */
	static final String BUSY = "busy";
	/** The form's CSRF token was missing or old; nothing was sent to the provider. */
	static final String EXPIRED = "expired";
	/** That identity already opens another account; nothing changed. */
	static final String LINK_TAKEN = "link-taken";
	/** The account already has another identity of that provider; nothing changed. */
	static final String LINK_EXISTS = "link-exists";

	private static final Logger log = LoggerFactory.getLogger(SignInOutcome.class);

	private final UserStore users;
	private final AccountSessions sessions;
	private final SignInProviders providers;
	private final String baseUrl;

	SignInOutcome(UserStore users, AccountSessions sessions, SignInProviders providers, String baseUrl) {
		this.users = users;
		this.sessions = sessions;
		this.providers = providers;
		this.baseUrl = baseUrl;
	}

	@Override
	public void onAuthenticationSuccess(HttpServletRequest request, HttpServletResponse response,
			Authentication authentication) throws IOException {
		OAuth2AuthenticationToken token = (OAuth2AuthenticationToken) authentication;
		String provider = token.getAuthorizedClientRegistrationId();
		OAuth2User person = token.getPrincipal();
		Instant now = Instant.now();
		ReturnPath back = SignInStartFilter.takeReturnPath(request);
		UUID linkTo = SignInRequests.linkTo(request);
		if (linkTo != null) {
			redirect(response, back, link(request, linkTo, provider, person.getName(), now), provider);
			return;
		}
		Optional<UserStore.User> user;
		try {
			user = users.signIn(provider, person.getName(), name(person), now);
		} catch (DataAccessException | TransactionException e) {
			log.error("Sign-in with {} could not be stored", provider, e);
			redirect(response, back, ERROR, provider);
			return;
		}
		if (user.isEmpty()) {
			redirect(response, back, FAILED, provider);
			return;
		}
		// a session made after the sign-in: whoever planted or saw the old id has nothing, and nothing of a
		// previous account stays
		sessions.end(request);
		new SignedInSession(user.get().id(), user.get().displayName(), provider, authenticatedAt(person, now))
				.store(request.getSession(true), now);
		redirect(response, back, DONE, provider);
	}

	/** Adds the identity to the account that asked for it, if this session is still that account's. */
	private String link(HttpServletRequest request, UUID linkTo, String provider, String subject, Instant now) {
		SignedInSession signedIn = SignedInSession.of(request, now);
		if (signedIn == null || !signedIn.userId().equals(linkTo)) {
			return LINK_FAILED;
		}
		try {
			return switch (users.link(linkTo, provider, subject, now)) {
				case LINKED -> LINKED;
				case TAKEN -> LINK_TAKEN;
				case PROVIDER_IN_USE -> LINK_EXISTS;
				case NO_ACCOUNT -> LINK_FAILED;
			};
		} catch (DataAccessException | TransactionException e) {
			log.error("Linking {} could not be stored", provider, e);
			return LINK_ERROR;
		}
	}

	@Override
	public void onAuthenticationFailure(HttpServletRequest request, HttpServletResponse response,
			AuthenticationException exception) throws IOException {
		String path = request.getServletPath();
		String provider = path.startsWith(SignInProviders.CALLBACK) ? path.substring(SignInProviders.CALLBACK.length()) : "";
		boolean known = providers.has(provider);
		// the error code only if it is one of ours or OAuth's plain ones: the callback's query is anyone's text
		String code = exception instanceof OAuth2AuthenticationException e ? e.getError().getErrorCode() : "";
		log.info("Sign-in with {} did not finish: {}", known ? provider : "an unknown provider",
				code.matches("[a-z_]{1,60}") ? code : "error");
		redirect(response, SignInStartFilter.takeReturnPath(request),
				SignInRequests.linkTo(request) == null ? FAILED : LINK_FAILED, known ? provider : null);
	}

	private void redirect(HttpServletResponse response, ReturnPath back, String outcome, String provider)
			throws IOException {
		response.sendRedirect(back.url(baseUrl, outcome, provider));
	}

	/** The person's name; GitHub's may be empty, and then its login name is used. */
	static String name(OAuth2User person) {
		Object name = person.getAttribute("name");
		if (name instanceof String s && !s.isBlank()) {
			return s;
		}
		return person.getAttribute("login") instanceof String login ? login : null;
	}

	/**
	 * When the provider checked who this is: its own {@code auth_time} if it says (it may be hours ago when the
	 * browser was still signed in there), else now. Never in the future.
	 */
	static Instant authenticatedAt(OAuth2User person, Instant now) {
		Instant said = person instanceof OidcUser oidc ? oidc.getAuthenticatedAt() : null;
		return said == null || said.isAfter(now) ? now : said;
	}
}
