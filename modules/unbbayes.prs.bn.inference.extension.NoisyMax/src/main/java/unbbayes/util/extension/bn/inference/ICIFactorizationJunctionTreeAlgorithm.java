/**
 * 
 */
package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;


import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;

/**
 * This is a junction tree algorithm which uses {@link ICINodeFactorizationHandler} in order
 * to check whether nodes use Independence of Causal Influence (ICI),
 * and if so reassembles the network for efficient junction tree propagation.
 * Since this will change the network, callers may need to use cloned network or
 * to provide 
 * @author Shou Matsumoto
 *
 */
public class ICIFactorizationJunctionTreeAlgorithm extends JunctionTreeAlgorithm  {
	
	/** @see #getFactorizationHandlerList() */
	private List<ICINodeFactorizationHandler> factorizationHandlerList = new ArrayList<ICINodeFactorizationHandler>();
	
	private float probErrorMargin = NoisyMaxCPTConverter.DEFAULT_PROBABILITY_ERROR_MARGIN;
	
	/**
	 * Default constructor
	 */
	public ICIFactorizationJunctionTreeAlgorithm() {
		init();
	}

	/**
	 * This is called in the constructor in order to initialize attributes
	 */
	protected void init() {
		List<IInferenceAlgorithmListener> algorithmListeners = getInferenceAlgorithmListeners();
		if (algorithmListeners == null) {
			// initialize, if not initialized yet
			algorithmListeners = new ArrayList<IInferenceAlgorithmListener>();
			setInferenceAlgorithmListeners(algorithmListeners);
		}
		
		// include listeners that will be called before compilation
		algorithmListeners.add(new IInferenceAlgorithmListener() {
			/** Takes the Noisy-MAX tables apart before the junction tree is built. {@link #returnToEditing()} undoes it. */
			public void onBeforeRun(IInferenceAlgorithm algorithm) {
				// reassemble (factorization) network in order to optimize for junction tree propagation
				factorize();
			}
			public void onBeforeReset(IInferenceAlgorithm algorithm) { }
			public void onBeforePropagate(IInferenceAlgorithm algorithm) { }
			public void onAfterRun(IInferenceAlgorithm algorithm) { }
			public void onAfterReset(IInferenceAlgorithm algorithm) { }
			public void onAfterPropagate(IInferenceAlgorithm algorithm) { }
		});
		
		// factorize() will use this handler
		NoisyMaxTemporalFactorizationHandler handler = new NoisyMaxTemporalFactorizationHandler();
		handler.setProbErrorMargin(getProbErrorMargin() );
		getFactorizationHandlerList().add(handler);
	}


	/**
	 * List of handlers for known ICI nodes. Include a new handler for each different type of ICI.
	 * More handlers can be added if new ICI types are implemented.
	 * @return the factorizationHandlerList
	 * @see #factorize()
	 * @see #defactorize()
	 */
	public List<ICINodeFactorizationHandler> getFactorizationHandlerList() {
		return factorizationHandlerList;
	}

	/**
	 * List of handlers for known ICI nodes. Include a new handler for each different type of ICI.
	 * More handlers can be added if new ICI types are implemented.
	 * @param factorizationHandlerList the factorizationHandlerList to set
	 * @see #factorize()
	 * @see #defactorize()
	 */
	public void setFactorizationHandlerList(List<ICINodeFactorizationHandler> factorizationHandlerList) {
		this.factorizationHandlerList = factorizationHandlerList;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getDescription()
	 */
	public String getDescription() {
		return NoisyMaxTexts.get("iciJunctionTreeDescription");
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getName()
	 */
	public String getName() {
		return NoisyMaxTexts.get("iciJunctionTreeName");
	}

	

	/**
	 * Make all necessary optimizations for known ICI nodes.
	 * @see #defactorize()
	 * @see #getFactorizationHandlerList()
	 */
	public void factorize() {
		if (getFactorizationHandlerList() != null && !getFactorizationHandlerList().isEmpty()) {
			// extract the network we are going to iterate
			ProbabilisticNetwork network = getNet();
			if (network == null) {
				// cannot do anything if network was not specified
				throw new NullPointerException("Network was not specified. getNet() == null");
			}
			// iterate on all nodes, check if ICI, then handle it
			for (Node node : new ArrayList<Node>(network.getNodes())) {	// iterate on a clone of list, because network.getNodes() will change
				// check what handler is compatible with current node
				for (ICINodeFactorizationHandler handler : getFactorizationHandlerList()) {
					if (handler.isICICompatible(node, network)) {
						// execute the 1st handler compatible with node
						handler.treatICI(node, network);
						break;
					}
				}
			}
		}
	}
	
	/**
	 * Undo changes performed by {@link #factorize()}
	 * @see #getFactorizationHandlerList()
	 */
	public void defactorize() {
		if (getFactorizationHandlerList() != null) {
			for (ICINodeFactorizationHandler handler : getFactorizationHandlerList()) {
				handler.undo();
			}
		}
	}


	


	/** Puts the tables back as the user entered them, also after a compile that failed halfway (#54). */
	@Override
	public void returnToEditing() {
		defactorize();
	}


	/**
	 * @return the probErrorMargin : error margin to be passed to {@link NoisyMaxTemporalFactorizationHandler}
	 * when it is instantiated at {@link #init()}. Default is {@link NoisyMaxCPTConverter#DEFAULT_PROBABILITY_ERROR_MARGIN}.
	 */
	public float getProbErrorMargin() {
		return probErrorMargin;
	}

	/**
	 * @param probErrorMargin : error margin to be passed to {@link NoisyMaxTemporalFactorizationHandler}
	 * when it is instantiated at {@link #init()}. Default is {@link NoisyMaxCPTConverter#DEFAULT_PROBABILITY_ERROR_MARGIN}.
	 */
	public void setProbErrorMargin(float probErrorMargin) {
		this.probErrorMargin = probErrorMargin;
		
		// update handler list if applicable
		if (this.getFactorizationHandlerList() != null) {
			for (ICINodeFactorizationHandler handler : getFactorizationHandlerList()) {
				if (handler instanceof NoisyMaxTemporalFactorizationHandler) {
					((NoisyMaxTemporalFactorizationHandler) handler).setProbErrorMargin(probErrorMargin);
				}
			}
		}
	}
	
	

}
