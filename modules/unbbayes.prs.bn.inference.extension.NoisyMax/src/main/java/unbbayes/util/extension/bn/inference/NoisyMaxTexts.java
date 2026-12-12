package unbbayes.util.extension.bn.inference;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;

/**
 * Looks up the translated texts of the Noisy-MAX plug-in (issue #554).
 */
public class NoisyMaxTexts {

	/** Name of the resource bundle, to be declared in plugin.xml as parameter "resourceBundle". */
	public static final String BUNDLE_NAME = NoisyMaxResources.class.getName();

	private NoisyMaxTexts() {
	}

	/** @return the bundle for the default locale */
	public static ResourceBundle getBundle() {
		return ResourceBundle.getBundle(BUNDLE_NAME, Locale.getDefault(), NoisyMaxTexts.class.getClassLoader());
	}

	/** @return the text of the key in the default locale, or the key itself if missing */
	public static String get(String key) {
		try {
			return getBundle().getString(key);
		} catch (MissingResourceException e) {
			return key;
		}
	}

	/** @return a readable name, such as "Noisy-MAX" for {@link Distribution#NOISY_MAX} */
	public static String getDistributionName(Distribution distribution) {
		if (distribution == null) {
			return "";
		}
		try {
			return getBundle().getString("distribution." + distribution.name());
		} catch (MissingResourceException e) {
			return distribution.name();
		}
	}
}
