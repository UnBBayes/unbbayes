package unbbayes.learning.mebn.gui;

import org.json.JSONObject;

/** Follows a run (#3017). {@link PipelineRun#start} calls it on the Swing thread only. */
public interface ProgressListener {

	/**
	 * A step of the program started, went on or ended.
	 *
	 * @param name the step's name in events.md
	 * @param state {@link ProgressEvent#RUNNING}, {@link ProgressEvent#DONE} or {@link ProgressEvent#KEPT}
	 * @param seconds how long it took, or -1
	 * @param detail what the step says about itself, never null
	 */
	void step(String name, String state, double seconds, JSONObject detail);

	/** A line the program printed for people, for Details. */
	void line(String text);

	/** The run ended; nothing follows. */
	void finished(PipelineRun.Outcome outcome);
}
