package unbbayes.util.extension;

import static org.junit.Assert.assertEquals;

import java.util.Locale;

import org.junit.Test;

/**
 * A plug-in translates the menu name and tool tip of its {@code plugin.xml} with an optional
 * {@code <plugin id>.PluginResources} bundle (#552). The test plug-in id {@code unbbayes.util.extension.testplugin}
 * has an English bundle with a name and a description, and a Portuguese one with the name only.
 */
public class PluginTextsTest {

	private static final String PLUGIN = "unbbayes.util.extension.testplugin";

	private final ClassLoader loader = getClass().getClassLoader();

	@Test
	public void portugueseNameComesFromTheBundle() {
		assertEquals("Módulo de teste",
				PluginTexts.text(loader, PLUGIN, "demo", PluginTexts.NAME, "plugin.xml name", new Locale("pt", "BR")));
	}

	@Test
	public void aMissingPortugueseTextFallsBackToTheBaseBundle() {
		assertEquals("A module for the test", PluginTexts.text(loader, PLUGIN, "demo", PluginTexts.DESCRIPTION,
				"plugin.xml description", new Locale("pt", "BR")));
	}

	@Test
	public void englishDoesNotPickUpTheMachinesLanguage() {
		Locale before = Locale.getDefault();
		Locale.setDefault(new Locale("pt", "BR"));
		try {
			assertEquals("Demo module",
					PluginTexts.text(loader, PLUGIN, "demo", PluginTexts.NAME, "plugin.xml name", Locale.ENGLISH));
		} finally {
			Locale.setDefault(before);
		}
	}

	@Test
	public void pluginsWithoutABundleKeepTheirPluginXmlText() {
		assertEquals("Logic Sampling", PluginTexts.text(loader, "no.such.plugin", "montecarlo", PluginTexts.NAME,
				"Logic Sampling", new Locale("pt", "BR")));
		assertEquals("Other", PluginTexts.text(loader, PLUGIN, "other", PluginTexts.NAME, "Other", Locale.ENGLISH));
		assertEquals("No loader", PluginTexts.text(null, PLUGIN, "demo", PluginTexts.NAME, "No loader", Locale.ENGLISH));
	}

	@Test
	public void bundleIsNamedAfterThePluginId() {
		assertEquals("unbbayes.simulation.sampling.GibbsSampling.PluginResources",
				PluginTexts.bundleName("unbbayes.simulation.sampling.GibbsSampling"));
	}
}
