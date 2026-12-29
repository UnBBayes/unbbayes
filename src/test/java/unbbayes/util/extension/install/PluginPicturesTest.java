package unbbayes.util.extension.install;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.net.InetSocketAddress;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;

import javax.imageio.ImageIO;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import com.sun.net.httpserver.HttpServer;

import unbbayes.gui.plugins.ScreenshotReader;
import unbbayes.util.extension.install.PluginInstallException.Kind;

/** The screenshots of a plug-in's page (#4071): which are shown at all, where they come from, and that a wrong one costs nothing else. */
public class PluginPicturesTest {

	private static final Locale EN = Locale.ENGLISH;
	private static final Locale PT = new Locale("pt", "BR");

	@Rule
	public TemporaryFolder root = new TemporaryFolder();

	private final Map<String, byte[]> served = new HashMap<String, byte[]>();
	private int asked;
	private HttpServer server;
	private File kept;
	private PluginPictures<BufferedImage> pictures;

	@Before
	public void start() throws Exception {
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.createContext("/", exchange -> {
			asked++;
			byte[] answer = served.get(exchange.getRequestURI().getPath());
			exchange.sendResponseHeaders(answer == null ? 404 : 200, answer == null ? -1 : answer.length);
			if (answer != null) {
				exchange.getResponseBody().write(answer);
			}
			exchange.close();
		});
		server.start();
		kept = new File(root.getRoot(), "plugin-pictures");
		pictures = pictures("http://127.0.0.1:" + server.getAddress().getPort() + "/");
	}

	private PluginPictures<BufferedImage> pictures(String address) {
		return new PluginPictures<BufferedImage>(new PluginDownload(address + "list", address), kept, Collections.<PluginPage>emptyList(), ScreenshotReader::read);
	}

	@After
	public void stop() {
		server.stop(0);
	}

	private static byte[] png(int width, int height) throws Exception {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, 0x336699);
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		return out.toByteArray();
	}

	/** @return the picture with one byte more behind its end, which no reader looks at */
	private static byte[] withEnd(byte[] png) {
		return Arrays.copyOf(png, png.length + 1);
	}

	/** @return a picture that can be shown and is as long, wide and high. Only its SHA-256 is another one */
	private static byte[] another(byte[] withEnd) throws Exception {
		byte[] other = withEnd.clone();
		other[other.length - 1] ^= 1;
		assertNotNull("it can be shown", ImageIO.read(new java.io.ByteArrayInputStream(other)));
		return other;
	}

	private static String sha256(byte[] bytes) {
		java.security.MessageDigest digest = PluginDownload.sha256();
		digest.update(bytes);
		return PluginDownload.hex(digest);
	}

	private static JSONObject about(byte[] bytes, int width, int height) {
		return new JSONObject().put("sha256", sha256(bytes)).put("size", bytes.length).put("width", width).put("height", height);
	}

	private static JSONObject entry(String caption, Object file) {
		return new JSONObject().put("caption", new JSONObject().put("en", caption).put("pt", caption + " (pt)")).put("file", new JSONObject().put("en", file));
	}

	private static List<PluginScreenshot> read(Locale language, Object... entries) {
		JSONObject text = new JSONObject("{\"format\": 1, \"theme\": \"learn\", \"status\": \"supported\", \"name\": {\"en\": \"One\"}, "
				+ "\"sentence\": {\"en\": \"Does it.\"}}").put("screenshots", new JSONArray(Arrays.asList(entries)));
		PluginPage page = PluginPage.read(text);
		assertNotNull("the rest of the page is there", page);
		assertEquals("Does it.", page.getSentence(language));
		return page.getScreenshots(language);
	}

	private PluginScreenshot serve(byte[] bytes, JSONObject about) {
		served.put("/pictures/" + about.getString("sha256") + ".png", bytes);
		return read(EN, entry("One", about)).get(0);
	}

	private Kind refused(PluginScreenshot wanted) {
		try {
			pictures.get(wanted);
			fail("shown: " + wanted);
			return null;
		} catch (PluginInstallException e) {
			return e.getKind();
		}
	}

	// ---- what is in the list

	/** Each wrong entry is left out, and the good one after it is still there. */
	@Test
	public void aWrongEntryCostsOnlyThatPicture() throws Exception {
		JSONObject good = about(png(8, 5), 8, 5);
		Map<String, Object> wrong = new HashMap<String, Object>();
		wrong.put("no object", "a text");
		wrong.put("nothing", new JSONObject());
		wrong.put("no line", new JSONObject().put("file", new JSONObject().put("en", good)));
		wrong.put("an empty line", entry(" ", good).put("caption", new JSONObject().put("en", " ")));
		wrong.put("a long line", entry("x", good).put("caption", new JSONObject().put("en", String.join("", Collections.nCopies(61, "x")))));
		wrong.put("a line that is a number", entry("x", good).put("caption", new JSONObject().put("en", 5)));
		wrong.put("a path", entry("x", "screenshots/one.png"));
		wrong.put("another kind of file", entry("x", new JSONArray()));
		for (String field : new String[] { "sha256", "size", "width", "height" }) {
			JSONObject without = new JSONObject(good.toString());
			without.remove(field);
			wrong.put("no " + field, entry("x", without));
			wrong.put(field + " is a text", entry("x", new JSONObject(good.toString()).put(field, "many")));
		}
		for (String field : new String[] { "size", "width", "height" }) {
			for (Object value : new Object[] { 0, -1, 1.5, 3000000, 5000000000L }) {
				wrong.put(field + " " + value, entry("x", new JSONObject(good.toString()).put(field, value)));
			}
		}
		wrong.put("too wide", entry("x", new JSONObject(good.toString()).put("width", 2401)));
		wrong.put("sha256 leads elsewhere", entry("x", new JSONObject(good.toString()).put("sha256", "../" + good.getString("sha256").substring(3))));
		wrong.forEach((name, each) -> assertEquals(name, "[Good]",
				read(EN, each, entry("Good", good)).stream().map(PluginScreenshot::getCaption).collect(Collectors.toList()).toString()));
	}

	@Test
	public void theFirstThreeAreShown() throws Exception {
		JSONObject good = about(png(8, 5), 8, 5);
		assertEquals(3, read(EN, entry("1", good), entry("2", good), entry("3", good), entry("4", good)).size());
		assertTrue(read(EN).isEmpty());
	}

	/** A field that a later version brings doesn't matter. */
	@Test
	public void anUnknownFieldIsNoReason() throws Exception {
		assertEquals(1, read(EN, entry("One", about(png(8, 5), 8, 5).put("dark", true)).put("more", 1)).size());
	}

	@Test
	public void thePortuguesePictureOrTheEnglishOne() throws Exception {
		JSONObject both = entry("One", about(png(8, 5), 8, 5));
		assertEquals("One (pt)", read(PT, both).get(0).getCaption());
		assertEquals(8, read(PT, both).get(0).getWidth());
		both.getJSONObject("file").put("pt", about(png(9, 5), 9, 5));
		assertEquals(9, read(PT, both).get(0).getWidth());
		assertEquals(8, read(EN, both).get(0).getWidth());
	}

	// ---- the file

	@Test
	public void itIsLoadedOnceAndKept() throws Exception {
		byte[] png = png(8, 5);
		PluginScreenshot one = serve(png, about(png, 8, 5));
		assertNull("nothing is asked for yet", pictures.find(one));
		assertEquals(0, asked);
		assertEquals(8, pictures.get(one).getWidth());
		assertEquals(1, asked);
		pictures.get(one);
		assertEquals("from the folder", 1, asked);
		assertEquals("[" + sha256(png) + ".png]", Arrays.toString(kept.list()));
		assertNotNull("also without the internet", pictures("http://plugins.invalid/").find(one));
	}

	/** Anybody can change a file in the home folder. */
	@Test
	public void aKeptOneIsComparedAgain() throws Exception {
		byte[] png = withEnd(png(8, 5));
		PluginScreenshot one = serve(png, about(png, 8, 5));
		pictures.get(one);
		byte[] changed = another(png);
		Files.write(new File(kept, sha256(png) + ".png").toPath(), changed);
		assertNull(pictures.find(one));
		assertNotNull(pictures.get(one));
		assertEquals("loaded again", 2, asked);
		assertNotNull("and right again", pictures.find(one));
	}

	/** Each thing that the list says has to fit, and nothing wrong is kept. */
	@Test
	public void whatTheListSaysHasToFit() throws Exception {
		byte[] png = withEnd(png(8, 5));
		JSONObject right = about(png, 8, 5);
		assertEquals("width", Kind.WRONG_FILE, refused(serve(png, new JSONObject(right.toString()).put("width", 9))));
		assertEquals("height", Kind.WRONG_FILE, refused(serve(png, new JSONObject(right.toString()).put("height", 6))));
		assertEquals("shorter", Kind.WRONG_FILE, refused(serve(png, new JSONObject(right.toString()).put("size", png.length + 1))));
		assertEquals("longer", Kind.WRONG_FILE, refused(serve(png, new JSONObject(right.toString()).put("size", png.length - 1))));
		assertEquals("SHA-256", Kind.WRONG_FILE, refused(serve(another(png), right)));
		assertFalse("nothing is kept", kept.exists() && kept.list().length > 0);
	}

	/** A file that never ends is stopped at the size that the list says. */
	@Test(timeout = 20000)
	public void anEndlessFileIsStopped() throws Exception {
		byte[] png = png(8, 5);
		JSONObject about = about(png, 8, 5);
		server.createContext("/pictures/" + about.getString("sha256") + ".png", exchange -> {
			exchange.sendResponseHeaders(200, 0); // it doesn't say how long it is
			try {
				while (true) {
					exchange.getResponseBody().write(png);
				}
			} catch (java.io.IOException e) {
				exchange.close(); // nobody listens any more
			}
		});
		assertEquals(Kind.WRONG_FILE, refused(read(EN, entry("One", about)).get(0)));
	}

	/** A file with the right SHA-256 can still be no picture, or damaged. */
	@Test
	public void noPicture() throws Exception {
		byte[] text = "GIF89a, and more than twenty-four bytes".getBytes("UTF-8");
		assertEquals(Kind.WRONG_FILE, refused(serve(text, about(text, 8, 5))));
		byte[] cut = Arrays.copyOf(png(8, 5), 40);
		assertEquals(Kind.WRONG_FILE, refused(serve(cut, about(cut, 8, 5))));
		byte[] huge = png(8, 5);
		ByteBuffer.wrap(huge).putInt(16, 100000);
		assertEquals("its head says more than the list", Kind.WRONG_FILE, refused(serve(huge, about(huge, 8, 5))));
	}

	@Test
	public void noInternetOrNoPictureThere() throws Exception {
		byte[] png = png(8, 5);
		PluginScreenshot one = read(EN, entry("One", about(png, 8, 5))).get(0);
		assertEquals("nothing at the address", Kind.DOWNLOAD_STOPPED, refused(one));
		pictures = pictures("http://plugins.invalid/");
		assertEquals(Kind.OFFLINE, refused(one));
	}

	/** If it can't be kept, it is shown all the same. */
	@Test
	public void itCannotBeKept() throws Exception {
		Files.write(kept.toPath(), new byte[0]);
		byte[] png = png(8, 5);
		assertNotNull(pictures.get(serve(png, about(png, 8, 5))));
	}

	/** One that came with UnBBayes is found by its SHA-256, and nothing is asked for. The test's own resource stands for it. */
	@Test
	public void itIsInsideUnBBayes() throws Exception {
		String folder = "unbbayes/plugin-pages-for-tests/";
		byte[] png = Files.readAllBytes(new File(getClass().getClassLoader().getResource(folder + "screenshots/one.png").toURI()).toPath());
		JSONObject text = new JSONObject("{\"format\": 1, \"theme\": \"learn\", \"status\": \"supported\", \"name\": {\"en\": \"One\"}, "
				+ "\"sentence\": {\"en\": \"Does it.\"}}").put("screenshots", new JSONArray().put(entry("One", "screenshots/one.png")).put(entry("Two", "screenshots/two.png")));
		PluginPage inside = PluginPage.read(text, folder);
		String address = "http://127.0.0.1:" + server.getAddress().getPort() + "/";
		pictures = new PluginPictures<BufferedImage>(new PluginDownload(address + "list", address), kept, Collections.singleton(inside), ScreenshotReader::read);
		assertNotNull("by its path", pictures.get(inside.getScreenshots(EN).get(0)));
		assertNotNull("by its SHA-256", pictures.get(read(EN, entry("One", about(png, 8, 5))).get(0)));
		assertEquals(0, asked);
		assertFalse("it isn't kept twice", kept.exists());
		assertEquals("the second one isn't inside, and only the list knows its address", Kind.OFFLINE, refused(inside.getScreenshots(EN).get(1)));
	}

	@Test
	public void theAddressIsFixed() {
		assertEquals("https://unbbayes.org/unbbayes/plugin-pages/", PluginDownload.PICTURES);
	}
}
