package unbbayes.util.extension.install;

import static org.junit.Assert.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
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
	/** stands for the interface thread */
	private final ExecutorService ui = Executors.newSingleThreadExecutor();
	private final HttpServer server;
	private volatile String corrupt = "nothing";
	private volatile String held = "nothing";
	private volatile CountDownLatch gate = new CountDownLatch(0);

	Shelf(Folder folder, String... releases) throws IOException {
		this(folder, null, false, releases);
	}

	/** @param releases as for {@link Folder#list(String...)}, and with <code>@5.1.0</code> after a name for a newer UnBBayes
	 * @param offline whether there is no way to the list */
	Shelf(Folder folder, Blocked blocked, boolean offline, String... releases) throws IOException {
		Map<String, PluginPage> pages = new HashMap<String, PluginPage>();
		JSONObject list = Folder.listText(releases);
		list.getJSONObject("plugins").keySet().forEach(name -> pages.put(name, page(name)));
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
		shelf = new PluginShelf(folder.plugins, folder.others(), Folder.CORE, new PluginDownload(listAddress, address), pages, blocked, ui);
	}

	private static PluginPage page(String name) {
		return PluginPage.read(new JSONObject(("{'format': 1, 'theme': 'learn', 'status': 'supported', 'name': {'en': 'Name of " + name + "', 'pt': 'Nome de " + name
				+ "'}, 'sentence': {'en': 'What " + name + " does.', 'pt': 'O que " + name + " faz.'}}").replace('\'', '"')));
	}

	PluginEntry get(String id) {
		return shelf.getEntries().stream().filter(each -> each.getId().equals(id)).findFirst().get();
	}

	/** Reads the list and waits for all answers. */
	void check() throws Exception {
		run(shelf::check);
	}

	/** Does something on the thread that stands for the interface's, and waits until no versions are compared any more. */
	void run(Runnable work) throws Exception {
		ui.submit(work).get();
		await(() -> shelf.getConnection() != Connection.CHECKING && shelf.in(State.CHECKING).isEmpty());
	}

	void await(BooleanSupplier done) throws Exception {
		long end = System.nanoTime() + 20_000_000_000L;
		while (!ui.submit(done::getAsBoolean).get()) {
			assertTrue("it takes too long", System.nanoTime() < end);
			Thread.sleep(5);
		}
	}

	/** From now on, another file arrives. */
	void corrupt(String file) {
		corrupt = file;
	}

	void repair() {
		corrupt = "nothing";
	}

	/** The next download of this file stops in the middle, until {@link #letGo()}. */
	void hold(String file) {
		gate = new CountDownLatch(1);
		held = file;
	}

	void letGo() {
		held = "nothing";
		gate.countDown();
	}

	void close() {
		letGo();
		try {
			ui.submit(shelf::close).get();
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
		ui.shutdown();
		server.stop(0);
	}
}
