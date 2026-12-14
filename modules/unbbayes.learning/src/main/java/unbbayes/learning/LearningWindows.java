package unbbayes.learning;

import java.awt.Frame;
import java.util.ResourceBundle;

import unbbayes.gui.UnBBayesFrame;

/**
 * What every window of Tools &gt; Learning (and TAN/BAN) shares (#492): its owner, its title and its texts.
 *
 * <p>The windows were owned by a {@code new Frame()} each, so they were neither centred on nor kept above the
 * UnBBayes window, and their texts were hard-coded in English (a few in Portuguese, in every language). They now
 * take the UnBBayes window as owner and read their texts from the module's bundles
 * ({@code unbbayes.learning.resources.Resources}, EN and PT).
 */
public final class LearningWindows {

	private LearningWindows() {
	}

	/**
	 * @return the UnBBayes main window, to own the Learning dialogs; null when there is none (a test, or the
	 *         API run without the GUI), which gives Swing's shared hidden owner, as a {@code new Frame()} did
	 */
	public static Frame owner() {
		return UnBBayesFrame.getIUnBBayes();
	}

	/** @return the title of the Learning dialogs, in the interface's language */
	public static String title() {
		return text("learningWindowTitle");
	}

	/**
	 * @param key a key of the Learning bundle
	 * @return its text in the interface's language
	 */
	public static String text(String key) {
		return bundle().getString(key);
	}

	/** The Learning bundle in the interface's language, as the rest of UnBBayes loads its bundles. */
	private static ResourceBundle bundle() {
		return unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.learning.resources.Resources.class.getName());
	}
}
