package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.geom.Point2D;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import javax.swing.JPanel;
import javax.swing.JViewport;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.util.UIScale;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.EnteredEvidence;
import unbbayes.controller.Observation;
import unbbayes.controller.SENController;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.NodeBeliefs;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.actions.NumericNodes;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The cards of <i>Beliefs</i> in the network window of Core 5.0 (#2989), beside the panel of the selected node. It connects the
 * canvas with {@link BeliefUpdates}, which calculates, and with {@link ViewSteps}, which keeps the steps and what is observed.
 * <p>
 * It stands in {@link PNCompilationPane}, in the place of today's canvas. The network's nodes keep their positions: the cards have
 * places of their own. Where {@link #fits()} says no, the window shows the compiled network as today.
 * <p>
 * <b>Evidence that comes another way,</b> as from the file, the tree, the Assistant or a plug-in, is entered into the nodes by
 * whoever has it. {@link #lookLater()} then finds it there, and it becomes a step like any other.
 */
final class NetworkBeliefs extends JPanel implements ViewSteps.Window, BeliefUpdates.Window {

	private static final long serialVersionUID = 1L;

	private static final int PANEL_WIDTH = 284;
	/** Two numbers of uncertain evidence that differ by less are the same: the engine keeps them as rounded weights. */
	private static final float SAME = 1e-5f;

	private final transient NetworkWindow window;
	private final transient ResourceBundle words;
	private final transient ViewSteps steps;
	private final transient BeliefUpdates updates;
	private final transient Shown shown = new Shown();
	private final transient List<Runnable> listeners = new ArrayList<Runnable>();
	private final BeliefCanvas canvas;
	private final SidePanel panel;
	private final NodeBars bars;

	/** Whether <i>Beliefs</i> shows, with the cards. */
	private boolean open;
	/** Which compilation of the network the window shows, see {@link SENController#getCompilations()}. */
	private int compilation = -1;
	/** Whether the whole network was brought into view once. After that, the zoom is the user's. */
	private boolean fitted;
	/** Whether this class itself brings the tree up to date. */
	private boolean own;
	private boolean waiting;

	/** @return the cards for this window, or null if it always shows the compiled network as today: a plug-in's own window does */
	static NetworkBeliefs of(NetworkWindow window, ResourceBundle words) {
		return WindowStyle.current() == WindowStyle.NEW && window.getClass() == NetworkWindow.class && window.getGraphPane() != null
				&& window.getController().getSENController() != null ? new NetworkBeliefs(window, words) : null;
	}

	private NetworkBeliefs(NetworkWindow window, ResourceBundle words) {
		super(new BorderLayout());
		this.window = window;
		this.words = words;
		steps = (ViewSteps) window.getGraphPane().getUndoManager();
		updates = new BeliefUpdates(window.getSingleEntityNetwork(), () -> window.getController().getInferenceAlgorithm(),
				steps.listenFor(this));
		steps.connect(this, updates);

		canvas = new BeliefCanvas(shown, window.getPercentText(), words);
		canvas.setName("beliefCards");
		canvas.getAccessibleContext().setAccessibleName(words.getString("viewBeliefs"));
		canvas.setFitWithoutScrollBars(true);
		BeliefCanvas.Observer observer = new BeliefCanvas.ExcludingObserver() {
			@Override
			public void stateClicked(Node node, int state) {
				toggle(node, Observation.is(state));
			}

			@Override
			public void stateExcluded(Node node, int state) {
				toggle(node, Observation.isNot(state));
			}
		};
		canvas.setObserver(observer);
		JViewport viewport = new JViewport();
		viewport.setView(canvas);
		CanvasScrollPane scroll = new CanvasScrollPane(viewport, new ZoomBox(canvas));
		scroll.getHorizontalScrollBar().setUnitIncrement(16);
		scroll.getVerticalScrollBar().setUnitIncrement(16);
		add(scroll, BorderLayout.CENTER);

		bars = new NodeBars(shown, window.getPercentText(), words);
		bars.setName("beliefBars");
		bars.setObserver(observer);
		panel = new SidePanel(words);
		panel.setPreferredSize(new Dimension(UIScale.scale(PANEL_WIDTH), 0));
		panel.setContent(bars);
		panel.setVisible(false);
		panel.addCloseListener(e -> {
			canvas.setSelectedNode(null);
			showPanel();
			canvas.requestFocusInWindow(); // the keyboard was in the panel
		});
		add(panel, BorderLayout.EAST);
		canvas.addChangeListener(e -> showPanel());
		window.addPropertyChangeListener(NetworkWindow.PERCENT_TEXT, e -> {
			canvas.setPercentText(window.getPercentText());
			bars.setPercentText(window.getPercentText());
		});
	}

	BeliefCanvas getCanvas() {
		return canvas;
	}

	SidePanel getPanel() {
		return panel;
	}

	NodeBars getBars() {
		return bars;
	}

	BeliefUpdates getUpdates() {
		return updates;
	}

	ViewSteps getSteps() {
		return steps;
	}

	/** @return whether <i>Beliefs</i> shows, with the cards */
	boolean isOpen() {
		return open;
	}

	/** @param listener is told when the beliefs or the observations have changed */
	void addListener(Runnable listener) {
		listeners.add(listener);
	}

	// ---- which networks have cards

	/**
	 * @return whether the cards can show the compiled network: its nodes are chances with states, and Core's junction tree calculated
	 *         this whole network. Decisions, numbers and the other algorithms have parts of the design that come later, and a section of
	 *         an MSBN is calculated together with the others.
	 */
	boolean fits() {
		SingleEntityNetwork network = window.getSingleEntityNetwork();
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		if (network.getClass() != ProbabilisticNetwork.class || algorithm == null || algorithm.getClass() != JunctionTreeAlgorithm.class
				|| algorithm.takesNewProbabilities() || ((JunctionTreeAlgorithm) algorithm).getNet() != network
				|| ((ProbabilisticNetwork) network).getJunctionTree() == null) {
			return false;
		}
		for (Node node : getNodes()) {
			if (node.getClass() != ProbabilisticNode.class || NumericNodes.isNumber(node)) {
				return false;
			}
		}
		return readEvidence() != null;
	}

	/** @return the user's nodes, without those that the algorithm added for uncertain evidence */
	private List<Node> getNodes() {
		return window.getController().getSENController().getOwnNodes();
	}

	/** @return the evidence in the nodes; null if there is some that no card can show, such as numbers that depend on another node */
	private Map<TreeVariable, Observation> readEvidence() {
		EnteredEvidence evidence = window.getController().getSENController().getEvidence();
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>();
		for (Node node : evidence.getNodes()) {
			Observation state = evidence.getState(node);
			float[] uncertain = evidence.getUncertain(node);
			Observation given = updates.getCounted().get(node);
			if (state != null && uncertain != null && given != null && isSame(given.getLikelihood(), uncertain)) {
				uncertain = null; // the state is new, and takes its place
			}
			if (!(node instanceof TreeVariable) || (state == null) == (uncertain == null) || !evidence.getConditions(node).isEmpty()) {
				return null;
			}
			all.put((TreeVariable) node, state != null ? state
					: given != null && isSame(given.getLikelihood(), uncertain) ? given : Observation.uncertain(uncertain));
		}
		return all;
	}

	/** @return whether these weights say the same: only their proportions count */
	private static boolean isSame(float[] some, float[] others) {
		if (some == null || some.length != others.length) {
			return false;
		}
		float most = 0, othersMost = 0;
		for (int i = 0; i < some.length; i++) {
			most = Math.max(most, some[i]);
			othersMost = Math.max(othersMost, others[i]);
		}
		for (int i = 0; i < some.length; i++) {
			if (Math.abs(some[i] / most - others[i] / othersMost) > SAME) {
				return false;
			}
		}
		return true;
	}

	// ---- opening and closing

	/**
	 * Shows the compiled network, with what is observed. The window calls it when no compilation runs any more.
	 * @param fromNodes whether only the evidence in the nodes counts. Otherwise what was observed before stays, if they have none
	 */
	void open(boolean fromNodes) {
		SENController evidence = window.getController().getSENController();
		Map<TreeVariable, Observation> there = readEvidence();
		String status = window.getStatus().getText();
		if (!there.isEmpty()) { // the beliefs without it come first, to compare with
			window.getController().getInferenceAlgorithm().reset();
		}
		open = true;
		compilation = evidence.getCompilations();
		shown.forget();
		canvas.setNodes(getNodes(), Node::getParentNodes, NetworkBeliefs::middle);
		canvas.setSelectedNode(canvas.getSelectedNode());
		updates.compiled(evidence.getCompilationMillis(), steps.getObservations());
		if (fromNodes || !there.isEmpty()) {
			observeOnly(there);
		}
		updates.update(); // what was observed before Beliefs opened counts, also if the next observations wait
		Map<String, KeptObservation> dropped = steps.takeDropped();
		if (!dropped.isEmpty()) {
			say(MessageFormat.format(words.getString("observationsDropped"), String.join(", ", dropped.keySet())));
		} else if (!there.isEmpty()) {
			say(status); // it says how many findings the file had
		}
		if (!fitted) {
			fitted = true;
			SwingUtilities.invokeLater(() -> canvas.zoomToFit(1)); // when it has its size
		}
	}

	/** <i>Model</i> or today's compiled network shows instead. What is observed is kept. */
	void close() {
		open = false;
		compilation = window.getController().getSENController().getCompilations();
	}

	private static Point2D middle(Node node) {
		return new Point2D.Double(node.getPosition().getX() + node.getWidth() / 2.0, node.getPosition().getY() + node.getHeight() / 2.0);
	}

	/** Something else may have changed the evidence in the nodes, or compiled the network again. Looks once it is done. */
	void lookLater() {
		if (own || waiting) {
			return;
		}
		waiting = true;
		SwingUtilities.invokeLater(() -> {
			waiting = false;
			look();
		});
	}

	private void look() {
		if (!window.isCompiled() || window.isCompiling()) {
			return; // it looks again when the update ends, or when Beliefs opens
		}
		boolean fits = fits();
		if (open != fits || compilation != window.getController().getSENController().getCompilations()) {
			window.showCompiledNetwork(true);
		} else if (open) {
			takeOver(withChanges(readEvidence()));
		}
	}

	/** @return what is observed here, with what somebody else changed in the nodes since the last update; the rest may still wait for one */
	private Map<TreeVariable, Observation> withChanges(Map<TreeVariable, Observation> there) {
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>(updates.getObservations());
		Map<TreeVariable, Observation> counted = updates.getCounted();
		for (TreeVariable node : counted.keySet()) {
			if (!there.containsKey(node)) {
				all.remove(node);
			}
		}
		there.forEach((node, observation) -> {
			if (!observation.equals(counted.get(node))) {
				all.remove(node); // a new one comes last
				all.put(node, observation);
			}
		});
		return all;
	}

	/** What somebody else entered into the nodes becomes an observation like any other, and the nodes hold only what is counted. */
	private void takeOver(Map<TreeVariable, Observation> observations) {
		boolean found = updates.enterCountedAgain();
		if (!observeOnly(observations) && found && !updates.isRunning()) {
			beliefsChanged(); // it was observed already, but the tree shows what it entered
		}
	}

	/** @return false if nothing happened */
	private boolean observeOnly(Map<TreeVariable, Observation> observations) {
		if (updates.isRunning()) {
			return false; // the update enters what is observed here
		}
		return steps.observeOnly(observations);
	}

	// ---- what the user does

	/** A click on what is observed takes it back; any other one takes its place. */
	private void toggle(Node node, Observation observation) {
		steps.observe((TreeVariable) node, observation.equals(updates.getObservations().get(node)) ? null : observation);
	}

	/** <i>Clear evidence</i>. */
	void clear() {
		steps.clear();
	}

	/** Takes back what was observed about the selected node, if there is something. */
	void takeBackSelected() {
		Node node = canvas.getSelectedNode();
		if (node != null) {
			steps.observe((TreeVariable) node, null);
		}
	}

	private void showPanel() {
		Node node = canvas.getSelectedNode();
		bars.setNode(node);
		if (node != null) {
			panel.setTitle(null, shown.getName(node));
		}
		if (panel.isVisible() != (node != null)) {
			panel.setVisible(node != null);
			revalidate();
		}
	}

	// ---- for the steps

	@Override
	public ViewSteps.View getView() {
		return open ? ViewSteps.View.BELIEFS : ViewSteps.View.MODEL;
	}

	@Override
	public void show(ViewSteps.View view) {
		if (view == ViewSteps.View.MODEL) {
			window.changeToPNEditionPane();
		} else {
			window.getNetWindowEdition().getBtnCompile().doClick(0);
		}
	}

	@Override
	public void select(List<Node> nodes) {
		GraphPane model = window.getGraphPane();
		window.getController().unselectAll();
		for (Node node : nodes) {
			model.selectNode(node);
		}
		if (!nodes.isEmpty()) {
			model.bringIntoView(nodes.get(0));
		}
	}

	// ---- for the updates

	@Override
	public void setClosedToInput(boolean closed) {
		window.setUpdating(closed);
	}

	@Override
	public void showWait(BeliefUpdates.Wait wait) {
		// the window has the wait cursor; the words come with a later part of #2989
	}

	@Override
	public void beliefsChanged() {
		if (!open) {
			return;
		}
		shown.read();
		canvas.beliefsChanged();
		showPanel();
		own = true;
		try {
			window.getEvidenceTree().updateTree(false);
		} finally {
			own = false;
		}
		for (Runnable listener : listeners) {
			listener.run();
		}
		if (updates.isOutOfDate()) {
			say(words.getString("beliefsNotCounted"));
		}
	}

	@Override
	public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
		String name = shown.getName(node), what;
		if (observation.getLikelihood() != null) {
			what = MessageFormat.format(words.getString("refusedUncertain"), name);
		} else {
			what = MessageFormat.format(words.getString(observation.isNot() ? "refusedStateNot" : "refusedState"), name,
					node.getStateAt(observation.getState()));
		}
		say(MessageFormat.format(words.getString(why.isTooImprobable() ? "refusedTooUnlikely" : "refusedImpossible"), what));
	}

	@Override
	public void failed(Throwable why) {
		window.getController().getSENController().getErrorReporter().showError(words.getString("statusError"),
				why.getMessage() == null ? why.toString() : why.getMessage());
	}

	/** Later, because the algorithm also writes to the status line when it ends, on this thread but later (#2988). */
	private void say(String text) {
		SwingUtilities.invokeLater(() -> window.setStatus(text));
	}

	// ---- what the cards show

	/** The beliefs as of the last update. */
	private final class Shown implements NodeBeliefs {
		private final Map<Node, float[]> beliefs = new IdentityHashMap<Node, float[]>();
		/** The order of the states while nothing was observed about the node, so that a second click finds the state of the first one. */
		private final Map<Node, List<Integer>> rankings = new IdentityHashMap<Node, List<Integer>>();
		private Map<TreeVariable, Observation> observations = Collections.emptyMap();

		private void forget() {
			beliefs.clear();
			rankings.clear();
			observations = Collections.emptyMap();
		}

		private void read() {
			observations = updates.getObservations();
			for (Node node : getNodes()) {
				TreeVariable variable = (TreeVariable) node;
				beliefs.put(node, updates.getBeliefs(variable));
				if (!observations.containsKey(variable) && updates.isCounted(variable)) {
					rankings.put(node, rank(beliefs.get(node)));
				} else if (!rankings.containsKey(node)) { // observed since it was compiled
					rankings.put(node, rank(updates.getBeliefsBeforeEvidence(variable)));
				}
			}
		}

		private List<Integer> rank(float[] numbers) {
			return NodeBeliefs.rank(getStates(numbers.length), state -> numbers[state]);
		}

		private List<Integer> getStates(int count) {
			List<Integer> states = new ArrayList<Integer>();
			for (int i = 0; i < count; i++) {
				states.add(i);
			}
			return states;
		}

		@Override
		public String getName(Node node) {
			return NamesPreference.isFull() ? NamesPreference.fullNameOf(node) : node.getName();
		}

		@Override
		public List<Integer> getStates(Node node) {
			return getStates(node.getStatesSize());
		}

		/** An observed state comes among the first ones, also if it was unlikely, so that the card has a row for it. */
		@Override
		public List<Integer> getRanking(Node node, int rows) {
			List<Integer> ranking = rankings.get(node);
			if (ranking == null) {
				return NodeBeliefs.super.getRanking(node, rows);
			}
			Observation observation = observations.get(node);
			int state = observation == null ? -1 : observation.getState();
			if (ranking.indexOf(state) < rows) {
				return ranking;
			}
			List<Integer> changed = new ArrayList<Integer>(ranking);
			changed.remove((Integer) state);
			changed.add(rows - 1, state);
			return changed;
		}

		@Override
		public double getBelief(Node node, int state) {
			float[] all = beliefs.get(node);
			return all == null ? Double.NaN : all[state];
		}

		/** Green means observed <i>and counted</i>. */
		@Override
		public boolean isObserved(Node node, int state) {
			return Observation.is(state).equals(observations.get(node)) && updates.isCounted((TreeVariable) node);
		}

		@Override
		public boolean isUncertain(Node node) {
			Observation observation = observations.get(node);
			return observation != null && observation.getLikelihood() != null && updates.isCounted((TreeVariable) node);
		}
	}
}
