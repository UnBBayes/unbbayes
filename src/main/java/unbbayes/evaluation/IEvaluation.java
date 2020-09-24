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
