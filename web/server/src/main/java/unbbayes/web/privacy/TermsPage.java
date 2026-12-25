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
 * {@code /terms}, the terms of use of the project's public copy (issue #3863). Like {@link PrivacyPage} it names who runs
 * that copy, so it is there only on a server that asks for it, with {@code unbbayes.web.auth.terms-of-use=/terms}.
 * <p>
 * It doesn't depend on sign-in. While its text is a placeholder it answers 503, and a server with sign-in on does not
 * start, so nobody accepts terms that aren't there.
 */
@Hidden
@RestController
@Conditional(TermsPage.Asked.class)
public class TermsPage extends SitePage {

	/** The page with the text in the program. */
	@Autowired
	public TermsPage(AuthProperties auth) {
		this(auth, new SiteText(SiteText.Kind.TERMS, "terms"));
	}

	/** For tests: with any text. */
	TermsPage(AuthProperties auth, SiteText text) {
		super(auth, text, "terms of use", "unbbayes.web.auth.terms-of-use=" + AuthProperties.OWN_TERMS);
	}

	@GetMapping({ AuthProperties.OWN_TERMS, AuthProperties.OWN_TERMS + "/" })
	ResponseEntity<String> page(@RequestParam(name = "lang", required = false) String lang,
			@RequestHeader(name = HttpHeaders.ACCEPT_LANGUAGE, required = false) String accepted) {
		return answer(lang, accepted);
	}

	/** True if the operator set this page as the server's own. */
	static final class Asked implements Condition {
		@Override
		public boolean matches(ConditionContext context, AnnotatedTypeMetadata metadata) {
			return AuthProperties.isOwnTerms(context.getEnvironment());
		}
	}
}
