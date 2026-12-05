/**
 * 
 */
package unbbayes.prs.mebn.simulation.sampling;

import java.util.ArrayList;

import unbbayes.prs.bn.TreeVariable;
import unbbayes.prs.mebn.ssbn.ISSBNGenerator;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBN.State;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator;
import unbbayes.simulation.sampling.GibbsSampling;

/**
 * SSBN algorithm "Grounded Gibbs Sampling": builds the SSBN like the default (Laskey) algorithm, then
 * estimates its probabilities with {@link GibbsSampling} instead of compiling a junction tree.
 * <p>
 * <b>Restarts (#556).</b> MEBN SSBNs are full of deterministic tables (an OR over the instances of an
 * entity, "absurd" states). One Gibbs chain cannot leave a state there, so before #556 the answer depended on
 * the first sample (P(OR = Yes) was 0 % or 100 % instead of 87.5 % on {@code or.ubf}). The sampler now runs
 * many short chains ({@link #DEFAULT_SWEEPS_PER_CHAIN} sweeps each), each from an importance-weighted start,
 * which is right whatever the structure, as the number of chains grows.
 * <p>
 * <b>Honest results (#556).</b> The chains are independent, so their spread measures the error. When the
 * effective number of chains is below {@link #MIN_EFFECTIVE_CHAINS} or a marginal's standard error is above
 * {@link #MAX_STANDARD_ERROR}, a {@link GibbsSamplingWarning} is added to the SSBN; the editor shows it in
 * its warning dialog. That happens when the findings are very unlikely a priori (the Starship situation): a
 * few starts then carry most of the weight.
 * 
 * @author Shou Matsumoto
 *
 */
public class GibbsSamplingSSBNGenerator extends LaskeySSBNGenerator implements
		ISSBNGeneratorBuilder {

	/** Sweeps (one resampling of every node) per chain; short chains mean many independent restarts. */
	public static final int DEFAULT_SWEEPS_PER_CHAIN = 5;

	/** Trials (one resampled node each) per query. */
	public static final int DEFAULT_SAMPLE_SIZE = 100000;

	/**
	 * Time limit per query, in milliseconds. 100000 trials of the 4-node {@code or.ubf} SSBN take about
	 * 0.5 s; bigger SSBNs stop at this limit with fewer chains, and a larger standard error.
	 */
	public static final long DEFAULT_TIME_LIMIT_MILLIS = 3000;

	/** Below this effective number of chains the estimate (and its standard error) is not trusted. */
	public static final double MIN_EFFECTIVE_CHAINS = 30;

	/** Above this standard error of any marginal (as a probability: 2 percentage points), the estimate is not trusted. */
	public static final double MAX_STANDARD_ERROR = 0.02;
	
	private GibbsSampling gibbsSampler = null;

	private String name = "SSBN Generator and Gibbs Sampler";
	
	/**
	 * 
	 */
	public GibbsSamplingSSBNGenerator() {
		this(null);
	}

	/**
	 * This is called in {@link #GibbsSamplingSSBNGenerator(LaskeyAlgorithmParameters)}
	 * in order to initialize attributes.
	 */
	protected void init() {
		if (this.getParameters() == null) {
			// initialize laskey algorithm using default parameter values
			LaskeyAlgorithmParameters param = new LaskeyAlgorithmParameters();
			param.setParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION, "true");
			param.setParameterValue(LaskeyAlgorithmParameters.DO_BUILDER, "true"); 
			param.setParameterValue(LaskeyAlgorithmParameters.DO_PRUNE, "true"); 
			param.setParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION, "true"); 
			this.setParameters(param);
		}
		// initialize gibbs sampler
		this.setGibbsSampler(newGibbsSampler());
	}

	/**
	 * @return a Gibbs sampler with this algorithm's defaults: {@link #DEFAULT_SWEEPS_PER_CHAIN},
	 * {@link #DEFAULT_SAMPLE_SIZE} and {@link #DEFAULT_TIME_LIMIT_MILLIS} (#556)
	 */
	protected GibbsSampling newGibbsSampler() {
		GibbsSampling sampler = new GibbsSampling();
		sampler.setSweepsPerChain(DEFAULT_SWEEPS_PER_CHAIN);
		sampler.setSampleSize(DEFAULT_SAMPLE_SIZE);
		sampler.setElapsedTimeMillis(DEFAULT_TIME_LIMIT_MILLIS);
		return sampler;
	}

	/**
	 * @param _parameters
	 */
	public GibbsSamplingSSBNGenerator(LaskeyAlgorithmParameters _parameters) {
		super(_parameters);
		this.init(); 
	}
	
	/**
	 * This method is customized in order to delegate compilation to {@link GibbsSampling}
	 * @see unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeySSBNGenerator#compileAndInitializeSSBN(unbbayes.prs.mebn.ssbn.SSBN)
	 */
	protected void compileAndInitializeSSBN(SSBN ssbn) throws Exception {
		GibbsSampling sampler = this.getGibbsSampler();
		if (sampler == null) {
			sampler = newGibbsSampler();
		}
		sampler.setNetwork(ssbn.getNetwork());
		// doesn't need to run. We can simply add findings and propagate
//		sampler.run();
		this.addFindings(ssbn);
		sampler.propagate();
		ssbn.setState(State.COMPILED);
		SSBNWarning warning = checkReliability(sampler);
		if (warning != null) {
			if (ssbn.getWarningList() == null) {
				ssbn.setWarningList(new ArrayList<SSBNWarning>());
			}
			ssbn.getWarningList().add(warning);
		}
	}

	/**
	 * Says whether the sampled probabilities can be trusted (#556).
	 * @param sampler the sampler, after a run
	 * @return a {@link GibbsSamplingWarning} if the run had restarts and fewer than
	 * {@link #MIN_EFFECTIVE_CHAINS} effective chains, or a marginal's standard error above
	 * {@link #MAX_STANDARD_ERROR}; null if the estimate is reliable, or if the sampler ran one chain (no
	 * restarts: nothing to measure the error with)
	 */
	protected SSBNWarning checkReliability(GibbsSampling sampler) {
		if (sampler.getSweepsPerChain() <= 0) {
			return null;
		}
		double effective = sampler.getEffectiveChainCount();
		double error = sampler.getLargestStandardError();
		if (effective < MIN_EFFECTIVE_CHAINS || !(error <= MAX_STANDARD_ERROR)) {
			return new GibbsSamplingWarning(sampler.getChainCount(), effective, error);
		}
		return null;
	}
	
	/**
	 * Insert the findings to a compiled SSBN.
	 * This is called in {@link #compileAndInitializeSSBN(SSBN)} in order
	 * to convert the MEBN findings to hard evidences in BN.
	 * <br/>
	 * <br/>
	 * Pre-Requisite: 
	 * <br/>
	 * - All the nodes of the list of findings have only one actual value.
	 * 
	 * @param ssbn: a SSBN which has {@link SSBN#getNetwork()} already compiled.
	 * @see #compileAndInitializeSSBN(SSBN)
	 */
	protected void addFindings(SSBN ssbn) throws SSBNNodeGeneralException{
		
		for(SimpleSSBNNode findingNode: ssbn.getFindingList()){
			
			if(findingNode.getProbNode()!=null){ //Not all findings nodes are at the network. 
				TreeVariable node = findingNode.getProbNode();

				String nameState = findingNode.getState().getName(); 

				boolean ok = false; 
				for(int i = 0; i < node.getStatesSize(); i++){
					if(node.getStateAt(i).equals(nameState)){
						if (!node.isMarginalList()) {
							// make sure to initialize marginal list if it was not initialized yet.
							node.initMarginalList();
						}
						node.addFinding(i);
						ok = true; 
						break; 
					}
				}

				if(!ok){
					throw new SSBNNodeGeneralException("Could not add findings to state " + nameState + " of node " + node); 
				}
			}
			
		}
		
		ssbn.setState(State.WITH_FINDINGS); 
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder#buildSSBNGenerator()
	 */
	public ISSBNGenerator buildSSBNGenerator() throws InstantiationException {
		return this;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder#getName()
	 */
	public String getName() {
		return name;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.extension.ISSBNGeneratorBuilder#setName(java.lang.String)
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * @return the Gibbs sampler to be used in order to compile the grounded BN (SSBN)
	 * in {@link #compileAndInitializeSSBN(SSBN)}
	 */
	public GibbsSampling getGibbsSampler() {
		return gibbsSampler;
	}

	/**
	 * @param gibbsSampler: the Gibbs sampler to be used in order to compile the grounded BN (SSBN)
	 * in {@link #compileAndInitializeSSBN(SSBN)}
	 */
	public void setGibbsSampler(GibbsSampling gibbsSampler) {
		this.gibbsSampler = gibbsSampler;
	}

}
