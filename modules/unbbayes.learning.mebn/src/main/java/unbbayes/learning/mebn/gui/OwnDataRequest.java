package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/** A run of {@code mebn-learning learn-data}: the user's tables, with their choices and settings (#3019). */
final class OwnDataRequest implements RunRequest {

	private final File source;
	private final File choices;
	private final LearnSettings settings;
	private final boolean timeKnown;
	private final File outDir;

	/**
	 * @param source a folder of CSV files, or an SQLite file
	 * @param choices this run's own copy of the user's choices, which nobody changes: a run that goes on must get the same
	 * @param timeKnown whether the user saw how long it takes, and was asked when that is long; if not, the program refuses a run over its limits
	 * @param outDir the run folder
	 */
	OwnDataRequest(File source, File choices, LearnSettings settings, boolean timeKnown, File outDir) {
		this.timeKnown = timeKnown;
		this.source = source;
		this.choices = choices;
		this.settings = settings;
		this.outDir = outDir;
	}

	/** @return a new folder beside the tables, never in them; in the user's own folder when nothing can be written there */
	static File newOutDir(File source, File home) {
		File parent = source.getAbsoluteFile().getParentFile();
		if (parent == null || !parent.canWrite()) {
			parent = home;
		}
		String name = (source.isDirectory() ? source.getName() : source.getName().replaceFirst("\\.[^.]+$", "")) + "-learned";
		File dir = new File(parent, name);
		for (int i = 2; !E2eRequest.isEmptyOrAbsent(dir) || LearnRun.going(dir) != null; i++) {
			dir = new File(parent, name + "-" + i);
		}
		return dir;
	}

	File getSource() {
		return source;
	}

	File getChoices() {
		return choices;
	}

	LearnSettings getSettings() {
		return settings;
	}

	@Override
	public File getOutDir() {
		return outDir;
	}

	@Override
	public List<String> argv(List<String> program) {
		List<String> argv = new ArrayList<String>(program);
		argv.addAll(Arrays.asList("learn-data", source.getAbsolutePath(), outDir.getAbsolutePath(), "--choices", choices.getAbsolutePath()));
		argv.addAll(settings.argv());
		if (timeKnown) {
			argv.add("--go-ahead");
		}
		return Collections.unmodifiableList(argv);
	}

	@Override
	public List<File> missing() {
		List<File> missing = new ArrayList<File>(new RunFolder(outDir).missing());
		missing.remove(new RunFolder(outDir).original()); // there is none
		return missing;
	}

	@Override
	public JSONObject toJson() {
		return new JSONObject().put("source", source.getAbsolutePath()).put("choices", choices.getAbsolutePath()).put("settings", settings.toJson()).put("time_known", timeKnown);
	}

	/** @return the request {@link #toJson} came from, or null when something is missing in it */
	static OwnDataRequest fromJson(JSONObject json, File outDir) {
		String source = json.optString("source"), choices = json.optString("choices");
		return source.isEmpty() || choices.isEmpty() ? null
				: new OwnDataRequest(new File(source), new File(choices), LearnSettings.fromJson(json.optJSONObject("settings")), json.optBoolean("time_known"), outDir);
	}
}
