package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Locale;

import org.junit.Test;

/**
 * The names the I/O conflict dialog lists for the PR-OWL 2 file formats follow UnBBayes' language (#2368): the
 * plug-ins' {@code PluginResources} bundles give the Portuguese names, and English keeps the {@code plugin.xml} text.
 */
public class IoNamesPtTest {

	private static final Locale PT = new Locale("pt", "BR");


	/** The bundle the way the core reads it (unbbayes.util.extension.PluginTexts), with the same no-fallback control. */
	private static String name(String pluginId, String key, Locale locale) {
		try {
			return java.util.ResourceBundle.getBundle(pluginId + ".PluginResources", locale,
					IoNamesPtTest.class.getClassLoader(), java.util.ResourceBundle.Control.getNoFallbackControl(
							java.util.ResourceBundle.Control.FORMAT_DEFAULT)).getString(key);
		} catch (java.util.MissingResourceException e) {
			return null;
		}
	}

	@Test
	public void ubfWithProwl2HasAPortugueseName() {
		assertEquals("Arquivo UnBBayes com PR-OWL 2.0", name("unbbayes.io.mebn.UbfIO2", "UbfIO2.name", PT));
	}

	@Test
	public void simpleModeHasAPortugueseName() {
		assertEquals("PR-OWL 2.0 (modo simples)", name("unbbayes.io.mebn.UbfIO2Simple", "UbfIO2Simple.name", PT));
	}

	@Test
	public void englishHasNoBundleSoPluginXmlTextStays() {
		assertNull(name("unbbayes.io.mebn.UbfIO2", "UbfIO2.name", Locale.ENGLISH));
	}
}
