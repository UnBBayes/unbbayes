package unbbayes.web.rest;

import io.swagger.v3.oas.annotations.media.Schema;

/** @param name the new network's name: 1 to 100 characters, trimmed, spaces and accents allowed (as rename) */
@Schema(description = "A new, empty network")
public record CreateNetworkRequest(
		@Schema(example = "Diagnosis", nullable = true, defaultValue = NetworkController.DEFAULT_NAME) String name,
		// hidden from the document until the gallery is switched on (#1339)
		@Schema(hidden = true) String from,
		@Schema(hidden = true) Boolean reuse) {
}
