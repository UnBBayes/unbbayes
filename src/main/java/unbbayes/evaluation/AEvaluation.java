package unbbayes.evaluation;

import java.io.File;
import java.io.IOException;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import javax.xml.bind.JAXBException;

import unbbayes.evaluation.exception.EvaluationCancelledException;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.io.BaseIO;
import unbbayes.io.NetIO;
import unbbayes.io.XMLBIFIO;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.montecarlo.sampling.IMonteCarloSampling;
import unbbayes.simulation.montecarlo.sampling.SampleGenerationListener;
import unbbayes.util.longtask.ILongTaskProgressObserver;
import unbbayes.util.longtask.LongTaskProgressChangedEvent;

public abstract class AEvaluation implements IEvaluation {
	
	// TODO ROMMEL - REPLACE SYSOUT TO DEBUG

	// ------- VALUES THAT DO NOT CHANGE --------//

	protected ProbabilisticNetwork net;
	
	// It will change when more than one target node is allowed
	protected int targetStatesProduct;
	
	protected TreeVariable[] targetNodeList;

	public static final float UNSET_VALUE = Float.NEGATIVE_INFINITY;

	// ------- VALUES THAT DO CHANGE FOR EACH SUB-EVALUATION --------//

	protected TreeVariable[] evidenceNodeList;

	/**
	 * Number of combinations of the target and evidence states, or {@link #PRODUCT_OVERFLOW} if
	 * it does not fit in an int (see {@link #getStatesProductExact()}).
	 */
	protected int statesProduct;

	/**
	 * Number of combinations of the evidence states, or {@link #PRODUCT_OVERFLOW} if it does not
	 * fit in an int.
	 */
	protected int evidenceStatesProduct;

	/**
	 * Value of {@link #statesProduct}, {@link #evidenceStatesProduct} and
	 * {@link #targetStatesProduct} when the product of the numbers of states does not fit in an
	 * int. They used to wrap around silently, so that a too large space became 0 or negative (#73).
	 */
	protected static final int PRODUCT_OVERFLOW = -1;

	// -------- OUTPUT VALUES - EVALUATION --------//

	protected float[][] evidenceSetCM;

	protected float evidenceSetPCC = AEvaluation.UNSET_VALUE;

	protected List<EvidenceEvaluation> evidenceEvaluationList;

	/**
	 * Estimated standard error of the PCC of the last confusion matrix returned by
	 * {@link #computeCM(List, List)}. Evaluations that estimate the matrix from a sample set it
	 * in computeCM; exact ones leave it at 0.
	 */
	protected double lastPCCStandardError = 0;

	/**
	 * Estimated standard error of {@link #getEvidenceSetPCC()}: the value of
	 * {@link #lastPCCStandardError} right after the evidence set CM was computed, or NaN
	 * before any evaluation.
	 */
	protected double evidenceSetPCCStandardError = Double.NaN;

	/**
	 * Indexes of the target states that were never sampled when the last confusion matrix was
	 * computed by {@link #computeCM(List, List)}. Sampling evaluations set it in computeCM;
	 * exact ones leave it empty (#69).
	 */
	protected List<Integer> lastUnsampledTargetStates = Collections.emptyList();

	/**
	 * Indexes of the target states with probability 0 when the last confusion matrix was computed
	 * by {@link #computeCM(List, List)}, which sets it. The PCC leaves them out (#3803).
	 */
	protected List<Integer> lastImpossibleTargetStates = Collections.emptyList();

	/** Names of the target states that can't happen, in the last evaluation (#3803). */
	protected List<String> impossibleTargetStates = Collections.emptyList();

	/** Number of target states that can happen, in the last evaluation; 0 while it isn't known. */
	private int possibleTargetStates;

	/** Names of the target states never sampled in the last evaluation (#69). */
	protected List<String> unsampledTargetStates = Collections.emptyList();

	/**
	 * Returns the target states that were never sampled in the last evaluation. Their columns of
	 * the confusion matrices are zeros instead of estimates, the PCC is too low by their share,
	 * and {@link #getError()} is NaN: the sample size should be raised. Every confusion matrix
	 * of an evaluation comes from the same sample, so this holds for all of them.
	 * @return the names of the never sampled target states, empty if there are none or if the
	 * evaluation is exact.
	 */
	@Override
	public List<String> getUnsampledTargetStates() {
		return unsampledTargetStates;
	}
	
	@Override
	public List<String> getImpossibleTargetStates() {
		return impossibleTargetStates;
	}

	/**
	 * The probability of correct classification of a confusion matrix: the mean of its diagonal over
	 * the states that can happen, each with the same weight. The other states have 0 on the diagonal,
	 * so only the divisor leaves them out, and a matrix without them gives the plain mean.
	 * @param cm the confusion matrix.
	 * @param possibleStates how many target states can happen; 0 or less stands for all of them.
	 */
	static float pcc(float[][] cm, int possibleStates) {
		float pcc = 0;
		for (int i = 0; i < cm.length; i++) {
			pcc += cm[i][i];
		}
		return pcc / (possibleStates > 0 ? possibleStates : cm.length);
	}

	public List<EvidenceEvaluation> getEvidenceEvaluationList() {
		return this.evidenceEvaluationList;
	}

	public float[][] getEvidenceSetCM() {
		return this.evidenceSetCM;
	}
	
	public abstract float getError();

	public float getEvidenceSetPCC() throws EvaluationException {
		if (evidenceSetPCC == AEvaluation.UNSET_VALUE) {
			if (evidenceSetCM == null) {
				throw new EvaluationException(
						"Must calculate evidence set LCM before computing evidence set PCC.");
			}
			evidenceSetPCC = pcc(evidenceSetCM, possibleTargetStates);
		}
		return this.evidenceSetPCC;
	}
	
	public List<EvidenceEvaluation> getBestIndividualPCC() throws EvaluationException {
		List<EvidenceEvaluation> sortedList = new ArrayList<EvidenceEvaluation>();
		sortedList.addAll(evidenceEvaluationList);
		boolean change = true;
		while (change) {
			change = false;
			for (int i = 0; i < sortedList.size() - 1; i++) {
				EvidenceEvaluation ev1 = sortedList.get(i);
				EvidenceEvaluation ev2 = sortedList.get(i + 1);
				if (ev1.getIndividualPCC() - ev2.getIndividualPCC() < 0) {
					sortedList.set(i + 1, ev1);
					sortedList.set(i, ev2);
					change = true;
				}
			}
		}
		return sortedList;
	}
	
	public List<EvidenceEvaluation> getBestIndividualCostRate() throws EvaluationException {
		List<EvidenceEvaluation> sortedList = new ArrayList<EvidenceEvaluation>();
		sortedList.addAll(evidenceEvaluationList);
		boolean change = true;
		while (change) {
			change = false;
			for (int i = 0; i < sortedList.size() - 1; i++) {
				EvidenceEvaluation ev1 = sortedList.get(i);
				EvidenceEvaluation ev2 = sortedList.get(i + 1);
				if (ev1.getMarginalCost() - ev2.getMarginalCost() < 0) {
					sortedList.set(i + 1, ev1);
					sortedList.set(i, ev2);
					change = true;
				}
			}
		}
		return sortedList;
	}
	
	public List<EvidenceEvaluation> getBestMarginalImprovement() throws EvaluationException {
		List<EvidenceEvaluation> sortedList = new ArrayList<EvidenceEvaluation>();
		sortedList.addAll(evidenceEvaluationList);
		boolean change = true;
		while (change) {
			change = false;
			for (int i = 0; i < sortedList.size() - 1; i++) {
				EvidenceEvaluation ev1 = sortedList.get(i);
				EvidenceEvaluation ev2 = sortedList.get(i + 1);
				if (ev1.getMarginalImprovement() - ev2.getMarginalImprovement() < 0) {
					sortedList.set(i + 1, ev1);
					sortedList.set(i, ev2);
					change = true;
				}
			}
		}
		return sortedList;
	}
	
	public void evaluate(String netFileName, List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM) throws LoadException, IOException, JAXBException, EvaluationException {
		loadNetwork(netFileName);
		evaluate(targetNodeNameList, evidenceNodeNameList, onlyGCM);
	}

	public void evaluate(ProbabilisticNetwork net,
			List<String> targetNodeNameList, List<String> evidenceNodeNameList, boolean onlyGCM) throws EvaluationException {
		this.net = net;
		evaluate(targetNodeNameList, evidenceNodeNameList, onlyGCM);
	}
	
	protected void evaluate(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM) throws EvaluationException {
		
		checkCancelled();
		evidenceSetCM = computeCM(targetNodeNameList, evidenceNodeNameList);
		evidenceSetPCCStandardError = lastPCCStandardError;
		unsampledTargetStates = targetStateNames(lastUnsampledTargetStates);
		impossibleTargetStates = targetStateNames(lastImpossibleTargetStates);
		// the target and the conditions are the same for every matrix below, so this holds for all of them
		possibleTargetStates = evidenceSetCM.length - impossibleTargetStates.size();
		// As the set LCM was computed, its PCC is now unset (lazy computing)
		evidenceSetPCC = AEvaluation.UNSET_VALUE;
		
		if (!onlyGCM) {
			evidenceEvaluationList = new ArrayList<EvidenceEvaluation>();
			for (String evidenceName : evidenceNodeNameList) {
				checkCancelled();
				EvidenceEvaluation evidenceEvaluation = new EvidenceEvaluation(evidenceName, getEvidenceSetPCC());
				evidenceEvaluation.setPossibleTargetStates(possibleTargetStates);
				
				// Compute individual LCM
				List<String> tempList = new ArrayList<String>();
				tempList.add(evidenceName);
				evidenceEvaluation.setLCM(computeCM(targetNodeNameList, tempList));
				
				// Compute marginal LCM
				tempList.clear();
				tempList.addAll(evidenceNodeNameList);
				tempList.remove(evidenceName);
				evidenceEvaluation.setMarginalCM(computeCM(targetNodeNameList, tempList));
				
				evidenceEvaluationList.add(evidenceEvaluation);
			}
		}

	}

	/** The names of the target's states with these indexes. */
	private List<String> targetStateNames(List<Integer> states) {
		List<String> names = new ArrayList<String>();
		for (int state : states) {
			names.add(targetNodeList[0].getStateAt(state));
		}
		return Collections.unmodifiableList(names);
	}

	protected abstract float[][] computeCM(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList) throws EvaluationException;

	protected int[] factors;
	
	/**
	 * Calculate the factors necessary to transform the linear coordinate into a multidimensional 
	 * one (which is the the state for each possible node - target and evidence).
	 * FactorForNode[i + 1] = ProductOf(NumberOfStates[i]), for all previous nodes (i).
	 * @throws IllegalStateException if a factor does not fit in an int, so that the int linear
	 * coordinate would overflow (#73).
	 */
	protected void computeFactors() {
		int size = targetNodeList.length + evidenceNodeList.length;
		if (factors == null || factors.length != size) {
		   factors = new int[size];
		}
		
		// Create one list of all nodes
		TreeVariable[] nodes = new TreeVariable[size];
		int nodeIndex = 0;
		for (int i = 0; i < targetNodeList.length; i++) {
			nodes[nodeIndex++] = targetNodeList[i];
		}
		for (int i = 0; i < evidenceNodeList.length; i++) {
			nodes[nodeIndex++] = evidenceNodeList[i];
		}
		
		factors[0] = 1;
		Node node;
		for (int i = 1; i < size; i++) {
			node = nodes[i-1];
			try {
				factors[i] = Math.multiplyExact(factors[i-1], node.getStatesSize());
			} catch (ArithmeticException e) {
				throw new IllegalStateException("The target and evidence nodes have more state "
						+ "combinations than Integer.MAX_VALUE, so they cannot be indexed by an int.", e);
			}
		}
	}
	
	/**
	 * Get the linear coordinate from the multidimensional one.
	 * LinearCoord = SumOf(StateOf[i] * FactorOf[i]), for all 
	 * possible nodes (i).
	 * 
	 * @param multidimensionalCoord Multidimensional coordinate (represented by the state for
	 * each node).
	 * @return The corresponding linear coordinate.
	 */
	protected  int getLinearCoord(int multidimensionalCoord[]) {
		computeFactors();
		int coordLinear = 0;
		int size = targetNodeList.length + evidenceNodeList.length;
		for (int v = 0; v < size; v++) {
			coordLinear += multidimensionalCoord[v] * factors[v];
		}
		return coordLinear;
	}
	
	/**
	 * Get the evidence linear coordinate from the multidimensional one. 
	 * It basically ignores the target node (for now just one).
	 * LinearCoord = SumOf(StateOf[i] * FactorOf[i]), for all 
	 * possible evidence nodes (i).
	 * 
	 * @param multidimensionalCoord Multidimensional coordinate (represented by the state for
	 * each node).
	 * @return The corresponding evidence linear coordinate.
	 */
	protected  int getEvidenceLinearCoord(int multidimensionalCoord[]) {
		computeFactors();
		int coordLinear = 0;
		int size = targetNodeList.length + evidenceNodeList.length;
		for (int v = 1; v < size; v++) {
			coordLinear += multidimensionalCoord[v] * factors[v]/factors[1];
		}
		return coordLinear;
	}

	/**
	 * Get the multidimensional coordinate from the linear one.
	 * 
	 * @param linearCoord The linear coordinate.
	 * @return The corresponding multidimensional coordinate.
	 */
	protected  int[] getMultidimensionalCoord(int linearCoord) {
		computeFactors();
		int factorI;
		int size = targetNodeList.length + evidenceNodeList.length;
		int multidimensionalCoord[] = new int[size];
		int i = size - 1;
		while (linearCoord != 0) {
			factorI = factors[i];
			multidimensionalCoord[i--] = linearCoord / factorI;
			linearCoord %= factorI;
		}
		return multidimensionalCoord;
	}

	/**
	 * It creates the target and evidence node list of <code>TreeVariable</code> and the 
	 * product of the target, evidence and total states.
	 * 
	 * @param targetNodeNameList List of the target nodes name.
	 * @param evidenceNodeNameList
	 */
	protected void init(List<String> targetNodeNameList,
			List<String> evidenceNodeNameList) {
		targetNodeList = new TreeVariable[targetNodeNameList.size()];
		evidenceNodeList = new TreeVariable[evidenceNodeNameList.size()];
		statesProduct = 1;
		targetStatesProduct = 1;
		evidenceStatesProduct = 1;

		// Create list of target TreeVariable
		int count = 0;
		for (String targetNodeName : targetNodeNameList) {
			Node targetNode = net.getNode(targetNodeName);

			targetNodeList[count] = (TreeVariable) targetNode;

			targetStatesProduct = multiplyOrOverflow(targetStatesProduct, targetNode.getStatesSize());
			count++;
		}

		// Create list of evidence TreeVariable
		count = 0;
		for (String evidenceNodeName : evidenceNodeNameList) {
			Node evidenceNode = net.getNode(evidenceNodeName);

			evidenceNodeList[count] = (TreeVariable) evidenceNode;

			evidenceStatesProduct = multiplyOrOverflow(evidenceStatesProduct, evidenceNode.getStatesSize());
			count++;
		}

		statesProduct = evidenceStatesProduct == PRODUCT_OVERFLOW ? PRODUCT_OVERFLOW
				: multiplyOrOverflow(targetStatesProduct, evidenceStatesProduct);
	}

	/**
	 * @return product * states, or {@link #PRODUCT_OVERFLOW} if product already is it or the
	 * result does not fit in an int (#73).
	 */
	private static int multiplyOrOverflow(int product, int states) {
		if (product == PRODUCT_OVERFLOW) {
			return PRODUCT_OVERFLOW;
		}
		try {
			return Math.multiplyExact(product, states);
		} catch (ArithmeticException e) {
			return PRODUCT_OVERFLOW;
		}
	}

	/**
	 * @return the number of combinations of the states of the target and evidence nodes set by
	 * {@link #init(List, List)}, exactly, also when it does not fit in an int (#73).
	 */
	protected BigInteger getStatesProductExact() {
		BigInteger product = BigInteger.ONE;
		for (TreeVariable node : targetNodeList) {
			product = product.multiply(BigInteger.valueOf(node.getStatesSize()));
		}
		for (TreeVariable node : evidenceNodeList) {
			product = product.multiply(BigInteger.valueOf(node.getStatesSize()));
		}
		return product;
	}

	protected void loadNetwork(String netFileName) throws LoadException, IOException {
		File netFile = new File(netFileName);
		String fileExt = netFileName.substring(netFileName.length() - 3);

		BaseIO io = null;
		if (fileExt.equalsIgnoreCase("xml")) {
			io = new XMLBIFIO();
		} else if (fileExt.equalsIgnoreCase("net")) {
			io = new NetIO();
		} else {
			throw new LoadException(
					"The network must be in XMLBIF 0.5 or NET format!");
		}
		net = (ProbabilisticNetwork)io.load(netFile);
	}
	
	protected static void show(float[][] a) {
        for (int i = 0; i < a.length; i++) {
            for (int j = 0; j < a[0].length; j++) {
                System.out.printf("%6.4f ", a[i][j]);
            }
            System.out.println();
        }
        System.out.println();
    }
	
	/* CANCELLATION BEGIN (issue #121) */

	private volatile boolean cancelled = false;

	public void cancel() {
		cancelled = true;
	}

	/**
	 * @return true if {@link #cancel()} was called or the current thread was interrupted
	 */
	public boolean isCancelled() {
		return cancelled || Thread.currentThread().isInterrupted();
	}

	/**
	 * Called in the evaluation's loops: stops the evaluation if it was cancelled. Leaves
	 * the thread's interrupted status as it is.
	 * @throws EvaluationCancelledException if {@link #isCancelled()}
	 */
	protected void checkCancelled() throws EvaluationCancelledException {
		if (isCancelled()) {
			throw new EvaluationCancelledException();
		}
	}

	/**
	 * A listener for a Monte Carlo sampler that stops the sampling once this evaluation
	 * is cancelled. The sampler then just returns, so call {@link #checkCancelled()}
	 * after it.
	 */
	protected SampleGenerationListener stopSamplingWhenCancelled() {
		return new SampleGenerationListener() {
			public boolean onSampleGenerated(IMonteCarloSampling sampler, long sampleNumber) {
				return !isCancelled();
			}
		};
	}

	/* CANCELLATION END */

	/* LONG TASK BEGIN */

	private List<ILongTaskProgressObserver> observers = new ArrayList<ILongTaskProgressObserver>();
	
	public void registerObserver(ILongTaskProgressObserver observer) {
		observers.add(observer); 
	}

	public void removeObserver(ILongTaskProgressObserver observer) {
		observers.remove(observer); 
	}

	public void notityObservers(LongTaskProgressChangedEvent event) {
		for(ILongTaskProgressObserver observer: observers){
			observer.update(event); 
		}
	}
	
	protected int maxProgress = 100;
	
	public int getMaxProgress() {
		return maxProgress;
	}
	
	protected int currentProgress = 0;
	
	public int getCurrentProgress() {
		return currentProgress;
	}
	
	public int getPercentageDone() {
		return Math.round((float)currentProgress / maxProgress * 10000);
	}
	
	protected String currentProgressStatus = "";
	
	public String getCurrentProgressStatus() {
		return currentProgressStatus;
	}
	
	protected int lastProgressUpdated = 0;
	
	/**
	 * As this progress is an approximation, it is going to be updated 
	 * until it reaches 98%. Then the progress is not going to be updated anymore 
	 * to avoid getting to 100% before the task is done.
	 */
	protected void updateProgress(int progress, String progressStatus){
		currentProgress = progress;
		currentProgressStatus = progressStatus;
		
		// Avoid updating too much.
		// Just update if the delta is greater than step (currentProgress - lastProgressUpdated > step)
		// or every third of one percent (currentProgress % step == 0)
		int step = Math.max(1, (int)(maxProgress * 0.01/3)); // 0 for a small sample, and % 0 ended the run (#3939)
		boolean update = progress - lastProgressUpdated > step || currentProgress % step == 0;
		if (update && getPercentageDone() < 9800) {
			lastProgressUpdated = currentProgress;
			LongTaskProgressChangedEvent event = new LongTaskProgressChangedEvent(getCurrentProgressStatus(), getPercentageDone()); 
			notityObservers(event); 
		}
	}
	
	protected void updateProgress(int progress){
		updateProgress(progress, ""); 
	}
	
	/* LONG TASK END */

}
