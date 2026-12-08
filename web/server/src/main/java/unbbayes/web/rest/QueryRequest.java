package unbbayes.web.rest;

import java.util.List;
import java.util.Map;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The arguments of the {@code query} action.
 *
 * @param targets  the chance nodes to report; all when null
 * @param evidence findings for this query only, as in {@code set_evidence}; not kept
 */
@Schema(description = "A query: the nodes to report and what-if findings for this query only")
public record QueryRequest(
		@Schema(example = "[\"Cancer\"]", nullable = true) List<String> targets,
		@Schema(example = "{\"Smoker\": \"yes\"}", nullable = true) Map<String, Object> evidence) {
}
