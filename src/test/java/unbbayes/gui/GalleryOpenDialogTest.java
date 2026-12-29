package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.zip.GZIPOutputStream;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;

import com.sun.net.httpserver.HttpServer;

import unbbayes.gallery.GalleryCatalogue;
import unbbayes.gallery.GalleryEntry;
import unbbayes.gallery.GalleryFetcher;

/** Issue #1801: the dialog shows licence and source before any download, refuses nothing unpinned, and reports failures in its strip. */
public class GalleryOpenDialogTest {

	private HttpServer server;
	private byte[] gz;

	@Before
	public void start() throws IOException {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		try (GZIPOutputStream g = new GZIPOutputStream(b)) {
			g.write("net { }\n".getBytes(StandardCharsets.UTF_8));
		}
		gz = b.toByteArray();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/m.net.gz", ex -> {
			ex.sendResponseHeaders(200, gz.length);
			ex.getResponseBody().write(gz);
			ex.close();
		});
		server.createContext("/slow.net.gz", ex -> {
			try {
				Thread.sleep(700);
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			ex.sendResponseHeaders(200, gz.length);
			ex.getResponseBody().write(gz);
			ex.close();
		});
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> {
			Thread th = new Thread(r);
			th.setDaemon(true);
			return th;
		}));
		server.start();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private GalleryCatalogue catalogue(String sha) throws IOException {
		String json = "{\"version\":1,\"models\":[{\"id\":\"m\",\"title\":\"Model M\",\"url\":\"http://127.0.0.1:" + server.getAddress().getPort()
				+ "/m.net.gz\",\"sha256\":\"" + sha + "\",\"nodes\":3,\"arcs\":2,\"citation\":\"A. Author. A paper. 2000.\","
				+ "\"source\":\"test repository\",\"licence\":\"redistribution permitted\",\"licenceEvidence\":\"an email\"},"
				+ "{\"id\":\"n\",\"title\":\"Other\",\"url\":\"http://x/n.net.gz\",\"sha256\":\"" + sha + "\",\"nodes\":9,\"arcs\":9}]}";
		return GalleryCatalogue.parse(new StringReader(json));
	}

	private void edt(Runnable r) throws Exception {
		SwingUtilities.invokeAndWait(r);
	}

	/**
	 * Waits at most 5 s for the result on the event thread. A SwingWorker is done a moment before its result is there, so
	 * waiting for the worker is too early (#2478).
	 */
	private void waitFor(String what, Callable<Boolean> there) throws Exception {
		for (int i = 0; i < 100; i++) {
			boolean[] now = new boolean[1];
			edt(() -> now[0] = uncheck(there::call));
			if (now[0]) {
				return;
			}
			Thread.sleep(50);
		}
		fail("not there after 5 s: " + what);
	}

	@Test
	public void catalogueRefusesAnEntryWithoutAPin() {
		for (String bad : new String[] { "", "abc", "z".repeat(64) }) {
			try {
				GalleryCatalogue.parse(new StringReader("{\"version\":1,\"models\":[{\"id\":\"m\",\"title\":\"M\",\"url\":\"https://x/m\","
						+ "\"sha256\":\"" + bad + "\",\"nodes\":1,\"arcs\":0}]}"));
				fail("a pin of '" + bad + "' must be refused");
			} catch (IOException expected) {
				assertTrue(expected.getMessage().contains("sha256"));
			}
		}
		try {
			GalleryCatalogue.parse(new StringReader("{\"version\":1,\"models\":[{\"id\":\"m\",\"title\":\"M\",\"url\":\"https://x/m\",\"nodes\":1,\"arcs\":0}]}"));
			fail("a missing pin must be refused");
		} catch (IOException expected) {
			// fine
		}
	}

	@Test
	public void filterMatchesNameOrIdIgnoringCase() throws Exception {
		List<GalleryEntry> all = catalogue("a".repeat(64)).getEntries();
		assertEquals(2, GalleryOpenDialog.filter(all, "", bundle("en")).size());
		assertEquals(1, GalleryOpenDialog.filter(all, "MODEL", bundle("en")).size());
		assertEquals(1, GalleryOpenDialog.filter(all, " other ", bundle("en")).size());
		assertEquals(0, GalleryOpenDialog.filter(all, "zzz", bundle("en")).size());
	}

	private static ResourceBundle bundle(String language) {
		return "pt".equals(language) ? new unbbayes.gui.resources.GuiResources_pt() {
			@Override
			public Locale getLocale() {
				return new Locale("pt");
			}
		} : new unbbayes.gui.resources.GuiResources() {
			@Override
			public Locale getLocale() {
				return Locale.ENGLISH;
			}
		};
	}

	private static String found(String query, String language) throws IOException {
		StringBuilder s = new StringBuilder();
		for (GalleryEntry e : GalleryOpenDialog.filter(GalleryCatalogue.load().getEntries(), query, bundle(language))) {
			s.append(s.length() == 0 ? "" : " ").append(e.getId());
		}
		return s.toString();
	}

	/** #4141: the search also looks at the authors, the line on what a model is about and its decisions. */
	@Test
	public void searchLooksAtAuthorsAndWhatTheModelIsAbout() throws Exception {
		assertEquals("cancer", found("nicholson", "en"));
		assertEquals("asia", found("Lauritzen", "en"));
		assertEquals("brown-trout koalas native-fish phytophthora waterhole-fence", found("ECOLOGY", "en"));
		assertEquals(found("ecology", "en"), found("ecologia", "pt"));
		assertEquals("brown-trout go-surfing koalas monty-hall waterhole-fence", found("decisions", "en"));
		assertEquals(found("decisões", "pt"), found("DECISOES", "pt"));
		assertEquals("brown-trout go-surfing koalas monty-hall waterhole-fence", found("decisoes", "pt"));
		assertEquals("brown-trout", found("BrownTroutBDN", "en"));
		assertEquals("", found("null", "en"));
	}

	/** #4141: one list by name, and the BNMA models open our checked copy, never the Netica file at the source. */
	@Test
	public void bnmaModelsOpenOurCopyAndShowTheirNotice() throws Exception {
		List<GalleryEntry> all = GalleryCatalogue.load().getEntries();
		assertEquals(27, all.size());
		int copies = 0;
		for (int i = 0; i < all.size(); i++) {
			GalleryEntry e = all.get(i);
			assertTrue(e.getTitle(), i == 0 || all.get(i - 1).getTitle().compareToIgnoreCase(e.getTitle()) < 0);
			if (e.getAbout("en") == null) {
				continue;
			}
			copies++;
			assertTrue(e.getUrl(), e.getUrl().matches("https://raw\\.githubusercontent\\.com/UnBBayes/unbbayes/main/examples/gallery/bnma/"
					+ e.getId() + "\\.net"));
			assertEquals(e.getSha256(), GalleryFetcher.sha256(java.nio.file.Files.readAllBytes(
					java.nio.file.Paths.get("examples/gallery/bnma", e.getId() + ".net"))));
			for (String l : new String[] { "en", "pt" }) {
				String html = GalleryOpenDialog.detailsHtml(e, bundle(l)).replace("&amp;", "&");
				for (String part : new String[] { e.getTitle(), e.getAbout(l), e.getModelBy(), e.getSourcePage(), "github.com/UnBBayes", "CC BY 3.0",
						"creativecommons.org/licenses/by/3.0/", e.getChanges(), e.getTerms() }) {
					assertTrue(l + " " + part + " in " + html, html.contains(part));
				}
				assertFalse(html, html.contains("null"));
			}
		}
		assertEquals(16, copies);
		String trout = GalleryOpenDialog.detailsHtml(GalleryCatalogue.load().find("brown-trout"), bundle("pt"));
		assertTrue(trout, trout.contains("9 nós - 13 arcos - 2 decisões"));
		assertTrue(trout, trout.contains("BrownTroutBDN_v250804"));
		assertTrue(trout, trout.contains("nenhum valor para elas"));
	}

	/** #4141: a message about one of our copies never sends people to the source, whose file nobody checked in UnBBayes. */
	@Test
	public void messagesAboutOurCopiesDontNameTheSource() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(GalleryCatalogue::load), new GalleryFetcher(true, 3000), f -> fail()));
		GalleryCatalogue c = GalleryCatalogue.load();
		for (unbbayes.gallery.GalleryException.Kind kind : new unbbayes.gallery.GalleryException.Kind[] {
				unbbayes.gallery.GalleryException.Kind.SOURCE_DOWN, unbbayes.gallery.GalleryException.Kind.CHECKSUM_MISMATCH }) {
			IOException e = new unbbayes.gallery.GalleryException(kind, "x");
			String ours = d[0].messageFor(e, c.find("koalas"));
			String theirs = d[0].messageFor(e, c.find("alarm"));
			assertTrue(d[0].messageFor(new unbbayes.gallery.GalleryException(unbbayes.gallery.GalleryException.Kind.GONE, "x"),
					c.find("koalas")).matches("This model is no longer offered\\.|Este modelo não é mais oferecido\\."));
			assertFalse(ours, ours.contains("source") || ours.contains("fonte"));
			assertTrue(theirs, theirs.contains("source") || theirs.contains("fonte"));
		}
		edt(d[0]::dispose);
	}

	/** #4141: no scroll bar under the list; every row keeps its number of nodes and its licence. */
	@Test
	public void longNamesAreShortenedAndKeepTheirLicence() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		List<String> rows = new java.util.ArrayList<String>();
		edt(() -> {
			d[0] = new GalleryOpenDialog(null, uncheck(GalleryCatalogue::load), new GalleryFetcher(true, 3000), f -> fail());
			d[0].addNotify();
			d[0].validate();
			rows.addAll(d[0].rows());
			d[0].dispose();
		});
		List<GalleryEntry> all = GalleryCatalogue.load().getEntries();
		assertEquals(all.size(), rows.size());
		for (int i = 0; i < rows.size(); i++) {
			assertTrue(rows.get(i), rows.get(i).matches(".+   " + all.get(i).getNodes() + "   (LGPL|CC BY|✓|—)"));
		}
	}

	@Test
	public void aSearchThatFindsNothingSaysSo() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(() -> catalogue("a".repeat(64))), new GalleryFetcher(true, 3000), f -> fail()));
		edt(() -> d[0].searchFor("<zzz>"));
		assertEquals(null, d[0].selected());
		assertTrue(d[0].noModelText(), d[0].noModelText().contains("\"&lt;zzz&gt;\""));
		edt(() -> d[0].searchFor("other"));
		assertEquals("n", d[0].selected().getId());
		assertEquals("", d[0].noModelText());
		edt(d[0]::dispose);
	}

	@Test
	public void everyMessageExistsInEnglishAndPortuguese() {
		for (Locale l : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle b = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", l);
			for (String key : new String[] { "galleryOpenItem", "galleryTitle", "gallerySearch", "galleryAModel", "galleryAUrl",
					"galleryUrlWarning", "galleryDownloadNote", "galleryOpen", "galleryCancel", "galleryTryAgain", "galleryErrOffline",
					"galleryErrSourceDown", "galleryErrChecksum", "galleryErrCopyDown", "galleryErrCopyChecksum", "galleryErrGone", "galleryErrTooLarge", "galleryErrBadAddress", "galleryErrUnreadable",
					"galleryErrOther", "galleryDownloading", "galleryOpened", "galleryOneDecision", "galleryDecisions",
					"galleryOriginalTitle", "galleryConverted", "galleryChanges", "galleryNoModel" }) {
				assertNotNull(l + " " + key, b.getString(key));
			}
		}
		assertEquals("Abrir da galeria...", ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", new Locale("pt")).getString("galleryOpenItem"));
	}

	@Test
	public void licenceAndSourceAreShownBeforeAnyDownload() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(() -> catalogue("a".repeat(64))), new GalleryFetcher(true, 3000), f -> fail("no download yet")));
		String html = d[0].detailsText();
		assertEquals("Model M", d[0].selected().getTitle());
		assertTrue(html, html.contains("redistribution permitted"));
		assertTrue(html, html.contains("an email"));
		assertTrue(html, html.contains("test repository"));
		assertTrue(html, html.contains("/m.net.gz"));
		assertTrue(html, html.contains("A. Author"));
		edt(d[0]::dispose);
	}

	@Test
	public void rightPinHandsTheFileToTheOpener() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		AtomicReference<File> opened = new AtomicReference<File>();
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(() -> catalogue(GalleryFetcher.sha256(gz))), new GalleryFetcher(true, 3000),
				opened::set));
		edt(d[0]::clickOpen);
		waitFor("the opened file", () -> opened.get() != null); // the strip keeps the download message when it works
		assertTrue(opened.get().isFile());
		assertEquals("m.net", opened.get().getName());
	}

	@Test
	public void wrongPinShowsTheMessageInTheStripAndOpensNothing() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		AtomicReference<File> opened = new AtomicReference<File>();
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(() -> catalogue("0".repeat(64))), new GalleryFetcher(true, 3000), opened::set));
		String[] status = new String[2];
		edt(() -> {
			d[0].clickOpen();
			status[1] = d[0].statusText();
		});
		assertTrue("the download message: " + status[1], status[1].contains("Model M"));
		waitFor("a text after the download message", () -> !d[0].statusText().equals(status[1]));
		edt(() -> status[0] = d[0].statusText());
		assertEquals(null, opened.get());
		assertTrue(status[0], status[0].contains("nothing was opened") || status[0].contains("nada foi aberto"));
		// a picture of the dialog, painted into an image (never a screen capture), for the docs
		String out = System.getProperty("gallery.screenshot");
		if (out != null) {
			edt(() -> {
				BufferedImage img = new BufferedImage(720, 520, BufferedImage.TYPE_INT_RGB);
				d[0].addNotify(); // gives the components peers, so that they lay out and paint without showing a window
				d[0].setSize(720, 520);
				d[0].validate();
				java.awt.Graphics2D g = img.createGraphics();
				g.setColor(java.awt.Color.WHITE);
				g.fillRect(0, 0, 720, 520);
				g.dispose();
				d[0].getContentPane().printAll(img.getGraphics());
				try {
					javax.imageio.ImageIO.write(img, "png", new File(out));
				} catch (IOException e) {
					throw new IllegalStateException(e);
				}
			});
		}
		edt(d[0]::dispose);
	}

	private interface Thrower<T> {
		T get() throws Exception;
	}

	private static <T> T uncheck(Thrower<T> t) {
		try {
			return t.get();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** Headless: credit, source and licence are all in the details HTML (the Uber TL's second condition). */
	@Test
	public void detailsHtmlHasCreditSourceAndLicenceHeadless() throws Exception {
		GalleryEntry e = catalogue("a".repeat(64)).find("m");
		for (Locale l : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			String html = GalleryOpenDialog.detailsHtml(e, ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", l));
			assertTrue(html, html.contains("Model M"));
			assertTrue(html, html.contains("A. Author. A paper. 2000."));
			assertTrue(html, html.contains("test repository"));
			assertTrue(html, html.contains("/m.net.gz"));
			assertTrue(html, html.contains("redistribution permitted"));
			assertTrue(html, html.contains("an email"));
		}
		assertEquals("", GalleryOpenDialog.detailsHtml(null, ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources")));
	}

	@Test
	public void typedUrlKeepsItsFileNameMinusGz() {
		assertEquals("asia.net", GalleryOpenDialog.targetName("https://x.org/m/asia.net.gz"));
		assertEquals("asia.net", GalleryOpenDialog.targetName("https://x.org/m/asia.net"));
		assertEquals("a.net", GalleryOpenDialog.targetName("https://x.org/a.net?token=1#top"));
		assertEquals("a.net.gz", GalleryOpenDialog.targetName("https://x.org/a.net.gz?dl=1")); // not unpacked, so not renamed
		assertEquals("a_b_.net", GalleryOpenDialog.targetName("https://x.org/a b%.net"));
		assertEquals("model.net", GalleryOpenDialog.targetName("https://x.org/"));
		assertEquals("model.net", GalleryOpenDialog.targetName("https://x.org/.."));
	}

	/** Closing the window during a download stops it, and the model is not opened when the download ends anyway. */
	@Test
	public void closingDuringADownloadOpensNothing() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		AtomicReference<File> opened = new AtomicReference<File>();
		String slowJson = "{\"version\":1,\"models\":[{\"id\":\"s\",\"title\":\"Slow\",\"url\":\"http://127.0.0.1:" + server.getAddress().getPort()
				+ "/slow.net.gz\",\"sha256\":\"" + GalleryFetcher.sha256(gz) + "\",\"nodes\":1,\"arcs\":0}]}";
		GalleryOpenDialog[] d = new GalleryOpenDialog[1];
		edt(() -> d[0] = new GalleryOpenDialog(null, uncheck(() -> GalleryCatalogue.parse(new StringReader(slowJson))), new GalleryFetcher(true, 5000),
				opened::set));
		edt(d[0]::clickOpen);
		Thread.sleep(100);
		edt(d[0]::closeBox);
		Thread.sleep(1200);
		edt(() -> { });
		assertEquals(null, opened.get());
	}
}
