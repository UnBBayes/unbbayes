package unbbayes.web.rest;

import java.util.ArrayList;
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
import org.springframework.beans.factory.annotation.Value;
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

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import unbbayes.actions.Action;
import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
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
	static final java.util.Set<String> NOT_ON_A_NETWORK = java.util.Set.of("new_network", "create_network");

	/** The most calls one batch runs (ADR #1315 section 2). */
	static final int BATCH_LIMIT = 200;

	/** A UUID in its canonical 36-character form. */
	private static final Pattern UUID_FORM = Pattern
			.compile("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$");

	/** {@code If-Match: "N"}, optionally weak. */
	private static final Pattern VERSION_TAG = Pattern.compile("^(?:W/)?\"(\\d{1,18})\"$");

	/** The actions this server runs: the same filtered registry as the network service and /api/info. */
	private final ActionRegistry actions = ActionRegistry.standardWithout(NetworkService.REFUSED);

	private final NetworkService networks;
	private final long timeoutSeconds;

	public ActionsController(NetworkService networks,
			@Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds) {
		this.networks = networks;
		this.timeoutSeconds = timeoutSeconds;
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
	@ApiResponse(responseCode = "200", description = "The action's result; ETag is the network's version after it")
	@ApiResponse(responseCode = "404", description = "No such network (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "412", description = "If-Match names a version the network has moved past (code stale_version)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<NetworkView> run(@PathVariable String id, @PathVariable String action,
			@Parameter(description = "Run a read-only action on this earlier version") @RequestParam(required = false) Long version,
			@Parameter(description = "A UUID: a retry with the same key returns the first result instead of applying the edit twice")
			@RequestHeader(name = "Idempotency-Key", required = false) String idempotencyKey,
			@Parameter(description = "\"N\": refuse the edit unless the network is at version N; *: it only has to exist")
			@RequestHeader(name = "If-Match", required = false) String ifMatch,
			@RequestBody(required = false) String body) {
		JSONObject args = arguments(body);
		Action found = NOT_ON_A_NETWORK.contains(action) ? null : actions.get(action);
		if (found == null) {
			throw refusedOrUnknown(action);
		}
		if ("batch".equals(action)) {
			checkBatch(args);
		}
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
			result = await(networks.submitIfVersion(id, new Op(AUTHOR, clientOpId, base, action, args), expected));
		}
		NetworkView view;
		try {
			view = NetworkController.view(id, result);
		} catch (ApiException e) {
			throw ErrorCodes.isAboutTheNetwork(e.getError().code()) ? e : e.action(action);
		}
		return ResponseEntity.ok().eTag("\"" + view.version() + "\"").body(view);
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
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "If-Match must be \"<version>\" or *",
					"Send the ETag a read or an edit answered, e.g. If-Match: \"12\".");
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
