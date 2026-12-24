package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import unbbayes.actions.AbstractAction;
import unbbayes.actions.Action;
import unbbayes.actions.ActionRegistry;
import unbbayes.actions.ActionResult;
import unbbayes.actions.Args;
import unbbayes.actions.DataLearner;
import unbbayes.actions.DataTable;
import unbbayes.actions.LearningActions;
import unbbayes.actions.NetworkSession;
import unbbayes.actions.Schema;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

/**
 * The server's limits for the learning tools (#736): a time limit of their own, the size of the
 * data, and files read only inside the {@code --root} folders. The learner here is a stub that
 * sleeps, or waits until the test releases it, so no test needs the Learning jar or much data.
 */
public class LearningLimitsTest {

	/** How long the tests wait for something that should happen at once; never reached when they pass. */
	private static final long WAIT_SECONDS = 30;

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	/** The --root folder; its sibling {@link #outside} is not allowed. */
	private Path root;
	private Path outside;
	private final StubLearner learner = new StubLearner();
	private HttpTransport transport;

	/** Sleeps, or ignores its cancel until released, as a long search between two checks would. */
	private static final class StubLearner implements DataLearner {
		/** How long each run sleeps, in ms. */
		private volatile long sleepMillis;
		/** When set, a run waits for it, whatever its cancel flag and interrupts say. */
		private volatile CountDownLatch hold;
		private volatile Thread thread;

		private void work() {
			thread = Thread.currentThread();
			CountDownLatch latch = hold;
			long end = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(sleepMillis);
			while (latch != null ? latch.getCount() > 0 : System.nanoTime() < end) {
				try {
					Thread.sleep(5);
				} catch (InterruptedException e) {
					// goes on, like a learner that has not looked yet
				}
			}
		}

		@Override
		public List<String> getAlgorithms() {
			return Collections.singletonList("Stub");
		}

		@Override
		public Learned learn(DataTable data, Request request, BooleanSupplier cancelled) {
			work();
			ProbabilisticNetwork net = new ProbabilisticNetwork("learned");
			for (int c = 0; c < data.getColumns().size(); c++) {
				ProbabilisticNode node = new ProbabilisticNode();
				node.setName(data.getColumns().get(c));
				for (String state : data.getStates(c)) {
					node.appendState(state);
				}
				node.getProbabilityFunction().addVariable(node);
				for (int s = 0; s < node.getStatesSize(); s++) {
					node.getProbabilityFunction().setValue(s, 1f / node.getStatesSize());
				}
				net.addNode(node);
			}
			return new Learned(net, null);
		}

		@Override
		public JSONObject fit(ProbabilisticNetwork network, DataTable data, double priorWeight,
				BooleanSupplier cancelled) {
			work();
			return new JSONObject().put("fitted", new JSONArray());
		}
	}

	/** Waits until the learner's latch opens: a step of a batch that no learning limit covers. */
	private final class Block extends AbstractAction {
		private final CountDownLatch release;

		Block(CountDownLatch release) {
			super("block", "Test only: waits until the test releases it.", Schema.object(), true);
			this.release = release;
		}

		@Override
		protected ActionResult run(NetworkSession session, Args args) {
			while (release.getCount() > 0) {
				try {
					release.await(WAIT_SECONDS, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					// inference would go on regardless, and so does this
				}
			}
			return ok("released", new JSONObject(), false);
		}
	}

	@Before
	public void setUp() throws Exception {
		root = folder.newFolder("root").toPath().toRealPath();
		outside = folder.newFolder("outside").toPath().toRealPath();
	}

	@After
	public void tearDown() throws Exception {
		if (learner.hold != null) {
			learner.hold.countDown();
		}
		if (transport != null) {
			transport.stop();
		}
	}

	private ServerConfig config(String... options) {
		List<String> args = new ArrayList<String>(Arrays.asList("--root", root.toString()));
		args.addAll(Arrays.asList(options));
		return ServerConfig.parse(args.toArray(new String[0]), Collections.<String, String>emptyMap());
	}

	/** The tools with the stub learner's three actions, as with the Learning jar beside the server. */
	private McpTools tools(ServerConfig config, Action... more) throws Exception {
		ActionRegistry registry = ActionRegistry.standard();
		for (Action action : LearningActions.all(learner)) {
			registry.register(action);
		}
		for (Action action : more) {
			registry.register(action);
		}
		return new McpTools(config, registry);
	}

	/** A network with the yes/no node Rain and the data set "data" about it; returns the network's id. */
	private static String rain(McpTools tools) {
		String id = ok(tools.call("new_network", new JSONObject().put("name", "weather"))).getString("network");
		ok(tools.call("add_node", new JSONObject().put("name", "Rain").put("states",
				new JSONArray().put("yes").put("no"))));
		ok(tools.call("load_data", rows("data", 2)));
		return id;
	}

	/** load_data arguments: {@code count} rows of the column Rain, "yes" and "no" in turn. */
	private static JSONObject rows(String name, int count) {
		JSONArray rows = new JSONArray();
		for (int r = 0; r < count; r++) {
			rows.put(new JSONArray().put(r % 2 == 0 ? "yes" : "no"));
		}
		return new JSONObject().put("name", name).put("columns", new JSONArray().put("Rain")).put("rows", rows);
	}

	private static JSONObject ok(JSONObject result) {
		assertTrue(result.toString(), result.getBoolean("ok"));
		return result;
	}

	private static JSONObject error(String code, JSONObject result) {
		assertFalse(result.toString(), result.getBoolean("ok"));
		assertEquals(result.toString(), code, result.getJSONObject("error").getString("code"));
		return result.getJSONObject("error");
	}

	private static JSONObject none() {
		return new JSONObject();
	}

	// ------------------------------------------------------------------------------------
	// the time limit

	/** A learner that needs longer than --timeout-seconds finishes, alone and in a batch. */
	@Test
	public void testLearningMayTakeLongerThanTheOrdinaryLimit() throws Exception {
		McpTools tools = tools(config().withTimeoutMillis(400));
		rain(tools);
		learner.sleepMillis = 700;
		ok(tools.call("fit_cpts", none()));
		ok(tools.call("batch", new JSONObject().put("actions", new JSONArray()
				.put(new JSONObject().put("action", "fit_cpts").put("args", none())))));
		// the steps as JSON text, as small models often write them (#651)
		ok(tools.call("batch", new JSONObject().put("actions", "[{'action': 'fit_cpts'}]")));
		ok(tools.call("learn_network", none()));
	}

	/**
	 * Past --learn-timeout-seconds the call fails, the network is open and unchanged, the other
	 * tools work, and another learning call is busy until the learner has ended.
	 */
	@Test
	public void testLearningTimeoutLeavesTheNetworkOpenAndTheServerWorking() throws Exception {
		for (String tool : new String[] {"learn_network", "fit_cpts"}) {
			McpTools tools = tools(config("--learn-timeout-seconds", "1"));
			String id = rain(tools);
			String before = ok(tools.call("describe_network", none())).toString();
			learner.hold = new CountDownLatch(1);

			String message = error(McpTools.TIMEOUT, tools.call(tool, none())).getString("message");
			assertTrue(message, message.contains("within 1 s") && message.contains("nothing was changed"));

			assertTrue(tool + " closed the network", tools.openIds().contains(id));
			assertTrue("the learner still runs", learner.thread.isAlive());
			assertEquals(before, ok(tools.call("describe_network", none())).toString());
			ok(tools.call("query", none()));
			ok(tools.call("new_network", new JSONObject().put("name", "other")));
			// on any network, since the learners of all of them share the one worker
			JSONObject onFirst = new JSONObject().put("network", id);
			error(McpTools.BUSY, tools.call("fit_cpts", onFirst));
			error(McpTools.BUSY, tools.call("learn_network", onFirst));

			learner.hold.countDown();
			learner.thread.join(TimeUnit.SECONDS.toMillis(WAIT_SECONDS));
			ok(tools.call("fit_cpts", onFirst));
			ok(tools.call("learn_network", onFirst));
			learner.hold = null;
		}
	}

	/** The server's own limit still stops a call that hangs outside the learner, and names both options. */
	@Test
	public void testServerLimitStillHoldsForABatchThatLearns() throws Exception {
		CountDownLatch release = new CountDownLatch(1);
		McpTools tools = tools(config("--learn-timeout-seconds", "1").withTimeoutMillis(200), new Block(release));
		try {
			String id = rain(tools);
			String message = error(McpTools.TIMEOUT, tools.call("batch", new JSONObject().put("actions", new JSONArray()
					.put(new JSONObject().put("action", "fit_cpts"))
					.put(new JSONObject().put("action", "block"))))).getString("message");
			assertTrue(message, message.contains("1.2 s (--timeout-seconds plus --learn-timeout-seconds)"));
			assertFalse(tools.openIds().contains(id));
			error(McpTools.BUSY, tools.call("new_network", none().put("name", "next")));
		} finally {
			release.countDown();
		}
		assertTrue(tools.awaitAbandoned(TimeUnit.SECONDS.toMillis(WAIT_SECONDS)));
	}

	/** With a learner the instructions say how to use it, except with --read-only, which hides its tools. */
	@Test
	public void testInstructionsSayWhetherTheServerCanLearn() throws Exception {
		assertEquals(McpServer.INSTRUCTIONS + McpTools.LEARNING_INSTALLED, tools(config()).instructions());
		McpTools readOnly = tools(config("--read-only"));
		assertEquals(McpServer.INSTRUCTIONS, readOnly.instructions());
		for (String learning : McpTools.LEARNING_TOOLS) {
			assertTrue(learning, tools(config()).has(learning));
			assertFalse(learning + " with --read-only", readOnly.has(learning));
		}
		assertEquals(McpServer.INSTRUCTIONS + McpTools.LEARNING_MISSING, new McpTools(config()).instructions());
	}

	// ------------------------------------------------------------------------------------
	// the size of the data

	@Test
	public void testDefaultsAreTheCores() {
		ServerConfig config = config();
		assertEquals(120, config.getLearnTimeoutSeconds());
		assertEquals(64L * 1024 * 1024, config.getMaxDataFileBytes());
		assertEquals(100000, config.getMaxDataRows());
		assertEquals(20000000L, config.getMaxDataCells());
		for (String option : new String[] {"--learn-timeout-seconds", "--max-data-file-mb", "--max-data-rows",
				"--max-data-cells"}) {
			assertTrue(option, ServerConfig.USAGE.contains(option + " N"));
			try {
				config(option, "0");
				throw new AssertionError(option + " took 0");
			} catch (IllegalArgumentException e) {
				assertTrue(e.getMessage(), e.getMessage().startsWith(option));
			}
		}
	}

	@Test
	public void testRowsAndCellsAreLimited() throws Exception {
		McpTools tools = tools(config("--max-data-rows", "4", "--max-data-cells", "6"));
		ok(tools.call("new_network", none().put("name", "n")));
		ok(tools.call("load_data", rows("a", 4)));
		error("too_large", tools.call("load_data", rows("b", 5)));
		Files.write(root.resolve("five.csv"), "Rain\nyes\nno\nyes\nno\nyes\n".getBytes(StandardCharsets.UTF_8));
		error("too_large", tools.call("load_data", none().put("path", "five.csv")));
		// 4 cells are taken, so 3 more pass the row limit but not the cell limit
		error("too_large", tools.call("load_data", rows("b", 3)));
		ok(tools.call("load_data", rows("b", 2)));
	}

	@Test
	public void testFileSizeIsLimited() throws Exception {
		McpTools tools = tools(config("--max-data-file-mb", "1"));
		ok(tools.call("new_network", none().put("name", "n")));
		char[] value = new char[1024 * 1024 - "Rain\n\nno\n".length()];
		Arrays.fill(value, 'y');
		String fits = "Rain\n" + new String(value) + "\nno\n";
		Files.write(root.resolve("fits.csv"), fits.getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("over.csv"), (fits + "\n").getBytes(StandardCharsets.UTF_8));
		ok(tools.call("load_data", none().put("path", "fits.csv")));
		error("too_large", tools.call("load_data", none().put("path", "over.csv")));
	}

	// ------------------------------------------------------------------------------------
	// files

	/** The paths that leave the root: absolute, with "..", and through a link inside it. */
	private List<String> escapes() throws Exception {
		Path data = outside.resolve("data.csv");
		Files.write(data, "Rain\nyes\nno\n".getBytes(StandardCharsets.UTF_8));
		Files.createSymbolicLink(root.resolve("link.csv"), data);
		return Arrays.asList(data.toString(), ".." + File.separator + "outside" + File.separator + "data.csv",
				"link.csv");
	}

	@Test
	public void testDataIsReadOnlyInsideTheRoot() throws Exception {
		McpTools tools = tools(config());
		ok(tools.call("new_network", none().put("name", "n")));
		for (String path : escapes()) {
			error("path_not_allowed", tools.call("load_data", none().put("path", path)));
		}
		Files.write(root.resolve("data.csv"), "Rain\nyes\nno\n".getBytes(StandardCharsets.UTF_8));
		ok(tools.call("load_data", none().put("path", "data.csv")));
	}

	/** The same over HTTP, where the client may be on another computer. */
	@Test
	public void testDataIsReadOnlyInsideTheRootOverHttp() throws Exception {
		ServerConfig config = config("--http", "0", "--no-auth");
		transport = new HttpTransport(new McpServer(tools(config), config), config);
		transport.start();
		ok(post("new_network", none().put("name", "n")));
		for (String path : escapes()) {
			error("path_not_allowed", post("load_data", none().put("path", path)));
		}
		Files.write(root.resolve("data.csv"), "Rain\nyes\nno\n".getBytes(StandardCharsets.UTF_8));
		ok(post("load_data", none().put("path", "data.csv")));
	}

	private JSONObject post(String tool, JSONObject arguments) throws Exception {
		HttpResponse<String> response = HttpClient.newHttpClient().send(HttpRequest.newBuilder(transport.endpoint())
				.header("Content-Type", "application/json").header("Accept", "application/json, text/event-stream")
				.POST(HttpRequest.BodyPublishers.ofString(request(tool, arguments))).build(),
				HttpResponse.BodyHandlers.ofString());
		assertEquals(response.body(), 200, response.statusCode());
		return new JSONObject(response.body()).getJSONObject("result").getJSONObject("structuredContent");
	}

	private static String request(String tool, JSONObject arguments) {
		return new JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", "tools/call")
				.put("params", new JSONObject().put("name", tool).put("arguments", arguments)).toString();
	}

	/**
	 * Data that is refused or cannot be used is never quoted, in the answer or in the server's log.
	 * load_data's answer names each column's states, which is its job, but no case.
	 */
	@Test
	public void testNoRowIsQuoted() throws Exception {
		ServerConfig config = config("--learn-timeout-seconds", "1", "--max-data-rows", "3");
		McpServer server = new McpServer(tools(config), config);
		Files.write(root.resolve("ragged.csv"), "A,B\nx,y\nsecret1,secret2,secret3\n".getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("quote.csv"), "A,B\nx,y\n\"secret1\"secret2,z\n".getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("open.csv"), "A,B\nx,y\n\"secret1,secret2\n".getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("ragged.txt"), "A B\nx y\nsecret1 secret2 secret3\n".getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("long.csv"),
				"A,B\nx,y\nx,y\nx,y\nsecret1,secret2\n".getBytes(StandardCharsets.UTF_8));
		Files.write(root.resolve("latin.csv"), "A,B\nsecret1,\u00e9\n".getBytes(StandardCharsets.ISO_8859_1));
		JSONArray columns = new JSONArray().put("A").put("B");
		JSONArray good = new JSONArray().put("x").put("y");
		List<JSONObject> refused = new ArrayList<JSONObject>();
		for (String file : new String[] {"ragged.csv", "quote.csv", "open.csv", "ragged.txt", "long.csv", "latin.csv"}) {
			refused.add(none().put("path", file));
		}
		refused.add(none().put("columns", columns).put("rows",
				new JSONArray().put(good).put(new JSONArray().put("secret1"))));
		refused.add(none().put("columns", columns).put("rows",
				new JSONArray().put(good).put(new JSONArray().put("secret1").put(new JSONArray().put("secret2")))));
		refused.add(none().put("columns", columns).put("rows", new JSONArray().put(good).put("secret1")));

		PrintStream err = System.err;
		ByteArrayOutputStream log = new ByteArrayOutputStream();
		System.setErr(new PrintStream(log, true, "UTF-8"));
		try {
			server.handleLine(request("new_network", none().put("name", "n")));
			for (JSONObject arguments : refused) {
				String answer = String.valueOf(server.handleLine(request("load_data", arguments)));
				assertTrue(arguments + ": " + answer, answer.contains("\"isError\":true"));
				assertFalse(answer, answer.contains("secret"));
			}
			// a good data set: its cases are neither in the later answers nor in the log
			server.handleLine(request("load_data", none().put("columns", columns).put("rows", new JSONArray()
					.put(good).put(new JSONArray().put("secret1").put("secret2")))));
			learner.hold = new CountDownLatch(1);
			String timedOut = String.valueOf(server.handleLine(request("learn_network", none())));
			assertTrue(timedOut, timedOut.contains(McpTools.TIMEOUT));
			assertFalse(timedOut, timedOut.contains("secret"));
		} finally {
			System.setErr(err);
		}
		String logged = log.toString("UTF-8");
		assertTrue("the errors are logged: " + logged, logged.contains("load_data: "));
		assertFalse(logged, logged.contains("secret"));
	}
}
