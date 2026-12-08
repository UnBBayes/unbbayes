package unbbayes.mcp;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Command-line options of the server: the allowed folders and the resource limits (rule 6 of #138).
 */
public final class ServerConfig {

	static final String USAGE = String.join("\n",
			"usage: java -Djava.awt.headless=true -jar unbbayes-mcp.jar --root DIR [--root DIR ...] [options]",
			"  --root DIR              folder the tools may open and save networks in (at least one; repeatable)",
			"  --max-file-mb N         largest network file to open, in MiB (default 20)",
			"  --max-nodes N           most nodes in a network (default 5000)",
			"  --max-clique-entries N  most entries in all clique tables after compiling (default 20000000)",
			"  --max-networks N        most networks kept open; the least recently used is closed (default 8)",
			"  --timeout-seconds N     time limit of every tool call (default 30)",
			"  --read-only             only tools that change no network and no file (open, describe, query, ...)",
			"  --debug                 turn on the core's debug output (it goes to stderr, like all logs)",
			"  --help                  print this text (to stderr) and exit");

	private final List<Path> roots;
	private long maxFileBytes = 20L * 1024 * 1024;
	private int maxNodes = 5000;
	private long maxCliqueEntries = 20_000_000L;
	private int maxNetworks = 8;
	private long timeoutMillis = 30_000L;
	private boolean help;
	private boolean debug;
	private boolean readOnly;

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
		List<Path> roots = new ArrayList<Path>();
		ServerConfig config = new ServerConfig(roots);
		for (int i = 0; i < args.length; i++) {
			String arg = args[i];
			if (arg.equals("--help") || arg.equals("-h")) {
				config.help = true;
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
			if (i + 1 >= args.length) {
				throw new IllegalArgumentException("missing value after " + arg);
			}
			String value = args[++i];
			switch (arg) {
			case "--root":
				roots.add(realFolder(value));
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
			default:
				throw new IllegalArgumentException("unknown option " + arg);
			}
		}
		if (roots.isEmpty() && !config.help) {
			throw new IllegalArgumentException("give at least one --root folder; the server reads no file outside them");
		}
		return config;
	}

	private static Path realFolder(String value) {
		Path path = Paths.get(value);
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
	 * The time limit of every tool call, not only open_network and query. After a call times out,
	 * the server refuses calls until its thread ends ({@link McpTools#BUSY}).
	 */
	public long getTimeoutMillis() {
		return timeoutMillis;
	}

	/**
	 * True with {@code --read-only}: the server lists only actions that change no network and
	 * write no file (plus open_network and the evidence actions, which change neither), as the
	 * first prototype did (#139).
	 */
	public boolean isReadOnly() {
		return readOnly;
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

	boolean isHelp() {
		return help;
	}

	boolean isDebug() {
		return debug;
	}
}
