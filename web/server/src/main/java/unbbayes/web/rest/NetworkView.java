package unbbayes.web.rest;

import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * A network as one action saw it at one version: what {@code describe_network} or {@code query}
 * returned, with the network's id and the version the answer is for.
 *
 * @param id      the network's id
 * @param version the version the answer was computed at
 * @param summary the action's one-line summary
 * @param data    the action's data, as in the action layer's reference
 */
@Schema(description = "An action's answer about a network, at one version")
public record NetworkView(
		@Schema(example = "3f1c2a9e-6f0b-4d4e-9c1e-0a8b7f4d2c11") String id,
		@Schema(example = "4") long version,
		@Schema(example = "Asia has 8 nodes and 8 arcs.") String summary,
		Map<String, Object> data) {
}
