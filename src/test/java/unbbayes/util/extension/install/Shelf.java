package unbbayes.util.extension.install;

import static org.junit.Assert.assertTrue;

import java.io.File;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.FutureTask;
import java.util.function.BooleanSupplier;

import org.java.plugin.registry.Version;
import org.json.JSONObject;

import com.sun.net.httpserver.HttpServer;

import unbbayes.util.extension.install.PluginEntry.State;
import unbbayes.util.extension.install.PluginShelf.Blocked;
import unbbayes.util.extension.install.PluginShelf.Connection;

/** A {@link PluginShelf} with a server on this computer, for tests, also for those of the window. */
public final class Shelf {

	private static final String REAL = "http://127.0.0.1:";

	public final PluginShelf shelf;
	/** the interface thread, or one that stands for it */
	private final Executor ui;
	private final HttpServer server;
	private final Folder folder;
	private volatile String corrupt = "nothing";
	private volatile String held = "nothing";
	private volatile CountDownLatch gate = new CountDownLatch(0);
	private volatile Blocked blocked;
	private volatile boolean anotherOpen;
	/** stands for the other programs and the disk */
	private final PluginShelf.Around around = new PluginShelf.Around() {
		@Override
		public Blocked getBlocked() {
			return blocked;
		}

		@Override
		public boolean isAnotherOpen() {
			return anotherOpen;
		}
	};

	Shelf(Folder folder, String... releases) throws IOException {
		this(folder, null, false, releases);
	}

	/** @param releases as for {@link Folder#list(String...)}, and with <code>@5.1.0</code> after a name for a newer UnBBayes
	 * @param offline whether there is no way to the list */
	Shelf(Folder folder, Blocked blocked, boolean offline, String... releases) throws IOException {
		this(folder, blocked, offline, null, daemon(), releases);
	}

	/** @param texts for each plug-in; null for simple ones */
	Shelf(Folder folder, Blocked blocked, boolean offline, Map<String, PluginPage> texts, Executor ui, String... releases) throws IOException {
		this(folder, blocked, offline, texts, new HashMap<String, JSONObject>(), ui, releases);
	}

	/** @param news what is new in each version, by name of the plug-in, for the list */
	private Shelf(Folder folder, Blocked blocked, boolean offline, Map<String, PluginPage> texts, Map<String, JSONObject> news, Executor ui, String... releases)
			throws IOException {
		this.ui = ui;
		this.folder = folder;
		setAround(blocked, blocked == Blocked.ANOTHER_OPEN);
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		JSONObject list = Folder.listText(releases);
		list.getJSONObject("plugins").keySet().forEach(name -> pages.put(name, page(name)));
		news.forEach((name, versions) -> list.getJSONObject("plugins").getJSONObject(name).getJSONArray("versions").forEach(each -> {
			JSONObject version = (JSONObject) each;
			version.put("whatsNew", versions.optJSONObject(version.getString("version")));
		}));
		if (texts != null) {
			pages.putAll(texts);
		}
		server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
		server.setExecutor(Executors.newCachedThreadPool());
		String address = REAL + server.getAddress().getPort() + "/";
		String text = list.toString().replace(Folder.ADDRESS, address);
		server.createContext("/", exchange -> {
			String path = exchange.getRequestURI().getPath();
			byte[] answer = path.equals("/list") ? text.getBytes(java.nio.charset.StandardCharsets.UTF_8) : Folder.SERVED.get(path);
			byte[] sent = path.contains(corrupt) ? new byte[answer.length] : answer;
			exchange.sendResponseHeaders(200, sent.length);
			int first = path.contains(held) ? sent.length / 2 : sent.length;
			exchange.getResponseBody().write(sent, 0, first);
			exchange.getResponseBody().flush();
			try {
				if (first < sent.length) {
					gate.await();
				}
			} catch (InterruptedException e) {
				Thread.currentThread().interrupt();
			}
			exchange.getResponseBody().write(sent, first, sent.length - first);
			exchange.close();
		});
		server.start();
		String listAddress = offline ? "http://plugins.invalid/plugins.json" : address + "list";
		shelf = new PluginShelf(folder.plugins, folder.others(), Folder.CORE, new PluginDownload(listAddress, address), pages, new File(folder.plugins.getParentFile(), "plugin-pictures"),
				unbbayes.gui.plugins.ScreenshotReader::read, around, ui);
	}

	private static Executor daemon() {
		return Executors.newSingleThreadExecutor(work -> {
			Thread thread = new Thread(work, "for the interface");
			thread.setDaemon(true);
			return thread;
		});
	}

	/**
	 * For the tests of the window: UnBBayes 5 with old plug-ins, as in the first picture of the design. Four can be updated, and two of the
	 * others aren't in use. The interface thread is the real one.
	 * @param texts in both languages, by name of the plug-in: the theme, <code>supported</code> or <code>experimental</code>, and for each
	 *            language the name and the sentence. There is one for each plug-in; if it is a text more, that one is what it also needs
	 */
	public static Shelf drawn(File root, Map<String, String[]> texts, boolean offline, Blocked blocked) throws IOException {
		return drawn(root, texts, new HashMap<String, JSONObject>(), offline, blocked);
	}

	/**
	 * The same with pages.
	 * @param more what else is in <code>page.json</code>, by name of the plug-in. What is new stands in <code>whatsNew</code>, by version
	 */
	public static Shelf drawn(File root, Map<String, String[]> texts, Map<String, JSONObject> more, boolean offline, Blocked blocked) throws IOException {
		Map<String, JSONObject> news = new HashMap<String, JSONObject>();
		Folder folder = new Folder(root);
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		List<String> releases = new ArrayList<String>();
		texts.forEach((name, text) -> {
			JSONObject page = new JSONObject().put("format", 1).put("theme", text[0]).put("status", text[1])
					.put("name", new JSONObject().put("en", text[2]).put("pt", text[4])).put("sentence", new JSONObject().put("en", text[3]).put("pt", text[5]));
			if (text.length > 6) {
				page.put("alsoNeeds", new JSONObject().put("beforeInstall", new JSONObject().put("en", text[6]).put("pt", text[7])));
			}
			JSONObject others = more.getOrDefault(name, new JSONObject());
			others.keySet().stream().filter(key -> !key.equals("whatsNew")).forEach(key -> page.put(key, others.get(key)));
			if (others.has("whatsNew")) {
				news.put(name, others.getJSONObject("whatsNew"));
			}
			pages.put(name, PluginPage.read(page));
			String needs = name.equals("unbbayes.datamining") ? ", unbbayes.learning 2.1.0" : "";
			releases.add(name + "!, 2.0.0" + needs);
			if (UPDATED.contains(name)) {
				releases.add(name + (name.equals("unbbayes.prs.mebn") ? "+" : "!") + ", 2.1.0");
			}
			if (text[1].equals("supported") || name.equals("unbbayes.model.umpst")) {
				try {
					Folder.unzip(folder.program, name, Folder.manifest(name, "2.0.0", "5.0.0"));
				} catch (IOException e) {
					throw new java.io.UncheckedIOException(e);
				}
			}
		});
		Folder.unzip(folder.program, "unbbayes.metaphor-1.3.2", Folder.manifest("unbbayes.metaphor", "1.3.2", "4.0.0"));
		Folder.unzip(folder.plugins, "River flow-1.0.2", Folder.manifest("River.flow", "1.0.2", "4.0.0"));
		Folder.unzip(folder.plugins, "Soil moisture-1.4.0", Folder.manifest("Soil.moisture", "1.4.0", "5.0.0"));
		return new Shelf(folder, blocked, offline, pages, news, java.awt.EventQueue::invokeLater, releases.toArray(new String[0]));
	}

	private static PluginPage page(String[] text) {
		return PluginPage.read(new JSONObject().put("format", 1).put("theme", text[0]).put("status", text[1])
				.put("name", new JSONObject().put("en", text[2]).put("pt", text[4])).put("sentence", new JSONObject().put("en", text[3]).put("pt", text[5])));
	}

	/**
	 * A ZIP made for UnBBayes 4 with a plug-in and a helper in it, unzipped in the folder, and a newer one in the list: the shape of MEBN 1.26.0
	 * (#4729). Only the list says that the two folders are one ZIP.
	 */
	public static Shelf oldWithHelper(File root, String version) throws IOException {
		Folder folder = new Folder(root);
		Folder.unzip(folder.getShared(), "models", Folder.manifest("models", version, "4.0.0"));
		Folder.unzip(folder.getShared(), "part.models-" + version, Folder.manifest("part.models", version, "4.0.0", "models " + version));
		return new Shelf(folder, null, false, null, java.awt.EventQueue::invokeLater, "models, 2.0.0");
	}

	/**
	 * A UnBBayes 5 that starts with five plug-ins made for UnBBayes 4 in the folder that UnBBayes 4 uses, four of which have a version for UnBBayes 5
	 * (#4072).
	 * @param texts as for {@link #drawn}
	 * @param oldMebn whether an old MEBN is there too, which the one that came with UnBBayes replaces
	 */
	public static Shelf fiveOld(File root, Map<String, String[]> texts, boolean oldMebn, boolean offline) throws IOException {
		Folder folder = new Folder(root);
		String[][] old = { { "unbbayes.datamining", "1.3.2" }, { "unbbayes.prs.medg", "0.1.1" }, { "unbbayes.metaphor", "1.3.2" },
				{ "unbbayes.model.umpst", "1.2.2" }, { "River.flow", "1.0.2" } };
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		List<String> releases = new ArrayList<String>();
		for (String[] each : old) {
			Folder.unzip(folder.getShared(), each[0] + "-" + each[1], Folder.manifest(each[0], each[1], "4.0.0"));
			if (texts.containsKey(each[0])) {
				pages.put(each[0], page(texts.get(each[0])));
				releases.add(each[0] + "!, 2.0.0");
			}
		}
		if (oldMebn) {
			pages.put("unbbayes.prs.mebn", page(texts.get("unbbayes.prs.mebn")));
			Folder.unzip(folder.program, "unbbayes.prs.mebn-2.0.0", Folder.manifest("unbbayes.prs.mebn", "2.0.0", "5.0.0"));
			Folder.unzip(folder.getShared(), "unbbayes.prs.mebn-1.24.0", Folder.manifest("unbbayes.prs.mebn", "1.24.0", "4.0.0"));
			releases.add("unbbayes.prs.mebn!, 2.0.0");
		}
		return new Shelf(folder, null, offline, pages, java.awt.EventQueue::invokeLater, releases.toArray(new String[0]));
	}

	/** A plug-in that UnBBayes 5 has installed, with an older copy of UnBBayes 4 that stays when it is removed. */
	public static Shelf removedWithACopyOfUnBBayes4(File root, Map<String, String[]> texts) throws IOException {
		Folder folder = new Folder(root);
		String name = "unbbayes.metaphor";
		folder.install(Folder.list(name + ", 2.0.0"), name + " 2.0.0");
		Folder.unzip(folder.getShared(), name + "-1.3.2", Folder.manifest(name, "1.3.2", "4.0.0"));
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		pages.put(name, page(texts.get(name)));
		return new Shelf(folder, null, false, pages, java.awt.EventQueue::invokeLater, name + ", 2.0.0");
	}

	/** Puts a picture on the server. @return what the list says about it */
	public static JSONObject picture(java.awt.image.BufferedImage image) throws IOException {
		java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
		javax.imageio.ImageIO.write(image, "png", bytes);
		String sha256 = Zips.sha256(bytes.toByteArray());
		Folder.SERVED.put("/pictures/" + sha256 + ".png", bytes.toByteArray());
		return new JSONObject().put("sha256", sha256).put("size", bytes.size()).put("width", image.getWidth()).put("height", image.getHeight());
	}

	/** Unzips a plug-in into the user's folder before the window opens. @param author null for one that names nobody */
	public static void unzip(File root, String id, String version, String core, String author) throws IOException {
		String manifest = Folder.manifest(id, version, core);
		Folder.unzip(new Folder(root).plugins, id + "-" + version, author == null ? manifest : manifest.replace("<plugin id=", "<plugin vendor=\"" + author + "\" id="));
	}

	/**
	 * For the tests of the window: a few simple plug-ins.
	 * @param installed those that the user has, such as <code>base 2.0.0</code>
	 * @param before the releases when they were installed, as for {@link Folder#list(String...)}
	 * @param releases what is published now
	 */
	public static Shelf simple(File root, String[] installed, String[] before, String... releases) throws IOException {
		Folder folder = new Folder(root);
		folder.install(Folder.list(before), installed);
		return new Shelf(folder, null, false, null, java.awt.EventQueue::invokeLater, releases);
	}

	/** Puts one into the folder that UnBBayes 4 uses too. */
	public static void unzipShared(File root, String id, String version, String core) throws IOException {
		Folder.unzip(new Folder(root).getShared(), id + "-" + version, Folder.manifest(id, version, core));
	}

	/** What the next window finds after a start that didn't make every change. */
	public static final class Start {

		private final Folder folder;
		private final PluginList before;

		/** @param installed those that the user has, from these releases */
		public Start(File root, String[] installed, String... releases) throws IOException {
			folder = new Folder(root);
			before = Folder.list(releases);
			if (installed.length > 0) {
				folder.install(before, installed);
			}
		}

		/** Something is updated or installed at the next start. */
		public Start add(String... wanted) throws IOException {
			folder.add(before, wanted);
			return this;
		}

		public Start remove(String name) throws IOException {
			WaitingChanges waiting = folder.waiting();
			waiting.remove(waiting.getSet().getCopy(name));
			waiting.save();
			return this;
		}

		/** Somebody deletes what was downloaded. */
		public Start delete(String nameAndVersion) {
			PluginInstaller.deleteQuietly(getArriving("ready/" + nameAndVersion.replace(' ', '-')));
			return this;
		}

		/** Writes down why changes weren't made, as the start does. @param names all that weren't made */
		public Start fail(WaitingChange.Failure why, String... names) throws IOException {
			List<WaitingChange> all = new ArrayList<WaitingChange>();
			for (WaitingChange each : WaitingChanges.read(getArriving(""))) {
				all.add(Arrays.asList(names).contains(each.getName()) ? each.withFailure(why) : each);
			}
			WaitingChanges.write(new Disk(), getArriving(""), all);
			return this;
		}

		/** Starts UnBBayes. */
		public Start start() throws IOException {
			folder.restart();
			return this;
		}

		/** Starts it, and no folder can be moved from this move on. */
		public Start start(int from) throws IOException {
			int[] count = { 0 };
			folder.restart(new Disk() {
				@Override
				void move(java.nio.file.Path source, java.nio.file.Path to) throws IOException {
					if (++count[0] >= from) {
						throw new java.nio.file.FileSystemException(source.toString());
					}
					super.move(source, to);
				}
			});
			return this;
		}

		/** Starts one of another version. */
		public Start start(String unbbayes) throws IOException {
			PluginExchange.run(folder.plugins, folder.others(), Version.parse(unbbayes), true, new Disk());
			return this;
		}

		/** Damages a file in <code>.arriving</code>, or makes it. */
		public Start damage(String file) throws IOException {
			java.nio.file.Files.write(getArriving(file), "{".getBytes());
			return this;
		}

		/** Puts a folder beside the installed ones. */
		public Start unzip(String id, String version, String core, String... needs) throws IOException {
			Folder.unzip(folder.plugins, id + "-" + version, Folder.manifest(id, version, core, needs));
			return this;
		}

		private java.nio.file.Path getArriving(String name) {
			return folder.plugins.toPath().resolve(PluginInstaller.ARRIVING).resolve(name);
		}

		public File getFolder() {
			return folder.plugins;
		}

		/** Opens the window. @param texts for some plug-ins, as they are in <code>page.json</code>; mostly empty */
		public Shelf open(Map<String, String> texts, boolean offline, String... releases) throws IOException {
			Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
			texts.forEach((name, text) -> pages.put(name, PluginPage.read(new JSONObject(text))));
			return new Shelf(folder, null, offline, pages, java.awt.EventQueue::invokeLater, releases);
		}

		public Shelf open(String... releases) throws IOException {
			return open(new HashMap<String, String>(), false, releases);
		}

		public Shelf open(Blocked blocked, String... releases) throws IOException {
			return new Shelf(folder, blocked, false, null, java.awt.EventQueue::invokeLater, releases);
		}

		/** Adds one change to those that wait, although it doesn't fit. */
		public Start addAnyway(String nameAndVersion) throws IOException {
			PluginRelease release = Folder.release(before, nameAndVersion);
			folder.prepare(release);
			List<WaitingChange> all = new ArrayList<WaitingChange>(WaitingChanges.read(getArriving("")));
			PluginCopy old = folder.waiting().getSet().getCopy(release.getName());
			all.add(new WaitingChange(release.getName(), release.getName(), old == null ? null : old.getVersion(), null, release, true, new ArrayList<String>(),
					new ArrayList<String>(), null));
			WaitingChanges.write(new Disk(), getArriving(""), all);
			return this;
		}

		public Start write(String file, String text) throws IOException {
			java.nio.file.Files.createDirectories(getArriving(""));
			PluginInstaller.deleteQuietly(getArriving(file));
			java.nio.file.Files.write(getArriving(file), text.getBytes());
			return this;
		}
	}

	/** Makes it one without versions that work together, although not every way was tried. */
	public void findNoWay(String id) {
		get(id).state = PluginEntry.State.NO_WAY;
		get(id).everyWayTried = false;
	}

	/** Makes it one whose installation of an older version failed. */
	public void failWith(String id, String version) {
		PluginEntry entry = get(id);
		entry.failure = PluginInstallException.Kind.DOWNLOAD_STOPPED;
		entry.failed = shelf.getRelease(id, version);
	}

	public void setConnection(Connection connection) {
		shelf.setConnection(connection);
	}

	private static final List<String> UPDATED = Arrays.asList("unbbayes.learning", "unbbayes.prs.mebn", "unbbayes.model.umpst");

	private static PluginPage page(String name) {
		return PluginPage.read(new JSONObject(("{'format': 1, 'theme': 'learn', 'status': 'supported', 'name': {'en': 'Name of " + name + "', 'pt': 'Nome de " + name
				+ "'}, 'sentence': {'en': 'What " + name + " does.', 'pt': 'O que " + name + " faz.'}}").replace('\'', '"')));
	}

	public PluginEntry get(String id) {
		return shelf.getEntries().stream().filter(each -> each.getId().equals(id)).findFirst().get();
	}

	/** Reads the list and waits for all answers. */
	public void check() throws Exception {
		run(shelf::check);
	}

	/** Does something on the thread that stands for the interface's, and waits until no versions are compared any more. */
	public void run(Runnable work) throws Exception {
		submit(work);
		await(() -> shelf.getConnection() != Connection.CHECKING && shelf.in(State.CHECKING).isEmpty());
	}

	public void await(BooleanSupplier done) throws Exception {
		long end = System.nanoTime() + 20_000_000_000L;
		while (!isSo(done)) {
			assertTrue("it takes too long", System.nanoTime() < end);
			Thread.sleep(5);
		}
	}

	private void submit(Runnable work) throws Exception {
		FutureTask<Void> task = new FutureTask<Void>(work, null);
		ui.execute(task);
		task.get();
	}

	private boolean isSo(BooleanSupplier done) throws Exception {
		FutureTask<Boolean> task = new FutureTask<Boolean>(done::getAsBoolean);
		ui.execute(task);
		return task.get();
	}

	/** Makes the changes that waited, as the next start does. @return what the user's folder has then */
	public String restart() throws IOException {
		folder.restart();
		return folder.installed();
	}

	/** What the other programs and the disk allow from now on. The window looks once a second. */
	public void setAround(Blocked next, boolean another) {
		anotherOpen = another;
		blocked = next;
	}

	/** From now on, another file arrives. */
	public void corrupt(String file) {
		corrupt = file;
	}

	public void repair() {
		corrupt = "nothing";
	}

	/** The next download of this file stops in the middle, until {@link #letGo()}. */
	public void hold(String file) {
		gate = new CountDownLatch(1);
		held = file;
	}

	public void letGo() {
		held = "nothing";
		gate.countDown();
	}

	/** After the window is closed: waits until its last download has ended, and until the interface thread has heard of it. */
	void awaitDownloads() throws Exception {
		shelf.awaitDownloads();
		submit(() -> { });
	}

	/** Closes only the window: a download that is held stays so, and its server goes on. */
	void closeWindow() throws Exception {
		submit(shelf::close);
	}

	public void close() {
		letGo();
		try {
			submit(shelf::close);
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		server.stop(0);
	}
}
