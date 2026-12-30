package unbbayes.gui;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

import javax.swing.undo.AbstractUndoableEdit;
import javax.swing.undo.UndoManager;
import javax.swing.undo.UndoableEdit;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.Observation;
import unbbayes.draw.NamesPreference;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.ResourceController;

/**
 * The one list of steps for <i>Model</i> and <i>Beliefs</i> of Core 5.0 (#2999, {@code docs/design/core-5.md}), and what is
 * observed, by names, while the user goes from one to the other. An observation follows its node or state to another name (#3814).
 * <ul>
 * <li>An edit of the network is a step in <i>Model</i>. It comes in through {@link #addEdit(UndoableEdit)}, as in any undo
 * manager. The observations that lose their meaning with it belong to the same step.</li>
 * <li>An observation, taking one back and <i>Clear evidence</i> are steps in <i>Beliefs</i>.</li>
 * <li>{@link #undoWhereMade()} goes to the view where the step was made, and takes it back there.</li>
 * </ul>
 * What the beliefs refuse is no step: {@link BeliefUpdates#getObservations()} is right, and the steps follow it.
 * <p>
 * Without a {@link Window} it is an ordinary undo manager. Call it on the interface thread.
 */
final class ViewSteps extends UndoManager {

	private static final long serialVersionUID = 1L;

	/** how many times the network was edited, undone or redone */
	private long edited;

	/** @return a number that is another one after each edit, undo and redo */
	synchronized long getEditCount() {
		return edited;
	}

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
			return before.equals(after);
		}
	}

	/** What was observed about a node. Not in a map: nodes are equal if they have the same name, and that can change. */
	private static final class Shown {
		private final Node node;
		private final KeptObservation observation;

		private Shown(Node node, KeptObservation observation) {
			this.node = node;
			this.observation = observation;
		}
	}

	/** A step in <i>Beliefs</i>. Its {@link Change} says what it does. */
	private static final class ObservationStep extends AbstractUndoableEdit {
		private static final long serialVersionUID = 1L;
		private final String name;
		/** What the status line says when it was done. */
		private final String said;

		private ObservationStep(String name, String said) {
			this.name = name;
			this.said = said;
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
	/** What was observed when <i>Beliefs</i> last showed it, to name what an edit removed. By node, since names can change. */
	private transient List<Shown> shown = new ArrayList<Shown>();
	/** The observed nodes as they were after the last step, by name, to see what the next edit renames. */
	private transient Map<String, ObservedNode> nodes = new HashMap<String, ObservedNode>();
	/** The steps that change what is observed. An edit is in it only if an observation went with it. */
	private final transient Map<UndoableEdit, Change> changes = new WeakHashMap<UndoableEdit, Change>();
	/** The {@link #kept} that {@link #updates} has. In <i>Model</i> it can be behind. */
	private transient Map<String, KeptObservation> given = kept;
	/** What the user just did in <i>Beliefs</i>, until the update that belongs to it ends; and its name. */
	private transient Change pending;
	private transient String pendingName, pendingSaid;
	/** What the last step in <i>Beliefs</i> did, or taking one back; null after an edit. */
	private transient String lastSaid;

	/** Whether an update has changed the network for good, and there was no step after it. */
	private transient boolean networkUpdated;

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
				follow();
				beliefs.beliefsChanged();
			}

			@Override
			public boolean isCalculationDue() {
				return beliefs.isCalculationDue();
			}

			@Override
			public Runnable calculate(Map<TreeVariable, Observation> counted) {
				return beliefs.calculate(counted);
			}

			@Override
			public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
				beliefs.refused(node, observation, why);
			}

			@Override
			public void refusedTogether(Map<TreeVariable, Observation> refused, ImpossibleEvidenceException why) {
				beliefs.refusedTogether(refused, why);
			}

			@Override
			public void unusable(TreeVariable node, Observation observation, RuntimeException why) {
				beliefs.unusable(node, observation, why);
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
		Map<String, KeptObservation> after = new LinkedHashMap<String, KeptObservation>(kept);
		after.remove(node.getName()); // a new one comes last
		if (observation != null) {
			after.put(node.getName(), new KeptObservation(node, observation));
		}
		return act(nameOf(node, observation), saidOf(node, observation), after, () -> updates.observe(node, observation));
	}

	/** @return what the status line says about an observation, with the node's name as the cards have it */
	private static String saidOf(TreeVariable node, Observation observation) {
		String title = NamesPreference.isFull() ? NamesPreference.fullNameOf(node) : node.getName();
		if (observation == null) {
			return text("statusTakenBack", title);
		}
		if (observation.getNumber() != null) {
			return text(observation.getNumber().isValue() ? "statusObservedNumber" : "statusObservedRange", title, numberOf(node, observation));
		}
		if (observation.getLikelihood() != null) {
			return text("statusUncertain", title);
		}
		List<Integer> not = observation.getExcluded();
		if (not.size() == 2) {
			return text("statusObservedNotTwo", title, node.getStateAt(not.get(0)), node.getStateAt(not.get(1)));
		}
		if (not.size() > 2) {
			return text("statusRuledOut", title, not.size());
		}
		if (node instanceof DecisionNode && !observation.isNot()) {
			return text("statusDecided", title, node.getStateAt(observation.getState()));
		}
		return text(observation.isNot() ? "statusObservedNot" : "statusObserved", title, node.getStateAt(observation.getState()));
	}

	private static String numberOf(TreeVariable node, Observation observation) {
		return NumberTexts.observedCaption(observation.getNumber(), ((ProbabilisticNode) node).getNumericPart().getType());
	}

	/** <i>Model</i> shows: when the user comes back, the last action was to open <i>Beliefs</i>. */
	void forgetLastSaid() {
		lastSaid = null;
	}

	/** @return what the last step in <i>Beliefs</i> did, for the status line; null if the last step was an edit, or there is none */
	String getLastSaid() {
		return lastSaid;
	}

	private static String nameOf(TreeVariable node, Observation observation) {
		String title = node.getDescription() == null || node.getDescription().trim().isEmpty() ? node.getName()
				: node.getDescription();
		if (observation == null) {
			return text("stepTakeBack", title);
		}
		if (observation.getNumber() != null) {
			return text(observation.getNumber().isValue() ? "stepObserve" : "stepObserveRange", title, numberOf(node, observation));
		}
		if (observation.getLikelihood() != null) {
			return text("stepObserveUncertain", title);
		}
		List<Integer> not = observation.getExcluded();
		if (not.size() == 2) {
			return text("stepObserveNotTwo", title, node.getStateAt(not.get(0)), node.getStateAt(not.get(1)));
		}
		if (not.size() > 2) {
			return text("stepRuleOut", title, not.size());
		}
		return text(observation.isNot() ? "stepObserveNot" : "stepObserve", title, node.getStateAt(observation.getState()));
	}

	/** <i>Clear evidence</i>, which is one step. @return false if nothing happened */
	boolean clear() {
		return act(text("stepClearEvidence"), text("statusCleared"), new LinkedHashMap<String, KeptObservation>(), updates::clear);
	}

	/**
	 * Something other than a click on a state changed the evidence: the file, the Assistant, a plug-in. That is one step too.
	 * @param observations everything that is observed now
	 * @return false if nothing happened
	 */
	boolean observeOnly(Map<TreeVariable, Observation> observations) {
		Map<String, KeptObservation> after = new LinkedHashMap<String, KeptObservation>();
		observations.forEach((node, observation) -> after.put(node.getName(), new KeptObservation(node, observation)));
		List<TreeVariable> changed = new ArrayList<TreeVariable>();
		observations.forEach((node, observation) -> {
			if (!after.get(node.getName()).equals(kept.get(node.getName()))) {
				changed.add(node);
			}
		});
		long gone = kept.keySet().stream().filter(name -> !after.containsKey(name)).count();
		TreeVariable only = changed.size() == 1 && gone == 0 ? changed.get(0) : null;
		String name = after.isEmpty() ? text("stepClearEvidence")
				: only != null ? nameOf(only, observations.get(only)) : text("stepChangeEvidence");
		String said = after.isEmpty() ? text("statusCleared") : only != null ? saidOf(only, observations.get(only)) : text("statusChanged");
		return act(name, said, after, () -> updates.observeOnly(observations));
	}

	private boolean act(String name, String said, Map<String, KeptObservation> after, Supplier<Boolean> action) {
		if (updates.isRunning()) {
			return false;
		}
		pending = new Change(kept, after);
		pendingName = name;
		pendingSaid = said;
		boolean done = action.get();
		if (!done) {
			pending = null;
		}
		return done;
	}

	/** Records what the user did, once its update has ended, and follows the beliefs if they refused something. */
	private void follow() {
		if (updates.isRunning()) {
			return;
		}
		Map<String, KeptObservation> now = observedNow();
		if (pending != null) {
			Change change = pending;
			pending = null;
			if (now.equals(kept)) {
				return; // refused, so nothing happened, and what was undone before can still be done again
			}
			ObservationStep step = new ObservationStep(pendingName, pendingSaid);
			lastSaid = step.said;
			networkUpdated = false;
			changes.put(step, change);
			super.addEdit(step);
			keep(change.after);
			shown = byNode(kept);
		}
		if (given == kept && !now.equals(kept)) {
			correct(now);
		}
	}

	private void keep(Map<String, KeptObservation> observations) {
		kept = observations;
		given = kept;
		look();
	}

	/** Remembers the observed nodes as they are now, for the next edit. */
	private void look() {
		nodes.clear();
		byNode(kept).forEach(each -> nodes.put(each.node.getName(), new ObservedNode(each.node)));
	}

	/** @return the observations with their nodes; those of nodes that aren't in the network are left out */
	private List<Shown> byNode(Map<String, KeptObservation> observations) {
		List<Shown> all = new ArrayList<Shown>();
		observations.forEach((name, observation) -> {
			Node node = node(name);
			if (node != null) {
				all.add(new Shown(node, observation));
			}
		});
		return all;
	}

	private Map<String, KeptObservation> observedNow() {
		Map<String, KeptObservation> now = new LinkedHashMap<String, KeptObservation>();
		for (Map.Entry<TreeVariable, Observation> each : updates.getObservations().entrySet()) {
			now.put(each.getKey().getName(), new KeptObservation(each.getKey(), each.getValue()));
		}
		return now;
	}

	/**
	 * The beliefs refused observations, so the last step leaves {@code now} and not what is kept. The steps before and after it
	 * that have a refused observation too get what is observed instead, or nothing. That goes back to the step that brought
	 * the observation, or to the last edit in <i>Model</i>: if the observation was there before the edit, it belongs to that
	 * step, and undoing the edit brings it back.
	 */
	private void correct(Map<String, KeptObservation> now) {
		Map<String, KeptObservation> refused = new LinkedHashMap<String, KeptObservation>(kept);
		refused.entrySet().removeIf(each -> each.getValue().equals(now.get(each.getKey())));
		shown.removeIf(each -> refused.containsKey(each.node.getName()) && node(each.node.getName()) == each.node); // the window tells a refusal by itself
		int next = 0;
		while (next < edits.size() && edits.get(next).canUndo()) {
			next++;
		}

		Map<String, KeptObservation> left = new LinkedHashMap<String, KeptObservation>(refused);
		Map<String, KeptObservation> state = kept;
		int first = next;
		while (first > 0 && !left.isEmpty()) {
			UndoableEdit edit = edits.get(--first);
			Change change = changes.get(edit);
			if (!(edit instanceof ObservationStep)) {
				changes.put(edit, new Change(change == null ? state : change.before, replace(state, left, now)));
				break;
			}
			change.after = replace(state, left, now);
			state = change.before;
			keepOnly(left, state);
			change.before = replace(state, left, now);
		}

		left = new LinkedHashMap<String, KeptObservation>(refused);
		state = kept;
		int end = next;
		while (end < edits.size() && !left.isEmpty()) {
			UndoableEdit edit = edits.get(end++);
			Change change = changes.get(edit);
			if (!(edit instanceof ObservationStep)) {
				changes.put(edit, new Change(replace(state, left, now), change == null ? state : change.after));
				break;
			}
			change.before = replace(state, left, now);
			state = change.after;
			keepOnly(left, state);
			change.after = replace(state, left, now);
		}
		keep(now);

		for (int i = end - 1; i >= first; i--) {
			if (edits.get(i) instanceof ObservationStep && changes.get(edits.get(i)).isNone()) {
				trimEdits(i, i);
			}
		}
	}

	/** Leaves only those of {@code some} that are in {@code all} too. */
	private static void keepOnly(Map<String, KeptObservation> some, Map<String, KeptObservation> all) {
		some.entrySet().removeIf(each -> !each.getValue().equals(all.get(each.getKey())));
	}

	/** @return {@code all}, but with what is observed now about the nodes of {@code refused} */
	private static Map<String, KeptObservation> replace(Map<String, KeptObservation> all, Map<String, KeptObservation> refused,
			Map<String, KeptObservation> now) {
		Map<String, KeptObservation> ret = new LinkedHashMap<String, KeptObservation>();
		for (Map.Entry<String, KeptObservation> each : all.entrySet()) {
			KeptObservation observation = each.getValue().equals(refused.get(each.getKey())) ? now.get(each.getKey())
					: each.getValue();
			if (observation != null) {
				ret.put(each.getKey(), observation);
			}
		}
		return ret;
	}

	// ---- steps in Model

	/**
	 * Adds an edit of the network. The observations follow a node or a state that it renames (#3814), and those that it leaves
	 * without a meaning go with it, in the same step.
	 */
	@Override
	public synchronized boolean addEdit(UndoableEdit edit) {
		boolean added = super.addEdit(edit);
		edited++;
		lastSaid = null;
		networkUpdated = false;
		Map<String, KeptObservation> before = kept;
		kept = fitting(renamed(kept));
		UndoableEdit step = lastEdit(); // an edit can join the one before it, as in typing
		if (step != null && !kept.equals(before)) {
			Change earlier = changes.get(step);
			changes.put(step, new Change(earlier == null ? before : earlier.before, kept));
		}
		look();
		return added;
	}

	/** @return the observations with the names that an edit has just given to their nodes and states */
	private Map<String, KeptObservation> renamed(Map<String, KeptObservation> observations) {
		Map<String, KeptObservation> all = new LinkedHashMap<String, KeptObservation>();
		observations.forEach((name, observation) -> {
			ObservedNode before = nodes.get(name);
			if (before != null && node(before.node.getName()) == before.node) { // else the node is gone
				all.put(before.node.getName(), observation.renamed(before.getRenamedStates()));
			}
		});
		return all;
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
		keep(fitting(kept)); // a change that is no step, such as a plug-in's, can remove one too
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>();
		for (Map.Entry<String, KeptObservation> each : kept.entrySet()) {
			all.put((TreeVariable) node(each.getKey()), on(each.getKey(), each.getValue()));
		}
		return all;
	}

	/** @return what is remembered as observed, by the names of the nodes; for tests */
	Map<String, KeptObservation> getKept() {
		return Collections.unmodifiableMap(kept);
	}

	/**
	 * What edits removed since <i>Beliefs</i> showed the observations last, so that the window can name it. Each is told once.
	 * @return the names of the nodes, the last ones they had, with what was observed about them
	 */
	Map<String, KeptObservation> takeDropped() {
		List<Shown> now = byNode(kept);
		Map<String, KeptObservation> dropped = new LinkedHashMap<String, KeptObservation>();
		for (Shown each : shown) {
			if (now.stream().noneMatch(still -> still.node == each.node)) {
				dropped.put(each.node.getName(), each.observation);
			}
		}
		shown = now;
		return dropped;
	}

	/**
	 * An update has changed the network for good (#2989). The evidence is in it, so nothing is observed any more, and no step before that
	 * can be taken back: its nodes may be gone, and its tables are others.
	 */
	synchronized void networkUpdated() {
		discardAllEdits();
		changes.clear();
		pending = null;
		lastSaid = null;
		keep(new LinkedHashMap<String, KeptObservation>());
		shown = new ArrayList<Shown>();
		networkUpdated = true;
	}

	/** @return whether <i>Undo</i> is off because the last thing was an update that changed the network for good */
	boolean isNetworkUpdated() {
		return networkUpdated;
	}

	/**
	 * The algorithm now takes other numbers for uncertain evidence: new probabilities in the place of likelihoods, or the other way round. So
	 * evidence that is entered as numbers is forgotten, also in the steps: undoing one would bring back numbers that mean something else.
	 * @return whether some was observed
	 */
	boolean forgetNumbers() {
		for (Change change : changes.values()) {
			change.before = withoutNumbers(change.before);
			change.after = withoutNumbers(change.after);
		}
		Map<String, KeptObservation> left = withoutNumbers(kept);
		boolean found = left.size() < kept.size();
		if (found) {
			keep(left);
			shown = byNode(kept);
		}
		return found;
	}

	private static Map<String, KeptObservation> withoutNumbers(Map<String, KeptObservation> all) {
		Map<String, KeptObservation> left = new LinkedHashMap<String, KeptObservation>(all);
		left.values().removeIf(KeptObservation::isWithNumbers);
		return left;
	}

	// ---- undo and redo

	/** An update that runs belongs to the last step, so nothing is taken back until it ends. */
	@Override
	public synchronized boolean canUndo() {
		return super.canUndo() && (updates == null || !updates.isRunning());
	}

	/** See {@link #canUndo()}. */
	@Override
	public synchronized boolean canRedo() {
		return super.canRedo() && (updates == null || !updates.isRunning());
	}

	/** What the canvas and the Assistant call: takes the last step back, whatever view shows. */
	@Override
	public synchronized void undo() {
		UndoableEdit step = editToBeUndone();
		super.undo();
		edited++;
		Change change = changes.get(step);
		if (change != null) {
			kept = change.before;
		}
		lastSaid = step instanceof ObservationStep ? text("statusUndone", step.getPresentationName()) : null;
		look(); // also without a change of what is observed: the tables can be other ones
		if (change != null) {
			show(step);
		}
	}

	/** See {@link #undo()}. */
	@Override
	public synchronized void redo() {
		UndoableEdit step = editToBeRedone();
		super.redo();
		edited++;
		Change change = changes.get(step);
		if (change != null) {
			kept = change.after;
		}
		lastSaid = step instanceof ObservationStep ? ((ObservationStep) step).said : null;
		look();
		if (change != null) {
			show(step);
		}
	}

	/** Brings the beliefs along, if they show. */
	private void show(UndoableEdit step) {
		if (step instanceof ObservationStep) {
			shown = byNode(kept);
			if (window != null && window.getView() == View.BELIEFS) {
				updates.observeOnly(getObservations());
			}
		}
	}

	/** @return whether it knows the two views, so that {@link #undoWhereMade()} and {@link #redoWhereMade()} work */
	boolean isConnected() {
		return window != null;
	}

	/** @return whether the last step was made in the other view */
	boolean isUndoElsewhere() {
		return super.canUndo() && window != null && viewOf(editToBeUndone()) != window.getView();
	}

	/** @return whether the next step was made in the other view */
	boolean isRedoElsewhere() {
		return super.canRedo() && window != null && viewOf(editToBeRedone()) != window.getView();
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
		if (step == null) {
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
		return tip("undoStep", super.canUndo() ? editToBeUndone() : null);
	}

	/** @return the tooltip of <i>Redo</i>, see {@link #getUndoTip()} */
	String getRedoTip() {
		return tip("redoStep", super.canRedo() ? editToBeRedone() : null);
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
}
