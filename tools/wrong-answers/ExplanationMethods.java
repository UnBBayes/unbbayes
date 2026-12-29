import java.util.Arrays;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.inference.extension.IExplanationJunctionTree;
import unbbayes.prs.bn.inference.extension.JunctionTreeLPEAlgorithm;
import unbbayes.prs.bn.inference.extension.JunctionTreeMAPAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.BayesFactorEdgeStrengthAlgorithm;
import unbbayes.prs.bn.inference.extension.edge.MutualInfoEdgeStrengthAlgorithm;

/** The plug-in for explanations (LPE): the most and the least probable combination, and arc strengths. */
final class ExplanationMethods {

	private ExplanationMethods() {
	}

	/** What the two explanations have in common. After compiling, the window shows probabilities; after a calculation, explanations. */
	private abstract static class Explanation extends UnBBayesMethod {
		protected JunctionTreeMAPAlgorithm algorithm;

		private Explanation(String name) {
			super(name);
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		public boolean has(Situation situation) {
			return situation != Situation.EARLY && situation != Situation.NEW_PROBABILITIES;
		}

		protected abstract JunctionTreeMAPAlgorithm create();

		@Override
		protected void compile() throws Exception {
			algorithm = create();
			algorithm.setNet(network);
			algorithm.run();
		}

		@Override
		protected void compileAgain() throws Exception {
			network.setFirstInitialization(true); // as the window does
			algorithm.run();
		}

		@Override
		public void takeBack(int node) throws Exception {
			super.takeBack(node);
			algorithm.removeVirtualNodes(node(node));
		}

		@Override
		public void clear() throws Exception {
			algorithm.reset();
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			try {
				algorithm.propagate();
				JunctionTreeAlgorithm.checkEvidence(algorithm);
			} catch (ImpossibleEvidenceException e) {
				throw new Refused(e);
			}
			return new Shown(marginals(), null, 0);
		}

		/** @return for each state, the largest (or smallest above 0) probability of a combination with it, and in the last cell that of all */
		protected double[][] best(RandomCase now, RandomCase.Answer answer, boolean isLargest) {
			double[][] ret = new double[now.states.length + 1][];
			for (int i = 0; i < now.states.length; i++) {
				ret[i] = new double[now.states[i]];
			}
			double[] all = new double[1];
			ret[now.states.length] = all;
			for (int c = 0; c < answer.joint.length; c++) {
				double each = answer.joint[c];
				if (each <= 0) {
					continue;
				}
				int[] state = now.stateOf(c);
				for (int i = 0; i < state.length; i++) {
					ret[i][state[i]] = better(ret[i][state[i]], each, isLargest);
				}
				all[0] = better(all[0], each, isLargest);
			}
			return ret;
		}

		private static double better(double before, double each, boolean isLargest) {
			return before == 0 || (isLargest ? each > before : each < before) ? each : before;
		}
	}

	/**
	 * <i>Maximum a Posteriori</i> for all nodes: the most probable combination. A state shows the probability of the best combination
	 * with it, divided by that of the best combination. With some nodes unchecked it can be wrong (#3105); that isn't tried here.
	 */
	static final class MostProbable extends Explanation {
		MostProbable() {
			super("most-probable-explanation");
		}

		@Override
		protected JunctionTreeMAPAlgorithm create() {
			return new JunctionTreeMAPAlgorithm();
		}

		@Override
		public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
			RandomCase.Answer ret = now.answer(evidence);
			if (ret.probabilities != null) {
				double[][] best = best(now, ret, true);
				for (int i = 0; i < now.states.length; i++) {
					for (int s = 0; s < now.states[i]; s++) {
						ret.probabilities[i][s] = best[i][s] / best[now.states.length][0];
					}
				}
			}
			return ret;
		}
	}

	/**
	 * The least probable combination that is possible. The window names it in the status line, and its states show 100%. What the other
	 * states show has no meaning that is written down. So two things are compared for each node: how much more probable the best
	 * combination with the marked state is, and how many states show 100%.
	 */
	static final class LeastProbable extends Explanation {
		private final boolean isStatusLine;
		private RandomCase now;
		private RandomCase.Answer joint;

		LeastProbable(boolean isStatusLine) {
			super(isStatusLine ? "least-probable-status-line" : "least-probable-explanation");
			this.isStatusLine = isStatusLine;
		}

		@Override
		protected JunctionTreeMAPAlgorithm create() {
			return new JunctionTreeLPEAlgorithm();
		}

		/** For each node 1 and 1: the marked state belongs to a least probable combination, and no other state is marked. */
		@Override
		public RandomCase.Answer right(RandomCase of, RandomCase.Evidence[] evidence) {
			now = of;
			joint = of.answer(evidence);
			RandomCase.Answer ret = of.answer(evidence);
			if (ret.probabilities != null) {
				ret.probabilities = new double[isStatusLine ? 1 : of.states.length][];
				Arrays.fill(ret.probabilities, isStatusLine ? new double[] { 1 } : new double[] { 1, 1 });
			}
			return ret;
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			double[][] shown = super.calculate(samples).probabilities;
			if (joint.probabilities == null) {
				return new Shown(shown, null, 0);
			}
			double[][] best = best(now, joint, false);
			double least = best[now.states.length][0];
			if (isStatusLine) {
				Map<INode, Integer> named = ((IExplanationJunctionTree) network.getJunctionTree()).calculateExplanation(network, algorithm).get(0);
				for (int c = 0; c < joint.joint.length; c++) {
					int[] state = now.stateOf(c);
					boolean isNamed = true;
					for (int i = 0; i < state.length; i++) {
						isNamed &= named.get(node(i)) == state[i];
					}
					if (isNamed) {
						return new Shown(new double[][] { { joint.joint[c] / least } }, null, 0);
					}
				}
				throw new IllegalStateException("no combination is named");
			}
			double[][] ret = new double[shown.length][2];
			for (int i = 0; i < shown.length; i++) {
				for (int s = 0; s < shown[i].length; s++) {
					if (shown[i][s] == 1) {
						ret[i][0] = ret[i][1] == 0 ? best[i][s] / least : Math.min(ret[i][0], best[i][s] / least);
						ret[i][1]++;
					}
				}
			}
			return new Shown(ret, null, 0);
		}
	}

	/** Arc strengths by mutual information: for each arc, that of its two nodes given the findings, with the natural logarithm. */
	static final class MutualInformation extends UnBBayesMethod {
		private MutualInfoEdgeStrengthAlgorithm algorithm;

		MutualInformation() {
			super("arc-strength-mutual-information");
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		public boolean has(Situation situation) {
			return situation != Situation.EARLY && situation != Situation.NEW_PROBABILITIES;
		}

		@Override
		protected void compile() throws Exception {
			algorithm = new MutualInfoEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
			algorithm.setNetwork(network);
			compileAgain();
		}

		@Override
		protected void compileAgain() throws Exception {
			network.setFirstInitialization(true);
			algorithm.run();
			network = (ProbabilisticNetwork) algorithm.getNetwork();
		}

		/** Goes back to editing: the window takes the arcs between parents out again. */
		private void edit() {
			algorithm.restoreNetBackup(true);
			network = (ProbabilisticNetwork) algorithm.getNetwork();
		}

		@Override
		public void change(RandomCase to) throws Exception {
			edit();
			super.change(to);
		}

		@Override
		public void saveAndOpen() throws Exception {
			edit();
			super.saveAndOpen();
		}

		@Override
		public void takeBack(int node) throws Exception {
			super.takeBack(node);
			((JunctionTreeAlgorithm) algorithm.getWrappedObject()).removeVirtualNodes(node(node));
		}

		@Override
		public void clear() throws Exception {
			algorithm.reset();
			network = (ProbabilisticNetwork) algorithm.getNetwork();
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			try {
				algorithm.propagate();
			} catch (ImpossibleEvidenceException e) {
				throw new Refused(e);
			} finally {
				network = (ProbabilisticNetwork) algorithm.getNetwork();
			}
			double[][] ret = new double[of.states.length][];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = new double[of.parents[i].length];
				for (int p = 0; p < ret[i].length; p++) {
					Edge edge = network.getEdge(node(of.parents[i][p]), node(i));
					Float strength = edge == null ? null : algorithm.getStrength(edge);
					ret[i][p] = strength == null ? Double.NaN : strength;
				}
			}
			return new Shown(ret, null, 0);
		}

		@Override
		public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
			RandomCase.Answer ret = now.answer(evidence);
			if (ret.probabilities == null) {
				return ret;
			}
			double[][] strengths = new double[now.states.length][];
			for (int i = 0; i < strengths.length; i++) {
				strengths[i] = new double[now.parents[i].length];
				for (int p = 0; p < strengths[i].length; p++) {
					int parent = now.parents[i][p];
					double[][] both = new double[now.states[parent]][now.states[i]];
					double sum = Arrays.stream(ret.joint).sum();
					for (int c = 0; c < ret.joint.length; c++) {
						int[] state = now.stateOf(c);
						both[state[parent]][state[i]] += ret.joint[c] / sum;
					}
					for (int a = 0; a < both.length; a++) {
						for (int b = 0; b < both[a].length; b++) {
							if (both[a][b] > 0) {
								strengths[i][p] += both[a][b] * Math.log(both[a][b] / (ret.probabilities[parent][a] * ret.probabilities[i][b]));
							}
						}
					}
				}
			}
			ret.probabilities = strengths;
			return ret;
		}
	}

	/**
	 * Arc strengths by Bayes factor, on the way from a finding to a main node: the logarithm to base 2 of P(state of the arc's end | state
	 * of its start) / P(state of its end | another state of its start), without the finding, for the states that the algorithm picks. That
	 * is documented as exact only without loops, so networks with a loop aren't compared. Nor are several findings: what is right then
	 * isn't written down.
	 */
	static final class BayesFactor extends UnBBayesMethod {
		private BayesFactorEdgeStrengthAlgorithm algorithm;
		private int main;
		private RandomCase now;
		private RandomCase.Answer joint;

		BayesFactor() {
			super("arc-strength-bayes-factor");
		}

		@Override
		public boolean takes(Kind kind) {
			return kind == Kind.STATE;
		}

		@Override
		public boolean has(Situation situation) {
			return situation == Situation.STATE;
		}

		@Override
		protected void compile() throws Exception {
			algorithm = new BayesFactorEdgeStrengthAlgorithm(new JunctionTreeAlgorithm());
			algorithm.setNetwork(network);
			main = random.nextInt(of.states.length);
			algorithm.setMainVariable(node(main));
			algorithm.run();
			network = (ProbabilisticNetwork) algorithm.getNetwork();
		}

		@Override
		protected void compileAgain() {
			throw new UnsupportedOperationException();
		}

		@Override
		public void clear() {
			throw new UnsupportedOperationException();
		}

		/** Only without a loop, and only with a finding that tells something about the main variable: other arcs have no strength. */
		@Override
		public boolean allows(RandomCase of, RandomCase.Evidence[] evidence) {
			now = of;
			return !hasLoop() && IntStream.range(0, evidence.length).anyMatch(i -> evidence[i] != null && i != main && between(i) != null);
		}

		/** For each node a line with its parents: 0, no distance from the right strength, for an arc between the finding and the main variable. */
		@Override
		public RandomCase.Answer right(RandomCase of, RandomCase.Evidence[] evidence) {
			now = of;
			joint = of.answer(new RandomCase.Evidence[of.states.length]);
			RandomCase.Answer ret = of.answer(evidence);
			if (ret.probabilities != null) {
				ret.probabilities = new double[of.states.length][];
				Arrays.setAll(ret.probabilities, i -> new double[of.parents[i].length]);
				for (double[] line : ret.probabilities) {
					Arrays.fill(line, NOT_JUDGED);
				}
				for (int i = 0; i < evidence.length; i++) {
					for (int[] arc : evidence[i] == null || between(i) == null ? List.<int[]>of() : between(i)) {
						ret.probabilities[arc[0]][arc[1]] = 0;
					}
				}
			}
			return ret;
		}

		/** @return the arcs from the only finding to the main variable; null if it says nothing about it, as with two causes of an unknown node */
		private List<int[]> between(int finding) {
			List<int[]> ret = way(finding, -1);
			return ret == null || ret.stream().map(arc -> arc[0]).distinct().count() < ret.size() ? null : ret;
		}

		/** @return the arcs from this node to the main variable, each as the child and the position of the parent; null if there is no way */
		private List<int[]> way(int node, int from) {
			if (node == main) {
				return new ArrayList<>();
			}
			for (int child = 0; child < now.states.length; child++) {
				for (int p = 0; p < now.parents[child].length; p++) {
					int parent = now.parents[child][p];
					int next = node == child ? parent : node == parent ? child : from;
					List<int[]> rest = next == from ? null : way(next, node);
					if (rest != null) {
						rest.add(new int[] { child, p });
						return rest;
					}
				}
			}
			return null;
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			try {
				algorithm.propagate();
			} catch (ImpossibleEvidenceException e) {
				throw new Refused(e);
			}
			network = (ProbabilisticNetwork) algorithm.getNetwork();
			double[][] ret = new double[now.states.length][];
			Arrays.setAll(ret, i -> new double[now.parents[i].length]);
			for (double[] line : ret) {
				Arrays.fill(line, Double.NaN); // an arc without a strength
			}
			for (Edge edge : network.getEdges()) {
				Float shown = algorithm.getStrength(edge);
				if (shown == null) {
					continue;
				}
				int from = number(edge.getOriginNode());
				int to = number(edge.getDestinationNode());
				double right = strength(from, to);
				int child = Math.max(from, to); // UnBBayes may have turned the arc around
				int parent = Math.min(from, to);
				int position = IntStream.range(0, now.parents[child].length).filter(p -> now.parents[child][p] == parent).findFirst().orElseThrow();
				// both can be infinite; NaN: there is no other state, so no strength is right or wrong
				ret[child][position] = Double.isNaN(right) ? NOT_JUDGED : shown == right ? 0 : shown - right;
			}
			return new Shown(ret, null, 0);
		}

		private static int number(INode node) {
			return Integer.parseInt(node.getName().substring(1));
		}

		private double strength(int from, int to) {
			int fromState = state(from);
			int toState = state(to);
			double[] both = new double[2];
			double[] one = new double[2];
			for (int c = 0; c < joint.joint.length; c++) {
				int[] state = now.stateOf(c);
				int other = state[from] == fromState ? 0 : 1;
				one[other] += joint.joint[c];
				both[other] += state[to] == toState ? joint.joint[c] : 0;
			}
			return Math.log(both[0] / one[0] / (both[1] / one[1])) / Math.log(2);
		}

		private int state(int number) {
			for (Map.Entry<INode, Integer> each : algorithm.getMainStates().entrySet()) {
				if (each.getKey().getName().equals("N" + number)) {
					return each.getValue();
				}
			}
			throw new IllegalStateException("no state for N" + number);
		}

		/** @return whether two ways lead from one node to another, without looking at the directions */
		private boolean hasLoop() {
			int[] group = new int[now.states.length];
			Arrays.setAll(group, i -> i);
			for (int i = 0; i < group.length; i++) {
				for (int parent : now.parents[i]) {
					int from = group[parent];
					int to = group[i];
					if (from == to) {
						return true;
					}
					for (int j = 0; j < group.length; j++) {
						group[j] = group[j] == from ? to : group[j];
					}
				}
			}
			return false;
		}
	}
}
