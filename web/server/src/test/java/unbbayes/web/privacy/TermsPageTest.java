package unbbayes.web.privacy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.mock.env.MockEnvironment;
import unbbayes.web.auth.AuthProperties;
import unbbayes.web.privacy.SiteText.Kind;
import unbbayes.web.privacy.SiteText.Language;

/** The terms of use's page (#3863), on a server that asks for it, with sign-in off. What it shares with the notice is tested there. */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = "unbbayes.web.auth.terms-of-use=/terms")
class TermsPageTest {

	private static final SiteText SHIPPED = new SiteText(Kind.TERMS, "terms");

	@Autowired
	private Environment environment;

	private HttpResponse<String> get(String path) throws Exception {
		return HttpClient.newHttpClient().send(HttpRequest
				.newBuilder(URI.create("http://localhost:" + environment.getRequiredProperty("local.server.port") + path)).build(),
				HttpResponse.BodyHandlers.ofString());
	}

	private static AuthProperties auth(String mode) {
		MockEnvironment env = new MockEnvironment();
		env.setProperty("unbbayes.web.auth.mode", mode);
		return new AuthProperties(env);
	}

	@Test
	void theServerSendsTheTermsInBothLanguages() throws Exception {
		for (String path : new String[] { "/terms", "/terms/", "/terms?lang=en" }) {
			assertEquals(SHIPPED.isPublished() ? 200 : 503, get(path).statusCode(), "an error while the text is a placeholder");
			assertEquals(SHIPPED.page(Language.EN), get(path).body());
		}
		assertEquals(SHIPPED.page(Language.PT), get("/terms?lang=pt").body());
		assertTrue(SHIPPED.page(Language.EN).contains("<h1>Terms of use</h1>"));
		assertTrue(SHIPPED.page(Language.PT).contains("<h1>Termos de uso</h1>"));
	}

	/** Each page has its own setting: this server didn't ask for the notice, so that address is a route of the editor. */
	@Test
	void theNoticeIsNotThereByItself() throws Exception {
		assertFalse(get("/privacy").body().contains("<h1>Privacy notice</h1>"));
	}

	@Test
	void signInDoesNotStartWithAPlaceholder() {
		SiteText placeholder = new SiteText(Kind.TERMS, "privacy-placeholder");
		IllegalStateException refusal = assertThrows(IllegalStateException.class, () -> new TermsPage(auth("on"), placeholder));
		assertTrue(refusal.getMessage().contains("terms-of-use=/terms") && refusal.getMessage().contains("placeholder"),
				refusal.getMessage());
		assertEquals(503, new TermsPage(auth("off"), placeholder).page(null, null).getStatusCode().value());
		SiteText published = new SiteText(Kind.TERMS, "privacy-published");
		assertEquals(200, new TermsPage(auth("on"), published).page("pt", null).getStatusCode().value());
	}

	/** The terms and the privacy notice name the same age, in both languages (#3892). */
	@Test
	void bothTextsNameTheMinimumAge() {
		SiteText notice = new SiteText(Kind.PRIVACY, "privacy");
		for (SiteText text : new SiteText[] { SHIPPED, notice }) {
			assertTrue(text.page(Language.EN).contains("You must be at least 17 to make an account."));
			assertTrue(text.page(Language.PT).contains("Você precisa ter pelo menos 17 anos para criar uma conta."));
		}
	}

	/** What the shipped words need before they get a date. */
	@Test
	void theShippedTextIsComplete() {
		for (Language language : Language.values()) {
			String page = SHIPPED.page(language);
			String text = page.substring(page.indexOf("<main>"));
			if (SHIPPED.isPublished()) {
				assertFalse(text.contains("[") || text.contains("written yet") || text.contains("ainda não foram escritos"),
						"an open decision or the placeholder is still in the text: " + language);
			}
		}
	}
}
