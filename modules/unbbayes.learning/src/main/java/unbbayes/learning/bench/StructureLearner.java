package unbbayes.learning.bench;

/**
 * A structure learning algorithm, as the benchmark (issue #828) runs it. To put a new learner on
 * the benchmark, implement this interface (usually a few lines around the algorithm's class) and
 * add it to {@link LearningBenchmark#defaultLearners()} or pass it to
 * {@link LearningBenchmark#addLearner(StructureLearner)}.
 * <p>
 * The benchmark times {@link #learn(LearningTask)} with a wall clock, so the call should do the
 * structure search and nothing else. Parameters are fitted by the benchmark itself, the same way
 * for every learner. A learner may return a cyclic graph; the benchmark reports it instead of
 * scoring it.
 */
public interface StructureLearner {

	/**
	 * @return a short, unique name for the results table, e.g. {@code "UnBBayes HC (BDeu 10)"}.
	 *         Avoid commas: the name is written to CSV unquoted.
	 */
	String getName();

	/**
	 * Learns a structure.
	 *
	 * @param task the training data and what else the learner may use (a seed, the true order).
	 * @return the learned graph, over the variables of {@link LearningTask#getData()} in the same
	 *         order.
	 * @throws Exception if the learner fails; the benchmark records the failure and goes on.
	 */
	Dag learn(LearningTask task) throws Exception;
}
