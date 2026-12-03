package unbbayes.evaluation;

import java.io.IOException;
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

	public float getEvidenceSetPCC() throws EvaluationException;
	
	public List<EvidenceEvaluation> getEvidenceEvaluationList();
	
	public List<EvidenceEvaluation> getBestIndividualPCC() throws EvaluationException;
	
	public List<EvidenceEvaluation> getBestIndividualCostRate() throws EvaluationException;
	
	public List<EvidenceEvaluation> getBestMarginalImprovement() throws EvaluationException;
	
	public void evaluate(String netFileName, List<String> targetNodeNameList,
			List<String> evidenceNodeNameList, boolean onlyGCM)  throws LoadException, IOException, JAXBException, EvaluationException;

	public void evaluate(ProbabilisticNetwork net,
			List<String> targetNodeNameList, List<String> evidenceNodeNameList, boolean onlyGCM)  throws EvaluationException;


}
