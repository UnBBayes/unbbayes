package unbbayes.controller;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The observations of one compiled network and the beliefs that follow from them, for <i>Beliefs</i> of Core 5.0 (#2988;
 * decisions D8 and D11 of {@code docs/design/core-5.md}).
 * <ul>
 * <li>An update runs on a thread of its own. The interface thread waits for it for 0.2 seconds, so most updates are over
 * before the user could do anything else. After that the {@link Window} is closed to input until the update ends.</li>
 * <li>An observation changes the beliefs at once if compiling took at most 2 seconds and the algorithm is Core's junction
 * tree. Otherwise, or if the user wants it so, it waits for {@link #update()}.</li>
 * <li>An observation for which there is no answer together with the others isn't added, and the beliefs stay. Only
 * {@link JunctionTreeAlgorithm#checkEvidence(IInferenceAlgorithm)} decides that (#2923), never a comparison with 0.</li>
 * <li>{@link #getBeliefs(TreeVariable)} is a copy from the end of the last update. The nodes themselves can hold unfinished
 * numbers while one runs.</li>
 * </ul>
 * Findings must come only through this class while it is used. Call it on the interface thread. Not yet public API: it can
 * still change until Core 5.0.
 */
public class BeliefUpdates {

	/** What the user sees while an update takes long. */
	public enum Wait {
		/** Nothing: no update runs, or not for long. */
		NONE,
		/** After 0.2 seconds: the status line says it. */
		STATUS_LINE,
		/** After 1 second: also in the middle of the canvas. */
		CANVAS
	}

	/** The window that shows the beliefs. It is called on the interface thread. */
	public interface Window {
		/** @param closed whether the window takes no input, because an update runs */
		void setClosedToInput(boolean closed);

		/** @param wait what to show about an update that runs */
		void showWait(Wait wait);

		/** The beliefs, the observations or {@link BeliefUpdates#isOutOfDate()} may have changed. */
		void beliefsChanged();

		/**
		 * There is no answer for an observation together with the others, so it wasn't added.
		 * @param why {@link ImpossibleEvidenceException#isTooImprobable()} tells <i>can't be true</i> from <i>too unlikely
		 *            to calculate</i>
		 */
		void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why);

		/** The update failed. The beliefs stay as they were, and out of date. */
		void failed(Throwable why);
	}

	/** The longest time of compiling, in milliseconds, after which beliefs update at once. */
	static final long AT_ONCE_UP_TO = 2000;
	/** When the wait state shows in the status line, and when also on the canvas, in milliseconds. */
	static final int STATUS_LINE_AFTER = 200, CANVAS_AFTER = 1000;

	private final SingleEntityNetwork network;
	private final Supplier<? extends IInferenceAlgorithm> algorithm;
	private final Window window;

	/** What the user observed, in that order; and what of it the beliefs count. */
	private Map<TreeVariable, Observation> wanted = new LinkedHashMap<TreeVariable, Observation>();
	private Map<TreeVariable, Observation> counted = new LinkedHashMap<TreeVariable, Observation>();
	private Map<TreeVariable, float[]> beliefs = new HashMap<TreeVariable, float[]>();
	private boolean slow = true;
	private Boolean chosen;
	private FutureTask<Result> running;
	/** Whether the window is closed to input, so that it is opened again. */
	private boolean closed;
	private final Timer canvasWait;

	/**
	 * @param network   the network; call {@link #compiled(long)} each time it was compiled
	 * @param algorithm the algorithm that compiled it
	 * @param window    shows the beliefs
	 */
	public BeliefUpdates(SingleEntityNetwork network, Supplier<? extends IInferenceAlgorithm> algorithm, Window window) {
		this.network = network;
		this.algorithm = algorithm;
		this.window = window;
		canvasWait = new Timer(CANVAS_AFTER - STATUS_LINE_AFTER, e -> window.showWait(Wait.CANVAS));
		canvasWait.setRepeats(false);
	}

	/**
	 * Starts again without observations, because compiling clears them.
	 * @param milliseconds how long compiling took
	 */
	public void compiled(long milliseconds) {
		if (isRunning()) {
			throw new IllegalStateException("An update still runs");
		}
		wanted = new LinkedHashMap<TreeVariable, Observation>();
		counted = new LinkedHashMap<TreeVariable, Observation>();
		beliefs = readBeliefs();
		slow = milliseconds > AT_ONCE_UP_TO;
		window.beliefsChanged();
	}

	/** @return whether an observation changes the beliefs at once: as the user chose, else as fits the network */
	public boolean isAtOnce() {
		if (chosen != null) {
			return chosen;
		}
		IInferenceAlgorithm now = algorithm.get();
		return !slow && now != null && now.getClass() == JunctionTreeAlgorithm.class; // a subclass is a plug-in's
	}

	/** The user's choice, which stays when the network is compiled again. Beliefs that are out of date are updated. */
	public void setAtOnce(boolean atOnce) {
		chosen = atOnce;
		if (atOnce) {
			update();
		}
	}

	/** @return whether an update runs. It can't be stopped, and until it ends no observation is taken */
	public boolean isRunning() {
		return running != null;
	}

	/** @return whether an observation isn't counted yet */
	public boolean isOutOfDate() {
		return !wanted.equals(counted);
	}

	/** @return what the user observed, in that order, also what isn't counted yet */
	public Map<TreeVariable, Observation> getObservations() {
		return Collections.unmodifiableMap(new LinkedHashMap<TreeVariable, Observation>(wanted));
	}

	/** @return whether the beliefs count what the user observed about this node, or that nothing is observed any more */
	public boolean isCounted(TreeVariable node) {
		Observation observation = wanted.get(node);
		return observation == null ? !counted.containsKey(node) : observation.equals(counted.get(node));
	}

	/** @return the belief in each state, as of the last update; null for a node that has none */
	public float[] getBeliefs(TreeVariable node) {
		float[] all = beliefs.get(node);
		return all == null ? null : all.clone();
	}

	/**
	 * Adds an observation, or replaces the one of this node.
	 * @param observation null takes the node's observation back
	 * @return false if nothing happened, because an update runs or this is already observed
	 */
	public boolean observe(TreeVariable node, Observation observation) {
		if (isRunning() || (observation == null ? !wanted.containsKey(node) : observation.equals(wanted.get(node)))) {
			return false;
		}
		wanted.remove(node); // a new one comes last
		if (observation != null) {
			wanted.put(node, observation);
		}
		changed();
		return true;
	}

	/**
	 * Takes all observations back.
	 * @return false if nothing happened, because an update runs or nothing is observed
	 */
	public boolean clear() {
		if (isRunning() || wanted.isEmpty()) {
			return false;
		}
		wanted.clear();
		changed();
		return true;
	}

	private void changed() {
		if (isAtOnce() && isOutOfDate()) {
			update();
		} else {
			window.beliefsChanged();
		}
	}

	/** Brings the beliefs up to date with the observations. Does nothing if they are, or while an update runs. */
	public void update() {
		if (isRunning() || !isOutOfDate()) {
			return;
		}
		final IInferenceAlgorithm now = algorithm.get();
		final Map<TreeVariable, Observation> before = counted, after = new LinkedHashMap<TreeVariable, Observation>(wanted);
		final FutureTask<Result> task = new FutureTask<Result>(() -> calculate(now, before, after));
		running = task;
		Thread thread = new UpdateThread(() -> {
			task.run();
			SwingUtilities.invokeLater(() -> finish(task));
		});
		thread.start();
		try {
			task.get(STATUS_LINE_AFTER, TimeUnit.MILLISECONDS);
			finish(task);
			return;
		} catch (TimeoutException e) {
			// it takes longer; the thread calls finish
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
		} catch (ExecutionException e) {
			finish(task);
			return;
		}
		closed = true;
		window.setClosedToInput(true);
		window.showWait(Wait.STATUS_LINE);
		canvasWait.restart();
	}

	private void finish(FutureTask<Result> task) {
		if (running != task) {
			return; // it was over within the 0.2 seconds
		}
		Result result;
		try {
			result = task.get();
		} catch (InterruptedException | ExecutionException e) {
			result = new Result();
			result.failure = e.getCause() == null ? e : e.getCause();
		}
		running = null;
		if (result.failure == null) {
			counted = result.counted;
			wanted = new LinkedHashMap<TreeVariable, Observation>(counted);
			beliefs = result.beliefs;
		}
		if (closed) {
			closed = false;
			canvasWait.stop();
			window.showWait(Wait.NONE);
			window.setClosedToInput(false);
		}
		window.beliefsChanged();
		if (result.failure != null) {
			Debug.println(getClass(), "The beliefs could not be updated", result.failure);
			window.failed(result.failure);
		}
		for (Refusal refusal : result.refusals) {
			window.refused(refusal.node, refusal.observation, refusal.why);
		}
	}

	// ---- the calculation, on its own thread

	private static final class UpdateThread extends Thread {
		private UpdateThread(Runnable update) {
			super(update, "beliefs");
			setDaemon(true);
		}
	}

	/**
	 * For listeners of the algorithm.
	 * @return whether this is the thread of an update. It must not wait for the interface thread, which may wait for it
	 */
	public static boolean isUpdateThread() {
		return Thread.currentThread() instanceof UpdateThread;
	}

	/** What an update brought. */
	private static final class Result {
		private Map<TreeVariable, Observation> counted;
		private Map<TreeVariable, float[]> beliefs;
		private final List<Refusal> refusals = new ArrayList<Refusal>();
		private Throwable failure;
	}

	private static final class Refusal {
		private final TreeVariable node;
		private final Observation observation;
		private final ImpossibleEvidenceException why;

		private Refusal(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
			this.node = node;
			this.observation = observation;
			this.why = why;
		}
	}

	/**
	 * Goes from one set of observations to another. If there is no answer for all of them, it adds the new ones one by one
	 * and leaves out each that has none together with those before it.
	 */
	private Result calculate(IInferenceAlgorithm algorithm, Map<TreeVariable, Observation> before,
			Map<TreeVariable, Observation> after) {
		Result result = new Result();
		List<TreeVariable> changes = new ArrayList<TreeVariable>();
		for (TreeVariable node : before.keySet()) {
			if (!after.containsKey(node)) {
				changes.add(node); // first what is taken back: then there is more room for the others
			}
		}
		for (Map.Entry<TreeVariable, Observation> each : after.entrySet()) {
			if (!each.getValue().equals(before.get(each.getKey()))) {
				changes.add(each.getKey());
			}
		}
		try {
			enter(algorithm, changes, after);
			ImpossibleEvidenceException why = propagate(algorithm);
			if (why == null) {
				result.counted = after;
			} else {
				enter(algorithm, changes, before);
				result.counted = new LinkedHashMap<TreeVariable, Observation>(before);
				if (changes.size() == 1) {
					result.refusals.add(new Refusal(changes.get(0), after.get(changes.get(0)), why));
				} else {
					addOneByOne(algorithm, changes, after, result);
				}
				propagate(algorithm); // the engine still has the numbers of an observation that was left out
			}
			result.beliefs = readBeliefs();
		} catch (Exception | StackOverflowError | OutOfMemoryError e) {
			result.failure = e;
			result.refusals.clear();
			try {
				enter(algorithm, changes, before);
				propagate(algorithm);
			} catch (Exception | StackOverflowError | OutOfMemoryError again) {
				Debug.println(getClass(), "Could not go back to the observations of before", again);
			}
		}
		return result;
	}

	private static void addOneByOne(IInferenceAlgorithm algorithm, List<TreeVariable> changes,
			Map<TreeVariable, Observation> after, Result result) {
		for (TreeVariable node : changes) {
			Observation old = result.counted.get(node), observation = after.get(node);
			enter(algorithm, node, observation);
			if (observation != null) {
				ImpossibleEvidenceException why = propagate(algorithm);
				if (why != null) {
					enter(algorithm, node, old);
					result.refusals.add(new Refusal(node, observation, why));
					continue;
				}
			}
			result.counted.remove(node);
			if (observation != null) {
				result.counted.put(node, observation);
			}
		}
	}

	private static void enter(IInferenceAlgorithm algorithm, List<TreeVariable> nodes,
			Map<TreeVariable, Observation> observations) {
		for (TreeVariable node : nodes) {
			enter(algorithm, node, observations.get(node));
		}
	}

	private static void enter(IInferenceAlgorithm algorithm, TreeVariable node, Observation observation) {
		node.resetEvidence();
		if (algorithm instanceof JunctionTreeAlgorithm) {
			((JunctionTreeAlgorithm) algorithm).removeVirtualNodes(node); // uncertain evidence lives there (#142)
		}
		if (observation != null) {
			observation.enterInto(node);
		}
	}

	/** @return why there is no answer for the findings, or null if there is one */
	private static ImpossibleEvidenceException propagate(IInferenceAlgorithm algorithm) {
		algorithm.propagate();
		try {
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			return null;
		} catch (ImpossibleEvidenceException e) {
			return e;
		}
	}

	private Map<TreeVariable, float[]> readBeliefs() {
		Map<TreeVariable, float[]> all = new HashMap<TreeVariable, float[]>();
		for (Node node : network.getNodesCopy()) {
			if (node instanceof TreeVariable) {
				float[] each = new float[node.getStatesSize()];
				for (int i = 0; i < each.length; i++) {
					each[i] = ((TreeVariable) node).getMarginalAt(i);
				}
				all.put((TreeVariable) node, each);
			}
		}
		return all;
	}
}
