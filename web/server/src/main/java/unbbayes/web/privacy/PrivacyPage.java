package unbbayes.web.privacy;

import io.swagger.v3.oas.annotations.Hidden;
import java.nio.charset.StandardCharsets;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import unbbayes.web.auth.AuthProperties;

/**
 * {@code /privacy}, the privacy notice of the project's public copy (issue #3830). It names who runs that copy, so it is
 * there only on a server that asks for it, with {@code unbbayes.web.auth.privacy-notice=/privacy}. On any other one the
 * address is a route of the editor like every unknown address, and the operator links a notice of their own.
 * <p>
 * It doesn't depend on sign-in: the public copy shows it before sign-in goes on. While its text is a placeholder it
 * answers 503, and a server with sign-in on does not start, so nobody signs in without a notice to read.
 */
@Hidden
@RestController
@Conditional(PrivacyPage.Asked.class)
public class PrivacyPage {

	private final PrivacyNotice notice;

	/** The page with the notice in the program. */
	@Autowired
	public PrivacyPage(AuthProperties auth) {
		this(auth, new PrivacyNotice("privacy"));
	}

	/** For tests: with any notice. */
	PrivacyPage(AuthProperties auth, PrivacyNotice notice) {
		if (auth.enabled() && !notice.isPublished()) {
			throw new IllegalStateException("unbbayes.web.auth.mode=on: this version's own privacy notice "
					+ "(unbbayes.web.auth.privacy-notice=" + AuthProperties.OWN_NOTICE + ") is still a placeholder. Use a version "
					+ "that has the text, or set the whole address of another notice.");
		}
		this.notice = notice;
	}

	@GetMapping({ AuthProperties.OWN_NOTICE, AuthProperties.OWN_NOTICE + "/" })
	ResponseEntity<String> page(@RequestParam(name = "lang", required = false) String lang,
			@RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String accepted) {
		PrivacyNotice.Language language = PrivacyNotice.Language.of(lang, accepted);
		return ResponseEntity.status(notice.isPublished() ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE)
				.contentType(new MediaType(MediaType.TEXT_HTML, StandardCharsets.UTF_8))
				.header(HttpHeaders.CONTENT_LANGUAGE, language.code())
				.header(HttpHeaders.VARY, HttpHeaders.ACCEPT_LANGUAGE)
				.body(notice.page(language));
	}

	/** True if the operator set this page as the server's notice. */
	static final class Asked implements Condition {
		@Override
		public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
			return AuthProperties.isOwnNotice(context.getEnvironment());
		}
	}
}
