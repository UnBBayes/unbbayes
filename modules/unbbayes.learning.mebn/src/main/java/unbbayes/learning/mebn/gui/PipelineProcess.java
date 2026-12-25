package unbbayes.learning.mebn.gui;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Runs {@code mebn-learning e2e} as a child process (#2582, Uber TL's condition 2): an argument list, never a shell
 * string; standard error merged into standard output and handed over line by line; {@link #cancel()} ends the whole
 * process tree. No Swing here, so tests run it headless.
 */
public class PipelineProcess {

	/** Receives each line the program prints. */
	public interface LineSink {
		void line(String line);
	}

	/** The exit code {@link #run} returns when the run was cancelled. */
	public static final int CANCELLED = -1;

	/** What a line with the reason of a failure begins with. */
	static final String ERROR = "mebn-learning: error: ";

	/** How long a cancelled program has to end by itself. */
	static final int GRACE_SECONDS = 5;

	private static final boolean WINDOWS = System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");

	private final List<String> argv;
	private final File workingDir;
	private volatile Process process;
	private volatile boolean cancelled;

	/**
	 * @param argv the program and its arguments
	 * @param workingDir the folder to run in, or null for the current one
	 */
	public PipelineProcess(List<String> argv, File workingDir) {
		this.argv = argv;
		this.workingDir = workingDir;
	}

	/**
	 * Starts the program and blocks until it ends.
	 *
	 * @param sink gets every output line, on this thread
	 * @return the exit code, or {@link #CANCELLED}
	 * @throws IOException if the program cannot start
	 */
	public int run(LineSink sink) throws IOException {
		ProcessBuilder pb = new ProcessBuilder(argv);
		pb.redirectErrorStream(true);
		if (workingDir != null) {
			pb.directory(workingDir);
		}
		synchronized (this) {
			if (cancelled) {
				return CANCELLED;
			}
			process = pb.start();
		}
		process.getOutputStream().close();
		BufferedReader in = new BufferedReader(new InputStreamReader(process.getInputStream(), StandardCharsets.UTF_8));
		try {
			String line;
			while ((line = in.readLine()) != null) {
				sink.line(line);
			}
		} catch (IOException e) {
			if (!cancelled) {
				throw e;
			}
		} finally {
			in.close();
		}
		try {
			int code = process.waitFor();
			return cancelled ? CANCELLED : code;
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			cancel();
			return CANCELLED;
		}
	}

	/** @return the program and its arguments */
	public List<String> getArgv() {
		return argv;
	}

	/** @return whether {@link #cancel()} was called */
	public boolean isCancelled() {
		return cancelled;
	}

	/**
	 * Ends the program and every process it started (a launcher such as uv or a Python script starts children). On macOS and Linux
	 * the program is asked first, so that it can stop its Java and record that it was cancelled (#3012); it has
	 * {@value #GRACE_SECONDS} seconds. What is left then is ended by force, as everything is at once on Windows, which has no such
	 * request. Returns at once.
	 */
	public void cancel() {
		final Process p;
		synchronized (this) {
			cancelled = true;
			p = process;
		}
		if (p == null) {
			return;
		}
		final List<Object> family = descendants(p); // before it ends: afterwards nobody can say whose children they were
		if (WINDOWS) {
			end(family);
			p.destroyForcibly();
			return;
		}
		ask(p);
		Thread t = new Thread("mebn-learning cancel") {
			@Override
			public void run() {
				try {
					p.waitFor(GRACE_SECONDS, TimeUnit.SECONDS);
				} catch (InterruptedException e) {
					Thread.currentThread().interrupt();
				}
				family.addAll(descendants(p)); // those it started since
				end(family);
				p.destroyForcibly();
			}
		};
		t.setDaemon(true);
		t.start();
	}

	/**
	 * The processes a process started, theirs included, as {@code ProcessHandle}s. Java 8 has none; the module targets Java 8, so
	 * they are reached by reflection.
	 */
	private static List<Object> descendants(Process p) {
		List<Object> all = new ArrayList<Object>();
		try {
			Object stream = Process.class.getMethod("descendants").invoke(p);
			// through the public interfaces: the stream's own class is internal to java.base
			Iterator<?> it = (Iterator<?>) Class.forName("java.util.stream.BaseStream").getMethod("iterator").invoke(stream);
			while (it.hasNext()) {
				all.add(it.next());
			}
		} catch (ReflectiveOperationException e) {
			// Java 8: only the process itself can be ended
		} catch (RuntimeException e) {
			// a process that ended meanwhile
		}
		return all;
	}

	/** Asks the program to end. Process.destroy() would also close its output, and its last lines would be lost; its handle doesn't. */
	private static void ask(Process p) {
		try {
			Object handle = Process.class.getMethod("toHandle").invoke(p);
			Class.forName("java.lang.ProcessHandle").getMethod("destroy").invoke(handle);
		} catch (ReflectiveOperationException e) {
			p.destroy(); // Java 8
		}
	}

	private static void end(List<Object> handles) {
		for (Object handle : handles) {
			try {
				Class.forName("java.lang.ProcessHandle").getMethod("destroyForcibly").invoke(handle);
			} catch (ReflectiveOperationException e) {
				// it ended already
			}
		}
	}
}
