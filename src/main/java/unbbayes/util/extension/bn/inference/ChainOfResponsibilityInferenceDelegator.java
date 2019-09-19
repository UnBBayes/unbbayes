package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;

/**
 * This is an implementation of {@link IInferenceAlgorithm}
 * which uses chain of responsibility design pattern to delegate
 * Bayes net inference/reasoning requests to another instance
 * of {@link IInferenceAlgorithm}.
 * Requests will be in general delegated to {@link #getChainOfResponsibility()}.
 * @author Shou Matsumoto
 */
public class ChainOfResponsibilityInferenceDelegator implements IInferenceAlgorithm {

	private List<IAlgorithmChainEntry> chainOfResponsibility = new ArrayList<IAlgorithmChainEntry>();
	
	private Graph network;
	
	/**
	 * Default constructor is not public so that
	 * we can retrieve subclasses if needed.
	 * Use {@link #getInstance(List)} instead.
	 */
	protected ChainOfResponsibilityInferenceDelegator() {}
	
	/**
	 * Default constructor method initializing fields.
	 * @param chain : the chain of responsibility
	 * @return new instance of {@link ChainOfResponsibilityInferenceDelegator}
	 */
	public static IInferenceAlgorithm getInstance(List<IAlgorithmChainEntry> chainOfResponsibility) {
		ChainOfResponsibilityInferenceDelegator ret = new ChainOfResponsibilityInferenceDelegator();
		ret.setChainOfResponsibility(chainOfResponsibility);
		return ret;
	}
	
	/**
	 * @return first algorithm in {@link #getChainOfResponsibility()}
	 * which {@link IAlgorithmChainEntry#supports(Graph)} is true,
	 * and {@link IAlgorithmChainEntry#getInferenceAlgorithm()} is
	 * non-null.
	 * This method will return null if no such algorithm is found
	 * in {@link #getChainOfResponsibility()}.
	 */
	public IInferenceAlgorithm getCompatibleAlgorithm() {
		Graph g = getNetwork();
		if (g != null) {
			for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
				if (entry.supports(g)) {
					IInferenceAlgorithm algorithm = entry.getInferenceAlgorithm();
					if (algorithm != null) {
						return algorithm;
					}
				}
			}
		}
		return null;
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}
	 */
	@Override
	public void run() throws IllegalStateException {
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm == null) {
			throw new UnsupportedOperationException("No algorithm in the chain supports network " + getNetwork());
		}
		
		algorithm.run();
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}
	 */
	@Override
	public void reset() {
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm == null) {
			throw new UnsupportedOperationException("No algorithm in the chain supports network " + getNetwork());
		}
		
		algorithm.reset();
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}
	 */
	@Override
	public void propagate() {
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm == null) {
			throw new UnsupportedOperationException("No algorithm in the chain supports network " + getNetwork());
		}
		
		algorithm.propagate();
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}.
	 * If not found, then return default.
	 */
	@Override
	public String getName() {
		
		// try the chain
		IInferenceAlgorithm compatibleAlgorithm = getCompatibleAlgorithm();
		if (compatibleAlgorithm != null) {
			return compatibleAlgorithm.getName();
		}
		
		// default name
		return "Chain of Responsibility Delegator";
	}
	

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}.
	 * Return default if not found.
	 */
	@Override
	public String getDescription() {
		
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm != null) {
			return algorithm.getDescription();
		}
		
		// default description
		return "Implementation that will delegate to first compatible inference algorithm in a list.";
	}
	
	/**
	 * Returns the direct instance of the network to run inference.
	 */
	@Override
	public Graph getNetwork() {
		return network;
	}
	
	/**
	 * Delegate to all entries in {@link #getChainOfResponsibility()}
	 */
	@Override
	public void setNetwork(Graph g) throws IllegalArgumentException {
		this.network = g;
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.setNetwork(g);
			}
		}
	}


	/**
	 * Delegate to all entries in {@link #getChainOfResponsibility()}
	 */
	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.addInferencceAlgorithmListener(listener);
			}
		}
	}

	/**
	 * Delegate to all entries in {@link #getChainOfResponsibility()}
	 */
	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener) {
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.removeInferencceAlgorithmListener(listener);
			}
		}
	}

	/**
	 * Delegate to all entries in {@link #getChainOfResponsibility()}
	 */
	public void setMediator(INetworkMediator mediator) {
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.setMediator(mediator);
			}
		}
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}.
	 * If not found, delegate to first entry in {@link #getChainOfResponsibility()}
	 */
	public INetworkMediator getMediator() {
		
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm != null) {
			return algorithm.getMediator();
		}
		
		// did not find compatible algorithm. Just return from 1st non-null entry.
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				INetworkMediator mediator = alg.getMediator();
				if (mediator != null) {
					return mediator;
				}
			}
		}
		
		// none was found... return nothing
		return null;
	}

	/**
	 * @return the chain of responsibility
	 * with inference algorithms to delegate.
	 */
	public List<IAlgorithmChainEntry> getChainOfResponsibility() {
		if (chainOfResponsibility == null) {
			chainOfResponsibility = new ArrayList<IAlgorithmChainEntry>();
		}
		return chainOfResponsibility;
	}

	/**
	 * @param chainOfResponsibility :
	 * the chain of responsibility
	 * with inference algorithms to delegate.
	 */
	public void setChainOfResponsibility(List<IAlgorithmChainEntry> chainOfResponsibility) {
		this.chainOfResponsibility = chainOfResponsibility;
	}


}
