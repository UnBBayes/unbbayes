package unbbayes.mcp;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;

/**
 * Entry point: {@code java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root <dir> [options]}.
 * <br/><br/>
 * stdout carries the JSON-RPC stream of the MCP stdio transport, and nothing else. Parts of the
 * core ({@code Debug.println}, the junction tree, XMLBIF v4) print to {@code System.out}, so the
 * very first thing this class does is to keep the real stdout for the protocol and point
 * {@code System.out} at stderr. This class must not touch any core class (no static field,
 * no import of {@code unbbayes.prs}/{@code unbbayes.io}) before that redirect.
 */
public final class McpMain {

	private McpMain() {}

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
		if (config.isHelp()) {
			System.err.println(ServerConfig.USAGE);
			return;
		}
		if (config.isDebug()) {
			// safe now: System.out already points at stderr
			unbbayes.util.Debug.setDebug(true);
		}
		McpServer server;
		try {
			server = new McpServer(new McpTools(config), config);
		} catch (java.io.IOException e) {
			System.err.println("unbbayes-mcp: " + e.getMessage());
			System.exit(2);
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
	 * Sends {@code System.out} to stderr and returns the process's real stdout, for the protocol.
	 * Idempotent in the sense that a second call returns the same file descriptor.
	 */
	static OutputStream redirectStdout() {
		OutputStream real = new FileOutputStream(FileDescriptor.out);
		System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
		return real;
	}
}
