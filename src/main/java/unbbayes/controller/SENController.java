package unbbayes.controller;

import java.awt.Component;
import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ComponentEvent;
import java.awt.event.ComponentListener;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import java.util.stream.Collectors;

import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.SwingUtilities;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.undo.UndoableEdit;

import unbbayes.io.FileEvidence;
import unbbayes.actions.NumberOrStates;
import unbbayes.gui.ExplanationProperties;
import unbbayes.gui.NetworkWindow;
import unbbayes.gui.continuous.ContinuousNormalDistributionPane;
import unbbayes.gui.table.CptTableStyle;
import unbbayes.gui.table.GUIPotentialTableFactoryImpl;
import unbbayes.gui.table.GUIPotentialTableImpl;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.IGUIPotentialTableFactory;
import unbbayes.gui.table.ReplaceTextCellEditor;
import unbbayes.gui.util.SwingThreads;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.Network;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.StateOrder;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.bn.TableCheck;
import unbbayes.prs.bn.TablesRefusedException;
import unbbayes.prs.bn.inference.extension.edge.IEdgeStrengthAlgorithm;
import unbbayes.prs.bn.numeric.DistributionRefusedException;
import unbbayes.prs.bn.numeric.NumericEdit;
import unbbayes.prs.bn.numeric.NumericFinding;
import unbbayes.prs.bn.numeric.NumericModelException;
import unbbayes.prs.bn.numeric.NumericPart;
import unbbayes.prs.bn.numeric.TableTooLargeException;
import unbbayes.prs.bn.resources.BnResources;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.hybridbn.CNNormalDistribution;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.prs.id.DecisionNode;
import unbbayes.prs.id.UtilityNode;
import unbbayes.util.ApplicationPropertyHolder;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;
import unbbayes.gui.option.JunctionTreeAlgorithmGUIListener;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.StatusNotice;

public class SENController {

	private NetworkWindow screen;

	private SingleEntityNetwork singleEntityNetwork;

	private NumberFormat df;

	public enum InferenceAlgorithmEnum {
    	JUNCTION_TREE,
    	LIKELIHOOD_WEIGHTING,
    	GIBBS,
    	GAUSSIAN_MIXTURE
    }
	
    // TODO ROMMEL - CHANGE THIS!! NEW MODELING!!
	private IInferenceAlgorithm inferenceAlgorithm = new JunctionTreeAlgorithm();

	private int counterForNodeName = 0;

	private boolean isToGroupCPTHeaders = true;
	
	private IGUIPotentialTableFactory guiPotentialTableFactory;// = new GUIPotentialTableFactoryImpl(null);

	public IInferenceAlgorithm getInferenceAlgorithm() {
		return inferenceAlgorithm;
	}

	/**
	 * If the network is compiled, it is compiled again with this algorithm, and its evidence is entered again (#4295). Uncertain
	 * evidence is taken back if the new algorithm means something else by its numbers, and a message names the nodes (#4289).
	 * It is propagated too, unless that would change the network: then it waits for the user to do it.
	 * If it can't be compiled, a message says why, and the window goes back to edit mode. The options change the object that
	 * is in use, so the same object counts as another algorithm.
	 */
	public void setInferenceAlgorithm(IInferenceAlgorithm inferenceAlgorithm) {
		if (inferenceAlgorithm != null && tookNewProbabilities != null && screen != null && screen.isCompiled()) {
			compileWith(inferenceAlgorithm);
			return;
		}
		this.inferenceAlgorithm = inferenceAlgorithm;
		if (inferenceAlgorithm != null && inferenceAlgorithm.getNetwork() == singleEntityNetwork && singleEntityNetwork != null) {
			tookNewProbabilities = inferenceAlgorithm.takesNewProbabilities(); // a program compiled it, and shows it here
		}
	}

	/**
	 * What the numbers of uncertain evidence have meant since the network was compiled; null before that. The algorithm can't be
	 * asked later: the options change the object that is in use, before they set it.
	 */
	private Boolean tookNewProbabilities;

	private void compileWith(IInferenceAlgorithm wanted) {
		AlgorithmChange change = new AlgorithmChange(wanted, getEvidence(), Collections.<TreeVariable, Observation>emptyMap());
		change.begin();
		try {
			change.compile();
		} catch (Exception e) {
			change.failed(e);
			return;
		}
		change.compiled();
	}

	/**
	 * Like {@link #setInferenceAlgorithm(IInferenceAlgorithm)} for a compiled network, but compiles it on a thread of its own, as
	 * {@link CompilationThread} does: the window takes no input until it is done (#2989). If the new algorithm can't compile it, a
	 * message says why, and the one from before calculates the network and its evidence again. Call on the event dispatch thread.
	 * @param waiting what the user observed and the beliefs don't count yet. It waits after the change too
	 */
	public void changeInferenceAlgorithm(IInferenceAlgorithm wanted, Map<TreeVariable, Observation> waiting) {
		IInferenceAlgorithm before = getInferenceAlgorithm();
		EnteredEvidence evidence = getEvidence();
		AlgorithmChange change = new AlgorithmChange(wanted, evidence, waiting);
		screen.setCompiling(true);
		Thread thread = new Thread(() -> {
			try {
				// the options have changed the object itself if it is the same: then there is nothing to go back to
				if (!compileInBackground(change, wanted == before) && wanted != before) {
					compileInBackground(new AlgorithmChange(before, evidence, waiting), true);
				}
			} finally {
				SwingThreads.runAndWait(() -> screen.setCompiling(false));
			}
		}, "progress");
		CompilationThread.t = thread;
		thread.start();
	}

	/** @param last whether the window goes back to edit mode if it fails. @return whether the network is compiled */
	private boolean compileInBackground(AlgorithmChange change, boolean last) {
		try {
			SwingThreads.runAndWait(change::begin);
			change.compile();
		} catch (Exception e) {
			SwingThreads.runAndWait(() -> {
				if (last) {
					change.failed(e);
				} else {
					compilationFailed(e);
				}
			});
			return false;
		}
		change.compiledInBackground();
		return true;
	}

	/**
	 * Another algorithm for the compiled network. All but {@link #compile()} and {@link #compiledInBackground()} runs on the event
	 * dispatch thread.
	 */
	private final class AlgorithmChange {
		private final IInferenceAlgorithm wanted;
		/** what is counted after it, and with what waits */
		private final EnteredEvidence entered, all;
		private final List<Node> takenBack;
		private final String reason;
		private ComponentListener[] listeners;
		private long start;

		AlgorithmChange(IInferenceAlgorithm wanted, EnteredEvidence evidence, Map<TreeVariable, Observation> waiting) {
			this.wanted = wanted;
			EnteredEvidence kept = evidence, withWaiting = evidence.withWaiting(waiting);
			List<Node> gone = Collections.<Node>emptyList();
			String why = wanted.takesNewProbabilities() ? "likelihoodsTakenBack" : "newProbabilitiesTakenBack";
			if (tookNewProbabilities != wanted.takesNewProbabilities()) {
				gone = withWaiting.getUncertain();
				kept = kept.withoutUncertain();
				withWaiting = withWaiting.withoutUncertain();
			}
			if (wanted.propagationChangesNetwork() && !withWaiting.getUncertainBesideStates().isEmpty()) {
				gone = withWaiting.getUncertainBesideStates(); // entering both would propagate, and that would change the tables
				kept = kept.withoutUncertainBesideStates();
				withWaiting = withWaiting.withoutUncertainBesideStates();
				why = "uncertainBesideStateTakenBack";
			}
			entered = kept;
			all = withWaiting;
			takenBack = gone;
			reason = why;
		}

		void begin() {
			start = System.currentTimeMillis();
			screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
			clearEvidenceNodes(); // by the algorithm that added them
			listeners = hideCompiled();
			returnToEditing(); // the algorithm of before puts the network back, while it is still the one in use (#54)
			if (wanted != getInferenceAlgorithm()) {
				forgetSteps(); // it may have no answer for them
			}
			inferenceAlgorithm = wanted;
		}

		void compile() throws Exception {
			singleEntityNetwork.resetNodesCopy();
			for (Node node : singleEntityNetwork.getNodes()) {
				if (node instanceof TreeVariable) {
					((TreeVariable) node).initMarginalList(); // an algorithm that doesn't write one leaves no old number
				}
			}
			SENController.this.compile();
		}

		void failed(Exception e) {
			screen.changeToPNEditionPane(); // the numbers of the algorithm before don't stay
			compilationFailed(e);
		}

		void compiled() {
			showCompiled();
			if (isToPropagate()) {
				propagate(this::enter);
			}
			end();
		}

		/** Like {@link #compiled()}, on another thread, and the evidence is propagated there: a sampler draws all its samples again (#2989). */
		void compiledInBackground() {
			SwingThreads.runAndWait(this::showCompiled);
			if (isToPropagate()) {
				propagateInBackground(this::enter);
			}
			SwingThreads.runAndWait(this::end);
		}

		private boolean isToPropagate() {
			return !entered.isEmpty() && !wanted.propagationChangesNetwork();
		}

		private void enter() {
			entered.enterIntoNodes(wanted);
			answer.observe(entered.getNumbers());
		}

		private void showCompiled() {
			if (steps.isEmpty()) {
				remember(); // Undo goes back to no evidence, as after Compile
			}
			compilationSucceeded(start);
			for (ComponentListener listener : listeners) {
				listener.componentShown(new ComponentEvent(screen.getNetWindowCompilation(), ComponentEvent.COMPONENT_SHOWN));
			}
			screen.getEvidenceTree().updateTree(true); // so that the old numbers aren't behind a message
			if (all.isEmpty()) {
				showFindings(false);
				remember();
				screen.getEvidenceTree().updateTree(false);
			} else if (wanted.propagationChangesNetwork()) {
				remember(); // it waits for Propagate, like evidence that was just entered: Undo couldn't bring a deleted node back
				all.enterIntoNodes(wanted);
				answer.observe(all.getNumbers());
				showFindings(false);
				screen.getEvidenceTree().updateTree(false);
				screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			}
		}

		private void end() {
			if (!all.isEmpty() && !wanted.propagationChangesNetwork() && !all.equals(entered)) {
				all.enterChangesIntoNodes(entered);
				screen.getEvidenceTree().updateTree(false);
			}
			if (!takenBack.isEmpty()) {
				String message = MessageFormat.format(resource.getString(reason), names(takenBack));
				SwingUtilities.invokeLater(() -> getErrorReporter().showInformation(resource.getString("evidenceTakenBackTitle"), broken(message)));
			}
		}
	}

	/** Tells the algorithm in use that the network goes back to what the user edits (#54). */
	public void returnToEditing() {
		if (getInferenceAlgorithm() != null) {
			getInferenceAlgorithm().returnToEditing();
		}
	}

	/**
	 * The strengths of arcs turn arcs round and change tables in the network itself, and draw it in their own way. Their option
	 * panels take that back when the compiled view is hidden, as on the way to edit mode, so they are told so here.
	 * @return the listeners to tell when the network of the next algorithm shows
	 */
	private ComponentListener[] hideCompiled() {
		Component view = screen.getNetWindowCompilation();
		ComponentListener[] listeners = view == null ? new ComponentListener[0] : view.getComponentListeners();
		for (ComponentListener listener : listeners) {
			listener.componentHidden(new ComponentEvent(view, ComponentEvent.COMPONENT_HIDDEN));
		}
		List<ComponentListener> left = view == null ? Collections.<ComponentListener>emptyList() : Arrays.asList(view.getComponentListeners());
		for (ComponentListener listener : listeners) {
			if (!left.contains(listener)) {
				view.addComponentListener(listener); // the one of the next algorithm left, because that isn't set yet
			}
		}
		if (getInferenceAlgorithm() instanceof IEdgeStrengthAlgorithm) {
			((IEdgeStrengthAlgorithm) getInferenceAlgorithm()).restoreNetBackup(true); // if no panel did it; else it does nothing
		}
		return listeners;
	}

	/** Shows an error message to the user. */
	public interface ErrorReporter {
		/**
		 * @param title title of the message
		 * @param message the message
		 */
		void showError(String title, String message);

		/**
		 * Tells the user something that isn't an error (#4289). A reporter that doesn't tell the two apart shows it as one.
		 * @param title title of the message
		 * @param message the message
		 */
		default void showInformation(String title, String message) {
			showError(title, message);
		}
	}

	/** Shows the error in a modal {@link JOptionPane}. */
	public static final ErrorReporter DIALOG_ERROR_REPORTER = new ErrorReporter() {
		public void showError(String title, String message) {
			JOptionPane.showMessageDialog(null, message, title, JOptionPane.ERROR_MESSAGE);
		}

		@Override
		public void showInformation(String title, String message) {
			JOptionPane.showMessageDialog(null, message, title, JOptionPane.INFORMATION_MESSAGE);
		}
	};

	private ErrorReporter errorReporter = DIALOG_ERROR_REPORTER;

	/** @return how {@link #compilationFailed(Exception)} reports the error */
	public ErrorReporter getErrorReporter() {
		return errorReporter;
	}

	/**
	 * @param errorReporter how {@link #compilationFailed(Exception)} reports the error;
	 * {@link #DIALOG_ERROR_REPORTER} by default. Tests set one that does not block on a
	 * modal dialog (issue #121).
	 */
	public void setErrorReporter(ErrorReporter errorReporter) {
		this.errorReporter = errorReporter;
	}

	/** Load resource file from this package */
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.controller.resources.ControllerResources.class.getName());

	/**
	 * Constructs a controller for SingleEntityNetwork.
	 * 
	 */
	public SENController(SingleEntityNetwork singleEntityNetwork,
			NetworkWindow screen) {
		
		this.singleEntityNetwork = singleEntityNetwork;
		this.screen = screen;
		df = NumberFormat.getInstance(Locale.getDefault());
		df.setMaximumFractionDigits(4);
		
		counterForNodeName = getMaxCounterForNodeName() + 1; 
		answer.setListener(() -> {
			if (screen != null && screen.getEvidenceTree() != null) {
				screen.getEvidenceTree().updateNumbers();
				screen.getGraphPane().repaint();
				screen.refreshNumber();
			}
		});
	
	}

	private int getMaxCounterForNodeName(){
		
		ArrayList<Node> nodes = this.singleEntityNetwork.getNodesCopy();
		
		int max = 0;
		int aux = 0;
		for (int i = 0; i < nodes.size(); i++)
		
		{
		    String nome = nodes.get(i).getName();
		    if (nome.matches("[A-Z][0-9]+")){
		    	aux = Integer.parseInt(nome.substring(1));
		    }
		    if (aux > max)
		        max = aux;
		}

		return max; 
	}
	
	/**
	 * Inserts a new state for a selected node
	 * @param node
	 *            The selected <code>Object <code>.
	 * @since
	 * @see		Object
	 */
	public void insertState(Node node) {
		if (node instanceof ProbabilisticNode) {
			node.appendState(unusedStateName(node, "stateProbabilisticName"));
			// TODO ROMMEL - The node class should have a listener to its change.
			// The code below is just temporary (implement NodeChangeListener)
			for (Node child : node.getChildren()) {
				if (child.getType() == Node.CONTINUOUS_NODE_TYPE) {
					((ContinuousNode)child).getCnNormalDistribution().refreshParents();
				}
			}
		} else if (node instanceof DecisionNode) {
			node.appendState(unusedStateName(node, "stateDecisionName"));
		}
		screen.setTable(makeTable(node), node);
	}

	/**
	 * Deletes the last state of a selected node
	 * 
	 * @param node
	 *            selected <code>Object <code>.
	 * @since
	 * @see		Object
	 */
	public void removeState(Node node) {
		node.removeLastState();
		// TODO ROMMEL - The node class should have a listener to its change.
		// The code below is just temporary (implement NodeChangeListener)
		for (Node child : node.getChildren()) {
			if (child.getType() == Node.CONTINUOUS_NODE_TYPE) {
				((ContinuousNode)child).getCnNormalDistribution().refreshParents();
			}
		}
		screen.setTable(makeTable(node), node);
	}
	
	/** @return the usual name of a new state, with the first number from the count of the states on that no state has */
	private String unusedStateName(Node node, String word) {
		List<String> used = new ArrayList<String>();
		for (int i = 0; i < node.getStatesSize(); i++) {
			used.add(node.getStateAt(i));
		}
		int number = node.getStatesSize();
		while (used.contains(resource.getString(word) + number)) {
			number++;
		}
		return resource.getString(word) + number;
	}

	/**
	 * Removes one state or option of a node, any of them (#2986).
	 *
	 * @param index the state, from 0
	 */
	public void removeState(Node node, int index) {
		((TreeVariable) node).removeState(index);
		for (Node child : node.getChildren()) {
			if (child.getType() == Node.CONTINUOUS_NODE_TYPE) {
				((ContinuousNode) child).getCnNormalDistribution().refreshParents();
			}
		}
		screen.setTable(makeTable(node), node);
	}

	/**
	 * Moves a state or option of a node to another place; its numbers go with it (#2986).
	 *
	 * @param from its place now, from 0
	 * @param to the place it gets, from 0
	 * @throws IllegalStateException if {@link StateOrder#canMove} says no
	 */
	public void moveState(Node node, int from, int to) {
		if (!StateOrder.canMove(node)) {
			throw new IllegalStateException("the states of " + node.getName() + " keep their order");
		}
		StateOrder.apply(singleEntityNetwork, (TreeVariable) node, StateOrder.moving(node.getStatesSize(), from, to));
		screen.setTable(makeTable(node), node);
	}

	/**
	 * Reset the beliefs for the prior probabilities.
	 */
	public void initialize() {
		if (refusesToCalculate()) {
			return;
		}
		try {
			answer.observe(Collections.<ProbabilisticNode, NumericFinding>emptyMap());
			this.getInferenceAlgorithm().reset();
			showFindings(false);
			remember();
			//by young2 (true:update, false:complie)
			screen.getEvidenceTree().updateTree(true);
		} catch (Exception e) {
			Debug.println(getClass(), "Error initializing", e);
		}
	}
	
	/**
	 * Reset the belief of the selected node.
	 */
	public void removeEvidence(Node node) {
		if (refusesToCalculate()) {
			return;
		}
		try {
			if (node != null) {
				if (node instanceof TreeVariable) {
					TreeVariable n = (TreeVariable)node;
	        		n.resetLikelihood();
	        		n.resetEvidence();
	        		if (answer.getObserved(node) != null) {
	        			answer.observe(numbersWith((ProbabilisticNode) node, null));
	        		}
	        		// uncertain evidence lives in a node of its own once propagated: the algorithm removes it too (#142, #4294)
	        		if (this.getInferenceAlgorithm() != null) {
	        			this.getInferenceAlgorithm().evidenceRemoved(node);
	        		}
	        		propagate();
	        	}
				screen.getEvidenceTree().updateTree(true);
			} else {
				JOptionPane.showMessageDialog(screen, resource.getString("noNodeSelectedError"), resource
						.getString("statusError"), JOptionPane.ERROR_MESSAGE);
			}
		} catch (Exception e) {
			Debug.println(getClass(), "Error when removing evidence", e);
		}
	}
	
	private final WindowAnswer answer = new WindowAnswer();

	/**
	 * @return whether the network of this controller was compiled by it and has this very node
	 * @since 5.0
	 */
	public boolean hasCompiled(Node node) {
		if (!answer.isCompiled()) {
			return false;
		}
		for (Node each : singleEntityNetwork.getNodes()) {
			if (each == node) {
				return true;
			}
		}
		return false;
	}

	/** @return what the window shows of its numbers, and which answers are close and not exact (#4031) */
	public WindowAnswer getAnswer() {
		return answer;
	}

	/** The text that {@link #showFindings} put in the status line, or null */
	private String impossibleOptionsStatus;

	private static String bnText(String key) {
		return ResourceController.newInstance().getBundle(BnResources.class.getName()).getString(key);
	}

	/**
	 * Call it after a propagation or a reset, before the evidence tree is updated. The tree and the status line then say which
	 * options have no expected utility, because the findings are impossible under them (#3490) or another decision comes first (#3528).
	 *
	 * A controller without a window only renews {@link #getAnswer()}: a program that calculates the network itself calls it after each calculation.
	 *
	 * @param shown true if the numbers of the network include its findings; false after a reset or if there is no answer
	 */
	public void showFindings(boolean shown) {
		if (screen == null) {
			answer.renew(singleEntityNetwork, shown);
			return;
		}
		clearFindingsStatus();
		if (enteredStatus != null && enteredStatus.equals(screen.getStatus().getText())) {
			screen.setStatus(compiledStatus); // this evidence isn't only that of the file any more
		}
		String before = screen.getStatus().getText();
		if (before != null && !signs.isEmpty() && before.endsWith(signs)) {
			before = before.substring(0, before.length() - signs.length());
			screen.setStatus(before);
		}
		answer.renew(singleEntityNetwork, shown);
		screen.getEvidenceTree().setFindingsShown(shown);
		impossibleOptionsStatus = screen.getEvidenceTree().getImpossibleOptionsText();
		if (impossibleOptionsStatus != null) {
			screen.setStatus(impossibleOptionsStatus);
		} else {
			// the notice of the calculation before this one goes
			showResult(before != null && before.equals(noticeStatus) ? statusUnderNotice : before);
		}
		screen.refreshNumber();
	}

	/** the notice in the status line, as it was last written, and the text that would be there without it (#4259) */
	private String noticeStatus, statusUnderNotice;

	/**
	 * Writes the status line after a calculation: if the algorithm has something to say about it, that comes in the place of the
	 * text (#4259). What the signs mean comes after it.
	 */
	private void showResult(String text) {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		StatusNotice notice = algorithm == null ? null : algorithm.getStatusNotice();
		noticeStatus = notice == null ? null : notice.text();
		statusUnderNotice = text;
		screen.setStatus((notice == null ? text : notice.text()) + signs(), notice == null ? null : notice.explanation());
	}

	/** the part of the status text that explains the signs ! and \u2248, as it was last written */
	private String signs = "";

	/** @return what each sign means that stands before a number now: ! and \u2248 */
	public List<String> getSignTexts() {
		List<String> texts = new ArrayList<String>();
		if (answer.isAnyWide()) {
			texts.add(ResourceController.RS_GUI.getString("wideNotRight"));
		}
		if (answer.isAnyClose()) {
			texts.add(ResourceController.RS_GUI.getString("closeNotExact"));
		}
		return texts;
	}

	/** @return what the signs mean that stand before a number now, for the end of the status text; empty if there is none */
	private String signs() {
		signs = getSignTexts().stream().map(text -> " \u00b7 " + text).collect(Collectors.joining());
		return signs;
	}

	/** Takes back the status texts about the findings: no answer (#2923), or impossible options (#3490). */
	private void clearFindingsStatus() {
		String status = screen.getStatus().getText();
		if (bnText("statusWithoutFindings").equals(status) || impossibleOptionsStatus != null && impossibleOptionsStatus.equals(status)) {
			screen.setStatus(resource.getString("statusReady"));
		}
	}

	/**
	 * Before anything of a compiled network is calculated again: tells the user if the algorithm can't do it (#3847).
	 * @return true if so. Then nothing may change
	 */
	private boolean refusesToCalculate() {
		return refuses(getInferenceAlgorithm(), "distributionRefusedPropagate");
	}

	/**
	 * Before another algorithm is chosen: if the network is compiled and that one can't calculate it, tells the user (#3847).
	 * @return true if so. Then the one that is chosen has to stay
	 */
	public boolean refusesChoice(IInferenceAlgorithm wanted) {
		IInferenceAlgorithm now = getInferenceAlgorithm();
		return screen.isCompiled() && refuses(wanted, now != null && now.getClass() == JunctionTreeAlgorithm.class
				? "distributionRefusedChoose" : "distributionRefusedCompile");
	}

	private boolean refuses(IInferenceAlgorithm algorithm, String whatToDo) {
		try {
			DistributionRefusedException.check(singleEntityNetwork, algorithm);
			return false;
		} catch (DistributionRefusedException e) {
			getErrorReporter().showError(resource.getString("statusError"), refusal(e, whatToDo));
			return true;
		}
	}

	/** @return the message and the line that fits the place, both broken for a message box, which doesn't do that */
	private static String refusal(DistributionRefusedException e, String whatToDo) {
		String junctionTree = new JunctionTreeAlgorithm().getName(); // as the options show it
		return broken(e.getMessage()) + "\n\n" + broken(MessageFormat.format(resource.getString(whatToDo), junctionTree));
	}

	/** @return the text with a line break before the word that would pass 80 characters */
	private static String broken(String text) {
		StringBuilder ret = new StringBuilder();
		int length = 0;
		for (String word : text.split(" ")) {
			if (length > 0 && length + 1 + word.length() > 80) {
				ret.append('\n');
				length = 0;
			} else if (length > 0) {
				ret.append(' ');
				length++;
			}
			ret.append(word);
			length += word.length();
		}
		return ret.toString();
	}

	/** The evidence behind each answer so far, for <i>Undo</i> (#4031), and which of them shows. Compiling starts it again. */
	private final List<EnteredEvidence> steps = new ArrayList<EnteredEvidence>();
	/** For each of {@link #steps}, what was changed in the network on the way to it from the one before; null for nothing. */
	private final List<AddedSteps> changes = new ArrayList<AddedSteps>();
	private int step;
	/** true if the evidence has no answer, so that the window shows the beliefs without it */
	private boolean failed;
	private boolean refusedAsTooLarge;

	/** So many steps can be taken back. */
	private static final int MOST_STEPS = 100;
	/** Steps are cut so many times at most; two or three were enough in all examples. */
	private static final int MOST_ROUNDS = 6;

	/** Propagates all evidence, also what was observed of numbers. The nodes then have the beliefs; nothing is shown yet. */
	private void calculate() {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		answer.getObserved().keySet().forEach(NumberRefusals::checkDecided);
		if (algorithm instanceof JunctionTreeAlgorithm && ((JunctionTreeAlgorithm) algorithm).isPropagationLong()) {
			LongPropagation.run((JunctionTreeAlgorithm) algorithm, screen, this::calculate); // can take a while (#3494)
		} else {
			calculate(() -> false);
		}
		if (!answer.getObserved().isEmpty()) {
			String probability = answer.writeProbability(Locale.getDefault()); // the status line has the one of the other evidence alone
			screen.setStatus(probability == null ? resource.getString("statusReady")
					: resource.getString("statusEvidenceProbabilistic") + probability);
		}
	}

	/** If it is canceled, the nodes have the beliefs from before it: the first step writes those without the observed numbers. */
	private void calculate(BooleanSupplier canceled) {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		Map<TreeVariable, float[]> beliefs = beliefs();
		try {
			algorithm.propagate();
			JunctionTreeAlgorithm.checkEvidence(algorithm);
			if (!answer.getObserved().isEmpty()) {
				answer.calculate(singleEntityNetwork, (JunctionTreeAlgorithm) algorithm, canceled);
			}
		} catch (CancellationException e) {
			beliefs.forEach(SENController::setBeliefs);
			throw e;
		}
	}

	/** Puts the beliefs from before any evidence into the nodes. The findings stay. */
	private void showWithoutEvidence() {
		for (Node node : singleEntityNetwork.getNodesCopy()) {
			if (node instanceof TreeVariable) {
				TreeVariable variable = (TreeVariable) node;
				variable.restoreMarginal();
				if (variable.hasEvidence() && !variable.hasLikelihood() && variable.getVectorFinding() == null) {
					variable.addFinding(variable.getEvidence(), variable.isNegativeFinding());
				}
			}
		}
	}

	/** @return why this can't be observed of the number, whatever else is known; null if only a calculation can tell */
	public String whyNever(ProbabilisticNode number, NumericFinding finding) {
		return NumberRefusals.check(number, finding, answer);
	}

	/** @return whether the last {@link #observe} was refused because the ends of the range would make a table too large */
	public boolean isRefusedAsTooLarge() {
		return refusedAsTooLarge;
	}

	private Map<ProbabilisticNode, NumericFinding> numbersWith(ProbabilisticNode number, NumericFinding finding) {
		Map<ProbabilisticNode, NumericFinding> all = new LinkedHashMap<ProbabilisticNode, NumericFinding>(answer.getObserved());
		all.remove(number); // a new one comes last
		if (finding != null) {
			all.put(number, finding);
		}
		return all;
	}

	/**
	 * Observes a number in the compiled window, and shows the beliefs that follow from it and all other evidence (#4031).
	 * @param finding its value or a range, in the place of what was observed of it before; null takes that back
	 * @return null if that is what the window shows now. Else why the finding isn't used, in words for the user: then the evidence and
	 *         the beliefs are as before
	 */
	public String observe(ProbabilisticNode number, NumericFinding finding) {
		String refusal = finding == null ? null : NumberRefusals.check(number, finding, answer);
		refusedAsTooLarge = false;
		if (refusal != null) {
			return refusal;
		}
		if (refusesToCalculate()) {
			return resource.getString("statusError");
		}
		Map<ProbabilisticNode, NumericFinding> before = answer.getObserved();
		ObservedNumbers calculation = answer.getCalculation();
		String status = screen.getStatus().getText();
		Map<TreeVariable, float[]> beliefs = beliefs();
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {
			answer.observe(numbersWith(number, finding));
			calculate();
		} catch (RuntimeException e) {
			Debug.println(getClass(), "This wasn't observed", e);
			answer.goBack(before, calculation);
			refusedAsTooLarge = e instanceof TableTooLargeException;
			beliefs.forEach(SENController::setBeliefs);
			screen.setStatus(status);
			return e instanceof CancellationException ? resource.getString("fitCanceled") : NumberRefusals.textOf(e, number, finding);
		} finally {
			screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}
		showFindings(true);
		remember();
		screen.getEvidenceTree().updateTree(false);
		return null;
	}

	private Map<TreeVariable, float[]> beliefs() {
		Map<TreeVariable, float[]> all = new LinkedHashMap<TreeVariable, float[]>();
		for (Node node : singleEntityNetwork.getNodesCopy()) {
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

	private static void setBeliefs(TreeVariable node, float[] beliefs) {
		for (int i = 0; i < beliefs.length; i++) {
			node.setMarginalAt(i, beliefs[i]);
		}
	}

	/** @return all evidence in the window, also what waits to be propagated (#4361) */
	public EnteredEvidence getEvidence() {
		return EnteredEvidence.ofAll(singleEntityNetwork, getInferenceAlgorithm(), answer.getObserved());
	}

	/** @return the nodes of the network without those that the algorithm added for uncertain evidence, which users don't see (#4361) */
	public List<Node> getOwnNodes() {
		List<Node> own = new ArrayList<Node>(singleEntityNetwork.getNodes());
		own.removeAll(EnteredEvidence.addedNodes(singleEntityNetwork));
		return own;
	}

	/**
	 * Like {@link #showOnly(EnteredEvidence)}, for evidence without "not this state" and uncertain evidence.
	 * @param states the index of the observed state of each of these nodes
	 * @param numbers what is observed of numbers
	 */
	public void showOnly(Map<? extends Node, Integer> states, Map<ProbabilisticNode, NumericFinding> numbers) {
		EnteredEvidence wanted = getEvidence();
		for (Node node : wanted.getNodes()) {
			wanted = wanted.without(node);
		}
		for (Map.Entry<? extends Node, Integer> each : states.entrySet()) {
			wanted = wanted.with((TreeVariable) each.getKey(), Observation.is(each.getValue()));
		}
		for (Map.Entry<ProbabilisticNode, NumericFinding> each : numbers.entrySet()) {
			wanted = wanted.with(each.getKey(), each.getValue());
		}
		showOnly(wanted);
	}

	/**
	 * Puts this evidence in the place of all other, and shows the beliefs that follow from it. If there is no answer, the window
	 * keeps the evidence that it had (#4361).
	 * @param wanted {@link #getEvidence()}, or made from it
	 * @throws RuntimeException if there is no answer; {@link NumericModelException} if a finding can't be used
	 */
	public void showOnly(EnteredEvidence wanted) {
		EnteredEvidence before = getEvidence();
		Map<TreeVariable, float[]> beliefs = beliefs();
		boolean wasFailed = failed;
		try {
			answer.observe(Collections.<ProbabilisticNode, NumericFinding>emptyMap());
			wanted.enter(getInferenceAlgorithm());
			wanted.getNumbers().forEach((number, finding) -> {
				String refusal = NumberRefusals.check(number, finding, answer);
				if (refusal != null) {
					throw new NumericModelException(refusal);
				}
			});
			answer.observe(wanted.getNumbers());
			calculate();
		} catch (CancellationException e) {
			putBack(before, beliefs, wasFailed); // without calculating it, which could be canceled too (#4649)
			screen.getEvidenceTree().updateTree(false);
			throw e;
		} catch (RuntimeException e) {
			showAgain(before);
			throw e;
		}
		showFindings(true);
		remember();
		screen.getEvidenceTree().updateTree(false);
	}

	/** After other evidence had no answer. If this has none either, the window goes back to the last answer, or to no evidence. */
	private void showAgain(EnteredEvidence before) {
		if (!steps.isEmpty() && steps.get(step).equals(before)) {
			go(step);
			return;
		}
		try {
			before.enter(getInferenceAlgorithm()); // some of it waited to be propagated, or a sampler has no steps
			answer.observe(before.getNumbers());
			calculate();
			showFindings(!before.isEmpty());
			remember();
		} catch (RuntimeException e) {
			Debug.println(getClass(), "The evidence from before has no answer", e);
			if (!steps.isEmpty()) {
				go(step);
				return;
			}
			answer.observe(Collections.<ProbabilisticNode, NumericFinding>emptyMap());
			getInferenceAlgorithm().reset();
			showFindings(false);
			remember(); // or a copy of the window would get evidence that is gone (#2991)
		}
		screen.getEvidenceTree().updateTree(false);
	}

	/** The evidence of the file that was opened, until the network is compiled for the first time (#4119). */
	private FileEvidence fileEvidence = FileEvidence.none();

	/** What the status line says after {@link #enterFileEvidence()}, and what it said before, which the next change of the evidence puts back. */
	private String enteredStatus, compiledStatus;

	/** how many findings of the file {@link #enteredStatus} speaks of; 0 if it says something else */
	private int fileFindings;

	/** @return how many findings of the file the status line still speaks of, else 0 */
	public int getFileFindingsInStatus() {
		return enteredStatus != null && enteredStatus.equals(screen.getStatus().getText()) ? fileFindings : 0;
	}

	/** @return the evidence that {@link #enterFileEvidence()} will enter; empty after it, and if the file had none */
	public FileEvidence getFileEvidence() {
		return fileEvidence;
	}

	/** @param evidence what {@link #enterFileEvidence()} enters after the first compilation */
	public void setFileEvidence(FileEvidence evidence) {
		this.fileEvidence = evidence;
	}

	/**
	 * Enters the evidence that the file of this network has, once: the window calls it when it shows the compiled network, and only
	 * the first time does something (#4119). From then on it is evidence like any other: <i>Undo</i> and <i>Reset</i> take it back.
	 * If its findings are impossible together, none is entered. A message says what wasn't entered.
	 */
	public void enterFileEvidence() {
		enterEvidence();
		sayCopySettings();
	}

	private void enterEvidence() {
		if (copiedEvidence != null) {
			enterCopiedEvidence();
			return;
		}
		FileEvidence evidence = fileEvidence;
		fileEvidence = FileEvidence.none();
		if (evidence.isEmpty()) {
			return;
		}
		List<String> problems = new ArrayList<String>();
		List<Node> gone = new ArrayList<Node>();
		List<Node> unclear = new ArrayList<Node>();
		int entered = 0;
		boolean takesLikelihoods = getInferenceAlgorithm() instanceof JunctionTreeAlgorithm
				&& !getInferenceAlgorithm().takesNewProbabilities();
		for (Node node : evidence.getNodes()) {
			if (!evidence.fits(node, singleEntityNetwork)) {
				gone.add(node);
			} else if (evidence.getState(node) < 0 && !takesLikelihoods) {
				unclear.add(node); // the numbers would mean something else, or nothing
			} else {
				evidence.enter(node);
				entered++;
			}
		}
		if (!gone.isEmpty()) {
			problems.add(MessageFormat.format(resource.getString("fileEvidenceGone"), gone.size(), names(gone)));
		}
		if (!unclear.isEmpty()) {
			problems.add(MessageFormat.format(resource.getString("fileEvidenceUnclear"), names(unclear), new JunctionTreeAlgorithm().getName()));
		}
		if (entered > 0 && getInferenceAlgorithm().propagationChangesNetwork()) {
			showFindings(false); // it waits, as in enterCopiedEvidence: opening a file never changes the network (#2989)
			sayThatEvidenceWaits("fileEvidenceWaits");
			screen.getEvidenceTree().updateTree(false);
		} else if (entered > 0) {
			String problem = calculateFileEvidence(entered);
			if (problem != null) {
				problems.add(problem);
			}
		}
		if (!problems.isEmpty()) {
			problems.replaceAll(SENController::broken);
			SwingUtilities.invokeLater(() -> getErrorReporter().showError(resource.getString("fileEvidenceTitle"),
					String.join("\n\n", problems))); // later, so that the compiled network shows behind it
		}
	}

	/** What the status line of a copy says about its algorithm after the first compilation (#4415); null for nothing. */
	private String copyNotice;

	/** Puts {@link #copyNotice} before the status text, once. The next change of the evidence takes it away. */
	private void sayCopySettings() {
		if (copyNotice == null) {
			return;
		}
		String status = screen.getStatus().getText();
		if (!status.equals(enteredStatus)) {
			compiledStatus = status;
		} // else it says that the evidence waits, and goes with this notice at the next change of the evidence
		enteredStatus = copyNotice + " " + status;
		fileFindings = 0;
		copyNotice = null;
		screen.setStatus(enteredStatus, screen.getStatus().getToolTipText());
	}

	/**
	 * The settings of an algorithm don't go over to a copy, and a plug-in's may have any. Only the junction tree of Core has none
	 * but the meaning of uncertain evidence, which does go over.
	 * @param used the algorithm of the copy
	 * @return what the copy says about that; null if there is nothing to say
	 */
	private String noticeForCopy(IInferenceAlgorithm used) {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		if (algorithm == null || algorithm.getClass() == JunctionTreeAlgorithm.class) {
			return null;
		}
		return used.getClass() == algorithm.getClass()
				? MessageFormat.format(resource.getString("copyUsualSettings"), algorithm.getName())
				: MessageFormat.format(resource.getString("copyOtherAlgorithm"), used.getName(), algorithm.getName());
	}

	/** The evidence of the window that this one is a copy of, until this network is compiled for the first time (#2991). */
	private EnteredEvidence copiedEvidence;
	/** The part of {@link #copiedEvidence} that the beliefs of the original include. The rest waits there, so it waits here too. */
	private EnteredEvidence copiedCounted;

	private void enterCopiedEvidence() {
		EnteredEvidence all = copiedEvidence;
		// an algorithm that changes the network waits for Propagate with all of it, as in compileWith
		EnteredEvidence counted = getInferenceAlgorithm().propagationChangesNetwork() ? EnteredEvidence.none() : copiedCounted;
		forgetCopiedEvidence();
		if (!counted.isEmpty()) {
			propagate(() -> {
				counted.enterIntoNodes(getInferenceAlgorithm());
				answer.observe(counted.getNumbers());
			});
			if (!all.equals(counted)) {
				all.enterChangesIntoNodes(counted);
				screen.getEvidenceTree().updateTree(false);
			}
			return;
		}
		all.enterIntoNodes(getInferenceAlgorithm());
		if (!all.getUncertainBesideStates().isEmpty()) {
			showWithoutEvidence(); // entering both in one node propagates
		}
		answer.observe(all.getNumbers());
		showFindings(false);
		if (!all.isEmpty() && getInferenceAlgorithm().propagationChangesNetwork()) {
			sayThatEvidenceWaits("fileEvidenceWaits");
		}
		screen.getEvidenceTree().updateTree(false);
	}

	/** Writes it in the status line, where it stays until the next change of the evidence, see {@link #showFindings}. */
	private void sayThatEvidenceWaits(String key) {
		compiledStatus = screen.getStatus().getText();
		enteredStatus = resource.getString(key);
		fileFindings = 0;
		screen.setStatus(enteredStatus);
	}

	private void forgetCopiedEvidence() {
		copiedEvidence = null;
		copiedCounted = null;
	}

	/** The evidence behind the beliefs that show, for an algorithm without {@link #steps}; null if this window didn't calculate them. */
	private EnteredEvidence countedWithoutSteps;

	/** @return the part of the evidence that the beliefs include, as far as this window knows */
	private EnteredEvidence countedOf(EnteredEvidence all) {
		if (failed) {
			return EnteredEvidence.none(); // the window shows the beliefs without it
		}
		EnteredEvidence counted = !(getInferenceAlgorithm() instanceof JunctionTreeAlgorithm) ? countedWithoutSteps
				: steps.isEmpty() ? null : steps.get(step);
		return counted == null ? all : counted;
	}

	/**
	 * Gives the window of a copy of this network the same evidence (#2991): what is entered here, or what the file has as long as
	 * this network wasn't compiled. The copy enters it when it shows its compiled network. It also gets an algorithm of the same
	 * kind, so that the two answers can be compared. If that can't be made, the copy keeps its own, and uncertain evidence stays
	 * out where its numbers would mean something else. The status line of the copy says if it has another algorithm, or the usual
	 * settings of the same one (#4415): after the compilation, or right away if there is none yet.
	 * @param copy the controller of the copy, whose nodes have the same names and states
	 */
	public void copyEvidenceTo(SENController copy) {
		copy.fileEvidence = fileEvidence.forCopy(singleEntityNetwork, copy.singleEntityNetwork);
		IInferenceAlgorithm same = copy.newAlgorithmLike(getInferenceAlgorithm());
		if (same != null) {
			copy.inferenceAlgorithm = same;
		}
		String notice = noticeForCopy(copy.getInferenceAlgorithm());
		if (screen.isCompiled()) {
			copy.copyNotice = notice;
		} else if (notice != null) {
			copy.screen.setStatus(notice); // the user can still change the settings before compiling
		}
		if (screen.isCompiled()) {
			EnteredEvidence here = EnteredEvidence.ofAll(singleEntityNetwork, getInferenceAlgorithm(), answer.getObserved());
			EnteredEvidence counted = countedOf(here);
			if (copy.getInferenceAlgorithm().takesNewProbabilities() != getInferenceAlgorithm().takesNewProbabilities()) {
				List<Node> left = here.getUncertain();
				here = here.withoutUncertain();
				counted = counted.withoutUncertain();
				if (!left.isEmpty()) {
					String reason = getInferenceAlgorithm().takesNewProbabilities() ? "newProbabilitiesTakenBack" : "likelihoodsTakenBack";
					String message = MessageFormat.format(resource.getString(reason), names(left));
					SwingUtilities.invokeLater(() -> getErrorReporter().showInformation(resource.getString("evidenceTakenBackTitle"), broken(message)));
				}
			}
			if (!here.isEmpty() || !counted.isEmpty()) {
				copy.copiedEvidence = here.forCopy(copy.singleEntityNetwork);
				copy.copiedCounted = counted.forCopy(copy.singleEntityNetwork);
			}
		}
	}

	/** @return a new object of the same class, which counts uncertain evidence the same way; null if it can't be made */
	private IInferenceAlgorithm newAlgorithmLike(IInferenceAlgorithm algorithm) {
		try {
			IInferenceAlgorithm same = null;
			if (algorithm.getClass() != JunctionTreeAlgorithm.class) {
				// its option panel listens to it (#54), and sets it up: absorption is one of a class that does more than that (#3001)
				same = screen.getOfferedAlgorithm(algorithm.getClass());
			}
			if (same == null) {
				same = algorithm.getClass().getDeclaredConstructor().newInstance();
			}
			if (same instanceof JunctionTreeAlgorithm) {
				((JunctionTreeAlgorithm) same).setLikelihoodExtractor(((JunctionTreeAlgorithm) algorithm).getLikelihoodExtractor());
			}
			return same.takesNewProbabilities() == algorithm.takesNewProbabilities() ? same : null; // throws if it lacks one that it wraps
		} catch (ReflectiveOperationException | RuntimeException | LinkageError e) { // a plug-in's may need more than a constructor
			Debug.println(SENController.class, "The copy keeps the usual algorithm instead of " + algorithm, e);
			return null;
		}
	}

	/** @return why there is no answer, and then the window has no evidence; null if all went well */
	private String calculateFileEvidence(int entered) {
		String problem = null;
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {
			calculate();
		} catch (CancellationException e) {
			// not a failure: the findings stay, and wait for the next propagation (#4649)
			showFindings(false);
			screen.setStatus(resource.getString("fitCanceled"));
			screen.getEvidenceTree().updateTree(false);
			return null;
		} catch (RuntimeException e) {
			Debug.println(getClass(), "Error when propagating the evidence of the file", e);
			getInferenceAlgorithm().reset(); // leave the window at the priors, not half-propagated
			problem = e instanceof ImpossibleEvidenceException ? resource.getString("fileEvidenceImpossible")
					: MessageFormat.format(resource.getString("fileEvidenceFailed"), e.getMessage() == null ? e.toString() : e.getMessage());
		} finally {
			screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}
		showFindings(problem == null);
		if (problem == null && impossibleOptionsStatus == null) {
			compiledStatus = screen.getStatus().getText();
			enteredStatus = MessageFormat.format(resource.getString("fileEvidenceEntered"), entered) + " " + compiledStatus;
			fileFindings = entered;
			screen.setStatus(enteredStatus, screen.getStatus().getToolTipText());
		}
		remember();
		screen.getEvidenceTree().updateTree(problem != null);
		return problem;
	}

	private static String names(List<Node> nodes) {
		return nodes.stream().map(Node::getName).collect(Collectors.joining(", "));
	}

	/** Remembers the evidence of the answer that shows now, unless it is the same as before. */
	private void remember() {
		failed = false;
		if (!(getInferenceAlgorithm() instanceof JunctionTreeAlgorithm)) {
			forgetSteps();
			countedWithoutSteps = EnteredEvidence.ofAll(singleEntityNetwork, getInferenceAlgorithm(), answer.getObserved());
			return;
		}
		EnteredEvidence now = EnteredEvidence.of(singleEntityNetwork, (JunctionTreeAlgorithm) getInferenceAlgorithm(), answer.getObserved());
		if (steps.isEmpty()) {
			step = 0;
		} else if (steps.get(step).equals(now)) {
			return;
		} else {
			step++;
		}
		addStep(now, null);
	}

	/** Puts it at {@link #step}, in the place of all that was undone. */
	private void addStep(EnteredEvidence evidence, AddedSteps change) {
		steps.subList(step, steps.size()).clear();
		changes.subList(step, changes.size()).clear();
		steps.add(evidence);
		changes.add(change);
		if (steps.size() > MOST_STEPS + 1) {
			steps.remove(0);
			changes.remove(0);
			step--;
		}
	}

	private void forgetSteps() {
		steps.clear();
		changes.clear();
	}

	// ---- more steps for a number

	/** @return whether {@link #addStepsThere} can do something: nearly all of the answer is in one step, and the steps can change */
	public boolean canAddStepsThere(ProbabilisticNode number) {
		double[] wide = answer.getWideStep(number);
		if (wide == null || screen == null || !screen.isCompiled() || !(getInferenceAlgorithm() instanceof JunctionTreeAlgorithm) || steps.isEmpty()
				|| steps.get(step).isAboutSteps() || !NumberOrStates.canChangeSteps(number)) {
			return false;
		}
		int more = AddedSteps.newEnds(number.getNumericPart().getEdges(), wide).size();
		return more > 0 && number.getStatesSize() + more <= NumberOrStates.getMostStepsThatFit(number);
	}

	/**
	 * Cuts the step that holds nearly all of the answer about a number, and the two beside it, until none does (#4031). The
	 * network changes and is compiled again; the evidence stays. It is one step for {@link #undoEvidence()}.
	 * @param name of the edit
	 * @param refresh run after the network's own <i>Undo</i> and <i>Redo</i>
	 * @return the same step for the network's own <i>Undo</i>; null if nothing changed
	 * @throws RuntimeException if it can't be calculated, or was canceled, with a message for the user; then nothing has changed
	 */
	public AddedSteps addStepsThere(ProbabilisticNode number, String name, Runnable refresh) {
		if (refusesToCalculate()) {
			return null;
		}
		if (isAfterStep()) {
			propagate(); // what was entered counts too
		}
		if (isAfterStep() || !canAddStepsThere(number)) {
			return null;
		}
		EnteredEvidence there = steps.get(step);
		List<Node> selected = screen.getGraphPane().getSelectedGroup();
		List<NumericEdit> rounds = new ArrayList<NumericEdit>();
		RuntimeException failure = null;
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		try {
			while (failure == null && rounds.size() < MOST_ROUNDS && canAddStepsThere(number)) {
				failure = addSteps(number, there, name, rounds);
			}
			if (failure != null) {
				calculateAgain(there);
			}
			if (rounds.isEmpty()) {
				throw failure instanceof CancellationException ? new CancellationException(resource.getString("fitCanceled")) : failure;
			}
			AddedSteps added = new AddedSteps(rounds, name, refresh, failure instanceof CancellationException);
			step++;
			addStep(there, added);
			return added;
		} finally {
			showFindings(!failed);
			screen.getEvidenceTree().updateTree(failed); // draws the canvas anew
			screen.getGraphPane().selectAgain(selected);
			screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
		}
	}

	/** One round. @return null, or why it was taken back; then the network has to be compiled again */
	private RuntimeException addSteps(ProbabilisticNode number, EnteredEvidence there, String name, List<NumericEdit> rounds) {
		NumericPart part = number.getNumericPart();
		List<Double> ends = AddedSteps.newEnds(part.getEdges(), answer.getWideStep(number));
		int wanted = part.getWantedBins() + ends.size(); // else they would take the place of steps that other answers need
		ends.addAll(part.getUserEdges());
		NumericEdit round = null;
		try {
			clearEvidenceNodes();
			round = NumericEdit.change(singleEntityNetwork, Collections.singletonMap(number,
					NumericPart.numeric(part.getType(), part.getDistribution(), ends, wanted)), name, null);
			compileAgain();
			enter(there);
			answer.renew(singleEntityNetwork, true);
			rounds.add(round);
			return null;
		} catch (RuntimeException e) {
			Debug.println(getClass(), "These steps weren't added", e);
			if (round != null) {
				round.undo();
			}
			return e;
		}
	}

	/** After something failed. If this fails too, or is canceled, the window shows the beliefs without evidence. */
	private void calculateAgain(EnteredEvidence there) {
		compileAgain();
		try {
			enter(there);
		} catch (RuntimeException e) {
			Debug.println(getClass(), "The evidence has to be propagated again", e);
			enterOnly(there);
		}
	}

	private void enter(EnteredEvidence there) {
		there.enter((JunctionTreeAlgorithm) getInferenceAlgorithm());
		answer.observe(there.getNumbers());
		calculate();
	}

	/** Without calculating it: propagating does that. */
	private void enterOnly(EnteredEvidence there) {
		JunctionTreeAlgorithm algorithm = (JunctionTreeAlgorithm) getInferenceAlgorithm();
		algorithm.setFitCanceled(null);
		there.enter(algorithm);
		answer.observe(there.getNumbers());
		failed = true;
	}

	/** Gives numbers the steps that they had at another step of the history. If that changes anything, the network is compiled again. */
	private void changeNetwork(int from, int to) {
		List<AddedSteps> crossed = new ArrayList<AddedSteps>(changes.subList(Math.min(from, to) + 1, Math.max(from, to) + 1));
		crossed.removeIf(Objects::isNull);
		if (crossed.isEmpty()) {
			return;
		}
		clearEvidenceNodes();
		if (to < from) {
			Collections.reverse(crossed);
			crossed.forEach(AddedSteps::takeBack);
		} else {
			crossed.forEach(AddedSteps::putBack);
		}
		compileAgain();
	}

	/** Compiles a network that this window has compiled before, with other steps of a number. The history stays. */
	private void compileAgain() {
		screen.stepsChanged();
		singleEntityNetwork.resetNodesCopy();
		try {
			compile();
		} catch (RuntimeException e) {
			throw e;
		} catch (Exception e) {
			throw new IllegalStateException(e);
		}
	}

	/** @return whether {@link #undoEvidence()} would do something */
	public boolean canUndoEvidence() {
		return screen.isCompiled() && getInferenceAlgorithm() instanceof JunctionTreeAlgorithm && isStep(isAfterStep() ? step : step - 1);
	}

	/** @return whether {@link #redoEvidence()} would do something */
	public boolean canRedoEvidence() {
		return screen.isCompiled() && getInferenceAlgorithm() instanceof JunctionTreeAlgorithm && !isAfterStep() && isStep(step + 1);
	}

	/** @return whether the evidence isn't the one of the last answer: something was entered after it, or there is no answer for it */
	private boolean isAfterStep() {
		return failed || !steps.isEmpty() && (singleEntityNetwork.getNodes().stream()
				.anyMatch(node -> node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood()
						&& ((TreeVariable) node).getVectorFinding() == null)
				|| !steps.get(step).equals(EnteredEvidence.of(singleEntityNetwork, (JunctionTreeAlgorithm) getInferenceAlgorithm(),
						answer.getObserved())));
	}

	private boolean isStep(int index) {
		return index >= 0 && index < steps.size() && getInferenceAlgorithm() instanceof JunctionTreeAlgorithm
				&& steps.get(index).fits((JunctionTreeAlgorithm) getInferenceAlgorithm());
	}

	/**
	 * Goes back to the evidence of the answer before this one, of all nodes and not only numbers (#4031). If something was
	 * entered since the last answer, or there is no answer for it, it goes back to that last answer. Does nothing if there is none.
	 */
	public void undoEvidence() {
		if (canUndoEvidence()) {
			go(isAfterStep() ? step : step - 1);
		}
	}

	/** Takes back the last {@link #undoEvidence()}. */
	public void redoEvidence() {
		if (canRedoEvidence()) {
			go(step + 1);
		}
	}

	private void go(int index) {
		if (refusesToCalculate()) {
			return;
		}
		EnteredEvidence there = steps.get(index);
		List<Node> selected = screen.getGraphPane().getSelectedGroup();
		EnteredEvidence before = getEvidence();
		Map<TreeVariable, float[]> beliefs = beliefs();
		boolean wasFailed = failed;
		try {
			changeNetwork(step, index);
			enter(there);
		} catch (CancellationException e) {
			changeNetwork(index, step);
			putBack(before, beliefs, wasFailed);
			screen.getEvidenceTree().updateTree(true);
			screen.getGraphPane().selectAgain(selected);
			screen.setStatus(resource.getString("fitCanceled"));
			return;
		} catch (RuntimeException e) {
			// back to where it was, without calculating it again: propagating it does that
			changeNetwork(index, step);
			enterOnly(steps.get(step));
			showFindings(false);
			screen.getEvidenceTree().updateTree(true);
			screen.getGraphPane().selectAgain(selected);
			throw e;
		}
		step = index;
		failed = false;
		showFindings(!there.isEmpty());
		screen.getEvidenceTree().updateTree(false); // draws the canvas anew
		screen.getGraphPane().selectAgain(selected);
	}

	/** After <i>Cancel</i>: the evidence and the probabilities as they were, without calculating anything (#4649). */
	private void putBack(EnteredEvidence before, Map<TreeVariable, float[]> beliefs, boolean wasFailed) {
		enterOnly(before);
		beliefs.forEach(SENController::setBeliefs);
		failed = wasFailed;
		showFindings(!wasFailed && !before.isEmpty());
	}

	/**
	 * Propagates the network's evidences.
	 */
	public void propagate() {
		propagate(() -> { });
	}

	/** @param enter enters evidence before; what it throws is reported like an error of the calculation */
	private void propagate(Runnable enter) {
		if (refusesToCalculate()) {
			return;
		}
		propagationStarts();
		Exception problem = null;
		try {
			// the following code was migrated to subclasses of IInferenceAlgorithm, particularly to the method #propagate()
//			// The change bellow is to adhere to feature request #3314855
//			// Save the list of evidence entered
//			Map<String, Integer> evidenceMap = new HashMap<String, Integer>();
//			// Mapping likelihood also to fix bug #3316285
//			Map<String, Float[]> likelihoodMap = new HashMap<String, Float[]>();
//			for (Node n : singleEntityNetwork.getNodes()) {
//				if (n instanceof TreeVariable) {
//					TreeVariable node = (TreeVariable)n;
//					if (node.hasEvidence()) {
//						if (node.hasLikelihood()) {
//							Float[] likelihood = new Float[node.getStatesSize()];
//							for (int i = 0; i < node.getStatesSize(); i++) {
//					            likelihood[i] = node.getMarginalAt(i);
//					        }
//							likelihoodMap.put(node.getName(), likelihood);
//						} else {
//							evidenceMap.put(node.getName(), node.getEvidence());
//						}
//					}
//				}
//			}
//			// Reset evidence in order to allow changes in node which already had a different evidence set
//			this.getInferenceAlgorithm().reset();
//			// Enter the list of evidence again
//			for (String name : evidenceMap.keySet()) {
//				((TreeVariable)singleEntityNetwork.getNode(name)).addFinding(evidenceMap.get(name));
//			}
//			// Enter the likelihood also to fix bug #3316285
//			for (String name : likelihoodMap.keySet()) {
//				float[] likelihood = new float[likelihoodMap.get(name).length];
//				for (int i = 0; i < likelihood.length; i++) {
//					likelihood[i] = likelihoodMap.get(name)[i];
//				}
//				((TreeVariable)singleEntityNetwork.getNode(name)).addLikeliHood(likelihood);
//			}
//			// Finally propage evidence
			enter.run();
			calculate();
		} catch (Exception e) {
			problem = e;
		}
		propagationEnded(problem);
	}

	/**
	 * Updates once with an algorithm whose update changes the network for good, on a thread of its own, while the window takes no input
	 * (#2989). The evidence is then in the network, and no node holds any. If there is no answer, the algorithm has changed nothing,
	 * and what was observed still has to be taken out of the nodes. Call on the event dispatch thread.
	 * @param observations everything that is observed; the nodes hold nothing yet
	 * @param done is told on the event dispatch thread, when the window takes input again: why there is no answer, or null if there is one
	 */
	public void updateNetwork(Map<TreeVariable, Observation> observations, Consumer<Exception> done) {
		Map<TreeVariable, Observation> all = new LinkedHashMap<TreeVariable, Observation>(observations);
		screen.setCompiling(true);
		propagationStarts();
		Thread thread = new Thread(() -> {
			Exception problem;
			try {
				problem = calculateInBackground(() -> all.forEach((node, observation) -> observation.enterInto(node)));
			} catch (StackOverflowError | OutOfMemoryError e) {
				problem = new IllegalStateException(e.toString(), e);
			}
			Exception why = problem;
			SwingThreads.runAndWait(() -> {
				try {
					if (why == null) {
						networkUpdated();
					}
				} finally {
					screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
					screen.setCompiling(false);
					done.accept(why);
				}
			});
		}, "progress");
		CompilationThread.t = thread;
		thread.start();
	}

	/** The beliefs of now are those without evidence, since the network holds it, and there is no way back. */
	private void networkUpdated() {
		clearEvidenceNodes();
		singleEntityNetwork.resetNodesCopy();
		for (Node node : singleEntityNetwork.getNodes()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).resetEvidence();
				((TreeVariable) node).copyMarginal();
			}
		}
		forgetSteps();
		showFindings(false);
		remember();
		screen.getEvidenceTree().updateTree(true);
	}

	/**
	 * Takes the evidence out of the nodes, which then have the beliefs from before it, for an algorithm that only waits with it: entering a
	 * finding writes 100% into its node.
	 */
	public void takeWaitingEvidenceOut() {
		for (Node node : getOwnNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasEvidence()) {
				((TreeVariable) node).resetEvidence();
				((TreeVariable) node).restoreMarginal();
			}
		}
	}

	/** Like {@link #propagate(Runnable)}, on another thread than the event dispatch thread, while the window takes no input. */
	private void propagateInBackground(Runnable enter) {
		boolean[] refused = new boolean[1];
		SwingThreads.runAndWait(() -> {
			refused[0] = refusesToCalculate();
			if (!refused[0]) {
				propagationStarts();
			}
		});
		if (refused[0]) {
			return;
		}
		Exception problem = calculateInBackground(enter);
		SwingThreads.runAndWait(() -> propagationEnded(problem));
	}

	/** @return why there is no answer; null if there is one */
	private Exception calculateInBackground(Runnable enter) {
		Exception[] problem = new Exception[1];
		try {
			enter.run();
			if (isShowingWhileItCalculates()) {
				SwingThreads.runAndWait(() -> {
					try {
						calculate();
					} catch (Exception e) {
						problem[0] = e;
					}
				});
			} else {
				calculate(() -> false);
			}
		} catch (Exception e) {
			problem[0] = e;
		}
		return problem[0];
	}

	/** @return whether {@link #calculate()} writes to the window, or has a dialog with <i>Cancel</i>: that has to be on the event thread */
	private boolean isShowingWhileItCalculates() {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		return !answer.getObserved().isEmpty()
				|| algorithm instanceof JunctionTreeAlgorithm && ((JunctionTreeAlgorithm) algorithm).isPropagationLong();
	}

	private void propagationStarts() {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		clearFindingsStatus();
	}

	/** @param problem why there is no answer; null if there is one */
	private void propagationEnded(Exception problem) {
		//by young4
		boolean bReset = false;
		try {
			if (problem != null) {
				throw problem;
			}
			showFindings(true);
			remember();
		} catch (CancellationException e) {
			// the evidence and the bars are as they were
			screen.setStatus(resource.getString("fitCanceled"));
			screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			return;
		} catch (Exception e) {
			Debug.println(getClass(), "Error when propagating", e);
			failed = true;
			if (!answer.getObserved().isEmpty()) {
				showWithoutEvidence(); // the calculation on the copy may have failed, with other evidence in the nodes
			}
			showFindings(false);
			String message = answer.getObserved().isEmpty() ? e.getMessage() : NumberRefusals.textOf(e);
			if (e instanceof ImpossibleEvidenceException || e instanceof NumericModelException) {
				// the bars show numbers, but not the ones for these findings (#2923)
				message += "\n" + bnText("numbersWithoutFindings");
				// stays after the message is closed, until the next propagation or reset
				screen.setStatus(bnText("statusWithoutFindings"));
			}
			if (getErrorReporter() == DIALOG_ERROR_REPORTER) {
				JOptionPane.showMessageDialog(screen, message, resource.getString("statusError"), JOptionPane.ERROR_MESSAGE);
			} else {
				getErrorReporter().showError(resource.getString("statusError"), message);
			}
			bReset = true;
		}
		
		//by young2 (true:update, false:complie)
		screen.getEvidenceTree().updateTree(bReset);
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/**
	 * Compiles the network. If there was any problem during compilation, the error
	 * message will be shown as a <code>JOptionPane</code> .
	 * 
	 * @return true if the net was compiled without any problem, false if there was a problem
	 * @since
	 * @see JOptionPane
	 */
	public boolean compileNetwork() {
		long ini = System.currentTimeMillis();
		try {
			prepareCompilation();
			runCompilation();
		} catch (Exception e) {
			compilationFailed(e);
			return false;
		}
		compilationSucceeded(ini);
		return true;
	}

	/**
	 * First step of {@link #compileNetwork()}: shows the wait cursor and resets the node
	 * copies and the evidence tree to the current network. Touches Swing, so it must run
	 * on the event dispatch thread (issue #117).
	 * @throws DistributionRefusedException if the algorithm can't calculate the network (#3847). Then nothing has changed,
	 * and {@link #compilationFailed(Exception)} is next
	 */
	public void prepareCompilation() {
		DistributionRefusedException.check(singleEntityNetwork, getInferenceAlgorithm());
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		
		// Make sure the copy of the nodes is updated due to changes in the network. (only possible in the edition mode).
		singleEntityNetwork.resetNodesCopy();
		// Also used to make sure the tree is updated with the network changes, if there is any. The expanded nodes are also 
		// gone to its default (all expanded).
		screen.getEvidenceTree().resetTree();
	}

	/**
	 * Second step of {@link #compileNetwork()}: runs the inference algorithm on the
	 * network. Does not touch Swing itself, so it may run on a background thread, after
	 * {@link #prepareCompilation()} has returned (issue #117). The GUI listener of the
	 * junction tree algorithm (#40) runs its Swing step (making sure the compilation pane is in
	 * the window) on the event dispatch thread (issue #135).
	 * <p>
	 * The compiled network has no evidence: the findings are taken back, and the nodes that a junction tree algorithm added
	 * for likelihood evidence are removed, also if another algorithm was chosen since then (#3938).
	 * @throws Exception whatever the inference algorithm throws
	 */
	public void runCompilation() throws Exception {
		compile();
		forgetSteps();
		remember();
	}

	private volatile int compilations;
	private volatile long compilationMillis;

	/** @return how often this window compiled the network, to tell whether it was compiled again */
	public int getCompilations() {
		return compilations;
	}

	/** @return how long the last compilation took */
	public long getCompilationMillis() {
		return compilationMillis;
	}

	private void compile() throws Exception {
		DistributionRefusedException.check(singleEntityNetwork, getInferenceAlgorithm());
		TableCheck.check(singleEntityNetwork); // before anything changes, and whatever the algorithm is (#4250)
		singleEntityNetwork.resetEvidences();
		clearEvidenceNodes();
		this.getInferenceAlgorithm().setNetwork(singleEntityNetwork);
		// make sure the GUI updates which used to be hard-coded in JunctionTreeAlgorithm
		// (compilation pane, status label) are performed (issue #40). Idempotent.
		// only a window of a single network has a compiled view and a status line to update; that of a MEBN has neither
		JunctionTreeAlgorithmGUIListener.install(this.getInferenceAlgorithm(),
				() -> screen == null || !(screen.getController().getNetwork() instanceof SingleEntityNetwork) ? null : screen.getController());
		long start = System.nanoTime();
		this.getInferenceAlgorithm().run();
		compilationMillis = (System.nanoTime() - start) / 1000000;
		compilations++;
		tookNewProbabilities = getInferenceAlgorithm().takesNewProbabilities();
		answer.compiled(singleEntityNetwork);
	}

	/**
	 * Removes the nodes that a junction tree algorithm added to the network for likelihood evidence (#3938). The junction tree
	 * algorithms do it themselves when they compile (#3967), but another algorithm may be next, and it would take them for nodes
	 * of the user. The network knows them, so it doesn't matter which algorithm object added them.
	 * @see #moveEvidenceToItsNodes()
	 */
	public void clearEvidenceNodes() {
		IInferenceAlgorithm algorithm = getInferenceAlgorithm();
		if (algorithm instanceof JunctionTreeAlgorithm && ((JunctionTreeAlgorithm) algorithm).getNet() == singleEntityNetwork) {
			((JunctionTreeAlgorithm) algorithm).clearVirtualNodes(); // a plug-in's may have more to tidy up
		} else if (singleEntityNetwork instanceof ProbabilisticNetwork) {
			new JunctionTreeAlgorithm((ProbabilisticNetwork) singleEntityNetwork).clearVirtualNodes();
		}
	}

	/**
	 * For the way back to edit mode, where the added nodes are neither drawn nor saved (#3972): their evidence moves to the nodes that
	 * it is about, where the samplers leave it. <i>Evaluate</i> reads it there; it used to depend on the algorithm whether uncertain
	 * evidence counted (#4342). Compiling takes it back, as all evidence.
	 */
	public void moveEvidenceToItsNodes() {
		EnteredEvidence uncertain = EnteredEvidence.inAddedNodes(singleEntityNetwork);
		clearEvidenceNodes();
		uncertain.enterIntoNodes(getInferenceAlgorithm());
	}

	/**
	 * Takes back the uncertain evidence whose numbers are for other states than the nodes have now, because the user has added or removed
	 * some in edit mode, or has deleted a node that it depends on. A message names the nodes. <i>Evaluate</i> failed on it (#4342).
	 */
	void takeBackEvidenceOfOldStates() {
		List<Node> takenBack = new ArrayList<Node>();
		for (Node node : singleEntityNetwork.getNodes()) {
			if (node instanceof TreeVariable && ((TreeVariable) node).hasLikelihood() && !fits((TreeVariable) node)) {
				((TreeVariable) node).resetEvidence();
				takenBack.add(node);
			}
		}
		if (!takenBack.isEmpty()) {
			getErrorReporter().showInformation(resource.getString("evidenceTakenBackTitle"),
					broken(MessageFormat.format(resource.getString("uncertainOfOldStatesTakenBack"), names(takenBack))));
		}
	}

	/** @return whether a node's uncertain evidence has a number for each combination of the states that it is about */
	private boolean fits(TreeVariable node) {
		int numbers = node.getStatesSize();
		for (INode condition : node.getLikelihoodParents()) {
			if (singleEntityNetwork.getNode(condition.getName()) != condition) {
				return false;
			}
			numbers *= condition.getStatesSize();
		}
		return node.getLikelihood().length == numbers && node.isLikelihoodForPresentStates();
	}

	/**
	 * Last step of {@link #compileNetwork()} when {@link #runCompilation()} threw: reports
	 * the error (with {@link #getErrorReporter()}) and restores the cursor. Must run on the event dispatch thread.
	 * <p>
	 * The algorithm is told {@link #returnToEditing()} first: it may have changed the network before it failed (#54).
	 */
	public void compilationFailed(Exception e) {
		Debug.println(getClass(), "Error compiling network", e);
		try {
			returnToEditing();
		} catch (RuntimeException fault) {
			Debug.println(getClass(), "The network was not put back", fault); // the error of the compile is reported below
		}
		forgetCopiedEvidence(); // the network can change before it is compiled again
		copyNotice = null; // the user can pick another algorithm, or other settings, before that
		if (e instanceof TablesRefusedException) {
			TablesRefusedException refused = (TablesRefusedException) e;
			if (getErrorReporter() == DIALOG_ERROR_REPORTER) {
				screen.tablesRefused(refused); // it can also repair them
			} else {
				getErrorReporter().showError(refused.getTitle(), refused.getSentence("", ""));
			}
			screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
			return;
		}
		getErrorReporter().showError(resource.getString("statusError"), e instanceof DistributionRefusedException
				? refusal((DistributionRefusedException) e, "distributionRefusedCompile")
				: compilationErrorMessage(e, singleEntityNetwork, getInferenceAlgorithm()));
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));
	}

	/**
	 * The text shown when compiling failed (issue #202). An algorithm that meets a node type it
	 * does not support usually fails with a {@link ClassCastException} (or a null pointer), whose
	 * own message ("class A cannot be cast to class B ...") means nothing to a user. When the
	 * failure is one of those <em>and</em> the network holds node types that are not ordinary,
	 * decision or utility nodes, this says in plain words that the selected algorithm cannot compile
	 * this network and lists those types. In every other case (another exception, or a
	 * ClassCastException or NullPointerException on a network of ordinary nodes, which is a real bug
	 * and not the user's doing) the exception's own message is kept, or its {@code toString()} when
	 * it has none.
	 *
	 * @param e         what the algorithm threw
	 * @param network   the network that was being compiled; may be null
	 * @param algorithm the algorithm that was run; may be null
	 * @return the message, never null
	 */
	public static String compilationErrorMessage(Throwable e, Network network, IInferenceAlgorithm algorithm) {
		String own = e == null ? null : e.getMessage();
		String original = own != null && !own.trim().isEmpty() ? own : String.valueOf(e);
		if (!(e instanceof ClassCastException || e instanceof NullPointerException)) {
			return original;
		}
		java.util.TreeSet<String> odd = new java.util.TreeSet<String>();
		if (network != null && network.getNodes() != null) {
			for (Object node : network.getNodes()) {
				if (!(node instanceof unbbayes.prs.bn.ProbabilisticNode
						|| node instanceof unbbayes.prs.id.DecisionNode
						|| node instanceof unbbayes.prs.id.UtilityNode)) {
					odd.add(node.getClass().getSimpleName());
				}
			}
		}
		if (odd.isEmpty()) {
			return original; // no unsupported node type found: do not blame the network
		}
		String name = algorithm == null ? "" : algorithm.getName();
		StringBuilder ret = new StringBuilder(resource.getString("compileUnsupportedNodes"));
		if (name != null && !name.isEmpty()) {
			ret.append("\n").append(resource.getString("compileAlgorithm")).append(" ").append(name);
		}
		ret.append("\n").append(resource.getString("compileNodeTypes")).append(" ").append(String.join(", ", odd));
		return ret.toString();
	}

	/**
	 * Last step of {@link #compileNetwork()} when it worked: restores the cursor and shows
	 * the time since {@code startMillis} in the status bar. Must run on the event dispatch
	 * thread.
	 */
	public void compilationSucceeded(long startMillis) {
		//screen.getEvidenceTree().updateTree();

		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR));

		showResult(resource.getString("statusTotalTime")
				+ df.format(((System.currentTimeMillis() - startMillis)) / 1000.0)
				+ resource.getString("statusSeconds"));
	}
	
	/**
	 * Inserts the desired node inside the network creating default state, symbol and description
	 * @param x The x position.
	 * @param y The y position. 
	 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
	 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
	 */
	public Node insertContinuousNode(double x, double y) {
		ContinuousNode node = new ContinuousNode();
		node.setPosition(x, y);
		node.setName(resource.getString("probabilisticNodeName")
				+ singleEntityNetwork.getNodeCount());
		node.setDescription(node.getName());
		
		singleEntityNetwork.addNode(node);
		
		return node;
	}
	
	public Node insertNode(Node newNode){
		singleEntityNetwork.addNode(newNode);
		return newNode;
	}
	
	/**
	 * Inserts the desired node inside the network creating default state, symbol and description
	 * @param x The x position.
	 * @param y The y position.
	 */
	public Node insertProbabilisticNode(double x, double y) {
		ProbabilisticNode node = new ProbabilisticNode();
		node.setPosition(x, y);
		node.appendState(resource.getString("firstStateProbabilisticName"));
		node.appendState(resource.getString("secondStateProbabilisticName"));
		node.setName(resource.getString("probabilisticNodeName")
				+ getCounterForNodeName());
		node.setDescription(node.getName());
		PotentialTable auxTabProb = (PotentialTable)(node)
				.getProbabilityFunction();
		auxTabProb.addVariable(node);
		auxTabProb.setValue(0, 1);
		singleEntityNetwork.addNode(node);
		
		this.setCounterForNodeName(getCounterForNodeName() + 1);
		return node;
	}

	/** @see NetworkController#insertChanceNode(double, double) */
	Node insertChanceNode(double x, double y) {
		int number = 1;
		while (singleEntityNetwork.getNode(newNodeName("newNodeName", number)) != null) {
			number++;
		}
		ProbabilisticNode node = new ProbabilisticNode();
		node.setPosition(x, y);
		node.appendState(resource.getString("newNodeFirstState"));
		node.appendState(resource.getString("newNodeSecondState"));
		node.setName(newNodeName("newNodeName", number));
		node.setDescription(newNodeName("newNodeFullName", number));
		PotentialTable table = (PotentialTable) node.getProbabilityFunction();
		table.addVariable(node);
		table.setValue(0, 0.5f);
		table.setValue(1, 0.5f);
		singleEntityNetwork.addNode(node);
		return node;
	}

	private static String newNodeName(String key, int number) {
		return resource.getString(key) + number;
	}

	/** @return whether these are still the names that {@link #insertChanceNode(double, double)} gave, in any language of the program */
	static boolean isNameOfNewNode(String name, String description) {
		return description != null && name.matches("(Node|No)_[0-9]+")
				&& description.matches("(Node|N\u00f3) " + name.substring(name.indexOf('_') + 1));
	}

	/**
	 * Inserts the desired node inside a network creating a default state, symbol and description.
	 * @param x The x position.
	 * @param y The y position.
	 */
	public Node insertDecisionNode(double x, double y) {
		DecisionNode node = new DecisionNode();
		node.setPosition(x, y);
		node.appendState(resource.getString("firstStateDecisionName"));
		node.setName(resource.getString("decisionNodeName")
				+ getCounterForNodeName());
		node.setDescription(node.getName());
		singleEntityNetwork.addNode(node);

		this.setCounterForNodeName(getCounterForNodeName() + 1);
		return node;
	}

	/**
	 * Inserts the desired node inside a network creating a default state, symbol and description.
	 * @param x The x position.
	 * @param y The y position. 
	 */
	public Node insertUtilityNode(double x, double y) {
		UtilityNode node = new UtilityNode();
		node.setPosition(x, y);
		node.setName(resource.getString("utilityNodeName")
				+ getCounterForNodeName());
		node.setDescription(node.getName());
		IProbabilityFunction auxTab = ((IRandomVariable) node).getProbabilityFunction();
		auxTab.addVariable(node);
		singleEntityNetwork.addNode(node);

		this.setCounterForNodeName(getCounterForNodeName() + 1);
		return node;
	}

	/**
	 * Links an edge connecting parents and children.
	 * 
	 * @param edge An <code>Edge</code> representing a linking edge
	 */
	//by young
	public boolean insertEdge(Edge edge) {
		try {
			singleEntityNetwork.addEdge(edge);
		} catch (InvalidParentException e) {
			JOptionPane.showMessageDialog(null, e.getMessage(), resource
					.getString("statusError"), JOptionPane.ERROR_MESSAGE);
			
			return false;
		}
		
		return true;
	}
	
	/**
	 * Delete the selected item of the graph (a node or a edge)
	 */
	public void deleteSelectedItem(){
		
		Object selected = screen.getGraphPane().getSelected(); 
		if(selected != null){
			deleteSelected(selected); 
		}
		//by young	
		screen.getGraphPane().update(); 
	}
	
	/** The last continuous distribution panel shown and its node: a panel built again keeps the chosen parent states. */
	private ContinuousNode shownForNode;
	private ContinuousNormalDistributionPane shownPane;

	/**
	 * Creates and shows the panel where the user can edit the 
	 * continuous node normal distribution.
	 * @param node The continuous node to create the distribution p`ane for.
	 * @deprecated Continuous node is no longer supported in UnBBayes core. It has 
	 * now been replaced by the CPS plugin available at http://sourceforge.net/projects/prognos/.
	 */
	public void createContinuousDistribution(final ContinuousNode node) {
		// Separate continuous from discrete parent nodes
		final List<Node> discreteNodeList = new ArrayList<Node>();
		final List<String> discreteNodeNameList = new ArrayList<String>();
		final List<String> continuousNodeNameList = new ArrayList<String>();
		for (Node n : node.getParents()) {
			if (n.getType() ==  Node.PROBABILISTIC_NODE_TYPE) {
				discreteNodeList.add(n);
				discreteNodeNameList.add(n.getName());
			} else if (n.getType() == Node.CONTINUOUS_NODE_TYPE) {
				continuousNodeNameList.add(n.getName());
			}
		}
		
		// Create the distribution pane
		final ContinuousNormalDistributionPane distributionPane = new ContinuousNormalDistributionPane(discreteNodeNameList, continuousNodeNameList);
		final ContinuousNormalDistributionPane earlier = shownForNode == node ? shownPane : null;
		shownForNode = node;
		shownPane = distributionPane;
		screen.setTableOwner(node); // first: the window titles the panel with its node
		screen.setDistributionPane(distributionPane);
		
		// Fill discrete parent node states
		for (Node n : discreteNodeList) {
			List<String> stateList = new ArrayList<String>(n.getStatesSize());
			for (int i = 0; i < n.getStatesSize(); i++) {
				stateList.add(n.getStateAt(i));
			}
			distributionPane.fillDiscreteParentStateSelection(n.getName(), stateList);
		}
		
		if (earlier != null) {
			distributionPane.keepSelectionOf(earlier);
		}
		loadContinuousDistributionPaneValues(distributionPane, node.getCnNormalDistribution());
		
		// Create the confirm action listener. Responsible for setting the distribution values.
		ActionListener confirmAL = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				// one Undo step, "Edit Table" (#4974); nothing is recorded if no number changed
				screen.getGraphPane().recordingNodeEdit(node, "editTableEdit",
						() -> setContinuousDistributionValues(distributionPane, node.getCnNormalDistribution()));
			}
		};
		
		// Responsible for loading the values from the normal distribution into the distribution pane.
		// Used in cancel and in parent state change listeners.
		ActionListener restoreValuesFromDistributionAL = new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				loadContinuousDistributionPaneValues(distributionPane, node.getCnNormalDistribution());
			}
		};
		
		distributionPane.addConfirmButtonActionListener(confirmAL);
		distributionPane.addCancelButtonActionListener(restoreValuesFromDistributionAL);
		distributionPane.addParentStateChangeActionListener(restoreValuesFromDistributionAL);
		
		
		// moved into #setDistributionPane(JPanel)
//		screen.setAddRemoveStateButtonVisible(false);
	}
	
	/**
	 * Get the values from the normal distribution and set them into the distribution pane.
	 * @param distributionPane The pane to set the values from the normal distribution.
	 * @param distribution The normal distribution to get the values from. 
	 */
	private void loadContinuousDistributionPaneValues(ContinuousNormalDistributionPane distributionPane, CNNormalDistribution distribution) {
		// Get the multidimensional coordinate (state associated with each discrete parent) 
		int[] mCoord = distributionPane.getDiscreteParentNodeStateSelectedList();					
		if (mCoord.length == 0) {
			mCoord = new int[1];
			mCoord[0] = 0;
		}
		
		// Get the parameters values from the distribution 
		String mean = String.valueOf(distribution.getMean(mCoord));
		String variance = String.valueOf(distribution.getVariance(mCoord));
		List<String> constantList = new ArrayList<String>(distribution.getConstantListSize());
		for (int i = 0; i < distribution.getConstantListSize(); i++) {
			constantList.add(String.valueOf(distribution.getConstantAt(i, mCoord)));
		}
		
		// Set the parameters values in the distribution pane
		distributionPane.setMeanText(mean);
		distributionPane.setVarianceText(variance);
		distributionPane.setConstantTextList(constantList);
	}
	
	/**
	 * Get the values from the distribution pane and set them into the normal distribution.
	 * @param distributionPane The pane to get the values from.
	 * @param distribution The normal distribution to set the values into.
	 */
	private void setContinuousDistributionValues(ContinuousNormalDistributionPane distributionPane, CNNormalDistribution distribution) {
		try {
			// Get all parameter to set in continuous node distribution
			double mean = Double.parseDouble(distributionPane.getMeanText());
			double variance = Double.parseDouble(distributionPane.getVarianceText());
			List<String> constantTextList = distributionPane.getConstantTextList();
			List<Double> constantList = new ArrayList<Double>(constantTextList.size());
			for (String constantText : constantTextList) {
				constantList.add(Double.parseDouble(constantText));
			}
			
			// Get the multidimensional coordinate (state associated with each discrete parent)
			int[] multidimensionalCoord = distributionPane.getDiscreteParentNodeStateSelectedList();					
			if (multidimensionalCoord.length == 0) {
				multidimensionalCoord = new int[1];
				multidimensionalCoord[0] = 0;
			}
			
			// Set the parameters values in the distribution 
			distribution.setMean(mean, multidimensionalCoord);
			distribution.setVariance(variance, multidimensionalCoord);
			for (int i = 0; i < constantList.size(); i++) {
				distribution.setConstantAt(i, constantList.get(i), multidimensionalCoord);
			}
			
		} catch (NumberFormatException e) {
			JOptionPane.showMessageDialog(null, resource.getString("continuousNormalDistributionParamError"), resource
					.getString("statusError"), JOptionPane.ERROR_MESSAGE);
		}
	}
	
	/**
	 * Creates and shows the panel where the user can edit the discrete 
	 * node table.
	 * @param node The discrete node to create the table pan for.
	 */
	public void createDiscreteTable(Node node) {
		IGUIPotentialTable table = makeTable(node);
		if (table == null) {
			screen.setAddRemoveStateButtonVisible(true);
			return;
		}
		screen.setTable(table, node);
		// Show the selected node
		if (screen.isCompiled()) {
			for (int i = 0; i < screen.getEvidenceTree().getRowCount(); i++) {
				if (screen.getEvidenceTree().getPathForRow(i).getLastPathComponent().toString().equals(node.toString())) {
					if (screen.getEvidenceTree().isExpanded(screen.getEvidenceTree().getPathForRow(i))) {
						screen.getEvidenceTree().collapsePath(screen.getEvidenceTree().getPathForRow(i));
					}
					else {
						screen.getEvidenceTree().expandPath(screen.getEvidenceTree().getPathForRow(i));
					}
					break;
				}
			}
		}
		screen.setAddRemoveStateButtonVisible(true);
	}

	/**
	 * This method is responsible to represent the potential table as a JTable, 
	 * including its table model.
	 * 
	 * @param no The node to get its probabilistic table as JTable.
	 * @return Returns the JTable representing the node's probabilistic table.
	 */
	public IGUIPotentialTable makeTable(final Node node) {
		screen.getTxtDescription().setEnabled(true);
		screen.getTxtName().setEnabled(true);
		screen.getTxtDescription().setText(node.getDescription());
		screen.getTxtName().setText(node.getName());

		/* Check if the node represents a numeric attribute */
		if (node.getStatesSize() == 0) {
			if (node.getParents().isEmpty()) {
				return null;
			}
			Node parent = node.getParents().get(0);
			int numClasses = parent.getStatesSize();
			double[] mean = node.getMean();
			double[] stdDev = node.getStandardDeviation();

			final JTable table = new JTable(3, numClasses + 1);
			table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
			table.setTableHeader(null);

			/* First column */
			table.setValueAt(parent.getName(), 0, 0);
			table.setValueAt(resource.getString("mean"), 1, 0);
			table.setValueAt(resource.getString("stdDev"), 2, 0);

			/* Other columns */
			for (int i = 0; i < numClasses; i++) {
				table.setValueAt(parent.getStateAt(i), 0, i + 1);
				table.setValueAt(mean[i], 1, i + 1);
				table.setValueAt(stdDev[i], 2, i + 1);
			}
			
//			return table;
			return new GUIPotentialTableImpl(table);
		}

		if (node instanceof IRandomVariable) {
			final PotentialTable potTab = (PotentialTable)((IRandomVariable) node).getProbabilityFunction();

//			table = new GUIPotentialTableFactoryImpl(potTab, isToGroupCPTHeaders()).makeTable();
			IGUIPotentialTableFactory factory = getGUIPotentialTableFactory();
			factory.setPotentialTable(potTab);
			factory.setToGroupHeaders(isToGroupCPTHeaders());
			
			return factory.makeTable();
			
		} else {
			// decision

			// the number of rows in this case is the number of states of the
			// node and the number of columns is always 1.
			// int rows = node.getStatesSize();
			// int columns = 1;

			// there is no potential table and the number of variables is the
			// number of parents this node has.
//			potTab = null;

			final JTable table = new JTable(node.getStatesSize(), 1);
			// put the name of each state in the first and only column.
			for (int i = 0; i < node.getStatesSize(); i++) {
				table.setValueAt(node.getStateAt(i), i, 0);
			}
			
			table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
			table.setTableHeader(null);
			

			// Change the text cell editor to replace text instead of appending it for all columns.
			ReplaceTextCellEditor cellEditor = new ReplaceTextCellEditor();
			for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
				table.getColumnModel().getColumn(i).setCellEditor(cellEditor);
			}
			

			// Shows the caret while editing cell.
			table.setSurrendersFocusOnKeystroke(true);

			// drawn like the state names of the CPT editor (issue #79)
			CptTableStyle.installStateList(table);

			// listener to change state name or reset to its previous value.
			table.getModel().addTableModelListener(new TableModelListener() {
				public void tableChanged(TableModelEvent e) {
					if (e.getColumn() == 0) {
						if (!table.getValueAt(e.getLastRow(), e.getColumn()).toString().trim().equals("")) {
							node.setStateAt(table.getValueAt(e.getLastRow(),
									e.getColumn()).toString(), e.getLastRow()
									- (table.getRowCount() - node.getStatesSize()));
						} else {
							table.revalidate();
							table.setValueAt(node.getStateAt(e.getLastRow()
									- (table.getRowCount() - node.getStatesSize())), e.getLastRow(),
									e.getColumn());
						}
					} 
				}
			});
			
			return new GUIPotentialTableImpl(table);
		}
	}
	
	/**
	 * Shows the potential table of a desired node
	 * 
	 * @param no
	 *            a <code>Node</code> representing a node which we wanto to see the table
	 * @since
	 * @see unbbayes.prs.Node
	 * @deprecated
	 */
	public JTable makeTableOld(final Node node) {
		screen.getTxtDescription().setEnabled(true);
		screen.getTxtName().setEnabled(true);
		screen.getTxtDescription().setText(node.getDescription());
		screen.getTxtName().setText(node.getName());

		final JTable table;
		final PotentialTable potTab;
		final int variables;

		/* Check if the node represents a numeric attribute */
		if (node.getStatesSize() == 0) {
			Node parent = node.getParents().get(0);
			int numClasses = parent.getStatesSize();
			double[] mean = node.getMean();
			double[] stdDev = node.getStandardDeviation();

			table = new JTable(3, numClasses + 1);
			table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
			table.setTableHeader(null);

			/* First column */
			table.setValueAt(parent.getName(), 0, 0);
			table.setValueAt(resource.getString("mean"), 1, 0);
			table.setValueAt(resource.getString("stdDev"), 2, 0);

			/* Other columns */
			for (int i = 0; i < numClasses; i++) {
				table.setValueAt(parent.getStateAt(i), 0, i + 1);
				table.setValueAt(mean[i], 1, i + 1);
				table.setValueAt(stdDev[i], 2, i + 1);
			}

			return table;
		}

		if (node instanceof IRandomVariable) {
			potTab = (PotentialTable)((IRandomVariable) node).getProbabilityFunction();

			int states = 1;
			variables = potTab.variableCount();

			// calculate the number of states by multiplying the number of
			// states that each father (variables) has. Where variable 0 is the
			// node itself. That is why it starts at 1.
			/*
			 * Ex: states = 2 * 2;
			 * 
			 * |------------------------------------------------------| | Father
			 * 2 | State 1 | State 2 |
			 * |--------------|-------------------|-------------------| | Father
			 * 1 | State 1 | State 2 | State 1 | State 2 |
			 * |------------------------------------------------------| | Node
			 * State 1 | 1 | 1 | 1 | 1 | | Node State 2 | 0 | 0 | 0 | 0 |
			 * 
			 */
			states = potTab.tableSize() / node.getStatesSize();
			/*
			 * for (int count = 1; count < variables; count++) { states *=
			 * potTab.getVariableAt(count).getStatesSize(); }
			 */

			// the number of rows is the number of states the node has plus the
			// number of fathers (variables - 1, because one of the variables
			// is the node itself).
			int rows = node.getStatesSize() + variables - 1;

			// the number of columns is the number of states that we calculate
			// before plus one that is the column where the fathers names and
			// the states of the node itself will be placed.
			int columns = states + 1;

			table = new JTable(rows, columns);

			// put the name of the states of the node in the first column
			// starting in the (variables - 1)th row (number of fathers). That
			// is because on the rows before that there will be placed the
			// name of the fathers.
			for (int k = variables - 1, l = 0; k < table.getRowCount(); k++, l++) {
				table.setValueAt(node.getStateAt(l), k, 0);
			}

			// put the name of the father and its states' name in the right
			// place.
			for (int k = variables - 1, l = 0; k >= 1; k--, l++) {
				Node variable = (Node)potTab.getVariableAt(k);

				// the number of states is the multiplication of the number of
				// states of the other fathers above this one.
				states /= variable.getStatesSize();

				// put the name of the father in the first column.
				table.setValueAt(variable.getName(), l, 0);

				// put the name of the states of this father in the lth row
				// and ith column, repeating the name if necessary (for each
				// state of the father above).
				for (int i = 0; i < table.getColumnCount() - 1; i++) {
					table.setValueAt(variable.getStateAt((i / states)
							% variable.getStatesSize()), l, i + 1);
				}
			}

			// now states is the number of states that the node has.
			states = node.getStatesSize();

			// put the values of the probabilistic table in the jth row and ith
			// column, picking up the values in a double collection in potTab.
			for (int i = 1, k = 0; i < table.getColumnCount(); i++, k += states) {
				for (int j = variables - 1, l = 0; j < table.getRowCount(); j++, l++) {
					table.setValueAt("" + df.format(potTab.getValue(k + l)), j,
							i);
				}
			}

		} else {
			// decision

			// the number of rows in this case is the number of states of the
			// node and the number of columns is always 1.
			// int rows = node.getStatesSize();
			// int columns = 1;

			// there is no potential table and the number of variables is the
			// number of parents this node has.
			potTab = null;
			variables = node.getParents().size();

			table = new JTable(node.getStatesSize(), 1);
			// put the name of each state in the first and only column.
			for (int i = 0; i < node.getStatesSize(); i++) {
				table.setValueAt(node.getStateAt(i), i, 0);
			}

		}

		table.setTableHeader(null);
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		table.getModel().addTableModelListener(new TableModelListener() {
			public void tableChanged(TableModelEvent e) {
				if (e.getLastRow() < variables - 1) {
					return;
				}
				if (e.getColumn() == 0) {
					if (!table.getValueAt(e.getLastRow(), e.getColumn())
							.equals("")) {
						node.setStateAt(table.getValueAt(e.getLastRow(),
								e.getColumn()).toString(), e.getLastRow()
								- (table.getRowCount() - node.getStatesSize()));
					}
				} else {
					String temp = table.getValueAt(e.getLastRow(),
							e.getColumn()).toString().replace(',', '.');
					try {
						float valor = Float.parseFloat(temp);
						potTab.setValue((e.getColumn() - 1) * node.getStatesSize() + e.getLastRow(), valor);
					} catch (NumberFormatException nfe) {
						JOptionPane.showMessageDialog(null, 
								resource.getString("error"), 
								resource.getString("realNumberError"),
								JOptionPane.ERROR_MESSAGE);
						table.revalidate();
						table.setValueAt(""
								+ potTab.getValue((e.getColumn() - 1) * node.getStatesSize() + e.getLastRow()),
								e.getLastRow(), e.getColumn());
					}
				}
			}
		});

		return table;
	}

	public void deleteSelected(Object selecionado) {
		
		if (selecionado instanceof Edge) {
			singleEntityNetwork.removeEdge((Edge) selecionado);
		} else if (selecionado instanceof Node) {
			singleEntityNetwork.removeNode((Node) selecionado);
		}
		
		
	}

	public void showExplanationProperties(ProbabilisticNode node) {
		screen.setCursor(new Cursor(Cursor.WAIT_CURSOR));
		ExplanationProperties explanation = new ExplanationProperties(screen,
				singleEntityNetwork);
		explanation.setProbabilisticNode(node);
		screen.setCursor(new Cursor(Cursor.DEFAULT_CURSOR)); // before the window: it is modal
		explanation.setVisible(true);
	}

	/**
	 * This counter is used by {@link #insertProbabilisticNode(double, double)},
	 * {@link #insertDecisionNode(double, double)} and {@link #insertUtilityNode(double, double)}
	 * as a suffix of the name.
	 * @return the counterForNodeName
	 */
	public int getCounterForNodeName() {
		return counterForNodeName;
	}

	/**
	 * This counter is used by {@link #insertProbabilisticNode(double, double)},
	 * {@link #insertDecisionNode(double, double)} and {@link #insertUtilityNode(double, double)}
	 * as a suffix of the name.
	 * @param counterForNodeName the counterForNodeName to set
	 */
	public void setCounterForNodeName(int counterForNodeName) {
		this.counterForNodeName = counterForNodeName;
	}

	/**
	 * @return the isToGroupCPTHeaders : if true, then headers of CPT will be grouped (i.e. each column may have shared headers). 
	 * If false, then each column will have their own headers.
	 * @see #makeTable(Node)
	 * @see GUIPotentialTableFactoryImpl#GUIPotentialTable(PotentialTable, boolean)
	 */
	public boolean isToGroupCPTHeaders() {
		return isToGroupCPTHeaders;
	}

	/**
	 * @param isToGroupCPTHeaders the isToGroupCPTHeaders to set : 
	 * if true, then headers of CPT will be grouped (i.e. each column may have shared headers). 
	 * If false, then each column will have their own headers.
	 * @see #makeTable(Node)
	 * @see GUIPotentialTableFactoryImpl#GUIPotentialTable(PotentialTable, boolean)
	 */
	public void setToGroupCPTHeaders(boolean isToGroupCPTHeaders) {
		this.isToGroupCPTHeaders = isToGroupCPTHeaders;
	}

	/**
	 * @return the guiPotentialTableFactory
	 */
	public IGUIPotentialTableFactory getGUIPotentialTableFactory() {
		if (guiPotentialTableFactory == null) {
			try {
				// check application properties
				String property = ApplicationPropertyHolder.getProperty()
						.getProperty(SENController.class.getName()
								+ ".guiPotentialTableFactory");
				if (property != null) {
					// use reflection to instantiate factory
					guiPotentialTableFactory = (IGUIPotentialTableFactory) getClass()
							.getClassLoader().loadClass(property).newInstance();
				}
			} catch (Exception e) {
				Debug.println(getClass(),
						"Failed to load GUI CPT factory from application properties.",
						e);
			}
			// check again. If null, then previous attempts have failed
			if (guiPotentialTableFactory == null) {
				// instantiate default
				guiPotentialTableFactory = new GUIPotentialTableFactoryImpl(
						null);
			}
		}
		return guiPotentialTableFactory;
	}

	/**
	 * @param guiPotentialTableFactory the guiPotentialTableFactory to set
	 */
	public void setGUIPotentialTableFactory(IGUIPotentialTableFactory guiPotentialTableFactory) {
		this.guiPotentialTableFactory = guiPotentialTableFactory;
	}

}
