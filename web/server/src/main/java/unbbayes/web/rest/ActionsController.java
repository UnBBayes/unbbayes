package unbbayes.web.rest;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriUtils;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import unbbayes.actions.Action;
import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.web.WebActions;
import unbbayes.web.access.Authorizer;
import unbbayes.web.access.Authorizer.Need;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.editing.EditRates;
import unbbayes.web.limits.ReadRates;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;

/**
 * REST v1's action endpoints (ADR #1315 section 2, rollout item 3, #1465): run any action of the
 * action layer on a network, the same names and JSON arguments MCP publishes, and list them.
 * <ul>
 * <li>Read-only actions run on the current version, or on an earlier one with {@code ?version=N}.</li>
 * <li>Edits are logged as author {@value #AUTHOR} with the {@code Idempotency-Key} header (a UUID) as their
 * clientOpId, so a retry with the same key returns the first result instead of applying twice; without
 * the header the server mints one.</li>
 * <li>{@code If-Match: "N"} refuses an edit with 412 {@code stale_version} when the network has moved past
 * version N; {@code If-Match: *} only needs the network to exist.</li>
 * <li>{@code batch} runs at most {@value #BATCH_LIMIT} calls (400 {@code batch_too_long}).</li>
 * </ul>
 * Only under /api/v1: the editor's unversioned API keeps editing over the WebSocket.
 */
@RestController
@RequestMapping(ApiV1.PREFIX)
@Tag(name = "Actions", description = "Run the action layer's actions on a network (the MCP tools, over HTTP)")
@ApiResponse(responseCode = "400", description = "Bad arguments, an unknown or refused action, a bad Idempotency-Key",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
@ApiResponse(responseCode = "503", description = "The network's queue is full (code busy); see Retry-After",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
public class ActionsController {

	/**
	 * The author of every REST edit while there is no login (ADR #1315 section 2): never derived from the
	 * caller's address, which the WebSocket broadcast would show to every editor.
	 */
	static final String AUTHOR = "rest";

	/** Actions that make a network rather than act on one: POST /api/v1/networks does that (ADR #1315 section 2). */
	static final java.util.Set<String> NOT_ON_A_NETWORK = NetworkService.NOT_ON_A_NETWORK;

	/** The most calls one batch runs (ADR #1315 section 2). */
	static final int BATCH_LIMIT = 200;

	/** A UUID in its canonical 36-character form. */
	private static final Pattern UUID_FORM = Pattern
			.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

	/**
	 * {@code If-Match: "N"}, or the network document's {@code "N.<engine tag>"} (#1466), optionally weak:
	 * only the version counts.
	 */
	private static final Pattern VERSION_TAG = Pattern.compile("^(?:W/)?\"(\\d{1,18})(?:\\.[0-9a-f]{1,64})?\"$");

	/** The actions this server runs: the same filtered registry as the network service and /api/info. */
	private final ActionRegistry actions = WebActions.registry();

	private final NetworkService networks;
	private final Authorizer authorizer;
	private final long timeoutSeconds;

	/** The longest URL a GET read accepts (ADR #1315 section 5); longer is 414 and the client uses POST. */
	static final int MAX_URL = 8 * 1024;

	/** The engine version in every result's ETag, so an engine fix invalidates every cached result. */
	private final String engine;
	/** The short engine tag in the network's ETag, the same one GET /networks/{id} sends. */
	private final String engineTag;
	/** Results already computed (#1466). */
	private final ResultMemo memo;
	/** Reads that reach a network's executor, per client (#1466); shared with {@link NetworkController}. */
	private final ReadRates reads;
	/** Everything sent with POST, on a server with sign-in (#3696). */
	private final EditRates rates;

	public ActionsController(NetworkService networks, Authorizer authorizer,
			@Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds,
			ObjectProvider<BuildProperties> build,
			ReadRates reads,
			@Value("${unbbayes.web.rest.memo-entries:1000}") int memoEntries,
			@Value("${unbbayes.web.rest.memo-bytes:16777216}") long memoBytes, EditRates rates) {
		this.rates = rates;
		this.networks = networks;
		this.authorizer = authorizer;
		this.timeoutSeconds = timeoutSeconds;
		this.engine = engineVersion(build.getIfAvailable());
		this.engineTag = NetworkController.engineTag(engine);
		this.memo = new ResultMemo(memoEntries, memoBytes);
		this.reads = reads;
	}

	/**
	 * Takes one read from the caller's {@link ReadRates}: an account's own, or else the address's.
	 *
	 * @throws ApiException rate_limited, with Retry-After, when there is none left
	 */
	static void checkRead(ReadRates reads, NetworkService networks, HttpServletRequest http) {
		Caller caller = caller(http);
		boolean user = caller.kind() == Caller.Kind.USER;
		long wait = reads.tryAcquire(user ? "user:" + caller.principalId()
				: networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For")));
		if (wait > 0) {
			long seconds = (wait + 999) / 1000;
			throw ApiException.of(NetworkService.RATE_LIMITED, "too many reads from " + (user ? "this account" : "this address"),
					"Try again in " + seconds + " s.").retryAfter(seconds);
		}
	}

	/**
	 * The engine version results depend on: the core's version, as /api/info shows it, with this server's
	 * own version, since the action layer that runs the engine ships in both. "dev" when run without a
	 * Maven build (#1466).
	 */
	static String engineVersion(BuildProperties build) {
		if (build == null) {
			return "dev";
		}
		return "core " + build.get("core.version") + "; web " + build.getVersion();
	}

	@GetMapping(path = "/networks/{id}/actions/{action}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Run a read-only action (cacheable)", description = "The GET form of a read-only action: "
			+ "?args is its arguments as JSON. Arguments not in RFC 8785 canonical form answer 308 to the canonical URL, "
			+ "so each query has one URL. The answer's ETag covers the network's version, the engine's version and "
			+ "the arguments; If-None-Match answers 304. URLs over 8 KiB answer 414: use POST. Arguments end up in "
			+ "access logs, so send private evidence with POST.")
	@ApiResponse(responseCode = "200", description = "The result; ETag identifies it, Cache-Control is private, no-cache")
	@ApiResponse(responseCode = "304", description = "Not modified: If-None-Match named this result's ETag")
	@ApiResponse(responseCode = "308", description = "Redirect to the same query with canonical arguments")
	@ApiResponse(responseCode = "414", description = "The URL is over 8 KiB (code uri_too_long)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = "Too many reads from this account or address (code rate_limited); see Retry-After",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> read(@PathVariable String id, @PathVariable String action,
			@Parameter(description = "The arguments as JSON, e.g. {\"targets\":[\"Cancer\"]}") @RequestParam(required = false) String args,
			@Parameter(description = "Run on this earlier version; for people who may edit the network") @RequestParam(required = false) Long version,
			@RequestHeader(name = "If-None-Match", required = false) String ifNoneMatch, HttpServletRequest http) {
		String query = http.getQueryString();
		if (http.getRequestURI().length() + (query == null ? 0 : 1 + query.length()) > MAX_URL) {
			throw ApiException.of(ErrorCodes.URI_TOO_LONG, "the URL is longer than " + MAX_URL + " bytes",
					"Send the same call with POST and the arguments in the body.").action(action);
		}
		Action found = NOT_ON_A_NETWORK.contains(action) ? null : actions.get(action);
		if (found == null) {
			throw refusedOrUnknown(action);
		}
		if (!found.isReadOnly()) {
			throw ApiException.of(NetworkService.NOT_ALLOWED, action + " edits the network, so it has no GET form",
					"Send it with POST.").action(action);
		}
		String text = args == null ? "{}" : args;
		String canonical;
		try {
			canonical = CanonicalJson.canonical(text);
		} catch (CanonicalJson.NonCanonicalException e) {
			throw ApiException.of(ErrorCodes.NON_CANONICAL_ARGS, e.getMessage(),
					"Send numbers within ±2^53 and well-formed strings, or use POST.").action(action);
		} catch (IllegalArgumentException e) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "args is " + e.getMessage(),
					"Send ?args= with a JSON object, URL-encoded.").action(action);
		}
		if (!canonical.startsWith("{")) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "args must be a JSON object", null).action(action);
		}
		if (!canonical.equals(args)) {
			// one URL per query: a CDN, the memo and the ETag all see the canonical text
			// built from the matched path variables, each encoded as one segment, never from the request's own
			// text: the Location always starts with exactly one "/" and stays on this origin (review of #1644)
			String location = ApiV1.PREFIX + "/networks/" + UriUtils.encodePathSegment(id, StandardCharsets.UTF_8)
					+ "/actions/" + UriUtils.encodePathSegment(action, StandardCharsets.UTF_8) + "?args="
					+ URLEncoder.encode(canonical, StandardCharsets.UTF_8).replace("+", "%20")
					+ (version == null ? "" : "&version=" + version);
			if (location.length() > MAX_URL) {
				throw ApiException.of(ErrorCodes.URI_TOO_LONG, "the canonical URL would be longer than " + MAX_URL + " bytes",
						"Send the same call with POST and the arguments in the body.").action(action);
			}
			return ResponseEntity.status(HttpStatus.PERMANENT_REDIRECT).location(URI.create(location)).build();
		}
		if (version != null && version < 0) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "version must be 0 or more", null).action(action);
		}
		requireLook(http, id, version); // before the ETag and the memo, which would tell what is not for this caller
		if (networks.isDeleted(id)) {
			throw ApiException.of(NetworkService.DELETED_NETWORK, "network " + id + " was deleted",
					"Restore it with POST /api/v1/networks/" + id + "/restore.");
		}
		if (!networks.exists(id)) {
			throw ApiException.of(ErrorCodes.UNKNOWN_NETWORK, "no network " + id, "Check the id.");
		}
		long at = version != null ? version : networks.version(id);
		String etag = resultTag(id, at, action, canonical);
		CacheControl cache = CacheControl.noCache().cachePrivate();
		if (matches(ifNoneMatch, etag)) {
			return ResponseEntity.status(HttpStatus.NOT_MODIFIED).eTag(etag).cacheControl(cache).build();
		}
		NetworkView remembered = memo.get(etag);
		if (remembered == null) {
			checkRead(reads, networks, http);
			JSONObject parsed = new JSONObject(canonical);
			OpResult result = version != null ? await(networks.readAt(id, version, action, parsed))
					: await(networks.submit(id, new Op(AUTHOR, null, 0, action, parsed)));
			try {
				remembered = NetworkController.view(id, result);
			} catch (ApiException e) {
				throw ErrorCodes.isAboutTheNetwork(e.getError().code()) ? e : e.action(action);
			}
			// the version the result was computed at, which an edit may have moved since the check above
			etag = resultTag(id, remembered.version(), action, canonical);
			memo.put(etag, remembered);
		}
		return ResponseEntity.ok().eTag(etag).cacheControl(cache).body(remembered);
	}

	/** A result's ETag: a hash of what the result depends on (ADR #1315 section 5). */
	String resultTag(String id, long version, String action, String canonicalArgs) {
		try {
			MessageDigest sha = MessageDigest.getInstance("SHA-256");
			for (String part : new String[] { id, Long.toString(version), engine, action, canonicalArgs }) {
				sha.update(part.getBytes(StandardCharsets.UTF_8));
				sha.update((byte) 0);
			}
			return "\"r" + version + "-" + HexFormat.of().formatHex(sha.digest(), 0, 16) + "\"";
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}

	/** Whether If-None-Match names this ETag (or is *). */
	static boolean matches(String ifNoneMatch, String etag) {
		if (ifNoneMatch == null) {
			return false;
		}
		for (String tag : ifNoneMatch.split(",")) {
			String t = tag.trim();
			if (t.equals("*") || t.equals(etag) || t.equals("W/" + etag)) {
				return true;
			}
		}
		return false;
	}

	@GetMapping(path = "/actions", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List the actions", description = "Every action this server runs, sorted by name: whether it "
			+ "only reads, what it does, and the JSON Schema of its arguments (the same as the MCP tools').")
	public List<Map<String, Object>> catalogue() {
		List<Action> sorted = new ArrayList<>(actions.getActions());
		sorted.sort((a, b) -> a.getName().compareTo(b.getName()));
		List<Map<String, Object>> list = new ArrayList<>();
		for (Action action : sorted) {
			if (NOT_ON_A_NETWORK.contains(action.getName())) {
				continue;
			}
			Map<String, Object> entry = new LinkedHashMap<>();
			entry.put("name", action.getName());
			entry.put("readOnly", action.isReadOnly());
			entry.put("description", action.getDescription());
			JSONObject schema = action.getInputSchema();
			entry.put("argumentsSchema", schema == null ? Map.of() : schema.toMap());
			list.add(entry);
		}
		return list;
	}

	@PostMapping(path = "/networks/{id}/actions/{action}", produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Run an action", description = "Runs one action of the action layer on the network; the body "
			+ "is its arguments (GET /api/v1/actions lists them). Read-only actions may run on an earlier version "
			+ "with ?version=N; edits apply to the current version and answer its new version in ETag.")
	@ApiResponse(responseCode = "200", description = "The action's result; ETag is the network's version after it, as \"<version>.<engine tag>\"")
	@ApiResponse(responseCode = "404", description = "No such network (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "412", description = "If-Match names a version the network has moved past (code stale_version)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "429", description = NetworkController.TOO_FAST,
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> run(@PathVariable String id, @PathVariable String action,
			@Parameter(description = "Run a read-only action on this earlier version; for people who may edit the network") @RequestParam(required = false) Long version,
			@Parameter(description = "A UUID: a retry with the same key returns the first result instead of applying the edit twice")
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Parameter(description = "\"N\": refuse the edit unless the network is at version N; *: it only has to exist")
			@RequestHeader(name = "If-Match", required = false) String ifMatch,
			@RequestBody(required = false) String body, HttpServletRequest http) {
		JSONObject args = arguments(body);
		Action found = NOT_ON_A_NETWORK.contains(action) ? null : actions.get(action);
		if (found == null) {
			throw refusedOrUnknown(action);
		}
		if ("batch".equals(action)) {
			checkBatch(args);
		}
		if (found.isReadOnly()) {
			requireLook(http, id, version);
		} else {
			require(http, id, Authorizer.needOf(action, args));
		}
		NetworkController.checkRate(rates, authorizer, networks, http);
		OpResult result;
		if (found.isReadOnly()) {
			if (version != null) {
				if (version < 0) {
					throw ApiException.of(ActionException.INVALID_ARGUMENTS, "version must be 0 or more", null).action(action);
				}
				result = await(networks.readAt(id, version, action, args));
			} else {
				result = await(networks.submit(id, new Op(AUTHOR, null, 0, action, args)));
			}
		} else {
			if (version != null) {
				throw ApiException.of(ActionException.INVALID_ARGUMENTS, action + " edits the network, so it cannot "
						+ "run on an earlier version", "Leave out ?version; edits apply to the current version.").action(action);
			}
			String clientOpId = clientOpId(idempotencyKey);
			long expected = expectedVersion(ifMatch);
			long base = networkVersion(id);
			result = await(networks.submitIfVersion(id, new Op(authorizer.author(authorizer.on(caller(http), id), AUTHOR), clientOpId, base, action, args), expected));
		}
		NetworkView view;
		try {
			view = NetworkController.view(id, result);
		} catch (ApiException e) {
			throw ErrorCodes.isAboutTheNetwork(e.getError().code()) ? e : e.action(action);
		}
		// the network's ETag form, as GET /networks/{id} sends it: echo it as If-Match on the next edit
		return ResponseEntity.ok().eTag(NetworkController.networkTag(view.version(), engineTag)).body(view);
	}

	private static Caller caller(HttpServletRequest http) {
		return Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
	}

	/** Refuses a caller who may not do this with the network (#1349). */
	private void require(HttpServletRequest http, String id, Need need) {
		try {
			authorizer.require(caller(http), id, need, http.getHeader(NetworkController.OWNER_TOKEN));
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}

	/**
	 * Refuses a caller who may not run an analysis, which changes nothing, on this version of the network (#3885); null
	 * for the current one, which a homework's teacher may analyse on a student's copy too (#3892).
	 */
	private void requireLook(HttpServletRequest http, String id, Long version) {
		try {
			authorizer.requireLook(caller(http), id, version, http.getHeader(NetworkController.OWNER_TOKEN));
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}

	/** The body as arguments: empty means none. */
	static JSONObject arguments(String body) {
		if (body == null || body.isBlank()) {
			return new JSONObject();
		}
		try {
			return new JSONObject(body);
		} catch (JSONException e) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "the body is not a JSON object: " + e.getMessage(),
					"Send the action's arguments as a JSON object, e.g. {\"targets\": [\"Cancer\"]}.");
		}
	}

	/** An action this server does not run: refused (not_allowed) or unknown (unknown_action). */
	private static ApiException refusedOrUnknown(String action) {
		if (NetworkService.REFUSED.contains(action)) {
			return ApiException.of(NetworkService.NOT_ALLOWED, action + " is not allowed here",
					action.endsWith("_network") ? "Import and export networks with /api/v1/networks." : "Undo is not available over REST.")
					.action(action);
		}
		if ("new_network".equals(action) || "create_network".equals(action)) {
			return ApiException.of(NetworkService.NOT_ALLOWED, action + " is not an action on a network",
					"Create a network with POST /api/v1/networks.").action(action);
		}
		return ApiException.of(ActionException.UNKNOWN_ACTION, "no action named " + action,
				"GET /api/v1/actions lists them.").action(action);
	}

	/**
	 * Refuses, before it reaches the network, a batch of more than {@value #BATCH_LIMIT} calls or one that
	 * holds a batch. The action layer refuses nesting too; refusing it here means 200 batches of 200 never
	 * take an executor slot (review of #1638).
	 */
	static void checkBatch(JSONObject args) {
		Object calls = args.opt("actions");
		if (calls instanceof JSONArray array) {
			for (int i = 0; i < array.length(); i++) {
				JSONObject call = array.optJSONObject(i);
				if (call != null && "batch".equals(call.optString("action", null))) {
					throw ApiException.of(ActionException.INVALID_ARGUMENTS, "a batch cannot run inside another batch "
							+ "(actions[" + i + "])", "Put the inner calls in the outer batch; at most " + BATCH_LIMIT
							+ " in all.").action("batch");
				}
			}
		}
		if (calls instanceof JSONArray array && array.length() > BATCH_LIMIT) {
			throw ApiException.of(ErrorCodes.BATCH_TOO_LONG, "the batch has " + array.length() + " calls; at most "
					+ BATCH_LIMIT + " run at once", "Split it into batches of " + BATCH_LIMIT + " or fewer.").action("batch")
					.detail("limit", BATCH_LIMIT);
		}
	}

	/** The Idempotency-Key, which must be a UUID; a fresh one when there is none. */
	static String clientOpId(String key) {
		if (key == null) {
			return UUID.randomUUID().toString();
		}
		String trimmed = key.trim();
		if (!UUID_FORM.matcher(trimmed).matches()) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "Idempotency-Key must be a UUID",
					"Send a random UUID such as " + UUID.randomUUID() + ", and the same one when you retry.");
		}
		return trimmed.toLowerCase();
	}

	/** The version If-Match expects; -1 for no check (no header, or *). */
	static long expectedVersion(String ifMatch) {
		if (ifMatch == null || ifMatch.trim().equals("*")) {
			return -1;
		}
		Matcher tag = VERSION_TAG.matcher(ifMatch.trim());
		if (!tag.matches()) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS,
					"If-Match must be \"<version>\", \"<version>.<engine tag>\" (optionally W/) or *",
					"Send the ETag a read or an edit answered, e.g. If-Match: \"12.3fa9c1d2\", or just the version, \"12\".");
		}
		return Long.parseLong(tag.group(1));
	}

	/** The network's current version, for the op's baseVersion (the service only range-checks it). */
	private long networkVersion(String id) {
		try {
			return networks.version(id);
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}

	private OpResult await(CompletableFuture<OpResult> future) {
		try {
			return future.get(timeoutSeconds, TimeUnit.SECONDS);
		} catch (ExecutionException e) {
			throw NetworkController.translate(e.getCause());
		} catch (TimeoutException e) {
			throw ApiException.of(ErrorCodes.TIMEOUT, "the network took more than " + timeoutSeconds + " s to answer",
					"Try a smaller call, or try again later.");
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw ApiException.of(ErrorCodes.BUSY, "interrupted", "Try again in a moment.");
		}
	}
}
