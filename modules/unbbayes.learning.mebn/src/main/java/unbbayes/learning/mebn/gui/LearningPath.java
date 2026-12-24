package unbbayes.learning.mebn.gui;

import java.util.List;

/**
 * One of the window's two ways to learn (#3017): from the user's own data, or the check of the learner against an MTheory. They
 * differ in their steps and in the page a finished run opens on; the window and {@link RunModel} don't know which one they show.
 */
public interface LearningPath {

	/** @return the name the list of runs saves, {@code own} or {@code check}; also part of the resource keys */
	String getId();

	/** @return the steps, in order */
	List<Step> steps();

	/** @return the step that runs the program; the ones before it prepare the run, the ones after it show the result */
	Step learnStep();

	/** @return the step a finished run opens on */
	Step resultStep();

	/** @return the names of the program's own steps, in the order it runs them (python/mebn-learning/docs/events.md) */
	List<String> programSteps();
}
