package unbbayes.web.rest;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import org.json.JSONObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.ContentDisposition;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.actions.ActionException;
import unbbayes.web.access.Authorizer;
import unbbayes.web.access.Authorizer.Need;
import unbbayes.web.access.LinkGrants.Grant;
import unbbayes.web.access.GivenNetworks;
import unbbayes.web.access.NetworkMembers;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.GuestCookies;
import unbbayes.web.editing.EditRates;
import unbbayes.web.gallery.Gallery;
import unbbayes.web.gallery.GalleryModel;
import unbbayes.web.limits.ReadRates;
import unbbayes.web.network.GuestLimit;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkFiles;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;
import unbbayes.web.network.Ownership;

/**
 * The REST API over the network service (design D5, issue #747): create, import, read, export and
 * query networks. Editing goes over the WebSocket (slice 5); every call here is read-only except
 * create, import and delete.
 */
@RestController
@RequestMapping({ NetworkController.UNVERSIONED, NetworkController.V1 })
@Tag(name = "Networks", description = "Create, import, read, export and query Bayesian networks")
@ApiResponse(responseCode = "400", description = "Bad arguments: unknown node or state, bad evidence, unsupported format",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "503", description = "The network's queue is full (code busy); try again shortly",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
public class NetworkController {

	/** The 1.x web client's path, kept unchanged until that client moves to v1 (ADR #1315, §1). */
	static final String UNVERSIONED = "/api/networks";

	/** The public, versioned contract (ADR #1315, #1463): the same handlers, under /api/v1. */
	static final String V1 = "/api/v1/networks";

	/** The lists of a signed-in caller: their own networks, and those of others they joined (#1349). */
	private static final String MINE = "mine";
	private static final String SHARED = "shared";

	/** The name of a network created without one. */
	static final String DEFAULT_NAME = "Untitled";

	/** Who REST calls act as when nobody is signed in; else see {@link Authorizer#author}. */
	static final String AUTHOR = "anonymous";

	private static final MediaType XML = MediaType.APPLICATION_XML;
	private static final MediaType NET = new MediaType("text", "plain", StandardCharsets.UTF_8);
	private static final MediaType GZIP = new MediaType("application", "gzip");

	private final NetworkService networks;
	private final Authorizer authorizer;
	private final GuestCookies guests;
	/** Null with sign-in off. */
	private final NetworkMembers members;
	private final GivenNetworks given;
	private final long timeoutSeconds;
	/** Null while the gallery is switched off (#1339). */
	private final Gallery gallery;

	/**
	 * A short tag of the engine version (core and web server), in the network document's ETag: the model
	 * at a version never changes, but its JSON may across server releases, so a strong ETag must not
	 * outlive an upgrade (review of #1644).
	 */
	private final String engineTag;

	/** How fast each person and each address may work, on a server with sign-in (#3696). */
	private final EditRates rates;
	/** What the document says about {@link #checkRate}. */
	static final String TOO_FAST = "On a server with sign-in: too many calls from this account or address, "
			+ "its open editors included (code rate_limited); see Retry-After";
	/** What the document says about the calls that take from {@link ReadRates}. */
	static final String TOO_MANY_READS = "Too many reads from this account or address (code rate_limited); see Retry-After";
	/** How fast each account and address may read (#3778). */
	private final ReadRates reads;

	public NetworkController(NetworkService networks, Authorizer authorizer, GuestCookies guests,
			ObjectProvider<NetworkMembers> members,
			ObjectProvider<GivenNetworks> given,
			@Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds,
			ObjectProvider<BuildProperties> build, EditRates rates, ReadRates reads,
			ObjectProvider<Gallery> gallery, @Value("${unbbayes.web.gallery.enabled:false}") boolean galleryEnabled) {
		this.gallery = galleryEnabled ? gallery.getIfAvailable() : null;
		this.rates = rates;
		this.reads = reads;
		this.networks = networks;
		this.authorizer = authorizer;
		this.given = given.getIfAvailable();
		this.guests = guests;
		this.members = members.getIfAvailable();
		this.timeoutSeconds = timeoutSeconds;
		this.engineTag = engineTag(ActionsController.engineVersion(build.getIfAvailable()));
	}

	/**
	 * Takes one call from the caller's rate, the same one that their editors take from (#3696). With sign-in off nothing is
	 * counted here, as before: v1 has no limits of its own there (docs/design/rest-v1.md §8).
	 */
	static void checkRate(EditRates rates, Authorizer authorizer, NetworkService networks, HttpServletRequest http) {
		if (!authorizer.enabled()) {
			return;
		}
		EditRates.TooFast tooFast = rates.take(Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE)),
				networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For")));
		if (tooFast != null) {
			long seconds = (tooFast.waitMillis() + 999) / 1000;
			throw ApiException.of(NetworkService.RATE_LIMITED, "too many calls from " + tooFast.from() + " (the limit is "
					+ tooFast.perSecond() + " a second)", "Try again in " + seconds + " s.").retryAfter(seconds);
		}
	}

	/** The first 8 hex digits of the engine version's SHA-256. */
	static String engineTag(String engine) {
		try {
			byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(engine.getBytes(StandardCharsets.UTF_8));
			return java.util.HexFormat.of().formatHex(hash, 0, 4);
		} catch (java.security.NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** The network document's ETag: {@code "<version>.<engine tag>"}; If-Match on an edit reads the version. */
	String networkTag(long version) {
		return networkTag(version, engineTag);
	}

	/**
	 * {@code "<version>.<engine tag>"}: the one ETag form for the network, sent by reads and by edits alike,
	 * so a client can echo any of them as If-Match (#1466 follow-up).
	 */
	static String networkTag(long version, String engineTag) {
		return "\"" + version + "." + engineTag + "\"";
	}

	@PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Create an empty network", description = "Starts a new, empty network and returns it.")
	@ApiResponse(responseCode = "201", description = "Created; Location is the network's URL. It has an ownerToken "
			+ "unless the network belongs to the signed-in caller, who needs none")
	@ApiResponse(responseCode = "401", description = "With sign-in on, creating a network needs an account (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> create(@RequestBody(required = false) CreateNetworkRequest request,
			HttpServletRequest http, HttpServletResponse response) {
		if (request != null && request.from() != null) {
			return copy(request, http, response);
		}
		String name = request == null || request.name() == null ? DEFAULT_NAME : request.name();
		String client = clientOf(http);
		Ownership ownership = call(() -> authorizer.ownershipFor(maker(http, response)));
		String author = author(http);
		String id = call(() -> networks.create(client, ownership));
		run(id, null, "new_network", new JSONObject().put("name", name), author);
		String token = ownership.needsToken() ? call(() -> networks.issueOwnerToken(id)) : null;
		return created(http, id, run(id, null, "describe_network", new JSONObject(), null).withOwnerToken(token));
	}

	/**
	 * Copies a gallery model (#1339): {@code {"from": "asia@1"}}. 201 with the new network, or 200 with the caller's
	 * untouched copy of the same version, unless {@code "reuse": false}. The name is the model's.
	 */
	private ResponseEntity<NetworkView> copy(CreateNetworkRequest request, HttpServletRequest http,
			HttpServletResponse response) {
		if (gallery == null) {
			throw ApiException.of(NetworkService.NOT_ALLOWED, "this server has no gallery", "Import the model's file instead.");
		}
		GalleryModel model = gallery.find(request.from()).orElseThrow(() -> ApiException.of(ActionException.INVALID_ARGUMENTS,
				"no gallery model " + request.from(), "Name a version that exists, such as asia@1."));
		if (request.name() != null) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "a copy takes the model's name",
					"Leave name out, and rename the copy afterwards.");
		}
		// a repeated request that makes nothing still takes the owner's lock: it counts as a read
		ActionsController.checkRead(reads, networks, http);
		Ownership ownership = call(() -> authorizer.ownershipFor(maker(http, response)));
		String author = author(http);
		String client = clientOf(http);
		NetworkService.Copied copied = call(() -> networks.copy(author, model.file(), model.content(), gallery.asCopied(model),
				client, ownership, request.reuse() == null || request.reuse()));
		String id = copied.result().networkId();
		if (!copied.made()) {
			NetworkView view = run(id, null, "describe_network", new JSONObject(), null).withFrom(model.ref());
			return ResponseEntity.ok().location(location(http, id)).body(view);
		}
		NetworkView view = view(id, copied.result()).withFrom(model.ref());
		String token = ownership.needsToken() ? call(() -> networks.issueOwnerToken(id)) : null;
		return created(http, id, view.withOwnerToken(token));
	}

	@PostMapping(path = "/import", consumes = MediaType.MULTIPART_FORM_DATA_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Import a network from a file",
			description = "Reads a .net (Hugin), .net.gz (Hugin, gzipped), .dne (Netica) or .xml (XMLBIF) file into a new network and returns it, with any "
					+ "warnings from reading the file under data.warnings.")
	@ApiResponse(responseCode = "201", description = "Imported; Location is the network's URL")
	@ApiResponse(responseCode = "401", description = "With sign-in on, importing a network needs an account (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "200", description = "Not returned since #1879: an import always makes a network of its own (201). Kept in the document so a v1 client built on it stays valid")
	@ApiResponse(responseCode = "413", description = "The file or the network is too large",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> importNetwork(
			@Parameter(description = "A .net, .net.gz, .dne or .xml file") @RequestPart("file") MultipartFile file,
			@Parameter(description = "Set by the start page for one of its examples, e.g. asia (#1260): marks the new "
					+ "network as that example's copy. It is always a new network of its own (#1879)")
			@RequestPart(name = "example", required = false) String example,
			HttpServletRequest http, HttpServletResponse response) throws IOException {
		Ownership ownership = call(() -> authorizer.ownershipFor(maker(http, response)));
		String author = author(http);
		String fileName = file.getOriginalFilename();
		if (fileName == null || fileName.isBlank()) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "the file has no name",
					"Send a file named *.net or *.xml.");
		}
		byte[] content = file.getBytes();
		String client = clientOf(http);
		OpResult result = await(call(() -> networks.importNetwork(author, fileName, content, client, example, ownership)));
		NetworkView view = view(result.networkId(), result);
		String token = result.isAccepted() && ownership.needsToken() ? call(() -> networks.issueOwnerToken(result.networkId())) : null;
		return created(http, result.networkId(), view.withOwnerToken(token));
	}

	/** The client a request comes from, for the creation rate limit (#1263). */
	private String clientOf(HttpServletRequest http) {
		return networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For"));
	}

	/**
	 * Who makes a network with this request. In the editor a visitor becomes a guest with their first one (#1348); the
	 * public API has no guests (login ADR §4).
	 */
	private Caller maker(HttpServletRequest http, HttpServletResponse response) {
		return isV1(http) ? caller(http) : guests.orNewGuest(caller(http), http, response);
	}

	/** Whether the caller used the public API's path and not the editor's. */
	private static boolean isV1(HttpServletRequest http) {
		// the routed path, as the v1 switch reads it, so the two never disagree on a spelling (#1463)
		String path = http == null ? "" : ApiV1.routedPath(http);
		return path.equals(V1) || path.startsWith(V1 + "/");
	}

	private static Caller caller(HttpServletRequest http) {
		return Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
	}

	/** Who this request's edits are logged as. */
	private String author(HttpServletRequest http) {
		return authorizer.author(caller(http), AUTHOR);
	}

	/** Refuses a caller who may not do this with the network (#1349). */
	private void require(HttpServletRequest http, String id, Need need) {
		call(() -> {
			authorizer.require(caller(http), id, need, http.getHeader(OWNER_TOKEN));
			return null;
		});
	}

	/** Refuses a caller who may not read this version of the network (#3885); null for the current one. */
	private void requireVersion(HttpServletRequest http, String id, Long version) {
		call(() -> {
			authorizer.requireVersion(caller(http), id, version, http.getHeader(OWNER_TOKEN));
			return null;
		});
	}

	/** The most networks one list returns. */
	static final int LIST_LIMIT = 200;

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List networks",
			description = "The networks on this server, the most recently changed first: id, name, version (how many "
					+ "edits), when each was created and last changed. With sign-in on, the signed-in caller's own networks, "
					+ "and those of others they joined, which have the caller's role there and the owner's name; without sign-in, what "
					+ "unbbayes.web.list-networks says.")
	@ApiResponse(responseCode = "200", description = "The networks")
	public ResponseEntity<List<NetworkService.Listed>> list(
			@Parameter(description = "At most this many (1 to 200)") @RequestParam(defaultValue = "50") int limit,
			@Parameter(description = "Only the caller's own (mine), or only those they joined (shared); both when omitted. Says "
					+ "nothing without sign-in", schema = @Schema(allowableValues = { MINE, SHARED }))
			@RequestParam(required = false) String scope,
			@Parameter(description = "Whether the caller's own networks that were deleted and can still be restored are listed "
					+ "too, after the others, the last deleted first, and at most limit of them. They have deletedAt and "
					+ "restorableUntil. Says nothing without sign-in")
			@RequestParam(defaultValue = "false") boolean deleted,
			HttpServletRequest http) {
		if (scope != null && !scope.equals(MINE) && !scope.equals(SHARED)) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "scope must be mine or shared", "Leave it out for both.");
		}
		if (limit < 1 || limit > LIST_LIMIT) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "limit must be between 1 and " + LIST_LIMIT,
					"Send a smaller limit.");
		}
		if (!authorizer.enabled()) {
			return ResponseEntity.ok(networks.listLegacy(limit));
		}
		Caller caller = caller(http);
		// a guest sees their own in the editor (#1348); everyone else sees the gallery only, which has no models before
		// web-1.3.0 (#1882); never the server's networks, whatever unbbayes.web.list-networks says
		List<NetworkService.Listed> ret = new ArrayList<>(caller.kind() == Caller.Kind.USER
				? listOf(UUID.fromString(caller.principalId()), scope, limit)
				: caller.kind() == Caller.Kind.GUEST && !SHARED.equals(scope)
				? networks.listOwnedByGuest(caller.principalId(), limit)
				: List.of());
		if (deleted && !SHARED.equals(scope)) {
			ownerOf(caller).ifPresent(owner -> ret.addAll(networks.listDeleted(owner, limit)));
		}
		return ResponseEntity.ok().cacheControl(CacheControl.noCache().cachePrivate())
				.header("Vary", "Cookie", "Authorization").body(ret);
	}

	/**
	 * The owner of a network that was handed over to them has seen that it is theirs (#3825). Only the owner, in the browser.
	 */
	@Hidden
	@DeleteMapping("/{id}/given")
	ResponseEntity<Void> seen(@PathVariable String id, HttpServletRequest http) {
		Caller caller = caller(http);
		try {
			authorizer.requireSwitcher(caller, id, http.getHeader(OWNER_TOKEN));
		} catch (RuntimeException e) {
			throw translate(e);
		}
		if (given != null) {
			given.seen(id, UUID.fromString(caller.principalId()));
		}
		return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
	}

	/** Whose networks this caller's own are; empty for a caller who has none. */
	private static Optional<Ownership> ownerOf(Caller caller) {
		return switch (caller.kind()) {
			case USER -> Optional.of(Ownership.ofUser(UUID.fromString(caller.principalId())));
			case GUEST -> Optional.of(Ownership.ofGuest(caller.principalId()));
			default -> Optional.empty();
		};
	}

	/** An account's own networks, those it joined, or both, the most recently changed first. */
	private List<NetworkService.Listed> listOf(UUID user, String scope, int limit) {
		List<NetworkService.Listed> ret = new ArrayList<>(SHARED.equals(scope) ? List.of() : networks.listOwned(user, limit));
		if (!MINE.equals(scope) && members != null) {
			Map<String, Grant> grants = members.of(user);
			// one without a role was joined or left between the two questions
			networks.listJoined(user, limit).stream().filter(network -> grants.containsKey(network.id()))
					.forEach(network -> {
						Grant grant = grants.get(network.id());
						ret.add(NetworkService.joined(network, grant.role().wire(), grant.by().displayName(), grant.by().providers()));
					});
		}
		Set<String> marked = given == null || SHARED.equals(scope) ? Set.of() : given.of(user);
		ret.replaceAll(network -> marked.contains(network.id()) ? NetworkService.given(network) : network);
		ret.sort(Comparator.comparing(NetworkService.Listed::lastChange).reversed().thenComparing(NetworkService.Listed::id));
		return ret.subList(0, Math.min(limit, ret.size()));
	}

	@DeleteMapping(path = "/{id}")
	@Operation(summary = "Delete a network",
			description = "Deletes the network and closes the editors that have it open (WebSocket close code 4410). "
					+ "Only whoever made it may: send the ownerToken that creating or importing it returned, in "
					+ "X-Owner-Token. The delete can be undone with restore until the purge, unbbayes.web.delete.retention "
					+ "later (7 days by default) (#1261, #1283).")
	@ApiResponse(responseCode = "204", description = "Deleted")
	@ApiResponse(responseCode = "403", description = "No or wrong owner token (not_owner), an unedited example's copy "
			+ "(example_copy), or deleting is turned off on this server (deletes_disabled)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "410", description = "Deleted already (code deleted_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = "Too many deletes from this address (code rate_limited)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<Void> delete(@PathVariable String id, HttpServletRequest http) {
		String client = clientOf(http);
		String token = http.getHeader(OWNER_TOKEN);
		boolean deleted = call(() -> authorizer.requireManager(caller(http), id, token) == Authorizer.Proof.PRINCIPAL
				? networks.deleteAsOwner(id, client) : networks.delete(id, client, token));
		if (!deleted) {
			throw ApiException.of(ErrorCodes.UNKNOWN_NETWORK, "no network " + id, "Check the id.");
		}
		return ResponseEntity.noContent().build();
	}

	/** The header that carries a network's owner token (#1283). */
	static final String OWNER_TOKEN = "X-Owner-Token";

	@PostMapping(path = "/{id}/claim", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Claim a network for your account",
			description = "Makes a network from before accounts yours: afterwards only you can open it, its link stops working "
					+ "for everyone else, and its owner token is no longer needed or accepted. Send the ownerToken that "
					+ "creating or importing it returned, in X-Owner-Token. Claiming a network you own already does nothing "
					+ "(#1349).")
	@ApiResponse(responseCode = "200", description = "Yours; the network as it is now")
	@ApiResponse(responseCode = "400", description = "This server has no accounts (code not_allowed)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "No or wrong owner token (code not_owner)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "410", description = "The network was deleted (code deleted_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public NetworkView claim(@PathVariable String id, HttpServletRequest http) {
		call(() -> {
			// what the editor's guest made before signing in needs no token (#1348); the public API has no guests
			authorizer.claim(caller(http), id, http.getHeader(OWNER_TOKEN), isV1(http) ? null : guests.principal(http).orElse(null));
			return null;
		});
		return run(id, null, "describe_network", new JSONObject(), null);
	}

	@PostMapping(path = "/{id}/restore", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Restore a deleted network",
			description = "Brings back a network deleted less than unbbayes.web.delete.retention ago, as it was: same "
					+ "version, history and snapshots. Needs its owner token in X-Owner-Token, as delete does (#1283).")
	@ApiResponse(responseCode = "200", description = "Restored; the network as it is now")
	@ApiResponse(responseCode = "403", description = "No or wrong owner token (code not_owner)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No such network, or purged already (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "409", description = "The network is not deleted (code not_deleted)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public NetworkView restore(@PathVariable String id, HttpServletRequest http) {
		String token = http.getHeader(OWNER_TOKEN);
		boolean restored = call(() -> {
			Authorizer.Proof proof;
			try {
				proof = authorizer.requireManager(caller(http), id, token);
			} catch (LimitExceededException e) {
				if (ErrorCodes.UNKNOWN_NETWORK.equals(e.getCode())) {
					return false; // said below, in the same words whether it is hidden, purged or never was
				}
				throw e;
			}
			return proof == Authorizer.Proof.PRINCIPAL ? networks.restoreAsOwner(id) : networks.restore(id, token);
		});
		if (!restored) {
			throw ApiException.of(ErrorCodes.UNKNOWN_NETWORK, "no deleted network " + id,
					"It may have been purged: deleted networks are kept for a limited time.");
		}
		return run(id, null, "describe_network", new JSONObject(), null);
	}

	@GetMapping(path = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Read a network",
			description = "Describes the network (nodes, states, parents, evidence, default tables) as "
					+ "describe_network does, at the current version or at an earlier one.")
	@ApiResponse(responseCode = "200", description = "The network at the version in the answer")
	@ApiResponse(responseCode = "404", description = "No network with this id (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "304", description = "Not modified: If-None-Match named the current version's ETag")
	@ApiResponse(responseCode = "429", description = TOO_MANY_READS,
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> read(@PathVariable String id,
			@Parameter(description = "An earlier version to read, for people who may edit the network; the current one when omitted")
			@RequestParam(required = false) Long version,
			@RequestHeader(name = "If-None-Match", required = false) String ifNoneMatch, HttpServletRequest http) {
		call(() -> {
			authorizer.requireLook(caller(http), id, version, http.getHeader(OWNER_TOKEN));
			return null;
		});
		CacheControl cache = CacheControl.noCache().cachePrivate();
		// ETag = the network's version (ADR #1315 section 5, #1466). A revalidation is answered from the op
		// log's head, without opening the network.
		if (version == null && ifNoneMatch != null && networks.exists(id) && !networks.isDeleted(id)) {
			String current = networkTag(networks.version(id));
			if (ActionsController.matches(ifNoneMatch, current)) {
				return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(current).cacheControl(cache).build();
			}
		}
		ActionsController.checkRead(reads, networks, http);
		NetworkView view = run(id, version, "describe_network", new JSONObject(), null);
		if (gallery != null) {
			// the credit stays with a copy (#1339): whoever may read it learns which model it came from
			view = view.withFrom(networks.fromGallery(id).orElse(null));
		}
		return ResponseEntity.ok().eTag(networkTag(view.version())).cacheControl(cache).body(view);
	}

	@PatchMapping(path = "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Rename a network",
			description = "Runs rename_network as an edit: it is logged and versioned, can be undone, and reaches the "
					+ "editors that have the network open. The name is trimmed and has 1 to 100 characters.")
	@ApiResponse(responseCode = "200", description = "The renamed network, as describe_network gives it")
	@ApiResponse(responseCode = "400", description = "The name is empty or too long (code invalid_arguments)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = TOO_FAST,
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public NetworkView rename(@PathVariable String id, @RequestBody(required = false) RenameRequest request,
			HttpServletRequest http) {
		require(http, id, Need.MANAGE);
		checkRate(rates, authorizer, networks, http);
		run(id, null, "rename_network", new JSONObject().put("name", request == null || request.name() == null ? "" : request.name()), author(http));
		return run(id, null, "describe_network", new JSONObject(), null);
	}

	@PostMapping(path = "/{id}/query", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Query posterior probabilities",
			description = "Exact inference (junction tree) given the network's evidence plus any evidence sent "
					+ "here for this query only, at the current version or at an earlier one. Nothing is kept.")
	@ApiResponse(responseCode = "200", description = "The posteriors under data.posteriors")
	@ApiResponse(responseCode = "404", description = "No network with this id (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "422", description = "The evidence is impossible, or the network does not compile",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = TOO_FAST,
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public NetworkView query(@PathVariable String id,
			@Parameter(description = "An earlier version to query, for people who may edit the network; the current one when omitted")
			@RequestParam(required = false) Long version,
			@RequestBody(required = false) QueryRequest request, HttpServletRequest http) {
		requireVersion(http, id, version);
		checkRate(rates, authorizer, networks, http);
		JSONObject args = new JSONObject();
		if (request != null && request.targets() != null) {
			args.put("targets", request.targets());
		}
		if (request != null && request.evidence() != null) {
			args.put("evidence", new JSONObject(request.evidence()));
		}
		return run(id, version, "query", args, null);
	}

	@GetMapping(path = "/{id}/export", produces = { MediaType.TEXT_PLAIN_VALUE, MediaType.APPLICATION_XML_VALUE,
			"application/gzip", MediaType.APPLICATION_JSON_VALUE })
	@Operation(summary = "Export a network as a file",
			description = "The current version as .net (Hugin, the UnBBayes default), .net.gz (Hugin, gzipped), "
					+ ".xml (XMLBIF) or .dne (Netica). Evidence is not exported. The X-Network-Version header tells "
					+ "which version the file is.")
	@ApiResponse(responseCode = "200", description = "The file, as an attachment")
	@ApiResponse(responseCode = "404", description = "No network with this id (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = TOO_MANY_READS,
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<byte[]> export(@PathVariable String id,
			@Parameter(description = "net, net.gz, xml or dne",
					schema = @Schema(allowableValues = { "net", "net.gz", "xml", "dne" }))
			@RequestParam(defaultValue = "net") String format, HttpServletRequest http) {
		require(http, id, Need.READ);
		String lower = format.toLowerCase(Locale.ROOT);
		if (!NetworkFiles.EXPORT_FORMATS.contains(lower)) {
			throw ApiException.of(ActionException.UNSUPPORTED_FORMAT, "cannot export as " + format,
					"Use format=" + String.join(", ", NetworkFiles.EXPORT_FORMATS) + ".");
		}
		ActionsController.checkRead(reads, networks, http);
		NetworkView export = view(id, await(call(() -> networks.exportNetwork(id, lower))));
		String fileName = (String) export.data().get("fileName");
		byte[] content = Base64.getDecoder().decode((String) export.data().get("content"));
		MediaType type = switch (lower) {
		case "xml" -> XML;
		case "net.gz" -> GZIP;
		default -> NET;
		};
		return ResponseEntity.ok().contentType(type)
				.header("Content-Disposition",
						ContentDisposition.attachment().filename(fileName, StandardCharsets.UTF_8).build().toString())
				.header("X-Network-Version", Long.toString(export.version())).body(content);
	}

	/**
	 * Runs one action on a network at the current version (version null) or replays to an earlier one.
	 *
	 * @param author who an edit is logged as; null for a read, which is not logged
	 */
	private NetworkView run(String id, Long version, String action, JSONObject args, String author) {
		boolean readOnly = author == null;
		OpResult result;
		if (version == null) {
			result = await(call(() -> networks.submit(id, new Op(readOnly ? AUTHOR : author, readOnly ? null : UUID.randomUUID()
					.toString(), readOnly ? 0 : networks.version(id), action, args))));
		} else {
			if (version < 0) {
				throw ApiException.of(ActionException.INVALID_ARGUMENTS, "version must be 0 or more", null);
			}
			result = await(call(() -> networks.readAt(id, version, action, args)));
		}
		try {
			return view(id, result);
		} catch (ApiException e) {
			// the action ran and failed: name it in the error (#1464); a busy queue or an unknown network is
			// not the action's failure
			throw ErrorCodes.isAboutTheNetwork(e.getError().code()) ? e : e.action(action);
		}
	}

	/** The answer for an op result, or the error it carries. */
	static NetworkView view(String id, OpResult result) {
		if (result.status() == OpResult.Status.BUSY) {
			throw ApiException.of(ErrorCodes.BUSY, "network " + id + " is busy", "Try again in a moment.");
		}
		if (result.status() == OpResult.Status.REJECTED) {
			throw withGuestLimit(ApiException.of(result.code(), result.message(), result.hint()), result.guestLimit());
		}
		JSONObject json = result.result() == null ? new JSONObject() : result.result();
		if (!json.optBoolean("ok", true)) {
			JSONObject error = json.optJSONObject("error");
			throw error == null ? ApiException.of(ActionException.INTERNAL, "the action failed", null)
					: ApiException.of(error.optString("code", null), error.optString("message", null),
							error.optString("hint", null));
		}
		JSONObject data = json.optJSONObject("data");
		Map<String, Object> map = data == null ? Map.of() : data.toMap();
		return new NetworkView(id, result.version(), json.optString("summary", null), map);
	}

	private static ResponseEntity<NetworkView> created(HttpServletRequest http, String id, NetworkView view) {
		return ResponseEntity.status(HttpStatus.CREATED).location(location(http, id)).body(view);
	}

	/**
	 * A network's URL under the path the caller used: a v1 call gets a v1 Location, so a client never
	 * crosses from the contract to the unversioned API (#1463).
	 */
	static URI location(HttpServletRequest http, String id) {
		return URI.create((isV1(http) ? V1 : UNVERSIONED) + "/" + id);
	}

	/** Calls the network service, mapping what it throws. */
	private static <T> T call(Supplier<T> call) {
		try {
			return call.get();
		} catch (RuntimeException e) {
			throw translate(e);
		}
	}

	private <T> T await(CompletableFuture<T> future) {
		return await(future, timeoutSeconds);
	}

	/** What the future gives; its failure, and more than these seconds without an answer, become the API's errors. */
	static <T> T await(CompletableFuture<T> future, long timeoutSeconds) {
		try {
			return future.get(timeoutSeconds, TimeUnit.SECONDS);
		} catch (ExecutionException e) {
			throw translate(e.getCause());
		} catch (TimeoutException e) {
			throw ApiException.of(ErrorCodes.TIMEOUT, "the network took more than " + timeoutSeconds
					+ " s to answer", "Try a smaller query, or try again later.");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw ApiException.of(ErrorCodes.BUSY, "interrupted", "Try again in a moment.");
		}
	}

	/** Says which of a guest's limits was met, in the answer's details (#1348), if one was. */
	private static ApiException withGuestLimit(ApiException error, GuestLimit limit) {
		return limit == null ? error : error.detail("guestLimit", limit.wire());
	}

	/** An error of the network service as an API error. */
	static RuntimeException translate(Throwable e) {
		if (e instanceof CompletionException && e.getCause() != null) {
			return translate(e.getCause());
		}
		if (e instanceof ApiException api) {
			return api;
		}
		if (e instanceof ActionException action) {
			return ApiException.of(action.getCode(), action.getMessage(), action.getHint());
		}
		if (e instanceof LimitExceededException limit) {
			return withGuestLimit(ApiException.of(limit.getCode(), limit.getMessage(), limit.getHint())
					.retryAfter((limit.getRetryAfterMs() + 999) / 1000), limit.getGuestLimit());
		}
		if (e instanceof RejectedExecutionException) {
			return ApiException.of(ErrorCodes.BUSY, "the network is busy", "Try again in a moment.");
		}
		if (e instanceof RuntimeException runtime) {
			return runtime;
		}
		return new IllegalStateException(e);
	}
}
