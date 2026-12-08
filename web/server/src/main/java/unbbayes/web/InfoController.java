package unbbayes.web;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;

/** {@code GET /api/info}: the actions this service offers, from the core's action layer. */
@RestController
public class InfoController {

	private final ActionRegistry actions = ActionRegistry.standard();

	@GetMapping("/api/info")
	public Map<String, Object> info() {
		List<String> names = new ArrayList<>();
		for (Action action : actions.getActions()) {
			names.add(action.getName());
		}
		Map<String, Object> info = new LinkedHashMap<>();
		info.put("service", "unbbayes-web-server");
		info.put("actions", names);
		info.put("staticBuffersOff", CoreSetup.buffersOff());
		return info;
	}
}
