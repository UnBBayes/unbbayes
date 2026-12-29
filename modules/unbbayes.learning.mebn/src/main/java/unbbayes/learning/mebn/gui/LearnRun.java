package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.swing.SwingUtilities;

import org.json.JSONObject;

/**
 * A run of the window (#3020): starts it, stops it, and starts it again at the step it stopped in. It goes on when the window is closed, so those
 * that are going are kept here, and the window finds them again. Swing thread only, but for {@link #going}.
 */
final class LearnRun {

	private static final Map<File, LearnRun> GOING = new ConcurrentHashMap<File, LearnRun>();

	private final RunModel model;
	private final RunRequest request;
	private final RunFolders folders;
	private final ProgramLocator locator;
	private final ProgramInstaller installer;
	/** A test's fake program; null runs the located one. */
	List<String> fake;
	private PipelineRun current;
	private boolean stopping;
	private boolean listed;
	private File java;

	LearnRun(RunModel model, RunRequest request, RunFolders folders, ProgramLocator locator, ProgramInstaller installer) {
		this.model = model;
		this.request = request;
		this.folders = folders;
		this.locator = locator;
		this.installer = installer;
	}

	/** @return the run going on in a folder, or null */
	static LearnRun going(File dir) {
		return GOING.get(dir.getAbsoluteFile());
	}

	/** @return whether a run learns from these tables now */
	static boolean learnsFrom(File source) {
		for (LearnRun run : GOING.values()) {
			if (run.request instanceof OwnDataRequest && ((OwnDataRequest) run.request).getSource().getAbsoluteFile().equals(source.getAbsoluteFile())) {
				return true;
			}
		}
		return false;
	}

	RunModel getModel() {
		return model;
	}

	RunRequest getRequest() {
		return request;
	}

	File getDir() {
		return request.getOutDir().getAbsoluteFile();
	}

	/** @return whether the user stopped it and it hasn't ended yet */
	boolean isStopping() {
		return stopping;
	}

	/** @return whether the program could go on in the folder: it starts anew in an empty one, and knows the others by their state.json */
	boolean canGoOn() {
		return E2eRequest.isEmptyOrAbsent(getDir()) || new RunFolder(getDir()).state().isFile();
	}

	File getJava() {
		return java;
	}

	/**
	 * Uses another Java from the next start on.
	 *
	 * @return whether the file is a program that can be started
	 */
	boolean setJava(File file) {
		if (!file.isFile() || !file.canExecute() || locator.refuses(file.getPath())) {
			return false;
		}
		java = file;
		return true;
	}

	void start() {
		begin(false);
	}

	/** Goes on in the same folder: the program keeps the steps that are finished. */
	void again() {
		begin(true);
	}

	/** @return why this version of the program can't learn from tables with these settings, or null when it can */
	static String tooOld(String version, LearnSettings settings) {
		return ProgramInstaller.isOlder(version, StartPage.OWN_DATA_SINCE) ? RunModel.TOO_OLD
				: LearnSettings.CELL1.equals(settings.getPrior()) && ProgramInstaller.isOlder(version, LearnSettings.PRIOR_SINCE) ? RunModel.TOO_OLD_FOR_PRIOR : null;
	}

	private void begin(final boolean goOn) {
		if (GOING.putIfAbsent(getDir(), this) != null) {
			return;
		}
		stopping = false;
		listed = false;
		current = null;
		final File located = fake != null ? null : locator.locate();
		final List<String> program = fake != null ? fake : located == null ? null : Collections.singletonList(located.getAbsolutePath());
		model.starting();
		Thread t = new Thread("mebn-learning version") {
			@Override
			public void run() {
				String version = installer.version(located);
				final String refused = goOn && isOtherVersion(new RunFolder(getDir()).madeBy(), version) ? RunModel.OTHER_VERSION
						: request instanceof OwnDataRequest && version != null ? tooOld(version, ((OwnDataRequest) request).getSettings()) : null;
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						launch(program, goOn, refused);
					}
				});
			}
		};
		t.setDaemon(true);
		t.start();
	}

	/** The program would refuse too; this says why in words. A version that can't be told is left to it. */
	static boolean isOtherVersion(String madeBy, String program) {
		return madeBy != null && program != null && !madeBy.equals(program);
	}

	/** @param refused why this program can't be used, or null */
	private void launch(List<String> program, boolean goOn, String refused) {
		if (stopping || refused != null || program == null) {
			GOING.remove(getDir());
			if (stopping) {
				model.finished(new PipelineRun.Outcome(PipelineRun.Status.CANCELLED, PipelineProcess.CANCELLED, new RunFolder(getDir()), Collections.<File>emptyList(), null));
			} else {
				model.refused(refused != null ? refused : RunModel.CANNOT_START);
			}
			return;
		}
		current = PipelineRun.withProgress(request, program, java, goOn);
		model.line("$ " + PipelineRun.commandLine(current.argv()));
		current.start(new ProgressListener() {
			public void step(String name, String state, double seconds, JSONObject detail) {
				list();
				model.step(name, state, seconds, detail);
			}

			public void line(String text) {
				model.line(text);
			}

			public void finished(PipelineRun.Outcome outcome) {
				GOING.remove(getDir());
				list();
				model.finished(outcome);
			}
		});
	}

	/** Lists the run once its folder is there: one that was refused before has nothing to open. */
	private void list() {
		if (!listed && getDir().isDirectory()) {
			listed = true;
			folders.add(model.getPath(), getDir(), model.getSource(), request.toJson());
		}
	}

	/** Stops the program. What is finished stays in the folder. */
	void cancel() {
		if (stopping || going(getDir()) != this) {
			return;
		}
		stopping = true;
		if (current != null) {
			current.cancel();
		}
		model.stopping();
	}
}
