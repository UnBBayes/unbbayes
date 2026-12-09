package unbbayes.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.info.BuildProperties;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;

/**
 * {@code GET /api/info}: this service's version and the core's it was built with (#973), and the
 * actions it offers, from the core's action layer.
 */
@RestController
public class InfoController {

	private final ActionRegistry actions = ActionRegistry.standard();
	/** From META-INF/build-info.properties; missing when run from an IDE without a Maven build. */
	private final BuildProperties build;

	public InfoController(ObjectProvider<BuildProperties> build) {
		this.build = build.getIfAvailable();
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
		return info;
	}
}
