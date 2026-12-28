package unbbayes.evaluation;

import unbbayes.evaluation.exception.EvaluationException;

public class EvidenceEvaluation {

	private String name;

	private float cost = MemoryEfficientApproximateEvaluation.UNSET_VALUE;

	// Individual probability of correct classification
	private float individualPCC = MemoryEfficientApproximateEvaluation.UNSET_VALUE;

	// Individual local confusion matrix
	private float[][] LCM;

	// Probability of correct classification of the evidence set without
	// this evidence
	private float marginalPCC = MemoryEfficientApproximateEvaluation.UNSET_VALUE;

	// Local confusion matrix of the evidence set without this evidence
	private float[][] marginalCM;

	// The evidence set PCC minus the setPCC (PCC of the set without this
	// evidence)
	private float marginalImprovement = MemoryEfficientApproximateEvaluation.UNSET_VALUE;

	// Individual PCC divided by its cost
	private float marginalCost = MemoryEfficientApproximateEvaluation.UNSET_VALUE;

	// Evidence set PCC used to compute the marginal improvement
	private float evidenceSetPcc;

	// How many target states can happen; 0 stands for all of them (#3803)
	private int possibleTargetStates;

	public EvidenceEvaluation(String name, float evidenceSetPcc) {
		this.name = name;
		this.evidenceSetPcc = evidenceSetPcc;
	}

	public EvidenceEvaluation(String name, float evidenceSetPcc, float cost) {
		this(name, evidenceSetPcc);
		this.cost = cost;
	}

	/**
	 * Sets how many target states can happen, so that both PCCs leave the others out, as the PCC of
	 * the evidence set does (#3803). Call it before the first PCC is read.
	 * @param possibleTargetStates the number of states; 0, the default, stands for all of them.
	 */
	void setPossibleTargetStates(int possibleTargetStates) {
		this.possibleTargetStates = possibleTargetStates;
	}

	public float getIndividualPCC() throws EvaluationException {
		if (individualPCC == MemoryEfficientApproximateEvaluation.UNSET_VALUE) {
			if (LCM == null) {
				throw new EvaluationException(
						"Must calculate individual LCM before computing individual PCC.");
			}
			individualPCC = AEvaluation.pcc(LCM, possibleTargetStates);
		}
		return individualPCC;
	}

	public float getMarginalPCC() throws EvaluationException {
		if (marginalPCC == MemoryEfficientApproximateEvaluation.UNSET_VALUE) {
			if (marginalCM == null) {
				throw new EvaluationException(
						"Must calculate marginal LCM before computing marginal PCC.");
			}
			marginalPCC = AEvaluation.pcc(marginalCM, possibleTargetStates);
		}
		return marginalPCC;
	}

	public float getMarginalImprovement() throws EvaluationException {
		if (marginalImprovement == MemoryEfficientApproximateEvaluation.UNSET_VALUE) {
			marginalImprovement = evidenceSetPcc - getMarginalPCC();
		}
		return marginalImprovement;
	}

	public float getMarginalCost() throws EvaluationException {
		if (marginalCost == MemoryEfficientApproximateEvaluation.UNSET_VALUE) {
			if (cost == MemoryEfficientApproximateEvaluation.UNSET_VALUE) {
				throw new EvaluationException(
						"Must set cost before computing cost rate.");
			}
			try {
				marginalCost =  cost / (getIndividualPCC() * 100);
			} catch(EvaluationException e) {
				throw new EvaluationException(
				"Must calculate individual Pcc before computing cost rate." + " " + e.getMessage());
			}
		}
		return marginalCost;
	}

	public float getCost() {
		return cost;
	}

	public void setCost(float cost) {
		this.cost = cost;
	}

	public float[][] getIndividualLCM() {
		return LCM;
	}

	public void setLCM(float[][] LCM) {
		this.LCM = LCM;
	}

	public float[][] getMarginalCM() {
		return marginalCM;
	}

	public void setMarginalCM(float[][] marginalCM) {
		this.marginalCM = marginalCM;
	}

	public String getName() {
		return name;
	}

}
