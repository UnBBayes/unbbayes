package unbbayes.prs.mebn.ssbn;

import java.text.NumberFormat;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import unbbayes.prs.bn.JeffreyRuleLikelihoodExtractor;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;

/**
 * New probabilities that the user gave to a node: what it should end on in the answer (#3482). The other kind of uncertain evidence, a likelihood, says
 * how often one would see a sign in each state, and promises no numbers in the answer.
 * <p>
 * One such node ends on its numbers. Several can move each other, because each one is set by itself, from the probabilities that the other
 * evidence gives, as Core does. {@link SSBN#getMissedNumbers()} says which.
 */
public final class NewProbabilities {

	/** A node that ends no farther than this from its numbers is on them. */
	public static final float TOLERANCE = 0.01f;

	/** The states of the evidence add up to 1 but for the rounding of floats: what is missing is no probability for the other states. */
	private static final float ROUNDING = 1e-5f;

	private final String name;
	private final TreeVariable node;
	private final float[] given;

	/**
	 * @param finding a node for which {@link #areGivenTo} is true
	 * @param node    its node in the network, which knows the probabilities of the answer
	 */
	public NewProbabilities(SimpleSSBNNode finding, TreeVariable node) {
		StringBuilder name = new StringBuilder(finding.getResidentNode().getName()).append('(');
		for (int i = 0; i < finding.getEntityArray().length; i++) {
			name.append(i == 0 ? "" : ", ").append(finding.getEntityArray()[i].getInstanceName());
		}
		this.name = name.append(')').toString();
		this.node = node;
		given = numbersOf((SoftEvidenceEntity) finding.getState(), node.getStatesSize());
		float sum = 0;
		for (float each : given) {
			sum += each;
		}
		for (int i = 0; i < given.length && sum > 0; i++) {
			given[i] /= sum;
		}
	}

	/** @return whether the evidence of a node is of this kind */
	public static boolean areGivenTo(SimpleSSBNNode finding) {
		return areGivenBy(finding.getState());
	}

	/** @return whether the value of a finding is of this kind */
	public static boolean areGivenBy(Entity state) {
		return state instanceof SoftEvidenceEntity
				&& ((SoftEvidenceEntity) state).getLikelihoodExtractor() instanceof JeffreyRuleLikelihoodExtractor;
	}

	/** @return a number for each state; the states without one share what is missing to 1 */
	static float[] numbersOf(SoftEvidenceEntity evidence, int states) {
		List<Float> declared = evidence.getSoftEvidence();
		float[] numbers = new float[states];
		float sum = 0;
		for (int i = 0; i < Math.min(states, declared.size()); i++) {
			numbers[i] = declared.get(i);
			sum += numbers[i];
		}
		if (sum < 1 - ROUNDING) {
			for (int i = declared.size(); i < states; i++) {
				numbers[i] = (1 - sum) / (states - declared.size());
			}
		}
		return numbers;
	}

	/** @return the node as a question is written, such as <code>HarmPotential(ST3, T0)</code> */
	public String getName() {
		return name;
	}

	/** @return the node of the network */
	public TreeVariable getNode() {
		return node;
	}

	/** @return what the user gave to a state; all states add up to 1 */
	public float getGiven(int state) {
		return given[state];
	}

	/** @return the probability of a state in the answer */
	public float getInAnswer(int state) {
		return node.getMarginalAt(state);
	}

	/** @return the name of a state */
	public String getStateName(int state) {
		return node.getStateAt(state);
	}

	/** @return what the user gave to a state, as a percentage: "20%" */
	public String givenText(int state, Locale locale) {
		NumberFormat format = NumberFormat.getPercentInstance(locale);
		format.setMaximumFractionDigits(4);
		return format.format(Math.round(given[state] * 1e6) / 1e6); // 0.2f is 0.200000003
	}

	/** @return the probability of a state in the answer, as a percentage: "13.0%" */
	public String inAnswerText(int state, Locale locale) {
		NumberFormat format = NumberFormat.getPercentInstance(locale);
		format.setMinimumFractionDigits(1);
		format.setMaximumFractionDigits(1);
		return format.format(getInAnswer(state));
	}

	/** @return how many states there are */
	public int getStatesSize() {
		return given.length;
	}

	/** @return the state that is farthest from its number in the answer */
	public int getFarthestState() {
		int farthest = 0;
		for (int i = 1; i < given.length; i++) {
			if (difference(i) > difference(farthest)) {
				farthest = i;
			}
		}
		return farthest;
	}

	private float difference(int state) {
		return Math.abs(getInAnswer(state) - given[state]);
	}

	/** @return whether a state is more than {@link #TOLERANCE} from its number in the answer */
	public boolean isMissed(int state) {
		return difference(state) > TOLERANCE + ROUNDING;
	}

	/** @return how far the {@link #getFarthestState() farthest state} is from its number */
	public float getLargestDifference() {
		return difference(getFarthestState());
	}

	/**
	 * What must be entered in the network so that the node ends on its numbers: for each state, the given number divided by the probability that the
	 * other evidence gives it. The largest is 1.
	 *
	 * @param now the network's node, or this one in another network, with only the other evidence propagated
	 * @throws ImpossibleNumbersException if a state has a number but can't be true
	 */
	public float[] ratioTo(TreeVariable now) throws ImpossibleNumbersException {
		float[] ratio = new float[given.length];
		float sum = 0, largest = 0;
		for (int i = 0; i < ratio.length; i++) {
			sum += now.getMarginalAt(i);
		}
		if (!(sum > 0)) { // the other evidence has no answer by itself. These numbers change nothing in that, and FindingsCheck says why
			Arrays.fill(ratio, 1);
			return ratio;
		}
		for (int i = 0; i < ratio.length; i++) {
			float probability = now.getMarginalAt(i);
			if (given[i] > 0) {
				if (probability <= 0) {
					throw new ImpossibleNumbersException(this, i);
				}
				ratio[i] = given[i] / probability;
				largest = Math.max(largest, ratio[i]);
			}
		}
		for (int i = 0; i < ratio.length && largest > 0; i++) { // only what is between them counts, and the engine puts them in a table of probabilities
			ratio[i] /= largest;
		}
		return ratio;
	}
}
