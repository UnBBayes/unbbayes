package unbbayes.util.extension.loader;

import java.util.Locale;

import org.java.plugin.registry.ManifestProcessingException;

/** Why a manifest is left out. It is JPF's exception, so callers catch it as before, with our own message. */
final class ManifestProblem extends ManifestProcessingException {

	private static final long serialVersionUID = 1L;

	private final String text;

	ManifestProblem(String text) {
		super("org.java.plugin.registry.xml", "manifestParsingError", text);
		this.text = text;
	}

	ManifestProblem(String text, Throwable cause) {
		super("org.java.plugin.registry.xml", "manifestParsingError", text, cause);
		this.text = text;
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
