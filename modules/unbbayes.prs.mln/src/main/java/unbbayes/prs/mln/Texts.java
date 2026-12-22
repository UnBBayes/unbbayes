package unbbayes.prs.mln;

import java.text.MessageFormat;
import java.util.Locale;

import unbbayes.prs.mln.resources.Resources;

/**
 * Looks up the MLN window's texts in the user's language (#512), from {@link Resources} (English) and
 * {@code Resources_pt} (Portuguese). Texts are {@link MessageFormat} patterns, read on each call, so a language
 * change while UnBBayes runs applies to the next window that opens.
 */
final class Texts {

	private Texts() {
	}

	/**
	 * @param key a key of {@link Resources}
	 * @param arguments the values of the pattern's {@code {0}}, {@code {1}}, ...
	 * @return the text in the default locale's language, English when there is no bundle for it
	 */
	static String get(String key, Object... arguments) {
		return MessageFormat.format(DatabaseErrors.resources(Locale.getDefault()).getString(key), arguments);
	}

	/**
	 * @param label a parameter's label in {@code parameters.txt}, e.g. {@code -maxTries}
	 * @param fallback the description the file gives
	 * @return the parameter's description in the user's language, or {@code fallback} when the bundles have none
	 */
	static String parameterDescription(String label, String fallback) {
		String key = "param" + label;
		return DatabaseErrors.resources(Locale.getDefault()).containsKey(key) ? get(key) : fallback;
	}
}
