package unbbayes.simulation.likelihoodweighting.inference;

import org.apache.commons.math3.stat.descriptive.SummaryStatistics;

import unbbayes.prs.Network;
import unbbayes.prs.bn.IterativeSecondOrderJunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.simulation.likelihoodweighting.sampling.SecondOrderLikelihoodWeightingSampling;
import unbbayes.util.extension.bn.inference.IInferenceAlgorithm;

/**
 * Implementation of {@link LikelihoodWeightingInference}
 * which uses {@link SecondOrderLikelihoodWeightingSampling}
 * by default as the underlying sampler/simulator.
 * The network property ({@link Network#getProperty(String)})
 * of {@link IterativeSecondOrderJunctionTreeAlgorithm#STATE_SUMMARY_STATISTICS_PROPERTY_NAME}
 * will be filled with {@link SummaryStatistics}.
 * @author Shou Matsumoto
 */
public class SecondOrderLikelihoodWeightingInference extends LikelihoodWeightingInference {

	/**
	 * Default constructor is not private,
	 * to make inheritance easy.
	 * However, public access should be with {@link #getInstance()}
	 */
	protected SecondOrderLikelihoodWeightingInference() {
		setLikelihoodWeightingSampler(SecondOrderLikelihoodWeightingSampling.getInstance());
	}
	
	public static IInferenceAlgorithm getInstance() {
		SecondOrderLikelihoodWeightingInference ret = new SecondOrderLikelihoodWeightingInference();
		ret.setNTrials(100);		// 100 iterations by default
		ret.setTimeMillis(30000);	// 30 seconds max
		return ret;
	}


}
