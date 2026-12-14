package unbbayes.util.extension;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

/**
 * Translations of the texts a plug-in gives in its {@code plugin.xml}: a module's menu name and its tool tip
 * (issue #552).
 * <p>
 * {@code plugin.xml} has one {@code name} and one {@code description} per extension, in one language. A plug-in
 * translates them with an optional resource bundle named after its plug-in id:
 * {@code <plugin id>.PluginResources} (for example {@code unbbayes.simulation.montecarlo.sampling.PluginResources}
 * and {@code ..._pt}), with the keys {@code <extension id>.name} and {@code <extension id>.description}. The bundle
 * is loaded by the plug-in's own class loader.
 * <p>
 * This is a naming convention, not a new {@code plugin.xml} parameter, on purpose: the Java Plug-in Framework
 * rejects an extension whose parameter its extension point does not declare, so a new parameter would make a
 * plug-in disappear on an older core. With the convention, an older core just shows the {@code plugin.xml} text.
 * <p>
 * The bundle is looked up without falling back to the JVM's default locale: an English UnBBayes on a Portuguese
 * machine shows the English text, as the rest of its windows do.
 */
public final class PluginTexts {

	/** Simple name of the bundle a plug-in puts in the package named after its plug-in id. */
	public static final String BUNDLE_NAME = "PluginResources";

	/** Field of an extension translated by {@link #text}: the menu name. */
	public static final String NAME = "name";

	/** Field of an extension translated by {@link #text}: the tool tip. */
	public static final String DESCRIPTION = "description";

	private PluginTexts() {
	}

	/**
	 * @param pluginId the id of the plug-in that declares the extension (its {@code plugin.xml}'s {@code id})
	 * @return the base name of the plug-in's text bundle: {@code <plugin id>.PluginResources}
	 */
	public static String bundleName(String pluginId) {
		return pluginId + "." + BUNDLE_NAME;
	}

	/**
	 * The translation of one text of an extension, or the text of {@code plugin.xml} when the plug-in has none.
	 *
	 * @param loader the plug-in's class loader; {@code null} gives {@code fallback}
	 * @param pluginId the id of the plug-in that declares the extension
	 * @param extensionId the extension's id in {@code plugin.xml} (for example {@code montecarlo})
	 * @param field {@link #NAME} or {@link #DESCRIPTION}
	 * @param fallback the text of {@code plugin.xml}, returned when no bundle or key is found
	 * @param locale the language UnBBayes shows
	 * @return the translated text, or {@code fallback}
	 */
	public static String text(ClassLoader loader, String pluginId, String extensionId, String field,
			String fallback, Locale locale) {
		if (loader == null || pluginId == null || extensionId == null) {
			return fallback;
		}
		try {
			ResourceBundle bundle = ResourceBundle.getBundle(bundleName(pluginId), locale, loader,
					ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT));
			return bundle.getString(extensionId + "." + field);
		} catch (MissingResourceException e) {
			// most plug-ins have no bundle, or no text for this field: plugin.xml's text stays
			return fallback;
		}
	}
}
