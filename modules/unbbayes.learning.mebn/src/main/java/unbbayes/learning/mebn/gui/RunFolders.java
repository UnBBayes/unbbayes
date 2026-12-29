package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The runs of the window's <i>Recent</i> list (#3017). A run folder can be anywhere, so their places are kept in one file in the
 * user's UnBBayes folder, one JSON object a line, oldest first. What a run was and how it ended is always read from the run folder itself.
 */
public class RunFolders {

	/** How many runs the list keeps. */
	static final int KEPT = 20;

	/** One run of the list. */
	public static final class Run {
		private final LearningPath path;
		private final File dir;
		private final String name;
		private final long started;
		private final List<ProgressEvent> events;
		private final JSONObject record;
		private final String problem;
		private final JSONObject inputs;

		private Run(LearningPath path, File dir, String name, long started, List<ProgressEvent> events, JSONObject record, String problem,
				JSONObject inputs) {
			this.inputs = inputs;
			this.path = path;
			this.dir = dir;
			this.name = name;
			this.started = started;
			this.events = events;
			this.record = record;
			this.problem = problem;
		}

		public LearningPath getPath() {
			return path;
		}

		public File getDir() {
			return dir;
		}

		/** @return the name of what was learned from */
		public String getName() {
			return name;
		}

		/** @return when it started, in milliseconds */
		public long getStarted() {
			return started;
		}

		/** @return the resource key of the reason why the folder can't be read, or null when it can */
		public String getProblem() {
			return problem;
		}

		/** @return what the run was (run.json), empty when it didn't get that far */
		public JSONObject getRecord() {
			return record;
		}

		/** @return what was asked for, or null when the list doesn't know it */
		RunRequest getRequest() {
			return inputs == null ? null : path.request(inputs, dir);
		}

		/** @return whether this UnBBayes is running it now, so that no last line in its folder doesn't mean that it was killed */
		boolean isGoing() {
			return PipelineRun.isGoing(dir) || LearnRun.going(dir) != null;
		}

		/** @return the run as the window shows it; only for a folder that can be read */
		public RunModel toModel() {
			RunModel model = new RunModel(path, name);
			model.replay(events);
			return model;
		}
	}

	private final File file;

	/** The list of this user. */
	public RunFolders() {
		this(new File(new File(System.getProperty("user.home"), ".unbbayes"), "mebn-learning-runs.jsonl"));
	}

	/** @param file where the list is kept; it needn't exist */
	public RunFolders(File file) {
		this.file = file;
	}

	/**
	 * Puts a run on top of the list. When the list can't be written, the run just isn't listed: that is no reason to stop it.
	 *
	 * @param name the name of what is learned from
	 * @param inputs what was asked for ({@link RunRequest#toJson}), for <i>Run again</i>, or null
	 */
	public synchronized void add(LearningPath path, File dir, String name, JSONObject inputs) {
		List<JSONObject> all = read();
		String place = dir.getAbsolutePath();
		for (int i = all.size() - 1; i >= 0; i--) {
			if (place.equals(all.get(i).optString("dir"))) {
				all.remove(i);
			}
		}
		all.add(new JSONObject().put("dir", place).put("path", path.getId()).put("name", name).put("started", System.currentTimeMillis())
				.putOpt("inputs", inputs));
		StringBuilder text = new StringBuilder();
		for (JSONObject line : all.subList(Math.max(0, all.size() - KEPT), all.size())) {
			text.append(line).append('\n');
		}
		try {
			File folder = file.getAbsoluteFile().getParentFile();
			Files.createDirectories(folder.toPath());
			File part = File.createTempFile(file.getName(), ".part", folder); // so that a full disk can't leave half a list
			Files.write(part.toPath(), text.toString().getBytes(StandardCharsets.UTF_8));
			Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
		} catch (IOException e) {
			System.err.println("MEBN Learning: could not save the list of runs in " + file + ": " + e);
		}
	}

	/**
	 * Reads every run folder, so call it off the Swing thread.
	 *
	 * @return the runs, newest first
	 */
	public synchronized List<Run> list() {
		List<Run> runs = new ArrayList<Run>();
		for (JSONObject line : read()) {
			LearningPath path = LearningPaths.byId(line.optString("path"));
			String dir = line.optString("dir");
			if (path != null && !dir.isEmpty()) { // else a later UnBBayes wrote it
				runs.add(open(path, new File(dir), line.optString("name"), line.optLong("started"), line.optJSONObject("inputs")));
			}
		}
		Collections.reverse(runs);
		return runs;
	}

	private static Run open(LearningPath path, File dir, String name, long started, JSONObject inputs) {
		String problem = null;
		List<ProgressEvent> events = new ArrayList<ProgressEvent>();
		JSONObject record = new JSONObject();
		RunFolder folder = new RunFolder(dir);
		if (!dir.isDirectory()) {
			problem = "runGone";
		} else {
			try {
				if (folder.events().isFile()) {
					events = folder.readEvents();
				} else if (folder.missing().isEmpty()) { // a finished run of mebn-learning 0.2.0
					events.add(ProgressEvent.parse("{\"v\": 1, \"event\": \"run\", \"state\": \"done\"}"));
				} else {
					problem = "runNoRecord";
				}
				if (folder.record().isFile()) {
					record = new JSONObject(text(folder.record()));
				}
			} catch (IOException e) {
				problem = "runUnreadable";
			} catch (JSONException e) {
				problem = "runUnreadable";
			}
		}
		return new Run(path, dir, name, started, events, record, problem, inputs);
	}

	private List<JSONObject> read() {
		List<JSONObject> all = new ArrayList<JSONObject>();
		if (!file.isFile()) {
			return all;
		}
		try {
			for (String line : text(file).split("\n")) {
				try {
					all.add(new JSONObject(line));
				} catch (JSONException e) {
					// a damaged line: the other runs are still listed
				}
			}
		} catch (IOException e) {
			System.err.println("MEBN Learning: could not read the list of runs in " + file + ": " + e);
		}
		return all;
	}

	private static String text(File f) throws IOException {
		return new String(Files.readAllBytes(f.toPath()), StandardCharsets.UTF_8);
	}
}
