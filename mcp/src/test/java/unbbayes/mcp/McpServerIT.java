package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.After;
import org.junit.Before;
import org.junit.Test;

/**
 * End to end: starts the packaged jar as an MCP client does (a child process speaking over
 * pipes) and runs initialize, tools/list and tools/call. Checks that stdout carries only JSON-RPC
 * lines, with the core's debug output on, and counts the Swing classes the server loads.
 * Runs in {@code mvn verify} (failsafe), after the jar is built.
 */
public class McpServerIT {

	/**
	 * Ratchets, as in the core's HeadlessSwingClassCountTest (stage 1 of #54): the server loads no
	 * Swing class (the core test allows 1, an annotation that log4j's configuration from the test
	 * classpath looks up), and the 2 resource bundles GuiResources and ControllerResources.
	 */
	private static final int MAX_SWING_CLASSES = 0;
	private static final int MAX_UNBBAYES_GUI_CLASSES = 2;

	private static final Pattern CLASS_LOAD = Pattern.compile("\\[class,load\\]\\s+(\\S+)\\s");

	private Process process;
	private OutputStream stdin;
	private final BlockingQueue<String> stdout = new LinkedBlockingQueue<String>();
	private final List<String> allStdout = new ArrayList<String>();
	private final ByteArrayOutputStream stderr = new ByteArrayOutputStream();
	private File classLog;
	private int nextId = 1;

	@Before
	public void start() throws Exception {
		String jar = System.getProperty("unbbayes.mcp.jar", "target/unbbayes-mcp.jar");
		assertTrue("build the jar first (mvn verify): " + jar, new File(jar).isFile());
		classLog = File.createTempFile("unbbayes-mcp-classes", ".log");
		classLog.deleteOnExit();
		List<String> command = new ArrayList<String>();
		command.add(System.getProperty("java.home") + File.separator + "bin" + File.separator + "java");
		command.add("-Djava.awt.headless=true");
		command.add("-Xlog:class+load=info:file=" + classLog.getAbsolutePath());
		command.add("-jar");
		command.add(jar);
		command.add("--root");
		command.add(Fixtures.root().toString());
		command.add("--debug");
		ProcessBuilder builder = new ProcessBuilder(command);
		builder.environment().remove("DISPLAY");
		process = builder.start();
		stdin = process.getOutputStream();
		pump(process.getInputStream(), true);
		pump(process.getErrorStream(), false);
	}

	private void pump(InputStream in, boolean isStdout) {
		Thread thread = new Thread(() -> {
			try {
				if (isStdout) {
					BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
					String line;
					while ((line = reader.readLine()) != null) {
						synchronized (allStdout) {
							allStdout.add(line);
						}
						stdout.add(line);
					}
				} else {
					byte[] buffer = new byte[8192];
					int read;
					while ((read = in.read(buffer)) >= 0) {
						synchronized (stderr) {
							stderr.write(buffer, 0, read);
						}
					}
				}
			} catch (Exception e) {
				// the process ended
			}
		});
		thread.setDaemon(true);
		thread.start();
	}

	@After
	public void stop() {
		if (process != null) {
			process.destroyForcibly();
		}
	}

	private String stderrText() {
		synchronized (stderr) {
			return new String(stderr.toByteArray(), StandardCharsets.UTF_8);
		}
	}

	private void send(JSONObject message) throws Exception {
		stdin.write((message.toString() + "\n").getBytes(StandardCharsets.UTF_8));
		stdin.flush();
	}

	/** Sends a request and returns its response (the next stdout line). */
	private JSONObject request(String method, JSONObject params) throws Exception {
		int id = nextId++;
		JSONObject message = new JSONObject().put("jsonrpc", "2.0").put("id", id).put("method", method);
		send(params == null ? message : message.put("params", params));
		String line = stdout.poll(60, TimeUnit.SECONDS);
		assertNotNull("no response to " + method + "; stderr:\n" + stderrText(), line);
		JSONObject response = new JSONObject(line);
		assertEquals(line, id, response.getInt("id"));
		return response;
	}

	private JSONObject tool(String name, JSONObject arguments) throws Exception {
		JSONObject result = request("tools/call", new JSONObject().put("name", name).put("arguments", arguments))
				.getJSONObject("result");
		return result;
	}

	@Test(timeout = 180000)
	public void testInitializeListAndCallTools() throws Exception {
		JSONObject init = request("initialize", new JSONObject().put("protocolVersion", "2025-06-18")
				.put("capabilities", new JSONObject())
				.put("clientInfo", new JSONObject().put("name", "McpServerIT").put("version", "1")));
		assertEquals("2025-06-18", init.getJSONObject("result").getString("protocolVersion"));
		send(new JSONObject().put("jsonrpc", "2.0").put("method", "notifications/initialized"));

		JSONArray tools = request("tools/list", null).getJSONObject("result").getJSONArray("tools");
		assertTrue(tools.toString(), tools.length() >= 20);

		JSONObject opened = tool("open_network", new JSONObject().put("path", "asia.net"));
		assertFalse(opened.toString(), opened.getBoolean("isError"));
		String id = opened.getJSONObject("structuredContent").getString("network");

		JSONObject query = tool("query", new JSONObject().put("network", id)
				.put("evidence", new JSONObject().put("A", "yes")).put("targets", new JSONArray().put("T")));
		assertFalse(query.toString(), query.getBoolean("isError"));
		assertEquals(0.05, query.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("posteriors")
				.getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);

		JSONObject alarm = tool("open_network", new JSONObject().put("path", "alarm.xml"));
		assertFalse(alarm.toString(), alarm.getBoolean("isError"));
		JSONObject dne = tool("open_network", new JSONObject().put("path", "Threat_Assessment.dne"));
		assertFalse(dne.toString(), dne.getBoolean("isError"));
		assertFalse(tool("query", new JSONObject()).getBoolean("isError"));

		JSONObject refused = tool("open_network", new JSONObject().put("path", "/etc/hostname"));
		assertTrue(refused.getBoolean("isError"));
		assertTrue(refused.toString(), refused.toString().contains("path_not_allowed"));

		JSONObject impossible = tool("query", new JSONObject().put("network", id)
				.put("evidence", new JSONObject().put("T", "yes").put("E", "no")));
		assertTrue(impossible.getBoolean("isError"));

		// expected utilities, d-separation, a table and the network:// resource
		tool("open_network", new JSONObject().put("path", "car_buyer.net"));
		JSONObject eu = tool("expected_utilities", new JSONObject());
		assertFalse(eu.toString(), eu.getBoolean("isError"));
		assertEquals(42.8, eu.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("decisions")
				.getJSONObject(0).getJSONArray("expectedUtilities").getDouble(3), 1e-4);
		JSONObject separated = tool("d_separated", new JSONObject().put("network", id).put("x", "T").put("y", "S").put("z", "X"));
		assertFalse(separated.getJSONObject("structuredContent").getJSONObject("data").getBoolean("dSeparated"));
		JSONObject cpt = tool("get_cpt", new JSONObject().put("network", id).put("node", "D"));
		assertEquals(4, cpt.getJSONObject("structuredContent").getJSONObject("data").getJSONArray("rows").length());

		// build a network from scratch, as an LLM would
		JSONObject built = tool("new_network", new JSONObject().put("name", "Rain"));
		assertFalse(built.toString(), built.getBoolean("isError"));
		assertFalse(tool("add_node", new JSONObject().put("name", "Rain").put("states", new JSONArray().put("yes").put("no")))
				.getBoolean("isError"));
		JSONObject rainQuery = tool("query", new JSONObject());
		assertTrue(rainQuery.toString(), rainQuery.toString().contains("still defaults"));
		// a table from counts, with its provenance (#735)
		JSONObject fromCounts = tool("set_cpt_from_counts", new JSONObject().put("node", "Rain").put("reference", "SELECT rain, COUNT(*)")
				.put("counts", new JSONArray().put(new JSONObject().put("state", "yes").put("count", 25))
						.put(new JSONObject().put("state", "no").put("count", 75))));
		assertFalse(fromCounts.toString(), fromCounts.getBoolean("isError"));
		JSONObject rainTable = tool("get_cpt", new JSONObject().put("node", "Rain")).getJSONObject("structuredContent")
				.getJSONObject("data");
		assertEquals(0.25, rainTable.getJSONArray("rows").getJSONObject(0).getJSONArray("probabilities").getDouble(0), 1e-6);
		assertEquals("data", rainTable.getJSONObject("provenance").getString("source"));
		assertEquals(100, rainTable.getJSONArray("rows").getJSONObject(0).getJSONObject("provenance").getDouble("total"), 0);

		// a whole network in one call (#734), then its check report
		JSONObject created = tool("create_network", new JSONObject("{\"name\":\"Sprinkler\",\"nodes\":["
				+ "{\"name\":\"Rain\",\"states\":[\"yes\",\"no\"],\"cpt\":[{\"probabilities\":[0.2,0.8]}]},"
				+ "{\"name\":\"Wet\",\"states\":[\"yes\",\"no\"],\"parents\":[\"Rain\"],\"cpt\":["
				+ "{\"given\":{\"Rain\":\"yes\"},\"probabilities\":[0.9995,0.0005]}]}]}"));
		assertFalse(created.toString(), created.getBoolean("isError"));
		JSONObject createdData = created.getJSONObject("structuredContent").getJSONObject("data");
		assertEquals(1, createdData.getJSONArray("defaultRows").getJSONObject(0).getInt("missing"));
		assertTrue(createdData.toString(), createdData.getJSONObject("check").toString().contains("extreme_probability"));
		JSONObject checked = tool("check_network", new JSONObject());
		assertFalse(checked.toString(), checked.getBoolean("isError"));
		assertEquals(2, checked.getJSONObject("structuredContent").getJSONObject("data").getInt("count"));
		assertFalse(tool("query", new JSONObject().put("targets", "Rain")).getBoolean("isError"));

		JSONArray resources = request("resources/list", null).getJSONObject("result").getJSONArray("resources");
		assertTrue(resources.toString(), resources.length() >= 4);
		JSONObject read = request("resources/read", new JSONObject().put("uri", "network://" + id)).getJSONObject("result");
		assertEquals(8, new JSONObject(read.getJSONArray("contents").getJSONObject(0).getString("text"))
				.getJSONArray("nodes").length());

		// end of input: the server exits by itself
		stdin.close();
		assertTrue("the server did not exit", process.waitFor(30, TimeUnit.SECONDS));
		assertEquals(stderrText(), 0, process.exitValue());
		Thread.sleep(200); // let the pump threads drain

		// stdout carried only JSON-RPC responses, one per request
		synchronized (allStdout) {
			assertEquals(allStdout.toString(), nextId - 1, allStdout.size());
			for (String line : allStdout) {
				JSONObject message = new JSONObject(line);
				assertEquals(line, "2.0", message.getString("jsonrpc"));
				assertTrue(line, message.has("result") || message.has("error"));
			}
		}
		// the core's own console output went to stderr
		String err = stderrText();
		assertTrue(err, err.contains("serving on stdio"));
		assertTrue("expected core debug output on stderr (--debug):\n" + err, err.contains("[DEBUG]"));

		// headless: no more Swing classes than the core's stage-1 headless run
		Set<String> swing = new TreeSet<String>();
		Set<String> gui = new TreeSet<String>();
		for (String line : Files.readAllLines(classLog.toPath(), StandardCharsets.UTF_8)) {
			Matcher matcher = CLASS_LOAD.matcher(line);
			if (!matcher.find()) {
				continue;
			}
			String name = matcher.group(1);
			// undo edits (javax.swing.undo) hold no Swing component: the action layer records them
			// so undo works the same as in the editor (#486). Its own edits are in unbbayes.prs.undo
			// since #528, so no unbbayes.gui.undo class may load any more (#655).
			if (name.startsWith("javax.swing.undo.") || name.equals("javax.swing.event.UndoableEditListener")) {
				continue;
			}
			if (name.startsWith("javax.swing.")) {
				swing.add(name);
			} else if (name.startsWith("unbbayes.gui.") || name.startsWith("unbbayes.draw.")
					|| name.startsWith("unbbayes.controller.")) {
				gui.add(name);
			}
		}
		System.out.println("McpServerIT: javax.swing=" + swing.size() + " " + swing + ", unbbayes gui/draw/controller="
				+ gui.size() + " " + gui);
		assertTrue("the server loaded " + swing.size() + " Swing classes: " + swing, swing.size() <= MAX_SWING_CLASSES);
		assertTrue("the server loaded " + gui.size() + " UnBBayes GUI classes: " + gui, gui.size() <= MAX_UNBBAYES_GUI_CLASSES);
	}
}
