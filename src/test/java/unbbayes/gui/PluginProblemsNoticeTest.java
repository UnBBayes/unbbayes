package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.atomic.AtomicReference;

import javax.imageio.ImageIO;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.util.DocsLinks;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/**
 * Tests {@link PluginProblemsNotice} (#2377): the text of the one-time notice for plug-ins whose prerequisite is not
 * installed, and that it is built once per session for a given problem. Everything here runs without a display: the
 * text is checked as a string and the dialog's content is painted with {@code printAll} into an image.
 */
public class PluginProblemsNoticeTest {

	@Rule
	public TemporaryFolder tmp = new TemporaryFolder();

	private static final String PROBLEM = "the plug-in test.sampling.gibbs cannot be used and will not appear in UnBBayes: "
			+ "test.sampling.montecarlo is missing. Install the ZIP of any plug-in it needs into the plugins folder.";

	private static ResourceBundle bundle(Locale locale) {
		return ResourceBundle.getBundle(unbbayes.gui.resources.GuiResources.class.getName(), locale);
	}

	/** The English notice names the plug-in and its missing prerequisite, says what to do and links the install page. */
	@Test
	public void theEnglishTextNamesThePluginWhatToDoAndTheDocs() {
		URI docs = DocsLinks.installPlugins(Locale.ENGLISH);
		String text = PluginProblemsNotice.text(Arrays.asList(PROBLEM), bundle(Locale.ENGLISH), docs);
		assertTrue(text, text.startsWith("These plug-ins are in the plugins folder but cannot be used"));
		assertTrue(text, text.contains("- " + PROBLEM));
		assertTrue("the reason is each problem's own, not the header's (#2866)", !text.contains("because a plug-in they need"));
		assertTrue(text, text.contains("unzip it into the plugins folder, then restart UnBBayes"));
		assertTrue(text, text.contains("shown once per session"));
		assertTrue(text, text.endsWith("How to install a plug-in: " + DocsLinks.SITE + "get-started/install/"));
	}

	/** The Portuguese notice is in Portuguese and links the Portuguese install page. */
	@Test
	public void thePortugueseTextLinksThePortuguesePage() {
		Locale pt = new Locale("pt", "BR");
		String text = PluginProblemsNotice.text(Arrays.asList(PROBLEM), bundle(pt), DocsLinks.installPlugins(pt));
		assertTrue(text, text.startsWith("Estes plug-ins estão na pasta plugins"));
		assertTrue(text, text.contains("Este aviso aparece uma vez por sessão."));
		assertTrue(text, text.endsWith("Como instalar um plug-in: " + DocsLinks.SITE + "pt/instalar/"));
	}

	/** Every problem gets its own bullet, in the order found. */
	@Test
	public void eachProblemGetsItsOwnLine() {
		List<String> problems = Arrays.asList("first problem.", "second problem.");
		String text = PluginProblemsNotice.text(problems, bundle(Locale.ENGLISH), DocsLinks.installPlugins(null));
		assertTrue(text, text.indexOf("- first problem.") < text.indexOf("- second problem."));
	}

	/** The install page follows the docs-site override, like the other help links. */
	@Test
	public void theInstallPageFollowsTheDocsOverride() {
		System.setProperty(DocsLinks.BASE_PROPERTY, "http://localhost:8000");
		try {
			assertEquals(URI.create("http://localhost:8000/get-started/install/"), DocsLinks.installPlugins(Locale.ENGLISH));
		} finally {
			System.clearProperty(DocsLinks.BASE_PROPERTY);
		}
	}

	/**
	 * Startup builds the notice for a missing prerequisite; a reload that finds the same problem builds none.
	 */
	@Test
	public void theNoticeIsBuiltOncePerSession() throws IOException {
		File plugins = tmp.newFolder("plugins");
		File dir = new File(plugins, "test.sampling.gibbs");
		dir.mkdirs();
		Files.write(new File(dir, "plugin.xml").toPath(), ("<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"test.sampling.gibbs\" version=\"1.0.0\">\n"
				+ "<requires><import plugin-id=\"test.sampling.montecarlo\"/></requires>\n</plugin>\n")
				.getBytes(StandardCharsets.UTF_8));
		// the constructor is protected (the program uses the singleton); a subclass gives this test its own holder
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());

		PrintStream original = System.err;
		System.setErr(new PrintStream(new java.io.ByteArrayOutputStream(), true, "UTF-8")); // keep the warnings out of the log
		try {
			holder.publishPlugins();
			String notice = PluginProblemsNotice.takeNotice(holder);
			assertNotNull("startup shows the notice", notice);
			assertTrue(notice, notice.contains("test.sampling.gibbs") && notice.contains("test.sampling.montecarlo"));
			assertTrue(notice, notice.contains(DocsLinks.base()));

			holder.publishPlugins(); // Plugins > Reload
			assertNull("a reload with the same problem shows nothing", PluginProblemsNotice.takeNotice(holder));
		} finally {
			System.setErr(original);
		}
	}

	/** UnBBayes 5 names every plug-in made for UnBBayes 4 in one notice, in the UI's language, and only once (#2395). */
	@Test
	public void pluginsMadeForAnotherMajorAreInOneNotice() throws IOException {
		File plugins = tmp.newFolder("refused");
		write(plugins, "unbbayes.util.extension.core", "5.0.0", "");
		write(plugins, "test.old", "1.2.0", "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"4.50.0\"/>");
		write(plugins, "test.needs.old", "2.0.0", "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"5.0.0\"/>"
				+ "<import plugin-id=\"test.old\"/>");
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		PrintStream original = System.err;
		System.setErr(new PrintStream(new java.io.ByteArrayOutputStream(), true, "UTF-8"));
		try {
			holder.publishPlugins();
		} finally {
			System.setErr(original);
		}
		java.util.List<unbbayes.util.extension.manager.RefusedPlugin> refused = holder.takeUnshownRefusals();
		String english = PluginProblemsNotice.text(refused, new java.util.ArrayList<String>(), bundle(Locale.ENGLISH),
				DocsLinks.installPlugins(Locale.ENGLISH));
		assertTrue(english, english.startsWith("These plug-ins do not work with this version of UnBBayes:"));
		assertTrue(english, english.contains("- test.old 1.2.0: made for UnBBayes 4."));
		assertTrue(english, english.contains("- test.needs.old 2.0.0: needs test.old, which does not work either."));
		assertTrue(english, english.contains("Install a newer version of them"));
		assertTrue("the other problems' header is for the other problems", !english.contains("cannot be used"));
		Locale pt = new Locale("pt", "BR");
		String portuguese = PluginProblemsNotice.text(refused, Arrays.asList(PROBLEM), bundle(pt), DocsLinks.installPlugins(pt));
		assertTrue(portuguese, portuguese.startsWith("Estes plug-ins n\u00e3o funcionam com esta vers\u00e3o do UnBBayes:"));
		assertTrue(portuguese, portuguese.contains("- test.old 1.2.0: feito para o UnBBayes 4."));
		assertTrue(portuguese, portuguese.contains("- test.needs.old 2.0.0: precisa de test.old, que tamb\u00e9m n\u00e3o funciona."));
		assertTrue(portuguese, portuguese.indexOf("test.old") < portuguese.indexOf(PROBLEM));
		assertNull("shown once", PluginProblemsNotice.takeNotice(holder));
	}

	/** For a plug-in made for a newer UnBBayes the advice is to update UnBBayes, and not to look for a newer plug-in. */
	@Test
	public void aPluginMadeForANewerMajorSaysToUpdateUnBBayes() throws IOException {
		File plugins = tmp.newFolder("newer");
		write(plugins, "unbbayes.util.extension.core", "5.0.0", "");
		write(plugins, "test.next", "3.0.0", "<import plugin-id=\"unbbayes.util.extension.core\" plugin-version=\"6.0.0\"/>");
		UnBBayesPluginContextHolder holder = new UnBBayesPluginContextHolder() { };
		holder.setPluginsDirectoryName(plugins.getAbsolutePath());
		holder.publishPlugins();
		String notice = PluginProblemsNotice.text(holder.takeUnshownRefusals(), new java.util.ArrayList<String>(),
				bundle(Locale.ENGLISH), DocsLinks.installPlugins(Locale.ENGLISH));
		assertTrue(notice, notice.contains("- test.next 3.0.0: made for UnBBayes 6, which is newer. Update UnBBayes."));
		assertTrue(notice, !notice.contains("Install a newer version"));
	}

	private static void write(File plugins, String id, String version, String imports) throws IOException {
		File dir = new File(plugins, id);
		assertTrue(dir.mkdirs());
		Files.write(new File(dir, "plugin.xml").toPath(), ("<?xml version=\"1.0\" ?>\n"
				+ "<!DOCTYPE plugin PUBLIC \"-//JPF//Java Plug-in Manifest 1.0\" \"http://jpf.sourceforge.net/plugin_1_0.dtd\">\n"
				+ "<plugin id=\"" + id + "\" version=\"" + version + "\">"
				+ (imports.isEmpty() ? "" : "<requires>" + imports + "</requires>") + "</plugin>\n").getBytes(StandardCharsets.UTF_8));
	}

	/** With no problem there is no notice. */
	@Test
	public void noProblemNoNotice() {
		assertNull(PluginProblemsNotice.takeNotice(new UnBBayesPluginContextHolder() { }));
	}

	/**
	 * The dialog's content paints (with {@code printAll}, no screen capture) and shows text; the picture is saved under
	 * {@code target/screenshots/} for the pull request.
	 */
	@Test
	public void theContentPaints() throws Exception {
		String text = PluginProblemsNotice.text(Arrays.asList(PROBLEM), bundle(Locale.ENGLISH),
				DocsLinks.installPlugins(Locale.ENGLISH));
		// on the event thread, as in the program: Swing lays the same text out there too, and the crash of #3148 was that
		// happening while this thread painted
		AtomicReference<BufferedImage> painted = new AtomicReference<BufferedImage>();
		SwingUtilities.invokeAndWait(() -> painted.set(paint(text)));
		BufferedImage image = painted.get();

		int dark = 0;
		for (int y = 0; y < image.getHeight(); y++) {
			for (int x = 0; x < image.getWidth(); x++) {
				int rgb = image.getRGB(x, y) & 0xFFFFFF;
				if (((rgb >> 16) & 0xFF) < 128 && ((rgb >> 8) & 0xFF) < 128 && (rgb & 0xFF) < 128) {
					dark++;
				}
			}
		}
		assertTrue("the text is painted (" + dark + " dark pixels)", dark > 500);
		File out = new File("target/screenshots");
		out.mkdirs();
		ImageIO.write(image, "png", new File(out, "plugin-problems-notice.png"));
	}

	/** Builds, lays out and paints the notice's content. */
	private static BufferedImage paint(String text) {
		JScrollPane content = PluginProblemsNotice.scrollable(text);
		content.setSize(content.getPreferredSize());
		content.doLayout();
		content.getViewport().doLayout();
		content.getViewport().getView().setSize(content.getViewport().getExtentSize().width,
				content.getViewport().getView().getPreferredSize().height);
		BufferedImage image = new BufferedImage(content.getWidth(), content.getHeight(), BufferedImage.TYPE_INT_RGB);
		Graphics2D g = image.createGraphics();
		g.setColor(java.awt.Color.WHITE);
		g.fillRect(0, 0, image.getWidth(), image.getHeight());
		content.printAll(g);
		g.dispose();
		return image;
	}
}
