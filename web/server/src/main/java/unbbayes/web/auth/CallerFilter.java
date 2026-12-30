package unbbayes.web.auth;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Set;

import org.json.JSONObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.limits.ClientAddress;
import unbbayes.web.network.NetworkService;
import unbbayes.web.rest.ApiV1;
import unbbayes.web.rest.ErrorCodes;

/**
 * Resolves the {@link Caller} once per HTTP request and keeps it in the request attribute {@link #ATTRIBUTE}
 * (design docs/design/web-login.md §2). A browser whose session holds a sign-in is that {@link Caller.Kind#USER}; one
 * with a guest cookie is that {@link Caller.Kind#GUEST}, and using the editor renews the cookie (#1348). The
 * public API ({@link ApiV1}) is for accounts and tokens only (design §4), so to it a guest is nobody. There, and only there,
 * {@code Authorization: Bearer} with a personal access token ({@link ApiTokens}, #1352) makes the caller that token's
 * account; with anything else in it the request is refused here, and never answered as somebody else's. Whoever they are,
 * the caller also has the share links this browser opened ({@link GrantCookies}, #1349);
 * everyone else, and everyone with {@code auth.mode=off}, is anonymous. Limits are keyed on the client's address
 * either way. It runs after Spring Security's chain, and so after the session is available.
 */
@Component
@Order(CallerFilter.AFTER_SECURITY)
public class CallerFilter extends OncePerRequestFilter {

	/** The request attribute holding the resolved {@link Caller}. */
	public static final String ATTRIBUTE = Caller.class.getName();

	/** Spring Security's chain is at -100. */
	static final int AFTER_SECURITY = -90;

	private final boolean trustProxy;
	private final AuthProperties auth;
	private final GuestCookies guests;
	/** None with {@code auth.mode=off}, where a bearer token is ignored. */
	private final ObjectProvider<ApiTokens> tokens;

	public CallerFilter(@Value("${unbbayes.web.trust-proxy:false}") boolean trustProxy, AuthProperties auth,
			GuestCookies guests, ObjectProvider<ApiTokens> tokens) {
		this.tokens = tokens;
		this.guests = guests;
		this.trustProxy = trustProxy;
		this.auth = auth;
	}

	/** An anonymous caller, keyed on the client's address (the last X-Forwarded-For with trust-proxy). */
	public static Caller resolve(String remoteAddress, String forwardedFor, boolean trustProxy) {
		return Caller.anonymous(ClientAddress.of(remoteAddress, forwardedFor, trustProxy));
	}

	@Override
	protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
			throws ServletException, IOException {
		Caller caller = resolve(request.getRemoteAddr(), request.getHeader("X-Forwarded-For"), trustProxy);
		if (auth.enabled() && ApiV1.isV1(request) && BearerRequests.isBearer(request)) {
			ApiTokens.Holder holder = tokens.getObject().find(BearerRequests.token(request)).orElse(null);
			if (holder == null) {
				response.setHeader(HttpHeaders.WWW_AUTHENTICATE, "Bearer");
				refuse(response, ErrorCodes.UNAUTHENTICATED, "this access token does not work",
						"It may be mistyped, expired or revoked. Make a new one on your account page.");
				return;
			}
			caller = new Caller(Caller.Kind.USER, holder.userId().toString(), holder.displayName(), caller.clientKey(),
					holder.scopes());
			if (!caller.covers(Caller.READ)) {
				refuse(response, NetworkService.FORBIDDEN_ROLE, "this access token is not for the REST API (insufficient_scope)",
						"Use one with the scope read or write.");
				return;
			}
			request.setAttribute(ATTRIBUTE, caller);
			chain.doFilter(request, response);
			return;
		}
		SignedInSession signedIn = auth.enabled() ? SignedInSession.of(request, Instant.now()) : null;
		if (signedIn != null) {
			caller = new Caller(Caller.Kind.USER, signedIn.userId().toString(), signedIn.displayName(),
					caller.clientKey(), Set.of());
		} else {
			String guest = ApiV1.isV1(request) ? null : guests.principal(request).orElse(null);
			if (guest != null) {
				caller = GuestCookies.guest(guest, caller.clientKey());
				// a call or a connection of the editor's; not its files, which caches may share
				if (!answersEverybodyAlike(request.getServletPath())
						&& (request.getServletPath().startsWith("/api/") || request.getServletPath().startsWith("/ws/"))) {
					guests.renew(request, response);
				}
			}
		}
		if (auth.enabled()) {
			caller = caller.withHolders(GrantCookies.holders(request, signedIn != null));
		}
		request.setAttribute(ATTRIBUTE, caller);
		chain.doFilter(request, response);
	}

	/** The gallery's answers (#1339) are public: a shared cache may keep them, so no cookie may go with them. */
	private static boolean answersEverybodyAlike(String path) {
		return path.equals("/api/gallery") || path.startsWith("/api/gallery/");
	}

	/** An answer in the API's own form; the handlers that usually write it are not reached. */
	private static void refuse(HttpServletResponse response, String code, String message, String hint) throws IOException {
		response.setStatus(ErrorCodes.status(code).value());
		response.setHeader(HttpHeaders.CACHE_CONTROL, "no-store");
		response.setContentType(MediaType.APPLICATION_JSON_VALUE);
		response.setCharacterEncoding(StandardCharsets.UTF_8.name());
		response.getWriter().write(new JSONObject().put("code", code).put("message", message).put("hint", hint).toString());
	}
}
