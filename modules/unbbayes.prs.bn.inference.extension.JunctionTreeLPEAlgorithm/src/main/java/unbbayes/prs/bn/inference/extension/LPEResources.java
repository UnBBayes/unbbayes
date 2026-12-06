package unbbayes.prs.bn.inference.extension;

import java.text.MessageFormat;

import unbbayes.gui.resources.GuiResources;
import unbbayes.util.ResourceController;

/**
 * Looks up the user-visible texts of this plug-in in the core's GUI resource bundles
 * ({@link GuiResources} and {@code GuiResources_pt}), in the current default locale.
 */
public final class LPEResources {

	private LPEResources() {}

	/** @return the text of the key, in the current default locale */
	public static String get(String key) {
		return ResourceController.newInstance().getBundle(GuiResources.class.getName()).getString(key);
	}

	/** @return the text of the key, in which {0}, {1}... are replaced by the arguments */
	public static String get(String key, Object... args) {
		return MessageFormat.format(get(key), args);
	}
}
