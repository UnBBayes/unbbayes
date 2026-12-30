package unbbayes.web.access;

import java.time.Instant;
import java.time.InstantSource;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.json.JSONArray;
import org.json.JSONObject;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import unbbayes.web.auth.AuthProperties;
import unbbayes.web.auth.Caller;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.OpLog;
import unbbayes.web.network.Ownership;

/**
 * Who may do what with a network: the one place that decides it, for REST, the WebSocket and MCP (login ADR
 * docs/design/web-login.md §5, #1349).
 *
 * <table>
 * <caption>Who may do what</caption>
 * <tr><th></th><th>legacy</th><th>guest</th><th>private</th></tr>
 * <tr><td>read</td><td>anyone with the id</td><td>its guest; with no guest, its owner-token holder</td><td>its account, and
 * its members, and whoever opened one of its share links</td></tr>
 * <tr><td>edit, and read earlier versions</td><td>anyone with the id</td><td>its guest</td><td>its account, and
 * its members who are editors, and whoever opened a link for editors</td></tr>
 * <tr><td>rename, delete, restore</td><td>its owner-token holder</td><td>its guest</td><td>its account</td></tr>
 * <tr><td>share</td><td></td><td></td><td>its account</td></tr>
 * </table>
 *
 * <p>A caller who may not read a network gets the very answer an id that does not exist gets, so nobody can find out
 * which ids are in use.
 *
 * <p>With {@code auth.mode=off} nothing is asked and nothing refused here about a legacy network, and every network made
 * then is legacy: the service's own checks (the owner token on delete and restore, #1283) are what they were. A network
 * made while sign-in was on keeps its row of the table (#2968). Nobody is signed in then, so a private one is closed
 * until sign-in is on again.
 *
 * <p><b>The end of the grace period</b> ({@code unbbayes.web.auth.legacy-grace-end}, ADR §3): from that moment a legacy
 * network nobody claimed is treated here as one with no principal, {@link Ownership#TOKEN_ONLY}. Its link opens nothing,
 * and the holder of its owner token can read and claim it until it is purged. The stored state stays legacy, so there is
 * no conversion that could be late or fail half-way, and moving the date undoes it.
 *
 * <p><b>Share links</b> ({@link ShareLinks}): what a link opened comes on top of who the caller is, so an account or a guest
 * can use one too. It is looked up for each question, and only when nothing else lets the caller in.
 *
 * <p><b>Members</b> ({@link NetworkMembers}) are accounts that opened a link and chose Join. They have the network without
 * the link from then on, their scripts too. Whoever has both a membership and a link may do the most of the two.
 *
 * <p><b>Class mode</b> ({@link NetworkService#setOnlyOwnerEdits}, #3888) only takes away: while it is on, whoever isn't the
 * owner may do at most what a viewer may, whatever their link or membership says. Those stay as they are, so there is
 * nothing to give back.
 *
 * <p><b>Access tokens</b> (ADR §6, #1352) take away: a script with one is its account, and may do what both the table and the
 * token's scopes allow. Sharing and claiming are in no scope, so they need the person's own browser.
 */
@Component
public class Authorizer {

	/** What a caller wants to do with a network. */
	public enum Need {
		/**
		 * See it as it is now, and no more: no export, no copy, no earlier version. For whoever may {@link #READ}, and for
		 * the teacher of a homework copy (#3892, design docs/design/web-homework.md §10). Fails closed: a call that asks for
		 * anything else does not let the teacher in.
		 */
		LOOK,
		/** Open, query or export it, as it is now. */
		READ,
		/**
		 * Read what it was before: an earlier version, or its past edits (#3885). For the same people as {@link #EDIT}, since
		 * something that was removed is still in there; for a script, the scope to read is enough.
		 */
		HISTORY,
		/** Change it. */
		EDIT,
		/** Rename, delete or restore it. */
		MANAGE
	}

	/** How a caller who may {@link Need#MANAGE manage} a network proved it. */
	public enum Proof {
		/** By who they are: nothing more to check. */
		PRINCIPAL,
		/** Only by an owner token, which the network service checks. */
		TOKEN
	}

	/** What the holder of an owner token can do about a network that belongs to nobody. */
	static final String CLAIM_IT = "Sign in and claim it with its owner token (POST /api/v1/networks/{id}/claim): then it is yours.";

	private static final LinkGrants NO_LINKS = (networkId, holders) -> Optional.empty();

	private final boolean enabled;
	private static final Members NO_MEMBERS = (networkId, user) -> Optional.empty();

	private static final Teachers NO_TEACHERS = (networkId, user) -> false;

	private final LinkGrants links;
	private final Members members;
	private final NetworkService networks;
	/** When legacy networks stop opening by their link; null while no date is set, and with sign-in off. */
	private final Instant graceEnd;
	private volatile InstantSource clock = InstantSource.system();
	/** Set where homework is switched on; nobody is anybody's teacher elsewhere. */
	private volatile Teachers teachers = NO_TEACHERS;

	@Autowired(required = false)
	void setTeachers(Teachers teachers) {
		this.teachers = teachers;
	}

	@Autowired
	Authorizer(AuthProperties auth, NetworkService networks, ObjectProvider<LinkGrants> links, ObjectProvider<Members> members) {
		this(auth, networks, links.getIfAvailable(() -> NO_LINKS), members.getIfAvailable(() -> NO_MEMBERS));
	}

	/** An authorizer on a server without share links. */
	public Authorizer(AuthProperties auth, NetworkService networks) {
		this(auth, networks, NO_LINKS, NO_MEMBERS);
	}

	Authorizer(AuthProperties auth, NetworkService networks, LinkGrants links, Members members) {
		this.members = members;
		this.links = links;
		this.enabled = auth.enabled();
		this.graceEnd = auth.legacyGraceEnd().orElse(null);
		this.networks = networks;
	}

	/** True with {@code auth.mode=on}. */
	public boolean enabled() {
		return enabled;
	}

	/** For tests: replaces the clock that ends the grace period. */
	public void setClock(InstantSource clock) {
		this.clock = clock;
	}

	/** Whether legacy networks no longer open by their link. */
	public boolean isGraceOver() {
		return graceEnd != null && !clock.instant().isBefore(graceEnd);
	}

	/**
	 * When this network stops opening by its link: the end of the grace period, while it lasts, for a legacy network.
	 * Empty for any other network, for none, and while no date is set.
	 */
	public Optional<Instant> linkEnds(String networkId) {
		if (graceEnd == null || isGraceOver()) {
			return Optional.empty();
		}
		return networks.ownership(networkId).filter(Ownership.LEGACY::equals).map(legacy -> graceEnd);
	}

	/** Whether it is a network from before accounts that its link still opens; false with sign-in off, where all are. */
	public boolean opensAsLegacy(String networkId) {
		return enabled && ownership(networkId).filter(Ownership.LEGACY::equals).isPresent();
	}

	/** Who the network belongs to now: as stored, but a legacy one belongs to nobody once the grace period is over. */
	private Optional<Ownership> ownership(String networkId) {
		return networks.ownership(networkId).map(stored -> isOrphan(stored) ? Ownership.TOKEN_ONLY : stored);
	}

	/** Whether a network with this stored ownership is a legacy one that nobody claimed in the grace period. */
	private boolean isOrphan(Ownership stored) {
		return stored.state() == Ownership.State.LEGACY && isGraceOver();
	}

	/**
	 * Tells the holder of the owner token of a network that the clean-up after the grace period deleted how to have it
	 * back: restoring needs an owner, and they are not one before they claim it.
	 */
	private void checkNotCleanedUp(Caller caller, String networkId) {
		if (caller.kind() != Caller.Kind.ADMIN && networks.ownership(networkId).filter(this::isOrphan).isPresent()
				&& networks.isDeleted(networkId)) {
			throw new LimitExceededException(NetworkService.DELETED_NETWORK, "network " + networkId + " was deleted, because "
					+ "nobody claimed it after its link stopped working", CLAIM_IT);
		}
	}

	/**
	 * Refuses a caller who may not do this.
	 *
	 * @param token the owner token the caller sent, or null
	 * @throws LimitExceededException with {@link NetworkService#UNKNOWN_NETWORK} if the caller may not read the network
	 *                                or there is none; else {@link NetworkService#NOT_OWNER},
	 *                                {@link NetworkService#LOGIN_REQUIRED} or {@link NetworkService#FORBIDDEN_ROLE}
	 */
	public void require(Caller caller, String networkId, Need need, String token) {
		Ownership ownership = ownership(networkId).orElseThrow(() -> unknown(networkId));
		if (unasked(ownership)) {
			return;
		}
		if (allowed(caller, networkId, ownership, need, token)) {
			requireScope(caller, scopeOf(need));
			if (need == Need.READ || need == Need.LOOK) {
				checkNotCleanedUp(caller, networkId);
			}
			return;
		}
		if (!allowed(caller, networkId, ownership, Need.READ, token)) {
			throw unknown(networkId);
		}
		checkNotCleanedUp(caller, networkId);
		if (need == Need.HISTORY) {
			throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE,
					"only people who may edit this network can read its earlier versions",
					enabled && ownership.needsToken() ? CLAIM_IT : "Leave out the version to read the current one.");
		}
		if (ownership.state() == Ownership.State.LEGACY) {
			throw new LimitExceededException(NetworkService.NOT_OWNER, "only whoever made this network may do that",
					"Do it from the browser that made it.");
		}
		LinkGrants.Grant grant = grant(caller, networkId, ownership).orElse(null);
		if (grant != null && need == Need.EDIT && grant.isHeldBack()) {
			throw NetworkService.onlyOwnerEdits();
		}
		if (grant != null) {
			// not "sign in": an account would not change what the link allows
			throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE, (grant.member() ? "its owner lets you "
					: "the link you opened lets you ") + (grant.role() == LinkGrants.Role.EDITOR ? "edit" : "view") + " this network, but not do that",
					"Ask its owner.");
		}
		String hint = enabled && ownership.needsToken() ? CLAIM_IT : null;
		if (enabled && caller.kind() != Caller.Kind.USER) {
			throw new LimitExceededException(NetworkService.LOGIN_REQUIRED, "sign in to do that with this network", hint);
		}
		throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE, "you can read this network but not do that with it", hint);
	}

	/**
	 * Refuses a caller who may not read this version of a network: the current one is for all who may {@link Need#READ read}
	 * it, an earlier one takes {@link Need#HISTORY} (#3885). Ask before anything is answered from a cache.
	 *
	 * @param version the version asked for; null for the current one
	 * @param token   the owner token the caller sent, or null
	 * @throws LimitExceededException as {@link #require}
	 */
	public void requireVersion(Caller caller, String networkId, Long version, String token) {
		require(caller, networkId, Need.READ, token);
		if (version != null && version < networks.version(networkId)) {
			require(caller, networkId, Need.HISTORY, token);
		}
	}

	/**
	 * Refuses a caller who may not {@link Need#LOOK look} at this version of a network; an earlier one takes
	 * {@link Need#HISTORY}, as for {@link #requireVersion}.
	 */
	public void requireLook(Caller caller, String networkId, Long version, String token) {
		require(caller, networkId, Need.LOOK, token);
		if (version != null && version < networks.version(networkId)) {
			require(caller, networkId, Need.HISTORY, token);
		}
	}

	/** The scope a token needs for this. */
	private static String scopeOf(Need need) {
		return need == Need.LOOK || need == Need.READ || need == Need.HISTORY ? Caller.READ : Caller.WRITE;
	}

	/** Refuses a token without this scope. */
	private static void requireScope(Caller caller, String scope) {
		if (!caller.covers(scope)) {
			throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE,
					"this access token lacks the scope " + scope + " (insufficient_scope)", "Use one that has it.");
		}
	}

	/**
	 * Refuses every token, for what no scope covers.
	 *
	 * @throws LimitExceededException with {@link NetworkService#FORBIDDEN_ROLE}
	 */
	public static void requireNoToken(Caller caller, String what) {
		if (caller.isToken()) {
			throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE,
					"no access token can " + what + " (insufficient_scope)", "Do it in the web editor.");
		}
	}

	/** Whether the caller may do this; false too for a network that does not exist. */
	public boolean may(Caller caller, String networkId, Need need, String token) {
		return ownership(networkId)
				.map(ownership -> unasked(ownership) || caller.covers(scopeOf(need))
						&& allowed(caller, networkId, ownership, need, token)).orElse(false);
	}

	/** Whether this class leaves the network to the service's own checks: a legacy one, with sign-in off. */
	private boolean unasked(Ownership ownership) {
		return !enabled && ownership.state() == Ownership.State.LEGACY;
	}

	/**
	 * For delete and restore, which the network service checks tokens for itself, after its rate limit.
	 *
	 * @throws LimitExceededException as {@link #require}, if no token could help this caller
	 */
	public Proof requireManager(Caller caller, String networkId, String token) {
		Ownership ownership = ownership(networkId).orElseThrow(() -> unknown(networkId));
		if (unasked(ownership)) {
			return Proof.TOKEN;
		}
		if (owns(caller, ownership)) {
			requireScope(caller, Caller.WRITE);
			return Proof.PRINCIPAL;
		}
		if (ownership.state() != Ownership.State.LEGACY) {
			require(caller, networkId, Need.MANAGE, token);
		}
		requireScope(caller, Caller.WRITE);
		return Proof.TOKEN;
	}

	private boolean allowed(Caller caller, String networkId, Ownership ownership, Need need, String token) {
		if (owns(caller, ownership)) {
			return true;
		}
		return switch (need) {
			// a script is never anybody's teacher: the first version gives tokens nothing of homework
			case LOOK -> allowed(caller, networkId, ownership, Need.READ, token)
					|| enabled && caller.kind() == Caller.Kind.USER && !caller.isToken()
							&& teachers.teaches(UUID.fromString(caller.principalId()), networkId);
			case READ -> ownership.state() == Ownership.State.LEGACY
					|| ownership.equals(Ownership.TOKEN_ONLY) && networks.holdsOwnerToken(networkId, token)
					|| grant(caller, networkId, ownership).isPresent();
			case EDIT, HISTORY -> ownership.state() == Ownership.State.LEGACY
					|| grant(caller, networkId, ownership).filter(g -> g.role() == LinkGrants.Role.EDITOR).isPresent();
			case MANAGE -> networks.isOperatorToken(token)
					|| ownership.state() == Ownership.State.LEGACY && networks.holdsOwnerToken(networkId, token);
		};
	}

	/**
	 * What a membership or a share link lets this caller do with somebody else's network, the most of the two; only a
	 * private one has any. While only the owner may edit (#3888), it is at most to view.
	 */
	private Optional<LinkGrants.Grant> grant(Caller caller, String networkId, Ownership ownership) {
		return given(caller, networkId, ownership).map(grant -> grant.role() == LinkGrants.Role.EDITOR
				&& networks.isOnlyOwnerEdits(networkId) ? grant.heldBack() : grant);
	}

	/** What the owner gave this caller. A membership comes first when both allow the same: it does not end by itself. */
	private Optional<LinkGrants.Grant> given(Caller caller, String networkId, Ownership ownership) {
		if (!enabled || ownership.state() != Ownership.State.PRIVATE || owns(caller, ownership)) {
			return Optional.empty();
		}
		Optional<LinkGrants.Grant> member = caller.kind() == Caller.Kind.USER
				? members.find(networkId, UUID.fromString(caller.principalId())) : Optional.empty();
		if (caller.holders().isEmpty() || member.filter(m -> m.role() == LinkGrants.Role.EDITOR).isPresent()) {
			return member;
		}
		Optional<LinkGrants.Grant> link = links.find(networkId, caller.holders());
		return member.isPresent() && link.filter(l -> l.role() == LinkGrants.Role.EDITOR).isEmpty() ? member : link;
	}

	/** How this caller has somebody else's network, by a membership or a share link; empty for its owner, and for no one else's. */
	public Optional<LinkGrants.Grant> sharedWith(Caller caller, String networkId) {
		return ownership(networkId).flatMap(ownership -> grant(caller, networkId, ownership));
	}

	/**
	 * Who this caller is on this network. Someone without an account who is there by a share link is that link's
	 * {@link Caller.Kind#LINK holder}, a guest too: the network is not theirs, so neither their name nor a guest's limits
	 * belong there. Everyone else is who they are.
	 */
	public Caller on(Caller caller, String networkId) {
		if (caller.kind() != Caller.Kind.GUEST && caller.kind() != Caller.Kind.ANONYMOUS) {
			return caller;
		}
		return sharedWith(caller, networkId).map(grant -> new Caller(Caller.Kind.LINK, grant.id(), "", caller.clientKey(),
				Set.of(), caller.holders())).orElse(caller);
	}

	/**
	 * For joining a network that a share link opened: any account but its owner's.
	 *
	 * @return the account's id
	 * @throws LimitExceededException as {@link #requireSharer}; {@link NetworkService#NOT_ALLOWED} for the owner too
	 */
	public UUID requireJoiner(Caller caller, String networkId) {
		require(caller, networkId, Need.READ, null);
		if (!enabled) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "this server has no accounts to join a network with", null);
		}
		requireNoToken(caller, "join a network");
		if (caller.kind() != Caller.Kind.USER) {
			throw new LimitExceededException(NetworkService.LOGIN_REQUIRED, "joining a network needs an account", "Sign in first.");
		}
		if (ownership(networkId).filter(ownership -> owns(caller, ownership)).isPresent()) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "this network is yours", null);
		}
		return UUID.fromString(caller.principalId());
	}

	/**
	 * For making, listing and revoking share links, and for the members: only the account that owns the network.
	 *
	 * @return the account's id
	 * @throws LimitExceededException as {@link #require}; {@link NetworkService#NOT_ALLOWED} on a server without accounts,
	 *                                and {@link NetworkService#LOGIN_REQUIRED} if nobody is signed in
	 */
	public UUID requireSharer(Caller caller, String networkId, String token) {
		return requireOwner(caller, networkId, token, "share a network", "sharing a network", "share it");
	}

	/**
	 * For giving a network as homework (#3892): only the account that owns it.
	 *
	 * @return the account's id
	 * @throws LimitExceededException as {@link #requireSharer}
	 */
	public UUID requireTeacher(Caller caller, String networkId, String token) {
		return requireOwner(caller, networkId, token, "give it as homework", "giving homework", "give it as homework");
	}

	/**
	 * For what an account has that is no network, such as its homework (#3892): a signed-in browser, never a script.
	 *
	 * @param doing what is asked for, as in "see or change homework"
	 * @return the account's id
	 * @throws LimitExceededException {@link NetworkService#LOGIN_REQUIRED} if nobody is signed in,
	 *                                {@link NetworkService#FORBIDDEN_ROLE} for an access token
	 */
	public UUID requireAccount(Caller caller, String doing) {
		requireNoToken(caller, doing);
		if (caller.kind() != Caller.Kind.USER) {
			throw new LimitExceededException(NetworkService.LOGIN_REQUIRED, "sign in to " + doing, null);
		}
		return UUID.fromString(caller.principalId());
	}

	/** For class mode (#3888): the same people as {@link #requireSharer}, told what they tried to do. */
	public UUID requireSwitcher(Caller caller, String networkId, String token) {
		return requireOwner(caller, networkId, token, "switch who may edit a network", "switching who may edit",
				"switch who may edit it");
	}

	/** The account that owns the network; the words say what it is needed for: "share a network", "sharing a network", "share it". */
	private UUID requireOwner(Caller caller, String networkId, String token, String what, String doing, String doIt) {
		require(caller, networkId, Need.READ, token);
		if (!enabled) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "this server has no accounts, so nobody can " + what, null);
		}
		requireNoToken(caller, what);
		if (caller.kind() != Caller.Kind.USER) {
			throw new LimitExceededException(NetworkService.LOGIN_REQUIRED, doing + " needs an account", "Sign in first.");
		}
		Ownership ownership = ownership(networkId).orElseThrow(() -> unknown(networkId));
		if (!owns(caller, ownership)) {
			throw new LimitExceededException(NetworkService.FORBIDDEN_ROLE, "only the owner of this network can " + doIt,
					ownership.needsToken() ? CLAIM_IT : "Ask its owner.");
		}
		if (networks.isDeleted(networkId)) {
			throw new LimitExceededException(NetworkService.DELETED_NETWORK, "network " + networkId + " was deleted",
					"Restore it first.");
		}
		return UUID.fromString(caller.principalId());
	}

	/** Whether the network is this account's or this guest's; the operator's token may do anything. */
	private static boolean owns(Caller caller, Ownership ownership) {
		return switch (caller.kind()) {
			case ADMIN -> true;
			case USER -> ownership.ownerUser() != null && ownership.ownerUser().toString().equals(caller.principalId());
			case GUEST -> ownership.ownerGuest() != null && ownership.ownerGuest().equals(caller.principalId());
			case ANONYMOUS, LINK -> false;
		};
	}

	/**
	 * Who a network this caller makes belongs to.
	 *
	 * @throws LimitExceededException with {@link NetworkService#LOGIN_REQUIRED} for a caller who may not make one
	 */
	public Ownership ownershipFor(Caller caller) {
		if (!enabled) {
			return Ownership.LEGACY;
		}
		requireScope(caller, Caller.WRITE);
		return switch (caller.kind()) {
			case USER -> Ownership.ofUser(UUID.fromString(caller.principalId()));
			case GUEST -> Ownership.ofGuest(caller.principalId());
			// the operator is not a user and owns nothing; whoever gets the owner token can read and later claim it
			case ADMIN -> Ownership.TOKEN_ONLY;
			case ANONYMOUS, LINK -> throw new LimitExceededException(NetworkService.LOGIN_REQUIRED,
					"creating or importing a network needs an account", "Sign in first.");
		};
	}

	/**
	 * Gives a network to the signed-in caller who holds its owner token: one from before accounts, or one no guest holds
	 * any more (ADR §3, "Claiming"). Its link alone is not enough: it grants access, not ownership. Claiming a network
	 * that is the caller's already does nothing, so a repeated request is harmless. After the grace period, claiming a
	 * legacy network that was deleted also restores it.
	 *
	 * @throws LimitExceededException as {@link #require}; {@link NetworkService#LOGIN_REQUIRED} if nobody is signed in,
	 *                                {@link NetworkService#NOT_OWNER} without the token, and
	 *                                {@link NetworkService#NOT_ALLOWED} on a server without accounts
	 */
	public void claim(Caller caller, String networkId, String token) {
		claim(caller, networkId, token, null);
	}

	/**
	 * As {@link #claim(Caller, String, String)}, also for a network this browser made as a guest before signing in (#1348).
	 *
	 * @param guest the guest principal of the browser's cookie, or null; the network needs no owner token if it is this guest's
	 */
	public void claim(Caller caller, String networkId, String token, String guest) {
		try {
			claimOnce(caller, networkId, token, guest);
		} catch (LimitExceededException e) {
			// Another claim may have come in between, and it also ended the token. If it was the caller's own (a double
			// click, a retry) the network is theirs, as asked; if somebody else's, it is hidden from them now
			boolean user = enabled && caller.kind() == Caller.Kind.USER;
			if (user && networks.ownership(networkId).filter(now -> owns(caller, now)).isPresent()) {
				return;
			}
			if (user && NetworkService.NOT_OWNER.equals(e.getCode()) && !may(caller, networkId, Need.READ, null)) {
				throw unknown(networkId);
			}
			throw e;
		}
	}

	/**
	 * Whether {@link #claim(Caller, String, String)} would give the caller this network for its owner token: false for one
	 * that is somebody's, the caller's own included.
	 */
	public boolean claimable(Caller caller, String networkId, String token) {
		Ownership stored = networks.ownership(networkId).orElse(null);
		return enabled && caller.kind() == Caller.Kind.USER && stored != null && stored.needsToken()
				&& networks.holdsOwnerToken(networkId, token) && (isOrphan(stored) || !networks.isDeleted(networkId));
	}

	private void claimOnce(Caller caller, String networkId, String token, String guest) {
		// read once, as stored: the claim below is only made if this is still so
		Ownership ownership = networks.ownership(networkId).orElseThrow(() -> unknown(networkId));
		boolean madeHere = enabled && caller.kind() == Caller.Kind.USER && guest != null && guest.equals(ownership.ownerGuest());
		if (!madeHere && !may(caller, networkId, Need.READ, token)) { // not require: a network that was cleaned up can be claimed
			throw unknown(networkId);
		}
		if (!enabled) {
			throw new LimitExceededException(NetworkService.NOT_ALLOWED, "this server has no accounts to claim a network for", null);
		}
		requireNoToken(caller, "claim a network");
		if (caller.kind() != Caller.Kind.USER) {
			throw new LimitExceededException(NetworkService.LOGIN_REQUIRED, "claiming a network needs an account", "Sign in first.");
		}
		if (owns(caller, ownership)) {
			return;
		}
		// never the operator's token: the operator is not a user, and owns nothing
		if (!madeHere && !networks.holdsOwnerToken(networkId, token)) {
			throw new LimitExceededException(NetworkService.NOT_OWNER, "only whoever made this network may claim it",
					"Claim it from the browser that made it, or save a copy.");
		}
		// after the grace period the clean-up may have deleted it, and claiming is the only way back for its maker
		boolean evenDeleted = isOrphan(ownership);
		if (!evenDeleted && networks.isDeleted(networkId)) {
			throw new LimitExceededException(NetworkService.DELETED_NETWORK, "network " + networkId + " was deleted",
					"Restore it first.");
		}
		// what the ownership was when it was checked: private to somebody else never gets here, since READ refused it
		if (!networks.claim(networkId, ownership, UUID.fromString(caller.principalId()), evenDeleted)) {
			throw unknown(networkId); // another claim was faster
		}
	}

	/**
	 * The author this caller's edits are logged under. With sign-in on it is always the server's to say (ADR §2), so
	 * nobody can write, or replay an edit, in someone else's name.
	 *
	 * @param anonymous the author for a caller nobody has identified, and for everyone with {@code auth.mode=off}
	 */
	public String author(Caller caller, String anonymous) {
		if (!enabled) {
			return anonymous;
		}
		String id = caller.principalId();
		return switch (caller.kind()) {
			case USER -> Ownership.authorOf(UUID.fromString(id));
			case GUEST -> "guest:" + id.substring(0, Math.min(16, id.length()));
			case LINK -> "link:" + id;
			case ADMIN -> Ownership.OPERATOR;
			case ANONYMOUS -> anonymous;
		};
	}

	/** What an action needs: {@link Need#MANAGE} to rename, alone or inside a batch, else {@link Need#EDIT}. */
	public static Need needOf(String action, JSONObject args) {
		if (OpLog.RENAME.equals(action)) {
			return Need.MANAGE;
		}
		JSONArray calls = "batch".equals(action) && args != null ? args.optJSONArray("actions") : null;
		for (int i = 0; calls != null && i < calls.length(); i++) {
			JSONObject call = calls.optJSONObject(i);
			if (call != null && needOf(call.optString("action", null), call.optJSONObject("args")) == Need.MANAGE) {
				return Need.MANAGE;
			}
		}
		return Need.EDIT;
	}

	/** The caller a request or a WebSocket was resolved to, from its {@code CallerFilter.ATTRIBUTE}; anonymous if none. */
	public static Caller callerOf(Object attribute) {
		return Optional.ofNullable(attribute).filter(Caller.class::isInstance).map(Caller.class::cast)
				.orElseGet(() -> Caller.anonymous(""));
	}

	private static LimitExceededException unknown(String networkId) {
		return new LimitExceededException(NetworkService.UNKNOWN_NETWORK, "no network " + networkId, "Check the id.");
	}
}
