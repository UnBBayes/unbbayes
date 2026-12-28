package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.SwingUtilities;

import org.json.JSONObject;

/**
 * One run of {@code mebn-learning e2e}, without a window (#2582): starts it for a request, streams the output and says how it ended.
 * The dialog of 0.2.0 calls {@link #run} on its own background thread. The MEBN Learning window calls {@link #start}, which follows the
 * program's progress events and tells a {@link ProgressListener} on the Swing thread (#3017). The headless tests run a fake program.
 */
public class PipelineRun {

	/** How a run ended. */
	public enum Status {
		/** Exit 0 and the run folder holds the original, the learned MTheory and the report. */
		DONE,
		/** Exit 0 but a file is missing (see {@link Outcome#getMissing()}). */
		MISSING,
		/** A nonzero exit code. */
		FAILED,
		/** The program could not start. */
		START_FAILED,
		/** The user cancelled. */
		CANCELLED
	}

	/** The result of {@link PipelineRun#run}. */
	public static final class Outcome {
		private final Status status;
		private final int exitCode;
		private final RunFolder folder;
		private final List<File> missing;
		private final String error;
		/** The run's last progress event, or null. */
		private final ProgressEvent last;

		Outcome(Status status, int exitCode, RunFolder folder, List<File> missing, String error) {
			this(status, exitCode, folder, missing, error, null);
		}

		Outcome(Status status, int exitCode, RunFolder folder, List<File> missing, String error, ProgressEvent last) {
			this.last = last;
			this.status = status;
			this.exitCode = exitCode;
			this.folder = folder;
			this.missing = missing;
			this.error = error;
		}

		public Status getStatus() {
			return status;
		}

		public int getExitCode() {
			return exitCode;
		}

		public RunFolder getFolder() {
			return folder;
		}

		public List<File> getMissing() {
			return missing;
		}

		/** @return why the program could not start, for {@link Status#START_FAILED} */
		public String getError() {
			return error;
		}

		/** @return the program's step a run started with {@link PipelineRun#start} stopped in, or null */
		public String getStoppedIn() {
			return last == null ? null : last.getStep();
		}

		/** @return why it failed, one of the reasons of events.md, or null */
		public String getReason() {
			return last == null ? null : last.getReason();
		}
	}

	/** Makes the program report its progress. mebn-learning 0.2.0 doesn't know it. */
	private static final List<String> PROGRESS = Collections.unmodifiableList(Arrays.asList("--progress", "json"));

	private static final List<String> GO_ON = Collections.singletonList("--continue");

	/** UnBBayes' runs that are going on, in the window and in the dialog. */
	private static final Map<PipelineRun, Boolean> GOING = new ConcurrentHashMap<PipelineRun, Boolean>();

	/** How long UnBBayes waits for its runs when it ends: a little more than a run gets to end by itself. */
	private static final long LEAVE_MILLIS = (PipelineProcess.GRACE_SECONDS + 1) * 1000L;

	static {
		// a run left behind would go on unseen, and Run again would then write in the same folder
		Runtime.getRuntime().addShutdownHook(new Thread("mebn-learning end") {
			@Override
			public void run() {
				stopAll(LEAVE_MILLIS);
			}
		});
	}

	private final File outDir;
	private final PipelineProcess process;
	private final RunRequest request;
	/** It is over only when its folder says how it ended, too. */
	private volatile boolean followed;

	/**
	 * @param request what to run
	 * @param program how to start mebn-learning (its executable, or a test's longer prefix)
	 */
	public PipelineRun(RunRequest request, List<String> program) {
		this(request, request.argv(program), null, Collections.<String>emptyList());
	}

	/**
	 * The program looks for Java on the PATH, and who has a desktop package of UnBBayes may have none there: it gets the Java this program runs on,
	 * which the packages have too (#3017).
	 */
	static List<String> ownJava(File javaHome) {
		for (String name : new String[] { "java.exe", "java" }) {
			File java = new File(javaHome, "bin/" + name);
			if (java.isFile()) {
				return Arrays.asList("--java", java.getPath());
			}
		}
		return Collections.emptyList();
	}

	private PipelineRun(RunRequest request, List<String> argv, File java, List<String> more) {
		this.request = request;
		outDir = request.getOutDir().getAbsoluteFile();
		List<String> all = new ArrayList<String>(argv);
		all.addAll(java != null ? Arrays.asList("--java", java.getPath()) : ownJava(new File(System.getProperty("java.home"))));
		all.addAll(more);
		// runs in the run folder's parent, which run() creates first
		process = new PipelineProcess(all, outDir.getParentFile());
	}

	/** @return a run that reports its progress, for {@link #start} */
	public static PipelineRun withProgress(RunRequest request, List<String> program) {
		return withProgress(request, program, null, false);
	}

	/**
	 * @param java the Java the program starts, or null for the one this program runs on
	 * @param goOn whether to go on in the request's folder after a stop
	 * @return a run that reports its progress, for {@link #start}
	 */
	static PipelineRun withProgress(RunRequest request, List<String> program, File java, boolean goOn) {
		List<String> more = new ArrayList<String>(PROGRESS);
		if (goOn) {
			more.addAll(GO_ON);
		}
		return new PipelineRun(request, request.argv(program), java, more);
	}

	/** @return a command as the user would type it, for people to read */
	static String commandLine(List<String> argv) {
		StringBuilder b = new StringBuilder();
		for (String a : argv) {
			b.append(b.length() == 0 ? "" : " ").append(a.contains(" ") ? "\"" + a + "\"" : a);
		}
		return b.toString();
	}

	/** @return the argument list this run starts, for the log */
	public List<String> argv() {
		return process.getArgv();
	}

	/**
	 * Starts the program and returns at once.
	 *
	 * @param listener called on the Swing thread only, for each event, each other line and the end
	 */
	public void start(final ProgressListener listener) {
		followed = true;
		GOING.put(this, true);
		Thread t = new Thread("mebn-learning run") {
			@Override
			public void run() {
				try {
					follow(listener);
				} finally {
					GOING.remove(PipelineRun.this);
				}
			}
		};
		t.setDaemon(true); // closing UnBBayes doesn't wait for it
		t.start();
	}

	private void follow(final ProgressListener listener) {
		final ProgressEvent[] last = new ProgressEvent[2]; // the run's own, and the last step's
		final Outcome how = run(new PipelineProcess.LineSink() {
			public void line(final String line) {
				final ProgressEvent event = ProgressEvent.parse(line);
				if (event != null) {
					if (event.isRun()) {
						last[0] = event.isEnd() ? event : last[0];
						return; // finished() tells it, when the program has really ended
					}
					last[1] = event;
				}
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (event == null) {
							listener.line(line);
						} else {
							listener.step(event.getStep(), event.getState(), event.getSeconds(), event.getDetail());
						}
					}
				});
			}
		});
		ProgressEvent end = last[0];
		Status status = how.getStatus();
		if (status == Status.CANCELLED && end != null && ProgressEvent.DONE.equals(end.getState()) && request.missing().isEmpty()) {
			status = Status.DONE; // it had finished before it was asked to stop
		} else if (status == Status.CANCELLED && (end == null || !ProgressEvent.CANCELLED.equals(end.getState()))) {
			end = recordCancelled(last[1] == null ? null : last[1].getStep());
		}
		GOING.remove(this);
		final Outcome outcome = new Outcome(status, how.getExitCode(), how.getFolder(), how.getMissing(), how.getError(), end);
		SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				listener.finished(outcome);
			}
		});
	}

	/**
	 * A program ended by force, as always on Windows, couldn't say that it was cancelled. Its folder has to: a run with no last event
	 * counts as failed. Nothing is written when the program hadn't made its folder yet, or did say it, but too late to be read here.
	 *
	 * @param step the step it was in, or null
	 * @return the run's last event
	 */
	private ProgressEvent recordCancelled(String step) {
		JSONObject json = new JSONObject().put("v", 1).put("event", "run").put("state", ProgressEvent.CANCELLED);
		if (step != null) {
			json.put("step", step);
		}
		Path events = new RunFolder(outDir).events().toPath();
		if (Files.isRegularFile(events)) {
			try {
				List<ProgressEvent> written = new RunFolder(outDir).readEvents();
				ProgressEvent end = written.isEmpty() ? null : written.get(written.size() - 1); // an earlier end is another run's
				if (end != null && end.isEnd()) {
					return end;
				}
				// on a line of its own: the program may have been ended in the middle of one
				Files.write(events, ("\n" + json + "\n").getBytes(StandardCharsets.UTF_8), StandardOpenOption.APPEND);
			} catch (IOException e) {
				// the window still shows the run as cancelled; only a later look at the folder won't
			}
		}
		return ProgressEvent.parse(json.toString());
	}

	/**
	 * Blocks until the program ends.
	 *
	 * @param sink gets each output line
	 * @return how it ended
	 */
	public Outcome run(PipelineProcess.LineSink sink) {
		RunFolder folder = new RunFolder(outDir);
		File parent = outDir.getParentFile();
		if (parent != null && !parent.isDirectory()) {
			parent.mkdirs();
		}
		int code;
		GOING.put(this, true);
		try {
			code = process.run(sink);
		} catch (IOException e) {
			return new Outcome(Status.START_FAILED, 0, folder, Collections.<File>emptyList(), e.getMessage());
		} finally {
			if (!followed) {
				GOING.remove(this);
			}
		}
		if (code == PipelineProcess.CANCELLED || process.isCancelled()) {
			return new Outcome(Status.CANCELLED, code, folder, Collections.<File>emptyList(), null);
		}
		if (code != 0) {
			return new Outcome(Status.FAILED, code, folder, Collections.<File>emptyList(), null);
		}
		List<File> missing = request.missing();
		return new Outcome(missing.isEmpty() ? Status.DONE : Status.MISSING, 0, folder, missing, null);
	}

	/** @return whether a run or a question is going on: the program it uses can't be replaced now (#3252) */
	static boolean isAnyGoing() {
		return !GOING.isEmpty() || AskCommand.isAnyGoing();
	}

	/** @return whether a run is going on in this folder */
	static boolean isGoing(File dir) {
		for (PipelineRun run : GOING.keySet()) {
			if (run.outDir.equals(dir.getAbsoluteFile())) {
				return true;
			}
		}
		return false;
	}

	/** Stops every run and question, and waits until the folders of the runs say so, but not longer than this. */
	static void stopAll(long millis) {
		long deadline = System.currentTimeMillis() + millis;
		AskCommand.cancelAll();
		for (PipelineRun run : GOING.keySet()) {
			run.cancel();
		}
		try {
			while (isAnyGoing() && System.currentTimeMillis() < deadline) {
				Thread.sleep(20);
			}
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		}
	}

	/** Ends the program and its children; {@link #run} then returns {@link Status#CANCELLED}. */
	public void cancel() {
		process.cancel();
	}
}
