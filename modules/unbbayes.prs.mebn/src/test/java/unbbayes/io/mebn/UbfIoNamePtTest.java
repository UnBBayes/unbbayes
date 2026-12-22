package unbbayes.io.mebn;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.Locale;
import java.util.MissingResourceException;
import java.util.ResourceBundle;

import org.junit.Test;

/** The name of the UnBBayes File format in the I/O conflict dialog follows UnBBayes' language (#2368). */
public class UbfIoNamePtTest {

	/** The bundle the way the core reads it (unbbayes.util.extension.PluginTexts), with the same no-fallback control. */
	private static String name(Locale locale) {
		try {
			return ResourceBundle.getBundle("unbbayes.io.mebn.UbfIO.PluginResources", locale,
					UbfIoNamePtTest.class.getClassLoader(),
					ResourceBundle.Control.getNoFallbackControl(ResourceBundle.Control.FORMAT_DEFAULT)).getString("UbfIO.name");
		} catch (MissingResourceException e) {
			return null;
		}
	}

	@Test
	public void portugueseName() {
		assertEquals("Arquivo UnBBayes", name(new Locale("pt", "BR")));
	}

	@Test
	public void englishHasNoBundleSoPluginXmlTextStays() {
		assertNull(name(Locale.ENGLISH));
	}
}
