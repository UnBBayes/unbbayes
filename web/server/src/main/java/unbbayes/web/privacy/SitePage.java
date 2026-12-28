package unbbayes.web.privacy;

import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import unbbayes.web.auth.AuthProperties;

/**
 * What the public copy's own pages, {@link PrivacyPage} and {@link TermsPage}, have in common. While a text is a
 * placeholder its page answers 503, and a server with sign-in on does not start.
 */
abstract class SitePage {

	private final SiteText text;

	/** @param setting the setting that asks for the page, with its value, for the message */
	SitePage(AuthProperties auth, SiteText text, String what, String setting) {
		if (auth.enabled() && !text.isPublished()) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on: this version's own " + what + " (" + setting
					+ ") is still a placeholder. Use a version that has the text, or set the whole address of your own.");
		}
		this.text = text;
	}

	/** @param lang the address's {@code lang}, or null; @param accepted the {@code Accept-Language} header, or null */
	ResponseEntity<String> answer(String lang, String accepted) {
		SiteText.Language language = SiteText.Language.of(lang, accepted);
		return ResponseEntity.status(text.isPublished() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
				.contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_LANGUAGE, language.code())
				.header(HttpHeaders.VARY, HttpHeaders.ACCEPT_LANGUAGE)
				.body(text.page(language));
	}
}
