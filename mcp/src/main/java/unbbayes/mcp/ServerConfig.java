package unbbayes.mcp;

import java.io.IOException;
import java.net.InetAddress;
import java.net.UnknownHostException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import unbbayes.actions.NetworkSession;

/**
 * Command-line options of the server: the allowed folders, the resource limits (rule 6 of #138) and
 * the transport (stdio, or Streamable HTTP with {@code --http}, issue #724).
 */
public final class ServerConfig {

	static final String USAGE = String.join("\n",
			"usage: java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root DIR [--root DIR ...] [options]",
			"  --root DIR              folder the tools may open and save networks in (at least one; repeatable)",
			"  --create-roots          make a --root folder that does not exist yet (the extension's default one); with no usable --root",
			"                          (none given, or a blank or unfilled ${...} one), use ~/Documents/UnBBayes, made if missing",
			"  --examples DIR          a folder of example networks the tools may open but never save into (read-only)",
			"  --max-file-mb N         largest network file to open, in MiB (default 20)",
			"  --max-nodes N           most nodes in a network (default 5000)",
			"  --max-clique-entries N  most entries in all clique tables after compiling (default 20000000)",
			"  --max-networks N        most networks kept open; the least recently used is closed (default 8)",
			"  --timeout-seconds N     time limit of every tool call but the learning ones (default 30)",
			"  --learn-timeout-seconds N",
			"                          time limit of learn_network and fit_cpts, when learning is installed (default "
					+ NetworkSession.DEFAULT_LEARN_TIMEOUT_SECONDS + ")",
			"  --max-data-file-mb N    largest data file load_data reads, in MiB (default "
					+ (NetworkSession.DEFAULT_MAX_DATA_FILE_BYTES >> 20) + ")",
			"  --max-data-rows N       most rows in a data set (default " + NetworkSession.DEFAULT_MAX_DATA_ROWS + ")",
			"  --max-data-cells N      most cells (rows times columns) in all data sets of one network (default "
					+ NetworkSession.DEFAULT_MAX_DATA_CELLS + ")",
			"  --read-only             only tools that change no network and no file (open, describe, query, ...)",
			"  --http PORT             serve MCP over Streamable HTTP at http://HOST:PORT/mcp instead of stdio",
			"                          (0 picks a free port)",
			"  --host HOST             address to listen on with --http (default 127.0.0.1, this computer only)",
			"  --token TOKEN           bearer token clients must send with --http (16+ characters, 8+ different, printable ASCII);",
			"                          better: set UNBBAYES_MCP_TOKEN. Without either, one is made and printed",
			"  --no-auth               accept requests without a token (only when HOST is a loopback address)",
			"  --allow-origin ORIGIN   a browser Origin to accept besides loopback ones (repeatable)",
			"  --call-log FILE         add one JSON line per tool call to FILE: time, tool, status, duration and the arguments' names",
			"                          (or set UNBBAYES_MCP_CALL_LOG); off by default",
			"  --call-log-args         also write the arguments' values, which can hold private numbers and names",
			"  --debug                 turn on the core's debug output (it goes to stderr, like all logs)",
			"  --version, -V           print the server's version (to stdout) and exit",
			"  --help                  print this text (to stderr) and exit");

	/** The options that take a value; any other argument is an unknown option. */
	private static final java.util.Set<String> VALUE_OPTIONS = new java.util.HashSet<String>(java.util.Arrays.asList(
			"--root", "--examples", "--max-file-mb", "--max-nodes", "--max-clique-entries", "--max-networks",
			"--timeout-seconds", "--learn-timeout-seconds", "--max-data-file-mb", "--max-data-rows", "--max-data-cells",
			"--http", "--host", "--token", "--allow-origin", "--call-log"));

	private final List<Path> roots;
	/** Folders the tools may read but not write: the extension's bundled examples. */
	private final List<Path> readOnlyRoots = new ArrayList<Path>();
	private long maxFileBytes = 20L * 1024 * 1024;
	private int maxNodes = 5000;
	private long maxCliqueEntries = 20_000_000L;
	private int maxNetworks = 8;
	private long timeoutMillis = 30_000L;
	// the learning tools' limits (#736): the core's own defaults, so there is one place that sets them
	private int learnTimeoutSeconds = NetworkSession.DEFAULT_LEARN_TIMEOUT_SECONDS;
	private long maxDataFileBytes = NetworkSession.DEFAULT_MAX_DATA_FILE_BYTES;
	private int maxDataRows = NetworkSession.DEFAULT_MAX_DATA_ROWS;
	private long maxDataCells = NetworkSession.DEFAULT_MAX_DATA_CELLS;
	private boolean help;
	private boolean version;
	private boolean debug;
	private boolean readOnly;
	/** The HTTP port, or -1 for the stdio transport. */
	private int httpPort = -1;
	private String host = DEFAULT_HOST;
	private String token;
	private boolean tokenGenerated;
	private boolean noAuth;
	/** Where tool calls are recorded (#1981), or null: no record. */
	private Path callLog;
	private boolean callLogArgs;
	private final List<String> allowedOrigins = new ArrayList<String>();

	/** Environment variable that holds the bearer token, so it stays out of the process list. */
	public static final String TOKEN_ENV = "UNBBAYES_MCP_TOKEN";

	/** Environment variable that names the call log, for clients that start the server with fixed options (#1981). */
	public static final String CALL_LOG_ENV = "UNBBAYES_MCP_CALL_LOG";

	/** Address the HTTP transport listens on by default: this computer only. */
	public static final String DEFAULT_HOST = "127.0.0.1";

	/** Shortest token accepted: a guessable token over a tunnel would expose the allowed folders. */
	static final int MIN_TOKEN_LENGTH = 16;

	/** Fewest different characters in a token: "aaaaaaaaaaaaaaaa" has the length but no strength. */
	static final int MIN_TOKEN_DISTINCT = 8;

	private ServerConfig(List<Path> roots) {
		this.roots = roots;
	}

	/** Options for tests: the given roots and the default limits. */
	public static ServerConfig of(Path... roots) {
		List<String> args = new ArrayList<String>();
		for (Path root : roots) {
			args.add("--root");
			args.add(root.toString());
		}
		return parse(args.toArray(new String[0]));
	}

	/**
	 * @throws IllegalArgumentException with a message for the user when an option is wrong or a
	 * root is not an existing folder.
	 */
	public static ServerConfig parse(String[] args) {
		return parse(args, System.getenv());
	}

	/**
	 * Like {@link #parse(String[])}, reading the token variable ({@value #TOKEN_ENV}) from the
	 * given environment instead of the process's, for tests.
	 */
	static ServerConfig parse(String[] args, Map<String, String> env) {
		List<Path> roots = new ArrayList<Path>();
		List<String> rootValues = new ArrayList<String>();
		List<String> exampleValues = new ArrayList<String>();
		boolean createRoots = false;
		String callLogValue = null;
		ServerConfig config = new ServerConfig(roots);
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg.equals("--help") || arg.equals("-h")) {
				config.help = true;
				continue;
			}
			if (arg.equals("--version") || arg.equals("-V")) {
				config.version = true;
				continue;
			}
			if (arg.equals("--read-only")) {
				config.readOnly = true;
				continue;
			}
			if (arg.equals("--debug")) {
				config.debug = true;
				continue;
			}
			if (arg.equals("--create-roots")) {
				createRoots = true;
				continue;
			}
			if (arg.equals("--no-auth")) {
				config.noAuth = true;
				continue;
			}
			if (arg.equals("--call-log-args")) {
				config.callLogArgs = true;
				continue;
			}
			if (arg.equals("--root") && (i + 1 >= args.length || args[i + 1].startsWith("--"))) {
				// a launcher dropped an empty setting: the next argument is an option, not a folder
				continue;
			}
			if (!VALUE_OPTIONS.contains(arg)) {
				// name the culprit first: a misspelt flag must not read as "missing value", nor swallow the next argument
				throw new IllegalArgumentException("unknown option: " + arg);
			}
			if (i + 1 >= args.length) {
				throw new IllegalArgumentException("missing value after " + arg);
			}
			String value = args[++i];
			switch (arg) {
			case "--root":
				rootValues.add(value);
				break;
			case "--examples":
				exampleValues.add(value);
				break;
			case "--max-file-mb":
				config.maxFileBytes = positive(arg, value) * 1024L * 1024L;
				break;
			case "--max-nodes":
				config.maxNodes = (int) Math.min(Integer.MAX_VALUE, positive(arg, value));
				break;
			case "--max-clique-entries":
				config.maxCliqueEntries = positive(arg, value);
				break;
			case "--max-networks":
				config.maxNetworks = (int) Math.min(Integer.MAX_VALUE, positive(arg, value));
				break;
			case "--timeout-seconds":
				config.timeoutMillis = positive(arg, value) * 1000L;
				break;
			case "--learn-timeout-seconds":
				config.learnTimeoutSeconds = (int) Math.min(Integer.MAX_VALUE, positive(arg, value));
				break;
			case "--max-data-file-mb":
				config.maxDataFileBytes = positive(arg, value) * 1024L * 1024L;
				break;
			case "--max-data-rows":
				config.maxDataRows = (int) Math.min(Integer.MAX_VALUE, positive(arg, value));
				break;
			case "--max-data-cells":
				config.maxDataCells = positive(arg, value);
				break;
			case "--http":
				config.httpPort = port(value);
				break;
			case "--host":
				config.host = value;
				break;
			case "--token":
				config.token = value;
				break;
			case "--call-log":
				callLogValue = value;
				break;
			case "--allow-origin":
				config.allowedOrigins.add(origin(value));
				break;
			default:
				throw new IllegalArgumentException("unknown option: " + arg);
			}
		}
		for (String value : rootValues) {
			// an unset extension setting arrives blank, or as its own unfilled placeholder: not a folder
			if (!value.trim().isEmpty() && !value.contains("${")) {
				roots.add(realFolder(value, createRoots));
			}
		}
		if (roots.isEmpty() && createRoots && !config.help && !config.version) {
			roots.add(realFolder(defaultRoot().toString(), true));
		}
		for (String value : exampleValues) {
			Path examples = realFolder(value, false);
			config.readOnlyRoots.add(examples);
		}
		if (roots.isEmpty() && !config.help && !config.version) {
			throw new IllegalArgumentException("give at least one --root folder; the server reads no file outside them");
		}
		String callLogSetting = env == null ? null : env.get(CALL_LOG_ENV);
		if (named(callLogValue)) {
			config.callLog = file("--call-log", callLogValue);
		} else if (named(callLogSetting)) {
			try {
				config.callLog = file(CALL_LOG_ENV, callLogSetting);
			} catch (IllegalArgumentException e) {
				// an optional setting of the extension must not keep the server from starting
				System.err.println("unbbayes-mcp: " + e.getMessage() + "; the server goes on without a call log");
			}
		} else if (config.callLogArgs) {
			throw new IllegalArgumentException("--call-log-args needs --call-log FILE, or " + CALL_LOG_ENV);
		}
		config.checkHttpOptions(env);
		return config;
	}

	/**
	 * Checks the HTTP options together and settles the token: from {@code --token}, else from the
	 * environment, else a random one (unless {@code --no-auth}). The rules are the safe defaults of
	 * the design (docs/developer/mcp-server-design.md, D4): no unauthenticated server that other
	 * computers can reach.
	 */
	private void checkHttpOptions(Map<String, String> env) {
		if (httpPort < 0) {
			// stdio: the HTTP options make no sense, and a silently ignored --token would mislead
			if (noAuth || token != null || !allowedOrigins.isEmpty() || !DEFAULT_HOST.equals(host)) {
				throw new IllegalArgumentException("--host, --token, --no-auth and --allow-origin need --http PORT");
			}
			return;
		}
		if (token == null && env != null) {
			String fromEnv = env.get(TOKEN_ENV);
			if (fromEnv != null && !fromEnv.isEmpty()) {
				token = fromEnv;
			}
		}
		if (noAuth) {
			if (token != null && env != null && token.equals(env.get(TOKEN_ENV))) {
				token = null; // --no-auth wins over a variable left in the environment
			}
			if (token != null) {
				throw new IllegalArgumentException("--no-auth and --token contradict each other");
			}
			if (!isLoopback(host)) {
				throw new IllegalArgumentException("--no-auth is only allowed when --host is a loopback address"
						+ " (127.0.0.1, ::1, localhost); other computers could otherwise use the server");
			}
			return;
		}
		if (token == null) {
			token = HttpTransport.randomToken();
			tokenGenerated = true;
		} else {
			checkTokenStrength(token);
		}
	}

	/**
	 * Refuses a token a person could not use or an attacker would guess. The message never repeats
	 * the token: it would end up in a terminal, a log or a launcher's error dialog.
	 *
	 * @throws IllegalArgumentException if the token is short, has few different characters, or has
	 * a character that cannot travel in an {@code Authorization} header unchanged (a space, a
	 * control character, anything outside printable ASCII)
	 */
	static void checkTokenStrength(String token) {
		if (token.length() < MIN_TOKEN_LENGTH) {
			throw new IllegalArgumentException("the token must have at least " + MIN_TOKEN_LENGTH + " characters");
		}
		for (int i = 0; i < token.length(); i++) {
			char c = token.charAt(i);
			if (c <= ' ' || c >= 127) {
				// a space at either end would also be trimmed off by the header check, so it could never match
				throw new IllegalArgumentException("the token may only have printable ASCII characters, no spaces");
			}
		}
		if (token.chars().distinct().count() < MIN_TOKEN_DISTINCT) {
			throw new IllegalArgumentException("the token is too easy to guess: use at least " + MIN_TOKEN_DISTINCT
					+ " different characters, for example the output of: openssl rand -hex 24");
		}
	}

	/** @return true if the host name or address is a loopback address (resolving the name if needed) */
	static boolean isLoopback(String host) {
		try {
			for (InetAddress address : InetAddress.getAllByName(host)) {
				if (!address.isLoopbackAddress()) {
					return false;
				}
			}
			return true;
		} catch (UnknownHostException e) {
			return false;
		}
	}

	private static int port(String value) {
		try {
			int port = Integer.parseInt(value);
			if (port >= 0 && port <= 65535) {
				return port;
			}
		} catch (NumberFormatException e) {
			// below
		}
		throw new IllegalArgumentException("--http needs a port number from 0 to 65535, not " + value);
	}

	/** Normalises an origin ("https://Example.org/" to "https://example.org") and checks its form. */
	private static String origin(String value) {
		String origin = value.endsWith("/") ? value.substring(0, value.length() - 1) : value;
		if (!origin.matches("(?i)https?://[^/\\s]+")) {
			throw new IllegalArgumentException("--allow-origin needs scheme://host[:port], like https://example.org, not "
					+ value);
		}
		return origin.toLowerCase(java.util.Locale.ROOT);
	}

	/**
	 * The folder used when the extension's "Networks folder" setting has no value: {@code Documents/UnBBayes}
	 * in the user's home. Never the home folder itself or the working directory.
	 */
	static Path defaultRoot() {
		String home = System.getProperty("user.home");
		if (home == null || home.trim().isEmpty()) {
			throw new IllegalArgumentException("no --root given and the home folder is unknown; give one with --root DIR");
		}
		return Paths.get(home, "Documents", "UnBBayes");
	}

	/** Whether a file was named: like a blank --root, an extension setting that nobody filled in is not one. */
	private static boolean named(String value) {
		return value != null && !value.trim().isEmpty() && !value.contains("${");
	}

	/**
	 * A file named by the user, as an absolute path. "~/" is the home folder: no shell expands it in a client's settings.
	 * Quotes around the whole value are taken off: Windows' "Copy as path" adds them.
	 */
	private static Path file(String option, String given) {
		String value = given.trim();
		if (value.length() > 2 && value.startsWith("\"") && value.endsWith("\"")) {
			value = value.substring(1, value.length() - 1);
		}
		String home = System.getProperty("user.home");
		String path = value.startsWith("~/") && home != null ? home + value.substring(1) : value;
		try {
			return Paths.get(path).toAbsolutePath();
		} catch (java.nio.file.InvalidPathException e) {
			throw new IllegalArgumentException(option + " needs a file name, not " + value);
		}
	}

	private static Path realFolder(String value, boolean create) {
		Path path = Paths.get(value);
		if (create && !Files.exists(path)) {
			try {
				Files.createDirectories(path);
			} catch (IOException e) {
				throw new IllegalArgumentException("--root " + value + " could not be created: " + e.getMessage());
			}
		}
		if (!Files.isDirectory(path)) {
			throw new IllegalArgumentException("--root " + value + " is not an existing folder");
		}
		try {
			return path.toRealPath();
		} catch (IOException e) {
			throw new IllegalArgumentException("--root " + value + ": " + e.getMessage());
		}
	}

	private static long positive(String option, String value) {
		try {
			long ret = Long.parseLong(value);
			if (ret > 0) {
				return ret;
			}
		} catch (NumberFormatException e) {
			// below
		}
		throw new IllegalArgumentException(option + " needs a positive whole number, not " + value);
	}

	/** The allowed folders, as real paths (symbolic links resolved). */
	public List<Path> getRoots() {
		return Collections.unmodifiableList(roots);
	}

	/** Folders that may be opened from but never saved into (the bundled examples), as real paths. */
	public List<Path> getReadOnlyRoots() {
		return Collections.unmodifiableList(readOnlyRoots);
	}

	public long getMaxFileBytes() {
		return maxFileBytes;
	}

	public int getMaxNodes() {
		return maxNodes;
	}

	public long getMaxCliqueEntries() {
		return maxCliqueEntries;
	}

	public int getMaxNetworks() {
		return maxNetworks;
	}

	/**
	 * The time limit of every tool call, not only open_network and query; the learning calls get
	 * {@link #getLearnTimeoutSeconds()} on top. After a call times out, the server refuses calls
	 * until its thread ends ({@link McpTools#BUSY}).
	 */
	public long getTimeoutMillis() {
		return timeoutMillis;
	}

	/**
	 * How long the learner may run in one learn_network or fit_cpts call (#736). Past it the call
	 * fails with {@code timeout}, and its network stays open and unchanged.
	 */
	public int getLearnTimeoutSeconds() {
		return learnTimeoutSeconds;
	}

	/** The largest data file load_data reads, in bytes (#736). */
	public long getMaxDataFileBytes() {
		return maxDataFileBytes;
	}

	/** The most rows a data set may have (#736). */
	public int getMaxDataRows() {
		return maxDataRows;
	}

	/** The most cells (rows times columns) all the data sets of one open network may hold together (#736). */
	public long getMaxDataCells() {
		return maxDataCells;
	}

	/**
	 * True with {@code --read-only}: the server lists only actions that change no network and
	 * write no file (plus open_network and the evidence actions, which change neither), as the
	 * first prototype did (#139).
	 */
	public boolean isReadOnly() {
		return readOnly;
	}

	/** @return true with {@code --http}: serve Streamable HTTP instead of stdio */
	public boolean isHttp() {
		return httpPort >= 0;
	}

	/** @return the port given with {@code --http} (0 means a free one), or -1 for stdio */
	public int getHttpPort() {
		return httpPort;
	}

	/** @return the address to listen on with {@code --http} */
	public String getHost() {
		return host;
	}

	/** @return the bearer token HTTP clients must send, or null with {@code --no-auth} */
	public String getToken() {
		return token;
	}

	/** @return true if the token was made at start-up (so it must be shown to the user) */
	public boolean isTokenGenerated() {
		return tokenGenerated;
	}

	/** @return the origins accepted besides loopback ones, lower case, without a final slash */
	public List<String> getAllowedOrigins() {
		return Collections.unmodifiableList(allowedOrigins);
	}

	/** @return the file that gets one line per tool call (#1981), or null if none was named */
	public Path getCallLog() {
		return callLog;
	}

	/** @return true if the call log also gets the arguments' values */
	public boolean isCallLogArgs() {
		return callLogArgs;
	}

	/** For tests: read-only or not. */
	ServerConfig withReadOnly(boolean readOnly) {
		this.readOnly = readOnly;
		return this;
	}

	/** For tests: a shorter time limit. */
	ServerConfig withTimeoutMillis(long millis) {
		this.timeoutMillis = millis;
		return this;
	}

	/** For tests. */
	ServerConfig withMaxFileBytes(long bytes) {
		this.maxFileBytes = bytes;
		return this;
	}

	/** For tests. */
	ServerConfig withMaxNetworks(int count) {
		this.maxNetworks = count;
		return this;
	}

	/** True when {@code --version} or {@code -V} was given: print the version and exit. */
	boolean isVersion() {
		return version;
	}

	boolean isHelp() {
		return help;
	}

	boolean isDebug() {
		return debug;
	}
}
