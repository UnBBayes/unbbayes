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
		this.ui = ui;
		this.folder = folder;
		setAround(blocked, blocked == Blocked.ANOTHER_OPEN);
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		JSONObject list = Folder.listText(releases);
		list.getJSONObject("plugins").keySet().forEach(name -> pages.put(name, page(name)));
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
		shelf = new PluginShelf(folder.plugins, folder.others(), Folder.CORE, new PluginDownload(listAddress, address), pages, around, ui);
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
		Folder folder = new Folder(root);
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		List<String> releases = new ArrayList<String>();
		texts.forEach((name, text) -> {
			JSONObject page = new JSONObject().put("format", 1).put("theme", text[0]).put("status", text[1])
					.put("name", new JSONObject().put("en", text[2]).put("pt", text[4])).put("sentence", new JSONObject().put("en", text[3]).put("pt", text[5]));
			if (text.length > 6) {
				page.put("alsoNeeds", new JSONObject().put("beforeInstall", new JSONObject().put("en", text[6]).put("pt", text[7])));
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
		return new Shelf(folder, blocked, offline, pages, java.awt.EventQueue::invokeLater, releases.toArray(new String[0]));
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

	/** Makes it one without versions that work together, although not every way was tried. */
	public void findNoWay(String id) {
		get(id).state = PluginEntry.State.NO_WAY;
		get(id).everyWayTried = false;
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
