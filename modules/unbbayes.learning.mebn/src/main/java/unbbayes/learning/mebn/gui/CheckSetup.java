package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import javax.swing.SwingUtilities;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * What a check of the learner starts from (#3024): the model to recover, how much data to draw, the seed and where the run goes. What there is to learn
 * comes from {@code mebn-learning describe}, which is asked again after each change; a newer question replaces an older one. Swing thread only; the program
 * runs on a thread of its own.
 */
final class CheckSetup {

	static final long FIRST_SEED = 1;

	/** What the program said about one model and population. */
	private static final class Answer {
		JSONObject described;
		/** Whether the numbers are those of the population, too. */
		boolean withPopulation;
		String modelProblem;
		String populationProblem;
	}

	private final File model;
	private final List<String> program;
	private File population;
	private long seed;
	/** The run's folder as the user chose it, or null. */
	private File exact;
	/** Where the run gets a new folder, or null for beside the model. */
	private File parent;
	/** Whether the arcs that can't be learned are listed. */
	boolean reasonsOpen;
	private Answer answer = new Answer();
	private Runnable changed;
	private volatile int turn;
	private volatile PipelineProcess going;
	private boolean busy;

	/** @param program how to start mebn-learning, or null when it isn't there */
	CheckSetup(File model, List<String> program) {
		this(model, E2eRequest.defaultPopulation(model), FIRST_SEED, program);
	}

	/** An earlier run's: the next one gets a folder beside it. */
	CheckSetup(E2eRequest earlier, List<String> program) {
		this(earlier.getMtheory(), earlier.getPopulation(), Math.max(0, earlier.getSeed()), program);
		parent = earlier.getOutDir().getAbsoluteFile().getParentFile();
	}

	private CheckSetup(File model, File population, long seed, List<String> program) {
		this.model = model;
		this.population = population;
		this.seed = seed;
		this.program = program;
	}

	/** @param listener called on the Swing thread when the program has answered */
	void setListener(Runnable listener) {
		changed = listener;
	}

	File getModel() {
		return model;
	}

	/** @return the model's name, which the window and the list of runs show */
	String getName() {
		return model.getName().replaceFirst("(?i)\\.ubf$", "");
	}

	File getPopulation() {
		return population;
	}

	void setPopulation(File file) {
		population = file;
		ask();
	}

	long getSeed() {
		return seed;
	}

	void setSeed(long seed) {
		this.seed = seed;
	}

	/** @param dir an empty or a new folder, which the run gets; or one that holds something, in which it gets a new one */
	void setFolder(File dir) {
		boolean itself = dir.isFile() || E2eRequest.isEmptyOrAbsent(dir);
		exact = itself ? dir : null;
		parent = itself ? null : dir;
	}

	/** @return where the run goes: worked out each time, since a run may have been made there meanwhile */
	File getFolder() {
		return exact != null ? exact : parent != null ? E2eRequest.newDir(parent, E2eRequest.runName(model, Long.toString(seed)))
				: E2eRequest.defaultOutDir(model, Long.toString(seed));
	}

	E2eRequest request() {
		return new E2eRequest(model, population, seed, getFolder());
	}

	// ---- what the program says

	boolean isBusy() {
		return busy;
	}

	/** @return what {@code describe} said, or null when it hasn't, or couldn't read the model */
	JSONObject getDescribed() {
		return answer.described;
	}

	/** @return whether {@link #getDescribed} is about the population, too */
	boolean isWithPopulation() {
		return answer.withPopulation;
	}

	/** @return why the model can't be used, in the program's words, or null; empty when it gave no reason */
	String getModelProblem() {
		return answer.modelProblem;
	}

	/** @return why the population can't be used, or null; empty when the program gave no reason */
	String getPopulationProblem() {
		return answer.populationProblem;
	}

	/** @return whether a run can start, as far as the program can tell before it */
	boolean isReady() {
		JSONArray noValues = isWithPopulation() ? getDescribed().optJSONArray("no_values") : null;
		return !busy && isWithPopulation() && !isNothingToLearn() && (noValues == null || noValues.length() == 0);
	}

	/** @return whether the population leaves nothing to draw: the sampler refuses that */
	boolean isNothingToLearn() {
		return isWithPopulation() && getDescribed().getJSONArray("attributes").length() == 0;
	}

	/** Asks what there is to learn. What was said before stays until the answer comes. */
	void ask() {
		close();
		final int now = turn;
		final File of = population;
		busy = true;
		Thread t = new Thread("mebn-learning describe") {
			@Override
			public void run() {
				final Answer found = new Answer();
				StringBuilder error = new StringBuilder();
				if (of != null) {
					found.described = describe(of, now, error);
					found.withPopulation = found.described != null;
				}
				if (found.described == null && now == turn) { // which of the two files is it?
					String first = error.toString();
					error.setLength(0);
					found.described = describe(null, now, error);
					if (found.described == null) {
						found.modelProblem = error.toString();
					} else if (of != null) {
						found.populationProblem = first;
					}
				}
				SwingUtilities.invokeLater(new Runnable() {
					public void run() {
						if (now == turn) {
							busy = false;
							answer = found;
							if (changed != null) {
								changed.run();
							}
						}
					}
				});
			}
		};
		t.setDaemon(true);
		t.start();
	}

	/** @param error gets the program's reason when there is no description */
	private JSONObject describe(File of, int now, final StringBuilder error) {
		if (program == null) {
			return null;
		}
		List<String> argv = new ArrayList<String>(program);
		argv.addAll(Arrays.asList("describe", model.getAbsolutePath(), "--progress", "json"));
		if (of != null) {
			argv.addAll(Arrays.asList("--population", of.getAbsolutePath()));
		}
		final JSONObject[] found = new JSONObject[1];
		PipelineProcess process = new PipelineProcess(argv, null);
		going = process;
		if (now != turn) { // meanwhile
			process.cancel();
		}
		try {
			int code = process.run(new PipelineProcess.LineSink() {
				public void line(String line) {
					ProgressEvent e = ProgressEvent.parse(line);
					if (e != null && !e.isRun() && "describe".equals(e.getStep()) && ProgressEvent.DONE.equals(e.getState())) {
						found[0] = e.getDetail();
					} else if (line.startsWith(PipelineProcess.ERROR)) {
						error.append(error.length() == 0 ? "" : "\n").append(line.substring(PipelineProcess.ERROR.length()));
					}
				}
			});
			return code == 0 ? found[0] : null;
		} catch (IOException e) {
			error.append(e.getMessage());
			return null;
		}
	}

	/** Nobody waits for the answer any more. */
	void close() {
		turn++;
		busy = false;
		PipelineProcess last = going;
		if (last != null) {
			last.cancel();
		}
	}
}
