package unbbayes.datamining.discretize.sample;

import java.util.Map.Entry;

import org.apache.commons.math3.distribution.TriangularDistribution;
import org.apache.commons.math3.random.RandomGenerator;
import org.apache.commons.math3.random.SynchronizedRandomGenerator;
import org.apache.commons.math3.random.Well19937c;

import unbbayes.datamining.datamanipulation.InstanceSet;

/**
 * Performs the inverse of discretization
 * (i.e. generates numeric samples from discretized states),
 * based on triangular distribution.
 * @author Shou Matsumoto
 */
public class TriangularDistributionSampler extends UniformDistributionSampler {


	private float modeRatio = 1f;

	/** One generator for all samples: setting one up costs far more than drawing from it (#2617). */
	private final RandomGenerator random = new SynchronizedRandomGenerator(new Well19937c());

	/**
	 * Default constructor kept protected for easy extension
	 */
	protected TriangularDistributionSampler() {}
	
	/**
	 * Constructor initializing fields
	 * @param inst
	 */
	public TriangularDistributionSampler(InstanceSet inst) {
		super(inst);
	}
	
	/**
	 * Sample from triangular distribution rather than uniform distribution.
	 * @see unbbayes.datamining.discretize.sample.UniformDistributionSampler#generateSample(java.lang.String)
	 */
	@Override
	public float generateSample(String stateLabel) {
		// parse the label in order to extract range (lower and upper bounds);
  		Entry<Float, Float> lowerUpperBin = getStateIntervalParser().parseLowerUpperBin(stateLabel);
  		
  		// sample from triangular dist based on extracted range
  		if (lowerUpperBin != null ) {
  			if (lowerUpperBin.getKey() >= lowerUpperBin.getValue()) {
  				// this should also handle interval [0,0]
  				return lowerUpperBin.getKey();
  			}
  			
  			float mode = lowerUpperBin.getKey() + (lowerUpperBin.getValue() - lowerUpperBin.getKey())*getModeRatio();
  			// rounding (or a ratio outside 0 to 1) may leave the interval, which TriangularDistribution refuses
  			mode = Math.max(lowerUpperBin.getKey(), Math.min(mode, lowerUpperBin.getValue()));
  			
  			// use triangular distribution if lower/upper bins are consistent
  			getLogger().debug("Sampling from triangular distribution. Lower = " 
  					+ lowerUpperBin.getKey() 
  					+ ", upper = " + lowerUpperBin.getValue()
  					+ ", mode = " + mode);
  			
  			TriangularDistribution distribution = new TriangularDistribution (
  					random,
  					lowerUpperBin.getKey(), 	// lower bound
  					mode, 					// commons-math takes the mode second
  					lowerUpperBin.getValue() 	// upper bound
					);
  			
  			return (float)distribution.sample();
  		}
  		
  		throw new RuntimeException("Could not extract reasonable upper/lower bounds from " + stateLabel + ". Extracted: " + lowerUpperBin);
  		
	}

	/* (non-Javadoc)
	 * @see unbbayes.datamining.discretize.IDiscretization#getName()
	 */
	public String getName() {
		return "Triangular distribution";
	}

	/**
	 * @return value between 0 and 1 which
	 * represents how close the mode of triangular distribution
	 * is close to the lower bound (when 0)
	 * or to the upper bound (when 1).
	 */
	public float getModeRatio() {
		return modeRatio;
	}

	/**
	 * @param modeRatio :
	 * value between 0 and 1 which
	 * represents how close the mode of triangular distribution
	 * is close to the lower bound (when 0)
	 * or to the upper bound (when 1).
	 */
	public void setModeRatio(float modeRatio) {
		this.modeRatio = modeRatio;
	}


}
