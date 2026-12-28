package unbbayes.evaluation;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import javax.xml.bind.JAXBException;

import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.io.exception.LoadException;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.util.longtask.ILongTaskProgressObservable;

public interface IEvaluation extends ILongTaskProgressObservable {

	public float[][] getEvidenceSetCM();
	
	/**
	 * Returns the estimated standard error of {@link #getEvidenceSetPCC()} as an estimate of the
	 * exact PCC: the sampling error of an approximate evaluation, 0 for an exact one. Unless the
	 * sample has few trials of some target state, the exact PCC is within two standard errors of
	 * the estimate about 95% of the time. Only valid after an evaluation.
	 * @return the standard error, or NaN if it cannot be estimated (no evaluation yet, or a
	 * target state sampled fewer than twice).
	 */
	public float getError();

	/**
	 * Returns the target states that a sampling evaluation never sampled. Their columns of the
	 * confusion matrices are zeros rather than estimates and {@link #getError()} is NaN, so the
	 * user should raise the sample size (#69). Only valid after an evaluation.
	 * @return the names of those states; empty if every state was sampled or the evaluation
	 * is exact (the default).
	 */
	public default List<String> getUnsampledTargetStates() {
		return Collections.emptyList();
	}

	/**
	 * Returns the target states that can't happen: their probability is 0, given the conditions if
	 * there are any. Their rows and columns of the confusion matrices are zeros, and every PCC is the
	 * mean over the other states (#3803). Only valid after an evaluation.
	 * @return the names of those states; empty if every state can happen (the default).
	 */
	public default List<String> getImpossibleTargetStates() {
		return Collections.emptyList();
	}

	/**
	 * Returns the probability of correct classification (PCC) of the whole evidence set: the mean of
	 * the confusion matrix's diagonal over the target states that can happen, each with the same weight.
	 */
	public float getEvidenceSetPCC() throws EvaluationException;
	
	public List<EvidenceEvaluation> getEvidenceEvaluationList();
	
	public List<EvidenceEvaluation> getBestIndividualPCC() throws EvaluationException;
	
	public List<EvidenceEvaluation> getBestIndividualCostRate() throws EvaluationException;
	
	public List<EvidenceEvaluation> getBestMarginalImprovement() throws EvaluationException;
	
	public void evaluate(String netFileName, List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM)  throws LoadException, IOException, JAXBException, EvaluationException;

	public void evaluate(ProbabilisticNetwork net,
			List<String> targetNodeNameList, List<String> evidenceNodeNameList, boolean onlyGCM)  throws EvaluationException;

	/**
	 * Asks a running evaluation to stop, from any thread. The evaluation checks the request
	 * in its loops and then throws {@link unbbayes.evaluation.exception.EvaluationCancelledException}
	 * from {@code evaluate}. Interrupting the thread that runs the evaluation has the same
	 * effect. Replaces stopping the thread with {@code Thread.stop()} (issue #121).
	 */
	public void cancel();


}
