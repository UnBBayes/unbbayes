package unbbayes.controller;

import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import javax.swing.SwingUtilities;
import javax.swing.Timer;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TableTooLargeException;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.numeric.DistributionRefusedException;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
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
 * <li>What is observed of a number is an observation like any other. No node can hold it: after the others are propagated, the beliefs come
 * from a copy of the network ({@link ObservedNumbers}). The {@link WindowAnswer} then has the averages and curves for the same evidence.</li>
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
		 * There is no answer for an observation together with the others, so it wasn't added. The one it should replace stays.
		 * If that one doesn't fit any more either, because of others that were new, it is refused with a call of its own.
		 * @param why its {@link ImpossibleEvidenceException#isTooImprobable()} tells <i>can't be true</i> from <i>too unlikely to calculate</i>
		 */
		void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why);

		/**
		 * Several new observations, the ones that waited for <i>Update</i> or those of a file, can't all be true together, so none
		 * of them was added. Those they should replace stay.
		 * @param refused what was to be added, by node
		 */
		default void refusedTogether(Map<TreeVariable, Observation> refused, ImpossibleEvidenceException why) {
			refused.forEach((node, observation) -> refused(node, observation, why));
		}

		/**
		 * What was observed of a number can't be used, so it wasn't added. As in {@link #refused}, the one it should replace stays.
		 * Only a window that gave its {@link WindowAnswer} can observe numbers, so others need not have this method.
		 * @param why a {@link NumericModelException}, or a {@link TableTooLargeException} if its ends would make a table too large;
		 *            {@link BeliefUpdates#getReason} has the words
		 */
		default void unusable(TreeVariable node, Observation observation, RuntimeException why) {
		}

		/**
		 * @return whether the window has something of its own to work out from the beliefs as they count now, such as the best plan.
		 *         An update then runs for it too, also when the beliefs are up to date
		 */
		default boolean isCalculationDue() {
			return false;
		}

		/**
		 * Works that out, so that it doesn't keep the interface thread. Unlike the other methods, it is called on the thread of an
		 * update, after the beliefs are propagated, while the network holds what counts. The window is closed to input if it takes long.
		 * @param counted what the beliefs count after this update
		 * @return what takes over the result, run on the interface thread before {@link #beliefsChanged()}; or null
		 */
		default Runnable calculate(Map<TreeVariable, Observation> counted) {
			return null;
		}

		/** The update failed. The beliefs stay as they were, and out of date. */
		void failed(Throwable why);
	}

	/** The longest time of compiling, in milliseconds, after which beliefs update at once. */
	static final long AT_ONCE_UP_TO = 2000;
	/** When the wait state shows in the status line, and when also on the canvas, in milliseconds. */
	public static final int STATUS_LINE_AFTER = 200, CANVAS_AFTER = 1000;

	private final SingleEntityNetwork network;
	private final Supplier<? extends IInferenceAlgorithm> algorithm;
	private final Window window;
	/** What the window shows of numbers; null if it shows none. */
	private final WindowAnswer answer;

	/** What the user observed, in that order; and what of it the beliefs count. */
	private Map<TreeVariable, Observation> wanted = new LinkedHashMap<TreeVariable, Observation>();
	private Map<TreeVariable, Observation> counted = new LinkedHashMap<TreeVariable, Observation>();
	/** What of {@link #counted} is still in the network. */
	private Map<TreeVariable, Observation> held = new LinkedHashMap<TreeVariable, Observation>();
	/** The nodes that the algorithm had added for uncertain evidence when {@link #held} was written. */
	private Collection<INode> addedThen = Collections.<INode>emptySet();
	private Map<TreeVariable, float[]> beliefs = new LinkedHashMap<TreeVariable, float[]>();
	/** The beliefs right after compiling. */
	private Map<TreeVariable, float[]> beforeEvidence = new LinkedHashMap<TreeVariable, float[]>();
	/** Whether the network was compiled with evidence, so that the beliefs without it are still to be calculated. */
	private boolean beforeMissing;
	/** Whether the first update after that hasn't been asked for: what is observed until then waits for it. */
	private boolean opening;
	/** How long the last update took, or -1 if what is observed now didn't need one. */
	private long updateNanos = -1;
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
		this(network, algorithm, window, null);
	}

	/** @param answer is kept up to date with each update, so that numbers can be observed: that of the window's {@link SENController} */
	public BeliefUpdates(SingleEntityNetwork network, Supplier<? extends IInferenceAlgorithm> algorithm, Window window, WindowAnswer answer) {
		this.answer = answer;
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
		compiled(milliseconds, Collections.<TreeVariable, Observation>emptyMap());
	}

	/**
	 * Starts again with observations that the user made before. They count like new ones: at once, or with
	 * {@link #update()}. One that has no answer any more is refused.
	 * @param milliseconds how long compiling took
	 * @param observations what is still observed, in that order
	 */
	public void compiled(long milliseconds, Map<TreeVariable, Observation> observations) {
		compiled(milliseconds, observations, false);
	}

	/**
	 * Like {@link #compiled(long, Map)}, also for a network that holds evidence already. The next {@link #update()} then calculates
	 * the beliefs without any evidence first, on its own thread: a sampler draws all its samples again for them (#2989).
	 * Nothing starts before that call, and what is observed until then counts in it.
	 * @param withEvidence whether the network holds evidence
	 */
	public void compiled(long milliseconds, Map<TreeVariable, Observation> observations, boolean withEvidence) {
		if (isRunning()) {
			throw new IllegalStateException("An update still runs");
		}
		wanted = new LinkedHashMap<TreeVariable, Observation>(observations);
		counted = new LinkedHashMap<TreeVariable, Observation>();
		held = new LinkedHashMap<TreeVariable, Observation>();
		addedThen = Collections.<INode>emptySet();
		beliefs = readBeliefs();
		beforeEvidence = beliefs; // an update makes new arrays, so nobody writes to these
		beforeMissing = withEvidence;
		opening = withEvidence;
		slow = milliseconds > AT_ONCE_UP_TO;
		updateNanos = -1;
		keepAnswer();
		changed();
	}

	private void keepAnswer() {
		if (answer != null) {
			answer.keep();
		}
	}

	/** @return the observations of numbers, in their order */
	private static Map<ProbabilisticNode, NumericFinding> numbersOf(Map<TreeVariable, Observation> observations) {
		Map<ProbabilisticNode, NumericFinding> numbers = new LinkedHashMap<ProbabilisticNode, NumericFinding>();
		observations.forEach((node, observation) -> {
			if (observation.getNumber() != null) {
				numbers.put((ProbabilisticNode) node, observation.getNumber());
			}
		});
		return numbers;
	}

	/**
	 * @return whether an update changes the user's network for good (#2989). Then nothing here updates: an update here propagates more than
	 *         once, and each time would change the network. What is observed waits for {@link SENController#updateNetwork}
	 */
	public boolean isNetworkChanging() {
		IInferenceAlgorithm now = algorithm.get();
		return now != null && now.propagationChangesNetwork();
	}

	/**
	 * Asks the algorithm, with everything that is observed in the nodes for that moment. Only if {@link #isNetworkChanging()}.
	 * @return the nodes that the next update removes; empty if none goes; null if the algorithm can't say
	 */
	public List<INode> getNodesToBeRemoved() {
		if (isRunning()) {
			return null;
		}
		try {
			wanted.forEach((node, observation) -> observation.enterInto(node));
			return algorithm.get().getNodesToBeRemoved();
		} catch (RuntimeException e) {
			Debug.println(getClass(), "The algorithm can't say which nodes go", e);
			return null;
		} finally {
			enterCountedAgain();
		}
	}

	/** @return whether an observation changes the beliefs at once: as the user chose, else as fits the network */
	public boolean isAtOnce() {
		if (isNetworkChanging()) {
			return false;
		}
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

	/** @return how long the last update took, in nanoseconds; -1 if there was none since the observations changed last */
	public long getUpdateNanos() {
		return updateNanos;
	}

	/** @return whether an observation isn't counted yet */
	public boolean isOutOfDate() {
		return !wanted.equals(counted);
	}

	/** @return what the user observed, in that order, also what isn't counted yet */
	public Map<TreeVariable, Observation> getObservations() {
		return Collections.unmodifiableMap(new LinkedHashMap<TreeVariable, Observation>(wanted));
	}

	/** @return the observations that the beliefs count, as of the last update */
	public Map<TreeVariable, Observation> getCounted() {
		return Collections.unmodifiableMap(new LinkedHashMap<TreeVariable, Observation>(counted));
	}

	/**
	 * @return what the network holds, if nobody else entered anything: the observations that the beliefs count, without a state that the user has
	 *         taken back or replaced since the last update. So when somebody enters that state again, it can be told from the old one.
	 *         Uncertain evidence is here only while the network has its added node
	 */
	public Map<TreeVariable, Observation> getHeld() {
		return Collections.unmodifiableMap(new LinkedHashMap<TreeVariable, Observation>(held));
	}

	/**
	 * @return whether somebody else propagated uncertain evidence about this node since. It may have the same numbers as the one that is still
	 *         counted and that the user has taken back, but the algorithm has added another node for it. The same for a number that somebody
	 *         else observed
	 */
	public boolean isPropagatedAgain(TreeVariable node) {
		if (answer != null && answer.getObserved((Node) node) != null) {
			Observation ours = held.get(node);
			return ours == null || ours.getNumber() != answer.getObserved((Node) node); // the same object, not only the same value
		}
		for (INode each : EnteredEvidence.addedNodes(network)) {
			if (each.getParentNodes().get(0) == node && addedThen.stream().noneMatch(then -> then == each)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Puts into the nodes again what {@link #getHeld()} says. Somebody else, such as the evidence tree, enters a finding right into its node.
	 * Once that is an observation here, which may wait for the next update, the node must not hold it too: it would come back after the
	 * user takes it back, and a saved network would have it. The same goes for uncertain evidence that somebody else propagated, for
	 * which the algorithm has added a node. Does nothing while an update runs.
	 * @return whether the network held something else
	 */
	public boolean enterCountedAgain() {
		if (isRunning()) {
			return false;
		}
		boolean found = false;
		Set<TreeVariable> uncertain = new LinkedHashSet<TreeVariable>();
		held.forEach((node, observation) -> {
			if (!observation.isFinding() && observation.getNumber() == null) {
				uncertain.add(node);
			}
		});
		IInferenceAlgorithm now = algorithm.get();
		for (INode each : new ArrayList<INode>(EnteredEvidence.addedNodes(network))) {
			INode about = each.getParentNodes().get(0);
			Observation observation = counted.get(about);
			if (observation == null || !observation.hasProportionsOf(EnteredEvidence.numbersOf(each, now))) {
				now.evidenceRemoved(about); // the next update enters everything again
				found = true;
			}
		}
		// the uncertain evidence that is counted. These very nodes: an added node of an earlier update can have the same name
		Set<INode> added = Collections.newSetFromMap(new IdentityHashMap<INode, Boolean>());
		added.addAll(EnteredEvidence.addedNodes(network));
		Set<INode> still = new LinkedHashSet<INode>();
		added.forEach(each -> still.add(each.getParentNodes().get(0)));
		addedThen = new ArrayList<INode>(added);
		found |= !still.containsAll(uncertain); // somebody took it out
		held = new LinkedHashMap<TreeVariable, Observation>(counted);
		held.entrySet().removeIf(each -> each.getValue().getNumber() != null ? false : each.getValue().isFinding() ? !each.getValue().equals(wanted.get(each.getKey()))
				: !still.contains(each.getKey()));
		for (Node each : network.getNodesCopy()) {
			if (!(each instanceof TreeVariable) || added.contains(each)) {
				continue;
			}
			TreeVariable node = (TreeVariable) each;
			Observation observation = held.get(node);
			boolean isState = observation != null && observation.isFinding();
			boolean same = !node.hasLikelihood() && (isState ? node.hasEvidence() && node.getEvidence() == observation.getState()
					&& node.isNegativeFinding() == observation.isNot() : !node.hasEvidence());
			if (!same) {
				node.resetEvidence();
				if (isState) {
					observation.enterInto(node);
				}
				found = true;
			}
		}
		found |= answer != null && answer.showKept();
		if (found) { // of all nodes, because somebody else may have propagated too
			beliefs.forEach((node, belief) -> {
				if (!added.contains(node)) {
					node.setMarginalProbabilities(belief);
				}
			});
		}
		return found;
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

	/** @return whether {@link #getBeliefsBeforeEvidence} has its numbers; not yet after compiling with evidence, until an update ended */
	public boolean isBeforeEvidenceKnown() {
		return !beforeMissing;
	}

	/** @return the belief in each state without any observation, a copy from when the network was compiled; null for a node that has none */
	public float[] getBeliefsBeforeEvidence(TreeVariable node) {
		float[] all = beforeEvidence.get(node);
		return all == null ? null : all.clone();
	}

	/**
	 * Puts these observations in the place of all others, for undo and redo.
	 * @return false if nothing happened, because an update runs or exactly these are observed
	 */
	public boolean observeOnly(Map<TreeVariable, Observation> observations) {
		if (isRunning() || observations.equals(wanted)) {
			return false;
		}
		wanted = new LinkedHashMap<TreeVariable, Observation>(observations);
		letGo();
		changed();
		return true;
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
		letGo();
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
		letGo();
		changed();
		return true;
	}

	/** Takes a state that was taken back out of its node, if no update does it now. */
	private void letGo() {
		if (!isAtOnce()) {
			enterCountedAgain();
		}
	}

	private void changed() {
		if (!opening && (isAtOnce() && isOutOfDate() || isMissing())) {
			update();
		} else {
			updateNanos = -1;
			window.beliefsChanged();
		}
	}

	/**
	 * @return whether the beliefs count exactly what is observed, but the network has lost some of it: the user went back to uncertain
	 *         evidence that somebody else had replaced. Only an update puts it in again, and a copy of the network would be without it
	 */
	private boolean isMissing() {
		return !isOutOfDate() && !held.equals(counted);
	}

	/**
	 * Brings the beliefs up to date with the observations. Does nothing if they are, or while an update runs, or if it would change the
	 * network ({@link #isNetworkChanging()}).
	 */
	public void update() {
		if (isRunning() || isNetworkChanging()
				|| !isOutOfDate() && !isMissing() && !beforeMissing && !window.isCalculationDue()) {
			return;
		}
		final boolean first = beforeMissing;
		opening = false;
		final IInferenceAlgorithm now = algorithm.get();
		final Map<TreeVariable, Observation> before = counted, after = new LinkedHashMap<TreeVariable, Observation>(wanted);
		final FutureTask<Result> task = new FutureTask<Result>(() -> calculate(now, before, after, first));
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
			held = new LinkedHashMap<TreeVariable, Observation>(counted);
			wanted = new LinkedHashMap<TreeVariable, Observation>(counted);
			beliefs = result.beliefs;
			if (result.beforeEvidence != null) {
				beforeEvidence = result.beforeEvidence;
				beforeMissing = false;
			}
			showAnswer(result.numbers);
			updateNanos = result.nanos;
			if (result.also != null) {
				result.also.run();
			}
			addedThen = new ArrayList<INode>(EnteredEvidence.addedNodes(network));
		} else {
			enterCountedAgain(); // the network may hold a part of what was tried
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
		if (result.together != null) {
			window.refusedTogether(result.together, result.togetherWhy);
		}
		for (Refusal refusal : result.refusals) {
			if (refusal.why instanceof ImpossibleEvidenceException) {
				window.refused(refusal.node, refusal.observation, (ImpossibleEvidenceException) refusal.why);
			} else {
				window.unusable(refusal.node, refusal.observation, refusal.why);
			}
		}
	}

	/** @return why an observation was refused, in words for the user, as {@link Window#unusable} needs them */
	public static String getReason(TreeVariable node, Observation observation, RuntimeException why) {
		return observation.getNumber() == null ? NumberRefusals.textOf(why)
				: NumberRefusals.textOf(why, (ProbabilisticNode) node, observation.getNumber());
	}

	/** The numbers of the window say what these beliefs say. */
	private void showAnswer(ObservedNumbers calculation) {
		if (answer != null) {
			answer.goBack(numbersOf(counted), calculation);
			answer.renew(network, !counted.isEmpty());
			answer.keep();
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
		/** Without any observation; null if they were known. */
		private Map<TreeVariable, float[]> beforeEvidence;
		/** The calculation on a copy that the beliefs come from; null if no number was observed. */
		private ObservedNumbers numbers;
		private final List<Refusal> refusals = new ArrayList<Refusal>();
		/** New observations that are left out together; null if none are. */
		private Map<TreeVariable, Observation> together;
		private ImpossibleEvidenceException togetherWhy;
		private Throwable failure;
		private long nanos;
		/** What {@link Window#calculate} gave. */
		private Runnable also;
	}

	private static final class Refusal {
		private final TreeVariable node;
		private final Observation observation;
		private final RuntimeException why;

		private Refusal(TreeVariable node, Observation observation, RuntimeException why) {
			this.node = node;
			this.observation = observation;
			this.why = why;
		}
	}

	/**
	 * Goes from one set of observations to another. If there is no answer for all of them, it goes on from those that stay
	 * and leaves out what is new: all of it if several new observations can't all be true, else one by one, each that has no
	 * answer together with those before it.
	 * @param first whether to calculate the beliefs without any observation before that
	 */
	private Result calculate(IInferenceAlgorithm algorithm, Map<TreeVariable, Observation> before,
			Map<TreeVariable, Observation> after, boolean first) {
		long start = System.nanoTime();
		Result result = new Result();
		try {
			DistributionRefusedException.check(network, algorithm);
			if (first) {
				RuntimeException broken = propagate(algorithm, Collections.<TreeVariable, Observation>emptyMap(), result);
				if (broken != null) {
					throw broken; // the engine has no answer for anything
				}
				result.beforeEvidence = readBeliefs();
				start = System.nanoTime();
			}
			RuntimeException why = first && after.isEmpty() ? null : propagate(algorithm, after, result);
			result.counted = why == null ? after : leaveOut(algorithm, before, after, why, result);
			if (why != null) { // the last try may have been one that was left out
				why = propagate(algorithm, result.counted, result);
				if (why != null) {
					throw why; // never take the numbers of an engine that has no answer for beliefs
				}
			}
			result.beliefs = readBeliefs();
		} catch (Exception | StackOverflowError | OutOfMemoryError e) {
			result.failure = e; // the next update enters everything again, whatever the engine holds now
			result.refusals.clear();
			result.together = null;
		}
		result.nanos = System.nanoTime() - start;
		if (result.failure == null) {
			try {
				result.also = window.calculate(Collections.unmodifiableMap(result.counted));
			} catch (Exception | StackOverflowError | OutOfMemoryError e) {
				result.failure = e;
				result.refusals.clear();
				result.together = null;
			}
		}
		return result;
	}

	/** @return what counts after an update that has no answer with all the new observations */
	private Map<TreeVariable, Observation> leaveOut(IInferenceAlgorithm algorithm, Map<TreeVariable, Observation> before,
			Map<TreeVariable, Observation> after, RuntimeException why, Result result) {
		Map<TreeVariable, Observation> added = new LinkedHashMap<TreeVariable, Observation>(after);
		added.entrySet().removeIf(each -> each.getValue().equals(before.get(each.getKey())));
		if (added.size() < 2 || !(why instanceof ImpossibleEvidenceException) || ((ImpossibleEvidenceException) why).isTooImprobable()) {
			return addOneByOne(algorithm, before, after, result);
		}
		result.together = added;
		result.togetherWhy = (ImpossibleEvidenceException) why;
		Map<TreeVariable, Observation> old = new LinkedHashMap<TreeVariable, Observation>(before);
		old.keySet().retainAll(after.keySet()); // what was taken back stays taken back
		return old;
	}

	/** @return the observations that have an answer together */
	private Map<TreeVariable, Observation> addOneByOne(IInferenceAlgorithm algorithm, Map<TreeVariable, Observation> before,
			Map<TreeVariable, Observation> after, Result result) {
		final Map<TreeVariable, Observation> kept = new LinkedHashMap<TreeVariable, Observation>(before);
		kept.entrySet().removeIf(each -> !each.getValue().equals(after.get(each.getKey()))); // taken back or replaced
		for (Map.Entry<TreeVariable, Observation> each : after.entrySet()) {
			TreeVariable node = each.getKey();
			if (!kept.containsKey(node) && !add(algorithm, node, each.getValue(), kept, result) && before.containsKey(node)) {
				add(algorithm, node, before.get(node), kept, result); // it no longer replaces the old one
			}
		}
		Map<TreeVariable, Observation> ordered = new LinkedHashMap<TreeVariable, Observation>(before);
		ordered.entrySet().removeIf(each -> !each.getValue().equals(kept.get(each.getKey())));
		kept.forEach(ordered::putIfAbsent); // the old ones in their old order, so a refused change is no change
		return ordered;
	}

	/** Adds an observation to those kept if there is an answer for all together, else to those refused. */
	private boolean add(IInferenceAlgorithm algorithm, TreeVariable node, Observation observation,
			Map<TreeVariable, Observation> kept, Result result) {
		kept.put(node, observation);
		RuntimeException why = propagate(algorithm, kept, result);
		if (why != null) {
			kept.remove(node);
			result.refusals.add(new Refusal(node, observation, why));
		}
		return why == null;
	}

	/**
	 * Takes everything out of the engine, enters the observations and propagates. Entering only what changed is not enough:
	 * the engine then loses uncertain evidence of other nodes without a message (#3686). Numbers come last, on a copy.
	 * @param result gets that calculation
	 * @return why there is no answer for the observations, or null if there is one
	 */
	private RuntimeException propagate(IInferenceAlgorithm algorithm, Map<TreeVariable, Observation> observations, Result result) {
		result.numbers = null;
		for (Node node : new ArrayList<Node>(network.getNodesCopy())) { // removing virtual nodes changes that list
			if (node instanceof TreeVariable) {
				((TreeVariable) node).resetEvidence();
			}
			algorithm.evidenceRemoved(node); // uncertain evidence lives in a node of its own (#142, #4294)
		}
		for (Map.Entry<TreeVariable, Observation> each : observations.entrySet()) {
			each.getValue().enterInto(each.getKey());
		}
		try {
			algorithm.propagate(); // refuses new probabilities that don't fit (#3494)
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			if (observations.isEmpty() && algorithm instanceof JunctionTreeAlgorithm && algorithm.getClass() != JunctionTreeAlgorithm.class) {
				algorithm.reset(); // the most probable explanation of a plug-in marks its states also without evidence, compiling doesn't
			}
			return calculateNumbers(algorithm, numbersOf(observations), result);
		} catch (ImpossibleEvidenceException e) {
			return e;
		}
	}

	/** @return why a number can't be used; null if all can, or none is observed. @throws ImpossibleEvidenceException if there is no answer */
	private RuntimeException calculateNumbers(IInferenceAlgorithm algorithm, Map<ProbabilisticNode, NumericFinding> numbers, Result result) {
		if (numbers.isEmpty()) {
			return null;
		}
		try {
			numbers.keySet().forEach(NumberRefusals::checkDecided);
			result.numbers = ObservedNumbers.calculate((ProbabilisticNetwork) network, (JunctionTreeAlgorithm) algorithm, numbers, () -> false);
			result.numbers.showIn();
			return null;
		} catch (NumericModelException | TableTooLargeException e) {
			return e;
		}
	}

	private Map<TreeVariable, float[]> readBeliefs() {
		Map<TreeVariable, float[]> all = new LinkedHashMap<TreeVariable, float[]>();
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
