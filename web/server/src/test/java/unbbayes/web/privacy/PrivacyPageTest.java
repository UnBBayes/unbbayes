package unbbayes.web.privacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Instant;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.env.MockEnvironment;
import unbbayes.web.auth.AuthProperties;
import unbbayes.web.privacy.SiteText.Kind;
import unbbayes.web.privacy.SiteText.Language;

/** The privacy notice's page (#3830), on a server that asks for it, with sign-in off. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.auth.privacy-notice=/privacy")
class PrivacyPageTest {

	private static final SiteText SHIPPED = new SiteText(Kind.PRIVACY, "privacy");
	private static final SiteText PUBLISHED = new SiteText(Kind.PRIVACY, "privacy-published");

	@Autowired
	private Environment environment;

	private HttpResponse<String> get(String path, String languages) throws Exception {
		HttpRequest.Builder request = HttpRequest
				.newBuilder(URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path));
		if (languages != null) {
			request.header("Accept-Language", languages);
		}
		return HttpClient.newHttpClient().send(request.build(), HttpResponse.BodyHandlers.ofString());
	}

	private static AuthProperties auth(String mode) {
		MockEnvironment env = new MockEnvironment();
		env.setProperty("unbbayes.web.auth.mode", mode);
		return new AuthProperties(env);
	}

	@Test
	void theServerSendsTheTextInTheBrowsersLanguage() throws Exception {
		for (String path : new String[] { "/privacy", "/privacy/" }) {
			HttpResponse<String> english = get(path, null);
			assertEquals(SHIPPED.isPublished() ? 200 : 503, english.statusCode(), "an error while the text is a placeholder");
			assertEquals("text/html;charset=UTF-8", english.headers().firstValue("content-type").orElseThrow());
			assertEquals("en", english.headers().firstValue("content-language").orElseThrow());
			assertEquals("no-cache", english.headers().firstValue("cache-control").orElseThrow());
			assertEquals(SHIPPED.page(Language.EN), english.body());
		}
		assertEquals(SHIPPED.page(Language.PT), get("/privacy", "pt-BR,pt;q=0.9,en;q=0.8").body());
		assertEquals(SHIPPED.page(Language.EN), get("/privacy", "fr,pt;q=0.5").body(), "as the editor, which looks at the first");
		assertEquals(SHIPPED.page(Language.EN), get("/privacy?lang=en", "pt-BR").body(), "the address wins");
		assertEquals(SHIPPED.page(Language.PT), get("/privacy?lang=pt", "en").body());
		assertEquals(SHIPPED.page(Language.PT), get("/privacy?lang=%3Cscript%3E", "pt").body());
	}

	@Test
	void aPublishedNoticeAnswers200AndSaysSinceWhenItApplies() {
		ResponseEntity<String> page = new PrivacyPage(auth("on"), PUBLISHED).page(null, "pt-BR");
		assertEquals(200, page.getStatusCode().value());
		assertTrue(page.getBody().contains("Vale a partir de <time datetime=\"2030-03-01\">1º de março de 2030</time>."), page.getBody());
		String english = PUBLISHED.page(Language.EN);
		assertTrue(english.contains("Applies from <time datetime=\"2030-03-01\">1 March 2030</time>."), english);
		assertTrue(english.contains("100% test."), english);
	}

	/** The date is the server's setting, so the notice can't promise another day than the one on which the links stop. */
	@Test
	void theNoticeNamesTheServersOwnDateForNetworksFromBeforeAccounts() {
		SiteText dated = new SiteText(Kind.PRIVACY, "privacy", Optional.of(Instant.parse("2030-04-01T00:00:00Z")));
		assertTrue(dated.page(Language.EN).contains("until 1 April 2030 they open by their link"), dated.page(Language.EN));
		assertTrue(dated.page(Language.PT).contains("até 1º de abril de 2030 elas abrem pelo link"), dated.page(Language.PT));
		assertTrue(SHIPPED.page(Language.EN).contains("until at least 90 days after people can make accounts here, they open"));
		assertTrue(SHIPPED.page(Language.PT).contains("até pelo menos 90 dias depois que for possível criar contas aqui, elas abrem"));
		for (Language language : Language.values()) {
			assertFalse(dated.page(language).contains("{{") || SHIPPED.page(language).contains("{{"));
		}
	}

	/** Nobody signs in without a notice to read: such a server does not start. */
	@Test
	void signInDoesNotStartWithAPlaceholder() {
		SiteText placeholder = new SiteText(Kind.PRIVACY, "privacy-placeholder");
		assertFalse(placeholder.isPublished());
		IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new PrivacyPage(auth("on"), placeholder));
		assertTrue(refusal.getMessage().contains("placeholder"), refusal.getMessage());
		assertEquals(503, new PrivacyPage(auth("off"), placeholder).page(null, null).getStatusCode().value());
	}

	/** Other servers must not show it: it names who runs the public copy. */
	@Test
	void onlyAServerThatAsksForItHasThePage() {
		MockEnvironment env = new MockEnvironment();
		assertFalse(AuthProperties.isOwnNotice(env));
		env.setProperty("unbbayes.web.auth.privacy-notice", "https://uni.example/privacy");
		assertFalse(AuthProperties.isOwnNotice(env));
		env.setProperty("unbbayes.web.auth.privacy-notice", " /privacy\n");
		assertTrue(AuthProperties.isOwnNotice(env));
		assertFalse(AuthProperties.isOwnNotice(new StandardEnvironment()));
	}

	/** What the shipped words need before they get a date, and what the editor's links need always. */
	@Test
	void theShippedTextIsComplete() {
		for (Language language : Language.values()) {
			String page = SHIPPED.page(language);
			String text = page.substring(page.indexOf("<main>"));
			assertEquals(2, text.split("id=\"guests\"", -1).length, "one section on guests: " + language);
			assertTrue(text.toLowerCase().contains(language == Language.EN ? "privacy" : "privacidade"));
			assertTrue(text.contains("mailto:privacy@unbbayes.org"), "whom to write to: " + language);
			if (SHIPPED.isPublished()) {
				assertFalse(text.contains("[") || text.contains("isn't written") || text.contains("ainda não foi escrit"),
						"an open decision or the placeholder is still in the text: " + language);
			}
		}
	}
}
