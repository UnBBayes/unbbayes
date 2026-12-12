package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import java.util.ListResourceBundle;
import java.util.ResourceBundle;

import org.junit.Test;

/**
 * Tests of {@code CoreCPFPluginManager.translate} (issue #554): the name and description a plug-in declares for
 * a probability function panel are looked up in the plug-in's optional resource bundle, and fall back to the
 * declared value, so plug-ins without a bundle keep working as before.
 */
public class CoreCPFPluginManagerTranslateTest {

	private static final ResourceBundle BUNDLE = new ListResourceBundle() {
		@Override
		protected Object[][] getContents() {
			return new Object[][] { { "plugin.name", "Nome traduzido" } };
		}
	};

	@Test
	public void aKeyOfTheBundleIsTranslated() {
		assertEquals("Nome traduzido", CoreCPFPluginManager.translate(BUNDLE, "plugin.name"));
	}

	@Test
	public void aValueThatIsNotAKeyIsKept() {
		assertEquals("Noisy-Max", CoreCPFPluginManager.translate(BUNDLE, "Noisy-Max"));
	}

	@Test
	public void withoutABundleTheValueIsKept() {
		assertEquals("Noisy-Max", CoreCPFPluginManager.translate(null, "Noisy-Max"));
	}

	@Test
	public void aMissingValueStaysMissing() {
		assertNull(CoreCPFPluginManager.translate(BUNDLE, null));
		assertNull(CoreCPFPluginManager.translate(null, null));
	}
}
