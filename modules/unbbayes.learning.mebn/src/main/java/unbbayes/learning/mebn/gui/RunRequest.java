package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.List;

import org.json.JSONObject;

/** What the learning program is asked to do (#3020): its command and its run folder. {@link LearnRun} starts it, and can start it again. */
public interface RunRequest {

	/** @return the run folder */
	File getOutDir();

	/**
	 * @param program how to start {@code mebn-learning}: its executable, or a longer prefix (a test's fake)
	 * @return the full argument list for {@link ProcessBuilder}
	 */
	List<String> argv(List<String> program);

	/** @return the files a finished run must have left, and hasn't */
	List<File> missing();

	/** @return what the list of runs keeps, so that a run opened from it can be run again */
	JSONObject toJson();
}
