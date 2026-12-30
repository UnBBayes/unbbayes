package unbbayes.web.rest;

import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import unbbayes.actions.ActionException;
import unbbayes.web.access.Authorizer;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.CallerFilter;
import unbbayes.web.auth.GuestCookies;
import unbbayes.web.homework.ConditionalOnHomework;
import unbbayes.web.homework.HomeworkCopies;
import unbbayes.web.homework.HomeworkLists;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Ownership;

/**
 * Giving a network as homework, and the teacher's homework (#3892, design docs/design/web-homework.md §2). For the editor
 * in a signed-in browser only: nothing of it is under {@code /api/v1}, and an access token is refused.
 */
@Hidden
@RestController
@ConditionalOnHomework
public class HomeworkController {

	private static final String LISTS = "/api/homework";

	/** What the teacher sends. */
	public record NewHomework(String network, String title, String task, String teacher, String due, String timeZone) {
	}

	/** What may be changed; a part left out stays. */
	public record Change(String title, String task, String teacher, String due, String timeZone) {
	}

	/** One homework, as its teacher sees it. */
	public record HomeworkView(String id, String code, String title, String task, String teacher, String due, String timeZone,
			String endsAt, String givenAt, String networkName) {
		static HomeworkView of(HomeworkLists.Homework it) {
			return new HomeworkView(it.id().toString(), it.code(), it.title(), it.task(), it.teacher(), it.due().toString(),
					it.timeZone().getId(), it.endsAt().toString(), it.givenAt().toString(), it.networkName());
		}
	}

	/** The code of a homework's link: what follows {@code #}. */
	public record Link(String code) {
	}

	/** The code and the name the student types. */
	public record Start(String code, String name) {
	}

	/** A homework as somebody with its link sees it; {@code state} says whether a copy can be started. */
	public record OfferView(String title, String task, String teacher, String due, String timeZone, String endsAt, String state,
			List<HomeworkCopies.Mine> mine) {
		static OfferView of(HomeworkCopies.Offer offer) {
			HomeworkLists.Homework it = offer.homework();
			return new OfferView(it.title(), it.task(), it.teacher(), it.due().toString(), it.timeZone().getId(),
					it.endsAt().toString(), offer.state().name().toLowerCase(Locale.ROOT), offer.mine());
		}
	}

	private final Authorizer authorizer;
	private final HomeworkCopies copies;
	private final GuestCookies guests;
	private final NetworkService networks;
	private final HomeworkLists lists;

	private final long timeoutSeconds;

	HomeworkController(Authorizer authorizer, NetworkService networks, HomeworkLists lists, HomeworkCopies copies,
			GuestCookies guests, @Value("${unbbayes.web.rest.timeout-seconds:60}") long timeoutSeconds) {
		this.timeoutSeconds = timeoutSeconds;
		this.authorizer = authorizer;
		this.networks = networks;
		this.lists = lists;
		this.copies = copies;
		this.guests = guests;
	}

	@PostMapping(path = LISTS, consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<HomeworkView> give(@RequestBody NewHomework request, HttpServletRequest http) {
		UUID owner = call(() -> authorizer.requireTeacher(caller(http), String.valueOf(request.network()),
				http.getHeader(NetworkController.OWNER_TOKEN)));
		HomeworkLists.Words words = new HomeworkLists.Words(request.title(), request.task(), request.teacher(), request.due(),
				request.timeZone());
		call(() -> {
			lists.check(owner, words);
			return null;
		});
		NetworkService.Given network = NetworkController.await(networks.given(request.network()), timeoutSeconds);
		HomeworkLists.Homework made = call(() -> lists.give(owner, network, words));
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(HomeworkView.of(made));
	}

	/** Somebody with the link asks what it leads to; its code is in the body, so that no log of addresses has it. */
	@PostMapping(path = LISTS + "/open", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<OfferView> open(@RequestBody Link request, HttpServletRequest http) {
		Caller caller = caller(http);
		Ownership mine = caller.kind() == Caller.Kind.USER || caller.kind() == Caller.Kind.GUEST
				? authorizer.ownershipFor(caller) : null;
		HomeworkCopies.Offer offer = copies.open(request.code(), mine).orElseThrow(HomeworkController::noSuchLink);
		return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(OfferView.of(offer));
	}

	/** Starts a copy. Without an account it is this browser's, as every network of a guest. */
	@PostMapping(path = LISTS + "/start", consumes = MediaType.APPLICATION_JSON_VALUE, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<HomeworkCopies.Mine> start(@RequestBody Start request, HttpServletRequest http,
			HttpServletResponse response) {
		// nothing is made, not even a guest, for a link that leads nowhere
		copies.open(request.code(), null).orElseThrow(HomeworkController::noSuchLink);
		Caller caller = guests.orNewGuest(caller(http), http, response);
		Ownership owner = call(() -> authorizer.ownershipFor(caller));
		if (owner.needsToken()) {
			throw ApiException.of(NetworkService.NOT_ALLOWED, "a copy of homework is a person's", "Sign in first.");
		}
		String client = networks.clientOf(http.getRemoteAddr(), http.getHeader("X-Forwarded-For"));
		HomeworkCopies.Mine made = call(
				() -> copies.start(request.code(), request.name(), authorizer.author(caller, "anonymous"), client, owner))
				.orElseThrow(HomeworkController::noSuchLink);
		return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).body(made);
	}

	private static ApiException noSuchLink() {
		return ApiException.of(NetworkService.UNKNOWN_NETWORK, "this link doesn't work", null);
	}

	@GetMapping(path = LISTS, produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<List<HomeworkView>> list(HttpServletRequest http) {
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(lists.list(account(http)).stream().map(HomeworkView::of).toList());
	}

	@PatchMapping(path = LISTS + "/{id}", consumes = MediaType.APPLICATION_JSON_VALUE,
			produces = MediaType.APPLICATION_JSON_VALUE)
	public ResponseEntity<HomeworkView> change(@PathVariable String id, @RequestBody Change request, HttpServletRequest http) {
		UUID owner = account(http);
		Optional<HomeworkLists.Homework> changed = uuid(id).flatMap(which -> call(() -> lists.change(owner, which,
				new HomeworkLists.Words(request.title(), request.task(), request.teacher(), request.due(),
						request.timeZone()))));
		return ResponseEntity.ok().cacheControl(CacheControl.noStore())
				.body(HomeworkView.of(changed.orElseThrow(HomeworkController::unknown)));
	}

	@DeleteMapping(LISTS + "/{id}")
	public ResponseEntity<Void> delete(@PathVariable String id, HttpServletRequest http) {
		UUID owner = account(http);
		if (!uuid(id).map(which -> lists.delete(owner, which)).orElse(false)) {
			throw unknown();
		}
		return ResponseEntity.noContent().build();
	}

	/** The signed-in account, never a script with a token. */
	private UUID account(HttpServletRequest http) {
		return call(() -> authorizer.requireAccount(caller(http), "see or change homework"));
	}

	/** The code of anything else that isn't there: a code of its own would show in the public API's list of them. */
	private static ApiException unknown() {
		return ApiException.of(NetworkService.UNKNOWN_NETWORK, "you have no homework with this id", null);
	}

	private static Optional<UUID> uuid(String text) {
		try {
			return Optional.of(UUID.fromString(text));
		} catch (IllegalArgumentException e) {
			return Optional.empty();
		}
	}

	private static Caller caller(HttpServletRequest http) {
		return Authorizer.callerOf(http.getAttribute(CallerFilter.ATTRIBUTE));
	}

	/** A supplier that may throw what an action throws. */
	private interface Call<T> {
		T get() throws ActionException;
	}

	private static <T> T call(Call<T> call) {
		try {
			return call.get();
		} catch (ActionException | RuntimeException e) {
			throw NetworkController.translate(e);
		}
	}
}
