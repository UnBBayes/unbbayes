package unbbayes.learning.bench;

/**
 * One learning problem of the benchmark (issue #828): a training sample from a known network.
 * The true structure itself is not given; only its node order is, for learners that need an order
 * (K2) and are benchmarked with the true one as an upper bound.
 */
public class LearningTask {

	private final String network;
	private final Dataset data;
	private final long seed;
	private final int[] trueOrder;
	private final int[] presentationOrder;

	/**
	 * @param network   the name of the network the data was sampled from.
	 * @param data      the training data.
	 * @param seed      the seed of this run; learners that need randomness (a random order, random
	 *                  restarts) should derive it from this seed.
	 * @param trueOrder a topological order of the true network, as column indexes of
	 *                  {@code data}.
	 * @param presentationOrder a seeded random permutation of the columns: the order in which
	 *                  learners should see the variables (and the column order of the CSV files
	 *                  the external baselines read), so that no learner gains from the order of
	 *                  the network file, which is often topological.
	 */
	public LearningTask(String network, Dataset data, long seed, int[] trueOrder, int[] presentationOrder) {
		this.network = network;
		this.data = data;
		this.seed = seed;
		this.trueOrder = trueOrder.clone();
		this.presentationOrder = presentationOrder.clone();
	}

	/**
	 * @return the order in which to present the variables to an order-sensitive learner (a seeded
	 *         random permutation of the column indexes; "K2, random order" uses it as its order).
	 */
	public int[] getPresentationOrder() {
		return presentationOrder.clone();
	}

	/** @return the name of the network the data came from. */
	public String getNetwork() {
		return network;
	}

	/** @return the training data. */
	public Dataset getData() {
		return data;
	}

	/** @return the seed of this run. */
	public long getSeed() {
		return seed;
	}

	/**
	 * @return a topological order of the true network (column indexes). Using it gives a learner
	 *         knowledge the others do not have; say so in its name.
	 */
	public int[] getTrueOrder() {
		return trueOrder.clone();
	}
}
