package unbbayes.web.mcp;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

import org.json.JSONArray;
import org.json.JSONObject;

import unbbayes.actions.Action;
import unbbayes.actions.ActionException;
import unbbayes.actions.ActionRegistry;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.Caller;
import unbbayes.web.WebActions;
import unbbayes.actions.ActionResult;
import unbbayes.mcp.McpHints;
import unbbayes.mcp.McpTools;
import unbbayes.mcp.ToolBackend;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Op;
import unbbayes.web.network.OpResult;

/**
 * The tools of the web server's MCP endpoint (#851): the action layer's tools, each run as an op
 * through {@link NetworkService}, so an agent edits and queries the same networks the editor shows.
 * Its edits go to the op log under the author {@link #AUTHOR} (design D9) and reach every
 * WebSocket client; reads run on the network's executor like any other op.
 * <p>
 * Differences from the stdio server's {@code McpTools}: there is no "current network" (HTTP calls
 * are independent, so every tool but the two that start a network takes a {@code network}
 * argument); {@code open_network}, {@code save_network}, {@code undo} and {@code redo} are not
 * offered (the service refuses them as ops: files on the server are not the agent's, and undo
 * belongs to each editing client); networks are imported and exported through the REST API.
 */
public class McpBackend implements ToolBackend {

	/** Who the op log names as the author of an agent's edits. */
	public static final String AUTHOR = "mcp-agent";

	/** The holder of the MCP token: the server's operator, not a user (login ADR §2). */
	private static final Caller OPERATOR = new Caller(Caller.Kind.ADMIN, "", "", "", Set.of());

	/** The argument that names the network a tool runs on. */
	public static final String NETWORK_ARG = "network";

	/** The resource URI of a network is this followed by its id. */
	public static final String RESOURCE_SCHEME = "network://";

	private static final String RESOURCE_MIME_TYPE = "application/json";

	/** Tools that start a network: they return its id instead of taking one. */
	private static final List<String> STARTERS = List.of("new_network", "create_network");

	/** How many networks resources/list shows, the most recently changed first. */
	private static final int LIST_LIMIT = 200;

	private final NetworkService networks;
	private final Authorizer authorizer;
	private final ActionRegistry registry = WebActions.registry();
	private final long timeoutSeconds;

	/** The result field with a new network's owner token, as REST's create returns it (#1283). */
	static final String OWNER_TOKEN = "ownerToken";

	/**
	 * Who the current request comes from ({@link NetworkService#clientOf}), for the per-client limits;
	 * null (no limit) outside {@link #asClient}. The protocol layer answers each request on the thread
	 * that received it, so a thread-local carries it from the controller to {@link #call}.
	 */
	private final ThreadLocal<String> client = new ThreadLocal<>();

	/**
	 * Handles one request on behalf of {@code clientAddress}: networks it creates count towards that
	 * client's creation rate.
	 */
	public <T> T asClient(String clientAddress, java.util.function.Supplier<T> request) {
		client.set(clientAddress);
		try {
			return request.get();
		} finally {
			client.remove();
		}
	}

	/**
	 * @param networks       the service every call goes through
	 * @param authorizer     says who the operator's networks belong to and what its edits are logged as; the
	 *                       token that opens this endpoint is the operator's, so nothing here is refused to it
	 * @param timeoutSeconds the longest a call waits for its network's executor
	 */
	public McpBackend(NetworkService networks, Authorizer authorizer, long timeoutSeconds) {
		this.networks = networks;
		this.authorizer = authorizer;
		this.timeoutSeconds = timeoutSeconds;
	}

	@Override
	public boolean has(String name) {
		return registry.get(name) != null;
	}

	/**
	 * The web server's own instructions (#1254, #1495): it has no files and no save; networks live on the server and
	 * every call names its network by id.
	 */
	static final String INSTRUCTIONS = "Use UnBBayes whenever a question needs a probability, and do not work it out"
			+ " yourself: base rates, a diagnostic or screening test, the risk from several factors, updating a belief"
			+ " when new evidence arrives, explaining away, or a decision under uncertainty. It builds and queries"
			+ " Bayesian networks with exact inference. The shortest path: create_network builds a whole network"
			+ " (variables, causes and probability tables) in one call and returns its id as 'network'; then query"
			+ " with the evidence, passing that id. There are no files here: networks live on this server and are"
			+ " imported and exported through the web editor. Every number you give a probability table comes from"
			+ " the user or a source you name: ask for the numbers you do not have, and never invent them. Say where"
			+ " each table's numbers come from with set_cpt's source (data, literature, llm, user), reference and"
			+ " range. Then run check_network and query. Every number in your answer comes from UnBBayes: quote the"
			+ " numbers the tools return and do not compute your own. " + McpTools.DATA_NOTICE;

	@Override
	public String instructions() {
		return INSTRUCTIONS;
	}

	/** The action layer's tools minus the refused ones, with a {@code network} argument where it applies. */
	@Override
	public JSONArray definitions() {
		JSONArray ret = new JSONArray();
		for (Action action : registry.getActions()) {
			JSONObject schema = new JSONObject(action.getInputSchema().toString());
			String description = McpHints.describe(action.getName(), action.getDescription());
			if (STARTERS.contains(action.getName())) {
				description += " Returns the new network's id as 'network'.";
			} else {
				schema.getJSONObject("properties").put(NETWORK_ARG, new JSONObject().put("type", "string")
						.put("description", "The network's id, from new_network, create_network, resources/list or the REST API (required)"));
				if (!schema.has("required")) {
					schema.put("required", new JSONArray());
				}
				schema.getJSONArray("required").put(NETWORK_ARG);
			}
			JSONObject annotations = new JSONObject().put("readOnlyHint", action.isReadOnly())
					.put("openWorldHint", false);
			ret.put(new JSONObject().put("name", action.getName()).put("title", title(action.getName()))
					.put("description", description).put("inputSchema", schema).put("annotations", annotations));
		}
		return ret;
	}

	private static String title(String name) {
		String spaced = name.replace('_', ' ');
		return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
	}

	/**
	 * Runs a tool as an op. Never throws: the result is the action's wire form ({@code ok},
	 * {@code summary}, {@code data} or {@code error}) plus {@code network} and the network's
	 * {@code version} after the call.
	 */
	@Override
	public JSONObject call(String name, JSONObject arguments) {
		JSONObject args = arguments == null ? new JSONObject() : new JSONObject(arguments.toString());
		Action action = registry.get(name);
		if (action == null) {
			return failure(name, null, new ActionException(ActionException.UNKNOWN_ACTION, "no tool named " + name));
		}
		try {
			if (STARTERS.contains(name)) {
				// a new network is an id on the service first, then the action as its first op. If the
				// action fails (bad arguments) the empty network stays, as with the REST API's create.
				// Like REST, creating counts towards the caller's creation rate (#1263), and the caller
				// gets the network's owner token, which REST's delete and restore ask for (#1283)
				String id = networks.create(client.get(), authorizer.ownershipFor(OPERATOR));
				String ownerToken = networks.issueOwnerToken(id);
				return run(id, name, args, false).put(OWNER_TOKEN, ownerToken);
			}
			Object id = args.remove(NETWORK_ARG);
			if (!(id instanceof String) || ((String) id).isEmpty()) {
				return failure(name, null, new ActionException(ActionException.NO_NETWORK,
						"the " + NETWORK_ARG + " argument is required",
						"Pass the id from new_network, create_network or resources/list."));
			}
			if (!networks.exists((String) id)) {
				return failure(name, (String) id, new ActionException(ActionException.NO_NETWORK,
						"no network with id " + id, "See resources/list for the networks on this server."));
			}
			return run((String) id, name, args, action.isReadOnly());
		} catch (LimitExceededException e) {
			// a safety limit (#1263): the caller sees its code and hint, as REST's 429 does
			return failure(name, null, new ActionException(e.getCode(), e.getMessage(), e.getHint()));
		} catch (RuntimeException e) {
			// the service is shutting down, or its queue refused the call
			return failure(name, null, new ActionException(ActionException.INTERNAL,
					e.getClass().getSimpleName() + ": " + e.getMessage()));
		}
	}

	/** Submits the action as an op on the network and waits for its result. */
	private JSONObject run(String id, String name, JSONObject args, boolean readOnly) {
		// an edit needs its own client op id and the version this agent can see; a read needs neither
		Op op = new Op(authorizer.author(OPERATOR, AUTHOR), readOnly ? null : UUID.randomUUID().toString(), readOnly ? 0 : networks.version(id),
				name, args);
		OpResult result;
		try {
			result = networks.submit(id, op).get(timeoutSeconds, TimeUnit.SECONDS);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			return failure(name, id, new ActionException(ActionException.INTERNAL, "interrupted"));
		} catch (ExecutionException e) {
			return failure(name, id, new ActionException(ActionException.INTERNAL, String.valueOf(e.getCause())));
		} catch (TimeoutException e) {
			return failure(name, id, new ActionException("timeout", name + " took longer than " + timeoutSeconds
					+ " s on network " + id, "Try again, with a smaller network or fewer targets."));
		}
		return wire(name, id, result);
	}

	/** The op's result in the action's wire form, plus the network id and version. */
	static JSONObject wire(String name, String id, OpResult result) {
		JSONObject json;
		switch (result.status()) {
		case BUSY:
			json = ActionResult.failed(name, new ActionException("busy", "network " + id + " is busy",
					"Try again in a moment.")).toJSON();
			break;
		case REJECTED:
			// the action layer's own failure keeps its wire form; the service's refusals get one
			json = result.result() != null ? new JSONObject(result.result().toString())
					: ActionResult.failed(name, new ActionException(result.code(), result.message(), result.hint()))
							.toJSON();
			break;
		default:
			json = result.result() == null ? new JSONObject().put("ok", true) : new JSONObject(result.result().toString());
		}
		return json.put(NETWORK_ARG, id).put("version", result.version());
	}

	private static JSONObject failure(String name, String id, ActionException error) {
		return ActionResult.failed(name, error).toJSON().put(NETWORK_ARG, id == null ? JSONObject.NULL : id);
	}

	@Override
	public JSONArray resourceTemplates() {
		return new JSONArray().put(new JSONObject().put("uriTemplate", RESOURCE_SCHEME + "{id}").put("name", "network")
				.put("title", "Network").put("mimeType", RESOURCE_MIME_TYPE)
				.put("description", "describe_network of a network on this server, by its id"));
	}

	/** One resource per network on the server, the most recently changed first; with sign-in off, legacy ones only (#2968). */
	@Override
	public JSONArray resources() {
		JSONArray ret = new JSONArray();
		for (NetworkService.Listed network : authorizer.enabled() ? networks.list(LIST_LIMIT)
				: networks.listLegacy(LIST_LIMIT)) {
			String title = network.name() == null ? network.id() : network.name();
			ret.put(new JSONObject().put("uri", RESOURCE_SCHEME + network.id()).put("name", network.id())
					.put("title", title).put("mimeType", RESOURCE_MIME_TYPE));
		}
		return ret;
	}

	/** describe_network of the network, or null if the URI names none. */
	@Override
	public JSONObject readResource(String uri) {
		if (uri == null || !uri.startsWith(RESOURCE_SCHEME)) {
			return null;
		}
		String id = uri.substring(RESOURCE_SCHEME.length());
		if (!networks.exists(id)) {
			return null;
		}
		JSONObject result = call("describe_network", new JSONObject().put(NETWORK_ARG, id));
		JSONObject data = result.optBoolean("ok") ? result.optJSONObject("data") : null;
		return data == null ? null : data.put(NETWORK_ARG, id);
	}
}
