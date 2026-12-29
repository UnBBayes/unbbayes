package unbbayes.web.access;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import unbbayes.web.CoreSetup;
import unbbayes.web.access.Authorizer.Need;
import unbbayes.web.auth.AuthProperties;
import unbbayes.web.auth.Caller;
import unbbayes.web.auth.Caller.Kind;
import unbbayes.web.network.InMemoryOpLog;
import unbbayes.web.network.LimitExceededException;
import unbbayes.web.network.NetworkService;
import unbbayes.web.network.Ownership;

/** The access table of the login ADR (docs/design/web-login.md §5, #1349), row by row. */
class AuthorizerTest {

	private static final String ANA = "11111111-1111-1111-1111-111111111111";
	private static final Caller OWNER = caller(Kind.USER, ANA);
	private static final Caller OTHER = caller(Kind.USER, "22222222-2222-2222-2222-222222222222");
	private static final Caller GUEST = caller(Kind.GUEST, "0123456789abcdef0123456789abcdef");
	private static final Caller OTHER_GUEST = caller(Kind.GUEST, "ffff456789abcdef0123456789abcdef");
	private static final Caller NOBODY = Caller.anonymous("192.0.2.1");
	/** A share link's holder: no rights before share links exist, even with an account's id. */
	private static final Caller LINK = caller(Kind.LINK, ANA);
	private static final Caller OPERATOR = caller(Kind.ADMIN, "");

	/** What happens once, just before an owner token is next looked up; null for nothing. */
	private Runnable beforeToken;
	private final NetworkService networks = new NetworkService(new InMemoryOpLog() {
		@Override
		public Optional<String> ownerHash(String networkId) {
			Runnable now = beforeToken;
			beforeToken = null;
			if (now != null) {
				now.run();
			}
			return super.ownerHash(networkId);
		}
	}, new CoreSetup(), 64);
	private final Authorizer on = authorizer("on");

	private Authorizer authorizer(String mode) {
		return new Authorizer(new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", mode)), networks);
	}

	private static Caller caller(Kind kind, String principal) {
		return new Caller(kind, principal, "", "192.0.2.1", Set.of());
	}

	/** A member has the network without a link; with both, the most of the two counts, and the membership if they are equal. */
	@Test
	void aMemberMayDoWhatTheirRoleSaysAndALinkCanOnlyAddToIt() {
		var auth = new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", "on"));
		String own = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		String guests = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		Caller linked = new Caller(OTHER.kind(), OTHER.principalId(), "", OTHER.clientKey(), Set.of(), Set.of("holder"));
		Caller script = new Caller(OTHER.kind(), OTHER.principalId(), "", OTHER.clientKey(), Set.of(Caller.READ));
		for (LinkGrants.Role member : LinkGrants.Role.values()) {
			for (LinkGrants.Role link : LinkGrants.Role.values()) {
				Authorizer shared = new Authorizer(auth, networks,
						(network, holders) -> Optional.of(new LinkGrants.Grant("g1", link, Instant.MAX, new LinkGrants.Owner("Ana", List.of("google")))),
						(network, user) -> user.toString().equals(OTHER.principalId())
								? Optional.of(new LinkGrants.Grant("", member, null, new LinkGrants.Owner("Ana", List.of("google")), true)) : Optional.empty());
				boolean edits = member == LinkGrants.Role.EDITOR;
				assertEquals("ok", ask(shared, OTHER, own, Need.READ, null));
				assertEquals(edits ? "ok" : "forbidden_role", ask(shared, OTHER, own, Need.EDIT, null));
				assertEquals("forbidden_role", ask(shared, OTHER, own, Need.MANAGE, null));
				assertEquals("ok", ask(shared, script, own, Need.READ, null), "their token too");
				assertEquals("forbidden_role", ask(shared, script, own, Need.EDIT, null), "but no more than its scope");
				for (Caller who : new Caller[] { OTHER, script }) {
					assertEquals(edits ? "ok" : "forbidden_role", ask(shared, who, own, Need.HISTORY, null), "earlier versions, scope read");
				}
				assertEquals("unknown_network", ask(shared, OTHER, guests, Need.READ, null), "a guest's network has no members");

				LinkGrants.Grant both = shared.sharedWith(linked, own).orElseThrow();
				assertEquals(edits || link == LinkGrants.Role.EDITOR ? LinkGrants.Role.EDITOR : LinkGrants.Role.VIEWER, both.role());
				assertEquals(edits || link == LinkGrants.Role.VIEWER, both.member());
				assertTrue(shared.sharedWith(OWNER, own).isEmpty());
				assertEquals("unknown_network", ask(shared, NOBODY, own, Need.READ, null));
			}
		}
	}

	/** Each role a share link can give, to an account, a guest and a visitor alike, on private networks only. */
	@Test
	void aShareLinkAddsToWhatItsHolderMayDo() {
		var auth = new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", "on"));
		String own = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		String guests = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		for (LinkGrants.Role role : LinkGrants.Role.values()) {
			Authorizer shared = new Authorizer(auth, networks, (network, holders) -> holders.contains("holder")
					? Optional.of(new LinkGrants.Grant("g1", role, Instant.MAX, new LinkGrants.Owner("Ana", List.of("google")))) : Optional.empty(), (network, user) -> Optional.empty());
			for (Caller who : new Caller[] { OTHER, GUEST, NOBODY }) {
				Caller holder = new Caller(who.kind(), who.principalId(), "", who.clientKey(), Set.of(), Set.of("holder"));
				assertEquals("ok", ask(shared, holder, own, Need.READ, null));
				assertEquals(role == LinkGrants.Role.EDITOR ? "ok" : "forbidden_role", ask(shared, holder, own, Need.EDIT, null));
				assertEquals(role == LinkGrants.Role.EDITOR ? "ok" : "forbidden_role", ask(shared, holder, own, Need.HISTORY, null));
				assertEquals("forbidden_role", ask(shared, holder, own, Need.MANAGE, null));
				assertEquals(who == OTHER ? "user:" + OTHER.principalId() : "link:g1",
						shared.author(shared.on(holder, own), "anonymous"));
				assertEquals("unknown_network", ask(shared, who, own, Need.READ, null), "without having opened it");
				assertEquals(who == GUEST ? "ok" : "unknown_network", ask(shared, holder, guests, Need.READ, null));
				assertEquals(holder, shared.on(holder, guests), "no link opens a guest's network");
			}
			assertTrue(shared.sharedWith(OWNER, own).isEmpty());
		}
	}

	@AfterEach
	void shutDown() {
		networks.shutdown();
	}

	/** "ok", or the code of the refusal. */
	private String ask(Authorizer authorizer, Caller caller, String id, Need need, String token) {
		try {
			authorizer.require(caller, id, need, token);
			assertTrue(authorizer.may(caller, id, need, token));
			return "ok";
		} catch (LimitExceededException e) {
			assertTrue(!authorizer.may(caller, id, need, token));
			return e.getCode();
		}
	}

	private void check(String id, Caller caller, String token, String read, String edit, String manage) {
		// earlier versions (#3885) are for whoever may edit; for someone who can only read, no sign-in would change that
		check(id, caller, token, read, List.of("login_required", "not_owner").contains(edit) ? "forbidden_role" : edit, edit, manage);
	}

	private void check(String id, Caller caller, String token, String read, String history, String edit, String manage) {
		assertEquals(read, ask(on, caller, id, Need.READ, token), "read " + caller.kind());
		assertEquals(edit, ask(on, caller, id, Need.EDIT, token), "edit " + caller.kind());
		assertEquals(manage, ask(on, caller, id, Need.MANAGE, token), "manage " + caller.kind());
		assertEquals(history, ask(on, caller, id, Need.HISTORY, token), "earlier versions " + caller.kind());
	}

	@Test
	void aPrivateNetworkIsItsAccountsAlone() {
		String id = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		String token = networks.issueOwnerToken(id);
		check(id, OWNER, null, "ok", "ok", "ok");
		check(id, OPERATOR, null, "ok", "ok", "ok");
		for (Caller stranger : new Caller[] { OTHER, GUEST, NOBODY, LINK, caller(Kind.GUEST, ANA) }) {
			// not even with a token from before the network had an owner
			check(id, stranger, token, "unknown_network", "unknown_network", "unknown_network");
		}
	}

	@Test
	void aGuestsNetworkIsThatGuestsAlone() {
		String id = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		String token = networks.issueOwnerToken(id);
		check(id, GUEST, null, "ok", "ok", "ok");
		for (Caller stranger : new Caller[] { OTHER_GUEST, OWNER, NOBODY, LINK, caller(Kind.USER, GUEST.principalId()) }) {
			check(id, stranger, token, "unknown_network", "unknown_network", "unknown_network");
		}
	}

	@Test
	void aLegacyNetworkIsOpenToAnyoneWithItsIdButOnlyItsMakerManagesIt() {
		String id = networks.create();
		String token = networks.issueOwnerToken(id);
		String elses = networks.issueOwnerToken(networks.create());
		for (Caller anyone : new Caller[] { OWNER, GUEST, NOBODY, LINK }) {
			check(id, anyone, null, "ok", "ok", "not_owner");
			check(id, anyone, elses, "ok", "ok", "not_owner");
			check(id, anyone, token, "ok", "ok", "ok");
		}
	}

	@Test
	void aNetworkWithNoPrincipalIsReadOnlyByItsTokenHolder() {
		String id = networks.create(null, Ownership.TOKEN_ONLY);
		String token = networks.issueOwnerToken(id);
		check(id, OWNER, null, "unknown_network", "unknown_network", "unknown_network");
		check(id, NOBODY, "wrong", "unknown_network", "unknown_network", "unknown_network");
		check(id, NOBODY, token, "ok", "login_required", "login_required");
		check(id, OWNER, token, "ok", "forbidden_role", "forbidden_role");
		// a guest or account with an empty id is nobody's owner
		check(id, caller(Kind.GUEST, ""), null, "unknown_network", "unknown_network", "unknown_network");
	}

	@Test
	void aMissingNetworkAndAHiddenOneGetTheSameAnswer() {
		String hidden = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		String missing = UUID.randomUUID().toString();
		LimitExceededException a = assertThrows(LimitExceededException.class, () -> on.require(OTHER, hidden, Need.READ, null));
		LimitExceededException b = assertThrows(LimitExceededException.class, () -> on.require(OTHER, missing, Need.READ, null));
		assertEquals(a.getCode(), b.getCode());
		assertEquals(a.getMessage().replace(hidden, "X"), b.getMessage().replace(missing, "X"));
		assertEquals(a.getHint(), b.getHint());
		assertThrows(LimitExceededException.class, () -> on.require(OTHER, null, Need.READ, null));
		// deleting it does not give it away either
		networks.deleteAsOwner(hidden, null);
		assertEquals("unknown_network", ask(on, OTHER, hidden, Need.READ, null));
		assertEquals("ok", ask(on, OWNER, hidden, Need.READ, null));
	}

	@Test
	void theOperatorsTokenManagesAnyNetworkButDoesNotOpenIt() {
		networks.setAdminToken("operator-secret");
		String id = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		check(id, NOBODY, "operator-secret", "unknown_network", "unknown_network", "ok");
		assertEquals(Authorizer.Proof.TOKEN, on.requireManager(NOBODY, id, "operator-secret"));
	}

	private static String code(org.junit.jupiter.api.function.Executable refused) {
		return assertThrows(LimitExceededException.class, refused).getCode();
	}

	/** The scopes of an access token (#1352) take away from what its account may do, and never add. */
	@Test
	void aTokenDoesWhatItsAccountMayAndItsScopesCover() {
		String own = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		String others = networks.create(null, Ownership.ofUser(UUID.fromString(OTHER.principalId())));
		String legacy = networks.create();
		String token = networks.issueOwnerToken(legacy);
		Caller read = new Caller(Kind.USER, ANA, "", "a", Set.of("read"));
		Caller write = new Caller(Kind.USER, ANA, "", "a", Set.of("write"));
		Caller mcp = new Caller(Kind.USER, ANA, "", "a", Set.of("mcp"));

		// its account may edit, and reading an earlier version changes nothing
		check(own, read, null, "ok", "ok", "forbidden_role", "forbidden_role");
		check(own, write, null, "ok", "ok", "ok");
		check(own, mcp, null, "forbidden_role", "forbidden_role", "forbidden_role");
		// a visitor without any token may edit this one, but whoever made the token wanted it to change nothing
		check(legacy, read, token, "ok", "ok", "forbidden_role", "forbidden_role");
		check(legacy, write, token, "ok", "ok", "ok");
		for (Caller any : new Caller[] { read, write, mcp }) {
			check(others, any, null, "unknown_network", "unknown_network", "unknown_network");
			assertEquals("forbidden_role", code(() -> on.requireSharer(any, own, null)));
			assertEquals(any == mcp ? "unknown_network" : "forbidden_role", claim(on, any, legacy, token));
		}
		assertEquals("forbidden_role", code(() -> on.requireManager(read, own, null)));
		assertEquals("forbidden_role", code(() -> on.requireManager(read, legacy, token)));
		assertEquals("unknown_network", code(() -> on.requireManager(read, others, null)));
		assertEquals(Authorizer.Proof.PRINCIPAL, on.requireManager(write, own, null));
		assertEquals("forbidden_role", code(() -> on.ownershipFor(read)));
		assertEquals(Ownership.ofUser(UUID.fromString(ANA)), on.ownershipFor(write));
		assertEquals("user:" + ANA, on.author(write, "rest"));
	}

	@Test
	void anOwnerNeedsNoTokenToDeleteAndNobodyElseGetsThatFar() {
		String mine = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		assertEquals(Authorizer.Proof.PRINCIPAL, on.requireManager(OWNER, mine, null));
		assertThrows(LimitExceededException.class, () -> on.requireManager(OTHER, mine, null));
		// a legacy network's token is the service's to check, after its rate limit
		assertEquals(Authorizer.Proof.TOKEN, on.requireManager(OWNER, networks.create(), null));
	}

	/** "ok", or the code of the refusal. */
	private String claim(Authorizer authorizer, Caller caller, String id, String token) {
		try {
			authorizer.claim(caller, id, token);
			return "ok";
		} catch (LimitExceededException e) {
			return e.getCode();
		}
	}

	@Test
	void onlyASignedInTokenHolderClaimsANetwork() {
		networks.setAdminToken("operator-secret");
		for (Ownership from : new Ownership[] { Ownership.LEGACY, Ownership.TOKEN_ONLY }) {
			boolean legacy = from == Ownership.LEGACY;
			String id = networks.create(null, from);
			String token = networks.issueOwnerToken(id);
			// the link alone does not make it theirs, nor does another network's token or the operator's
			for (String wrong : new String[] { null, "", "wrong", "operator-secret" }) {
				assertEquals(legacy ? "not_owner" : "unknown_network", claim(on, OWNER, id, wrong));
			}
			assertEquals("login_required", claim(on, NOBODY, id, token));
			assertEquals("login_required", claim(on, GUEST, id, token));
			assertEquals(from, networks.ownership(id).orElseThrow());

			assertEquals("ok", claim(on, OWNER, id, token));
			assertEquals(Ownership.ofUser(UUID.fromString(ANA)), networks.ownership(id).orElseThrow());
			assertEquals("ok", claim(on, OWNER, id, token), "again does nothing");
			assertEquals("unknown_network", claim(on, OTHER, id, token), "it is taken, and hidden");
			check(id, NOBODY, token, "unknown_network", "unknown_network", "unknown_network");
		}
	}

	/** The other claim lands after this one read whose the network is, and before it looks at the token, which is gone then. */
	@Test
	void ofTwoClaimsAtOnceTheSameAccountsBothSucceedAndAStrangersFails() {
		for (Ownership from : new Ownership[] { Ownership.LEGACY, Ownership.TOKEN_ONLY }) {
			for (Caller winner : new Caller[] { OWNER, OTHER }) {
				String id = networks.create(null, from);
				String token = networks.issueOwnerToken(id);
				beforeToken = () -> assertEquals("ok", claim(on, winner, id, token));
				assertEquals(winner == OWNER ? "ok" : "unknown_network", claim(on, OWNER, id, token), from + " " + winner);
				assertEquals(Ownership.ofUser(UUID.fromString(winner.principalId())), networks.ownership(id).orElseThrow());
			}
		}
	}

	private static final Instant GRACE_END = Instant.parse("2030-01-31T00:00:00Z");

	/** With a date for the end of the grace period, at this time. */
	private Authorizer at(String mode, Instant now) {
		Authorizer ret = new Authorizer(new AuthProperties(new MockEnvironment().withProperty("unbbayes.web.auth.mode", mode)
				.withProperty("unbbayes.web.auth.legacy-grace-end", GRACE_END.toString())), networks);
		ret.setClock(() -> now);
		return ret;
	}

	@Test
	void aLegacyNetworkOpensByItsLinkUntilTheGracePeriodEnds() {
		String id = networks.create();
		String token = networks.issueOwnerToken(id);
		String own = networks.create(null, Ownership.ofUser(UUID.fromString(ANA)));
		Authorizer before = at("on", GRACE_END.minusMillis(1));
		assertEquals("ok", ask(before, NOBODY, id, Need.EDIT, null));
		assertEquals(Optional.of(GRACE_END), before.linkEnds(id));
		assertEquals(Optional.empty(), before.linkEnds(own));
		assertEquals(Optional.empty(), before.linkEnds("no-such-network"));
		assertEquals(Optional.empty(), on.linkEnds(id), "no date is set");
		assertTrue(before.opensAsLegacy(id));
		assertTrue(on.opensAsLegacy(id), "without a date too");
		assertFalse(before.opensAsLegacy(own));
		assertFalse(before.opensAsLegacy("no-such-network"));
		assertFalse(at("off", GRACE_END.minusMillis(1)).opensAsLegacy(id), "without accounts every network is like that");

		Authorizer after = at("on", GRACE_END);
		assertEquals(Optional.empty(), after.linkEnds(id));
		assertFalse(after.opensAsLegacy(id));
		for (Need need : Need.values()) {
			for (Caller anyone : new Caller[] { NOBODY, OWNER, GUEST, LINK }) {
				assertEquals("unknown_network", ask(after, anyone, id, need, null), need + " " + anyone.kind());
				assertEquals("unknown_network", ask(after, anyone, id, need, "wrong"), need + " " + anyone.kind());
			}
			assertEquals("ok", ask(after, OPERATOR, id, need, null));
		}
		// its maker reads it, and does the rest once it is theirs
		assertEquals("ok", ask(after, NOBODY, id, Need.READ, token));
		assertEquals("login_required", ask(after, NOBODY, id, Need.EDIT, token));
		assertEquals("forbidden_role", ask(after, OWNER, id, Need.MANAGE, token));
		assertThrows(LimitExceededException.class, () -> after.requireManager(NOBODY, id, null));
		assertEquals(Authorizer.CLAIM_IT,
				assertThrows(LimitExceededException.class, () -> after.requireManager(OWNER, id, token)).getHint());
		assertEquals("ok", ask(after, OWNER, own, Need.MANAGE, null));

		// nothing was converted: a later date, or sign-in off, opens it again
		assertEquals("ok", ask(on, NOBODY, id, Need.EDIT, null));
		assertEquals("ok", ask(at("off", GRACE_END), NOBODY, id, Need.EDIT, null));
	}

	@Test
	void afterTheGracePeriodTheTokenHolderClaimsANetworkEvenDeletedUntilThePurge() {
		Authorizer after = at("on", GRACE_END.plusSeconds(1));
		for (boolean deleted : new boolean[] { false, true }) {
			String id = networks.create();
			String token = networks.issueOwnerToken(id);
			if (deleted) {
				networks.delete(id);
			}
			assertEquals("unknown_network", claim(after, OWNER, id, null));
			assertEquals("login_required", claim(after, NOBODY, id, token));
			assertEquals("ok", claim(after, OWNER, id, token));
			assertTrue(networks.exists(id), "live, also if it had been deleted");
			assertEquals(Ownership.ofUser(UUID.fromString(ANA)), networks.ownership(id).orElseThrow());
			assertEquals("ok", claim(after, OWNER, id, token), "again does nothing");
			assertEquals("unknown_network", claim(after, OTHER, id, token));
		}
		// one made over MCP is no legacy network: whoever deleted it meant to
		String agents = networks.create(null, Ownership.TOKEN_ONLY);
		String token = networks.issueOwnerToken(agents);
		networks.delete(agents);
		assertEquals("deleted_network", claim(after, OWNER, agents, token));
		networks.setRetention(java.time.Duration.ZERO);
		String purged = networks.create();
		String purgedToken = networks.issueOwnerToken(purged);
		networks.delete(purged);
		assertEquals("unknown_network", claim(after, OWNER, purged, purgedToken));
	}

	@Test
	void someNetworksCannotBeClaimed() {
		String guests = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		assertEquals("unknown_network", claim(on, OWNER, guests, networks.issueOwnerToken(guests)));
		assertEquals("unknown_network", claim(on, OWNER, UUID.randomUUID().toString(), "x"));
		String deleted = networks.create();
		String token = networks.issueOwnerToken(deleted);
		networks.delete(deleted, null, token);
		assertEquals("deleted_network", claim(on, OWNER, deleted, token));
		String plain = networks.create();
		assertEquals("not_allowed", claim(authorizer("off"), NOBODY, plain, networks.issueOwnerToken(plain)));
	}

	/** A guest who signs in takes along what their browser made (#1348), and nobody else's. */
	@Test
	void theSameBrowsersGuestNetworksCanBeClaimedWithoutAToken() {
		String id = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		for (String other : new String[] { null, "", "another-guest" }) {
			assertEquals("unknown_network", claimAsGuest(OWNER, id, other));
		}
		assertEquals("unknown_network", claimAsGuest(NOBODY, id, GUEST.principalId()), "the cookie alone is not an account");
		assertEquals("login_required", claimAsGuest(GUEST, id, GUEST.principalId()));
		assertEquals("ok", claimAsGuest(OWNER, id, GUEST.principalId()));
		assertEquals(Ownership.ofUser(UUID.fromString(ANA)), networks.ownership(id).orElseThrow());
		assertEquals("ok", claimAsGuest(OWNER, id, GUEST.principalId()), "again does nothing");
		assertEquals("unknown_network", claimAsGuest(OTHER, id, GUEST.principalId()), "it is taken, and hidden");

		// the cookie opens nothing but the guest's own networks
		String others = networks.create(null, Ownership.ofUser(UUID.randomUUID()));
		assertEquals("unknown_network", claimAsGuest(OWNER, others, GUEST.principalId()));
		String legacy = networks.create();
		assertEquals("not_owner", claimAsGuest(OWNER, legacy, GUEST.principalId()));
		String deleted = networks.create(null, Ownership.ofGuest(GUEST.principalId()));
		networks.delete(deleted);
		assertEquals("deleted_network", claimAsGuest(OWNER, deleted, GUEST.principalId()));
	}

	private String claimAsGuest(Caller caller, String id, String guest) {
		try {
			on.claim(caller, id, null, guest);
			return "ok";
		} catch (LimitExceededException e) {
			return e.getCode();
		}
	}

	@Test
	void claimableIsWhatClaimingWithTheTokenWouldGive() {
		Authorizer before = at("on", GRACE_END.minusMillis(1));
		Authorizer after = at("on", GRACE_END);
		for (Ownership from : new Ownership[] { Ownership.LEGACY, Ownership.TOKEN_ONLY }) {
			String id = networks.create(null, from);
			String token = networks.issueOwnerToken(id);
			assertTrue(before.claimable(OWNER, id, token));
			assertFalse(before.claimable(OWNER, id, "wrong"));
			assertFalse(before.claimable(OWNER, id, null));
			assertFalse(before.claimable(GUEST, id, token));
			networks.delete(id);
			assertFalse(before.claimable(OWNER, id, token), "deleted");
			assertEquals(from == Ownership.LEGACY, after.claimable(OWNER, id, token), "a claim brings back what the clean-up deleted");
		}
		String mine = networks.create();
		String token = networks.issueOwnerToken(mine);
		assertEquals("ok", claim(on, OWNER, mine, token));
		assertFalse(on.claimable(OWNER, mine, token), "theirs already");
		assertFalse(on.claimable(OWNER, "no-such-network", token));
	}

	@Test
	void whoANewNetworkBelongsToAndWhoItsEditsAreLoggedAs() {
		assertEquals(Ownership.ofUser(UUID.fromString(ANA)), on.ownershipFor(OWNER));
		assertEquals(Ownership.ofGuest(GUEST.principalId()), on.ownershipFor(GUEST));
		assertEquals(Ownership.TOKEN_ONLY, on.ownershipFor(OPERATOR));
		for (Caller caller : new Caller[] { NOBODY, LINK }) {
			assertEquals("login_required",
					assertThrows(LimitExceededException.class, () -> on.ownershipFor(caller)).getCode());
		}
		assertEquals("user:" + ANA, on.author(OWNER, "rest"));
		assertEquals("guest:0123456789abcdef", on.author(GUEST, "rest"));
		assertEquals("admin", on.author(OPERATOR, "mcp-agent"));
		assertEquals("rest", on.author(NOBODY, "rest"));
	}

	@Test
	void withSignInOffNothingIsAskedAboutALegacyNetwork() {
		Authorizer off = authorizer("off");
		for (Need need : Need.values()) {
			assertEquals("ok", ask(off, NOBODY, networks.create(), need, null));
			assertEquals("unknown_network", ask(off, NOBODY, "no-such-network", need, null));
		}
		assertEquals(Ownership.LEGACY, off.ownershipFor(NOBODY));
		assertEquals("mcp-agent", off.author(OPERATOR, "mcp-agent"));
		assertEquals(Authorizer.Proof.TOKEN, off.requireManager(NOBODY, networks.create(), null));
	}

	/** Turning sign-in off, for example because it has a fault, must not open what was made with it on (#2968). */
	@Test
	void withSignInOffAnOwnedNetworkKeepsItsRule() {
		Authorizer off = authorizer("off");
		for (Ownership owned : new Ownership[] { Ownership.ofUser(UUID.fromString(ANA)),
				Ownership.ofGuest(GUEST.principalId()) }) {
			String id = networks.create(null, owned);
			String token = networks.issueOwnerToken(id);
			for (Need need : Need.values()) {
				assertEquals("unknown_network", ask(off, NOBODY, id, need, null), owned.state() + " " + need);
				assertEquals("unknown_network", ask(off, NOBODY, id, need, token), owned.state() + " " + need);
				assertEquals("ok", ask(off, OPERATOR, id, need, null), owned.state() + " " + need);
			}
			assertEquals("unknown_network",
					assertThrows(LimitExceededException.class, () -> off.requireManager(NOBODY, id, token)).getCode());
		}
		String agents = networks.create(null, Ownership.TOKEN_ONLY);
		String token = networks.issueOwnerToken(agents);
		assertEquals("ok", ask(off, NOBODY, agents, Need.READ, token));
		// not login_required: there is no way to sign in
		assertEquals("forbidden_role", ask(off, NOBODY, agents, Need.EDIT, token));
		assertEquals("unknown_network", ask(off, NOBODY, agents, Need.READ, null));
	}

	@Test
	void aRenameIsManagingEvenInsideABatch() {
		assertEquals(Need.EDIT, Authorizer.needOf("add_node", new JSONObject()));
		assertEquals(Need.EDIT, Authorizer.needOf(null, null));
		assertEquals(Need.MANAGE, Authorizer.needOf("rename_network", null));
		assertEquals(Need.EDIT, Authorizer.needOf("batch", new JSONObject("{'actions':[{'action':'add_node'}, 7]}")));
		assertEquals(Need.MANAGE,
				Authorizer.needOf("batch", new JSONObject("{'actions':[{'action':'add_node'},{'action':'rename_network'}]}")));
	}
}
