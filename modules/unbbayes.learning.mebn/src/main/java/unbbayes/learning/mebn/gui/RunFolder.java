package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.ArrayList;
import java.util.List;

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
