package unbbayes.web.auth;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;

/**
 * {@code GET /api/account}: who this browser is signed in as, and which providers it can sign in with. It exists
 * only with sign-in on. It is the editor's own endpoint, not part of the public REST API.
 */
@Hidden
@RestController
@ConditionalOnSignIn
class AccountController {

	private final UserStore users;
	private final SignInProviders providers;

	AccountController(UserStore users, SignInProviders providers) {
		this.users = users;
		this.providers = providers;
	}

	@GetMapping("/api/account")
	ResponseEntity<Map<String, Object>> account(HttpServletRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		SignedInSession session = SignedInSession.of(request, Instant.now());
		// from the database, so a deleted account is signed out and a changed name shows
		var user = session == null ? null : users.byId(session.userId()).orElse(null);
		body.put("signedIn", user != null);
		if (user != null) {
			body.put("displayName", user.displayName());
			body.put("provider", session.provider());
			body.put("authenticatedAt", session.authenticatedAt().toString());
		}
		body.put("providers", providers.registrations().stream()
				.map(r -> Map.of("id", r.getRegistrationId(), "name", r.getClientName())).toList());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
	}
}
