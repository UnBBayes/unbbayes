package unbbayes.gui.umpst.resources;

import java.util.ResourceBundle;

/**
 * One place to read a UMP-ST interface text in the current language.
 *
 * <p>Table column titles and type names used to be English literals in about forty places, so the
 * Portuguese interface still showed "Entity", "Hypothesis" or "Search for a entity" (#2327). Those
 * places now call {@link #get(String)} with a key of {@link Resources}, which {@link Resources_pt}
 * translates.</p>
 *
 * <p>The bundle is looked up on every call, not cached, so a text follows the language the user picks
 * while UnBBayes is running.</p>
 */
public final class UmpstTexts {

	private UmpstTexts() {
		// static helper only
	}

	/**
	 * Returns the text of a key in the interface's current language.
	 *
	 * @param key a key of {@link Resources}, for example {@code "ttEntity"}
	 * @return the translated text
	 * @throws java.util.MissingResourceException if no bundle has the key
	 */
	public static String get(String key) {
		ResourceBundle bundle = unbbayes.util.ResourceController.newInstance().getBundle(Resources.class.getName());
		return bundle.getString(key);
	}
}
