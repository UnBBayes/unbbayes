package unbbayes.evaluation.controller;

import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;
import javax.swing.JPanel;

import unbbayes.actions.NumericNodes;
import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.IEvaluation;
import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.evaluation.gui.EvaluationPane;
import unbbayes.gui.LongTaskProgressBar;
import unbbayes.gui.resources.GuiResources;
import unbbayes.gui.util.SwingThreads;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.hybridbn.ContinuousNode;
import unbbayes.util.ResourceController;

public class EvaluationController {
	
	private EvaluationPane evaluationPane;
	private ProbabilisticNetwork network;
	private IEvaluation evaluation;
	/** the texts of the dialog and its messages (#74) */
	private final ResourceBundle resource;
	
	/** Creates the dialog in the language of {@link unbbayes.util.ResourceController}. */
	public EvaluationController(ProbabilisticNetwork network) {
		this(network, unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName()));
	}
	
	/**
	 * Creates the dialog with the given texts.
	 * @param network the network to evaluate.
	 * @param resource a {@link unbbayes.gui.resources.GuiResources} bundle, which sets the language.
	 */
	public EvaluationController(ProbabilisticNetwork network, ResourceBundle resource) {
		this.network = network;
		this.resource = resource;
		this.evaluationPane = new EvaluationPane(resource);
		setUpEvaluation();
	}
	
	/**
	 * Whether the evaluation dialog can work on {@code network} (issue #306). The samplers read every node of the
	 * network as a {@link ProbabilisticNode}, so a network that has a decision or utility node (an influence diagram)
	 * made them throw a {@code ClassCastException} when the dialog ran. Evaluation works on Bayesian networks, whose
	 * nodes are all chance nodes.
	 *
	 * @param network the network to evaluate
	 * @return true when every node of {@code network} is a {@link ProbabilisticNode}
	 */
	public static boolean canEvaluate(ProbabilisticNetwork network) {
		for (Node node : network.getNodes()) {
			if (!(node instanceof ProbabilisticNode)) {
				return false;
			}
		}
		return true;
	}

	/**
	 * Why a network can't be evaluated. Evaluation counts states, and a number has none: the states of its node are only the
	 * steps that it is calculated with, so a result for them would look like one for the number (#4031).
	 *
	 * @param network the network to evaluate; may be null
	 * @return the message for the user, in the language of the program, or null if the network can be evaluated
	 */
	public static String getRefusal(SingleEntityNetwork network) {
		ResourceBundle guiResource = ResourceController.newInstance().getBundle(GuiResources.class.getName());
		if (!(network instanceof ProbabilisticNetwork)) {
			return guiResource.getString("evaluationNotProbabilisticNetwork");
		}
		for (Node node : network.getNodes()) {
			if (NumericNodes.isNumber(node) || node instanceof ContinuousNode) { // the second is a number of before 4.53.0
				// as its card names it, so that the user finds it there
				String label = node.getLabel() == null || node.getLabel().isEmpty() ? node.getName() : node.getLabel();
				return MessageFormat.format(guiResource.getString("evaluationNumber"), label);
			}
		}
		// an influence diagram is a ProbabilisticNetwork too, but has decision and utility nodes (#306)
		return canEvaluate((ProbabilisticNetwork) network) ? null : guiResource.getString("evaluationNoDecisionNodes");
	}

	public void setUpEvaluation() {
		List<Node> nodeList = network.getNodes();
		
		Map<String, List<String>> nodeFindingMap = new HashMap<String, List<String>>();
		List<String> findingList;
		for (Node node : nodeList) {
			findingList = new ArrayList<String>(node.getStatesSize());
			for (int i = 0; i < node.getStatesSize(); i++) {
				findingList.add(node.getStateAt(i));
			}
			nodeFindingMap.put(node.getName(), findingList);
		}
		
		evaluationPane.addInputValues(nodeFindingMap);
		
		evaluationPane.setRunButtonActionListener(new ActionListener() {

			public void actionPerformed(ActionEvent arg0) {
				new EvaluationThread(EvaluationController.this);  // thread is called here
			}

		});
	}
	
	/**
	 * Checks the input of the dialog.
	 * @throws EvaluationException with one line per problem, in the language of the dialog.
	 */
	void validateData() throws EvaluationException {
		StringBuffer errorMsg = new StringBuffer();
		
		try {
			Integer sampleSize = evaluationPane.getSampleSizeValue();
			if (sampleSize <= 0) {
				errorMsg.append(resource.getString("evaluationSampleSizeNotPositive")).append(" \n");
			}
		} catch (NumberFormatException | NullPointerException e) {
			// NullPointerException: the sample size field is empty.
			errorMsg.append(resource.getString("evaluationSampleSizeNotPositive")).append(" \n");
		}
		
		if (evaluationPane.getTargetNodeNameList().size() == 0) {
			errorMsg.append(resource.getString("evaluationNoTargetNode")).append(" \n");
		}
		
		if (evaluationPane.getEvidenceNodeNameList().size() == 0) {
			errorMsg.append(resource.getString("evaluationNoEvidenceNode")).append(" \n");
		}
		
		if (errorMsg.toString().length() > 0) {
			throw new EvaluationException(errorMsg.toString());
		}
			
	}
	
	/**
	 * Runs the evaluation; called on the {@link EvaluationThread}. Only the evaluation
	 * itself runs on the calling thread: reading the input pane, the progress bar, the
	 * results and the error dialogs run on the event dispatch thread, as Swing requires
	 * (issue #117).
	 * <p>
	 * The Cancel button asks the evaluation to stop ({@link IEvaluation#cancel()}); the
	 * evaluation then throws {@link EvaluationCancelledException}, and the pane goes back
	 * to the ready state once this thread is done with the network (issue #121).
	 */
	void runEvaluation() {
		final Request request = SwingThreads.callAndWait(new Callable<Request>() {
			public Request call() {
				return startEvaluation();
			}
		});
		if (request == null) {
			return; // invalid input, already reported
		}

		// The run enters the conditions as findings; whatever happens, the network gets
		// back the findings it had before (issue #125)
		Findings findingsBefore = Findings.of(network);
		Result evaluated = null;
		Exception failure = null;
		try {
			evaluated = evaluate(request);
		} catch (Exception e) {
			failure = e;
		} finally {
			findingsBefore.restore(network);
		}
		if (failure instanceof EvaluationCancelledException) {
			// Cancelled by the user: not an error
			SwingThreads.runAndWait(new Runnable() {
				public void run() {
					finishEvaluation();
				}
			});
			return;
		} else if (failure != null) {
			showErrorAndFinish(failure);
			return;
		}
		final Result result = evaluated;
		final List<EvidenceEvaluation> evidenceEvaluationList = result.evidenceEvaluationList;
		final String[] header = result.header;
		final Float[][] rowData = result.rowData;
		final float pcc = result.pcc;
		final float error = result.error;
		final List<String> unsampledTargetStates = result.unsampledTargetStates;
		final List<String> impossibleTargetStates = result.impossibleTargetStates;

		final boolean[] shown = new boolean[1];
		SwingThreads.runAndWait(new Runnable() {
			public void run() {
				// Set long task as done on the progress bar (100%)
				request.progress.setProgressBar(10000);
				try {
					for (EvidenceEvaluation evidenceEvaluation : evidenceEvaluationList) {
						evidenceEvaluation.setCost(evaluationPane.getCost(evidenceEvaluation.getName()));
					}
					
					evaluationPane.setPccValue(pcc);
					
					evaluationPane.setErrorValue(error);
					
					evaluationPane.setUnsampledTargetStates(unsampledTargetStates);
					
					evaluationPane.setImpossibleTargetStates(impossibleTargetStates);
					
					evaluationPane.addOutputValues(evidenceEvaluationList);
					
					evaluationPane.setUpOutputCM(rowData, header);
					
					evaluationPane.revalidate();
					evaluationPane.repaint();
					shown[0] = true;
				} catch (Exception e) {
					JOptionPane.showMessageDialog(evaluationPane, e.getMessage(),
						resource.getString("evaluationErrorTitle"), JOptionPane.ERROR_MESSAGE);
					finishEvaluation();
				}
			}
		});
		if (!shown[0]) {
			return;
		}
		
		SwingThreads.runAndWait(new Runnable() {
			public void run() {
				finishEvaluation();
			}
		});
	}

	/** What {@link #evaluate(Request)} computed, to show on the pane. */
	private static class Result {
		List<EvidenceEvaluation> evidenceEvaluationList;
		String[] header;
		Float[][] rowData;
		float pcc;
		float error;
		List<String> unsampledTargetStates;
		List<String> impossibleTargetStates;
	}

	/**
	 * Enters the conditions of the request as findings and runs the evaluation. Leaves the
	 * findings on the network: the caller restores them.
	 */
	private Result evaluate(Request request) throws EvaluationException {
		Map<String, String> nodeFindingMap = request.nodeFindingMap;
		ProbabilisticNode node;
		for (String nodeName : nodeFindingMap.keySet()) {
			node = (ProbabilisticNode)network.getNode(nodeName);
			if (node == null) {
				throw new EvaluationException("Node " + nodeName + " is not in the network any more.");
			}
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (nodeFindingMap.get(nodeName).equals(node.getStateAt(i))) {
					node.initMarginalList();
					node.addFinding(i);
				}
			}
		}
		
		// Run the long task
		IEvaluation evaluation = request.evaluation;
		evaluation.evaluate(network, request.targetNodeNameList, request.evidenceNodeNameList, false);
		
		Result result = new Result();
		result.evidenceEvaluationList = evaluation.getBestMarginalImprovement();
		result.pcc = evaluation.getEvidenceSetPCC();
		result.error = evaluation.getError();
		result.unsampledTargetStates = evaluation.getUnsampledTargetStates();
		result.impossibleTargetStates = evaluation.getImpossibleTargetStates();
		
		node = (ProbabilisticNode)network.getNode(request.targetNodeNameList.get(0));
		
		result.header = new String[node.getStatesSize()];
		for (int i = 0; i < node.getStatesSize(); i++) {
			result.header[i] = node.getStateAt(i);
		}
		
		float[][] data = evaluation.getEvidenceSetCM();
		result.rowData = new Float[data.length][data[0].length];
		for (int i = 0; i < result.rowData.length; i++) {
			for (int j = 0; j < result.rowData[0].length; j++) {
				result.rowData[i][j] = data[i][j];
			}
		}
		return result;
	}

	/**
	 * The findings, likelihoods and marginals of the nodes of a network, to put back after
	 * an evaluation (issue #125).
	 */
	static class Findings {
		private final List<TreeVariable> nodes = new ArrayList<TreeVariable>();
		private final List<Integer> evidences = new ArrayList<Integer>();
		/** True for "not this state"; the restored marginals don't tell the engine that (#2923). */
		private final List<Boolean> negatives = new ArrayList<Boolean>();
		private final List<float[]> likelihoods = new ArrayList<float[]>();
		private final List<List<INode>> likelihoodParents = new ArrayList<List<INode>>();
		private final List<float[]> marginals = new ArrayList<float[]>();

		static Findings of(ProbabilisticNetwork network) {
			Findings findings = new Findings();
			for (Node node : network.getNodesCopy()) {
				if (!(node instanceof TreeVariable)) {
					continue; // e.g. utility nodes have no findings
				}
				TreeVariable variable = (TreeVariable) node;
				findings.nodes.add(variable);
				findings.evidences.add(variable.getEvidence());
				findings.negatives.add(variable.isNegativeFinding());
				float[] likelihood = variable.getLikelihood();
				if (likelihood == null) {
					// a likelihood already propagated in an influence diagram; the next propagation enters it again
					likelihood = variable.getVectorFinding();
				}
				findings.likelihoods.add(likelihood == null ? null : likelihood.clone());
				List<INode> parents = variable.getLikelihoodParents();
				findings.likelihoodParents.add(parents == null ? null : new ArrayList<INode>(parents));
				float[] marginal = null;
				if (variable.isMarginalList()) {
					marginal = new float[variable.getStatesSize()];
					for (int i = 0; i < marginal.length; i++) {
						marginal[i] = variable.getMarginalAt(i);
					}
				}
				findings.marginals.add(marginal);
			}
			return findings;
		}

		/**
		 * Puts the findings back on the nodes that are still in {@code network}, and
		 * removes the findings of the nodes that were not in it.
		 */
		void restore(ProbabilisticNetwork network) {
			for (Node node : network.getNodesCopy()) {
				if (node instanceof TreeVariable && !nodes.contains(node)) {
					((TreeVariable) node).resetEvidence();
				}
			}
			for (int n = 0; n < nodes.size(); n++) {
				TreeVariable variable = nodes.get(n);
				if (network.getNode(variable.getName()) != variable) {
					continue; // removed from the network meanwhile
				}
				variable.resetEvidence();
				int evidence = evidences.get(n);
				float[] likelihood = likelihoods.get(n);
				if (likelihood != null) {
					variable.addLikeliHood(likelihood.clone(), likelihoodParents.get(n));
				} else if (evidence >= 0) {
					variable.addFinding(evidence, negatives.get(n));
				}
				float[] marginal = marginals.get(n);
				if (marginal != null) {
					for (int i = 0; i < marginal.length && i < variable.getStatesSize(); i++) {
						variable.setMarginalAt(i, marginal[i]);
					}
				}
			}
		}
	}

	/** What {@link #startEvaluation()} read from the input pane, and the evaluation to run. */
	private static class Request {
		IEvaluation evaluation;
		List<String> targetNodeNameList;
		List<String> evidenceNodeNameList;
		Map<String, String> nodeFindingMap;
		LongTaskProgressBar progress;
	}

	/**
	 * On the EDT: checks and reads the input pane and sets up the progress bar, or reports
	 * invalid input and returns null.
	 */
	private Request startEvaluation() {
		evaluationPane.setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
		
		try {
			validateData();
		} catch (EvaluationException e) {
			JOptionPane.showMessageDialog(evaluationPane, e.getMessage(),
					resource.getString("evaluationValidationErrorTitle"), JOptionPane.ERROR_MESSAGE);
			evaluationPane.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
			return null;
		}
		
		Request request = new Request();
		request.targetNodeNameList = evaluationPane.getTargetNodeNameList();
		request.evidenceNodeNameList = evaluationPane.getEvidenceNodeNameList();
		int sampleSize = evaluationPane.getSampleSizeValue();
		
		final IEvaluation evaluation = new FastLWApproximateEvaluation(sampleSize);
		this.evaluation = evaluation;
		request.evaluation = evaluation;
		// Start progress bar
		final LongTaskProgressBar progress = new LongTaskProgressBar(false);
		// Cancel asks the evaluation to stop; runEvaluation() resets the pane once it has
		// stopped, so a new run cannot start while this one still uses the network
		progress.getCancelButton().addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				progress.getCancelButton().setEnabled(false);
				evaluation.cancel();
			}
		});
		// Register progress bar as observer of the long task (it updates itself on the EDT)
		evaluation.registerObserver(progress);
		// Update the pane with the progress bar just created
		evaluationPane.updateProgressBarPane(progress);
		request.progress = progress;

		request.nodeFindingMap = evaluationPane.getNodeConditionMap();
		return request;
	}

	/** Reports an error of the evaluation and resets the pane, on the EDT. */
	private void showErrorAndFinish(final Exception e) {
		SwingThreads.runAndWait(new Runnable() {
			public void run() {
				JOptionPane.showMessageDialog(evaluationPane, e.getMessage(),
						resource.getString("evaluationErrorTitle"), JOptionPane.ERROR_MESSAGE);
				finishEvaluation();
			}
		});
	}
	
	private void finishEvaluation() {
		evaluationPane.resetProgressBar();
		evaluationPane.setCursor(Cursor.getPredefinedCursor(Cursor.DEFAULT_CURSOR));
	}
	
	public JPanel getView() {
		return evaluationPane;
	}

}
