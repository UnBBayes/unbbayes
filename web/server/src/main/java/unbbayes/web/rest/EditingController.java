package unbbayes.web.rest;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;

import unbbayes.actions.ActionException;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpResult;

/**
 * Class mode (#3888): the owner of a private network decides with one switch whether everybody else only watches. What it means
 * for each caller is the {@link Authorizer}'s to decide; an open editor is told over its WebSocket and in {@code ready}.
 */
@RestController
@RequestMapping({ "/api/networks/{id}/editing", ApiV1.PREFIX + "/networks/{id}/editing" })
@Tag(name = "Editing", description = "Whether people other than the owner may edit a private network now")
public class EditingController {

	/** How often a switch that finds the network's queue full is tried, and how long it waits in between. */
	private static final int TRIES = 20;
	private static final long WAIT_MILLIS = 100;

	/** Who may edit the network now. */
	@Schema(description = "Who may edit a network now")
	public record Editing(@Schema(description = "true: nobody but the owner, whatever a link or a role says; false: everybody "
			+ "as their link or role says", requiredMode = Schema.RequiredMode.REQUIRED) Boolean onlyOwner) {
	}

	private final Authorizer authorizer;
	private final NetworkService networks;
	private final long timeoutSeconds;

	EditingController(Authorizer authorizer, NetworkService networks,
			@Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds) {
		this.timeoutSeconds = timeoutSeconds;
		this.authorizer = authorizer;
		this.networks = networks;
	}

	@PutMapping(consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Switch editing off or on for everybody but the owner", description = "With onlyOwner true, nobody but the "
			+ "network's owner can change it, whatever their link or role says, their access tokens included; they read the current "
			+ "version only. Links and roles stay as they are, so with false everybody may do again what they could before. It "
			+ "counts at once in the editors that are open, and stays until it is switched back. Only the network's owner may, in "
			+ "the browser.")
	@ApiResponse(responseCode = "200", description = "As it is now")
	@ApiResponse(responseCode = "400", description = "onlyOwner is missing, or (code not_allowed) this server has no accounts",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner, or an access token (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public Editing switchEditing(@PathVariable String id, @RequestBody Editing request, HttpServletRequest http) {
		try {
			authorizer.requireSwitcher(Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE)), id,
					http.getHeader(NetworkController.OWNER_TOKEN));
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
		if (request.onlyOwner() == null) {
			throw ApiException.of(ActionException.INVALID_ARGUMENTS, "onlyOwner must be true or false", null);
		}
		NetworkController.view(id, switchTo(id, request.onlyOwner()));
		return request;
	}

	/** The switch waits its turn behind a class that edits at full speed, instead of failing just when it is needed. */
	private OpResult switchTo(String id, boolean onlyOwner) {
		for (int left = TRIES;; left--) {
			OpResult result = NetworkController.await(networks.setOnlyOwnerEdits(id, onlyOwner), timeoutSeconds);
			if (result.status() != OpResult.Status.BUSY || left <= 1) {
				return result;
			}
			try {
				Thread.sleep(WAIT_MILLIS);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
				return result;
			}
		}
	}
}
