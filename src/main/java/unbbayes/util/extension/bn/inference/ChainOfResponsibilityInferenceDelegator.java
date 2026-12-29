package unbbayes.util.extension.bn.inference;

import java.util.ArrayList;
import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.util.Debug;

/**
 * This is an implementation of {@link IInferenceAlgorithm} which uses chain of
 * responsibility design pattern to delegate Bayes net inference/reasoning
 * requests to another instance of {@link IInferenceAlgorithm}. Requests will be
 * in general delegated to {@link #getChainOfResponsibility()}.
 * 
 * @author Shou Matsumoto
 */
public class ChainOfResponsibilityInferenceDelegator
		implements IInferenceAlgorithm {

	private List<IAlgorithmChainEntry> chainOfResponsibility = new ArrayList<IAlgorithmChainEntry>();

	private Graph network;

	private List<IInferenceAlgorithmListener> inferencceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();

	/**
	 * Default constructor is not public so that we can retrieve subclasses if
	 * needed. Use {@link #getInstance(List)} instead.
	 */
	protected ChainOfResponsibilityInferenceDelegator() {
	}

	/**
	 * Default constructor method initializing fields.
	 * 
	 * @param chain
	 *            : the chain of responsibility
	 * @return new instance of {@link ChainOfResponsibilityInferenceDelegator}
	 */
	public static IInferenceAlgorithm getInstance(
			List<IAlgorithmChainEntry> chainOfResponsibility) {
		ChainOfResponsibilityInferenceDelegator ret = new ChainOfResponsibilityInferenceDelegator();
		ret.setChainOfResponsibility(chainOfResponsibility);
		return ret;
	}

	/**
	 * @return first algorithm in {@link #getChainOfResponsibility()} which
	 *         {@link IAlgorithmChainEntry#supports(Graph)} is true, and
	 *         {@link IAlgorithmChainEntry#getInferenceAlgorithm()} is non-null.
	 *         This method will return null if no such algorithm is found in
	 *         {@link #getChainOfResponsibility()}.
	 */
	public IInferenceAlgorithm getCompatibleAlgorithm() {
		Graph g = getNetwork();
		if (g != null) {
			for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
				if (entry.supports(g)) {
					IInferenceAlgorithm algorithm = entry
							.getInferenceAlgorithm();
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
			throw new UnsupportedOperationException(
					"No algorithm in the chain supports network "
							+ getNetwork());
		}

		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onBeforeRun(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onBeforeRun", e);
			}
		}
		algorithm.run();
		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onAfterRun(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onAfterRun", e);
			}
		}
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}
	 */
	@Override
	public void reset() {
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm == null) {
			throw new UnsupportedOperationException(
					"No algorithm in the chain supports network "
							+ getNetwork());
		}

		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onBeforeReset(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onBeforeReset", e);
			}
		}
		algorithm.reset();
		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onAfterReset(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onAfterReset", e);
			}
		
		}
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}
	 */
	@Override
	public void propagate() {
		// try the chain
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm == null) {
			throw new UnsupportedOperationException(
					"No algorithm in the chain supports network "
							+ getNetwork());
		}

		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onBeforePropagate(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onBeforePropagate", e);
			}
		}
		algorithm.propagate();
		for (IInferenceAlgorithmListener listener : getInferencceAlgorithmListeners()) {
			try {
				listener.onAfterPropagate(algorithm);
			} catch (Exception e) {
				Debug.println(getClass(), "Exception while running listener onAfterPropagate", e);
			}
		}
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}. If not found, then return
	 * default.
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
	 * Delegate to {@link #getCompatibleAlgorithm()}. Return default if not
	 * found.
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

	/** Delegate to {@link #getCompatibleAlgorithm()}: null if there is none. */
	@Override
	public StatusNotice getStatusNotice() {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		return algorithm == null ? null : algorithm.getStatusNotice();
	}

	/** @return the answer of the algorithm that this one hands the evidence to (#4289) */
	@Override
	public boolean takesNewProbabilities() {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		return algorithm != null && algorithm.takesNewProbabilities();
	}

	/** @return the answer of the algorithm that this one hands the evidence to (#4295) */
	@Override
	public float[] getNewProbabilities(INode node) {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		return algorithm == null ? null : algorithm.getNewProbabilities(node);
	}

	/** @return the answer of the algorithm that gets the evidence (#4295) */
	@Override
	public boolean propagationChangesNetwork() {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		return algorithm != null && algorithm.propagationChangesNetwork();
	}

	/** @return the answer of the algorithm that gets the evidence (#2989) */
	@Override
	public List<INode> getNodesToBeRemoved() {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		return algorithm == null ? null : algorithm.getNodesToBeRemoved();
	}

	/** Passes it on to the algorithm that gets the evidence (#4294). */
	@Override
	public void evidenceRemoved(INode node) {
		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm != null) {
			algorithm.evidenceRemoved(node);
		}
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

	@Override
	public void addInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		getInferencceAlgorithmListeners().add(listener);
	}

	@Override
	public void removeInferencceAlgorithmListener(
			IInferenceAlgorithmListener listener) {
		getInferencceAlgorithmListeners().remove(listener);
	}

	/** Every algorithm of the chain is told: each one does nothing if it did not compile. */
	@Override
	public void returnToEditing() {
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.returnToEditing();
			}
		}
	}

	public void setMediator(INetworkMediator mediator) {
		for (IAlgorithmChainEntry entry : getChainOfResponsibility()) {
			IInferenceAlgorithm alg = entry.getInferenceAlgorithm();
			if (alg != null) {
				alg.setMediator(mediator);
			}
		}
	}

	/**
	 * Delegate to {@link #getCompatibleAlgorithm()}. If not found, delegate to
	 * first entry in {@link #getChainOfResponsibility()}
	 */
	public INetworkMediator getMediator() {

		IInferenceAlgorithm algorithm = getCompatibleAlgorithm();
		if (algorithm != null) {
			return algorithm.getMediator();
		}

		// did not find compatible algorithm. Just return from 1st non-null
		// entry.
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
	 * @return the chain of responsibility with inference algorithms to
	 *         delegate.
	 */
	public List<IAlgorithmChainEntry> getChainOfResponsibility() {
		if (chainOfResponsibility == null) {
			chainOfResponsibility = new ArrayList<IAlgorithmChainEntry>();
		}
		return chainOfResponsibility;
	}

	/**
	 * @param chainOfResponsibility
	 *            : the chain of responsibility with inference algorithms to
	 *            delegate.
	 */
	public void setChainOfResponsibility(
			List<IAlgorithmChainEntry> chainOfResponsibility) {
		this.chainOfResponsibility = chainOfResponsibility;
	}

	/**
	 * @return listeners to be executed on {@link #run()}, {@link #reset()}, and
	 *         {@link #propagate()} of this class (not by the algorithms in
	 *         {@link #getChainOfResponsibility()}).
	 */
	public List<IInferenceAlgorithmListener> getInferencceAlgorithmListeners() {
		if (inferencceAlgorithmListeners == null) {
			inferencceAlgorithmListeners = new ArrayList<IInferenceAlgorithmListener>();
		}
		return inferencceAlgorithmListeners;
	}

	/**
	 * @param inferencceAlgorithmListeners
	 *            : listeners to be executed on {@link #run()},
	 *            {@link #reset()}, and {@link #propagate()} of this class (not
	 *            by the algorithms in {@link #getChainOfResponsibility()}).
	 */
	public void setInferencceAlgorithmListeners(
			List<IInferenceAlgorithmListener> inferencceAlgorithmListeners) {
		this.inferencceAlgorithmListeners = inferencceAlgorithmListeners;
	}

}
