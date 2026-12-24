package unbbayes.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.web.auth.AuthProperties;
import unbbayes.web.network.NetworkService;

/**
 * {@code GET /api/info}: this service's version, the commit it was built from (#1392) and the core's
 * version (#973), the actions it offers, from the core's action layer, and the REST API versions it serves (#1463).
 */
@RestController
public class InfoController {

	/**
	 * The actions this server runs: the registry without the ones it refuses (file and undo actions,
	 * {@link NetworkService#REFUSED}), so nothing here advertises an action the server answers with
	 * not_allowed (#1463, ADR #1315 §2).
	 */
	private final ActionRegistry actions = WebActions.registry();
	/** From META-INF/build-info.properties; missing when run from an IDE without a Maven build. */
	private final BuildProperties build;
	/** Whether deleting is allowed (#1261); null in tests that build the controller alone. */
	private final NetworkService networks;
	/** The visit counter's address (#1398); empty, the default, means the editor counts nothing. */
	private final String analytics;

	/** Whether /api/v1 is served (#1463); on the public instance only together with sign-in, #3696. */
	private final boolean v1;

	/** Whether this server has sign-in (#1347); null in tests that build the controller alone. */
	private final AuthProperties auth;

	public InfoController(ObjectProvider<BuildProperties> build, ObjectProvider<AuthProperties> auth, ObjectProvider<NetworkService> networks,
			@Value("${unbbayes.web.analytics.goatcounter:}") String analytics,
			@Value("${unbbayes.web.api.v1.enabled:true}") boolean v1) {
		this.v1 = v1;
		this.auth = auth.getIfAvailable();
		this.build = build.getIfAvailable();
		this.networks = networks.getIfAvailable();
		this.analytics = analytics == null ? "" : analytics.trim();
	}

	/** The build's commit, or {@code unknown} when it is missing or not a plain sha-like token. */
	private String commit() {
		String commit = build == null ? null : build.get("commit");
		return commit != null && commit.matches("[0-9A-Za-z._-]{1,40}") ? commit : "unknown";
	}

	@GetMapping("/api/info")
	public Map<String, Object> info() {
		List<String> names = new ArrayList<>();
		for (Action action : actions.getActions()) {
			names.add(action.getName());
		}
		Map<String, Object> info = new LinkedHashMap<>();
		info.put("service", "unbbayes-web-server");
		info.put("version", build == null ? null : build.getVersion());
		info.put("coreVersion", build == null ? null : build.get("core.version"));
		// the short git sha this was built from (#1392); "unknown" for a build without git
		info.put("commit", commit());
		info.put("actions", names);
		// the REST API versions served here (ADR #1315 §1): ["v1"], or none where v1 is off
		info.put("api", Map.of("versions", v1 ? List.of("v1") : List.of()));
		info.put("staticBuffersOff", CoreSetup.buffersOff());
		// the start page shows Delete only when the server allows it (#1261)
		info.put("deleteAllowed", networks == null || networks.isDeleteAllowed());
		// how long a deleted network can be restored (#1283)
		info.put("deleteRetentionDays", networks == null ? 7 : networks.retentionDays());
		// how many networks are stored and the most it keeps (#2154): a test run compares the count before and after
		if (networks != null) {
			info.put("networkCount", networks.networkCount());
			info.put("networkLimit", networks.networkLimit());
		}
		// where the editor counts a visit, only on a deployment that set it (#1398); absent otherwise
		if (!analytics.isEmpty()) {
			info.put("analytics", analytics);
		}
		// only with sign-in on: the editor then asks GET /api/account who is here (#1347)
		if (auth != null && auth.enabled()) {
			info.put("signIn", true);
			// the operator's own notice (#3558): without it the editor shows no footer and no cookie bar
			auth.privacyNotice().ifPresent(notice -> info.put("privacyNotice", notice));
			// and their own terms (#3863): without them the editor names none
			auth.termsOfUse().ifPresent(terms -> info.put("termsOfUse", terms));
			// when networks from before accounts stop opening by their link, and from when unclaimed ones are deleted (#1349):
			// the editor says so to whoever holds a network's owner token, who can still claim it in between
			if (networks != null) {
				auth.legacyGraceEnd().ifPresent(end -> info.put("legacyLinks",
						Map.of("end", end.toString(), "claimBy", networks.legacyNetworksDeletedFrom(end).toString())));
			}
		}
		return info;
	}
}
