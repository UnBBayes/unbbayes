
package unbbayes.util.extension.bn.inference;

import java.util.List;

import unbbayes.controller.INetworkMediator;
import unbbayes.prs.Graph;
import unbbayes.prs.INode;

/**
 * This is a interface which every inference algorithm should implement.
 * Plugins adding new inference algorithms should also implement this
 * interface.
 * @author Shou Matsumoto
 *
 */
public interface IInferenceAlgorithm {
	
	/**
	 * Sets the network (graph) treated by this algorithm.
	 * @param g : the network (graph) to set.
	 * @throws IllegalArgumentException : if the given graph is not appropriate
	 * for this algorithm.
	 */
	public void setNetwork(Graph g) throws IllegalArgumentException;
	
	/**
	 * @return Gets the network (graph) treated by this algorithm.
	 * 
	 */
	public Graph getNetwork();
	
	
	/**
	 * Runs the algorithm given the current state
	 * of the attributes.
	 * It doesn't look for nodes that the algorithm can't calculate: a program that calls this itself
	 * asks {@link unbbayes.prs.bn.numeric.DistributionRefusedException#check(Graph, IInferenceAlgorithm)} first.
	 * @throws IllegalStateException : this exception
	 * may also be used for general purpose.
	 */
	public void run() throws IllegalStateException;
	
	/**
	 * Whether the answers are right for a network with a node whose table comes from a distribution
	 * (see {@link unbbayes.prs.bn.ProbabilisticNode#getNumericPart()}). Such a table has steps that stand for numbers, and an
	 * algorithm that takes them for states gives a wrong answer without a message. So the window and the
	 * text mode refuse the network unless the algorithm says that it can.
	 * @return false, unless an algorithm overrides this. An algorithm that extends one that can has to answer for itself.
	 */
	public default boolean canCalculateDistributions() {
		return false;
	}
	
	/**
	 * What the user should know about the last calculation although it has an answer, for example that a sampler stopped at its
	 * time limit (#4259). The window shows it in the status line until the next calculation.
	 * @return null if there is nothing to say
	 */
	public default StatusNotice getStatusNotice() {
		return null;
	}
	
	/**
	 * What the numbers of uncertain evidence mean ({@link unbbayes.prs.bn.TreeVariable#addLikeliHood(float[])}): the probabilities
	 * that the node should end up with, or likelihoods. The window asks for the ones that the algorithm counts (#4289).
	 * An algorithm that hands the evidence to another one has to pass on its answer.
	 * @return true for new probabilities; false, unless an algorithm overrides this, for likelihoods
	 */
	public default boolean takesNewProbabilities() {
		return false;
	}
	
	/**
	 * The new probabilities that were given for a node, as they were entered. Once they are propagated, the network holds only
	 * likelihoods that followed from them, so the window asks for them here before another algorithm calculates (#4295).
	 * An algorithm that overrides {@link #takesNewProbabilities()} has to override this too.
	 * @param node a node that the algorithm added to the network for uncertain evidence, or the node with the evidence if it adds none
	 * @return the probability of each state; null if the evidence is a likelihood, or there is none
	 */
	public default float[] getNewProbabilities(INode node) {
		return null;
	}
	
	/**
	 * Whether {@link #propagate()} changes the user's network for good, for example deletes nodes with a finding. The window then
	 * enters the evidence when somebody chooses this algorithm, but leaves the propagation to the user (#4295).
	 * @return true if so; false if it only calculates, or puts everything back
	 */
	public default boolean propagationChangesNetwork() {
		return false;
	}
	
	/**
	 * The nodes that {@link #propagate()} will delete, with the evidence as it is entered now, so that the window can say it
	 * before the user updates (#2989). Asking changes nothing and has to be quick: the window asks on the event thread, after
	 * each finding, and only if {@link #propagationChangesNetwork()} is true.
	 * An algorithm that hands the evidence to another one has to pass on its answer.
	 * @return the nodes; empty if none goes; null, unless an algorithm overrides this, if it can't say
	 */
	public default List<INode> getNodesToBeRemoved() {
		return null;
	}
	
	/**
	 * The user took the evidence of a node away. The node itself was reset before. An algorithm that keeps something about the
	 * evidence elsewhere, such as the node that it added to the network for uncertain evidence, takes that away here. The next
	 * {@link #propagate()} then doesn't count it (#4294).
	 * An algorithm that hands the evidence to another one has to pass this on.
	 * @param node the node that had the evidence
	 */
	public default void evidenceRemoved(INode node) {
		// nothing is kept elsewhere
	}
	
	/**
	 * Obtains the name of this algorithm
	 * @return : name of this algorithm.
	 */
	public String getName();
	
	
	/**
	 * Obtains the description of this algorithm.
	 * This information is generally used as a tool tip text.
	 * @return : name of this algorithm.
	 */
	public String getDescription();
	
	/**
	 * Resets the algorithm and optionally the network state.
	 */
	public void reset();
	
	/**
	 * Propagate evidences.
	 */
	public void propagate();
	
	/**
	 * This method adds a listener which will be executed before/after
	 * {@link #run()}, {@link #propagate()} or {@link #reset()}.
	 * Use them if you want GUI method to be executed before/after
	 * inference algorithm methods.
	 * @param listener
	 */
	public void addInferencceAlgorithmListener(IInferenceAlgorithmListener listener);
	
	/**
	 * This method removes a listener which will be executed before/after
	 * {@link #run()}, {@link #propagate()} or {@link #reset()}.
	 * Use them if you want GUI method to be executed before/after
	 * inference algorithm methods.
	 * @param listener : if set to null, the implementation should clear the listeners.
	 */
	public void removeInferencceAlgorithmListener(IInferenceAlgorithmListener listener);
	
	/**
	 * The user goes back to editing the network, or another algorithm takes it over. An algorithm that changes the network
	 * when it compiles (adds states or nodes, turns arcs) puts it back here. The window calls this before the editing shows,
	 * and before it gives the network to another algorithm; a program without a window can call it too.
	 * <p>
	 * It is also called after a compile that failed, so it must put back whatever was changed until then: don't depend on a
	 * note that is written only at the end of {@link #run()}. A second call, or one when nothing was changed, must do
	 * nothing. An algorithm that hands the work to another one passes it on. The network of {@link #getNetwork()} stays the
	 * same.
	 */
	public default void returnToEditing() {
	}

	/**
	 * @param mediator the window of the network
	 * @deprecated goes in 5.0 (#54). The option panel of an algorithm has the window
	 * ({@link InferenceAlgorithmOptionPanel#getMediator()}) and listens to the algorithm
	 * ({@link #addInferencceAlgorithmListener}). To hear that the user goes back to editing, override
	 * {@link #returnToEditing()}.
	 */
	@Deprecated
	public void setMediator(INetworkMediator mediator);

	/**
	 * @return the window of the network, or null
	 * @deprecated goes in 5.0 (#54), like {@link #setMediator(INetworkMediator)}.
	 */
	@Deprecated
	public INetworkMediator getMediator();
}
