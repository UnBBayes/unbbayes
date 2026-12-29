package unbbayes.gallery;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.GZIPOutputStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import unbbayes.gallery.GalleryBulkDownloader.Result;
import unbbayes.gallery.GalleryBulkDownloader.State;

/** Issue #1801, Get All Gallery Models: each model from its own source, skip and report what fails, keep what is done. */
public class GalleryBulkDownloaderTest {

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private HttpServer server;
	private byte[] gz;
	private final AtomicInteger hits = new AtomicInteger();

	@Before
	public void start() throws IOException {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		try (GZIPOutputStream g = new GZIPOutputStream(b)) {
			g.write("net { }\n".getBytes(StandardCharsets.UTF_8));
		}
		gz = b.toByteArray();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/ok", ex -> {
			hits.incrementAndGet();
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

	private GalleryEntry entry(String id, String path, String sha) {
		return new GalleryEntry(id, "Model " + id, "http://127.0.0.1:" + server.getAddress().getPort() + path + ".net.gz", sha, 1, 0,
				"A. Author. 2000.", "10.1/x", "Someone (1988)", "test repo", null, "redistribution permitted", "an email", "CC BY-SA", null);
	}

	@Test
	public void savesSkipsAndKeepsGoing() throws Exception {
		String good = GalleryFetcher.sha256(gz);
		List<GalleryEntry> entries = new ArrayList<GalleryEntry>();
		entries.add(entry("a", "/ok", good));
		entries.add(entry("b", "/down", good));
		entries.add(entry("c", "/ok", "0".repeat(64))); // wrong pin
		entries.add(entry("d", "/ok", good));
		List<Result> r = new GalleryBulkDownloader(new GalleryFetcher(true, 3000)).downloadAll(entries, folder.getRoot(), null);
		assertEquals(State.SAVED, r.get(0).getState());
		assertEquals(State.SKIPPED, r.get(1).getState());
		assertEquals(GalleryException.Kind.SOURCE_DOWN, r.get(1).getKind());
		assertEquals(State.SKIPPED, r.get(2).getState());
		assertEquals(GalleryException.Kind.CHECKSUM_MISMATCH, r.get(2).getKind());
		assertEquals(State.SAVED, r.get(3).getState());
		assertTrue(new File(folder.getRoot(), "a/a.net").isFile());
		assertFalse("a refused file leaves nothing", new File(folder.getRoot(), "c/c.net").exists());
		String credits = new String(Files.readAllBytes(new File(folder.getRoot(), "a/CREDITS.txt").toPath()), StandardCharsets.UTF_8);
		for (String s : new String[] { "Model a", "Model by: Someone (1988)", "A. Author. 2000. doi:10.1/x", "test repo", "redistribution permitted",
				"an email", "CC BY-SA", "SHA-256 of the download: " + good }) {
			assertTrue(s + " in\n" + credits, credits.contains(s));
		}
	}

	@Test
	public void aSecondRunDownloadsNothingAgain() throws Exception {
		String good = GalleryFetcher.sha256(gz);
		List<GalleryEntry> entries = new ArrayList<GalleryEntry>();
		entries.add(entry("a", "/ok", good));
		GalleryBulkDownloader d = new GalleryBulkDownloader(new GalleryFetcher(true, 3000));
		d.downloadAll(entries, folder.getRoot(), null);
		assertEquals(1, hits.get());
		List<Result> again = d.downloadAll(entries, folder.getRoot(), null);
		assertEquals(State.UP_TO_DATE, again.get(0).getState());
		assertEquals("no second download", 1, hits.get());
	}

	@Test
	public void cancelStopsAfterTheCurrentModelAndKeepsWhatIsDone() throws Exception {
		String good = GalleryFetcher.sha256(gz);
		List<GalleryEntry> entries = new ArrayList<GalleryEntry>();
		entries.add(entry("a", "/ok", good));
		entries.add(entry("b", "/ok", good));
		final boolean[] stop = new boolean[1];
		List<Result> r = new GalleryBulkDownloader(new GalleryFetcher(true, 3000)).downloadAll(entries, folder.getRoot(),
				new GalleryBulkDownloader.Listener() {
					public void started(GalleryEntry e) { }
					public void finished(Result result) { stop[0] = true; }
					public boolean cancelled() { return stop[0]; }
				});
		assertEquals(State.SAVED, r.get(0).getState());
		assertEquals(State.NOT_STARTED, r.get(1).getState());
		assertTrue(new File(folder.getRoot(), "a/a.net").isFile());
		assertFalse(new File(folder.getRoot(), "b").exists());
	}

	/** #4141: CC BY asks for the authors, the page, the licence, our changes and no warranty with every copy. */
	@Test
	public void creditsOfABnmaModelHaveItsWholeNotice() throws Exception {
		for (String id : new String[] { "brown-trout", "motion" }) {
			GalleryEntry e = GalleryCatalogue.load().find(id);
			String credits = GalleryBulkDownloader.creditsText(e);
			for (String part : new String[] { e.getModelBy(), e.getSourcePage(), "https://creativecommons.org/licenses/by/3.0/",
					e.getChanges(), "give no warranty", "do not endorse UnBBayes", e.getSha256() }) {
				assertTrue(part + " in " + credits, credits.contains(part));
			}
			assertTrue(credits, !credits.contains("null"));
		}
	}
}
