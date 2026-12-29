package unbbayes.learning.mebn.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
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

	/** Reasons of the window's own, beside those of events.md. */
	static final String OTHER_VERSION = "other-version", CANNOT_START = "cannot-start", FILES_MISSING = "files-missing", TOO_OLD = "too-old", TOO_OLD_FOR_PRIOR = "too-old-prior";

	private static final ProgramStep NOT_RUN = new ProgramStep(StepState.LOCKED, -1, new JSONObject());

	private final LearningPath path;
	private final String source;
	private final Set<Step> finished = new HashSet<Step>();
	private final Map<Step, String> said = new HashMap<Step, String>();
	private final Map<String, ProgramStep> program = new LinkedHashMap<String, ProgramStep>();
	private final List<String> lines = new ArrayList<String>();
	private final List<Runnable> listeners = new ArrayList<Runnable>();
	/** The state of the run: AVAILABLE before it starts. */
	private StepState run = StepState.AVAILABLE;
	private String stoppedIn;
	private String reason;
	/** What was there before the program was started again: a refusal changes nothing, and a step that is kept took that time. */
	private Map<String, ProgramStep> before = new LinkedHashMap<String, ProgramStep>();
	private String stoppedBefore;
	/** The program looks at what it can keep, and hasn't begun to work: until then, what was finished is still shown as finished. */
	private boolean lookingBack;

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

	/** What the user did in a step that prepares the run no longer holds, so what comes after it is closed again. */
	void reopen(Step step) {
		if (run == StepState.AVAILABLE && finished.contains(step)) {
			finished.removeAll(path.steps().subList(path.steps().indexOf(step), path.steps().size()));
			changed();
		}
	}

	/** @param line what the list of steps says under a step's name, or null for the usual words */
	void say(Step step, String line) {
		said.put(step, line);
	}

	/** @return what a page has to say about its step, or null */
	String saidOf(Step step) {
		return said.get(step);
	}

	/** The program is about to start: everything a run before it left is gone. */
	public void starting() {
		int learn = path.steps().indexOf(path.learnStep());
		finished.clear();
		finished.addAll(path.steps().subList(0, learn));
		lines.clear();
		lookBack();
		changed();
	}

	/** A new start, or the next one in the same folder: what is there now is what the program may keep. */
	private void lookBack() {
		before = new LinkedHashMap<String, ProgramStep>(program);
		stoppedBefore = stoppedIn;
		lookingBack = !before.isEmpty();
		program.clear();
		run = StepState.RUNNING;
		stoppedIn = null;
		reason = null;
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
		ProgramStep step = program.get(name), earlier = before.get(name);
		if (lookingBack && earlier != null && (step == null || step.state != StepState.DONE)) {
			return earlier.state == StepState.DONE ? earlier : new ProgramStep(run, -1, new JSONObject());
		}
		return step == null ? NOT_RUN : step;
	}

	/** @return where one of the four steps the user sees is; {@link StepState#LOCKED} when the program didn't reach it */
	StepState stateOf(LearningPath.Phase phase) {
		List<LearningPath.Phase> phases = path.phases();
		int at = phases.indexOf(phase), last = -1;
		for (int i = 0; i < phases.size(); i++) {
			for (String s : phases.get(i).getProgramSteps()) {
				if (programStep(s) != NOT_RUN || s.equals(stoppedIn)) {
					last = i;
				}
			}
		}
		if (run == StepState.DONE || at < last) {
			return StepState.DONE;
		}
		if (at > last) { // the first one begins with the program itself
			return at == 0 && run != StepState.AVAILABLE ? run : StepState.LOCKED;
		}
		if (stoppedIn != null && phase.getProgramSteps().contains(stoppedIn)) {
			return run;
		}
		List<String> steps = phase.getProgramSteps();
		return programStep(steps.get(steps.size() - 1)).state == StepState.DONE ? StepState.DONE : run;
	}

	/** @return how long the program's steps in it took together, or -1 when none says */
	double secondsOf(LearningPath.Phase phase) {
		double sum = -1;
		for (String s : phase.getProgramSteps()) {
			double seconds = programStep(s).seconds;
			if (seconds >= 0) {
				sum = Math.max(sum, 0) + seconds;
			}
		}
		return sum;
	}

	/** @return the first of the four steps that isn't done, where the program goes on, or null */
	LearningPath.Phase goesOnWith() {
		for (LearningPath.Phase phase : path.phases()) {
			if (stateOf(phase) != StepState.DONE) {
				return phase;
			}
		}
		return null;
	}

	/** @return how the run is: AVAILABLE before it starts */
	StepState getRun() {
		return run;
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
		double took = ProgressEvent.KEPT.equals(state) && seconds < 0 && before.containsKey(name) ? before.get(name).seconds : seconds;
		lookingBack &= done || name.equals(path.programSteps().get(0));
		program.put(name, new ProgramStep(done ? StepState.DONE : StepState.RUNNING, took, detail));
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
		if (outcome.getError() != null) {
			lines.add(outcome.getError());
		}
		String why = outcome.getReason();
		ended(state, outcome.getStoppedIn(), why != null ? why : outcome.getStatus() == PipelineRun.Status.START_FAILED ? CANNOT_START
				: outcome.getStatus() == PipelineRun.Status.MISSING ? FILES_MISSING : null);
	}

	/** The program wasn't started. */
	void refused(String why) {
		ended(StepState.FAILED, null, why);
	}

	/** The user stopped the program, and it hasn't ended yet. */
	void stopping() {
		changed();
	}

	/**
	 * Fills the model from the events a run left in its folder. The file has every start of a run that went on (#3153), so it goes through them as
	 * the window does when it follows them. A start that doesn't end with an end was killed, so it failed.
	 */
	void replay(List<ProgressEvent> events) {
		starting();
		for (int i = 0; i < events.size(); i++) {
			ProgressEvent e = events.get(i), next = i + 1 < events.size() ? events.get(i + 1) : null;
			if (isContinued(next) && isFirstStepRunning(e)) { // the program opens the file after its first step has begun, so these two are the wrong way round
				events = new ArrayList<ProgressEvent>(events);
				Collections.swap(events, i, i + 1);
				e = next;
			}
			if (isContinued(e)) {
				if (run == StepState.RUNNING) {
					ended(StepState.FAILED, null, null);
				}
				lookBack();
			} else if (e.isEnd()) {
				ended(ProgressEvent.DONE.equals(e.getState()) ? StepState.DONE : ProgressEvent.CANCELLED.equals(e.getState()) ? StepState.CANCELLED : StepState.FAILED,
						e.getStep(), e.getReason());
			} else if (!e.isRun()) {
				step(e.getStep(), e.getState(), e.getSeconds(), e.getDetail());
			}
		}
		if (events.isEmpty() || !events.get(events.size() - 1).isEnd()) {
			ended(StepState.FAILED, null, null);
		}
	}

	private static boolean isContinued(ProgressEvent e) {
		return e != null && e.isRun() && ProgressEvent.CONTINUED.equals(e.getState());
	}

	private boolean isFirstStepRunning(ProgressEvent e) {
		return !e.isRun() && path.programSteps().get(0).equals(e.getStep()) && !ProgressEvent.DONE.equals(e.getState()) && !ProgressEvent.KEPT.equals(e.getState());
	}

	private void ended(StepState state, String step, String why) {
		run = state;
		lookingBack = false;
		reason = why;
		stoppedIn = state == StepState.DONE ? null : step;
		if (state != StepState.DONE && !before.isEmpty() && Collections.singleton(path.programSteps().get(0)).containsAll(program.keySet())) {
			// a run that goes on looks at its files first; when it ends there, the folder is as it was
			program.clear();
			for (Map.Entry<String, ProgramStep> e : before.entrySet()) {
				ProgramStep s = e.getValue();
				program.put(e.getKey(), s.state == StepState.DONE ? s : new ProgramStep(state, s.seconds, s.detail));
			}
			stoppedIn = stoppedBefore;
			for (Map.Entry<String, ProgramStep> e : program.entrySet()) {
				if (stoppedIn == null && e.getValue().state != StepState.DONE) {
					stoppedIn = e.getKey();
				}
			}
		}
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
