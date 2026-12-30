package unbbayes.util.extension.loader;

import java.util.Locale;

import org.java.plugin.registry.ManifestProcessingException;

/** Why a manifest is left out. It is JPF's exception, so callers catch it as before, with our own message. */
final class ManifestProblem extends ManifestProcessingException {

	private static final long serialVersionUID = 1L;

	private final String text;

	/** The form of {@code plugin.xml} that our loader doesn't support and JPF does; {@code null} for a mistake. */
	private String unsupportedForm;

	ManifestProblem(String text) {
		super("org.java.plugin.registry.xml", "manifestParsingError", text);
		this.text = text;
	}

	ManifestProblem(String text, Throwable cause) {
		super("org.java.plugin.registry.xml", "manifestParsingError", text, cause);
		this.text = text;
	}

	/**
	 * A manifest that is left out only because our loader doesn't support something in it, which the user has to be told.
	 *
	 * @param message the line for the log
	 * @param form what isn't supported, to end a sentence such as "its plug-in loader doesn't support ..."
	 */
	static ManifestProblem unsupported(String message, String form) {
		ManifestProblem problem = new ManifestProblem(message);
		problem.unsupportedForm = form;
		return problem;
	}

	/** @return what isn't supported, or {@code null} if the manifest is left out for another reason */
	String getUnsupportedForm() {
		return unsupportedForm;
	}

	@Override
	public String getMessage() {
		return text;
	}

	@Override
	public String getMessage(Locale locale) {
		return text;
	}

	@Override
	public String getLocalizedMessage() {
		return text;
	}
}
