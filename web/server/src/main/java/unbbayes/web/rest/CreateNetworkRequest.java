package unbbayes.web.rest;

import io.swagger.v3.oas.annotations.media.Schema;

/** @param name the new network's name: letters, digits and _, starting with a letter */
@Schema(description = "A new, empty network")
public record CreateNetworkRequest(
		@Schema(example = "Diagnosis", nullable = true, defaultValue = NetworkController.DEFAULT_NAME) String name) {
}
