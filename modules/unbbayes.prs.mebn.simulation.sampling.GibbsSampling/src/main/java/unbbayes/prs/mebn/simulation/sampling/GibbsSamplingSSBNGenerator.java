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
 * <b>Chains (#556, #675).</b> MEBN SSBNs are full of deterministic tables (an OR over the instances of an
 * entity, "absurd" states) and of findings that tie their parents together. One single-site Gibbs chain
 * cannot leave a state there (P(OR = Yes) was 0 % or 100 % instead of 87.5 % on {@code or.ubf}), and
 * importance-weighted restarts degenerated when the findings are unlikely a priori (the Starship situation:
 * 76-79 % instead of 74.58 %). {@link GibbsSampling} now runs {@link GibbsSampling#DEFAULT_CHAINS} block-Gibbs
 * chains from starts that agree with the findings, until they agree with each other (split R-hat) and every
 * standard error is at most half a point, within {@link #DEFAULT_SAMPLE_SIZE} trials and
 * {@link #DEFAULT_TIME_LIMIT_MILLIS}.
 * <p>
 * <b>Honest results (#556).</b> When the chains have not converged ({@link GibbsSampling#isReliable()} is
 * false: R-hat above {@link GibbsSampling#MAX_RELIABLE_R_HAT} or a standard error above
 * {@link GibbsSampling#MAX_RELIABLE_STANDARD_ERROR}), a {@link GibbsSamplingWarning} is added to the SSBN; the
 * editor shows it in its warning dialog.
 * 
 * @author Shou Matsumoto
 *
 */
public class GibbsSamplingSSBNGenerator extends LaskeySSBNGenerator implements
		ISSBNGeneratorBuilder {

	/**
	 * Largest number of trials (one resampled node each) per query, of all chains together. The chains stop
	 * earlier once they have converged: the Starship query needs about 5000 sweeps of each of the 4 chains
	 * (about 460000 trials, under 2 s on a 2025 laptop), the 4-node {@code or.ubf} SSBN a few hundred.
	 */
	public static final int DEFAULT_SAMPLE_SIZE = 2000000;

	/** Time limit per query, in milliseconds: a query that has not converged by then gets a warning. */
	public static final long DEFAULT_TIME_LIMIT_MILLIS = 10000;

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
	 * @return a Gibbs sampler with this algorithm's defaults: {@link GibbsSampling#DEFAULT_CHAINS} chains,
	 * {@link #DEFAULT_SAMPLE_SIZE} and {@link #DEFAULT_TIME_LIMIT_MILLIS} (#556, #675)
	 */
	protected GibbsSampling newGibbsSampler() {
		GibbsSampling sampler = new GibbsSampling();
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
	 * Says whether the sampled probabilities can be trusted (#556, #675).
	 * @param sampler the sampler, after a run
	 * @return a {@link GibbsSamplingWarning} if the run had several chains and they have not converged (see
	 * {@link GibbsSampling#isReliable()}); null if the estimate is reliable, or if the sampler ran one chain
	 * (nothing to measure the error with)
	 */
	protected SSBNWarning checkReliability(GibbsSampling sampler) {
		if (sampler.getChains() <= 1 || sampler.isReliable()) {
			return null;
		}
		return new GibbsSamplingWarning(sampler.getChains(), sampler.getLargestRHat(),
				sampler.getLargestStandardError());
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
