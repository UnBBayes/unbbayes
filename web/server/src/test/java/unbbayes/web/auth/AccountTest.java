package unbbayes.web.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.http.HttpResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.stream.StreamSupport;

import org.json.JSONObject;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.PayloadApplicationEvent;
import org.springframework.jdbc.core.JdbcTemplate;

import com.zaxxer.hikari.HikariDataSource;

import unbbayes.web.auth.MockProvider.Person;

/**
 * The account of a signed-in person over HTTP (#1347, login ADR docs/design/web-login.md §1): linking and unlinking
 * providers, the display name, and signing out everywhere. Needs Docker, for PostgreSQL.
 */
class AccountTest {

	private static final SignInServer SERVER = SignInServer.get();
	private static final MockProvider PROVIDER = SERVER.provider;
	private static final String BACK = SignInServer.BASE_URL + "/account?signin=";

	private final JdbcTemplate jdbc = SERVER.context.getBean(JdbcTemplate.class);
	private final List<SignedOut> signedOut = new CopyOnWriteArrayList<>();
	private final ApplicationListener<ApplicationEvent> listener = event -> {
		if (event instanceof PayloadApplicationEvent<?> e && e.getPayload() instanceof SignedOut s) {
			signedOut.add(s);
		}
	};

	@BeforeEach
	void listen() {
		SERVER.context.addApplicationListener(listener);
		PROVIDER.deny = false;
	}

	@AfterEach
	void stopListening() {
		SERVER.context.removeApplicationListener(listener);
	}

	/** Someone nobody has seen before; the id suits both providers. */
	private static Person someone(String name) {
		return new Person("" + (2_000_000 + TestBrowser.NEXT.getAndIncrement()), name, "login", null);
	}

	private static TestBrowser signedIn(Person person, String provider) throws Exception {
		PROVIDER.person = person;
		TestBrowser browser = new TestBrowser();
		assertTrue(browser.signIn(provider, "/").contains("signin=done"));
		return browser;
	}

	/** Links {@code provider} as {@code person}; returns where the browser ends up. */
	private static String link(TestBrowser browser, Person person, String provider) throws Exception {
		PROVIDER.person = person;
		return browser.callback(TestBrowser.atProvider(browser.startLink(provider)));
	}

	private static List<String> linked(TestBrowser browser) throws Exception {
		return StreamSupport.stream(browser.account().getJSONArray("identities").spliterator(), false)
				.map(i -> ((JSONObject) i).getString("provider")).sorted().toList();
	}

	private static String code(HttpResponse<String> response, int status) {
		assertEquals(status, response.statusCode(), response.body());
		return new JSONObject(response.body()).getString("code");
	}

	private String userOf(Person person, String provider) {
		return jdbc.queryForObject("select user_id::text from identities where provider = ? and subject = ?", String.class,
				provider, person.subject());
	}

	@Test
	void aLinkedProviderOpensTheSameAccount() throws Exception {
		Person ana = someone("Ana");
		TestBrowser browser = signedIn(ana, "mock");
		String session = browser.session();
		Person anaOnGitHub = someone("ana-gh");
		assertEquals(BACK + "linked&provider=github", link(browser, anaOnGitHub, "github"));
		assertEquals(List.of("github", "mock"), linked(browser));
		assertEquals(session, browser.session(), "linking is not a new sign-in");
		assertEquals("mock", browser.account().getString("provider"));
		// the page never gets the provider's id for the person
		assertFalse(browser.account().toString().contains(anaOnGitHub.subject()));

		assertEquals("Ana", signedIn(anaOnGitHub, "github").account().getString("displayName"));
		assertEquals(userOf(ana, "mock"), userOf(anaOnGitHub, "github"));
		// doing it again changes nothing
		assertEquals(BACK + "linked&provider=github", link(browser, anaOnGitHub, "github"));
		// and a second GitHub account does not replace the first
		assertEquals(BACK + "link-exists&provider=github", link(browser, someone("other"), "github"));
		assertEquals(List.of("github", "mock"), linked(browser));
	}

	/** The database refuses the row: the person is still signed in, so the page must not say that signing in failed. */
	@Test
	void aLinkThatCannotBeStoredSaysSoAndChangesNothing() throws Exception {
		TestBrowser browser = signedIn(someone("Ana"), "mock");
		Person refused = someone("refused");
		jdbc.execute("alter table identities add constraint test_refuses check (subject <> '" + refused.subject() + "')");
		try {
			assertEquals(BACK + "link-error&provider=github", link(browser, refused, "github"));
		} finally {
			jdbc.execute("alter table identities drop constraint test_refuses");
		}
		assertEquals(List.of("mock"), linked(browser));
	}

	@Test
	void anIdentityOfAnotherAccountIsNeverTakenOver() throws Exception {
		Person bob = someone("Bob");
		signedIn(bob, "github");
		String bobs = userOf(bob, "github");
		TestBrowser ana = signedIn(someone("Ana"), "mock");
		assertEquals(BACK + "link-taken&provider=github", link(ana, bob, "github"));
		assertEquals(List.of("mock"), linked(ana));
		assertEquals(bobs, userOf(bob, "github"));
	}

	/** The attack: get your own provider identity attached to someone else's account, and sign in to it later. */
	@Test
	void aLinkCannotBeForcedOnSomeoneElse() throws Exception {
		TestBrowser victim = signedIn(someone("Victim"), "mock");
		// a forged form has no token
		assertEquals(403, victim.send("POST", "/account/link/github", "returnTo=/account").statusCode());
		assertEquals(405, victim.send("GET", "/account/link/github", null).statusCode());

		// the attacker's own callback address, opened by the victim
		TestBrowser attacker = signedIn(someone("Attacker"), "mock");
		Person attackerOnGitHub = someone("attacker-gh");
		PROVIDER.person = attackerOnGitHub;
		String callback = TestBrowser.atProvider(attacker.startLink("github"));
		assertTrue(victim.callback(callback).contains("signin=failed"));
		assertEquals(List.of("mock"), linked(victim));
		assertTrue(jdbc.queryForList("select 1 from identities where subject = ?", attackerOnGitHub.subject()).isEmpty());
	}

	/** The account changed between leaving for the provider and coming back. */
	@Test
	void aLinkIsOnlyForTheAccountThatAskedForIt() throws Exception {
		TestBrowser browser = signedIn(someone("Ana"), "mock");
		Person gitHub = someone("ana-gh");
		PROVIDER.person = gitHub;
		String callback = TestBrowser.atProvider(browser.startLink("github"));
		assertEquals(204, browser.script("POST", "/auth/logout", null).statusCode());
		assertTrue(browser.callback(callback).contains("signin=failed"));
		assertTrue(jdbc.queryForList("select 1 from identities where subject = ?", gitHub.subject()).isEmpty());
	}

	@Test
	void linkingNeedsASignInAndMayBeCancelled() throws Exception {
		HttpResponse<String> signedOutStart = new TestBrowser().startLink("github");
		assertEquals(BACK + "link-failed&provider=github", signedOutStart.headers().firstValue("location").orElseThrow());

		TestBrowser browser = signedIn(someone("Ana"), "mock");
		PROVIDER.deny = true;
		assertEquals(BACK + "link-failed&provider=github", link(browser, someone("x"), "github"));
		assertEquals(List.of("mock"), linked(browser));
	}

	@Test
	void aProviderCanBeUnlinkedButNotTheLast() throws Exception {
		TestBrowser browser = signedIn(someone("Ana"), "mock");
		Person gitHub = someone("ana-gh");
		assertEquals("last_sign_in_method", code(browser.script("DELETE", "/api/account/identities/mock", null), 409));
		assertEquals("not_linked", code(browser.script("DELETE", "/api/account/identities/github", null), 404));
		link(browser, gitHub, "github");
		assertEquals(403, browser.send("DELETE", "/api/account/identities/mock", null).statusCode(), "needs the token");
		assertEquals(200, browser.script("DELETE", "/api/account/identities/github", null).statusCode());
		assertEquals(List.of("mock"), linked(browser));
		// GitHub now opens an account of its own
		assertEquals("ana-gh", signedIn(gitHub, "github").account().getString("displayName"));
	}

	/** Moves this browser's sign-in into the past. */
	private static <S extends org.springframework.session.Session> void age(
			org.springframework.session.SessionRepository<S> sessions, TestBrowser browser, java.time.Duration by) {
		S session = sessions.findById(new String(java.util.Base64.getDecoder().decode(browser.session())));
		session.setAttribute(SignedInSession.CREATED_AT, java.time.Instant.now().minus(by).toEpochMilli());
		sessions.save(session);
	}

	/** A stolen session must not be able to add, or remove, a way into the account. */
	@Test
	void linkingAndUnlinkingNeedARecentSignIn() throws Exception {
		// the provider had checked her hours ago: what counts is when she signed in here
		Person ana = someone("Ana");
		ana = new Person(ana.subject(), "Ana", null, java.time.Instant.now().minus(java.time.Duration.ofHours(5)));
		TestBrowser browser = signedIn(ana, "mock");
		assertEquals(BACK + "linked&provider=github", link(browser, someone("ana-gh"), "github"));

		var sessions = SERVER.context.getBean(org.springframework.session.jdbc.JdbcIndexedSessionRepository.class);
		age(sessions, browser, java.time.Duration.ofMinutes(11));
		HttpResponse<String> start = browser.startLink("github");
		assertEquals(BACK + "sign-in-again&provider=github", start.headers().firstValue("location").orElseThrow());
		assertEquals("recent_sign_in_required", code(browser.script("DELETE", "/api/account/identities/github", null), 403));
		assertEquals(List.of("github", "mock"), linked(browser));
		// the rest of the account needs none
		assertEquals(200, browser.script("PATCH", "/api/account", "{\"displayName\":\"Ana L\"}").statusCode());

		PROVIDER.person = ana;
		browser.signIn("mock", "/account");
		assertEquals(200, browser.script("DELETE", "/api/account/identities/github", null).statusCode());
	}

	/** The operator took GitHub out of the configuration: it is still linked, but opens nothing. */
	@Test
	void aProviderThisServerNoLongerHasDoesNotCountAsAWayIn() throws Exception {
		Person ana = someone("Ana");
		TestBrowser browser = signedIn(ana, "mock");
		link(browser, someone("ana-gh"), "github");
		var user = java.util.UUID.fromString(userOf(ana, "mock"));
		UserStore users = SERVER.context.getBean(UserStore.class);
		assertEquals(UserStore.Unlink.LAST, users.unlink(user, "mock", java.util.Set.of("mock")));
		assertEquals(UserStore.Unlink.DONE, users.unlink(user, "github", java.util.Set.of("mock")));
		assertEquals(List.of("mock"), linked(browser));
	}

	/** The database fails while the other sessions are being ended: this browser must still be able to try again. */
	@Test
	void signingOutEverywhereEndsThisBrowserLast() {
		var request = new org.springframework.mock.web.MockHttpServletRequest();
		String current = request.getSession(true).getId();
		@SuppressWarnings("unchecked")
		org.springframework.session.FindByIndexNameSessionRepository<org.springframework.session.MapSession> failing =
				org.mockito.Mockito.mock(org.springframework.session.FindByIndexNameSessionRepository.class);
		var user = java.util.UUID.randomUUID();
		org.mockito.Mockito.when(failing.findByPrincipalName(user.toString())).thenReturn(java.util.Map.of(current,
				new org.springframework.session.MapSession(), "other", new org.springframework.session.MapSession()));
		org.mockito.Mockito.doThrow(new org.springframework.dao.QueryTimeoutException("down")).when(failing).deleteById("other");
		org.junit.jupiter.api.Assertions.assertThrows(org.springframework.dao.QueryTimeoutException.class,
				() -> new AccountSessions(failing, event -> { }).endAll(request, user));
		assertEquals(current, request.getSession(false).getId());
	}

	@Test
	void twoUnlinksAtOnceLeaveOne() throws Exception {
		TestBrowser browser = signedIn(someone("Ana"), "mock");
		link(browser, someone("ana-gh"), "github");
		var user = java.util.UUID.fromString(jdbc.queryForObject(
				"select principal_name from spring_session where session_id = ?", String.class,
				new String(java.util.Base64.getDecoder().decode(browser.session()))));
		UserStore users = SERVER.context.getBean(UserStore.class);
		var both = java.util.Set.of("mock", "github");
		try (var pool = Executors.newFixedThreadPool(2)) {
			var results = pool.invokeAll(List.<Callable<UserStore.Unlink>>of(() -> users.unlink(user, "mock", both),
					() -> users.unlink(user, "github", both)));
			assertEquals(List.of(UserStore.Unlink.DONE, UserStore.Unlink.LAST),
					List.of(results.get(0).get(), results.get(1).get()).stream().sorted().toList());
		}
		assertEquals(1, users.identities(user).size());
	}

	@Test
	void aNewNameShowsInEverySession() throws Exception {
		Person ana = someone("Ana");
		TestBrowser laptop = signedIn(ana, "mock");
		TestBrowser phone = signedIn(ana, "mock");
		HttpResponse<String> renamed = laptop.script("PATCH", "/api/account", "{\"displayName\":\"  Ana  Lúcia \"}");
		assertEquals("Ana Lúcia", new JSONObject(renamed.body()).getString("displayName"));
		assertEquals("Ana Lúcia", phone.account().getString("displayName"));
		assertEquals(laptop.account().getString("id"), phone.account().getString("id"), "one account, one id (#3075)");
		// the copy each session keeps, which is what a Caller shows
		String kept = String.join(" ", jdbc.queryForList("select encode(a.attribute_bytes, 'hex') from spring_session s"
				+ " join spring_session_attributes a on a.session_primary_id = s.primary_id"
				+ " where s.principal_name = ? and a.attribute_name = ?", String.class, userOf(ana, "mock"),
				SignedInSession.NAME));
		String hex = java.util.HexFormat.of().formatHex("Ana Lúcia".getBytes(java.nio.charset.StandardCharsets.UTF_8));
		assertEquals(2, kept.split(hex, -1).length - 1, kept);

		for (String bad : new String[] { "", "   ", "\\u200b", "x".repeat(41) }) {
			assertEquals("invalid_name",
					code(laptop.script("PATCH", "/api/account", "{\"displayName\":\"" + bad + "\"}"), 400), bad);
		}
		assertEquals("Ana Lúcia", laptop.account().getString("displayName"));
		assertEquals(403, laptop.send("PATCH", "/api/account", "x").statusCode(), "needs the token");
	}

	/**
	 * The database may return the rows of an account's sessions mixed, and Spring Session then read each session as several
	 * halves: the name was saved, the answer was a 500, and other browsers kept the old name (#3646).
	 */
	@Test
	void aNewNameReachesEverySessionWhateverOrderTheirRowsComeIn() throws Exception {
		Person ana = someone("Ana");
		List<TestBrowser> browsers = new ArrayList<>();
		for (int i = 0; i < 4; i++) {
			browsers.add(signedIn(ana, "mock"));
		}
		String user = userOf(ana, "mock");
		// stored by attribute, not by session, and joined by the one plan that keeps that order
		jdbc.execute("create table mixed as select a.* from spring_session_attributes a join spring_session s"
				+ " on s.primary_id = a.session_primary_id where s.principal_name = '" + user + "'");
		var pool = SERVER.context.getBean(HikariDataSource.class).getHikariPoolMXBean();
		String database = "alter database " + SERVER.db.getDatabaseName();
		try {
			jdbc.update("delete from spring_session_attributes where session_primary_id in (select session_primary_id from mixed)");
			jdbc.update("insert into spring_session_attributes select * from mixed order by attribute_name, session_primary_id");
			for (String plan : List.of("enable_nestloop", "enable_mergejoin", "enable_indexscan", "enable_bitmapscan")) {
				jdbc.execute(database + " set " + plan + " = off");
			}
			pool.softEvictConnections();
			List<String> rows = jdbc.queryForList("select s.primary_id from spring_session s left join spring_session_attributes a"
					+ " on s.primary_id = a.session_primary_id where s.principal_name = ?", String.class, user);
			assertNotEquals(rows.stream().sorted().toList(), rows, "the rows must come mixed, or this test shows nothing");

			HttpResponse<String> renamed = browsers.get(0).script("PATCH", "/api/account", "{\"displayName\":\"Ana Lima\"}");
			assertEquals(200, renamed.statusCode(), renamed.body());
			for (TestBrowser browser : browsers) {
				assertEquals("Ana Lima", browser.account().getString("displayName"));
			}
			// the copy each session keeps
			assertEquals(4, jdbc.queryForObject("select count(*) from spring_session s join spring_session_attributes a"
					+ " on a.session_primary_id = s.primary_id where s.principal_name = ? and a.attribute_name = ?"
					+ " and encode(a.attribute_bytes, 'escape') like '%Ana Lima%'", Integer.class, user, SignedInSession.NAME));
		} finally {
			jdbc.execute(database + " reset all");
			pool.softEvictConnections();
			jdbc.execute("drop table mixed");
		}
	}

	@Test
	void signingOutEverywhereEndsEverySessionOfThisAccountOnly() throws Exception {
		Person ana = someone("Ana");
		TestBrowser laptop = signedIn(ana, "mock");
		TestBrowser phone = signedIn(ana, "mock");
		TestBrowser bob = signedIn(someone("Bob"), "mock");
		signedOut.clear();
		assertEquals(403, laptop.send("POST", "/api/account/sign-out-everywhere", "").statusCode(), "needs the token");
		assertEquals(204, laptop.script("POST", "/api/account/sign-out-everywhere", null).statusCode());
		assertEquals(null, laptop.session(), "its cookie is taken back");
		assertFalse(laptop.account().getBoolean("signedIn"));
		assertFalse(phone.account().getBoolean("signedIn"));
		assertTrue(bob.account().getBoolean("signedIn"));
		assertEquals(List.of(new SignedOut(java.util.UUID.fromString(userOf(ana, "mock")), null)), signedOut);
	}

	@Test
	void everySignOutIsAnnouncedAfterItsSessionIsGone() throws Exception {
		Person ana = someone("Ana");
		TestBrowser browser = signedIn(ana, "mock");
		var user = java.util.UUID.fromString(userOf(ana, "mock"));
		String first = new String(java.util.Base64.getDecoder().decode(browser.session()));
		signedOut.clear();
		// signing in again replaces the session, so whatever the old one opened must end too
		browser.signIn("mock", "/");
		assertEquals(List.of(new SignedOut(user, first)), signedOut);
		String second = new String(java.util.Base64.getDecoder().decode(browser.session()));
		browser.script("POST", "/auth/logout", null);
		assertEquals(List.of(new SignedOut(user, first), new SignedOut(user, second)), signedOut);
		assertFalse(signedOut.toString().contains(second), "the id is a credential");
	}

	@Test
	void nothingOfAnAccountWithoutASession() throws Exception {
		TestBrowser nobody = new TestBrowser();
		nobody.account();
		assertEquals("login_required", code(nobody.script("PATCH", "/api/account", "{\"displayName\":\"x\"}"), 401));
		assertEquals("login_required", code(nobody.script("DELETE", "/api/account/identities/mock", null), 401));
		assertEquals("login_required", code(nobody.script("POST", "/api/account/sign-out-everywhere", null), 401));
	}
}
