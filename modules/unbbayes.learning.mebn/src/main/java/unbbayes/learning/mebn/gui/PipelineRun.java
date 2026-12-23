package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;

/**
 * One run of the "Learn MTheory from data..." menu item without its window (#2582): starts
 * {@code mebn-learning e2e} for a request, streams the output and says how it ended. The dialog runs it on a
 * background thread; the headless tests run it with a fake program.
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

		Outcome(Status status, int exitCode, RunFolder folder, List<File> missing, String error) {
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
	}

	private final E2eRequest request;
	private final PipelineProcess process;

	/**
	 * @param request what to run
	 * @param program how to start mebn-learning (its executable, or a test's longer prefix)
	 */
	public PipelineRun(E2eRequest request, List<String> program) {
		this.request = request;
		// runs in the run folder's parent, which run() creates first
		this.process = new PipelineProcess(request.argv(program), request.getOutDir().getAbsoluteFile().getParentFile());
	}

	/** @return the argument list this run starts, for the log */
	public List<String> argv(List<String> program) {
		return request.argv(program);
	}

	/**
	 * Blocks until the program ends.
	 *
	 * @param sink gets each output line
	 * @return how it ended
	 */
	public Outcome run(PipelineProcess.LineSink sink) {
		RunFolder folder = new RunFolder(request.getOutDir());
		File parent = request.getOutDir().getAbsoluteFile().getParentFile();
		if (parent != null && !parent.isDirectory()) {
			parent.mkdirs();
		}
		int code;
		try {
			code = process.run(sink);
		} catch (IOException e) {
			return new Outcome(Status.START_FAILED, 0, folder, Collections.<File>emptyList(), e.getMessage());
		}
		if (code == PipelineProcess.CANCELLED || process.isCancelled()) {
			return new Outcome(Status.CANCELLED, code, folder, Collections.<File>emptyList(), null);
		}
		if (code != 0) {
			return new Outcome(Status.FAILED, code, folder, Collections.<File>emptyList(), null);
		}
		List<File> missing = folder.missing();
		return new Outcome(missing.isEmpty() ? Status.DONE : Status.MISSING, 0, folder, missing, null);
	}

	/** Ends the program and its children; {@link #run} then returns {@link Status#CANCELLED}. */
	public void cancel() {
		process.cancel();
	}
}
