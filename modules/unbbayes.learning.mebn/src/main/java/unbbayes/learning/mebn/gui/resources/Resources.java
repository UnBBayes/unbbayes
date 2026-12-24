package unbbayes.learning.mebn.gui.resources;

import java.util.ListResourceBundle;

/** English strings of the "Learn MTheory from data..." plug-in (#2582); Portuguese in {@link Resources_pt}. */
public class Resources extends ListResourceBundle {

	@Override
	protected Object[][] getContents() {
		return CONTENTS;
	}

	static final Object[][] CONTENTS = {
			{ "menuItem", "Learn MTheory from data... (preview)" },
			{ "dialogTitle", "Learn MTheory from data (preview)" },
			{ "previewNote", "<html><b>Preview.</b> MEBN Learning 0.2.0: it samples data from an MTheory, learns an MTheory back and compares the two.</html>" },
			{ "mtheoryLabel", "Original MTheory (.ubf):" },
			{ "populationLabel", "Population file (.json):" },
			{ "seedLabel", "Seed:" },
			{ "outDirLabel", "Run folder:" },
			{ "programLabel", "mebn-learning program:" },
			{ "programFromPath", "(found on PATH)" },
			{ "browse", "Browse..." },
			{ "run", "Run" },
			{ "cancel", "Cancel" },
			{ "close", "Close" },
			{ "ubfFilter", "MTheory files (*.ubf)" },
			{ "logTitle", "Output" },
			{ "statusRunning", "Running mebn-learning e2e..." },
			{ "statusCancelled", "Cancelled." },
			{ "statusFailed", "mebn-learning stopped with exit code {0}. The output above says why." },
			{ "statusStartFailed", "Could not start {0}: {1}" },
			{ "statusDone", "Done. Opening the original and the learned MTheory and the report." },
			{ "statusMissing", "The run finished but these files are missing: {0}" },
			{ "problemNoMTheory", "Choose the original MTheory file." },
			{ "problemNotUbf", "The original MTheory must be a .ubf file." },
			{ "problemPopulation", "Choose the population file (.json): which individuals to sample." },
			{ "problemOutDirNotEmpty", "The run folder already holds files; a run never overwrites another. Choose an empty or new folder." },
			{ "jsonFilter", "Population files (*.json)" },
			{ "statusFailed2", "mebn-learning stopped: bad input, or the Java side is missing (exit code 2). The output above says which." },
			{ "statusFailed3", "mebn-learning could not write the run folder (exit code 3)." },
			{ "statusFailed4", "A step of mebn-learning failed (exit code 4). The output above names the step and its log." },
			{ "problemDevicePath", "On Windows, choose mebn-learning.exe by its normal path (for example C:\\Users\\you\\.local\\bin\\mebn-learning.exe), not a \\\\?\\ or \\\\.\\ path: UnBBayes refuses those to be safe." },
			{ "problemNotExe", "On Windows, choose mebn-learning.exe: UnBBayes runs only an .exe program, since a batch file (.bat, .cmd) cannot be run safely with file paths as its arguments." },
			{ "problemNoOutDir", "Choose the run folder." },
			{ "problemOutDirIsFile", "The run folder is a file." },
			{ "problemNumber", "The seed must be a whole number." },
			{ "notFoundTitle", "mebn-learning not found" },
			// a text with a {0} goes through MessageFormat, where an apostrophe is written twice (#2712)
			{ "notFoundText", "<html>UnBBayes runs the <code>mebn-learning</code> program, and it is not set here or on the PATH.<br><br>"
					+ "Install it with <a href=\"https://docs.astral.sh/uv/\">uv</a>:<br>"
					+ "<code>uv tool install \"git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning\"</code><br>"
					+ "or with pipx:<br>"
					+ "<code>pipx install \"git+https://github.com/UnBBayes/unbbayes@mebn-learning-v0.2.0#subdirectory=python/mebn-learning\"</code><br><br>"
					+ "Then restart UnBBayes, or choose the program with Browse in this dialog.<br>"
					+ "The tutorial''s first step explains it: {0}</html>" },
			{ "tutorialUrl", "https://unbbayes.org/unbbayes/tutorials/mebn-learning-gui/#what-you-need" },
			{ "originalTitle", "Original: {0}" },
			{ "learnedTitle", "Learned: {0}" },
			{ "reportTitle", "Comparison report: {0}" },
			{ "openFailed", "Could not open {0}: {1}" }, };
}
