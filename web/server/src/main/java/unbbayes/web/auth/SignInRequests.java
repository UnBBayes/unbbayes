package unbbayes.web.auth;

import java.util.UUID;

import org.springframework.security.oauth2.client.web.AuthorizationRequestRepository;
import org.springframework.security.oauth2.client.web.HttpSessionOAuth2AuthorizationRequestRepository;
import org.springframework.security.oauth2.core.endpoint.OAuth2AuthorizationRequest;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/**
 * The sign-in a browser has under way at a provider, kept in its session, and whether it is to link the provider to
 * an account (login ADR docs/design/web-login.md §1).
 *
 * <p>The account to link to is written into the very request that carries the random {@code state}. The callback can
 * therefore claim it only in the same session and with that {@code state}: a plain sign-in started in another tab, or
 * a callback address made by someone else, never turns into a link.
 */
class SignInRequests implements AuthorizationRequestRepository<OAuth2AuthorizationRequest> {

	/** The attribute of a request to a provider that names the account to link to. */
	private static final String LINK_TO = "ubb.linkTo";

	private final HttpSessionOAuth2AuthorizationRequestRepository requests = new HttpSessionOAuth2AuthorizationRequestRepository();

	/** {@code request} marked as one that links the provider to {@code userId}. */
	static OAuth2AuthorizationRequest linking(OAuth2AuthorizationRequest request, UUID userId) {
		return OAuth2AuthorizationRequest.from(request).attributes(a -> a.put(LINK_TO, userId.toString())).build();
	}

	/** The account the callback being handled is to link to, or null if it is a plain sign-in. */
	static UUID linkTo(HttpServletRequest callback) {
		return callback.getAttribute(LINK_TO) instanceof String id ? UUID.fromString(id) : null;
	}

	@Override
	public OAuth2AuthorizationRequest loadAuthorizationRequest(HttpServletRequest request) {
		return requests.loadAuthorizationRequest(request);
	}

	@Override
	public void saveAuthorizationRequest(OAuth2AuthorizationRequest authorization, HttpServletRequest request,
			HttpServletResponse response) {
		requests.saveAuthorizationRequest(authorization, request, response);
	}

	/** Takes the request that this callback's {@code state} answers, once, and notes what it was for. */
	@Override
	public OAuth2AuthorizationRequest removeAuthorizationRequest(HttpServletRequest request, HttpServletResponse response) {
		OAuth2AuthorizationRequest found = requests.removeAuthorizationRequest(request, response);
		if (found != null) {
			request.setAttribute(LINK_TO, found.getAttribute(LINK_TO));
		}
		return found;
	}
}
