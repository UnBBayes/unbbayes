package unbbayes.web.auth;

import java.io.IOException;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.util.unit.DataSize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.web.access.Authorizer;
import unbbayes.web.limits.AccountLimits;
import unbbayes.web.limits.ReadRates;
import unbbayes.web.network.NetworkService;
import unbbayes.web.rest.ApiError;

/**
 * The account of the person signed in to this browser (login ADR docs/design/web-login.md §1, screens
 * docs/design/web-sign-in-ux.md §9). It exists only with sign-in on. These are the editor's own endpoints, not part of
 * the public REST API; only a session opens them, never a bearer token, and changes need the CSRF token.
 *
 * <ul>
 * <li>{@code GET /api/account}: who is signed in, how, and which providers there are; for a visitor, a guest's limits;</li>
 * <li>{@code PATCH /api/account}: a new display name;</li>
 * <li>{@code DELETE /api/account/identities/<provider>}: unlink a provider, except the last one, after a recent sign-in;</li>
 * <li>{@code GET /api/account/deletion}: what deleting the account would delete (#3824), and who could take each shared
 * network over (#3825);</li>
 * <li>{@code DELETE /api/account}: delete it, after a recent sign-in; this cannot be undone;</li>
 * <li>{@code GET /api/account/data}: everything the account has, as a ZIP (#3825);</li>
 * <li>{@code POST /api/account/claimable}: the networks this browser made before, which the account can claim (#1348);</li>
 * <li>{@code POST /api/account/sign-out-everywhere}.</li>
 * </ul>
 *
 * Linking a provider is a trip to that provider: {@code POST /account/link/<provider>}, {@link SignInConfig}.
 */
@Hidden
@RestController
@ConditionalOnSignIn
class AccountController {

	private final UserStore users;
	private final AccountSessions sessions;
	private final SignInProviders providers;
	private final GuestCookies guests;
	private final NetworkService networks;
	private final AccountLimits limits;
	private final DataSize largestImport;
	private final Authorizer authorizer;
	private final AccountDeletion deletion;
	private final DataDownload download;
	private final ReadRates reads;

	AccountController(UserStore users, AccountSessions sessions, SignInProviders providers, GuestCookies guests,
			NetworkService networks, AccountLimits limits, Authorizer authorizer, AccountDeletion deletion, DataDownload download, ReadRates reads,
			@Value("${spring.servlet.multipart.max-file-size:1MB}") DataSize largestImport) {
		this.authorizer = authorizer;
		this.deletion = deletion;
		this.download = download;
		this.reads = reads;
		this.guests = guests;
		this.networks = networks;
		this.limits = limits;
		this.largestImport = largestImport;
		this.users = users;
		this.sessions = sessions;
		this.providers = providers;
	}

	/** The body of {@code PATCH /api/account}. */
	record Rename(String displayName) {
	}

	/** This browser's sign-in and its account as the database has it; empty if signed out or the account is deleted. */
	private Optional<SignedInSession> signedIn(HttpServletRequest request) {
		SignedInSession session = SignedInSession.of(request, Instant.now());
		return session == null ? Optional.empty()
				: users.byId(session.userId()).map(u -> new SignedInSession(u.id(), u.displayName(), session.provider(),
						session.authenticatedAt()));
	}

	@GetMapping("/api/account")
	ResponseEntity<Object> account(HttpServletRequest request) {
		Map<String, Object> body = new LinkedHashMap<>();
		Optional<SignedInSession> session = signedIn(request);
		body.put("signedIn", session.isPresent());
		session.ifPresent(s -> {
			// so the editor can keep unsent edits for this account and no other (#3075)
			body.put("id", s.userId().toString());
			body.put("displayName", s.displayName());
			body.put("provider", s.provider());
			body.put("authenticatedAt", s.authenticatedAt().toString());
			// without the provider's id for the person, which the page has no use for
			body.put("identities", users.identities(s.userId()).stream()
					.map(i -> Map.of("provider", i.provider(), "linkedAt", i.linkedAt().toString())).toList());
		});
		body.put("providers", providers.registrations().stream()
				.map(r -> Map.of("id", r.getRegistrationId(), "name", r.getClientName())).toList());
		if (session.isEmpty()) {
			body.put("guest", guest(request));
		}
		return answer(HttpStatus.OK, body);
	}

	/**
	 * What a visitor may have as a guest and with an account, for the editor's words about the limits (#1348). It answers
	 * the same whether or not the browser has a guest cookie yet.
	 */
	private Map<String, Object> guest(HttpServletRequest request) {
		AccountLimits.Guest guest = limits.guest();
		Map<String, Object> ret = new LinkedHashMap<>();
		ret.put("networksUsed", guests.principal(request).map(networks::guestNetworkCount).orElse(0L));
		ret.put("keptDays", guest.keptFor().toDays());
		ret.put("limits", Map.of("networks", guest.networks(), "nodes", Math.min(guest.nodes(), networks.maxNodes()),
				"compileCells", Math.min(guest.compileCells(), networks.maxCompileCells()), "importBytes",
				Math.min(guest.importBytes(), largestImport.toBytes())));
		ret.put("signedInLimits", Map.of("networks", limits.userNetworks(), "nodes", networks.maxNodes(), "compileCells",
				networks.maxCompileCells(), "importBytes", largestImport.toBytes()));
		return ret;
	}

	@PatchMapping("/api/account")
	ResponseEntity<Object> rename(HttpServletRequest request, @RequestBody Rename body) {
		Optional<SignedInSession> session = signedIn(request);
		if (session.isEmpty()) {
			return signedOut();
		}
		Optional<String> name = users.rename(session.get().userId(), body.displayName());
		if (name.isEmpty()) {
			return answer(HttpStatus.BAD_REQUEST, new ApiError("invalid_name",
					"a display name has 1 to " + UserStore.MAX_NAME + " characters", null));
		}
		sessions.rename(request, session.get().userId(), name.get());
		return account(request);
	}

	@DeleteMapping("/api/account/identities/{provider}")
	ResponseEntity<Object> unlink(HttpServletRequest request, @PathVariable String provider) {
		Optional<SignedInSession> session = signedIn(request);
		if (session.isEmpty()) {
			return signedOut();
		}
		if (!SignedInSession.isRecent(request, Instant.now())) {
			return notRecent();
		}
		return switch (users.unlink(session.get().userId(), provider, providers.ids())) {
			case DONE -> account(request);
			case NOT_LINKED -> answer(HttpStatus.NOT_FOUND, new ApiError("not_linked", "this account has no such sign-in method", null));
			case LAST -> answer(HttpStatus.CONFLICT, new ApiError("last_sign_in_method",
					"this is the account's only working sign-in method", "Link another one first."));
		};
	}

	/**
	 * <i>Download my data</i> (#3825): the account and its networks as one ZIP. One download is made at a time, and each
	 * counts as a read of the account.
	 */
	@GetMapping("/api/account/data")
	ResponseEntity<Object> data(HttpServletRequest request, HttpServletResponse response) throws IOException {
		Optional<SignedInSession> session = signedIn(request);
		if (session.isEmpty()) {
			return signedOut();
		}
		UUID user = session.get().userId();
		long wait = reads.tryAcquire("user:" + user);
		if (wait > 0) {
			return later((wait + 999) / 1000);
		}
		if (!download.start()) {
			return later(10);
		}
		try {
			// written as it is made, so that the server never holds it whole
			response.setContentType("application/zip");
			response.setHeader(HttpHeaders.CONTENT_DISPOSITION,
					ContentDisposition.attachment().filename("unbbayes-my-data.zip").build().toString());
			response.setHeader(HttpHeaders.CACHE_CONTROL, CacheControl.noStore().getHeaderValue());
			download.write(user, response.getOutputStream());
			return null; // the response is written
		} finally {
			download.finished();
		}
	}

	private static ResponseEntity<Object> later(long seconds) {
		return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header(HttpHeaders.RETRY_AFTER, Long.toString(seconds))
				.cacheControl(CacheControl.noStore())
				.body(new ApiError("rate_limited", "too many downloads", "Try again in " + seconds + " s."));
	}

	/** What the page says before the person confirms: {@link AccountDeletion.Preview}. */
	@GetMapping("/api/account/deletion")
	ResponseEntity<Object> deletion(HttpServletRequest request) {
		Optional<SignedInSession> session = signedIn(request);
		if (session.isEmpty()) {
			return signedOut();
		}
		// asked here already, so that nobody chooses who gets each network and is then sent away to sign in (#3825)
		return SignedInSession.isRecent(request, Instant.now())
				? answer(HttpStatus.OK, deletion.preview(session.get().userId()))
				: notRecent();
	}

	/**
	 * The body of {@code DELETE /api/account}, which may be left out.
	 *
	 * @param handOver who takes a shared network over, by the network's id (#3825)
	 * @param delete   the ids of the shared networks to delete for everybody: each network that somebody can edit is in one
	 *                 of the two, and the others are deleted without being named
	 */
	record Deletion(Map<String, UUID> handOver, Set<String> delete) {
	}

	/**
	 * Why {@code DELETE /api/account} changed nothing: {@link ApiError}'s fields and the network concerned, so that the page
	 * can say it beside that one.
	 */
	record NetworkRefusal(String code, String message, String hint, String network) {
	}

	/**
	 * Deletes the account. It does not ask whether this server lets networks be deleted ({@code unbbayes.web.allow-delete}):
	 * that protects networks from people they don't belong to, and this account is the caller's own. If a network can't be
	 * handed over as asked, or one that somebody can edit has no choice, the answer is 409 and nothing is deleted.
	 */
	@DeleteMapping("/api/account")
	ResponseEntity<Object> delete(HttpServletRequest request, @RequestBody(required = false) Deletion body) {
		Optional<SignedInSession> session = signedIn(request);
		if (session.isEmpty()) {
			return signedOut();
		}
		if (!SignedInSession.isRecent(request, Instant.now())) {
			return notRecent();
		}
		UUID user = session.get().userId();
		Map<String, UUID> handOver = body == null || body.handOver() == null ? Map.of() : body.handOver();
		Set<String> delete = body == null || body.delete() == null ? Set.of() : body.delete();
		try {
			if (!deletion.delete(user, Instant.now(), handOver, delete)) {
				return signedOut(); // another tab was faster
			}
		} catch (AccountDeletion.Refused refused) {
			return answer(HttpStatus.CONFLICT, new NetworkRefusal(refused.code(),
					"network " + refused.network() + " can't be handed over or deleted as asked",
					"Load the page again and choose again.", refused.network()));
		}
		sessions.accountDeleted(request, user);
		deletion.handedOver(handOver.keySet());
		return answer(HttpStatus.NO_CONTENT, null);
	}

	private static ResponseEntity<Object> notRecent() {
		return answer(HttpStatus.FORBIDDEN, new ApiError("recent_sign_in_required",
				"this needs a sign-in from the last " + SignedInSession.RECENT.toMinutes() + " minutes", "Sign in again first."));
	}

	/** Owner tokens asked about at once: more than the editor remembers networks for. */
	private static final int MOST_TOKENS = 100;

	/** The body of {@code POST /api/account/claimable}: the owner tokens this browser still has, by network. */
	record Owned(Map<String, String> owned) {
	}

	/**
	 * What the editor offers to keep right after a sign-in (login ADR §3, "Claiming"): {@code guest}, the networks this
	 * browser made as a guest, and {@code owned}, the ids of those whose owner token it sent and that nobody has claimed.
	 * A POST so that no token gets into an address or a log. Each one is then claimed by its own call.
	 */
	@PostMapping("/api/account/claimable")
	ResponseEntity<Object> claimable(HttpServletRequest request, @RequestBody Owned body) {
		if (signedIn(request).isEmpty()) {
			return signedOut();
		}
		Map<String, String> owned = body.owned() == null ? Map.of() : body.owned();
		if (owned.size() > MOST_TOKENS) {
			return answer(HttpStatus.BAD_REQUEST, new ApiError("too_many_networks",
					"at most " + MOST_TOKENS + " networks can be asked about at once", null));
		}
		Caller caller = (Caller) request.getAttribute(CallerFilter.ATTRIBUTE);
		return answer(HttpStatus.OK, Map.of(
				"guest", guests.principal(request).map(g -> networks.listOwnedByGuest(g, MOST_TOKENS)).orElse(List.of()),
				"owned", owned.entrySet().stream().filter(e -> authorizer.claimable(caller, e.getKey(), e.getValue()))
						.map(Map.Entry::getKey).toList()));
	}

	@PostMapping("/api/account/sign-out-everywhere")
	ResponseEntity<Object> signOutEverywhere(HttpServletRequest request) {
		// not signedIn(): a deleted account's sessions can be ended too
		SignedInSession session = SignedInSession.of(request, Instant.now());
		if (session == null) {
			return signedOut();
		}
		sessions.endAll(request, session.userId());
		return answer(HttpStatus.NO_CONTENT, null);
	}

	private static ResponseEntity<Object> signedOut() {
		return answer(HttpStatus.UNAUTHORIZED, new ApiError("login_required", "nobody is signed in here", "Sign in first."));
	}

	private static ResponseEntity<Object> answer(HttpStatus status, Object body) {
		return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(body);
	}
}
