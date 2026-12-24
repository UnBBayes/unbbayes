package unbbayes.mcp;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Entry point: {@code java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root <dir> [options]}.
 * Serves stdio, or Streamable HTTP with {@code --http PORT} ({@link HttpTransport}, #724).
 * <br/><br/>
 * stdout carries the JSON-RPC stream of the MCP stdio transport, and nothing else. Parts of the
 * core ({@code Debug.println}, the junction tree, XMLBIF v4) print to {@code System.out}, so the
 * very first thing this class does is to keep the real stdout for the protocol and point
 * {@code System.out} at stderr. This class must not touch any core class (no static field,
 * no import of {@code unbbayes.prs}/{@code unbbayes.io}) before that redirect.
 */
public final class McpMain {

	private McpMain() {}

	/**
	 * The core's plug-in framework logs through log4j 1.x, which prints "No appenders could be
	 * found" on stderr at every start when nothing configures it. If the user gave no log4j
	 * configuration, log errors (only) to stderr; stdout stays the protocol stream.
	 */
	static void quietLog4j() {
		org.apache.log4j.Logger root = org.apache.log4j.Logger.getRootLogger();
		if (!root.getAllAppenders().hasMoreElements()) {
			root.addAppender(new org.apache.log4j.ConsoleAppender(
					new org.apache.log4j.SimpleLayout(), org.apache.log4j.ConsoleAppender.SYSTEM_ERR));
			root.setLevel(org.apache.log4j.Level.ERROR);
		}
	}

	public static void main(String[] args) {
		OutputStream protocolOut = redirectStdout();
		System.setProperty("java.awt.headless", "true");
		ServerConfig config;
		try {
			config = ServerConfig.parse(args);
		} catch (IllegalArgumentException e) {
			System.err.println("unbbayes-mcp: " + e.getMessage());
			System.err.println(ServerConfig.USAGE);
			System.exit(2);
			return;
		}
		if (config.isVersion()) {
			// the version initialize reports in serverInfo; on the real stdout, which is the protocol stream otherwise
			PrintStream out = new PrintStream(protocolOut, true);
			out.println("unbbayes-mcp " + McpServer.SERVER_VERSION);
			out.flush();
			return;
		}
		if (config.isHelp()) {
			System.err.println(ServerConfig.USAGE);
			return;
		}
		if (config.isDebug()) {
			// safe now: System.out already points at stderr
			unbbayes.util.Debug.setDebug(true);
		}
		quietLog4j();
		McpServer server;
		try {
			server = new McpServer(new McpTools(config), config);
			if (config.getCallLog() != null) {
				server.withCallLog(new CallLog(config.getCallLog(), config.isCallLogArgs()));
			}
		} catch (java.io.IOException e) {
			System.err.println("unbbayes-mcp: " + e.getMessage());
			System.exit(2);
			return;
		}
		if (config.isHttp()) {
			serveHttp(server, config);
			return;
		}
		try {
			server.serve(System.in, protocolOut);
		} catch (Exception e) {
			System.err.println("unbbayes-mcp: stopped: " + e);
			System.exit(1);
		}
		// the stdin of the client was closed: leave even if a timed-out inference is still running
		System.exit(0);
	}

	/**
	 * Starts the HTTP transport and keeps the process alive until it is stopped (Ctrl-C, a signal).
	 * Prints the endpoint, and the token if the server made one, on stderr: stdout stays free even
	 * here, so that the core's console output cannot be mistaken for the server's.
	 */
	private static void serveHttp(McpServer server, ServerConfig config) {
		HttpTransport transport = new HttpTransport(server, config);
		try {
			transport.start();
		} catch (java.io.IOException | RuntimeException e) {
			System.err.println("unbbayes-mcp: cannot listen on " + config.getHost() + ":" + config.getHttpPort() + ": " + e);
			System.exit(2);
			return;
		}
		Runtime.getRuntime().addShutdownHook(new Thread(transport::stop, "unbbayes-mcp-stop"));
		System.err.println("unbbayes-mcp " + McpServer.SERVER_VERSION + ": serving Streamable HTTP at "
				+ transport.endpoint() + "; allowed folders " + config.getRoots());
		if (config.getToken() == null) {
			System.err.println("unbbayes-mcp: no token required (--no-auth): anything that can reach this port can use the server;"
					+ " never put a tunnel or proxy in front of it");
		} else if (config.isTokenGenerated()) {
			System.err.println("unbbayes-mcp: clients must send the header  Authorization: Bearer " + config.getToken());
			System.err.println("unbbayes-mcp: (made at start-up; set " + ServerConfig.TOKEN_ENV
					+ " to keep the same token between runs)");
		}
		// the HTTP server's threads are daemons: wait here until the process is told to stop
		try {
			new java.util.concurrent.CountDownLatch(1).await();
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/**
	 * Sends {@code System.out} to stderr and returns the process's real stdout, for the protocol.
	 * Idempotent in the sense that a second call returns the same file descriptor.
	 */
	static OutputStream redirectStdout() {
		OutputStream real = new FileOutputStream(FileDescriptor.out);
		System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
		return real;
	}
}
