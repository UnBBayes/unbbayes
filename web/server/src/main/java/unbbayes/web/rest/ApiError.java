package unbbayes.web.rest;

import java.util.Collections;
import java.util.Map;
import java.util.TreeMap;

import com.fasterxml.jackson.annotation.JsonInclude;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of every error answer: the action layer's {@code {code, message, hint}} (design D5).
 *
 * @param code    a stable, snake_case code such as {@code unknown_node} or {@code busy}
 * @param message what went wrong, in English
 * @param hint    what to do about it; may be null
 * @param action  the action that failed, when an action failed; left out otherwise (REST v1, #1464)
 * @param details facts specific to the code, such as {@code retryAfterSeconds}; left out when there are none (#1464)
 */
@Schema(description = "An error: a stable code, a message and, where there is one, a hint")
public record ApiError(
		@Schema(example = "unknown_node", description = "The contract: clients branch on it, never on message (ADR #1315 section 3)") String code,
		@Schema(example = "no node named Smoker") String message,
		@Schema(example = "describe_network lists the nodes.", nullable = true) String hint,
		@Schema(example = "set_evidence", nullable = true, description = "The action that failed, when an action failed (#1464)")
		@JsonInclude(JsonInclude.Include.NON_NULL) String action,
		@Schema(nullable = true, description = "Specific to each code, e.g. {\"retryAfterSeconds\": 41} for rate_limited (#1464)")
		@JsonInclude(JsonInclude.Include.NON_NULL) Map<String, Object> details) {

	/** An error with no action and no details, as every error was before #1464. */
	public ApiError(String code, String message, String hint) {
		this(code, message, hint, null, null);
	}

	/** This error, naming the action that failed. */
	public ApiError withAction(String name) {
		return new ApiError(code, message, hint, name, details);
	}

	/** This error with one more detail. */
	public ApiError withDetail(String key, Object value) {
		Map<String, Object> more = details == null ? new TreeMap<>() : new TreeMap<>(details);
		more.put(key, value);
		return new ApiError(code, message, hint, action, Collections.unmodifiableMap(more));
	}
}
