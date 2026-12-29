package unbbayes.gallery;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.zip.GZIPOutputStream;

import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import unbbayes.gallery.GalleryException.Kind;

/** Issue #1801: the fetch checks the pin before anything is written, and says why it refused. No real network is used. */
public class GalleryFetcherTest {

	private static final String NET = "net Asia { }\nnode A { states = (\"yes\" \"no\"); }\n";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private HttpServer server;
	private byte[] gz;

	@Before
	public void start() throws IOException {
		ByteArrayOutputStream b = new ByteArrayOutputStream();
		try (GZIPOutputStream g = new GZIPOutputStream(b)) {
			g.write(NET.getBytes(StandardCharsets.UTF_8));
		}
		gz = b.toByteArray();
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/ok.net.gz", ex -> {
			ex.sendResponseHeaders(200, gz.length);
			ex.getResponseBody().write(gz);
			ex.close();
		});
		server.createContext("/gone.net.gz", ex -> {
			ex.sendResponseHeaders(404, -1);
			ex.close();
		});
		server.createContext("/error.net.gz", ex -> {
			ex.sendResponseHeaders(500, -1);
			ex.close();
		});
		server.createContext("/big.net.gz", ex -> {
			// a real body over the limit: the fetcher refuses on the Content-Length header, before reading it
			byte[] body = new byte[(int) GalleryFetcher.MAX_DOWNLOAD + 1];
			ex.sendResponseHeaders(200, body.length);
			try {
				ex.getResponseBody().write(body);
			} catch (IOException refused) {
				// the client may hang up once it has read the header
			}
			ex.close();
		});
		server.createContext("/bomb.net.gz", ex -> {
			ByteArrayOutputStream o = new ByteArrayOutputStream();
			try (GZIPOutputStream g = new GZIPOutputStream(o)) {
				byte[] zeros = new byte[1024 * 1024];
				for (int i = 0; i < 65; i++) {
					g.write(zeros);
				}
			}
			ex.sendResponseHeaders(200, o.size());
			ex.getResponseBody().write(o.toByteArray());
			ex.close();
		});
		server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool(r -> {
			Thread t = new Thread(r);
			t.setDaemon(true);
			return t;
		}));
		server.start();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private String url(String path) {
		return "http://127.0.0.1:" + server.getAddress().getPort() + path;
	}

	private GalleryEntry entry(String path, String sha) {
		return new GalleryEntry("t", "Test", url(path), sha, 1, 0, "c", null, null, "s", null, "l", null, null, null);
	}

	private GalleryFetcher fetcher() {
		return new GalleryFetcher(true, 3000);
	}

	@Test
	public void rightPinWritesTheUnpackedNetwork() throws Exception {
		File target = new File(folder.getRoot(), "t.net");
		fetcher().fetch(entry("/ok.net.gz", GalleryFetcher.sha256(gz)), target, null);
		assertArrayEquals(NET.getBytes(StandardCharsets.UTF_8), Files.readAllBytes(target.toPath()));
		assertFalse("no temporary file is left", new File(folder.getRoot(), "t.net.part").exists());
	}

	@Test
	public void wrongPinRefusesAndWritesNothing() throws Exception {
		File target = new File(folder.getRoot(), "t.net");
		try {
			fetcher().fetch(entry("/ok.net.gz", "0000000000000000000000000000000000000000000000000000000000000000"), target, null);
			fail("a mismatch must be refused");
		} catch (GalleryException e) {
			assertEquals(Kind.CHECKSUM_MISMATCH, e.getKind());
			assertTrue(e.getMessage().contains(GalleryFetcher.sha256(gz)));
		}
		assertFalse(target.exists());
		assertEquals(0, folder.getRoot().list().length);
	}

	@Test
	public void freeUrlWithoutPinIsFetchedUnchecked() throws Exception {
		File target = new File(folder.getRoot(), "t.net");
		fetcher().fetch(entry("/ok.net.gz", null), target, null);
		assertTrue(target.isFile());
	}

	@Test
	public void sourceDownIsReported() throws Exception {
		try {
			fetcher().fetch(entry("/gone.net.gz", null), new File(folder.getRoot(), "t.net"), null);
			fail();
		} catch (GalleryException e) {
			assertEquals(Kind.SOURCE_DOWN, e.getKind());
			assertTrue(e.getMessage().contains("404"));
		}
	}

	/** #4141: when we take out one of our own copies, every version says so; a model at its source may only be down. */
	@Test
	public void aCopyThatWeTookOutIsReportedAsGone() throws Exception {
		assertEquals(Kind.GONE, failureOfOurCopy(url("/gone.net.gz")));
		// a server error or no answer at all never says that we took the model out
		assertEquals(Kind.SOURCE_DOWN, failureOfOurCopy(url("/error.net.gz")));
		int free;
		try (java.net.ServerSocket s = new java.net.ServerSocket(0)) {
			free = s.getLocalPort();
		}
		assertEquals(Kind.SOURCE_DOWN, failureOfOurCopy("http://127.0.0.1:" + free + "/a.net"));
		assertEquals(0, folder.getRoot().list().length);
	}

	private Kind failureOfOurCopy(String address) throws IOException {
		String json = "{\"version\":1,\"models\":[{\"id\":\"m\",\"title\":\"M\",\"url\":\"" + address + "\",\"sha256\":\"" + "a".repeat(64)
				+ "\",\"nodes\":1,\"arcs\":0,\"changes\":\"Converted.\"}]}";
		try {
			fetcher().fetch(GalleryCatalogue.parse(new java.io.StringReader(json)).find("m"), new File(folder.getRoot(), "t.net"), null);
		} catch (GalleryException e) {
			return e.getKind();
		}
		throw new AssertionError("nothing failed");
	}

	@Test
	public void unreachableSourceIsReportedAsDown() throws Exception {
		int port = server.getAddress().getPort();
		server.stop(0);
		try {
			fetcher().fetch(new GalleryEntry("t", "T", "http://127.0.0.1:" + port + "/x.net.gz", null, 1, 0, null, null, null, null, null,
					null, null, null, null), new File(folder.getRoot(), "t.net"), null);
			fail();
		} catch (GalleryException e) {
			assertEquals(Kind.SOURCE_DOWN, e.getKind());
		}
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0); // so that stop() has something to stop
	}

	@Test
	public void oversizeDownloadAndGzipBombAreRefused() throws Exception {
		for (String path : new String[] { "/big.net.gz", "/bomb.net.gz" }) {
			try {
				fetcher().fetch(entry(path, null), new File(folder.getRoot(), "t.net"), null);
				fail(path);
			} catch (GalleryException e) {
				assertEquals(path, Kind.TOO_LARGE, e.getKind());
				assertEquals(0, folder.getRoot().list().length);
			}
		}
	}

	@Test
	public void plainHttpIsRefusedByTheDefaultFetcher() throws Exception {
		try {
			new GalleryFetcher().fetch(entry("/ok.net.gz", null), new File(folder.getRoot(), "t.net"), null);
			fail();
		} catch (GalleryException e) {
			assertEquals(Kind.BAD_ADDRESS, e.getKind());
		}
	}

	@Test
	public void cancelStopsTheDownload() throws Exception {
		try {
			fetcher().fetch(entry("/ok.net.gz", null), new File(folder.getRoot(), "t.net"), (read, total) -> false);
			fail();
		} catch (GalleryException e) {
			assertEquals(Kind.CANCELLED, e.getKind());
		}
		assertEquals(0, folder.getRoot().list().length);
	}

	@Test
	public void bundledCatalogueIsWellFormed() throws Exception {
		GalleryCatalogue c = GalleryCatalogue.load();
		assertNotNull(c.find("asia"));
		assertTrue(c.getEntries().size() >= 10);
		java.util.Set<String> ids = new java.util.HashSet<String>();
		for (GalleryEntry e : c.getEntries()) {
			assertTrue(e.getId() + " unique", ids.add(e.getId()));
			// a classic network comes from bnlearn; a model from the BNMA repository is our converted copy (#4141)
			boolean ours = e.getChanges() != null;
			assertTrue(e.getId() + " is https", e.getUrl().startsWith(ours ? "https://raw.githubusercontent.com/UnBBayes/unbbayes/"
					: "https://www.bnlearn.com/"));
			assertTrue(e.getId() + " has a 64-digit pin", e.getSha256().matches("[0-9a-f]{64}"));
			assertNotNull(e.getId() + " has a credit", ours && e.getCitation() == null ? e.getModelBy() : e.getCitation());
			assertNotNull(e.getLicence());
		}
		assertEquals("UnBBayes's own file, LGPL", c.find("asia").getLicence());
	}
}
