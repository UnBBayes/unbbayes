package unbbayes.gui;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Container;
import java.awt.Point;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.geom.Point2D;
import java.text.MessageFormat;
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
import javax.swing.JViewport;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

import unbbayes.controller.BeliefUpdates;
import unbbayes.controller.EnteredEvidence;
import unbbayes.controller.Observation;
import unbbayes.controller.SENController;
import unbbayes.draw.NamesPreference;
import unbbayes.draw.NodeBeliefs;
import unbbayes.gui.util.Shortcuts;
import unbbayes.gui.option.JunctionTreeOptionPanel;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TableTooLargeException;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.actions.NumericNodes;
import unbbayes.util.Debug;
import unbbayes.util.PercentText;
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

	/** Whether <i>Beliefs</i> shows, with the cards. */
	private boolean open;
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
				steps.listenFor(this));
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
		updateLine = new UpdateLine(words, this::updateHere);
		columns = new EditorColumns(list, updateLine.above(scroll), panel, words);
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
				return notice != null; // otherwise the key is free for something else
			}

			@Override
			public void actionPerformed(ActionEvent e) {
				hideNotice();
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
	 * @return whether the cards can show the compiled network: its nodes are chances with states, and the algorithm calculated this
	 *         whole network. Decisions and numbers have parts of the design that come later, and so has uncertain evidence as new
	 *         probabilities, unless an update changes the network: then it only waits here. A section of an MSBN is calculated together with the others, and a plug-in with a panel of its own keeps it,
	 *         as the strengths of arcs keep the view that draws them.
	 */
	boolean fits() {
		SingleEntityNetwork network = window.getSingleEntityNetwork();
		IInferenceAlgorithm algorithm = window.getController().getInferenceAlgorithm();
		if (network.getClass() != ProbabilisticNetwork.class || algorithm == null || algorithm.getNetwork() != network
				|| algorithm.takesNewProbabilities() && !algorithm.propagationChangesNetwork()
				|| algorithm instanceof IEdgeStrengthAlgorithm // it draws its result on the arcs of today's view
				|| algorithm.getClass() != JunctionTreeAlgorithm.class && isInPlugInPanel()) { // it may still be there from before
			return false;
		}
		if (algorithm instanceof JunctionTreeAlgorithm && (((JunctionTreeAlgorithm) algorithm).getNet() != network
				|| ((ProbabilisticNetwork) network).getJunctionTree() == null)) {
			return false;
		}
		for (Node node : getNodes()) {
			if (node.getClass() != ProbabilisticNode.class || NumericNodes.isNumber(node)) {
				return false;
			}
		}
		return readEvidence() != null;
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

	/** @return the evidence in the nodes; null if there is some that no card can show, such as numbers that depend on another node */
	private Map<TreeVariable, Observation> readEvidence() {
		EnteredEvidence evidence = window.getController().getSENController().getEvidence();
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>();
		for (Node node : evidence.getNodes()) {
			Observation state = evidence.getState(node);
			float[] uncertain = evidence.getUncertain(node);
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
		updates.compiled(evidence.getCompilationMillis(), steps.getObservations(), !there.isEmpty() && !changing);
		if (fromNodes || !there.isEmpty()) {
			observeOnly(there);
		}
		updates.update(); // what was observed before Beliefs opened counts, also if the next observations wait
		Map<String, KeptObservation> dropped = steps.takeDropped();
		if (!dropped.isEmpty()) {
			say(MessageFormat.format(words.getString("observationsDropped"), String.join(", ", dropped.keySet())));
		} else if (!there.isEmpty() && (updates.isRunning() || window.getController().getInferenceAlgorithm().getStatusNotice() == null)) {
			say(status); // it says how many findings the file had
		}
		if (numbersGone) {
			say(words.getString("uncertainTakenBack"));
		}
		if (!fitted) {
			fitted = true;
			SwingUtilities.invokeLater(() -> canvas.zoomToFit(1)); // when it has its size
		}
	}

	/** <i>Model</i> or today's compiled network shows instead. What is observed is kept. */
	void close() {
		open = false;
		window.getGraphPane().closeFilter();
		canvas.setShownOnly(null, Collections.emptyList()); // at once: the filter's window tells it later
		hideNotice();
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
		if (window.isCompiling() || !updates.isNetworkChanging() || !updates.isOutOfDate()) {
			return;
		}
		Map<Node, String> before = new LinkedHashMap<Node, String>();
		getNodes().forEach(node -> before.put(node, shown.getName(node)));
		window.getController().getSENController().updateNetwork(updates.getObservations(), why -> {
			if (why != null) {
				notUpdated(why);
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
		if (why instanceof ImpossibleEvidenceException && !((ImpossibleEvidenceException) why).isTooImprobable()) {
			say(words.getString("updateImpossible"));
		} else if (why instanceof TableTooLargeException) {
			say(words.getString("updateTooLarge"));
		} else {
			failed(why);
		}
	}

	/** The line above the cards that says what an update does to the network, while evidence waits for it. */
	private void showUpdateLine() {
		boolean waits = open && updates.isNetworkChanging() && updates.isOutOfDate();
		if (waits) {
			List<INode> gone = updates.getNodesToBeRemoved();
			updateLine.setText(words.getString("beliefsNotCounted"), gone == null ? words.getString("updateChanges")
					: gone.isEmpty() ? words.getString("updateWrites")
					: gone.size() == 1 ? words.getString("updateRemovesOne") : MessageFormat.format(words.getString("updateRemoves"), gone.size()));
		}
		updateLine.setVisible(waits);
	}

	UpdateLine getUpdateLine() {
		return updateLine;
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
			menu(node, state).show(on, at.x, at.y);
		}
	}

	/** @return the menu of a right-click on a state, or on a node's name. @param state -1 for the name */
	JPopupMenu menu(Node node, int state) {
		JPopupMenu menu = new JPopupMenu();
		TreeVariable variable = (TreeVariable) node;
		if (state >= 0) {
			Observation is = Observation.is(state), now = updates.getObservations().get(variable);
			String key = is.equals(now) ? "stateTakeBack" : "stateObserve";
			JMenuItem observe = new JMenuItem(MessageFormat.format(words.getString(key), node.getStateAt(state)));
			observe.setName(key);
			observe.addActionListener(e -> toggle(node, is));
			menu.add(observe);
			JMenuItem not = new JCheckBoxMenuItem(words.getString("stateNot"), now != null && now.getExcluded().contains(state));
			not.setName("stateNot");
			not.addActionListener(e -> toggleNot(node, state));
			menu.add(not);
		}
		ModelHeader.item(menu, "stateUncertain", words, null, () -> askUncertain(variable));
		List<Node> selected = canvas.getSelectedNodes();
		if (selected.size() > 1 && selected.contains(node)) {
			menu.addSeparator();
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

	/** The user selected a node, or none. In a narrow window the panel waits for the button <i>Details</i>, because it would cover the canvas. */
	private void selected() {
		if (!canvas.getSelectedNodes().equals(selectedAtNotice)) {
			hideNotice();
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
			panel.setTitle(null, canvas.getSelectionText());
			list.getNodeList().setSelectedNode(null);
			return;
		}
		details.setNode(node);
		if (node != null) {
			panel.setTitle(NodeShape.of(node), shown.getName(node));
		} else {
			panel.setTitle(null, window.getSingleEntityNetwork().getName());
		}
		if (list.getNodeList().getSelectedNode() != node) {
			list.getNodeList().setSelectedNode(node);
		}
	}

	// ---- texts

	PercentText getPercentText() {
		return window.getPercentText();
	}

	/** @return the most likely state and its number, as <i>yes 70.2%</i> */
	String getMostLikelyText(Node node) {
		int state = shown.getMostLikely(node);
		return state < 0 ? "" : node.getStateAt(state) + "  " + getPercentText().format(shown.getBelief(node, state));
	}

	/** @return <i>yes</i>, <i>not yes</i>, <i>not low, not high</i>, <i>3 states ruled out</i> or <i>uncertain</i> */
	String getObservationText(Node node, Observation observation) {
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
		window.setUpdating(closed);
	}

	@Override
	public void showWait(BeliefUpdates.Wait wait) {
		window.showWait(wait);
	}

	@Override
	public void beliefsChanged() {
		if (!open) {
			return;
		}
		hideNotice();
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
		if (updates.isOutOfDate()) {
			parts.add(words.getString("beliefsNotCounted"));
		} else if (updates.getUpdateNanos() >= 0) {
			notice = algorithm.getStatusNotice(); // sampling that stopped early says so in the place of the time (#4259)
			if (notice != null) {
				parts.add(notice.text());
			} else if (!parts.isEmpty()) {
				parts.add(MessageFormat.format(words.getString("calculatedBy"), algorithm.getClass() == JunctionTreeAlgorithm.class
						? words.getString("calculatedJunctionTree") : algorithm.getName(),
						secondsText(updates.getUpdateNanos() / 1e9, Locale.getDefault())));
			}
		}
		if (!parts.isEmpty()) {
			say(String.join(" \u00b7 ", parts), notice == null ? null : notice.explanation());
		}
	}

	/** @return <i>0.02</i>, <i>&lt;0.01</i> for less, and one decimal from 10 seconds on */
	static String secondsText(double seconds, Locale locale) {
		return seconds < 0.01 ? "<" + String.format(locale, "%.2f", 0.01) : String.format(locale, seconds < 9.995 ? "%.2f" : "%.1f", seconds);
	}

	private void refresh() {
		showUpdateLine();
		list.refresh();
		showSelected();
	}

	@Override
	public void unusable(TreeVariable node, Observation observation, RuntimeException why) {
		say(BeliefUpdates.getReason(node, observation, why));
	}

	@Override
	public void refused(TreeVariable node, Observation observation, ImpossibleEvidenceException why) {
		String name = shown.getName(node), what;
		if (observation.getNumber() != null) {
			what = MessageFormat.format(words.getString(observation.getNumber().isValue() ? "refusedNumber" : "refusedRange"), name,
					NumberTexts.observedCaption(observation.getNumber(), ((ProbabilisticNode) node).getNumericPart().getType()));
		} else if (observation.getLikelihood() != null) {
			what = MessageFormat.format(words.getString("refusedUncertain"), name);
		} else if (observation.getExcluded().size() > 1) {
			what = name + ": " + getExcludedText(node, observation);
		} else {
			what = MessageFormat.format(words.getString(observation.isNot() ? "refusedStateNot" : "refusedState"), name,
					node.getStateAt(observation.getState()));
		}
		say(MessageFormat.format(words.getString(why.isTooImprobable() ? "refusedTooUnlikely" : "refusedImpossible"), what));
	}

	@Override
	public void failed(Throwable why) {
		window.getController().getSENController().getErrorReporter().showError(words.getString("error"),
				why.getMessage() == null ? why.toString() : why.getMessage());
	}

	/** Later, because the algorithm also writes to the status line when it ends, on this thread but later (#2988). */
	private void say(String text) {
		say(text, null);
	}

	/** @param explanation for the tooltip; may be null */
	private void say(String text, String explanation) {
		boolean first = toSay == null;
		toSay = text;
		toExplain = explanation;
		if (first) { // of what comes together, only the last text counts: a refusal takes the place of the step
			SwingUtilities.invokeLater(() -> {
				String last = toSay;
				toSay = null;
				window.setStatus(last, toExplain);
			});
		}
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

		/** Only when there is evidence that changed something. */
		@Override
		public double getBeliefBefore(Node node, int state) {
			float[] before = updates.getCounted().isEmpty() || !updates.isBeforeEvidenceKnown() ? null : updates.getBeliefsBeforeEvidence((TreeVariable) node);
			return before == null ? Double.NaN : before[state];
		}

		/** Green means observed <i>and counted</i>. */
		@Override
		public boolean isObserved(Node node, int state) {
			return Observation.is(state).equals(observations.get(node)) && updates.isCounted((TreeVariable) node);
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
