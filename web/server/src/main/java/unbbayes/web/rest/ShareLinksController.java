package unbbayes.web.rest;

import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.actions.ActionException;
import unbbayes.web.access.Authorizer;
import unbbayes.web.access.LinkGrants.Role;
import unbbayes.web.access.ShareLinks;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.GrantCookies;
import unbbayes.web.limits.RateLimiter;
import unbbayes.web.network.NetworkService;

/**
 * Share links (login ADR docs/design/web-login.md §5, #1349): the owner of a private network makes, lists and revokes
 * them, and whoever has one opens the network with it, signed in or not.
 *
 * <p>The page's address is {@code /n/<id>#s=<token>}. A browser does not send the part after {@code #}, so the token is in
 * no log and no {@code Referer}; the page posts it to {@code share-links/redeem} instead.
 */
@RestController
@RequestMapping({ "/api", ApiV1.PREFIX })
@Tag(name = "Share links", description = "Links that open a private network for whoever has them")
@ApiResponse(responseCode = "400", description = "Bad arguments, or this server has no accounts (code not_allowed)",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
public class ShareLinksController {

	/** Links one address may open in a row, then each second: a whole class behind one address opens the same link at once. */
	private static final int REDEEM_BURST = 100;
	private static final int REDEEM_PER_SECOND = 5;

	/** The latest end a link can have: every one up to here can be stored. */
	private static final Instant LATEST_END = Instant.parse("9999-12-31T23:59:59Z");

	/** What a new link should be. */
	@Schema(description = "A new link")
	public record NewLink(
			@Schema(description = "viewer: open, query and export; editor: edit as well", allowableValues = { "viewer", "editor" }) String role,
			@Schema(description = "When it stops working, e.g. 2030-01-31T00:00:00Z; it works until revoked when omitted") String expiresAt) {
	}

	/** A link in an answer. */
	@Schema(description = "A share link")
	@JsonInclude(JsonInclude.Include.NON_NULL)
	public record LinkView(String id, @Schema(allowableValues = { "viewer", "editor" }) String role, String createdAt,
			@Schema(description = "Missing for a link that works until it is revoked") String expiresAt,
			@Schema(description = "Opens the network at /n/<id>#s=<token>. Only in the answer that makes the link: the server "
					+ "does not keep it") String token) {
		static LinkView of(ShareLinks.Link link, String token) {
			return new LinkView(link.id().toString(), link.role().wire(), link.createdAt().toString(),
					link.expiresAt() == null ? null : link.expiresAt().toString(), token);
		}
	}

	/** The token of a link to open. */
	public record Redeem(@Schema(description = "What follows #s= in the link") String token) {
	}

	/** What a link opened. */
	@Schema(description = "The network a link opened")
	public record Redeemed(String networkId, @Schema(allowableValues = { "viewer", "editor" }) String role) {
	}

	private final Authorizer authorizer;
	private final ShareLinks links;
	private final NetworkService networks;
	private final RateLimiter redeems = new RateLimiter(REDEEM_PER_SECOND, REDEEM_BURST);

	ShareLinksController(Authorizer authorizer, ObjectProvider<ShareLinks> links, NetworkService networks) {
		this.authorizer = authorizer;
		this.links = links.getIfAvailable();
		this.networks = networks;
	}

	@GetMapping(path = "/networks/{id}/share-links", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List a network's share links", description = "The links that work now, the oldest first, without "
			+ "their tokens. Only the network's owner may.")
	@ApiResponse(responseCode = "200", description = "The links")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<List<LinkView>> list(@PathVariable String id, HttpServletRequest http) {
		sharer(http, id);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(links.list(id).stream().map(link -> LinkView.of(link, null)).toList());
	}

	@PostMapping(path = "/networks/{id}/share-links", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Make a share link", description = "Anyone with the link can open the network, without an account, "
			+ "until it ends or is revoked. The answer has its token, once. Only the network's owner may, and a network has at "
			+ "most 20 links at a time.")
	@ApiResponse(responseCode = "201", description = "Made; token opens the network at /n/<id>#s=<token>")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<LinkView> create(@PathVariable String id, @RequestBody NewLink request, HttpServletRequest http) {
		UUID owner = sharer(http, id);
		Role role = Role.of(request.role()).orElseThrow(() -> ApiException.of(ActionException.INVALID_ARGUMENTS,
				"role must be viewer or editor", null));
		Instant ends = ends(request.expiresAt());
		ShareLinks.Made made = call(() -> links.create(id, owner, role, ends));
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
				.body(LinkView.of(made.link(), made.token()));
	}

	private static Instant ends(String expiresAt) {
		if (expiresAt == null) {
			return null;
		}
		try {
			Instant ends = Instant.parse(expiresAt);
			if (ends.isAfter(Instant.now()) && !ends.isAfter(LATEST_END)) {
				return ends;
			}
		} catch (DateTimeParseException e) {
			// said below
		}
		throw ApiException.of(ActionException.INVALID_ARGUMENTS, "expiresAt must be a time in the future, before the year 10000",
				"Send one such as 2030-01-31T00:00:00Z, or leave it out.");
	}

	@DeleteMapping("/networks/{id}/share-links/{link}")
	@Operation(summary = "Revoke a share link", description = "The link stops working at once, and the editors it opened are "
			+ "closed (WebSocket close code 4403). Only the network's owner may.")
	@ApiResponse(responseCode = "204", description = "Revoked")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network), or it "
			+ "has no such link, or no longer (code unknown_link)", content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<Void> revoke(@PathVariable String id, @PathVariable String link, HttpServletRequest http) {
		sharer(http, id);
		if (!uuid(link).map(which -> links.revoke(id, which)).orElse(false)) {
			throw ApiException.of(ErrorCodes.UNKNOWN_LINK, "this network has no such link", "It may have been revoked already.");
		}
		return ResponseEntity.noContent().build();
	}

	private static Optional<UUID> uuid(String text) {
		try {
			return Optional.of(UUID.fromString(text));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	@PostMapping(path = "/share-links/redeem", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Open a share link", description = "Lets this browser open the link's network: until its sign-in ends, "
			+ "or when nobody is signed in, by a cookie that lasts as long as the link, and at most 90 days. Opening the link "
			+ "again starts the 90 days again.")
	@ApiResponse(responseCode = "200", description = "The network, and what the link allows there")
	@ApiResponse(responseCode = "400", description = "1000 browsers have the link open already (code not_allowed)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No link that works has this token (code unknown_link)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = "Too many links opened from this address (code rate_limited)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<Redeemed> redeem(@RequestBody Redeem request, HttpServletRequest http, HttpServletResponse response) {
		if (links == null) {
			throw ApiException.of(NetworkService.NOT_ALLOWED, "this server has no share links", null);
		}
		long wait = redeems.tryAcquire(networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For")));
		if (wait > 0) {
			throw ApiException.of(NetworkService.RATE_LIMITED, "too many links opened from this address", "Try again in a moment.")
					.retryAfter((wait + 999) / 1000);
		}
		GrantCookies.Holder holder = GrantCookies.holderOf(caller(http), http);
		ShareLinks.Opened opened = call(() -> links.open(request.token(), holder.hash())).orElseThrow(() -> ApiException.of(
				ErrorCodes.UNKNOWN_LINK, "this link does not work", "It may have been revoked, or be over. Ask for a new one."));
		GrantCookies.send(response, holder, opened.holderEnds());
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(new Redeemed(opened.networkId(), opened.role().wire()));
	}

	/** The account that owns the network; refuses everyone else, before anything about the request is looked at. */
	private UUID sharer(HttpServletRequest http, String id) {
		return call(() -> authorizer.requireSharer(caller(http), id, http.getHeader(NetworkController.OWNER_TOKEN)));
	}

	private static Caller caller(HttpServletRequest http) {
		return Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
	}

	private static <T> T call(Supplier<T> call) {
		try {
			return call.get();
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}
}
