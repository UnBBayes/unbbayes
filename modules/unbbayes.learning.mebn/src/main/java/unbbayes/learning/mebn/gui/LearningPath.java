package unbbayes.learning.mebn.gui;

import java.io.File;
import java.util.Collections;
import java.util.List;

import org.json.JSONObject;

/**
 * One of the window's two ways to learn (#3017): from the user's own data, or the check of the learner against an MTheory. They
 * differ in their steps and in the page a finished run opens on; the window and {@link RunModel} don't know which one they show.
 */
public interface LearningPath {

	/** One of the four steps the page that learns shows (#3020): a few of the program's own, under the resource key {@code phase.<id>}. */
	final class Phase {
		private final String id;
		private final List<String> programSteps;

		Phase(String id, List<String> programSteps) {
			this.id = id;
			this.programSteps = Collections.unmodifiableList(programSteps);
		}

		public String getId() {
			return id;
		}

		public List<String> getProgramSteps() {
			return programSteps;
		}

		/** @return the resource key of its name */
		String titleKey() {
			return "phase." + id;
		}

		/** @return the resource key of what the status line says while it runs */
		String doingKey() {
			return "doing." + id;
		}
	}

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

	/** @return the program's steps in the groups the user sees */
	List<Phase> phases();

	/** @return the request the list of runs kept, or null when this way can't read it */
	RunRequest request(JSONObject inputs, File dir);
}
