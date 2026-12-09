package unbbayes.web.rest;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of every error answer: the action layer's {@code {code, message, hint}} (design D5).
 *
 * @param code    a stable, snake_case code such as {@code unknown_node} or {@code busy}
 * @param message what went wrong, in English
 * @param hint    what to do about it; may be null
 */
@Schema(description = "An error: a stable code, a message and, where there is one, a hint")
public record ApiError(
		@Schema(example = "unknown_node") String code,
		@Schema(example = "no node named Smoker") String message,
		@Schema(example = "describe_network lists the nodes.", nullable = true) String hint) {
}
