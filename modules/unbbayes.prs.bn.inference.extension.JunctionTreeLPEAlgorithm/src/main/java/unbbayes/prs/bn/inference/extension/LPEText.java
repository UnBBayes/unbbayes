package unbbayes.prs.bn.inference.extension;

import java.text.MessageFormat;

import unbbayes.prs.bn.inference.extension.resources.LPEResources;
import unbbayes.util.ResourceController;

/**
 * Looks up the user-visible texts of this plug-in in its own resource bundles
 * ({@link LPEResources} and {@code LPEResources_pt}), in the current default locale.
 */
public final class LPEText {

	private LPEText() {}

	/** @return the text of the key, in the current default locale */
	public static String get(String key) {
		return ResourceController.newInstance().getBundle(LPEResources.class.getName()).getString(key);
	}

	/** @return the text of the key, in which {0}, {1}... are replaced by the arguments */
	public static String get(String key, Object... args) {
		return MessageFormat.format(get(key), args);
	}
}
