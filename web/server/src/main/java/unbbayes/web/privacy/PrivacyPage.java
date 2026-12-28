package unbbayes.web.privacy;

import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Condition;
import org.springframework.context.annotation.ConditionContext;
import org.springframework.context.annotation.Conditional;
import org.springframework.core.type.AnnotatedTypeMetadata;
import org.springframework.http.HttpHeaders;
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
public class PrivacyPage extends SitePage {

	/** The page with the text in the program. */
	@Autowired
	public PrivacyPage(AuthProperties auth) {
		this(auth, new SiteText(SiteText.Kind.PRIVACY, "privacy", auth.legacyGraceEnd()));
	}

	/** For tests: with any text. */
	PrivacyPage(AuthProperties auth, SiteText text) {
		super(auth, text, "privacy notice", "unbbayes.web.auth.privacy-notice=" + AuthProperties.OWN_NOTICE);
	}

	@GetMapping({ AuthProperties.OWN_NOTICE, AuthProperties.OWN_NOTICE + "/" })
	ResponseEntity<String> page(@RequestParam(name = "lang", required = false) String lang,
			@RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String accepted) {
		return answer(lang, accepted);
	}

	/** True if the operator set this page as the server's own. */
	static final class Asked implements Condition {
		@Override
		public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
			return AuthProperties.isOwnNotice(context.getEnvironment());
		}
	}
}
