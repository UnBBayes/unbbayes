package unbbayes.gui;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;

/**
 * The one list of steps for <i>Model</i> and <i>Beliefs</i> of Core 5.0 (#2999, {@code docs/design/core-5.md}), and what is
 * observed, by names, while the user goes from one to the other.
 * <ul>
 * <li>An edit of the network is a step in <i>Model</i>. It comes in through {@link #addEdit(UndoableEdit)}, as in any undo
 * manager. The observations that lose their meaning with it belong to the same step.</li>
 * <li>An observation, taking one back and <i>Clear evidence</i> are steps in <i>Beliefs</i>.</li>
 * <li>{@link #undoWhereMade()} goes to the view where the step was made, and takes it back there.</li>
 * </ul>
 * Without a {@link Window} it is an ordinary undo manager. Call it on the interface thread.
 */
final class ViewSteps extends UndoManager {

	private static final long serialVersionUID = 1L;

	enum View {
		MODEL, BELIEFS
	}

	/** The window with the two views. */
	interface Window {
		View getView();

		/** Shows a view. For <i>Beliefs</i> it compiles if it has to, and then takes {@link ViewSteps#getObservations()}. */
		void show(View view);

		/** Selects these nodes of <i>Model</i> and brings them into view. An undo or a redo has just changed them. */
		void select(List<Node> nodes);
	}

	/** What was observed before and after a step. */
	private static final class Change {
		private Map<String, KeptObservation> before;
		private Map<String, KeptObservation> after;

		private Change(Map<String, KeptObservation> before, Map<String, KeptObservation> after) {
			this.before = before;
			this.after = after;
		}

		private boolean isNone() {
			return sameInOrder(before, after);
		}
	}

	/** A step in <i>Beliefs</i>. Its {@link Change} says what it does. */
	private static final class ObservationStep extends AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		private final String name;

		private ObservationStep(String name) {
			this.name = name;
		}

		@Override
		public String getPresentationName() {
			return name;
		}
	}

	private static final ResourceBundle WORDS = ResourceController.newInstance()
			.getBundle(unbbayes.gui.resources.GuiResources.class.getName());

	private final transient Supplier<? extends Graph> network;
	private transient Window window;
	private transient BeliefUpdates updates;

	/** What is observed now, in that order. */
	private transient Map<String, KeptObservation> kept = new LinkedHashMap<String, KeptObservation>();
	/** What was observed when <i>Beliefs</i> last showed it, to name what an edit removed. */
	private transient Map<String, KeptObservation> shown = kept;
	/** The steps that change what is observed. An edit is in it only if an observation went with it. */
	private final transient Map<UndoableEdit, Change> changes = new WeakHashMap<UndoableEdit, Change>();
	/** The name of what the user just did in <i>Beliefs</i>, until the update that belongs to it ends. */
	private transient String pending;

	/** @param network gives the network, or null while there is none */
	ViewSteps(Supplier<? extends Graph> network) {
		this.network = network;
	}

	/**
	 * Connects the two views.
	 * @param updates the beliefs, made with {@link #listenFor(BeliefUpdates.Window)}
	 */
	void connect(Window window, BeliefUpdates updates) {
		this.window = window;
		this.updates = updates;
	}

	/** @return a window for {@link BeliefUpdates} that keeps the steps in order and passes everything on */
	BeliefUpdates.Window listenFor(final BeliefUpdates.Window beliefs) {
		return new BeliefUpdates.Window() {
			@Override
			public void setClosedToInput(boolean closed) {
				beliefs.setClosedToInput(closed);
			}

			@Override
			public void showWait(BeliefUpdates.Wait wait) {
				beliefs.showWait(wait);
			}

			@Override
			public void beliefsChanged() {
				recordPending();
				beliefs.beliefsChanged();
			}

			@Override
			public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
				forget(node.getName(), new KeptObservation(node, observation));
				beliefs.refused(node, observation, why);
			}

			@Override
			public void failed(Throwable why) {
				beliefs.failed(why);
			}
		};
	}

	// ---- steps in Beliefs

	/**
	 * The user observes something, or takes an observation back.
	 * @param observation null takes the node's observation back
	 * @return false if nothing happened
	 */
	boolean observe(TreeVariable node, Observation observation) {
		String title = node.getDescription() == null || node.getDescription().trim().isEmpty() ? node.getName()
				: node.getDescription();
		String name;
		if (observation == null) {
			name = text("stepTakeBack", title);
		} else if (observation.getLikelihood() != null) {
			name = text("stepObserveUncertain", title);
		} else {
			name = text(observation.isNot() ? "stepObserveNot" : "stepObserve", title, node.getStateAt(observation.getState()));
		}
		return act(name, () -> updates.observe(node, observation));
	}

	/** <i>Clear evidence</i>, which is one step. @return false if nothing happened */
	boolean clear() {
		return act(text("stepClearEvidence"), updates::clear);
	}

	private boolean act(String name, Supplier<Boolean> action) {
		if (updates.isRunning()) {
			return false;
		}
		pending = name;
		boolean done = action.get();
		if (!done) {
			pending = null;
		}
		return done;
	}

	private void recordPending() {
		if (pending == null || updates.isRunning()) {
			return;
		}
		Change change = new Change(kept, observedNow());
		String name = pending;
		pending = null;
		if (!change.isNone()) {
			ObservationStep step = new ObservationStep(name);
			changes.put(step, change);
			super.addEdit(step);
			kept = change.after;
			shown = kept;
		}
	}

	private Map<String, KeptObservation> observedNow() {
		Map<String, KeptObservation> now = new LinkedHashMap<String, KeptObservation>();
		for (Map.Entry<TreeVariable, Observation> each : updates.getObservations().entrySet()) {
			now.put(each.getKey().getName(), new KeptObservation(each.getKey(), each.getValue()));
		}
		return now;
	}

	/**
	 * There is no answer for an observation, so it isn't observed any more. No later undo or redo may bring it back, except by
	 * undoing the edit in <i>Model</i> that made it impossible: then it belongs to that step.
	 */
	private void forget(String node, KeptObservation observation) {
		kept = without(kept, node, observation, null);
		int from = 0;
		for (int i = 0; i < edits.size() && edits.get(i).canUndo(); i++) {
			if (!(edits.get(i) instanceof ObservationStep)) {
				from = i;
			}
		}
		KeptObservation instead = null;
		for (int i = from; i < edits.size(); i++) {
			UndoableEdit edit = edits.get(i);
			boolean isEdit = !(edit instanceof ObservationStep);
			if (isEdit && i > from) {
				return; // an edit that is undone now; what was observed with it is another matter
			}
			Change change = changes.get(edit);
			if (isEdit) {
				if (change == null) {
					change = new Change(beforeStep(from + 1), null);
					change.after = change.before;
				}
				change.after = without(change.after, node, observation, null);
				if (!change.isNone()) {
					changes.put(edit, change);
				}
				continue;
			}
			change.before = without(change.before, node, observation, instead);
			if (observation.equals(change.after.get(node)) && !observation.equals(change.before.get(node))) {
				instead = change.before.get(node); // this step brought it, in the place of that one
			}
			change.after = without(change.after, node, observation, instead);
		}
		for (int i = edits.size() - 1; i >= from; i--) {
			if (edits.get(i) instanceof ObservationStep && changes.get(edits.get(i)).isNone()) {
				trimEdits(i, i);
			}
		}
	}

	/** @return what was observed before the step with this index, which is what the one before it left */
	private Map<String, KeptObservation> beforeStep(int index) {
		return index < edits.size() && edits.get(index) instanceof ObservationStep ? changes.get(edits.get(index)).before
				: updatesStartedWith;
	}

	/** What the beliefs were asked to count when the network was compiled last. */
	private transient Map<String, KeptObservation> updatesStartedWith = kept;

	private static Map<String, KeptObservation> without(Map<String, KeptObservation> all, String node,
			KeptObservation observation, KeptObservation instead) {
		if (!observation.equals(all.get(node))) {
			return all;
		}
		Map<String, KeptObservation> rest = new LinkedHashMap<String, KeptObservation>(all);
		rest.remove(node);
		if (instead != null) {
			rest.put(node, instead);
		}
		return rest;
	}

	// ---- steps in Model

	/** Adds an edit of the network. The observations that it leaves without a meaning go with it, in the same step. */
	@Override
	public synchronized boolean addEdit(UndoableEdit edit) {
		boolean added = super.addEdit(edit);
		Map<String, KeptObservation> before = kept;
		kept = fitting(kept);
		UndoableEdit step = lastEdit(); // an edit can join the one before it, as in typing
		if (step != null && kept.size() < before.size()) {
			Change earlier = changes.get(step);
			changes.put(step, new Change(earlier == null ? before : earlier.before, kept));
		}
		return added;
	}

	/** @return those observations that still have a meaning in the network */
	private Map<String, KeptObservation> fitting(Map<String, KeptObservation> observations) {
		Map<String, KeptObservation> fit = new LinkedHashMap<String, KeptObservation>(observations);
		fit.entrySet().removeIf(each -> on(each.getKey(), each.getValue()) == null);
		return fit;
	}

	private Observation on(String name, KeptObservation observation) {
		Node node = node(name);
		return node instanceof TreeVariable ? observation.on(node) : null;
	}

	private Node node(String name) {
		Graph graph = network.get();
		return graph instanceof SingleEntityNetwork ? ((SingleEntityNetwork) graph).getNode(name) : null;
	}

	// ---- from Model to Beliefs

	/**
	 * What is observed, for {@link BeliefUpdates#compiled(long, Map)} when <i>Beliefs</i> shows again, or for
	 * {@link BeliefUpdates#observeOnly(Map)} if nothing had to be compiled.
	 */
	Map<TreeVariable, Observation> getObservations() {
		kept = fitting(kept); // a change that is no step, such as a plug-in's, can remove one too
		updatesStartedWith = kept;
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>();
		for (Map.Entry<String, KeptObservation> each : kept.entrySet()) {
			all.put((TreeVariable) node(each.getKey()), on(each.getKey(), each.getValue()));
		}
		return all;
	}

	/**
	 * What edits removed since <i>Beliefs</i> showed the observations last, so that the window can name it. Each is told once.
	 * @return the names of the nodes with what was observed about them
	 */
	Map<String, KeptObservation> takeDropped() {
		Map<String, KeptObservation> dropped = new LinkedHashMap<String, KeptObservation>(shown);
		dropped.keySet().removeAll(kept.keySet());
		shown = kept;
		return dropped;
	}

	// ---- undo and redo

	/** What the canvas and the Assistant call: takes the last step back, whatever view shows. */
	@Override
	public synchronized void undo() {
		UndoableEdit step = editToBeUndone();
		super.undo();
		Change change = changes.get(step);
		if (change != null) {
			kept = change.before;
			follow(step);
		}
	}

	/** See {@link #undo()}. */
	@Override
	public synchronized void redo() {
		UndoableEdit step = editToBeRedone();
		super.redo();
		Change change = changes.get(step);
		if (change != null) {
			kept = change.after;
			follow(step);
		}
	}

	/** Brings the beliefs along, if they show. */
	private void follow(UndoableEdit step) {
		if (step instanceof ObservationStep) {
			shown = kept;
			if (window != null && window.getView() == View.BELIEFS) {
				updates.observeOnly(getObservations());
			}
		}
	}

	/** Goes to where the last step was made, and takes it back there. Does nothing while an update runs. */
	void undoWhereMade() {
		goThere(canUndo() ? editToBeUndone() : null, this::undo);
	}

	/** Goes to where the next step was made, and does it again there. Does nothing while an update runs. */
	void redoWhereMade() {
		goThere(canRedo() ? editToBeRedone() : null, this::redo);
	}

	private void goThere(UndoableEdit step, Runnable action) {
		if (step == null || updates.isRunning()) {
			return;
		}
		View there = viewOf(step);
		boolean moves = window.getView() != there;
		if (there == View.BELIEFS) {
			action.run(); // first, so that Beliefs updates once
			if (moves) {
				window.show(View.BELIEFS);
			}
			return;
		}
		if (moves) {
			window.show(View.MODEL);
		}
		NetworkContent before = content();
		action.run();
		if (moves) {
			window.select(changed(before));
		}
	}

	private static View viewOf(UndoableEdit step) {
		return step instanceof ObservationStep ? View.BELIEFS : View.MODEL;
	}

	private NetworkContent content() {
		return NetworkContent.of((SingleEntityNetwork) network.get(), Collections.<INode>emptyList());
	}

	/** @return the nodes whose states are other ones, or if there is none, those with any other difference */
	private List<Node> changed(NetworkContent before) {
		Set<String> parts = content().differences(before);
		List<Node> states = new ArrayList<Node>();
		List<Node> all = new ArrayList<Node>();
		for (Node node : ((SingleEntityNetwork) network.get()).getNodes()) {
			String part = "node/" + node.getName() + "/";
			if (parts.contains(part + "states")) {
				states.add(node); // its children's tables changed with it
			}
			if (parts.stream().anyMatch(each -> each.startsWith(part))) {
				all.add(node);
			}
		}
		return states.isEmpty() ? all : states;
	}

	/** @return the tooltip of <i>Undo</i>, which names the step, and the view if it isn't the one that shows; null if there is none */
	String getUndoTip() {
		return tip("undoStep", canUndo() ? editToBeUndone() : null);
	}

	/** @return the tooltip of <i>Redo</i>, see {@link #getUndoTip()} */
	String getRedoTip() {
		return tip("redoStep", canRedo() ? editToBeRedone() : null);
	}

	private String tip(String key, UndoableEdit step) {
		if (step == null) {
			return null;
		}
		View there = viewOf(step);
		String where = window == null || window.getView() == there ? "" : there == View.MODEL ? "InModel" : "InBeliefs";
		return text(key + where, step.getPresentationName());
	}

	private static String text(String key, Object... values) {
		return MessageFormat.format(WORDS.getString(key), values);
	}

	/** Two maps are equal in any order, but undo must bring back the order too. */
	private static boolean sameInOrder(Map<String, KeptObservation> one, Map<String, KeptObservation> other) {
		return Objects.equals(new ArrayList<Object>(one.entrySet()), new ArrayList<Object>(other.entrySet()));
	}
}
