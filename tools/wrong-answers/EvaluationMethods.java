import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.ExactEvaluation;
import unbbayes.evaluation.FastLWApproximateEvaluation;
import unbbayes.evaluation.IEvaluation;
import unbbayes.evaluation.exception.EvaluationException;

/**
 * <i>Evaluate network</i>: how well some nodes tell the state of another one, the target. The numbers are the confusion matrix (how
 * probable each state of the target is on average, when another one is true), its average diagonal (the probability of correct
 * classification), and for each of the nodes the same average with this node alone, without it, and what it adds.
 * <p>
 * The findings are the conditions. The target is the node whose rarest possible state is the most probable, and up to three others tell
 * about it.
 */
final class EvaluationMethods {

	private EvaluationMethods() {
	}

	private abstract static class Evaluation extends SamplerMethods.Repeated {
		/** Chosen by the last {@link #right}: the target first. */
		private List<Integer> chosen;
		/** What is entered; an evaluation takes the findings out of the network. */
		private Runnable[] findings;

		private Evaluation(String name) {
			super(name);
		}

		protected abstract IEvaluation evaluation(long samples);

		@Override
		public boolean allows(RandomCase now, RandomCase.Evidence[] evidence) {
			return Arrays.stream(evidence).filter(each -> each == null).count() >= 2;
		}

		// ---- the right answer, without UnBBayes ----

		@Override
		public RandomCase.Answer right(RandomCase now, RandomCase.Evidence[] evidence) {
			RandomCase.Answer ret = now.answer(evidence);
			chosen = new ArrayList<>();
			for (int i = 0; i < now.states.length; i++) {
				if (evidence[i] == null) {
					chosen.add(i);
				}
			}
			if (ret.probabilities == null) {
				return ret;
			}
			double[][] probabilities = ret.probabilities;
			int target = chosen.get(0);
			for (int each : chosen) {
				target = rarest(probabilities[each]) > rarest(probabilities[target]) ? each : target;
			}
			chosen.remove((Integer) target);
			chosen.add(0, target);
			chosen = chosen.subList(0, Math.min(chosen.size(), 4));
			List<Integer> others = chosen.subList(1, chosen.size());

			// a state that is hardly ever drawn has no error that can be judged
			double inOneRun = 10000 / ret.samplesForOne;
			boolean isRare = !isExact() && rarest(probabilities[target]) * inOneRun < 50;
			List<double[]> lines = new ArrayList<>();
			double[][] all = matrix(now, ret.joint, probabilities[target], target, others);
			for (double[] line : all) {
				lines.add(line);
			}
			double correct = diagonal(all, probabilities[target]);
			lines.add(new double[] { correct });
			for (int each : others) {
				List<Integer> rest = new ArrayList<>(others);
				rest.remove((Integer) each);
				double without = diagonal(matrix(now, ret.joint, probabilities[target], target, rest), probabilities[target]);
				double alone = diagonal(matrix(now, ret.joint, probabilities[target], target, List.of(each)), probabilities[target]);
				lines.add(new double[] { without, alone, correct - without });
			}
			ret.probabilities = lines.toArray(new double[0][]);
			if (isRare) {
				for (double[] line : ret.probabilities) {
					Arrays.fill(line, NOT_JUDGED);
				}
			}
			return ret;
		}

		protected abstract boolean isExact();

		private static double rarest(double[] probabilities) {
			return Arrays.stream(probabilities).filter(p -> p > 0).min().getAsDouble();
		}

		/** @return line i, column j: how probable state i is on average, for one who sees the others while j is true; 0 where j can't happen */
		private static double[][] matrix(RandomCase now, double[] joint, double[] prior, int target, List<Integer> others) {
			int states = prior.length;
			int size = 1;
			for (int each : others) {
				size *= now.states[each];
			}
			double[][] together = new double[size][states];
			double total = 0;
			for (int c = 0; c < joint.length; c++) {
				int[] state = now.stateOf(c);
				int seen = 0;
				for (int each : others) {
					seen = seen * now.states[each] + state[each];
				}
				together[seen][state[target]] += joint[c];
				total += joint[c];
			}
			double[][] ret = new double[states][states];
			for (double[] seen : together) {
				double sum = Arrays.stream(seen).sum();
				for (int i = 0; sum > 0 && i < states; i++) {
					for (int j = 0; j < states; j++) {
						ret[i][j] += prior[j] == 0 ? 0 : seen[i] / sum * seen[j] / total / prior[j];
					}
				}
			}
			return ret;
		}

		/** The average over the states that can happen. */
		private static double diagonal(double[][] matrix, double[] prior) {
			double sum = 0;
			int count = 0;
			for (int i = 0; i < prior.length; i++) {
				if (prior[i] > 0) {
					sum += matrix[i][i];
					count++;
				}
			}
			return sum / count;
		}

		// ---- the calls of UnBBayes ----

		@Override
		protected void compile() throws Exception {
			findings = new Runnable[of.states.length];
		}

		@Override
		protected void compileAgain() {
			// the evaluation compiles the network itself
		}

		@Override
		public void enter(int node, Kind kind, int state, float[] numbers) {
			findings[node] = () -> {
				try {
					super.enter(node, kind, state, numbers);
				} catch (Exception e) {
					throw new IllegalStateException(e);
				}
			};
		}

		@Override
		public void takeBack(int node) throws Exception {
			findings[node] = null;
			super.takeBack(node);
		}

		@Override
		public void clear() throws Exception {
			for (int i = 0; i < findings.length; i++) {
				takeBack(i);
			}
		}

		@Override
		protected double[][] once(long samples) throws Refused, Exception {
			for (int i = 0; i < findings.length; i++) {
				super.takeBack(i);
				if (findings[i] != null) {
					findings[i].run();
				}
			}
			IEvaluation evaluation = evaluation(samples);
			List<String> names = new ArrayList<>();
			for (int each : chosen) {
				names.add("N" + each);
			}
			List<double[]> lines = new ArrayList<>();
			try {
				evaluation.evaluate(network, names.subList(0, 1), names.subList(1, names.size()), false);
				for (float[] line : evaluation.getEvidenceSetCM()) {
					lines.add(numbers(line));
				}
				lines.add(numbers(evaluation.getEvidenceSetPCC()));
				for (EvidenceEvaluation each : evaluation.getEvidenceEvaluationList()) {
					lines.add(numbers(each.getMarginalPCC(), each.getIndividualPCC(), each.getMarginalImprovement()));
				}
			} catch (EvaluationException e) {
				throw new Refused(e);
			}
			return lines.toArray(new double[0][]);
		}

		private static double[] numbers(float... values) {
			double[] ret = new double[values.length];
			for (int i = 0; i < ret.length; i++) {
				ret[i] = values[i];
			}
			return ret;
		}
	}

	/** Adds up all combinations. It has no conditions: the assistant's action refuses them. */
	static final class Exact extends Evaluation {
		Exact() {
			super("evaluate-exact");
		}

		@Override
		protected IEvaluation evaluation(long samples) {
			return new ExactEvaluation();
		}

		@Override
		protected boolean isExact() {
			return true;
		}

		@Override
		public int rarest() {
			return Integer.MAX_VALUE;
		}

		@Override
		public boolean takes(Kind kind) {
			return false;
		}

		@Override
		public boolean has(Situation situation) {
			return situation == Situation.NOTHING || situation == Situation.TABLE || situation == Situation.ARC || situation == Situation.SAVED;
		}

		@Override
		public Shown calculate(long samples) throws Refused, Exception {
			return new Shown(once(samples), null, 0);
		}
	}

	/** Likelihood weighting: what the window does. One run has a fifth of the samples. */
	static final class Sampled extends Evaluation {
		Sampled() {
			super("evaluate");
		}

		@Override
		protected IEvaluation evaluation(long samples) {
			return new FastLWApproximateEvaluation((int) (samples / 5), random.nextLong());
		}

		@Override
		protected boolean isExact() {
			return false;
		}

		@Override
		public boolean takes(Kind kind) {
			return kind != Kind.NEW_PROBABILITIES;
		}

		@Override
		public boolean has(Situation situation) {
			return situation != Situation.NEW_PROBABILITIES && situation != Situation.EARLY;
		}
	}
}
