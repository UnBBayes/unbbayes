package unbbayes.web.rest;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import unbbayes.actions.ActionException;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.gallery.Gallery;
import unbbayes.web.gallery.GalleryModel;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpLog;
import unbbayes.web.network.Ownership;

/**
 * The gallery (#1339): each model version at an address of its own, read-only and the same for everybody, and the
 * caller's copies of them. Nothing here says who published a model or who copied it, so the model's answers may be
 * cached by anyone. They come from memory after the first request and don't count as reads. Switched off
 * ({@code unbbayes.web.gallery.enabled}) until its page is in; hidden from the API document until then.
 */
@Hidden
@RestController
@ConditionalOnProperty("unbbayes.web.gallery.enabled")
public class GalleryController {

	private static final String MODELS = "/api/gallery";
	private static final String V1_MODELS = "/api/v1/gallery";

	/** A version never changes, so its document never does. */
	private static final CacheControl FOR_GOOD = CacheControl.maxAge(Duration.ofDays(365)).cachePublic().immutable();
	/** Results may change with a new release's engine. */
	private static final CacheControl FOR_A_WHILE = CacheControl.maxAge(Duration.ofMinutes(5)).cachePublic();

	/** The key under which a remembered answer says why there is none. */
	private static final String REFUSED = "refused";

	private final Gallery gallery;
	private final NetworkService networks;
	private final Authorizer authorizer;
	/** The answers already computed, by version and action: as many entries as models times three. */
	private final Map<String, Map<String, Object>> answers = new ConcurrentHashMap<>();

	public GalleryController(Gallery gallery, NetworkService networks, Authorizer authorizer) {
		this.gallery = gallery;
		this.networks = networks;
		this.authorizer = authorizer;
	}

	/** The newest version of every model; none with {@code unbbayes.web.list-networks=none}, though each still opens. */
	@GetMapping(path = { MODELS, V1_MODELS }, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<List<Map<String, Object>>> list() {
		List<Map<String, Object>> ret = networks.listMode() == NetworkService.ListMode.NONE ? List.of()
				: gallery.list().stream().map(model -> credit(model).toMap()).toList();
		return ResponseEntity.ok().cacheControl(FOR_A_WHILE).body(ret);
	}

	/** One version: its credit, the network and its tables, without results. */
	@GetMapping(path = { MODELS + "/{ref}", V1_MODELS + "/{ref}" }, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Map<String, Object>> model(@PathVariable String ref) {
		GalleryModel model = find(ref);
		Map<String, Object> document = answers.computeIfAbsent(ref, key -> document(model));
		return ResponseEntity.ok().cacheControl(FOR_GOOD).body(document);
	}

	/**
	 * The results with the starting evidence. Other evidence comes later (#3607), so {@code args} must be left out or
	 * empty.
	 */
	@GetMapping(path = { MODELS + "/{ref}/actions/{action}", V1_MODELS + "/{ref}/actions/{action}" },
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<Map<String, Object>> results(@PathVariable String ref, @PathVariable String action,
			@RequestParam(required = false) String args) {
		GalleryModel model = find(ref);
		if (!action.equals("query") && !action.equals("expected_utilities")) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "a gallery model answers query and expected_utilities",
					"Make a copy to run anything else.");
		}
		if (args != null && !args.replaceAll("\\s", "").equals("{}")) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "a gallery model answers with its starting evidence only",
					"Leave args out, or make a copy to enter evidence.");
		}
		// a refusal is remembered too: these answers aren't counted as reads, so none may be computed twice
		Map<String, Object> answer = answers.computeIfAbsent(ref + "/" + action, key -> {
			try {
				return call(model, action).toMap();
			} catch (IllegalStateException e) {
				return Map.of(REFUSED, e.getMessage());
			}
		});
		if (answer.containsKey(REFUSED)) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, (String) answer.get(REFUSED),
					"Only a model with decisions has utilities.");
		}
		return ResponseEntity.ok().cacheControl(FOR_A_WHILE).body(answer);
	}

	/** {@code /g/asia} leads to the newest version, for now: a browser must ask again after the next one. */
	@GetMapping("/g/{id:[a-z0-9-]+}")
	public ResponseEntity<Void> newest(@PathVariable String id, HttpServletRequest http) {
		GalleryModel model = gallery.newest(id).orElseThrow(() -> unknown(id));
		String query = http.getQueryString();
		return ResponseEntity.status(HttpStatus.FOUND).cacheControl(CacheControl.noCache())
				.location(URI.create("/g/" + model.ref() + (query == null ? "" : "?" + query))).build();
	}

	/** One copy of the caller's. */
	public record OwnCopy(String id, String from, long version, Instant lastChange, boolean untouched) {
	}

	/**
	 * The caller's own copies of the model {@code from}, or of every model for {@code *}; the most recently changed first.
	 * Empty for a caller who owns nothing, so always with sign-in off.
	 */
	@GetMapping(path = { "/api/networks", "/api/v1/networks" }, params = "from", produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<List<OwnCopy>> copies(@RequestParam String from, HttpServletRequest http) {
		Caller caller = Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
		Ownership owner = !authorizer.enabled() ? null : switch (caller.kind()) {
			case USER -> Ownership.ofUser(java.util.UUID.fromString(caller.principalId()));
			case GUEST -> Ownership.ofGuest(caller.principalId());
			default -> null;
		};
		List<OwnCopy> ret = new ArrayList<>();
		if (owner != null) {
			for (OpLog.Copy copy : networks.copies(owner)) {
				if (from.equals("*") || copy.from().startsWith(from + "@")) {
					ret.add(new OwnCopy(copy.networkId(), copy.from(), copy.version(), copy.lastChange(), copy.untouched()));
				}
			}
		}
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ret);
	}

	private GalleryModel find(String ref) {
		return gallery.find(ref).orElseThrow(() -> unknown(ref));
	}

	private static ApiException unknown(String model) {
		return ApiException.of(ErrorCodes.UNKNOWN_NETWORK, "no gallery model " + model, "Check the address.");
	}

	private static JSONObject credit(GalleryModel model) {
		return new JSONObject().put("ref", model.ref()).put("id", model.id()).put("version", model.version())
				.put("name", model.title()).put("authors", model.authors()).put("year", model.year())
				.put("citation", model.citation()).put("doi", model.doi()).put("source", model.source())
				.put("licence", model.licence()).put("changes", model.changes());
	}

	/** The credit, the starting evidence, describe_network's data and the table of each node that has one. */
	private Map<String, Object> document(GalleryModel model) {
		JSONObject described = call(model, "describe_network").getJSONObject("data");
		JSONArray nodes = described.getJSONArray("nodes");
		List<Map.Entry<String, JSONObject>> calls = new ArrayList<>();
		for (int i = 0; i < nodes.length(); i++) {
			if (nodes.getJSONObject(i).getString("type").equals("decision")) {
				continue; // a decision is chosen, so it has no table
			}
			calls.add(Map.entry("get_cpt", new JSONObject().put("node", nodes.getJSONObject(i).getString("name"))));
		}
		JSONObject tables = new JSONObject();
		List<JSONObject> answered = networks.describeFile(model.file(), model.content(), gallery.asCopied(model), calls);
		for (int i = 0; i < answered.size(); i++) {
			tables.put(calls.get(i).getValue().getString("node"), answered.get(i).getJSONObject("data"));
		}
		return credit(model).put("evidence", gallery.asCopied(model).evidence()).put("network", described)
				.put("tables", tables).toMap();
	}

	private JSONObject call(GalleryModel model, String action) {
		return networks.describeFile(model.file(), model.content(), gallery.asCopied(model),
				List.of(Map.entry(action, new JSONObject()))).get(0);
	}
}
