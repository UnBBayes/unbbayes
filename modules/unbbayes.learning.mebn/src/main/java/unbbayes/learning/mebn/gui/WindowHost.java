package unbbayes.learning.mebn.gui;

import java.io.File;

/**
 * What the MEBN Learning window needs from UnBBayes (#3017). Its pages know only this, never {@code UnBBayesFrame}, so that Core 5.1
 * can take them over (the Uber TL's ruling on #3133).
 */
public interface WindowHost {

	/** @return the .ubf file of the topmost MTheory window, or null */
	File openMTheory();

	/** Checks the learner on an MTheory with a program that is too old for the window's own page. */
	void checkLearner(File mtheory);

	/** Opens the original and the learned MTheory of a finished check. {@code name} says what was checked. */
	void showCheck(RunFolder folder, String name);

	/** Opens a learned MTheory in the MEBN editor. It is a new model there: saving it asks where, so that the run keeps what it learned. */
	void openLearned(File ubf, String name);

	/** Shows a folder in the computer's file manager. */
	void openFolder(File dir);

	/** Opens a page of the web site in the browser. */
	void browse(String url);
}
