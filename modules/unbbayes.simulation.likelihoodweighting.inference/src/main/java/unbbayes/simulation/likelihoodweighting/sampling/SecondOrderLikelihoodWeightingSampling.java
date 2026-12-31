package unbbayes.simulation.likelihoodweighting.sampling;

import java.text.MessageFormat;
import java.util.Arrays;
import unbbayes.util.ResourceController;
import unbbayes.prs.bn.resources.BnResources;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.HashSet;

import org.apache.commons.math3.random.RandomGeneratorFactory;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.simulation.likelihoodweighting.ILikelihoodWeightingSampling;
import unbbayes.util.Debug;
import unbbayes.util.DirichletSampler;

/**
 * Default implementation of Likelihood weighting simulation
 * algorithm which supports hierarchical model
 * (CPTs are Dirichlet distributions instead of
 * conditional probabilities).
 * @author Shou Matsumoto
 * @see unbbayes.simulation.montecarlo.sampling.SecondOrderMonteCarloSampling
 */
public class SecondOrderLikelihoodWeightingSampling extends LikelihoodWeightingSampling {
	

	private float initialVirtualCounts = 1f;
	
	private Map<ProbabilisticNode, Map<Integer, DirichletSampler>> dirichletCacheForParentStates 
								= new HashMap<ProbabilisticNode, Map<Integer,DirichletSampler>>();

	private boolean isToClearCacheOnStart = true;

	private float virtualCountsMultiplier = 1f;

	private int sampleCPTFrequency = 0;

	/** The columns drawn for the current table of each node (#4325) */
	private final Map<Node, Set<Long>> drawnColumns = new HashMap<Node, Set<Long>>();

	/**
	 * Default constructor is not public.
	 * Use {@link #getInstance()} instead.
	 * It is kept protected so that inheritance is easier.
	 */
	protected SecondOrderLikelihoodWeightingSampling() {}
	
	/**
	 * Default constructor method for this class
	 * @return : a new instance of {@link SecondOrderLikelihoodWeightingSampling}
	 */
	public static ILikelihoodWeightingSampling getInstance() {
		return new SecondOrderLikelihoodWeightingSampling();
	}
	
	/**
	 * Make sure cache is cleared before sampling starts
	 */
	@Override
	public void start(ProbabilisticNetwork pn , int nTrials, long elapsedTimeMillis) {
		if (isToClearCacheOnStart()) {
			this.forceClearCache();
		}
		// run ordinary simulation after cache is clear
		super.start(pn, nTrials, elapsedTimeMillis);
	}
	
	
	/**
	 * Make sure cache is cleared before sampling starts
	 */
	@Override
	public void start(ProbabilisticNetwork pn , int nTrials){
		if (isToClearCacheOnStart()) {
			this.forceClearCache();
		}
		// run ordinary simulation after cache is clear
		super.start(pn, nTrials);
	}
	

	/**
	 * Performs the same of the superclass' implementation,
	 * but it calls {@link #sampleCPT(ProbabilisticNode, ProbabilisticNetwork, List, int[])}
	 * before {@link #getProbabilityMassFunction(int[], List, ProbabilisticNode)}
	 * so that Dirichlet distribution of CPTs are considered.
	 */
	@Override
	protected void simulate(int nTrial) {
		List<Integer> parentsIndexes = new ArrayList<Integer>();
		double[] pmf;
		int[] sampledStates = new int[samplingNodeOrderQueue.size()];
		if (sampleCPTFrequency > 0 && nTrial % sampleCPTFrequency == 0) {
			drawnColumns.clear(); // the next table starts
		}
		for(int i = 0 ; i < samplingNodeOrderQueue.size(); i++){			
			ProbabilisticNode node = (ProbabilisticNode)samplingNodeOrderQueue.get(i);									
			parentsIndexes = getParentsIndexesInQueue(node);
			if (sampleCPTFrequency  > 0) {
				if (isFirstUse(node, parentsIndexes, sampledStates)) {
					// use dirichlet dist. to sample a cpt before we use it
					this.sampleCPT(node, this.pn, parentsIndexes, sampledStates);
				}
			} else {
				// always re-sample CPT
				this.sampleCPT(node, this.pn, parentsIndexes, sampledStates);
			}
			// get the CPT to be used for the sampling
			pmf = getProbabilityMassFunction(sampledStates, parentsIndexes, node);
			// If it is an evidence node, then we do not need to sample it.
			if (node.isNegativeFinding() || node.hasLikelihood()) {
				sampledStates[i] = sampleWithEvidence(nTrial, pmf, node);
			} else if (((TreeVariable)node).hasEvidence()) {
				sampledStates[i] = ((TreeVariable)node).getEvidence();
				// P(E|Par(E)) = ProductOf[P(Ei|Par(Ei))] for all evidences (findings)
				// We are now multiplying the evidence i with all previous evidences (or 1, otherwise).
				probabilityEvidenceGivenParentList[nTrial] *= pmf[sampledStates[i]];
			} else {
				sampledStates[i] = getState(pmf);
			}
			sampledStatesMatrix[nTrial][i] = (byte)sampledStates[i];
		}	
		weighDependentEvidence(nTrial, sampledStates);
	}
	

	/**
	 * A table is drawn column by column, when a sample first uses the column: a column that the first sample of the table does
	 * not use would otherwise keep the numbers of an earlier table, or those of the network (#4325).
	 * @return true if no sample of the current table has used the column of these parent states yet
	 */
	private boolean isFirstUse(Node node, List<Integer> parentsIndexes, int[] sampledStates) {
		long column = 0;
		for (int parent : parentsIndexes) {
			column = column * samplingNodeOrderQueue.get(parent).getStatesSize() + sampledStates[parent];
		}
		Set<Long> drawn = drawnColumns.get(node);
		if (drawn == null) {
			drawn = new HashSet<Long>();
			drawnColumns.put(node, drawn);
		}
		return drawn.add(column);
	}

	/**
	 * Updates {@link ProbabilisticNode#getProbabilityFunction()}
	 * based on a sample from Dirichlet distribution
	 * specified in count tables (parameters of Dirichlet-multinomial distribution)
	 * which should be accessible from {@link unbbayes.prs.bn.ProbabilisticNetwork#getProperty(String)},
	 * with the property name being {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} + {@link unbbayes.prs.INode#getName()}.
	 * @param node : node of cpt to be updated
	 * @param net : net containing node and reference to count table
	 * @param parentsIndexes : indexes of parents in the current samples. It is assumed that parents were sampled already
	 * @param sampledStates : current samples. States of parents will be referred
	 */
	protected void sampleCPT(ProbabilisticNode node, ProbabilisticNetwork net, List<Integer> parentsIndexes, int[] sampledStates) {
		
		if (net == null) {
			throw new NullPointerException("Network must be specified.");
		}
		if (node == null || node.getName() == null || node.getName().isEmpty()) {
			throw new IllegalArgumentException("Node must be specified and must have a valid name/id.");
		}

		// extract count table (i.e. dirichlet alpha parameters)
		PotentialTable countTable = (PotentialTable) net.getProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName());
		if (countTable == null) {
			Debug.println(getClass(), "Count table not found for node " + node.getName() 
					+ ", thus CPT will not change. Use network property \"" + CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX + node.getName() 
					+ "\" to store count tables of node " + node
					+ " in network " + net);
			return;
		}
		
		// code assumes that the variable at index 0 of PotentialTable is the node (owner) itself, 
		// and other variables are the parents of such node.
		if (countTable.indexOfVariable(node) != 0) {
			throw new IllegalArgumentException("Current version assumes that the node which owns a potential/count table is associated with index 0 of such potential/count table,"
					+ " but index was " + countTable.indexOfVariable(node));
		}
		
		// extract cpt to overwrite with new sample
		PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
		
		// code assumes that indexes of variables in count table and cpt are the same 
		if (table.getVariablesSize() != countTable.getVariablesSize()) {
			throw new IllegalArgumentException("Current version assumes that the node which owns a potential/count have same number of parents, but found incompatible node " + node);
		}
		for (int i = 0; i < table.getVariablesSize(); i++) {
			if (!table.getVariableAt(i).equals(countTable.getVariableAt(i))) {
				throw new IllegalArgumentException("Current version assumes that potential/count tables have variables, "
						+ "but found incompatible table for " + node
						+ " in index " + i);
			}
		}
		
		// use a coordinate to access table, 
		// because I'll only sample conditional probability given current states of parents in sample
		int[] coord = table.getMultidimensionalCoord(0);
		for(int parentInd = 0 ; parentInd < parentsIndexes.size(); parentInd++){				
			Integer nodeIndex = parentsIndexes.get(parentInd);
			coord[table.indexOfVariable(samplingNodeOrderQueue.get(nodeIndex))] = sampledStates[nodeIndex];								
		}
		
		
		// get from cache if present
		Map<ProbabilisticNode, Map<Integer, DirichletSampler>> cache = getDirichletCacheForParentStates();
		if (cache == null) {
			cache = new HashMap<ProbabilisticNode, Map<Integer,DirichletSampler>>();
			setDirichletCacheForParentStates(cache);
		}
		Map<Integer, DirichletSampler> mapInCache = cache.get(node);
		if (mapInCache == null) {
			mapInCache = new HashMap<Integer, DirichletSampler>();
			cache.put(node, mapInCache);
		}
		int firstCellInCPTColumn = table.getLinearCoord(coord);
		DirichletSampler dirichlet = mapInCache.get(firstCellInCPTColumn);
		
		if (dirichlet == null) {
			// instantiate dirichlet distribution with the counts we found in current table
			// parameters of a dirichlet distribution are usually represented with greek alphas in the literature
			// number of parameters of dirichlet is equal to number of states of the associated random variable.
			double[] alphas = new double[node.getStatesSize()];		
			// only instantiate dirichlet for current states of parents (so only instantiate 1 dirichlet dist)
			for (int state = 0; state < alphas.length; state++) {
				// index zero of coord represents the node itself. 
				// Other indexes were set with values of parents in sample
				coord[0] = state;	
				
				alphas[state] = (getInitialVirtualCounts() + countTable.getValue(coord)) * getVirtualCountsMultiplier();
				
			}
			if (Arrays.stream(alphas).allMatch(alpha -> alpha == 0)) {
				// every draw would give the states the same probability, and the answer would look certain (#5008)
				throw new IllegalStateException(MessageFormat.format(ResourceController.newInstance()
						.getBundle(BnResources.class.getName()).getString("secondOrderNoCounts"), node.getName()));
			}
			
			dirichlet = new DirichletSampler(alphas);
			
			// update cache
			mapInCache.put(firstCellInCPTColumn, dirichlet);
		}
		
		
		// update cpt with sample of dirichlet
		// from the generator of this sampling, so that a seed repeats the tables too
		double[] sampleConditionalProb = dirichlet.sample(RandomGeneratorFactory.createRandomGenerator(getRandom()));
		for (int state = 0; state < sampleConditionalProb.length; state++) {
			// index zero of coord represents the node itself. 
			// Other indexes were set with values of parents in sample
			coord[0] = state;	
			
			table.setValue(coord, (float)sampleConditionalProb[state]);
		}
		
	}

	/**
	 * @return initial value of parameters of dirichlet distribution.
	 * The actual parameters of dirichlet distribution to be used in the sampling process 
	 * (to sample a "first order" CPT which will be used by the superclass Junction tree algorithm)
	 * will be this value plus the counts stored at {@link ProbabilisticNetwork#getProperty(String)}
	 * with name {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} + {@link Node#getName()}.
	 */
	public float getInitialVirtualCounts() {
		return initialVirtualCounts;
	}

	/**
	 * @param initialVirtualCounts : initial value of parameters of dirichlet distribution.
	 * The actual parameters of dirichlet distribution to be used in the sampling process 
	 * (to sample a "first order" CPT which will be used by the superclass Junction tree algorithm)
	 * will be this value plus the counts stored at {@link ProbabilisticNetwork#getProperty(String)}
	 * with name {@link CountCompatibleNetIO#DEFAULT_COUNT_TABLE_PREFIX} + {@link Node#getName()}.
	 */
	public void setInitialVirtualCounts(float initialVirtualCounts) {
		this.initialVirtualCounts = initialVirtualCounts;
	}
	

	/**
	 * Forces cache to be cleared
	 * @see #getDirichletCacheForParentStates()
	 */
	public void forceClearCache() {
		// clear cache
		Map<ProbabilisticNode, Map<Integer, DirichletSampler>> cache = getDirichletCacheForParentStates();
		if (cache != null) {
			cache.clear();
		}
	}

	/**
	 * @return the cache of dirichlet sampler for a node 
	 * and state of parents in a sample.
	 * The integer is the 1st cell in cpt associated with a given combination
	 * of states of parents (values of such states are values in current sample).
	 * Cache is cleared in the beginning of {@link #start(ProbabilisticNetwork, int, long)}
	 * @see #sampleCPT(ProbabilisticNode, ProbabilisticNetwork, List, int[])
	 * @see #isToClearCacheOnStart()
	 */
	protected Map<ProbabilisticNode, Map<Integer, DirichletSampler>> getDirichletCacheForParentStates() {
		return dirichletCacheForParentStates;
	}

	/**
	 * @param dirichletCacheForParentStates :
	 * the cache of dirichlet sampler for a node 
	 * and state of parents in a sample.
	 * The integer is the 1st cell in cpt associated with a given combination
	 * of states of parents (values of such states are values in current sample).
	 * Cache is cleared in the beginning of {@link #start(ProbabilisticNetwork, int, long)}
	 * @see #sampleCPT(ProbabilisticNode, ProbabilisticNetwork, List, int[])
	 * @see #isToClearCacheOnStart()
	 */
	protected void setDirichletCacheForParentStates(
			Map<ProbabilisticNode, Map<Integer, DirichletSampler>> dirichletCacheForParentStates) {
		this.dirichletCacheForParentStates = dirichletCacheForParentStates;
	}

	/**
	 * @return if true, {@link #getDirichletCacheForParentStates()}
	 * will be reset at beginning of {@link #start(ProbabilisticNetwork, int, long)}
	 */
	public boolean isToClearCacheOnStart() {
		return isToClearCacheOnStart;
	}

	/**
	 * @param isToClearCacheOnStart :
	 * if true, {@link #getDirichletCacheForParentStates()}
	 * will be reset at beginning of {@link #start(ProbabilisticNetwork, int, long)}
	 */
	public void setToClearCacheOnStart(boolean isToClearCacheOnStart) {
		this.isToClearCacheOnStart = isToClearCacheOnStart;
	}

	/**
	 * @return value to be multiplied to virtual counts
	 * in order to artificially adjust variance
	 * of the Dirichlet distribution. Default is 1.
	 */
	public float getVirtualCountsMultiplier() {
		return virtualCountsMultiplier;
	}

	/**
	 * @param virtualCountsMultiplier :
	 * value to be multiplied to virtual counts
	 * in order to artificially adjust variance
	 * of the Dirichlet distribution. Default is 1.
	 */
	public void setVirtualCountsMultiplier(float virtualCountsMultiplier) {
		this.virtualCountsMultiplier = virtualCountsMultiplier;
	}

	/**
	 * @return the sampleCPTFrequency
	 * {@link #sampleCPT(ProbabilisticNode, ProbabilisticNetwork, List, int[])} 
	 * will be called by {@link #simulate(int)}
	 * with this frequency.
	 * If set to 0 or negative, it will always be sampled.
	 * If set to 1, then 1 iteration will skip re-sampling
	 * of CPT.
	 */
	public int getSampleCPTFrequency() {
		return sampleCPTFrequency;
	}

	/**
	 * @param sampleCPTFrequency :
	 * {@link #sampleCPT(ProbabilisticNode, ProbabilisticNetwork, List, int[])} 
	 * will be called by {@link #simulate(int)}
	 * with this frequency.
	 * If set to 0 or negative, it will always be sampled.
	 * If set to 1, then 1 iteration will skip re-sampling
	 * of CPT.
	 */
	public void setSampleCPTFrequency(int sampleCPTFrequency) {
		this.sampleCPTFrequency = sampleCPTFrequency;
	}


}
