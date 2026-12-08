package unbbayes.learning.bootstrap;

import java.util.Locale;

import unbbayes.learning.bench.Dag;
import unbbayes.learning.bench.LearningTask;
import unbbayes.learning.bench.StructureLearner;

/**
 * A structure learner that returns the bootstrap averaged network of another learner (issue #833):
 * it runs {@link BootstrapArcStrength} on the task's data and keeps the connections whose strength is
 * above a threshold ({@link ArcStrengths#averagedNetwork(double)}). It lets the learning benchmark
 * (#828) compare model averaging with the learner it averages.
 * <p>
 * The resamples are drawn with the task's seed, and the base learner sees the task's presentation
 * order (so a "true order" learner should not be averaged this way).
 */
public class AveragedNetworkLearner implements StructureLearner {

	private final StructureLearner base;
	private final int replicates;
	private final double threshold;

	/**
	 * @param base       the learner to run on each resample.
	 * @param replicates the number of resamples.
	 * @param threshold  the strength a connection needs to be kept, in [0, 1).
	 */
	public AveragedNetworkLearner(StructureLearner base, int replicates, double threshold) {
		if (replicates < 1) {
			throw new IllegalArgumentException("at least one resample is needed, not " + replicates);
		}
		if (!(threshold >= 0 && threshold < 1)) {
			throw new IllegalArgumentException("the threshold must be in [0, 1), not " + threshold);
		}
		this.base = base;
		this.replicates = replicates;
		this.threshold = threshold;
	}

	/** @return e.g. {@code "UnBBayes Tabu (BIC), bootstrap 100 > 0.5"}. */
	@Override
	public String getName() {
		return String.format(Locale.ROOT, "%s, bootstrap %d > %s", base.getName(), replicates,
				Double.toString(threshold));
	}

	@Override
	public Dag learn(LearningTask task) {
		return new BootstrapArcStrength(base, task.getData()).setReplicates(replicates).setSeed(task.getSeed())
				.setOrder(task.getPresentationOrder()).run().averagedNetwork(threshold);
	}
}
