package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.awt.Component;
import java.awt.Container;
import java.awt.GraphicsEnvironment;
import java.awt.Window;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import javax.swing.JDialog;
import javax.swing.text.JTextComponent;

import org.junit.After;
import org.junit.Assume;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.controller.MainController;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Plug-ins that cannot be used are reported in one window (#2866). Up to 4.50.0 plus #2377, two opened for the same
 * problem: the dependency error log of 2010 and {@link PluginProblemsNotice}. The notice must name every plug-in the
 * old window named.
 */
public class OnePluginProblemWindowTest {

	/** Ends a test that waits for a window (#5119). */
	@org.junit.Rule
	public final WindowTimeLimit windowLimit = new WindowTimeLimit();

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private UnBBayesFrame frame;
	private UnBBayesPluginContextHolder holder;
	private PrintStream err;

	/** Plug-ins that cannot be used, for different reasons, and a good one, beside the core's descriptor. */
	@Before
	public void installPlugins() throws IOException {
		File plugins = tmp.newFolder("plugins");
		File core = new File(plugins, "unbbayes.core");
		core.mkdirs();
		Files.copy(new File("plugins/unbbayes.core/plugin.xml").toPath(), new File(core, "plugin.xml").toPath());
		module(plugins, "test.gibbs", null, "test.montecarlo"); // its prerequisite is not installed
		module(plugins, "test.mebn.gibbs", null, "test.gibbs"); // its prerequisite cannot be used
		module(plugins, "test.broken", "no.such.PluginClass", null); // it does not start
		module(plugins, "test.needs.broken", null, "test.broken"); // its prerequisite does not start
		module(plugins, "test.good", null, null);
		holder = new UnBBayesPluginContextHolder() { }; // not the program's singleton
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.setUserPluginsDirectory(tmp.newFolder("user-plugins")); // never this computer's own plug-ins
		err = System.err;
		System.setErr(new PrintStream(new ByteArrayOutputStream(), true, "UTF-8")); // keep the warnings out of the log
	}

	@After
	public void closeWindows() throws Throwable {
		System.setErr(err);
		if (frame != null) {
			EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
				public void run() {
					for (JDialog dialog : dialogs()) {
						dialog.dispose();
					}
					frame.dispose();
				}
			});
		}
	}

	/** An import of the core that this core accepts, whatever its version is. */
	private static String coreImport() throws IOException {
		java.util.regex.Matcher version = java.util.regex.Pattern.compile("id=\"unbbayes.util.extension.core\"\\s+version=\"(\\d+)")
				.matcher(new String(Files.readAllBytes(new File("plugins/unbbayes.core/plugin.xml").toPath()), StandardCharsets.UTF_8));
		assertTrue(version.find());
		return "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"" + version.group(1) + ".0.0\"/>";
	}

	/** Writes a plug-in connected to the core's Module extension point. */
	private static void module(File plugins, String id, String pluginClass, String requires) throws IOException {
		File dir = new File(plugins, id);
		dir.mkdirs();
		String xml = "<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"1.0.0\""
				+ (pluginClass == null ? "" : " class=\"" + pluginClass + "\"") + ">\n"
				+ "<requires>" + coreImport()
				+ (requires == null ? "" : "<import plugin-id=\"" + requires + "\"/>") + "</requires>\n"
				+ "<extension plugin-id=\"unbbayes.util.extension.core\" point-id=\"Module\" id=\"Test\">"
				+ "<parameter id=\"class\" value=\"" + NetworkWindow.class.getName() + "\"/>"
				+ "<parameter id=\"name\" value=\"" + id + "\"/><parameter id=\"description\" value=\"" + id + "\"/>"
				+ "</extension>\n</plugin>\n";
		Files.write(new File(dir, "plugin.xml").toPath(), xml.getBytes(StandardCharsets.UTF_8));
	}

	/** The notice names each plug-in of the old window's map, and not the good one. Needs no display. */
	@Test
	public void theNoticeNamesEveryPluginTheOldWindowNamed() throws IOException {
		holder.publishPlugins();
		holder.activateConnectedPlugins();
		// the plug-in manager says both in the user's language (#4558)
		assertEquals("[test.broken]", holder.getNotStarted().toString());
		assertEquals("{test.needs.broken=test.broken}", holder.getNotStartedNeeding().toString());
		String notice = PluginProblemsNotice.takeNotice(holder);
		Map<String, Set<String>> old = holder.getErroneousPluginIDDependencyMap();
		assertEquals("the old window named four", 4, old.size());
		for (String id : old.keySet()) {
			assertEquals(id + " once in " + notice, 2, notice.split("the plug-in " + java.util.regex.Pattern.quote(id)
					+ " cannot be used and").length);
		}
		assertTrue(notice, notice.contains("test.broken cannot be used and will not appear in UnBBayes: it is installed but did not start"));
		assertTrue("not its own ZIP's fault: " + notice, notice.contains(
				"test.needs.broken cannot be used and will not appear in UnBBayes: it needs the plug-in test.broken, which cannot be used either."));
		assertTrue(notice, !notice.contains("test.good"));

		holder.publishPlugins(); // Plugins > Reload Plugins
		holder.activateConnectedPlugins();
		assertEquals("a reload repeats nothing", null, PluginProblemsNotice.takeNotice(holder));
	}

	/** A library plug-in with no extension of its own starts only when another needs it; if it fails, it is named too. */
	@Test
	public void aLibraryPluginThatDoesNotStartIsNamed() throws IOException {
		File plugins = holder.getPluginsDirectory();
		File library = new File(plugins, "test.library");
		library.mkdirs();
		Files.write(new File(library, "plugin.xml").toPath(), ("<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"test.library\" version=\"1.0.0\" class=\"no.such.Library\"><requires>" + coreImport() + "</requires></plugin>\n")
				.getBytes(StandardCharsets.UTF_8));
		module(plugins, "test.needs.library", null, "test.library");
		holder.publishPlugins();
		holder.activateConnectedPlugins();
		String notice = PluginProblemsNotice.takeNotice(holder);
		assertTrue(notice, notice.contains("the plug-in test.library cannot be used and will not appear in UnBBayes: it is installed but did not start"));
		assertTrue(notice, notice.contains("it needs the plug-in test.library, which cannot be used either."));
	}

	/** Loading the plug-ins opens one window, and reloading them opens no other. */
	@Test
	public void loadingAndReloadingOpenOneWindow() throws Throwable {
		Assume.assumeFalse("the main window needs a display", GraphicsEnvironment.isHeadless());
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				frame = new MainController().getScreen();
			}
		});
		EdtTestSupport.settle();
		final int before = dialogs().size();
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				frame.setUnbbayesPluginContextHolder(holder);
				frame.loadPlugins();
			}
		});
		EdtTestSupport.settle();
		List<JDialog> open = dialogs();
		assertEquals("one window for all the problems", before + 1, open.size());
		String text = text(open.get(open.size() - 1));
		for (String id : Arrays.asList("test.gibbs", "test.mebn.gibbs", "test.broken", "test.needs.broken")) {
			assertTrue(id + " in " + text, text.contains("the plug-in " + id + " cannot be used"));
		}
		EdtTestSupport.runOnEdt(new EdtTestSupport.EdtTask() {
			public void run() {
				frame.loadPlugins();
			}
		});
		EdtTestSupport.settle();
		assertEquals("a reload opens no other window", before + 1, dialogs().size());
	}

	/** The dialogs on screen, in the order they were created. */
	private static List<JDialog> dialogs() {
		List<JDialog> found = new ArrayList<JDialog>();
		for (Window window : Window.getWindows()) {
			if (window instanceof JDialog && window.isShowing()) {
				found.add((JDialog) window);
			}
		}
		return found;
	}

	/** The text of every text component inside. */
	private static String text(Component c) {
		StringBuilder text = new StringBuilder();
		if (c instanceof JTextComponent) {
			text.append(((JTextComponent) c).getText());
		}
		if (c instanceof Container) {
			for (Component child : ((Container) c).getComponents()) {
				text.append(text(child));
			}
		}
		return text.toString();
	}
}
