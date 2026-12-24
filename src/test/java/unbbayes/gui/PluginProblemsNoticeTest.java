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
