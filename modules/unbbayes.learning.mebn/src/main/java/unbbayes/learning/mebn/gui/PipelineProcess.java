package unbbayes.learning.mebn.gui;

import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Iterator;
import java.util.List;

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

	/** @return whether {@link #cancel()} was called */
	public boolean isCancelled() {
		return cancelled;
	}

	/**
	 * Ends the program and every process it started (a launcher such as uv or a Python script starts children; on
	 * Java 9 or later, which UnBBayes runs on, ProcessHandle's descendants are destroyed first).
	 */
	public void cancel() {
		Process p;
		synchronized (this) {
			cancelled = true;
			p = process;
		}
		if (p == null) {
			return;
		}
		destroyDescendants(p);
		p.destroyForcibly();
	}

	/** Java 8 has no ProcessHandle; the module targets Java 8, so it is reached by reflection. */
	private static void destroyDescendants(Process p) {
		try {
			Method descendants = Process.class.getMethod("descendants");
			Object stream = descendants.invoke(p);
			// through the public interfaces: the stream's own class is internal to java.base
			Method iterator = Class.forName("java.util.stream.BaseStream").getMethod("iterator");
			Method destroy = Class.forName("java.lang.ProcessHandle").getMethod("destroyForcibly");
			Iterator<?> it = (Iterator<?>) iterator.invoke(stream);
			while (it.hasNext()) {
				destroy.invoke(it.next());
			}
		} catch (NoSuchMethodException e) {
			// Java 8: only the process itself can be ended
		} catch (ReflectiveOperationException e) {
			// fall back to ending the process itself
		} catch (RuntimeException e) {
			// a descendant that already ended
		}
	}
}
