package unbbayes.util.extension.install;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.File;
import java.io.FilterOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.java.plugin.registry.Version;
import org.java.plugin.standard.StandardPluginLocation;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import unbbayes.util.extension.install.PluginInstallException.Kind;
import unbbayes.util.extension.manager.UnBBayesPluginContextHolder;

/** Gets files from a server on this computer (#4066). Nothing here asks GitHub. */
public class PluginInstallerTest {

	private static final String ID = "unbbayes.learning";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private final Map<String, byte[]> served = new HashMap<String, byte[]>();
	private final Map<String, String> redirects = new HashMap<String, String>();
	private final List<String> asked = Collections.synchronizedList(new ArrayList<String>());
	/** after so many bytes the server hangs up */
	private int most = Integer.MAX_VALUE;
	private HttpServer server;
	private String address;
	private File plugins;

	@Before
	public void start() throws IOException {
		plugins = new File(folder.getRoot(), "5/plugins");
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			String path = exchange.getRequestURI().toString();
			asked.add(path);
			byte[] bytes = served.get(path);
			if (redirects.containsKey(path)) {
				exchange.getResponseHeaders().add("Location", redirects.get(path));
				exchange.sendResponseHeaders(302, -1);
			} else if (bytes == null) {
				exchange.sendResponseHeaders(404, -1);
			} else {
				exchange.sendResponseHeaders(200, bytes.length);
				exchange.getResponseBody().write(bytes, 0, Math.min(most, bytes.length));
			}
			exchange.close();
		});
		server.start();
		address = "http://127.0.0.1:" + server.getAddress().getPort();
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private PluginDownload download() {
		return new PluginDownload(address + "/plugins.json", address + "/releases/");
	}

	private PluginInstaller installer() {
		return new PluginInstaller(plugins, download(), new PluginUnpacker(), new Disk());
	}

	private static byte[] learning(String text) throws IOException {
		return Zips.zip(ID + "-2.0.0/", "", ID + "-2.0.0/plugin.xml", "<plugin/>", ID + "-2.0.0/examples/a.txt", text, "second-1.0/plugin.xml", "<plugin/>");
	}

	/** Puts the ZIP on the server, and in a list. */
	private PluginRelease publish(byte[] zip) throws IOException {
		served.put("/releases/learning-v2.0.0/x.zip", zip);
		return release(address + "/releases/learning-v2.0.0/x.zip", zip);
	}

	private static PluginRelease release(String file, byte[] zip) throws IOException {
		return PluginList.read(Zips.list("'" + ID + "': {'versions': [" + Zips.version("2.0.0", "5.0.0", "'" + ID + "': '2.0.0'", "", file, zip) + "]}"))
				.getNewest(ID, Version.parse("5.0.0"));
	}

	private void refused(Kind kind, PluginInstaller installer, PluginRelease release) throws IOException {
		try {
			installer.prepare(release, null);
			fail("not refused: " + kind);
		} catch (PluginInstallException e) {
			assertEquals(e.getMessage(), kind, e.getKind());
		}
		assertEquals("nothing is left", Collections.emptyList(), files());
	}

	/** Every file below the plug-ins' folder. */
	private List<String> files() throws IOException {
		if (!plugins.exists()) {
			return Collections.emptyList();
		}
		try (Stream<Path> all = Files.walk(plugins.toPath())) {
			return all.filter(Files::isRegularFile).map(each -> plugins.toPath().relativize(each).toString().replace('\\', '/')).sorted()
					.collect(Collectors.toList());
		}
	}

	private static final String READY = ".arriving/ready/" + ID + "-2.0.0/";

	@Test
	public void aPlugin() throws Exception {
		byte[] zip = learning("one");
		List<Long> heard = new ArrayList<Long>();
		File ready = installer().prepare(publish(zip), (done, total) -> {
			assertEquals(zip.length, total);
			return heard.add(done);
		});
		assertEquals(new File(plugins, READY).getCanonicalFile(), ready.getCanonicalFile());
		assertEquals("without the ZIP", Arrays.asList(READY + "files.json", READY + "files/second-1.0/plugin.xml",
				READY + "files/" + ID + "-2.0.0/examples/a.txt", READY + "files/" + ID + "-2.0.0/plugin.xml"), files());
		assertEquals(0, (long) heard.get(0));
		assertEquals(zip.length, (long) heard.get(heard.size() - 1));
		JSONObject note = new JSONObject(new String(Files.readAllBytes(ready.toPath().resolve("files.json")), StandardCharsets.UTF_8));
		assertEquals(ID, note.getString("name"));
		assertEquals("2.0.0", note.getString("version"));
		assertEquals(Zips.sha256("one".getBytes()), note.getJSONObject("files").getString(ID + "-2.0.0/examples/a.txt"));
		assertEquals(3, note.getJSONObject("files").length());
	}

	/** UnBBayes loads what is directly in the folder. What waits there isn't taken for a plug-in. */
	@Test
	public void whatIsReadyIsNoPluginYet() throws Exception {
		installer().prepare(publish(learning("one")), null);
		for (File each : plugins.listFiles()) {
			assertNull(each.getName(), StandardPluginLocation.create(each));
		}
	}

	@Test
	public void theSameVersionAgain() throws Exception {
		installer().prepare(publish(learning("one")), null);
		File ready = installer().prepare(publish(learning("two")), null);
		assertArrayEquals("two".getBytes(), Files.readAllBytes(ready.toPath().resolve("files/" + ID + "-2.0.0/examples/a.txt")));
		assertEquals("only the new one is left", 4, files().size());
		assertEquals(1, new File(plugins, ".arriving").list().length);
	}

	// ---- the SHA-256

	@Test
	public void anotherFileIsNeverUnpacked() throws Exception {
		PluginRelease release = publish(learning("one"));
		boolean[] unpacked = { false };
		PluginInstaller installer = new PluginInstaller(plugins, download(), new PluginUnpacker() {
			@Override
			Map<String, String> unpack(Path zip, Path into) throws PluginInstallException {
				unpacked[0] = true;
				return super.unpack(zip, into);
			}
		}, new Disk());
		served.put("/releases/learning-v2.0.0/x.zip", learning("two")); // as long as the published one
		refused(Kind.WRONG_FILE, installer, release);
		served.put("/releases/learning-v2.0.0/x.zip", learning("a longer text, which doesn't repeat: 0123456789"));
		refused(Kind.WRONG_FILE, installer, release);
		served.put("/releases/learning-v2.0.0/x.zip", "<html>Please sign in</html>".getBytes());
		refused(Kind.WRONG_FILE, installer, release);
		assertFalse(unpacked[0]);
	}

	// ---- where files come from

	/** The SHA-256 fits each time. */
	@Test
	public void onlyFromTheReleases() throws Exception {
		byte[] zip = learning("one");
		served.put("/elsewhere/x.zip", zip);
		for (String file : new String[] { address + "/elsewhere/x.zip", address + "/releases/../elsewhere/x.zip",
				address + "/releases/%2e%2e/elsewhere/x.zip", address + "/releases/a/x.zip?to=/elsewhere/x.zip", address + "/releases/x.zip",
				address.replace("http://", "http://me@") + "/releases/a/x.zip" }) {
			refused(Kind.ADDRESS_REFUSED, installer(), release(file, zip));
		}
		assertEquals("nothing was asked for", Collections.emptyList(), asked);
		assertFalse("and no folder was made", plugins.exists());
	}

	/** The real addresses. No setting changes them: the class has no other way in than its constructor for tests. */
	@Test
	public void theRealAddresses() throws Exception {
		assertEquals("https://unbbayes.org/unbbayes/plugins.json", PluginDownload.LIST);
		String releases = "https://github.com/UnBBayes/unbbayes/releases/download/";
		new PluginDownload().check(release(releases + "learning-v2.0.0/unbbayes.learning-2.0.0-dist.zip", new byte[1]));
		new PluginDownload().check(release(releases + "legacy/plugin-mebn-1.0.0/x.zip", new byte[1]));
		for (String file : new String[] { "https://github.com/somebody/unbbayes/releases/download/v1/x.zip",
				"http://github.com/UnBBayes/unbbayes/releases/download/v1/x.zip", "https://github.com/UnBBayes/unbbayes/archive/x.zip",
				"https://github.com.example.org/UnBBayes/unbbayes/releases/download/v1/x.zip", releases + "v1/x.jar" }) {
			try {
				new PluginDownload().check(release(file, new byte[1]));
				fail(file);
			} catch (PluginInstallException e) {
				assertEquals(Kind.ADDRESS_REFUSED, e.getKind());
			}
		}
	}

	/** GitHub sends a download on to a server of its own. */
	@Test
	public void aRedirectIsFollowedAndTheFileStillChecked() throws Exception {
		PluginRelease release = publish(learning("one"));
		served.put("/storage?key=1", served.remove("/releases/learning-v2.0.0/x.zip"));
		redirects.put("/releases/learning-v2.0.0/x.zip", address + "/storage?key=1");
		installer().prepare(release, null);
		assertEquals(4, files().size());

		stopAndClear();
		served.put("/storage?key=1", learning("two"));
		refused(Kind.WRONG_FILE, installer(), release);
		redirects.put("/storage?key=1", "/storage?key=1");
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		redirects.put("/storage?key=1", "ftp://127.0.0.1/x.zip"); // as from https to http
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		for (String nowhere : new String[] { "http://127.0.0.1:70000/x.zip", "http://127.0.0.1:x/", "http://", "http:x.zip" }) {
			redirects.put("/storage?key=1", nowhere);
			refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		}
		redirects.put("/plugins.json", "http://127.0.0.1:70000/");
		assertEquals(Kind.LIST_UNREADABLE, listRefused(download()));
	}

	private void stopAndClear() throws IOException {
		for (String each : files()) {
			Files.delete(plugins.toPath().resolve(each));
		}
	}

	// ---- what is in the ZIP

	@Test
	public void aNameThatPointsOutside() throws Exception {
		for (String name : new String[] { "../evil.txt", "a/../../evil.txt", "a/../evil.txt", "/evil.txt", "C:/evil.txt", "a\\..\\..\\evil.txt", "a//evil.txt",
				"a/./evil.txt", "a/nul", "a/evil.txt.", "a/evil:stream", "evil.txt" }) {
			refused(Kind.UNSAFE_FILE, installer(), publish(Zips.zip("a/plugin.xml", "<plugin/>", name, "evil")));
			assertFalse(name, new File(folder.getRoot(), "evil.txt").exists());
		}
	}

	@Test
	public void aLink() throws Exception {
		byte[] zip = Zips.zip("a/plugin.xml", "<plugin/>", "a/link", "/etc/passwd");
		refused(Kind.UNSAFE_FILE, installer(), publish(Zips.withModeOfLast(zip, 0120777)));
		installer().prepare(publish(Zips.withModeOfLast(zip, 0100644)), null); // an ordinary file, as a ZIP from Unix has it
		assertEquals(3, files().size());
	}

	/** It is 20 MB of zeros in 20 KB. */
	@Test
	public void aZipThatGrows() throws Exception {
		byte[] zip = Zips.zip("a/plugin.xml", "<plugin/>", "a/large", new String(new char[20 << 20]));
		assertTrue(zip.length < 30000);
		refused(Kind.UNSAFE_FILE, new PluginInstaller(plugins, download(), new PluginUnpacker(10 << 20, 10), new Disk()), publish(zip));
		refused(Kind.UNSAFE_FILE, new PluginInstaller(plugins, download(), new PluginUnpacker(30 << 20, 1), new Disk()), publish(zip));
		new PluginInstaller(plugins, download(), new PluginUnpacker(30 << 20, 2), new Disk()).prepare(publish(zip), null);
		assertEquals(3, files().size());
	}

	@Test
	public void otherStrangeZips() throws Exception {
		refused(Kind.UNSAFE_FILE, installer(), publish(Zips.zip("a/plugin.xml", "<plugin/>", "a/One.txt", "1", "A/one.txt", "2")));
		refused(Kind.UNSAFE_FILE, installer(), publish(Zips.zip("a/plugin.xml", "<plugin/>", "a/b", "1", "a/b/c", "2")));
		refused(Kind.UNSAFE_FILE, installer(), publish(Zips.zip("a/b/plugin.xml", "<plugin/>")));
		refused(Kind.UNSAFE_FILE, installer(), publish("not a ZIP".getBytes()));
	}

	// ---- downloads that stop, and a full disk

	@Test
	public void theDownloadStops() throws Exception {
		PluginRelease release = publish(learning("one"));
		most = 100;
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		most = 0;
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		served.clear();
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
		server.stop(0);
		refused(Kind.DOWNLOAD_STOPPED, installer(), release);
	}

	@Test
	public void theUserCancels() throws Exception {
		try {
			installer().prepare(publish(learning("one")), (done, total) -> done == 0);
			fail("not canceled");
		} catch (PluginInstallException e) {
			assertEquals(Kind.CANCELED, e.getKind());
		}
		assertEquals(Collections.emptyList(), files());
	}

	/** The disk is full while the ZIP is saved, while each file is unpacked, and while the note is written. */
	@Test
	public void theDiskIsFull() throws Exception {
		PluginRelease release = publish(learning("one"));
		for (int full = 1; full <= 5; full++) {
			int last = full;
			int[] count = { 0 };
			refused(Kind.NOT_SAVED, new PluginInstaller(plugins, download(), new PluginUnpacker() {
				@Override
				OutputStream create(Path target) throws IOException {
					OutputStream file = super.create(target);
					return ++count[0] < last ? file : new FilterOutputStream(file) {
						@Override
						public void write(byte[] bytes, int from, int length) throws IOException {
							out.write(bytes, from, length / 2);
							throw new IOException("No space left on device");
						}
					};
				}
			}, new Disk()), release);
			assertEquals("the ZIP, three files and the note", last, count[0]);
		}
	}

	/** What was ready before a failure stays ready. */
	@Test
	public void aFailureLeavesTheOneBefore() throws Exception {
		installer().prepare(publish(learning("one")), null);
		List<String> before = files();
		PluginRelease release = publish(learning("two"));
		most = 100;
		try {
			installer().prepare(release, null);
			fail("not stopped");
		} catch (PluginInstallException e) {
			assertEquals(before, files());
		}
	}

	/** The new one is complete, and can't be moved: on Windows, a virus scanner can hold a file in it. */
	@Test
	public void theLastMoveFails() throws Exception {
		boolean[] held = { true };
		PluginInstaller installer = new PluginInstaller(plugins, download(), new PluginUnpacker(), new Disk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (held[0] && to.toFile().equals(new File(plugins, READY).getAbsoluteFile()) && !from.getFileName().toString().contains(".old")) {
					throw new FileSystemException(from.toString(), null, "used by another process");
				}
				super.move(from, to);
			}
		});
		refused(Kind.NOT_SAVED, installer, publish(learning("one")));
		installer().prepare(publish(learning("one")), null);
		List<String> before = files();
		PluginRelease release = publish(learning("two"));
		try {
			installer.prepare(release, null);
			fail("moved");
		} catch (PluginInstallException e) {
			assertEquals(Kind.NOT_SAVED, e.getKind());
		}
		Path text = plugins.toPath().resolve(READY + "files/" + ID + "-2.0.0/examples/a.txt");
		assertEquals(before, files());
		assertArrayEquals("one".getBytes(), Files.readAllBytes(text));
		held[0] = false;
		installer.prepare(release, null);
		assertEquals(before, files());
		assertArrayEquals("two".getBytes(), Files.readAllBytes(text));
	}

	/** Moving back fails too. The next download puts it back first, however old it is. */
	@Test
	public void theWayBackFailsToo() throws Exception {
		installer().prepare(publish(learning("one")), null);
		List<String> before = files();
		assertTrue(new File(plugins, READY).setLastModified(1000000000000L));
		int[] moves = { 0 };
		Disk failing = new Disk() {
			@Override
			void move(Path from, Path to) throws IOException {
				if (++moves[0] > 1) {
					throw new FileSystemException(from.toString(), null, "used by another process");
				}
				super.move(from, to);
			}
		};
		PluginRelease two = publish(learning("two"));
		for (int i = 0; i < 2; i++) { // the second time, the clean-up can't put it back either, and doesn't delete it
			try {
				new PluginInstaller(plugins, download(), new PluginUnpacker(), failing).prepare(two, null);
				fail("moved");
			} catch (PluginInstallException e) {
				assertEquals(Kind.NOT_SAVED, e.getKind());
			}
			assertFalse(new File(plugins, READY).exists());
			assertEquals("the old one is still there", before.size(), files().size());
		}
		most = 100; // this download fails as well, but the clean-up before it worked
		try {
			installer().prepare(two, null);
			fail("not stopped");
		} catch (PluginInstallException e) {
			assertEquals(before, files());
		}
	}

	/** A file without an end would fill the disk, so it stops where the published one ends. */
	@Test
	public void aFileThatIsLongerThanPublished() throws Exception {
		PluginRelease release = publish(learning("one"));
		served.put("/releases/learning-v2.0.0/x.zip", new byte[2 << 20]);
		long[] most = { 0 };
		try {
			installer().prepare(release, (done, total) -> {
				most[0] = Math.max(most[0], done);
				return true;
			});
			fail("not refused");
		} catch (PluginInstallException e) {
			assertEquals(Kind.WRONG_FILE, e.getKind());
		}
		assertTrue(most[0] + " bytes were saved", most[0] <= release.getSize());
		assertEquals(Collections.emptyList(), files());
	}

	@Test
	public void theFolderCannotBeMade() throws Exception {
		Files.createDirectories(plugins.getParentFile().toPath());
		Files.write(plugins.toPath(), new byte[0]); // a file is in its place
		try {
			installer().prepare(publish(learning("one")), null);
			fail("saved");
		} catch (PluginInstallException e) {
			assertEquals(Kind.NOT_SAVED, e.getKind());
			assertTrue(e.getMessage(), e.getMessage().contains(plugins.getName()));
		}
	}

	/** What a stopped program left goes after a day. A younger one can belong to another UnBBayes that is working. */
	@Test
	public void leftovers() throws Exception {
		File old = new File(plugins, ".arriving/old.part/files/a");
		File young = new File(plugins, ".arriving/young.part/files/a");
		assertTrue(old.mkdirs() && young.mkdirs());
		Files.write(old.toPath().resolve("plugin.xml"), new byte[1]);
		assertTrue(new File(plugins, ".arriving/old.part").setLastModified(System.currentTimeMillis() - 2L * 24 * 3600 * 1000));
		installer().prepare(publish(learning("one")), null);
		assertFalse(new File(plugins, ".arriving/old.part").exists());
		assertTrue(young.exists());
	}

	// ---- the list

	private Kind listRefused(PluginDownload from) {
		try {
			from.readList();
		} catch (PluginInstallException e) {
			return e.getKind();
		}
		fail("there is a list");
		return null;
	}

	/** A missing or unreadable list is never an empty one: there is no list to look for a plug-in in. */
	@Test
	public void theListIsThereOrNot() throws Exception {
		assertEquals("404", Kind.LIST_UNREADABLE, listRefused(download()));
		served.put("/plugins.json", "<html>Please sign in</html>".getBytes());
		assertEquals(Kind.LIST_UNREADABLE, listRefused(download()));
		byte[] good = Zips.list("'" + ID + "': {'versions': []}").getBytes(StandardCharsets.UTF_8);
		served.put("/plugins.json", good);
		assertEquals("[" + ID + "]", download().readList().getNames().toString());
		most = good.length / 2;
		assertEquals("half of it", Kind.LIST_UNREADABLE, listRefused(download()));
		most = Integer.MAX_VALUE;
		served.put("/plugins.json", "{\"format\": 2}".getBytes());
		assertEquals(Kind.LIST_TOO_NEW, listRefused(download()));
		server.stop(0);
		assertEquals("no server answers", Kind.LIST_UNREADABLE, listRefused(download()));
		assertEquals("no such name anywhere", Kind.OFFLINE, listRefused(new PluginDownload("http://plugins.invalid/plugins.json", address)));
	}

	// ---- the folder

	@Test
	public void eachMajorVersionHasItsOwnFolder() {
		String home = System.getProperty("user.home");
		String chosen = System.getProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
		try {
			System.clearProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
			assertEquals(new File(home, ".unbbayes/5/plugins"), PluginInstaller.getFolder(5));
			assertEquals("UnBBayes 4 keeps its own", new File(home, ".unbbayes/plugins"), UnBBayesPluginContextHolder.newInstance().getUserPluginsDirectory());
			System.setProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY, plugins.getPath());
			assertEquals(plugins, PluginInstaller.getFolder(5));
		} finally {
			if (chosen == null) {
				System.clearProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY);
			} else {
				System.setProperty(UnBBayesPluginContextHolder.USER_PLUGINS_PROPERTY, chosen);
			}
		}
	}
}
