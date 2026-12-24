package unbbayes.mcp;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.attribute.PosixFilePermissions;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** The optional record of tool calls (#1981): what a line has, what it never has, and that it stops nothing. */
public class CallLogTest {

	private static final String CREATE = "{\"name\": \"SecretProject\", \"nodes\": [{\"name\": \"HiddenCause\", \"states\": [\"yes\", \"no\"],"
			+ " \"cpt\": [{\"probabilities\": [0.125, 0.875]}]}]}";

	@Rule
	public TemporaryFolder folder = new TemporaryFolder();

	private McpServer server(CallLog log) {
		ServerConfig config = ServerConfig.of(folder.getRoot().toPath());
		return new McpServer(Fixtures.tools(config), config).withCallLog(log);
	}

	private static JSONObject call(McpServer server, String tool, String arguments) {
		return (JSONObject) server.handleLine("{\"jsonrpc\":\"2.0\",\"id\":1,\"method\":\"tools/call\",\"params\":{\"name\":\""
				+ tool + "\",\"arguments\":" + arguments + "}}");
	}

	private static List<JSONObject> lines(Path file) throws Exception {
		List<JSONObject> ret = new ArrayList<JSONObject>();
		for (String line : Files.readAllLines(file, StandardCharsets.UTF_8)) {
			ret.add(new JSONObject(line));
		}
		return ret;
	}

	/** Runs something and returns what it wrote to stderr. */
	private static String stderr(Runnable what) {
		PrintStream before = System.err;
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		System.setErr(new PrintStream(out, true));
		try {
			what.run();
		} finally {
			System.setErr(before);
		}
		return new String(out.toByteArray(), StandardCharsets.UTF_8);
	}

	@Test
	public void aCallAddsOneLineWithoutValues() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		McpServer server = server(new CallLog(file, false));
		Instant start = Instant.now().minusSeconds(1);
		call(server, "create_network", CREATE);
		call(server, "query", "{\"targets\": [\"HiddenCause\"]}");
		server.handleLine("{\"jsonrpc\":\"2.0\",\"id\":2,\"method\":\"tools/list\"}");		// not a call

		List<JSONObject> lines = lines(file);
		assertEquals(2, lines.size());
		JSONObject first = lines.get(0);
		assertEquals("create_network", first.getString("tool"));
		assertEquals("ok", first.getString("status"));
		assertEquals(Arrays.asList("name", "nodes"), first.getJSONArray("args").toList());
		assertTrue(first.getLong("ms") >= 0);
		assertTrue(first.getString("time").endsWith("Z"));
		assertTrue(Instant.parse(first.getString("time")).isAfter(start));
		assertEquals("only these fields", 5, first.length());
		assertEquals("query", lines.get(1).getString("tool"));

		String text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
		assertTrue("the order the docs show: " + text,
				text.matches("(?s)\\{\"time\":\"[^\"]+\",\"tool\":\"create_network\",\"status\":\"ok\",\"ms\":\\d+,\"args\":\\[.*"));
		for (String secret : new String[] {"SecretProject", "HiddenCause", "0.125"}) {
			assertFalse(secret + " is in the log", text.contains(secret));
		}
	}

	@Test
	public void anErrorHasItsCodeButNotItsMessage() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		McpServer server = server(new CallLog(file, false));
		call(server, "create_network", CREATE);
		JSONObject answer = call(server, "query", "{\"targets\": [\"PrivateName\"]}");
		assertTrue(answer.getJSONObject("result").getBoolean("isError"));
		call(server, "no_such_tool", "{}");
		call(server, "query", "[1]");

		List<JSONObject> lines = lines(file);
		assertEquals(4, lines.size());
		assertEquals("error", lines.get(1).getString("status"));
		assertEquals(answer.getJSONObject("result").getJSONObject("structuredContent").getJSONObject("error").getString("code"),
				lines.get(1).getString("error"));
		assertEquals("unknown_tool", lines.get(2).getString("error"));
		assertEquals("invalid_arguments", lines.get(3).getString("error"));
		assertFalse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains("PrivateName"));
	}

	@Test
	public void aNameTheToolDoesNotHaveIsOnlyCounted() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		call(server(new CallLog(file, false)), "query", "{\"PatientSmith\": \"yes\", \"targets\": []}");
		JSONObject line = lines(file).get(0);
		assertEquals(Arrays.asList("targets"), line.getJSONArray("args").toList());
		assertEquals(1, line.getInt("unknownArgs"));
		assertFalse(new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains("PatientSmith"));
	}

	@Test
	public void aLastLineLeftOpenIsClosedFirst() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		Files.write(file, "{\"tool\":\"earlier\"}".getBytes(StandardCharsets.UTF_8));
		call(server(new CallLog(file, false)), "create_network", CREATE);
		assertEquals(2, lines(file).size());
	}

	@Test
	public void valuesOnlyWhenAsked() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		Files.write(file, "{\"tool\":\"earlier\"}\n".getBytes(StandardCharsets.UTF_8));
		call(server(new CallLog(file, true)), "create_network", CREATE);
		List<JSONObject> lines = lines(file);
		assertEquals("what was there stays", "earlier", lines.get(0).getString("tool"));
		assertTrue(new JSONObject(CREATE).similar(lines.get(1).getJSONObject("values")));
	}

	@Test
	public void aPathThatCannotBeWrittenStopsNothing() throws Exception {
		Path missing = folder.getRoot().toPath().resolve("no-such-folder").resolve("calls.jsonl");
		for (Path bad : new Path[] {missing, folder.newFolder("a-folder").toPath()}) {
			String said = stderr(() -> {
				McpServer server = server(new CallLog(bad, false));
				for (int i = 0; i < 3; i++) {
					assertFalse(call(server, "create_network", CREATE).getJSONObject("result").getBoolean("isError"));
				}
			});
			assertTrue(said, said.contains("the call log " + bad));
			assertEquals("one warning", 1, said.split("the call log", -1).length - 1);
		}
		assertFalse(Files.exists(missing));
	}

	@Test
	public void onlyTheOwnerCanReadIt() throws Exception {
		Path file = folder.getRoot().toPath().resolve("calls.jsonl");
		org.junit.Assume.assumeTrue(file.getFileSystem().supportedFileAttributeViews().contains("posix"));
		McpServer server = server(new CallLog(file, true));
		assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
		// moved away between two calls: the new file is private too
		call(server, "create_network", CREATE);
		Files.move(file, folder.getRoot().toPath().resolve("old.jsonl"));
		call(server, "query", "{\"targets\": [\"HiddenCause\"]}");
		assertEquals(1, lines(file).size());
		assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(file)));
	}

	private ServerConfig parse(Map<String, String> env, String... options) {
		List<String> args = new ArrayList<String>(Arrays.asList("--root", folder.getRoot().getPath()));
		args.addAll(Arrays.asList(options));
		return ServerConfig.parse(args.toArray(new String[0]), env);
	}

	@Test
	public void offUnlessAFileIsNamed() {
		assertNull(parse(Collections.<String, String>emptyMap()).getCallLog());
		// an extension's setting that nobody filled in
		assertNull(parse(Collections.singletonMap(ServerConfig.CALL_LOG_ENV, " ")).getCallLog());
		assertNull(parse(Collections.singletonMap(ServerConfig.CALL_LOG_ENV, "${user_config.call_log}")).getCallLog());
	}

	@Test
	public void theOptionTheVariableAndTheHomeFolder() {
		Map<String, String> env = Collections.singletonMap(ServerConfig.CALL_LOG_ENV, "~/calls.jsonl");
		assertEquals(Paths.get(System.getProperty("user.home"), "calls.jsonl"), parse(env).getCallLog());
		assertFalse(parse(env).isCallLogArgs());
		ServerConfig both = parse(env, "--call-log", "other.jsonl", "--call-log-args");
		assertEquals("the option wins", new File("other.jsonl").getAbsoluteFile().toPath(), both.getCallLog());
		assertTrue(both.isCallLogArgs());
	}

	/** NUL is a character that no system allows in a path; on Windows a quote is another. */
	@Test
	public void aBadPathInTheVariableDoesNotStopTheServer() {
		Map<String, String> env = Collections.singletonMap(ServerConfig.CALL_LOG_ENV, "calls\0.jsonl");
		ServerConfig[] config = new ServerConfig[1];
		String said = stderr(() -> config[0] = parse(env, "--call-log-args"));
		assertNull(config[0].getCallLog());
		assertTrue(said, said.contains(ServerConfig.CALL_LOG_ENV) && said.contains("without a call log"));
		try {
			parse(env, "--call-log", "calls\0.jsonl");
			fail("expected an IllegalArgumentException for the option");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("--call-log"));
		}
	}

	@Test
	public void quotesAroundAPastedPathAreTakenOff() {
		Map<String, String> env = Collections.singletonMap(ServerConfig.CALL_LOG_ENV, "\"~/my calls.jsonl\"");
		assertEquals(Paths.get(System.getProperty("user.home"), "my calls.jsonl"), parse(env).getCallLog());
	}

	@Test
	public void valuesNeedAFile() {
		try {
			parse(Collections.<String, String>emptyMap(), "--call-log-args");
			fail("expected an IllegalArgumentException");
		} catch (IllegalArgumentException e) {
			assertTrue(e.getMessage(), e.getMessage().contains("--call-log FILE"));
		}
	}
}
