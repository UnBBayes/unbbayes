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
import unbbayes.web.network.NetworkService;

/**
 * {@code GET /api/info}: this service's version and the core's it was built with (#973), and the
 * actions it offers, from the core's action layer.
 */
@RestController
public class InfoController {

	private final ActionRegistry actions = ActionRegistry.standard();
	/** From META-INF/build-info.properties; missing when run from an IDE without a Maven build. */
	private final BuildProperties build;
	/** Whether deleting is allowed (#1261); null in tests that build the controller alone. */
	private final NetworkService networks;
	/** The visit counter's address (#1398); empty, the default, means the editor counts nothing. */
	private final String analytics;

	public InfoController(ObjectProvider<BuildProperties> build, ObjectProvider<NetworkService> networks,
			@Value("${unbbayes.web.analytics.goatcounter:}") String analytics) {
		this.build = build.getIfAvailable();
		this.networks = networks.getIfAvailable();
		this.analytics = analytics == null ? "" : analytics.trim();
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
		info.put("actions", names);
		info.put("staticBuffersOff", CoreSetup.buffersOff());
		// the start page shows Delete only when the server allows it (#1261)
		info.put("deleteAllowed", networks == null || networks.isDeleteAllowed());
		// how long a deleted network can be restored (#1283)
		info.put("deleteRetentionDays", networks == null ? 7 : networks.retentionDays());
		// where the editor counts a visit, only on a deployment that set it (#1398); absent otherwise
		if (!analytics.isEmpty()) {
			info.put("analytics", analytics);
		}
		return info;
	}
}
