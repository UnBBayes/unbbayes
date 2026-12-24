package unbbayes.web.rest;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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
import unbbayes.web.access.LinkGrants.Role;
import unbbayes.web.access.NetworkMembers;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;

/**
 * The members of a private network (login ADR docs/design/web-login.md §5, #1349): whoever opened one of its share links
 * while signed in joins it by their own request, and its owner lists them, changes their role and removes them.
 */
@RestController
@RequestMapping({ "/api/networks/{id}/members", ApiV1.PREFIX + "/networks/{id}/members" })
@Tag(name = "Members", description = "Accounts that joined somebody else's private network")
@ApiResponse(responseCode = "400", description = "Bad arguments, or (code not_allowed) the network has 200 members, it is your own, "
		+ "or this server has no accounts",
		content = @Content(schema = @Schema(implementation = ApiError.class)))
public class MembersController {

	/** A member in an answer. */
	@Schema(description = "A member of a network")
	public record MemberView(@Schema(description = "The account's id") String id, String displayName,
			@Schema(description = "The ids of the providers they sign in with: anyone can choose any name") List<String> providers,
			@Schema(allowableValues = { "viewer", "editor" }) String role, String addedAt) {
		static MemberView of(NetworkMembers.Member member) {
			return new MemberView(member.user().toString(), member.displayName(), member.providers(), member.role().wire(),
					member.addedAt().toString());
		}
	}

	/** What a member may do. */
	@Schema(description = "What a member may do")
	public record MemberRole(
			@Schema(description = "viewer: open, query and export; editor: edit as well", allowableValues = { "viewer", "editor" }) String role) {
	}

	private final Authorizer authorizer;
	private final NetworkMembers members;

	MembersController(Authorizer authorizer, ObjectProvider<NetworkMembers> members) {
		this.authorizer = authorizer;
		this.members = members.getIfAvailable();
	}

	@GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "List a network's members", description = "Whoever joined first is at the top; the owner is not in the "
			+ "list. Only the network's owner may.")
	@ApiResponse(responseCode = "200", description = "The members")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<List<MemberView>> list(@PathVariable String id, HttpServletRequest http) {
		owner(http, id);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(members.list(id).stream().map(MemberView::of).toList());
	}

	@PostMapping(produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Join a network", description = "Makes the signed-in caller a member of a network they opened with a "
			+ "share link, with the link's role. They keep it when the link is revoked, until its owner removes them. Joining "
			+ "again is harmless; by a link for editors, a viewer becomes an editor.")
	@ApiResponse(responseCode = "200", description = "The role the caller has now")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "An access token cannot join (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public MemberRole join(@PathVariable String id, HttpServletRequest http) {
		UUID user = call(() -> authorizer.requireJoiner(caller(http), id));
		Role role = call(() -> members.join(id, user, caller(http).holders()))
				// the link was revoked just now
				.orElseThrow(() -> ApiException.of(ErrorCodes.UNKNOWN_LINK, "the link you opened does not work any more",
						"Ask the network's owner for a new one."));
		return new MemberRole(role.wire());
	}

	@PatchMapping(path = "/{member}", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	@Operation(summary = "Change a member's role", description = "Takes effect at once, in the editors they have open too. Only "
			+ "the network's owner may. Whoever still has a link for editors that works can edit with it, "
			+ "and join again as an editor: revoke that link too.")
	@ApiResponse(responseCode = "200", description = "The member, with the new role")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network), or it has "
			+ "no such member (code unknown_member)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<MemberView> change(@PathVariable String id, @PathVariable String member, @RequestBody MemberRole request,
			HttpServletRequest http) {
		owner(http, id);
		Role role = Role.of(request.role()).orElseThrow(() -> ApiException.of(ActionException.INVALID_ARGUMENTS,
				"role must be viewer or editor", null));
		return uuid(member).flatMap(user -> members.change(id, user, role)).map(MemberView::of)
				.map(view -> ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(view))
				.orElseThrow(MembersController::unknown);
	}

	@DeleteMapping("/{member}")
	@Operation(summary = "Remove a member", description = "The editors they have open are closed (WebSocket close code 4403). Only "
			+ "the network's owner may. Whoever still has a share link that works can open the network with it, and join again: "
			+ "revoke that link too.")
	@ApiResponse(responseCode = "204", description = "Removed")
	@ApiResponse(responseCode = "401", description = "Nobody is signed in (code login_required)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "403", description = "Not the owner (code forbidden_role)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	@ApiResponse(responseCode = "404", description = "No network with this id that you can open (code unknown_network), or it has "
			+ "no such member (code unknown_member)",
			content = @Content(schema = @Schema(implementation = ApiError.class)))
	public ResponseEntity<Void> remove(@PathVariable String id, @PathVariable String member, HttpServletRequest http) {
		owner(http, id);
		if (!uuid(member).map(user -> members.remove(id, user)).orElse(false)) {
			throw unknown();
		}
		return ResponseEntity.noContent().build();
	}

	private static ApiException unknown() {
		return ApiException.of(ErrorCodes.UNKNOWN_MEMBER, "this network has no such member", "They may have been removed already.");
	}

	private static Optional<UUID> uuid(String text) {
		try {
			return Optional.of(UUID.fromString(text));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	/** Refuses everyone but the account that owns the network, before anything about the request is looked at. */
	private void owner(HttpServletRequest http, String id) {
		call(() -> authorizer.requireSharer(caller(http), id, http.getHeader(NetworkController.OWNER_TOKEN)));
	}

	private static Caller caller(HttpServletRequest http) {
		return Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
	}

	private static <T> T call(Supplier<T> call) {
		try {
			return call.get();
		} catch (RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}
}
