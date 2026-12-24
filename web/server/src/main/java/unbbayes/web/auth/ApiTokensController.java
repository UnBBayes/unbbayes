package unbbayes.web.auth;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import unbbayes.web.rest.ApiError;

/**
 * The signed-in person's personal access tokens (login ADR docs/design/web-login.md §6, screen
 * docs/design/web-sign-in-ux.md §10, #1352). Like {@link AccountController} these are the editor's own endpoints: only a
 * session opens them, so a token can neither make nor list tokens, and changes need the CSRF token.
 *
 * <ul>
 * <li>{@code GET /api/account/tokens}: the tokens, without their secrets;</li>
 * <li>{@code POST /api/account/tokens}: a new one; only this answer has its text;</li>
 * <li>{@code DELETE /api/account/tokens/<id>}: it stops working at once.</li>
 * </ul>
 */
@Hidden
@RestController
@RequestMapping("/api/account/tokens")
@ConditionalOnSignIn
class ApiTokensController {

	private final ApiTokens tokens;
	private final UserStore users;

	ApiTokensController(ApiTokens tokens, UserStore users) {
		this.tokens = tokens;
		this.users = users;
	}

	/** A new token: {@code expiresInDays} from 1 to 365. */
	record NewToken(String name, List<String> scopes, Integer expiresInDays) {
	}

	/** The account signed in to this browser, unless it was deleted meanwhile. */
	private Optional<UUID> signedIn(HttpServletRequest request) {
		return Optional.ofNullable(SignedInSession.of(request, Instant.now())).flatMap(s -> users.byId(s.userId()))
				.map(UserStore.User::id);
	}

	@GetMapping
	ResponseEntity<Object> list(HttpServletRequest request) {
		return signedIn(request).map(user -> answer(HttpStatus.OK, tokens.list(user).stream().map(t -> view(t, null)).toList()))
				.orElseGet(ApiTokensController::signedOut);
	}

	@PostMapping
	ResponseEntity<Object> create(HttpServletRequest request, @RequestBody NewToken body) {
		Optional<UUID> user = signedIn(request);
		if (user.isEmpty()) {
			return signedOut();
		}
		Optional<String> name = UserStore.checkedName(body.name());
		if (name.isEmpty()) {
			return answer(HttpStatus.BAD_REQUEST, new ApiError("invalid_name",
					"a token's name has 1 to " + UserStore.MAX_NAME + " characters", null));
		}
		Set<String> scopes = body.scopes() == null || body.scopes().contains(null) ? Set.of() : Set.copyOf(body.scopes());
		if (scopes.isEmpty() || !Caller.SCOPES.containsAll(scopes)) {
			return answer(HttpStatus.BAD_REQUEST, new ApiError("invalid_scopes",
					"a token needs at least one scope, each one of read, write and mcp", null));
		}
		long most = ApiTokens.LONGEST.toDays();
		if (body.expiresInDays() == null || body.expiresInDays() < 1 || body.expiresInDays() > most) {
			return answer(HttpStatus.BAD_REQUEST, new ApiError("invalid_expiry", "expiresInDays must be 1 to " + most, null));
		}
		return tokens.create(user.get(), name.get(), scopes, Duration.ofDays(body.expiresInDays()))
				.map(made -> answer(HttpStatus.CREATED, view(made.token(), made.text())))
				.orElseGet(() -> answer(HttpStatus.CONFLICT, new ApiError("too_many_tokens",
						"an account can have " + ApiTokens.MOST + " tokens at a time", "Revoke one that is no longer needed first.")));
	}

	@DeleteMapping("/{id}")
	ResponseEntity<Object> revoke(HttpServletRequest request, @PathVariable String id) {
		return signedIn(request).map(user -> tokens.revoke(user, id) ? answer(HttpStatus.NO_CONTENT, null)
				: answer(HttpStatus.NOT_FOUND, new ApiError("unknown_token", "this account has no such token",
						"It may have been revoked already.")))
				.orElseGet(ApiTokensController::signedOut);
	}

	/** @param text the token itself, or null */
	private static Map<String, Object> view(ApiTokens.Token token, String text) {
		Map<String, Object> ret = new LinkedHashMap<>();
		ret.put("id", token.id());
		ret.put("name", token.name());
		// in the order people know them
		ret.put("scopes", Caller.SCOPES.stream().filter(token.scopes()::contains).toList());
		ret.put("createdAt", token.createdAt().toString());
		ret.put("lastUsedAt", token.lastUsedAt() == null ? null : token.lastUsedAt().toString());
		ret.put("expiresAt", token.expiresAt().toString());
		if (text != null) {
			ret.put("token", text);
		}
		return ret;
	}

	private static ResponseEntity<Object> signedOut() {
		return answer(HttpStatus.UNAUTHORIZED, new ApiError("login_required", "nobody is signed in here", "Sign in first."));
	}

	private static ResponseEntity<Object> answer(HttpStatus status, Object body) {
		return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
	}
}
