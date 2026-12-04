package unbbayes.evaluation.controller;

import java.awt.Cursor;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Callable;
import java.util.ResourceBundle;

import javax.swing.JOptionPane;
import javax.swing.JPanel;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.IEvaluation;
import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.evaluation.gui.EvaluationPane;
import unbbayes.gui.LongTaskProgressBar;
import unbbayes.gui.util.SwingThreads;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;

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

		Map<String, String> nodeFindingMap = request.nodeFindingMap;
		ProbabilisticNode node;
		for (String nodeName : nodeFindingMap.keySet()) {
			node = (ProbabilisticNode)network.getNode(nodeName);
			for (int i = 0; i < node.getStatesSize(); i++) {
				if (nodeFindingMap.get(nodeName).equals(node.getStateAt(i))) {
					node.initMarginalList();
					node.addFinding(i);
				}
			}
		}
		
		final List<EvidenceEvaluation> evidenceEvaluationList;
		final String[] header;
		final Float[][] rowData;
		final float pcc;
		final float error;
		final List<String> unsampledTargetStates;
		try {
			// Run the long task
			IEvaluation evaluation = request.evaluation;
			evaluation.evaluate(network, request.targetNodeNameList, request.evidenceNodeNameList, false);
			
			evidenceEvaluationList = evaluation.getBestMarginalImprovement();
			pcc = evaluation.getEvidenceSetPCC();
			error = evaluation.getError();
			unsampledTargetStates = evaluation.getUnsampledTargetStates();
			
			node = (ProbabilisticNode)network.getNode(request.targetNodeNameList.get(0));
			
			header = new String[node.getStatesSize()];
			for (int i = 0; i < node.getStatesSize(); i++) {
				header[i] = node.getStateAt(i);
			}
			
			float[][] data = evaluation.getEvidenceSetCM();
			rowData = new Float[data.length][data[0].length];
			for (int i = 0; i < rowData.length; i++) {
				for (int j = 0; j < rowData[0].length; j++) {
					rowData[i][j] = data[i][j];
				}
			}
		} catch (EvaluationCancelledException e) {
			// Cancelled by the user: not an error, just remove the findings set above
			network.resetEvidences();
			SwingThreads.runAndWait(new Runnable() {
				public void run() {
					finishEvaluation();
				}
			});
			return;
		} catch (Exception e) {
			showErrorAndFinish(e);
			return;
		}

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
		
		// Reset evidences to all finding/conditional nodes, which means they do not have findings any more.  
		network.resetEvidences();
		
		SwingThreads.runAndWait(new Runnable() {
			public void run() {
				finishEvaluation();
			}
		});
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
