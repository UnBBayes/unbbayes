package unbbayes.web.rest;

import io.swagger.v3.oas.annotations.media.Schema;

/**
 * The body of {@code PATCH /api/networks/{id}} (#1262): the network's new name.
 *
 * @param name 1 to 100 characters after trimming; spaces and punctuation are fine
 */
@Schema(description = "A new name for the network")
public record RenameRequest(@Schema(example = "Chest clinic", requiredMode = Schema.RequiredMode.REQUIRED) String name) {
}
