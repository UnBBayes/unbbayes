import java.util.Arrays;

import unbbayes.gui.option.extension.AutomaticAbsortionJunctionTreeOptionPanel;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.inference.extension.AssetAwareInferenceAlgorithm;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * The junction tree with automatic absorption (LPE), made by its option panel as the window makes it. Each propagation takes the
 * evidence into the network for good, and deletes the nodes with a state: those aren't shown, the others have to be right. So
 * there is nothing to take back or to clear, and new probabilities that were absorbed earlier move with what comes later: the
 * right numbers are worked out one propagation after the other, on the table of all combinations.
 */
final class AbsorptionMethod extends UnBBayesMethod {

	private IInferenceAlgorithm algorithm;
	/** The probability of each combination with what has been absorbed, and which evidence that was. */
	private double[] joint;
	private final java.util.Set<RandomCase.Evidence> absorbed = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
	private RandomCase.Evidence[] pending;
	private double[] pendingJoint;

	AbsorptionMethod() {
		super("absorption");
	}

	@Override
	public boolean takes(Kind kind) {
		return kind != Kind.UNCERTAIN; // the panel has soft evidence, not likelihoods
	}

	@Override
	public boolean has(Situation situation) {
		return situation != Situation.EARLY && situation != Situation.UNCERTAIN && situation != Situation.TAKEN_BACK && situation != Situation.CLEARED
				&& situation != Situation.TABLE && situation != Situation.ARC;
	}

	@Override
	protected void compile() throws Exception {
		absorbed.clear();
		joint = of.answer(new RandomCase.Evidence[of.states.length]).joint;
		algorithm = new AutomaticAbsortionJunctionTreeOptionPanel().getInferenceAlgorithm();
		algorithm.setNetwork(network);
		algorithm.run();
	}

	@Override
	protected void compileAgain() throws Exception {
		throw new UnsupportedOperationException();
	}

	@Override
	public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
		double[] next = joint.clone();
		RandomCase.Evidence[] news = new RandomCase.Evidence[evidence.length];
		for (int i = 0; i < evidence.length; i++) {
			if (evidence[i] != null && !absorbed.contains(evidence[i])) {
				news[i] = evidence[i];
			}
		}
		RandomCase.Answer ret = new RandomCase.Answer();
		int[] state = new int[now.states.length];
		for (int c = 0; c < next.length; c++) {
			decode(c, state);
			for (int i = 0; i < news.length; i++) {
				if (news[i] != null && !news[i].isNewProbabilities) {
					next[c] *= news[i].numbers[state[i]];
				}
			}
			ret.total += next[c];
		}
		if (ret.total == 0 || !fit(next, news)) {
			ret.total = 0;
			return ret;
		}
		ret.joint = next;
		ret.probabilities = sums(next);
		ret.samplesForOne = 1;
		pending = evidence.clone();
		pendingJoint = next;
		return ret;
	}

	/** Iterative proportional fitting of the nodes with new probabilities. */
	private boolean fit(double[] table, RandomCase.Evidence[] news) {
		int[] state = new int[of.states.length];
		for (int round = 0; round < 2000; round++) {
			double miss = 0;
			for (int i = 0; i < news.length; i++) {
				if (news[i] == null || !news[i].isNewProbabilities) {
					continue;
				}
				double[] now = sums(table)[i];
				for (int s = 0; s < now.length; s++) {
					if (Double.isNaN(now[s]) || now[s] == 0 && news[i].numbers[s] > 0) {
						return false;
					}
					miss = Math.max(miss, Math.abs(now[s] - news[i].numbers[s]));
				}
				for (int c = 0; c < table.length; c++) {
					decode(c, state);
					table[c] *= now[state[i]] == 0 ? 0 : news[i].numbers[state[i]] / now[state[i]];
				}
			}
			if (miss < 1e-10) {
				return true;
			}
		}
		return false;
	}

	private double[][] sums(double[] table) {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.states[i]];
		}
		int[] state = new int[of.states.length];
		double total = 0;
		for (int c = 0; c < table.length; c++) {
			decode(c, state);
			total += table[c];
			for (int i = 0; i < ret.length; i++) {
				ret[i][state[i]] += table[c];
			}
		}
		for (double[] each : ret) {
			for (int s = 0; s < each.length; s++) {
				each[s] /= total;
			}
		}
		return ret;
	}

	private void decode(int combination, int[] state) {
		for (int i = 0; i < of.states.length; i++) {
			state[i] = combination % of.states[i];
			combination /= of.states[i];
		}
	}

	@Override
	public void takeBack(int node) throws Exception {
		super.takeBack(node);
	}

	@Override
	public void clear() throws Exception {
		algorithm.reset(); // only reached before anything is absorbed
	}

	@Override
	public Shown calculate(long samples) throws Refused, Exception {
		try {
			algorithm.propagate();
		} catch (ImpossibleEvidenceException e) {
			throw new Refused(e);
		}
		for (RandomCase.Evidence each : pending) {
			if (each != null) {
				absorbed.add(each);
			}
		}
		joint = pendingJoint;
		return new Shown(shownMarginals(), null, 0);
	}

	private double[][] shownMarginals() {
		double[][] ret = new double[of.states.length][];
		for (int i = 0; i < ret.length; i++) {
			ret[i] = new double[of.states[i]];
			Node node = network.getNode("N" + i);
			if (node == null) {
				Arrays.fill(ret[i], LEFT_OUT);
				continue;
			}
			for (int s = 0; s < ret[i].length; s++) {
				ret[i][s] = variable(i).getMarginalAt(s);
			}
		}
		return ret;
	}

	@Override
	public Shown shown() {
		return new Shown(shownMarginals(), null, 0);
	}
}
