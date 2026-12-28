package unbbayes.learning.mebn.gui;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import org.json.JSONException;
import org.json.JSONObject;

/**
 * The files a finished {@code mebn-learning e2e} run leaves in its run folder, as the comparison report's layout
 * names them (python/mebn-learning/docs/comparison-report.md): the original MTheory, the learned one and the
 * report (#2582).
 */
public final class RunFolder {

	private final File dir;

	public RunFolder(File dir) {
		this.dir = dir;
	}

	public File getDir() {
		return dir;
	}

	/** @return the original MTheory the run started from */
	public File original() {
		return new File(dir, "original.ubf");
	}

	/** @return the learned MTheory */
	public File learned() {
		return new File(new File(dir, "learned"), "learned.ubf");
	}

	/** @return the comparison report, rendered from report.json */
	public File reportMarkdown() {
		return new File(dir, "report.md");
	}

	/** @return the report with everything it has to say, for a program to read */
	public File report() {
		return new File(dir, "report.json");
	}

	/** @return which table each attribute of the original was drawn into */
	File mapping() {
		return new File(dir, "mapping.json");
	}

	/** The questions of a check's report, and what its population gave. */
	File queries() {
		return new File(dir, "queries.json");
	}

	/** @return the learned model with its probabilities, for the program to ask */
	File theory() {
		return new File(new File(dir, "learned"), "theory.json");
	}

	/** @return the user's own tables as the program learned from them (#3014) */
	File data() {
		return new File(new File(dir, "check"), "data");
	}

	/** @return the rows of the user's tables that were left out, and why */
	File leftOut() {
		return new File(new File(dir, "check"), "left-out.csv");
	}

	/** @return the run's progress events, one a line (#3012); mebn-learning 0.2.0 wrote none */
	public File events() {
		return new File(dir, "events.jsonl");
	}

	/** @return the events of {@link #events()}, in order; other lines are left out */
	public List<ProgressEvent> readEvents() throws IOException {
		List<ProgressEvent> all = new ArrayList<ProgressEvent>();
		for (String line : new String(Files.readAllBytes(events().toPath()), StandardCharsets.UTF_8).split("\n")) {
			ProgressEvent event = ProgressEvent.parse(line);
			if (event != null) {
				all.add(event);
			}
		}
		return all;
	}

	/** @return what lets the program go on after a stop (#3153); mebn-learning 0.2.0 wrote none */
	public File state() {
		return new File(dir, "state.json");
	}

	/** @return the version of mebn-learning that made the folder, which alone can go on in it, or null when it doesn't say */
	String madeBy() {
		try {
			JSONObject record = new JSONObject(new String(Files.readAllBytes(state().toPath()), StandardCharsets.UTF_8)).optJSONObject("record");
			JSONObject versions = record == null ? null : record.optJSONObject("versions");
			return versions == null ? null : versions.optString("mebn_learning", null);
		} catch (IOException e) {
			return null; // the program will say what is wrong with it
		} catch (JSONException e) {
			return null;
		}
	}

	/** @return what the run was: its inputs, seed and sizes; written late, so a run that failed may have none */
	public File record() {
		return new File(dir, "run.json");
	}

	/** @return the files of {@link #original()}, {@link #learned()} and {@link #reportMarkdown()} that are missing */
	public List<File> missing() {
		List<File> missing = new ArrayList<File>();
		for (File f : new File[] { original(), learned(), reportMarkdown() }) {
			if (!f.isFile()) {
				missing.add(f);
			}
		}
		return missing;
	}
}
