package unbbayes.gui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;
import static org.junit.Assume.assumeFalse;

import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.StringReader;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.zip.GZIPOutputStream;

import javax.swing.SwingUtilities;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import unbbayes.gallery.GalleryCatalogue;
import unbbayes.gallery.GalleryFetcher;

/** Issue #1801, Get All Gallery Models dialog: rows with states, a summary, skipped models reported. */
public class GalleryGetAllDialogTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private HttpServer server;
	private byte[] gz;

	@Before
	public void start() throws Exception {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		try (GZIPOutputStream g = new GZIPOutputStream(b)) {
			g.write("net { }\n".getBytes(StandardCharsets.UTF_8));
		}
		gz = b.toByteArray();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/ok", ex -> {
			ex.sendResponseHeaders(200, gz.length);
			ex.getResponseBody().write(gz);
			ex.close();
		});
		server.createContext("/down", ex -> {
			ex.sendResponseHeaders(503, -1);
			ex.close();
		});
		server.start();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private GalleryCatalogue catalogue() throws Exception {
		String base = "http://127.0.0.1:" + server.getAddress().getPort();
		String sha = GalleryFetcher.sha256(gz);
		String m = "{\"id\":\"%s\",\"title\":\"%s\",\"url\":\"" + base + "/%s.net.gz\",\"sha256\":\"" + sha + "\",\"nodes\":1,\"arcs\":0}";
		return GalleryCatalogue.parse(new StringReader("{\"version\":1,\"models\":[" + String.format(m, "a", "Alpha", "ok") + ","
				+ String.format(m, "b", "Beta", "down") + "," + String.format(m, "c", "Gamma", "ok") + "]}"));
	}

	@Test
	public void everyMessageExistsInEnglishAndPortuguese() {
		for (Locale l : new Locale[] { Locale.ENGLISH, new Locale("pt") }) {
			ResourceBundle bundle = ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", l);
			for (String key : new String[] { "galleryAllItem", "galleryAllTitle", "galleryAllIntro", "galleryAllFolder", "galleryAllChange",
					"galleryAllDownload", "galleryAllClose", "galleryAllWaiting", "galleryAllWorking", "galleryAllSaved", "galleryAllUpToDate",
					"galleryAllSkipped", "galleryAllNotStarted", "galleryAllSummary", "galleryAllCancelled", "galleryAllOpenFolder",
					"galleryAllCopyReport" }) {
				assertNotNull(l + " " + key, bundle.getString(key));
			}
		}
		assertEquals("Baixar todos os modelos da galeria...",
				ResourceBundle.getBundle("unbbayes.gui.resources.GuiResources", new Locale("pt")).getString("galleryAllItem"));
	}

	@Test
	public void runSavesTwoSkipsOneAndSaysSo() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		GalleryGetAllDialog[] d = new GalleryGetAllDialog[1];
		SwingUtilities.invokeAndWait(() -> {
			try {
				d[0] = new GalleryGetAllDialog(null, catalogue(), new GalleryFetcher(true, 3000), folder.getRoot());
			} catch (Exception e) {
				throw new IllegalStateException(e);
			}
		});
		for (String row : d[0].rowsShown()) {
			assertTrue(row, row.contains("waiting"));
		}
		SwingUtilities.invokeAndWait(d[0]::clickDownload);
		waitForTheSummary(d[0]);
		List<String> rows = d[0].rowsShown();
		assertTrue(rows.get(0), rows.get(0).contains("saved"));
		assertTrue(rows.get(1), rows.get(1).contains("skipped") && rows.get(1).contains("503"));
		assertTrue(rows.get(2), rows.get(2).contains("saved"));
		assertEquals("2 of 3 saved - 1 skipped", d[0].summaryText());
		assertTrue(new File(folder.getRoot(), "a/CREDITS.txt").isFile());
		assertTrue(new File(folder.getRoot(), "c/c.net").isFile());
		SwingUtilities.invokeAndWait(d[0]::dispose);
	}

	private static void waitForTheSummary(GalleryGetAllDialog dialog) throws Exception {
		// done() writes the summary after the last row update, so wait for it (the worker finishing is not enough:
		// the row updates are still queued on the event thread)
		for (int i = 0; i < 200; i++) {
			String[] text = new String[1];
			SwingUtilities.invokeAndWait(() -> text[0] = dialog.summaryText());
			if (!text[0].trim().isEmpty()) {
				break;
			}
			Thread.sleep(50);
		}
		SwingUtilities.invokeAndWait(() -> { });
	}

	/** #4141: one of our copies that we took out is skipped with its own words; a server error never says that. */
	@Test
	public void aCopyThatWeTookOutIsSkippedAndTheOthersGoOn() throws Exception {
		assumeFalse(GraphicsEnvironment.isHeadless());
		String base = "http://127.0.0.1:" + server.getAddress().getPort(); // it answers 404 to an address it doesn't know
		String m = "{\"id\":\"%s\",\"title\":\"%s\",\"url\":\"" + base + "/%s.net.gz\",\"sha256\":\"" + GalleryFetcher.sha256(gz)
				+ "\",\"nodes\":1,\"arcs\":0,\"changes\":\"Converted.\"}";
		GalleryCatalogue ours = GalleryCatalogue.parse(new StringReader("{\"version\":1,\"models\":[" + String.format(m, "a", "Alpha", "taken-out")
				+ "," + String.format(m, "b", "Beta", "down") + "," + String.format(m, "c", "Gamma", "ok") + "]}"));
		GalleryGetAllDialog[] d = new GalleryGetAllDialog[1];
		SwingUtilities.invokeAndWait(() -> d[0] = new GalleryGetAllDialog(null, ours, new GalleryFetcher(true, 3000), folder.getRoot()));
		SwingUtilities.invokeAndWait(d[0]::clickDownload);
		waitForTheSummary(d[0]);
		List<String> rows = d[0].rowsShown();
		assertTrue(rows.get(0), rows.get(0).contains("skipped: This model is no longer offered."));
		assertTrue(rows.get(1), rows.get(1).contains("503") && !rows.get(1).contains("no longer offered"));
		assertTrue(rows.get(2), rows.get(2).contains("saved"));
		SwingUtilities.invokeAndWait(d[0]::dispose);
	}
}
