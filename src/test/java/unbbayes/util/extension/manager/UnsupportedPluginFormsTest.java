package unbbayes.util.extension.manager;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.URI;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

import org.junit.After;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.gui.PluginProblemsNotice;
import unbbayes.util.extension.install.PluginCopy;
import unbbayes.util.extension.loader.TinyPlugins;

/**
 * #2395: a plug-in whose {@code plugin.xml} has a form that our loader refuses and JPF supports is left out, and the user
 * is told its name and the reason where the other plug-in problems are shown.
 */
public class UnsupportedPluginFormsTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	@After
	public void leaveTheLoader() {
		TinyPlugins.reset();
	}

	private File plugins;

	/** A plug-in folder with {@code t.base} and one plug-in of each refused form. */
	private void everyForm() throws IOException {
		plugins = tmp.newFolder("plugins");
		TinyPlugins.manifest(new File(plugins, "t.base"), "t.base", "1.0.0", "");
		for (String kind : new String[] { "optional", "exported", "reverse-lookup" }) {
			TinyPlugins.manifest(new File(plugins, "t." + kind), "t." + kind, "1.0.0",
					"<requires><import plugin-id=\"t.base\" " + kind + "=\"true\"/></requires>");
		}
		TinyPlugins.manifest(new File(plugins, "t.partial"), "t.partial", "1.0.0",
				"<runtime><library id=\"code\" path=\"classes/\" type=\"code\"><export prefix=\"a.b\"/></library></runtime>");
		TinyPlugins.write(new File(plugins, "t.fragment/plugin.xml"), "<?xml version=\"1.0\"?>\n"
				+ "<!DOCTYPE plugin-fragment PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin-fragment id=\"t.fragment\" version=\"1.0.0\" plugin-id=\"t.base\"/>\n");
	}

	private UnBBayesPluginContextHolder publish(String loader) throws IOException {
		TinyPlugins.use(loader);
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder();
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(new File(tmp.getRoot(), "user"));
		holder.publishPlugins();
		return holder;
	}

	private static String only(List<String> problems, String id) {
		String start = "the plug-in " + id + " ";
		assertEquals(problems.toString(), 1, problems.stream().filter(each -> each.startsWith(start)).count());
		return problems.stream().filter(each -> each.startsWith(start)).findFirst().get();
	}

	@Test
	public void eachRefusedFormIsNamedInTheNoticeWithItsReason() throws IOException {
		everyForm();
		UnBBayesPluginContextHolder holder = publish("own");
		List<String> shown = holder.takeUnshownPluginProblems();
		assertEquals(shown.toString(), 5, shown.size());
		for (String kind : new String[] { "optional", "exported", "reverse-lookup" }) {
			assertTrue(only(shown, "t." + kind).contains("its import of t.base is " + kind + "=\"true\", which UnBBayes' plug-in loader"));
		}
		assertTrue(only(shown, "t.partial").contains("its library code has <export prefix=\"a.b\">"));
		assertTrue(only(shown, "t.fragment").contains("it is a plug-in fragment"));

		// the text of the window that shows the problems of a start
		ResourceBundle words = ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), Locale.ENGLISH);
		String text = PluginProblemsNotice.text(shown, words, URI.create("https://unbbayes.org/"));
		assertTrue(text, text.contains("the plug-in t.optional") && text.contains("optional=\"true\""));

		holder.publishPlugins(); // a reload doesn't say it again
		assertEquals(0, holder.takeUnshownPluginProblems().size());
	}

	@Test
	public void jpfLoadsThemSoNothingIsSaid() throws IOException {
		everyForm();
		assertEquals(0, publish("jpf").takeUnshownPluginProblems().size());
	}

	/** What needs a refused plug-in isn't told to install it: it is there. */
	@Test
	public void aPluginThatNeedsARefusedOneSaysThatItCannotBeUsed() throws IOException {
		plugins = tmp.newFolder("plugins");
		TinyPlugins.manifest(new File(plugins, "t.base"), "t.base", "1.0.0", "");
		TinyPlugins.manifest(new File(plugins, "t.refused"), "t.refused", "1.0.0",
				"<requires><import plugin-id=\"t.base\" optional=\"true\"/></requires>");
		TinyPlugins.manifest(new File(plugins, "t.user"), "t.user", "1.0.0",
				"<requires><import plugin-id=\"t.refused\"/></requires>");
		List<String> shown = publish("own").takeUnshownPluginProblems();
		assertTrue(only(shown, "t.user").endsWith("it needs the plug-in t.refused, which cannot be used either."));
	}

	/** A newer copy with a refused form: the older one is used, and the reason of the newer one is given. */
	@Test
	public void aRefusedNewerCopyGivesWayToTheOlderOneAndSaysWhy() throws IOException {
		plugins = tmp.newFolder("plugins");
		TinyPlugins.manifest(new File(plugins, "t.base"), "t.base", "1.0.0", "");
		TinyPlugins.manifest(new File(plugins, "t.two-1"), "t.two", "1.0.0", "");
		TinyPlugins.manifest(new File(plugins, "t.two-2"), "t.two", "2.0.0",
				"<requires><import plugin-id=\"t.base\" optional=\"true\"/></requires>");
		UnBBayesPluginContextHolder holder = publish("own");
		assertEquals("1.0.0", holder.getPluginManager().getRegistry().getPluginDescriptor("t.two").getVersion().toString());
		List<String> shown = holder.takeUnshownPluginProblems();
		assertEquals(shown.toString(), 1, shown.size());
		assertTrue(shown.get(0), shown.get(0).startsWith("version 2.0.0 of the plug-in t.two is not used: its import of t.base is "
				+ "optional=\"true\"") && shown.get(0).endsWith("Version 1.0.0 is used instead."));
	}

	/** The plug-in manager lists what our loader refuses, as JPF did, so that it can be removed there. */
	@Test
	public void aRefusedPluginIsStillInTheManagersList() throws IOException {
		everyForm();
		TinyPlugins.use("own");
		List<String> listed = PluginCopy.readUserFolder(plugins).stream().map(PluginCopy::getName).collect(Collectors.toList());
		// a fragment has no plug-in of its own to list, with either loader
		assertEquals(Arrays.asList("t.base", "t.exported", "t.optional", "t.partial", "t.reverse-lookup"), listed);
	}
}
