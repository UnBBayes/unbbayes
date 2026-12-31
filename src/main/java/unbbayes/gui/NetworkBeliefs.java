package unbbayes.gui;

import javax.swing.Action;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.beans.PropertyVetoException;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.text.MessageFormat;
import java.util.HashSet;
import java.util.stream.Stream;
import java.util.stream.IntStream;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JDialog;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JComponent;
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.EnteredEvidence;
import unbbayes.controller.Observation;
import unbbayes.controller.SENController;
import unbbayes.controller.WindowAnswer;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.NodeBeliefs;
import unbbayes.gui.util.Shortcuts;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.Node;
import unbbayes.prs.id.DecisionOrder;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.MissingUtilities;
import unbbayes.prs.id.BestPlan;
import unbbayes.draw.ChoiceRows;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TableTooLargeException;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.actions.NumberAnswer;
import unbbayes.actions.NumericNodes;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;
import unbbayes.util.ResourceController;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.StatusNotice;

/**
 * <i>Beliefs</i> in the network window of Core 5.0 (#2989): the cards between the list of the nodes and the panel of the selected one. It connects the
 * canvas with {@link BeliefUpdates}, which calculates, and with {@link ViewSteps}, which keeps the steps and what is observed.
 * <p>
 * It stands in {@link PNCompilationPane}, in the place of today's tree and canvas. The network's nodes keep their positions: the cards have
 * places of their own. Where {@link #fits()} says no, the window shows the compiled network as today.
 * <p>
 * <b>Evidence that comes another way,</b> as from the file, the tree, the Assistant or a plug-in, is entered into the nodes by
 * whoever has it. {@link #lookLater()} then finds it there, and it becomes a step like any other.
 */
final class NetworkBeliefs extends JPanel implements ViewSteps.Window, BeliefUpdates.Window {

	private static final Logger LOG = Logger.getLogger(NetworkBeliefs.class.getName());

	private static final long serialVersionUID = 1L;

	private final transient NetworkWindow window;
	private final transient ResourceBundle words;
	private final transient ViewSteps steps;
	private final transient BeliefUpdates updates;
	private final transient Shown shown = new Shown();
	private final transient List<Runnable> listeners = new ArrayList<Runnable>();
	private final BeliefCanvas canvas;
	private final SidePanel panel;
	private final BeliefDetails details;
	private final BeliefsList list;
	private final EditorColumns columns;
	private final UpdateLine updateLine;
	/** The line above the canvas that says why an observation wasn't added. */
	private final UpdateLine refusal;
	/** How many of the left out observations are named. */
	private static final int NAMED = 5;
	/** What was left out since this was last said: each as it is named, and the sentence for it alone. */
	private final List<LeftOut> leftOut = new ArrayList<>();
	/** The selection when the line came: another one takes it away. */
	private List<Node> selectedAtRefusal;

	/** Whether <i>Beliefs</i> shows, with the cards. */
	private boolean open;
	private final transient NumberEvidence numbers = new NumberEvidence();
	/** Which compilation of the network the window shows, see {@link SENController#getCompilations()}. */
	private int compilation = -1;
	/** Whether the whole network was brought into view once. After that, the zoom is the user's. */
	private boolean fitted;
	/** Whether this class itself brings the tree up to date. */
	private boolean own;
	private boolean waiting;
	/** Whether the user was told that a move is only for this view. It is said once for each network. */
	private boolean moveExplained;
	/** Whether the algorithm of the last time took new probabilities for uncertain evidence, and not likelihoods. */
	private boolean newProbabilities;
	/** What the status line says about the first move, and what it said before; null when it doesn't. */
	private String notice, beforeNotice;
	/** What the status line will say in a moment; null for nothing new. */
	private String toSay;
	/** How often {@link #say} was called. */
	private int saidTimes;
	/** Whether an observation was refused since {@link #open} began. */
	private boolean refusedNow;
	/** What the tooltip says about {@link #toSay}; may be null. */
	private String toExplain;
	private transient List<Node> selectedAtNotice;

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
				steps.listenFor(this), window.getController().getSENController().getAnswer());
		steps.connect(this, updates);

		canvas = new BeliefCanvas(shown, window.getPercentText(), words) {
			private static final long serialVersionUID = 1L;

			/** View › Names has changed, and with it the names of the nodes. */
			@Override
			public void fitBoxesToNames() {
				super.fitBoxesToNames();
				if (columns != null && open) {
					setPercentText(window.getPercentText()); // it measures the cards again
					refresh();
				}
			}
		};
		canvas.setName("beliefCards");
		canvas.getAccessibleContext().setAccessibleName(words.getString("viewBeliefs"));
		canvas.setFitWithoutScrollBars(true);
		BeliefCanvas.ExcludingObserver observer = new BeliefCanvas.ExcludingObserver() {
			@Override
			public void stateClicked(Node node, int state) {
				toggle(node, Observation.is(state));
			}

			@Override
			public void stateExcluded(Node node, int state) {
				toggleNot(node, state);
			}
		};
		canvas.setObserver(observer);
		canvas.setMenu(this::openMenu);
		canvas.setShapeText(this::getShapeText);
		canvas.setMoveListener(this::cardMoved);
		canvas.setClickListener(this::openPanel);
		JViewport viewport = new JViewport();
		viewport.setView(canvas);
		CanvasScrollPane scroll = new CanvasScrollPane(viewport, new ZoomBox(canvas));
		scroll.setBorder(BorderFactory.createEmptyBorder()); // the columns have a line between them
		scroll.getHorizontalScrollBar().setUnitIncrement(16);
		scroll.getVerticalScrollBar().setUnitIncrement(16);

		details = new BeliefDetails(this, shown, observer, this::openMenu, words);
		panel = new SidePanel(words);
		panel.setContent(details);
		list = new BeliefsList(this, shown, observer, this::openMenu, words);
		updateLine = new UpdateLine(words, () -> {
			if (updates.isNetworkChanging()) {
				updateHere();
			} else {
				updates.update();
			}
		}, this::updateCopy);
		refusal = UpdateLine.closable(words, () -> { }, () -> {
			hideRefusal();
			canvas.requestFocusInWindow(); // the keyboard was on the line
		});
		refusal.setNames("beliefsRefusal");
		scroll.setKeys(KeysLine.beliefs(canvas, words), canvas::getSelectedBox);
		JComponent middle = refusal.above(updateLine.above(scroll));
		middle.putClientProperty(PartKeys.FIRST, canvas);
		columns = new EditorColumns(list, middle, panel, words);
		panel.addCloseListener(e -> {
			canvas.setSelectedNode(null);
			showSelected();
			canvas.requestFocusInWindow(); // the keyboard was in the panel
		});
		list.getNodeList().setWhenDone(() -> {
			if (columns.isListFolded()) { // it lies over the canvas, where it may cover the card
				columns.setListOpen(false);
				canvas.requestFocusInWindow(); // the keyboard was in the list
			}
		});
		add(columns, BorderLayout.CENTER);
		canvas.addChangeListener(e -> selected());
		window.getGraphPane().setFilterListener((nodes, links) -> {
			canvas.setShownOnly(nodes, links.stream().map(link -> new Node[] {link.getOriginNode(), link.getDestinationNode()})
					.collect(Collectors.toList()));
			if (open) {
				showSelected();
			}
		});
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(Shortcuts.menuKey(KeyEvent.VK_F), "findNode");
		getActionMap().put("findNode", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				columns.setListOpen(true);
				list.getNodeList().focusFilter();
			}
		});
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(Shortcuts.menuKey(KeyEvent.VK_L), "filter"); // in Model the canvas listens for it
		getActionMap().put("filter", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public void actionPerformed(ActionEvent e) {
				showFilter();
			}
		});
		getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "hideNotice");
		getActionMap().put("hideNotice", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return notice != null || refusal.isVisible(); // otherwise the key is free for something else
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				hideRefusal();
				hideNotice();
			}
		});
		// in the panel, Esc takes the line first: these are nearer to the keyboard than the panel's own Esc, which closes it
		details.getInputMap(WHEN_ANCESTOR_OF_FOCUSED_COMPONENT).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "hideRefusal");
		details.getActionMap().put("hideRefusal", new AbstractAction() {
			private static final long serialVersionUID = 1L;

			@Override
			public boolean isEnabled() {
				return refusal.isVisible();
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				hideRefusal();
			}
		});
		window.addPropertyChangeListener(NetworkWindow.PERCENT_TEXT, e -> {
			canvas.setPercentText(window.getPercentText());
			details.setPercentText(window.getPercentText());
			list.getNodeList().setPercentText(window.getPercentText());
			if (open) {
				refresh();
			}
		});
	}

	/** @return how often something was said in the status line, to tell whether a step said something */
	int getSaidTimes() {
		return saidTimes;
	}

	BeliefCanvas getCanvas() {
		return canvas;
	}

	SidePanel getPanel() {
		return panel;
	}

	NodeBars getBars() {
		return details.getBars();
	}

	BeliefDetails getDetails() {
		return details;
	}

	BeliefsList getList() {
		return list;
	}

	EditorColumns getColumns() {
		return columns;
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
	 * @return whether the cards can show the compiled network: its nodes are chances, decisions and utilities, and the algorithm calculated this
	 *         whole network. Numbers need the junction tree of the core (#4031). A part of the design that comes later has uncertain evidence as new
	 *         probabilities, unless an update changes the network: then it only waits here. A section of an MSBN is calculated together with the others, and a plug-in with a panel of its own keeps it,
	 *         as the strengths of arcs keep the view that draws them. A number that follows a decision waits too: its card can't say yet that the decision is open. The most and the least probable
	 *         explanation keep it too.
	 */
	boolean fits() {
		SingleEntityNetwork network = window.getSingleEntityNetwork();
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		if (network.getClass() != ProbabilisticNetwork.class || algorithm == null || algorithm.getNetwork() != network
				|| algorithm.takesNewProbabilities() && !algorithm.propagationChangesNetwork()
				|| algorithm instanceof IEdgeStrengthAlgorithm // it draws its result on the arcs of today's view
				|| isExplanation(algorithm) // its numbers are no probabilities, see ExplanationLine
				|| algorithm.getClass() != JunctionTreeAlgorithm.class && isInPlugInPanel()) { // it may still be there from before
			return false;
		}
		if (algorithm instanceof JunctionTreeAlgorithm && (((JunctionTreeAlgorithm) algorithm).getNet() != network
				|| ((ProbabilisticNetwork) network).getJunctionTree() == null)) {
			return false;
		}
		for (Node node : getNodes()) {
			if (node.getClass() != ProbabilisticNode.class && (node.getClass() != DecisionNode.class && node.getClass() != UtilityNode.class
					|| algorithm.getClass() != JunctionTreeAlgorithm.class) || NumericNodes.isNumber(node) && (algorithm.getClass() != JunctionTreeAlgorithm.class || followsDecision(node, new HashSet<Node>()))) {
				return false;
			}
		}
		return readEvidence() != null;
	}

	/** @return whether the algorithm looks for an explanation: 100% then marks states */
	static boolean isExplanation(IInferenceAlgorithm algorithm) {
		return algorithm instanceof JunctionTreeAlgorithm && !((JunctionTreeAlgorithm) algorithm).isAlgorithmWithNormalization()
				&& !algorithm.propagationChangesNetwork(); // absorption is built on the explanation algorithm, and gives probabilities
	}

	/** @return whether a plug-in has put the view of the compiled network into a panel of its own, as LPE does with its tabs */
	private boolean isInPlugInPanel() {
		Container in = window.getNetWindowCompilation() == null ? null : window.getNetWindowCompilation().getParent();
		return in != null && in != window.getContentPane();
	}

	/** @return the user's nodes, without those that the algorithm added for uncertain evidence */
	List<Node> getNodes() {
		return window.getController().getSENController().getOwnNodes();
	}

	/** @return the evidence in the nodes; null if there is some that no card can show, such as uncertain evidence that depends on another node */
	private Map<TreeVariable, Observation> readEvidence() {
		EnteredEvidence evidence = window.getController().getSENController().getEvidence();
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>();
		for (Node node : evidence.getNodes()) {
			Observation state = evidence.getState(node);
			float[] uncertain = evidence.getUncertain(node);
			if (NumericNodes.isNumber(node)) {
				NumericFinding number = evidence.getNumbers().get(node);
				if (number == null || state != null || uncertain != null) {
					return null; // one of its calculation steps, which nothing here shows
				}
				all.put((TreeVariable) node, Observation.ofNumber(number));
				continue;
			}
			Observation given = updates.getCounted().get(node);
			if (state != null && uncertain != null && given != null && given.hasProportionsOf(uncertain)) {
				uncertain = null; // the state is new, and takes its place
			}
			if (!(node instanceof TreeVariable) || (state == null) == (uncertain == null) || !evidence.getConditions(node).isEmpty()) {
				return null;
			}
			all.put((TreeVariable) node, state != null ? state
					: given != null && given.hasProportionsOf(uncertain) ? given
					: takesNewProbabilities() ? Observation.uncertain(uncertain) : Observation.ofWeights(uncertain));
		}
		return all;
	}

	private boolean takesNewProbabilities() {
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		return algorithm != null && algorithm.takesNewProbabilities();
	}

	// ---- opening and closing

	/**
	 * Shows the compiled network, with what is observed. The window calls it when no compilation runs any more.
	 * @param fromNodes whether only the evidence in the nodes counts. Otherwise what was observed before stays, if they have none
	 */
	void open(boolean fromNodes) {
		window.getGraphPane().closeFilter(); // that of Model (#4580)
		SENController evidence = window.getController().getSENController();
		Map<TreeVariable, Observation> there = readEvidence();
		String status = window.getStatus().getText();
		int fromFile = evidence.getFileFindingsInStatus();
		boolean changing = updates.isNetworkChanging(), numbersGone = newProbabilities != takesNewProbabilities() && steps.forgetNumbers();
		newProbabilities = takesNewProbabilities();
		if (changing) {
			evidence.takeWaitingEvidenceOut(); // it only waits, and the cards show the beliefs without it
		}
		open = true;
		compilation = evidence.getCompilations();
		shown.forget();
		canvas.setNodes(getNodes(), Node::getParentNodes, NetworkBeliefs::middle);
		canvas.setSelectedNodes(canvas.getSelectedNodes());
		// with evidence there, the update below first calculates the beliefs without it, to compare with
		refusedNow = false;
		updates.compiled(evidence.getCompilationMillis(), steps.getObservations(), !there.isEmpty() && !changing);
		if (fromNodes || !there.isEmpty()) {
			observeOnly(there);
		}
		updates.update(); // what was observed before Beliefs opened counts, also if the next observations wait
		boolean nothingLeftOut = leftOut.isEmpty();
		sayLeftOut(); // now, so that what is said below stays in the status line
		Map<String, KeptObservation> dropped = steps.takeDropped();
		if (!dropped.isEmpty()) {
			say(MessageFormat.format(words.getString("observationsDropped"), String.join(", ", dropped.keySet())));
		} else if (!refusedNow && !there.isEmpty() && (updates.isRunning() || window.getController().getInferenceAlgorithm().getStatusNotice() == null)) {
			if (fromFile > 0) { // in the words of this window, not those of Compile (#2992)
				List<String> parts = new ArrayList<String>();
				parts.add(MessageFormat.format(words.getString("observationsFromFile"), fromFile));
				parts.add(calculatedBy(window.getController().getInferenceAlgorithm(), evidence.getCompilationMillis() / 1e3));
				parts.addAll(evidence.getSignTexts());
				say(String.join(" \u00b7 ", parts));
			} else {
				say(status); // it says what happened to the findings of the file
			}
		}
		if (numbersGone) {
			say(words.getString("uncertainTakenBack"));
		} else if (nothingLeftOut && there.isEmpty() && dropped.isEmpty() && !refusedNow && !updates.isRunning()
				&& steps.getLastSaid() == null /* an undone step was said already */
				&& window.getController().getInferenceAlgorithm().getStatusNotice() == null) {
			// after Compile there is no step to name: only how it was calculated, not "Total Time" (#2992)
			List<String> parts = new ArrayList<String>();
			parts.add(calculatedBy(window.getController().getInferenceAlgorithm(), evidence.getCompilationMillis() / 1e3));
			parts.addAll(window.getController().getSENController().getSignTexts());
			say(String.join(" \u00b7 ", parts));
		}
		if (!fitted) {
			fitted = true;
			// the first time Beliefs has no selected card of its own: the node that is selected in Model counts
			Node inModel = window.getController().getSelectedNode();
			SwingUtilities.invokeLater(() -> canvas.zoomToOpen(() -> canvas.boxOf(inModel))); // when it has its size
		}
	}

	/** <i>Model</i> or today's compiled network shows instead. What is observed is kept. */
	void close() {
		open = false;
		// Model can change the states of a node: numbers of the compiled network must not be read for it (#4703)
		shown.forget();
		window.getGraphPane().closeFilter();
		canvas.setShownOnly(null, Collections.emptyList()); // at once: the filter's window tells it later
		hideNotice();
		hideRefusal();
		steps.forgetLastSaid();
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
		Map<TreeVariable, Observation> held = updates.getHeld();
		for (TreeVariable node : held.keySet()) {
			if (!there.containsKey(node)) {
				all.remove(node);
			}
		}
		there.forEach((node, observation) -> {
			if (!observation.equals(held.get(node)) || node.hasLikelihood() // uncertain evidence that is counted is no longer in its node
					|| updates.isPropagatedAgain(node)) {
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

	/**
	 * <i>Not this state</i>: a node with more than two states can have several. It takes the place of any other observation, and a second time
	 * takes the state back.
	 */
	private void toggleNot(Node node, int state) {
		if (node instanceof DecisionNode) {
			return; // one decides; "not this option" would say which of the others, and the card would show the wrong one
		}
		Observation now = updates.getObservations().get(node);
		Set<Integer> excluded = now == null ? new TreeSet<Integer>() : new TreeSet<Integer>(now.getExcluded());
		if (!excluded.remove(state)) {
			if (node.getStatesSize() <= 2 || takesNewProbabilities()) { // several are entered as numbers, and these would be probabilities
				excluded.clear();
			}
			excluded.add(state);
		}
		steps.observe((TreeVariable) node, excluded.isEmpty() ? null : Observation.isNoneOf(excluded));
	}

	/**
	 * <i>Update here</i>, for an algorithm whose update changes the network for good: once, in the background. Afterwards the evidence is in the
	 * network, and nothing is observed.
	 */
	void updateHere() {
		updateHere(this::notUpdated);
	}

	/**
	 * <i>Update a copy</i>: <i>Open a copy</i> and the update there, in one step. This network stays as it is, and its evidence still waits.
	 * If the update can't be done, no copy stays, and the line above the canvas says why.
	 */
	void updateCopy() {
		if (window.isCompiling() || !updates.isNetworkChanging() || !updates.isOutOfDate() || !hasTabs()) {
			return;
		}
		NetworkWindow copy;
		try {
			copy = window.getUnbbayesFrame().openCopy(window);
		} catch (NetworkCopy.PartsLostException lost) {
			say(MessageFormat.format(words.getString("openCopyNotPossible"), String.join(", ", lost.getParts())));
			return;
		}
		copy.onceCompiled(() -> {
			NetworkBeliefs there = copy.getBeliefs();
			// the algorithm couldn't be made for the copy, or the copy didn't compile, which the program has said why
			if (there == null || !copy.isCompiled() || !there.updates.isNetworkChanging()) {
				closeCopy(copy);
				say(words.getString("updateCopyNotPossible"));
				return;
			}
			there.updateHere(why -> {
				closeCopy(copy);
				say(why);
			});
		});
	}

	/**
	 * Gives a copy of the window what is observed here while it waits for an update that changes the network: it isn't in the network, so
	 * <i>Open a copy</i> wouldn't take it over with the rest.
	 */
	void giveWaitingTo(NetworkWindow copy) {
		if (!open || !updates.isNetworkChanging() || !updates.isOutOfDate()) {
			return;
		}
		Map<String, Observation> waiting = new LinkedHashMap<String, Observation>();
		updates.getObservations().forEach((node, observation) -> waiting.put(node.getName(), observation));
		copy.onceCompiled(() -> {
			NetworkBeliefs there = copy.getBeliefs();
			if (there == null || !copy.isCompiled() || !there.updates.isNetworkChanging()) {
				return;
			}
			Map<TreeVariable, Observation> same = new LinkedHashMap<TreeVariable, Observation>();
			waiting.forEach((name, observation) -> same.put((TreeVariable) copy.getSingleEntityNetwork().getNode(name), observation));
			if (there.updates.observeOnly(same)) {
				there.beliefsChanged();
			}
		});
	}

	private void closeCopy(NetworkWindow copy) {
		copy.dispose(); // without the question about an unsaved copy
		try {
			window.setSelected(true);
		} catch (PropertyVetoException e) {
			Debug.println(getClass(), "The first network couldn't be selected again", e);
		}
	}

	/** Says on this window why an update, here or in a copy, wasn't done. */
	private void say(Exception why) {
		if (why instanceof ImpossibleEvidenceException && !((ImpossibleEvidenceException) why).isTooImprobable()) {
			sayRefused(words.getString("updateImpossible"));
		} else if (why instanceof TableTooLargeException) {
			say(words.getString("updateTooLarge"));
		} else {
			failed(why);
		}
	}

	private void updateHere(Consumer<Exception> notDone) {
		if (window.isCompiling() || !updates.isNetworkChanging() || !updates.isOutOfDate()) {
			return;
		}
		Map<Node, String> before = new LinkedHashMap<Node, String>();
		getNodes().forEach(node -> before.put(node, shown.getName(node)));
		window.getController().getSENController().updateNetwork(updates.getObservations(), why -> {
			if (why != null) {
				notDone.accept(why);
				return;
			}
			steps.networkUpdated();
			Set<Node> still = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
			still.addAll(getNodes());
			before.keySet().removeIf(still::contains);
			window.getController().unselectAll(); // one of them may have been selected in Model
			window.showCompiledNetwork(true);
			say(before.isEmpty() ? words.getString("updateChanged")
					: MessageFormat.format(words.getString(before.size() == 1 ? "updateRemovedOne" : "updateRemoved"), String.join(", ", before.values())));
		});
	}

	/** Nothing was changed, and the evidence still waits. */
	private void notUpdated(Exception why) {
		Debug.println(getClass(), "The network wasn't updated", why);
		updates.enterCountedAgain();
		beliefsChanged();
		say(why);
	}

	/** @return what is the case while the beliefs are from before the last change */
	String getOutOfDateText() {
		return words.getString(updates.getCounted().isEmpty() ? "beliefsNotCounted" : "detailsOld");
	}

	/**
	 * The line above the cards while the beliefs are from before the last change, and the cards faded. For an algorithm whose update changes the
	 * network, it says what the update does.
	 */
	private void showUpdateLine() {
		boolean waits = open && updates.isOutOfDate() && !updates.isRunning(); // while it runs, the wait shows
		// cards that were faded stay so while a slow update runs: their numbers are still the old ones
		canvas.setOutOfDate(waits || open && updates.isRunning() && canvas.isOutOfDate());
		if (!waits && !updates.isOutOfDate() && updateLine.takeUsed()) {
			SwingUtilities.invokeLater(canvas::requestFocusInWindow); // the line goes, and its button with it
		}
		if (waits && !updates.isNetworkChanging()) {
			updateLine.setText(getOutOfDateText(), "", words.getString("updateNow"), true);
		} else if (waits) {
			List<INode> gone = updates.getNodesToBeRemoved();
			updateLine.setText(getOutOfDateText(), gone == null ? words.getString("updateChanges")
					: gone.isEmpty() ? words.getString("updateWrites")
					: gone.size() == 1 ? words.getString("updateRemovesOne") : MessageFormat.format(words.getString("updateRemoves"), gone.size()),
					words.getString("updateHere"), false);
			if (hasTabs()) {
				OpenCopyAction can = newOpenCopy();
				can.refresh();
				updateLine.offerCopy(can.isEnabled() ? null : (String) can.getValue(Action.SHORT_DESCRIPTION));
			}
		}
		updateLine.setVisible(waits && !refusal.isVisible()); // the refusal takes its place
	}

	/** Says above the canvas and in the status line why an observation wasn't added. */
	private void sayRefused(String sentence) {
		refusal.setSentence(sentence, null, null);
		selectedAtRefusal = canvas.getSelectedNodes();
		refusal.setVisible(true);
		showUpdateLine();
		say(sentence);
	}

	private void hideRefusal() {
		if (refusal.isVisible()) {
			refusal.setVisible(false);
			showUpdateLine();
		}
	}

	UpdateLine getUpdateLine() {
		return updateLine;
	}

	/** <i>Clear evidence</i>. */
	void clear() {
		steps.clear();
	}

	private static boolean followsDecision(Node node, Set<Node> seen) {
		return node.getParentNodes().stream().anyMatch(parent -> parent instanceof DecisionNode || seen.add((Node) parent) && followsDecision((Node) parent, seen));
	}

	/** Takes back what was observed about the selected node, if there is something. */
	void takeBackSelected() {
		Node node = canvas.getSelectedNode();
		if (node instanceof TreeVariable) { // a utility has nothing to take back
			steps.observe((TreeVariable) node, null);
		}
	}

	/** What the user says about a node; null takes it back. */
	void observe(TreeVariable node, Observation observation) {
		steps.observe(node, observation);
	}

	/** Asks for uncertain evidence with the dialog of the tree, which a plug-in can replace. */
	void askUncertain(TreeVariable node) {
		JDialog dialog = window.getEvidenceTree().getLikelihoodEvidenceDialogBuilder()
				.buildDialog(window.getSingleEntityNetwork(), node, window.getGraphPane());
		dialog.pack();
		dialog.setLocationRelativeTo(this);
		dialog.setVisible(true);
		window.evidenceEntered();
	}

	/** Goes to the same node in <i>Model</i>. */
	void editInModel(Node node) {
		window.changeToPNEditionPane();
		select(Collections.singletonList(node));
	}

	/** The user has moved a card. The first time, the status line says that the node in <i>Model</i> stays where it is. */
	private void cardMoved() {
		if (moveExplained) {
			return;
		}
		moveExplained = true;
		beforeNotice = window.getStatus().getText();
		notice = words.getString("cardsMoved");
		selectedAtNotice = canvas.getSelectedNodes();
		window.setStatus(notice);
	}

	private void hideNotice() {
		if (notice != null && notice.equals(window.getStatus().getText())) { // something else may have been said since
			window.setStatus(beforeNotice);
		}
		notice = beforeNotice = null;
		selectedAtNotice = null;
	}

	/** <i>Put the cards back</i>. */
	void putCardsBack() {
		canvas.putCardsBack();
		hideNotice();
	}

	/** @return whether there is a place for another network or for the junction tree: a tab of the main window */
	boolean hasTabs() {
		return window.getUnbbayesFrame() != null;
	}

	/** @return whether there is a junction tree, and a place for it. A sampler has none, and the network may still have that of before */
	boolean canShowJunctionTree() {
		return hasTabs() && window.getController().getInferenceAlgorithm() instanceof JunctionTreeAlgorithm;
	}

	/** <i>Show only some nodes&hellip;</i>: today's filter, which the cards follow. */
	void showFilter() {
		window.getGraphPane().new SearchNodeKeyManager().showFilterFromMenu();
	}

	/** @return <i>Open a copy</i> for this window, with what is observed */
	OpenCopyAction newOpenCopy() {
		return new OpenCopyAction(window);
	}

	boolean canPrint() {
		return PrintChoice.canPrint(window);
	}

	/** <i>Print&hellip;</i> or <i>Save as picture&hellip;</i> */
	void print(boolean picture) {
		PrintChoice.ask(SwingUtilities.getWindowAncestor(this), window, picture, words);
	}

	/** <i>Junction tree</i>, in a tab of its own. */
	void showJunctionTree() {
		JunctionTreeOptionPanel.showJunctionTree((JunctionTreeAlgorithm) window.getController().getInferenceAlgorithm(), window);
	}

	/** @return whether the network has options here; a plug-in can hide them */
	boolean hasOptions() {
		return window.getNetWindowEdition().getBtnGlobalOption().isVisible() && OptionsDialog.canOpen(window);
	}

	/** <i>Options&hellip;</i> */
	void showOptions() {
		window.showOptions();
	}

	/** Calculates with another algorithm, or with other settings of this one. The window takes no input until that is done. */
	void setInferenceAlgorithm(IInferenceAlgorithm wanted) {
		Map<TreeVariable, Observation> waiting = new LinkedHashMap<TreeVariable, Observation>(updates.getObservations());
		waiting.entrySet().removeIf(each -> updates.isCounted(each.getKey()));
		window.getController().getSENController().changeInferenceAlgorithm(wanted, waiting);
	}

	/** Selects a node that was chosen beside the canvas, and brings its card into view. */
	void choose(Node node) {
		canvas.setSelectedNode(node);
		canvas.showNode(node);
		selected();
	}

	private void openMenu(Component on, Point at, Node node, int state) {
		if (!updates.isRunning()) {
			JPopupMenu menu = menu(node, state);
			if (menu.getComponentCount() > 0) {
				menu.show(on, at.x, at.y);
			}
		}
	}

	/** @return the menu of a right-click on a state, or on a node's name. @param state -1 for the name */
	JPopupMenu menu(Node node, int state) {
		JPopupMenu menu = new JPopupMenu();
		if (!(node instanceof TreeVariable)) {
			return menu; // a utility: there is nothing to say about it
		}
		boolean decision = node instanceof DecisionNode;
		TreeVariable variable = (TreeVariable) node;
		if (state >= 0) {
			Observation is = Observation.is(state), now = updates.getObservations().get(variable);
			String key = is.equals(now) ? "stateTakeBack" : decision ? "stateDecide" : "stateObserve";
			JMenuItem observe = new JMenuItem(MessageFormat.format(words.getString(key), node.getStateAt(state)));
			observe.setName(key);
			observe.addActionListener(e -> toggle(node, is));
			menu.add(observe);
		}
		if (state >= 0 && !decision) {
			Observation now = updates.getObservations().get(variable);
			JMenuItem not = new JCheckBoxMenuItem(words.getString("stateNot"), now != null && now.getExcluded().contains(state));
			not.setName("stateNot");
			not.addActionListener(e -> toggleNot(node, state));
			menu.add(not);
		}
		if (!shown.isNumber(node) && !decision) {
			ModelHeader.item(menu, "stateUncertain", words, null, () -> askUncertain(variable));
		} else if (updates.getObservations().containsKey(variable)
				&& !(decision && state >= 0 && Observation.is(state).equals(updates.getObservations().get(variable)))) { // said above already
			JMenuItem back = new JMenuItem(MessageFormat.format(words.getString("stateTakeBack"),
					getObservationText(node, updates.getObservations().get(variable))));
			back.setName("stateTakeBack");
			back.addActionListener(e -> observe(variable, null));
			menu.add(back);
		}
		List<Node> selected = canvas.getSelectedNodes();
		if (node.getType() == Node.PROBABILISTIC_NODE_TYPE) {
			List<Node> chance = new ArrayList<Node>();
			for (Node each : selected.contains(node) ? selected : Collections.singletonList(node)) {
				if (each.getType() == Node.PROBABILISTIC_NODE_TYPE) {
					chance.add(each);
				}
			}
			if (menu.getComponentCount() > 0) {
				menu.addSeparator();
			}
			boolean shape = canvas.isShape(node);
			ModelHeader.item(menu, shape ? "cardBars" : "cardShape", words, null, () -> {
				canvas.setShapes(chance, !shape);
				showSelected(); // the panel says other things about a shape
			});
		}
		if (selected.size() > 1 && selected.contains(node)) {
			// with the entry for shapes they are one group
			if (menu.getComponentCount() > 0 && node.getType() != Node.PROBABILISTIC_NODE_TYPE) {
				menu.addSeparator();
			}
			JMenu align = new JMenu(words.getString("cardsAlign")), distribute = new JMenu(words.getString("cardsDistribute"));
			align.setName("cardsAlign");
			distribute.setName("cardsDistribute");
			ModelHeader.item(align.getPopupMenu(), "cardsLeft", words, null, () -> canvas.align(SwingConstants.LEFT));
			ModelHeader.item(align.getPopupMenu(), "cardsRight", words, null, () -> canvas.align(SwingConstants.RIGHT));
			ModelHeader.item(align.getPopupMenu(), "cardsTop", words, null, () -> canvas.align(SwingConstants.TOP));
			ModelHeader.item(align.getPopupMenu(), "cardsBottom", words, null, () -> canvas.align(SwingConstants.BOTTOM));
			ModelHeader.item(distribute.getPopupMenu(), "cardsAcross", words, null, () -> canvas.distribute(true));
			ModelHeader.item(distribute.getPopupMenu(), "cardsDown", words, null, () -> canvas.distribute(false));
			distribute.setEnabled(selected.size() > 2); // with two, there is only one gap
			menu.add(align);
			menu.add(distribute);
		}
		return menu;
	}

	/** @return what stands under the name of a node's shape: its states, or what was observed, as in <i>Model</i> */
	String getShapeText(Node node) {
		boolean marked = shown.isObserved(node) || shown.isRuledOut(node) || shown.isUncertain(node);
		Observation observation = updates.getObservations().get(node);
		if (marked && observation != null) {
			return getObservationText(node, observation);
		}
		if (marked && shown.isObserved(node) && !shown.isNumber(node)) {
			return node.getStateAt(shown.getMostLikely(node)); // taken back, and not counted yet
		}
		List<String> lines = ModelNodeLines.of(node);
		for (String line : lines) { // as in Model: the names, or their number where they would be cut
			if (canvas.fitsShape(node, line)) {
				return line;
			}
		}
		return lines.isEmpty() ? "" : lines.get(lines.size() - 1);
	}

	/** The user selected a node, or none. In a narrow window the panel waits for the button <i>Details</i>, because it would cover the canvas. */
	private void selected() {
		if (!canvas.getSelectedNodes().equals(selectedAtNotice)) {
			hideNotice();
		}
		if (!canvas.getSelectedNodes().equals(selectedAtRefusal)) {
			hideRefusal();
		}
		if (!canvas.isPressed()) { // otherwise it opens with a click: a drag leaves the panel as it is, so that the canvas keeps its width
			openPanel();
		}
		showSelected();
	}

	private void openPanel() {
		if (!canvas.getSelectedNodes().isEmpty() && !columns.isPanelFolded()) {
			columns.setPanelOpen(true);
		}
	}

	private void showSelected() {
		Node node = canvas.getSelectedNode();
		List<Node> several = canvas.getSelectedNodes();
		if (several.size() > 1) {
			details.setNodes(several);
			panel.getSectionBox().show(window.getPanelSection(), null, true);
			panel.setTitle(null, canvas.getSelectionText());
			list.setSelectedNode(null);
			return;
		}
		details.setNode(node);
		panel.getSectionBox().show(window.getPanelSection(), node, false);
		if (node != null) {
			panel.setTitle(NodeShape.of(node), shown.getName(node));
		} else {
			panel.setTitle(null, window.getSingleEntityNetwork().getName());
		}
		list.setSelectedNode(node);
	}

	/** Asks the window's {@link PanelSection} again, after {@link NetworkWindow#setPanelSection}. */
	void panelSectionChanged() {
		panel.getSectionBox().forget();
		if (open) {
			showSelected();
		}
	}

	// ---- texts

	PercentText getPercentText() {
		return window.getPercentText();
	}

	/** @return the most likely state and its number, as <i>yes 70.2%</i>, or for a number its average or what was observed */
	String getMostLikelyText(Node node) {
		if (shown.isNumber(node)) {
			return NumberTexts.beside(shown.getNumber(node), shown.getObservedNumber(node), ((ProbabilisticNode) node).getNumericPart().getType());
		}
		if (node instanceof DecisionNode) {
			return shown.getDecisionText(node);
		}
		int state = shown.getMostLikely(node);
		return state < 0 ? "" : node.getStateAt(state) + "  " + (shown.isApproximate(node) ? NumberTexts.CLOSE + " " : "") + getPercentText().format(shown.getBelief(node, state));
	}

	/** @return <i>yes</i>, <i>not yes</i>, <i>not low, not high</i>, <i>3 states ruled out</i>, <i>uncertain</i> or <i>88 kW</i> */
	String getObservationText(Node node, Observation observation) {
		if (observation.getNumber() != null) {
			return NumberTexts.observed(observation.getNumber(), ((ProbabilisticNode) node).getNumericPart().getType());
		}
		if (observation.getLikelihood() != null) {
			return words.getString("beliefCardUncertain");
		}
		if (!observation.isNot()) {
			return node.getStateAt(observation.getState());
		}
		int count = observation.getExcluded().size();
		return count > 2 ? MessageFormat.format(words.getString("evidenceRuledOut"), count) : getExcludedText(node, observation);
	}

	/** @return the names of the states that {@link #getObservationText} only counts, as <i>not a, not b, not c</i>; null if it has them */
	String getObservationHint(Node node, Observation observation) {
		return observation.getExcluded().size() > 2 ? getExcludedText(node, observation) : null;
	}

	private String getExcludedText(Node node, Observation observation) {
		return observation.getExcluded().stream().map(state -> MessageFormat.format(words.getString("evidenceNot"), node.getStateAt(state)))
				.collect(Collectors.joining(", "));
	}

	/** @return the number of nodes and arcs, without those that the algorithm added */
	String getSizeText() {
		int arcs = 0;
		for (Node node : getNodes()) {
			arcs += node.getParentNodes().size();
		}
		return MessageFormat.format(words.getString("networkSize"), getNodes().size(), arcs);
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
		if (closed) {
			updateLine.keepKeyboard(); // before the wait takes it
			if (shown.noPlanComing) { // one is tried again
				shown.noPlanComing = false;
				if (shown.planned == null && !shown.blocked.isEmpty()) {
					shown.planOnTheWay = true;
					canvas.beliefsChanged();
					refresh();
				}
			}
		}
		window.setUpdating(closed);
	}

	@Override
	public void showWait(BeliefUpdates.Wait wait) {
		window.showWait(wait);
		showUpdateLine(); // it goes while the wait says that the update runs
	}

	@Override
	public boolean isCalculationDue() {
		return shown.hasDecisions() && !updates.getCounted().equals(shown.planned);
	}

	/** For a test to hold the calculation of the plan: it runs on the thread of the update, before the plan. */
	Runnable beforePlan = () -> { };

	@Override
	public Runnable calculate(Map<TreeVariable, Observation> counted) {
		if (!shown.hasDecisions()) {
			return null;
		}
		return shown.calculatePlan(counted);
	}

	@Override
	public void beliefsChanged() {
		if (!open) {
			return;
		}
		hideNotice();
		hideRefusal();
		shown.read();
		canvas.beliefsChanged();
		refresh();
		own = true;
		try {
			window.getEvidenceTree().updateTree(false);
		} finally {
			own = false;
		}
		for (Runnable listener : listeners) {
			listener.run();
		}
		sayWhatWasDone();
	}

	/** <i>Observed: Dyspnoea? = "yes" &middot; junction tree, 0.02 s</i>: the last step, and then how it was calculated. */
	private void sayWhatWasDone() {
		List<String> parts = new ArrayList<String>();
		if (steps.getLastSaid() != null) {
			parts.add(steps.getLastSaid());
		}
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		StatusNotice notice = null;
		if (!updates.isOutOfDate() && updates.getUpdateNanos() >= 0) { // the line above the cards says that they are old
			notice = algorithm.getStatusNotice(); // sampling that stopped early says so in the place of the time (#4259)
			if (notice != null) {
				parts.add(notice.text());
			} else if (!parts.isEmpty()) {
				parts.add(calculatedBy(algorithm, updates.getUpdateNanos() / 1e9));
			}
		}
		if (!parts.isEmpty()) {
			parts.addAll(window.getController().getSENController().getSignTexts());
		}
		if (!parts.isEmpty()) {
			say(String.join(" \u00b7 ", parts), notice == null ? null : notice.explanation());
		}
	}

	/** @return <i>junction tree, 0.02 s</i>: the algorithm and the time it took */
	private String calculatedBy(IInferenceAlgorithm algorithm, double seconds) {
		return MessageFormat.format(words.getString("calculatedBy"), algorithm.getClass() == JunctionTreeAlgorithm.class
				? words.getString("calculatedJunctionTree") : algorithm.getName(), secondsText(seconds, Locale.getDefault()));
	}

	/** @return <i>0.02</i>, <i>&lt;0.01</i> for less, and one decimal from 10 seconds on */
	static String secondsText(double seconds, Locale locale) {
		return seconds < 0.01 ? "<" + String.format(locale, "%.2f", 0.01) : String.format(locale, seconds < 9.995 ? "%.2f" : "%.1f", seconds);
	}

	/** The curve of a large number is ready, which comes after the beliefs. While an update runs, the end of it shows everything. */
	void numbersChanged() {
		if (open && !updates.isRunning() && !window.isCompiling()) {
			canvas.beliefsChanged();
			refresh();
		}
	}

	private void refresh() {
		showUpdateLine();
		list.refresh();
		showSelected();
	}

	@Override
	public void unusable(TreeVariable node, Observation observation, RuntimeException why) {
		refusedNow = true;
		tellThePanel(node, observation, why);
		leaveOut(node, observation, BeliefUpdates.getReason(node, observation, why), false);
	}

	/** An observation that was left out. */
	private static final class LeftOut {
		private final String name, alone;
		private final boolean impossible, inLine;

		private LeftOut(String name, String alone, boolean impossible, boolean inLine) {
			this.name = name;
			this.alone = alone;
			this.impossible = impossible;
			this.inLine = inLine;
		}
	}

	/** Collects what is left out of one update, so that all of it is said at once. */
	private void leaveOut(TreeVariable node, Observation observation, String alone, boolean impossible) {
		if (leftOut.isEmpty()) {
			SwingUtilities.invokeLater(this::sayLeftOut); // the others of this update come now, before that
		}
		// a number that was just typed has the sentence beside its field
		boolean inLine = observation.getNumber() == null || !numbers.asking;
		leftOut.add(new LeftOut(nameOfLeftOut(node, observation), alone, impossible, inLine));
	}

	private String nameOfLeftOut(TreeVariable node, Observation observation) {
		String name = shown.getName(node);
		if (observation.getNumber() != null) {
			return MessageFormat.format(words.getString(observation.getNumber().isValue() ? "refusedNumber" : "refusedRange"), name,
					NumberTexts.observedCaption(observation.getNumber(), ((ProbabilisticNode) node).getNumericPart().getType()));
		} else if (observation.getLikelihood() != null) {
			return MessageFormat.format(words.getString("refusedUncertain"), name);
		} else if (observation.getExcluded().size() > 1) {
			return name + ": " + getExcludedText(node, observation);
		}
		return MessageFormat.format(words.getString(observation.isNot() ? "refusedStateNot" : "refusedState"), name,
				node.getStateAt(observation.getState()));
	}

	private void sayLeftOut() {
		if (leftOut.isEmpty()) {
			return;
		}
		List<LeftOut> all = new ArrayList<>(leftOut);
		leftOut.clear();
		if (all.size() == 1) {
			if (all.get(0).inLine) {
				sayRefused(all.get(0).alone);
			} else {
				say(all.get(0).alone);
			}
			return;
		}
		String key = all.stream().allMatch(each -> each.impossible) ? "refusedSeveralImpossible" : "refusedSeveral";
		List<String> names = all.stream().map(each -> each.name).collect(Collectors.toList());
		String every = MessageFormat.format(words.getString(key), all.size(), String.join(", ", names));
		if (all.size() > NAMED) {
			String first = String.join(", ", names.subList(0, NAMED)) + " "
					+ MessageFormat.format(words.getString("refusedAndMore"), all.size() - NAMED);
			sayRefused(MessageFormat.format(words.getString(key), all.size(), first));
			refusal.setTip(every);
		} else {
			sayRefused(every);
		}
	}

	/** The panel of a number says it beside the field. */
	private void tellThePanel(TreeVariable node, Observation observation, RuntimeException why) {
		if (observation.getNumber() != null) {
			numbers.refused((ProbabilisticNode) node, observation.getNumber(), BeliefUpdates.getReason(node, observation, why),
					why instanceof TableTooLargeException);
		}
	}

	@Override
	public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
		refusedNow = true;
		tellThePanel(node, observation, why);
		String sentence = MessageFormat.format(words.getString(why.isTooImprobable() ? "refusedTooUnlikely" : "refusedImpossible"),
				nameOfLeftOut(node, observation));
		leaveOut(node, observation, sentence, !why.isTooImprobable());
	}

	@Override
	public void failed(Throwable why) {
		shown.noPlanComing = true; // until an update runs again
		if (shown.planOnTheWay) { // no plan comes: the cards say what to do about it
			shown.planOnTheWay = false;
			canvas.beliefsChanged();
			refresh();
		}
		window.getController().getSENController().getErrorReporter().showError(words.getString("error"),
				why.getMessage() == null ? why.toString() : why.getMessage());
	}

	/** Later, because the algorithm also writes to the status line when it ends, on this thread but later (#2988). */
	void say(String text) {
		say(text, null);
	}

	/** @param explanation for the tooltip; may be null */
	private void say(String text, String explanation) {
		toSay = text;
		toExplain = explanation;
		int mine = ++saidTimes;
		// of what comes together, only the last text counts: a refusal takes the place of the step. It is shown after what the algorithm
		// wrote until then, so each call asks anew
		SwingUtilities.invokeLater(() -> {
			if (mine == saidTimes) {
				window.setStatus(toSay, toExplain);
			}
		});
	}

	// ---- what the user knows about a number

	/** What the panel of a number says goes the way of all evidence: into the one list, and one step of <i>Undo</i>. */
	private final class NumberEvidence implements KnownPanel.Evidence {
		private boolean asking, tooLarge;
		private String refusal;

		@Override
		public NumericFinding getWanted(ProbabilisticNode number) {
			Observation observation = updates.getObservations().get(number);
			return observation == null ? null : observation.getNumber();
		}

		@Override
		public String observe(ProbabilisticNode number, NumericFinding finding) {
			tooLarge = false;
			refusal = finding == null ? null : window.getController().getSENController().whyNever(number, finding);
			if (refusal == null) {
				asking = true;
				try {
					steps.observe(number, finding == null ? null : Observation.ofNumber(finding));
				} finally {
					asking = false;
				}
			}
			return refusal;
		}

		@Override
		public boolean isRefusedAsTooLarge() {
			return tooLarge;
		}

		private void refused(ProbabilisticNode number, NumericFinding finding, String why, boolean large) {
			tooLarge = large;
			refusal = why;
			if (!asking) {
				details.numberRefused(number, finding, why);
			}
		}
	}

	KnownPanel.Evidence getNumberEvidence() {
		return numbers;
	}

	/** @return the panel about numbers for the details */
	KnownPanel newKnownPanel(Runnable resized) {
		KnownPanel[] panel = new KnownPanel[1];
		panel[0] = new KnownPanel(window.getController().getSENController(), numbers, number -> NumberWindow.addSteps(window, panel[0], number), null, resized);
		return panel[0];
	}

	/** @return the heading and the sentence of a decision's panel */
	DecisionWords getDecisionWords(Node node) {
		return shown.getDecisionWords(node);
	}

	/** @return what the numbers of a decision's options assume about what comes later, a sentence a line; empty if nothing */
	String getDecisionAssumes(Node node) {
		return shown.getDecisionAssumes(node);
	}

	/** @return which choices the numbers of a node assume; null for none */
	String getAssumedSentence(Node node) {
		return shown.getHint(node);
	}

	WindowAnswer getAnswer() {
		return window.getController().getSENController().getAnswer();
	}

	/** @return whether what was typed about this number can still be used */
	boolean canObserve(Node number) {
		return open && !updates.isRunning() && !window.isCompiling() && shown.isNumber(number) && getNodes().contains(number)
				&& compilation == window.getController().getSENController().getCompilations();
	}

	/** Goes to <i>Accuracy</i> of a number in <i>Model</i>, where its calculation steps are. */
	void editAccuracy(Node number) {
		window.changeToPNEditionPane();
		window.getNetWindowEdition().getNumbers().setAccuracyOpen(number, true); // first: selecting shows it
		select(Collections.singletonList(number));
	}

	// ---- what the cards show

	/** The beliefs as of the last update. */
	private final class Shown implements NodeBeliefs {
		private final Map<Node, float[]> beliefs = new IdentityHashMap<Node, float[]>();
		/** The order of the states while nothing was observed about the node, so that a second click finds the state of the first one. */
		private final Map<Node, List<Integer>> rankings = new IdentityHashMap<Node, List<Integer>>();
		private Map<TreeVariable, Observation> observations = Collections.emptyMap();
		/** Null without decisions. */
		private BestPlan plan;
		/** After an open decision where the plan can't be calculated. */
		private final Set<Node> blocked = Collections.newSetFromMap(new IdentityHashMap<Node, Boolean>());
		private String openDecision;
		/** Whether what follows an open decision has no numbers only until the update has the plan. */
		private boolean planOnTheWay;
		/** Whether the last update failed, so that no plan comes before another one runs. */
		private boolean noPlanComing;
		/** The decisions that evidence under an open decision leaves without expected values, and why (#3528). */
		private Map<DecisionNode, MissingUtilities> missing = Collections.emptyMap();
		/** What the beliefs counted when the plan was calculated; null before it is. */
		private Map<TreeVariable, Observation> planned;

		private void forget() {
			noPlanComing = false;
			takePlanAway();
			beliefs.clear();
			rankings.clear();
			observations = Collections.emptyMap();
		}

		private boolean hasDecisions() {
			return getNodes().stream().anyMatch(node -> node instanceof DecisionNode);
		}

		/**
		 * The plan of what follows from the best choice (#627), as it is for what the network holds now. It reads the network and
		 * changes nothing, neither there nor here, so it can run on the thread of an update: it can take seconds (#2993).
		 *
		 * @return what puts it here, on the interface thread
		 */
		private Runnable calculatePlan(Map<TreeVariable, Observation> counted) {
			BestPlan best = null;
			Map<DecisionNode, MissingUtilities> without = Collections.emptyMap();
			boolean failed = false;
			try {
				beforePlan.run();
				best = BestPlan.of((ProbabilisticNetwork) window.getSingleEntityNetwork());
				without = MissingUtilities.of(window.getSingleEntityNetwork());
			} catch (RuntimeException | OutOfMemoryError | StackOverflowError e) { // the beliefs are ready, and stay
				if (!(e instanceof IllegalStateException)) { // that one says that it can't be calculated, which is no fault
					LOG.log(Level.WARNING, "The best plan could not be calculated", e);
				}
				best = null; // half a plan would show a number that is wrong
				failed = true;
			}
			BestPlan newPlan = best;
			Map<DecisionNode, MissingUtilities> newMissing = without;
			boolean none = failed;
			return () -> {
				takePlanAway();
				noPlanComing = false;
				planned = counted;
				plan = newPlan;
				missing = newMissing;
				if (none) {
					blockWhatFollows();
				} else {
					openDecision = plan.getFirstOpenDecision();
				}
			};
		}

		private void takePlanAway() {
			planned = null;
			plan = null;
			blocked.clear();
			openDecision = null;
			missing = Collections.emptyMap();
			planOnTheWay = false;
		}

		/** Until the plan is there, no card says why numbers are missing: there is nothing for the user to do. */
		private void waitForPlan() {
			blockWhatFollows();
			planOnTheWay = !noPlanComing;
		}

		/**
		 * Where there is no plan, what comes after an open decision has no numbers: a number that ignores an open decision is never
		 * shown. While one is open, a decision that is made has none either, as only the plan can tell whether its number holds.
		 */
		private void blockWhatFollows() {
			List<Node> open = getNodes().stream().filter(node -> node instanceof DecisionNode && !((DecisionNode) node).isMade())
					.collect(Collectors.toList());
			open.forEach(this::block);
			if (!open.isEmpty()) { // the sentences name the one that is made first, by the arcs; without such an order, the first here
				openDecision = DecisionOrder.of(getNodes()).getDecisions().stream().filter(open::contains).findFirst()
						.<Node>map(Function.identity()).orElse(open.get(0)).getName();
			}
			if (openDecision != null) {
				getNodes().stream().filter(node -> node instanceof DecisionNode).forEach(blocked::add);
			}
		}

		private void block(Node node) {
			if (blocked.add(node)) {
				node.getChildNodes().forEach(child -> block((Node) child));
			}
		}

		private BestPlan.Entry getEntry(Node node) {
			return plan == null ? null : plan.getEntry(node);
		}

		/**
		 * The decision that such a reason says to make says the same, so that it doesn't send the user back, and the other cards name
		 * it too. Where two decisions have a reason of their own, each one's names the other, as making either one helps, and the
		 * earlier one's counts for the other cards. A decision that is made can have one too: then the number of its chosen
		 * option is missing, and the one that the engine gives for it is wrong.
		 *
		 * @return why the decision has no expected values yet, where it is the evidence that stands in the way, or null
		 */
		private String getMissingReason(Node node) {
			BestPlan.Entry entry = getEntry(node);
			if (entry == null && node instanceof DecisionNode && missing.containsKey(node)) { // made: the plan says nothing about it
				return missingText((DecisionNode) node);
			}
			if (entry == null || entry.getStatus() != BestPlan.Status.DECIDE_FIRST || missing.isEmpty()) {
				return null;
			}
			DecisionNode without = node instanceof DecisionNode && missing.containsKey(node) ? (DecisionNode) node : null;
			if (without == null) {
				Map.Entry<DecisionNode, MissingUtilities> earliest = missing.entrySet().iterator().next();
				without = earliest.getValue().getDecision() == node ? earliest.getKey() : null;
			}
			return without == null ? null : missingText(without);
		}

		private String missingText(DecisionNode without) {
			return missing.get(without).getText(without, this::getName, ResourceController.newInstance().getDefaultLocale());
		}

		@Override
		public boolean hasNumbers(Node node) {
			BestPlan.Entry entry = getEntry(node);
			return node instanceof ProbabilisticNode && !blocked.contains(node)
					&& (entry == null || entry.getStatus() == BestPlan.Status.PROBABILITIES);
		}

		@Override
		public List<ChoiceRows.Row> getChoices(Node node) {
			if (!(node instanceof DecisionNode) || blocked.contains(node) || !beliefs.containsKey(node)) {
				return null;
			}
			BestPlan.Entry entry = getEntry(node);
			if (entry != null) {
				List<ChoiceRows.Row> rows = ChoiceRows.of(entry, new ChoiceRows.Words(words.getString("beliefCardBestChoice"),
						words.getString("beliefCardEquallyGood"), words.getString("beliefCardOnlyChoice"),
						words.getString("beliefCardImpossible"), words.getString("beliefCardMore")));
				if (getMissingReason(node) != null) { // each option says that its value isn't known; the hint says why
					return IntStream.range(0, node.getStatesSize())
							.mapToObj(i -> new ChoiceRows.Row(node.getStateAt(i), "?", Double.NaN, false)).collect(Collectors.toList());
				}
				return rows.isEmpty() ? null : rows;
			}
			// no open decision changes them: the compiled numbers of a decision are the expected values of its options
			Observation observation = updates.getCounted().get(node); // as the numbers, also while it is taken back and waits
			int chosen = observation == null || observation.isNot() ? -1 : observation.getState();
			List<Integer> ruledOut = observation == null ? Collections.<Integer>emptyList() : observation.getExcluded();
			float[] values = beliefs.get(node);
			boolean unknown = getMissingReason(node) != null;
			List<ChoiceRows.Row> rows = new ArrayList<ChoiceRows.Row>();
			for (int i = 0; i < values.length; i++) {
				boolean counts = chosen < 0 ? !ruledOut.contains(i) : chosen == i;
				rows.add(new ChoiceRows.Row(node.getStateAt(i), !counts ? "\u2013" : unknown ? "?" : null,
						counts && !unknown ? values[i] : Double.NaN, chosen == i));
			}
			return rows;
		}

		@Override
		public String getTitleNote(Node node) {
			return getTitleNote(node, "beliefCardDecideFirst");
		}

		@Override
		public String getShortTitleNote(Node node) {
			return getTitleNote(node, "beliefCardDecideShort");
		}

		private String getTitleNote(Node node, String decideFirst) {
			if (node instanceof UtilityNode) {
				return null;
			}
			if (blocked.contains(node)) {
				return planOnTheWay || node.getName().equals(openDecision) ? null : decide(decideFirst, openDecision);
			}
			BestPlan.Entry entry = getEntry(node);
			if (entry == null) {
				return node instanceof DecisionNode && getMissingReason(node) == null ? words.getString("beliefCardExpectedValue") : null;
			}
			switch (entry.getStatus()) {
			case EXPECTED_UTILITIES:
				return words.getString("beliefCardExpectedValue");
			case BEST_FOR_EACH_RESULT:
				return words.getString("beliefCardForEachResult");
			case PROBABILITIES:
				return words.getString("beliefCardAfterBest");
			case TOO_MANY_RESULTS:
				return words.getString("beliefCardDependsOnKnown");
			default:
				if (getMissingReason(node) != null) {
					return null; // its own sentence says what to do
				}
				// where evidence stands in the way, the other cards name the decision that the sentence names
				String first = !missing.isEmpty() ? missing.values().iterator().next().getDecision().getName()
						: entry.getDecision() == null ? openDecision : entry.getDecision();
				return node.getName().equals(first) ? null : decide(decideFirst, first); // a decision doesn't wait for itself
			}
		}

		@Override
		public List<String> getPossibleTitleNotes(Node node) {
			if (node instanceof UtilityNode || !hasDecisions()) {
				return Collections.emptyList();
			}
			List<String> notes = new ArrayList<String>();
			for (String key : new String[] {"beliefCardAfterBest", "beliefCardExpectedValue", "beliefCardForEachResult",
					"beliefCardDependsOnKnown", "beliefCardDecideShort"}) {
				notes.add(words.getString(key));
			}
			return notes;
		}

		@Override
		public List<String> getPossibleTitleSentences(Node node) {
			if (node instanceof UtilityNode) {
				return Collections.emptyList();
			}
			return getNodes().stream().filter(each -> each instanceof DecisionNode && each != node)
					.map(each -> decide("beliefCardDecideFirst", each.getName())).collect(Collectors.toList());
		}

		/** Worked out from the network alone, so that the card has its room before anything is decided or observed. */
		@Override
		public List<ChoiceRows.Row> getPossibleChoices(Node node) {
			if (!(node instanceof DecisionNode)) {
				return null;
			}
			// what can be known when it is made: what it and the decisions before it depend on
			Set<Node> before = new LinkedHashSet<Node>();
			collectAncestors(node, before);
			before.add(node);
			Set<Node> known = new LinkedHashSet<Node>();
			for (Node each : before) {
				if (each instanceof DecisionNode) {
					each.getParentNodes().stream().filter(parent -> parent instanceof ProbabilisticNode).forEach(parent -> known.add((Node) parent));
				}
			}
			long results = known.isEmpty() ? 0 : 1;
			List<String> result = new ArrayList<String>();
			for (Node each : known) {
				results = Math.min(results * each.getStatesSize(), ChoiceRows.MOST_RESULTS + 1);
				result.add(longest(IntStream.range(0, each.getStatesSize()).mapToObj(each::getStateAt)));
			}
			List<String> options = IntStream.range(0, node.getStatesSize()).mapToObj(node::getStateAt).collect(Collectors.toList());
			String label = longest(Stream.concat(options.stream(), Stream.of(String.join(", ", result))));
			String choice = longest(Stream.concat(options.stream(), Stream.of("beliefCardBestChoice", "beliefCardEquallyGood",
					"beliefCardOnlyChoice", "beliefCardImpossible").map(words::getString)));
			double value = 0; // no expected value is further from zero than all the utilities together
			for (Node each : getNodes()) {
				if (each instanceof UtilityNode) {
					PotentialTable table = ((UtilityNode) each).getProbabilityFunction();
					double most = 0;
					for (int i = 0; i < table.tableSize(); i++) {
						most = Math.max(most, Math.abs(table.getValue(i)));
					}
					value += most;
				}
			}
			int count = (int) Math.max(node.getStatesSize(), results);
			return Collections.nCopies(count, new ChoiceRows.Row(label, choice, -value, false));
		}

		private void collectAncestors(Node node, Set<Node> found) {
			for (Object parent : node.getParentNodes()) {
				if (!found.contains(parent)) {
					collectAncestors((Node) parent, found);
					found.add((Node) parent);
				}
			}
		}

		private String longest(Stream<String> texts) {
			return texts.max(Comparator.comparingInt(String::length)).orElse("");
		}

		private String decide(String pattern, String decision) {
			return MessageFormat.format(words.getString(pattern), shownName(decision));
		}

		DecisionWords getDecisionWords(Node node) {
			List<ChoiceRows.Row> choices = getChoices(node);
			BestPlan.Entry entry = getEntry(node);
			if (choices == null || entry != null && entry.getStatus() != BestPlan.Status.EXPECTED_UTILITIES) {
				return DecisionWords.NONE;
			}
			Observation made = updates.getCounted().get(node);
			return DecisionWords.of(choices, made == null || made.isNot() ? -1 : made.getState(), words, getPercentText());
		}

		String getDecisionAssumes(Node node) {
			if (plan == null || getChoices(node) == null || getMissingReason(node) != null) {
				return "";
			}
			List<String> lines = new ArrayList<String>();
			List<DecisionNode> order = DecisionOrder.of(getNodes()).getDecisions();
			List<DecisionNode> later = order.subList(order.indexOf(node) + 1, order.size()).stream()
					.filter(each -> !isCountedAsMade(each)).collect(Collectors.toList());
			if (later.size() == 1) {
				lines.add(MessageFormat.format(words.getString("decisionAssumesOne"),
						DecisionWords.BOLD + getName(later.get(0)) + DecisionWords.BOLD));
			} else if (later.size() > 1) {
				lines.add(MessageFormat.format(words.getString("decisionAssumesSeveral"), String.valueOf(later.size())));
			}
			if (!isCountedAsMade((DecisionNode) node) && showsAfter(node, new HashSet<Node>())) {
				lines.add(words.getString("decisionNodesAfter"));
			}
			return String.join("\n", lines);
		}

		/** Whether the beliefs on show count a choice, or all options but one ruled out; not the node, which may wait for an update. */
		private boolean isCountedAsMade(DecisionNode decision) {
			Observation counted = updates.getCounted().get(decision);
			return counted != null && (!counted.isNot() || counted.getExcluded().size() == decision.getStatesSize() - 1);
		}

		/** Whether a chance node that the arrows lead to from this one shows what follows from a best choice. */
		private boolean showsAfter(Node node, Set<Node> seen) {
			for (Node child : node.getChildren()) {
				BestPlan.Entry entry = getEntry(child);
				if (seen.add(child) && (child instanceof ProbabilisticNode && entry != null && entry.getStatus() == BestPlan.Status.PROBABILITIES
						|| showsAfter(child, seen))) {
					return true;
				}
			}
			return false;
		}

		/** The choices that the numbers assume and the user hasn't made (#2993): for the tooltip, the panel and screen readers. */
		@Override
		public String getHint(Node node) {
			String missingReason = blocked.contains(node) ? null : getMissingReason(node);
			if (missingReason != null) {
				return missingReason;
			}
			BestPlan.Entry entry = getEntry(node);
			// only where there are numbers to speak of: not with too many results, a tie or a decision to make first
			if (entry == null || blocked.contains(node) || entry.getStatus() != BestPlan.Status.EXPECTED_UTILITIES
					&& entry.getStatus() != BestPlan.Status.BEST_FOR_EACH_RESULT && entry.getStatus() != BestPlan.Status.PROBABILITIES) {
				return null;
			}
			List<String> choices = new ArrayList<String>();
			for (Map.Entry<String, String> each : entry.getAssumedChoices().entrySet()) {
				choices.add(MessageFormat.format(words.getString("assumedChoice"), shownName(each.getKey()), each.getValue()));
			}
			String listed = choices.size() < 2 ? String.join("", choices)
					: MessageFormat.format(words.getString("assumedLast"), String.join(", ", choices.subList(0, choices.size() - 1)),
							choices.get(choices.size() - 1));
			String later = entry.getDecision() == null || entry.getStatus() != BestPlan.Status.PROBABILITIES ? null
					: shownName(entry.getDecision());
			if (later != null) {
				return choices.isEmpty() ? MessageFormat.format(words.getString("assumesForEachResult"), later)
						: MessageFormat.format(words.getString("assumesOneThenForEachResult"), listed, later);
			}
			if (choices.isEmpty()) {
				return null;
			}
			return MessageFormat.format(words.getString(choices.size() == 1 ? "assumesChoice" : "assumesChoices"), listed);
		}

		/** @return the name to show for the node that the plan calls so, or that name where no node has it any more */
		private String shownName(String name) {
			return getNodes().stream().filter(each -> each.getName().equals(name)).map(this::getName).findFirst().orElse(name);
		}

		/** @return the best or the decided option with its expected value, for the list; empty where there is none */
		private String getDecisionText(Node node) {
			List<ChoiceRows.Row> choices = getChoices(node);
			BestPlan.Entry entry = getEntry(node);
			if (choices != null && entry != null && entry.getStatus() == BestPlan.Status.BEST_FOR_EACH_RESULT) {
				return words.getString("listDepends"); // there is no one best option to name
			}
			if (choices == null || getMissingReason(node) != null || entry != null && entry.getStatus() != BestPlan.Status.EXPECTED_UTILITIES) {
				return "";
			}
			return choices.stream().filter(ChoiceRows.Row::isBest).findFirst()
					.map(row -> row.getLabel() + "  " + getPercentText().number(row.getValue())).orElse("");
		}

		private void read() {
			observations = updates.getObservations();
			// the plan reads the network, so it is as of the last update too: while the network lacks what was taken back and still counts, it stays.
			// The update works it out (see calculate); only where no update runs here, because it would change the network, this does
			Map<TreeVariable, Observation> counted = updates.getCounted();
			if (hasDecisions() && (planned == null || !counted.equals(planned) && updates.getHeld().equals(counted))) {
				if (updates.isNetworkChanging()) {
					calculatePlan(counted).run();
				} else if (planned == null) {
					takePlanAway();
					waitForPlan();
				}
			}
			for (Node node : getNodes()) {
				if (!(node instanceof TreeVariable)) {
					continue;
				}
				TreeVariable variable = (TreeVariable) node;
				beliefs.put(node, updates.getBeliefs(variable));
				if (!observations.containsKey(variable) && updates.isCounted(variable)) {
					rankings.put(node, rank(beliefs.get(node)));
				} else if (!rankings.containsKey(node) && updates.isBeforeEvidenceKnown()) { // observed since it was compiled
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
			return isNumber(node) || node instanceof UtilityNode ? Collections.<Integer>emptyList() : getStates(node.getStatesSize());
		}

		@Override
		public boolean isNumber(Node node) {
			return NumericNodes.isNumber(node);
		}

		@Override
		public NumberAnswer getNumber(Node node) {
			return getObservedNumber(node) == null ? getAnswer().getNumber(node) : getAnswer().getNumberBefore(node);
		}

		/** What the beliefs count, also when the user has taken it back since. */
		@Override
		public NumericFinding getObservedNumber(Node node) {
			return getAnswer().getObserved(node);
		}

		@Override
		public boolean isApproximate(Node node) {
			return getAnswer().isApproximate(node);
		}

		@Override
		public boolean isObserved(Node node) {
			Observation observation = observations.get(node);
			return isNumber(node) ? observation != null && observation.getNumber() != null && updates.isCounted((TreeVariable) node)
					: NodeBeliefs.super.isObserved(node);
		}

		/** An observed state comes among the first ones, also if it was unlikely, so that the card has a row for it. */
		@Override
		public List<Integer> getRanking(Node node, int rows) {
			List<Integer> ranking = rankings.get(node);
			if (ranking == null) {
				return NodeBeliefs.super.getRanking(node, rows);
			}
			Observation observation = observations.get(node);
			int state = observation == null || observation.isNot() ? -1 : observation.getState();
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
			if (all == null || !hasNumbers(node)) {
				return Double.NaN;
			}
			BestPlan.Entry entry = getEntry(node);
			return entry == null ? all[state] : entry.getValues()[state];
		}

		@Override
		public int getMostLikely(Node node) {
			return beliefs.containsKey(node) && hasNumbers(node) ? NodeBeliefs.super.getMostLikely(node) : -1;
		}

		/** Only when there is evidence that changed something. */
		@Override
		public double getBeliefBefore(Node node, int state) {
			float[] before = !beliefs.containsKey(node) || !hasNumbers(node) || getEntry(node) != null || updates.getCounted().isEmpty() || !updates.isBeforeEvidenceKnown() ? null : updates.getBeliefsBeforeEvidence((TreeVariable) node);
			return before == null ? Double.NaN : before[state];
		}

		/** Green means observed <i>and counted</i>. */
		@Override
		public boolean isObserved(Node node, int state) {
			return Observation.is(state).equals(observations.get(node)) && updates.isCounted((TreeVariable) node);
		}

		/** An option is decided by a click or a key. The rows of a decision that waits for a result aren't options. */
		@Override
		public boolean isObservable(Node node) {
			BestPlan.Entry entry = node instanceof DecisionNode ? getEntry(node) : null;
			return entry == null || entry.getStatus() != BestPlan.Status.BEST_FOR_EACH_RESULT;
		}

		/** Like green, only when it is counted. */
		@Override
		public boolean isRuledOut(Node node, int state) {
			Observation observation = observations.get(node);
			return observation != null && observation.getExcluded().contains(state) && updates.isCounted((TreeVariable) node);
		}

		@Override
		public boolean isUncertain(Node node) {
			Observation observation = observations.get(node);
			return observation != null && observation.getLikelihood() != null && updates.isCounted((TreeVariable) node);
		}
	}
}
