package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.json.JSONObject;

/**
 * What the window knows about one run (#3017): where each {@link Step} is, and each step of the program with its time. It follows a
 * running program as a {@link ProgressListener} and is filled from the run folder when the user opens an earlier run. Swing thread only.
 */
public final class RunModel implements ProgressListener {

	/** One step of the program. */
	public static final class ProgramStep {
		private final StepState state;
		private final double seconds;
		private final JSONObject detail;

		ProgramStep(StepState state, double seconds, JSONObject detail) {
			this.state = state;
			this.seconds = seconds;
			this.detail = detail;
		}

		/** @return never {@link StepState#AVAILABLE}; a step the program didn't reach is {@link StepState#LOCKED} */
		public StepState getState() {
			return state;
		}

		/** @return how long it took, or -1 */
		public double getSeconds() {
			return seconds;
		}

		public JSONObject getDetail() {
			return detail;
		}
	}

	private static final ProgramStep NOT_RUN = new ProgramStep(StepState.LOCKED, -1, new JSONObject());

	private final LearningPath path;
	private final String source;
	private final Set<Step> finished = new HashSet<Step>();
	private final Map<String, ProgramStep> program = new LinkedHashMap<String, ProgramStep>();
	private final List<String> lines = new ArrayList<String>();
	private final List<Runnable> listeners = new ArrayList<Runnable>();
	/** The state of the run: AVAILABLE before it starts. */
	private StepState run = StepState.AVAILABLE;
	private String stoppedIn;
	private String reason;

	/**
	 * @param path the way to learn
	 * @param source the name of what is learned from, for the window's title
	 */
	public RunModel(LearningPath path, String source) {
		this.path = path;
		this.source = source;
	}

	public LearningPath getPath() {
		return path;
	}

	public String getSource() {
		return source;
	}

	/** @param listener called on the Swing thread after each change */
	public void addListener(Runnable listener) {
		listeners.add(listener);
	}

	/** The user finished a step that prepares the run or shows its result, and went on. */
	public void finish(Step step) {
		if (step != path.learnStep() && finished.add(step)) {
			changed();
		}
	}

	/** The program is about to start: everything a run before it left is gone. */
	public void starting() {
		int learn = path.steps().indexOf(path.learnStep());
		finished.clear();
		finished.addAll(path.steps().subList(0, learn));
		program.clear();
		lines.clear();
		run = StepState.RUNNING;
		stoppedIn = null;
		reason = null;
		changed();
	}

	/** @return where a step of the window is */
	public StepState stateOf(Step step) {
		List<Step> steps = path.steps();
		int at = steps.indexOf(step);
		int learn = steps.indexOf(path.learnStep());
		if (at < 0) {
			throw new IllegalArgumentException(step + " is not a step of " + path.getId());
		}
		if (at == learn && run != StepState.AVAILABLE) {
			return run;
		}
		if (at > learn) { // a result is there only after a run that finished
			return run != StepState.DONE ? StepState.LOCKED : finished.contains(step) ? StepState.DONE : StepState.AVAILABLE;
		}
		if (finished.contains(step)) {
			return StepState.DONE;
		}
		return finished.containsAll(steps.subList(0, at)) ? StepState.AVAILABLE : StepState.LOCKED;
	}

	/** @return the step an opened run starts on: the result, or the step that learns when there is none */
	public Step firstToShow() {
		return run == StepState.DONE ? path.resultStep() : run == StepState.AVAILABLE ? path.steps().get(0) : path.learnStep();
	}

	/** @return a step of the program, by its name in events.md */
	public ProgramStep programStep(String name) {
		ProgramStep step = program.get(name);
		return step == null ? NOT_RUN : step;
	}

	/** @return the step the program stopped in, or null */
	public String getStoppedIn() {
		return stoppedIn;
	}

	/** @return why the program failed: a reason of events.md, or null when it left none */
	public String getReason() {
		return reason;
	}

	/** @return what the program printed for people */
	public List<String> getLines() {
		return Collections.unmodifiableList(lines);
	}

	@Override
	public void step(String name, String state, double seconds, JSONObject detail) {
		boolean done = ProgressEvent.DONE.equals(state) || ProgressEvent.KEPT.equals(state);
		program.put(name, new ProgramStep(done ? StepState.DONE : StepState.RUNNING, seconds, detail));
		changed();
	}

	@Override
	public void line(String text) {
		lines.add(text);
		changed();
	}

	@Override
	public void finished(PipelineRun.Outcome outcome) {
		StepState state = outcome.getStatus() == PipelineRun.Status.DONE ? StepState.DONE
				: outcome.getStatus() == PipelineRun.Status.CANCELLED ? StepState.CANCELLED : StepState.FAILED;
		ended(state, outcome.getStoppedIn(), outcome.getReason());
	}

	/**
	 * Fills the model from the events a run left in its folder. How it ended is the last line's to say: a run that doesn't end with that was
	 * killed, so it failed. An end before other events is that of the run this one went on from (#3153).
	 */
	void replay(List<ProgressEvent> events) {
		starting();
		ProgressEvent last = events.isEmpty() || !events.get(events.size() - 1).isEnd() ? null : events.get(events.size() - 1);
		for (ProgressEvent e : events) {
			if (!e.isRun()) {
				step(e.getStep(), e.getState(), e.getSeconds(), e.getDetail());
			}
		}
		String state = last == null ? "" : last.getState();
		ended(ProgressEvent.DONE.equals(state) ? StepState.DONE : ProgressEvent.CANCELLED.equals(state) ? StepState.CANCELLED : StepState.FAILED,
				last == null ? null : last.getStep(), last == null ? null : last.getReason());
	}

	private void ended(StepState state, String step, String why) {
		run = state;
		reason = why;
		stoppedIn = state == StepState.DONE ? null : step;
		for (Map.Entry<String, ProgramStep> e : program.entrySet()) {
			if (e.getValue().state == StepState.RUNNING) { // no step still runs; the last one that did is where it stopped
				if (stoppedIn == null) {
					stoppedIn = state == StepState.DONE ? null : e.getKey();
				}
				e.setValue(new ProgramStep(state, e.getValue().seconds, e.getValue().detail));
			}
		}
		changed();
	}

	private void changed() {
		for (Runnable listener : new ArrayList<Runnable>(listeners)) {
			listener.run();
		}
	}
}
