/**
 * 
 */
package unbbayes.prs.bn.inference.extension;

import unbbayes.controller.resources.ControllerResources;
import unbbayes.util.ResourceController;

import java.util.List;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.Map.Entry;

import unbbayes.prs.Graph;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.IJunctionTreeBuilder;
import unbbayes.prs.bn.IMapJunctionTreeBuilder;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.MAPJunctionTreeBuilder;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;

/**
 * This algorithm is a Juction tree algorithm for abductive reasoning with
 * Maximum a posteriori (MAP) algorithm (search for the set of states of
 * selected nodes with highest joint probabilities given evidence). If MAP is
 * executed for all nodes in the network, it is called Most Probable Explanation
 * (MPE) algorithm.
 * 
 * @author Shou Matsumoto
 */
public class JunctionTreeMAPAlgorithm extends JunctionTreeAlgorithm {

	/** Default value of {@link #getJunctionTreeBuilder()} */
	public static final IMapJunctionTreeBuilder DEFAULT_MAX_PROPAGATION_JUNCTION_TREE_BUILDER = new MAPJunctionTreeBuilder();

	private IJunctionTreeBuilder defaultJunctionTreeBuilder = DEFAULT_MAX_PROPAGATION_JUNCTION_TREE_BUILDER;

	private boolean isToCalculateProbOfNonMPE = true;

	private boolean firstInitialization;

	/** True while the core propagates: it then calls {@link #reset()} itself, and still needs the nodes of uncertain findings. */
	private boolean isPropagating = false;
	
	private boolean ignoreEvidenceUnselectedNodes = false;

	/**
	 * The UnBBayes legacy plug-in framework require default constructors with no
	 * parameter if a factory/builder class is not provided.
	 */
	public JunctionTreeMAPAlgorithm() {
		this(null);
	}

	/**
	 * @param net
	 */
	public JunctionTreeMAPAlgorithm(ProbabilisticNetwork net) {
		super(net);
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#run()
	 */
	public void run() throws IllegalStateException {
		if (this.getNet() != null) {
			IJunctionTreeBuilder backup = this.getNet().getJunctionTreeBuilder();	// store previous JT builder
			// indicate the network (consequently, the superclass) to use MaxProductJunctionTree instead of default junction tree.
			this.getNet().setJunctionTreeBuilder(this.getDefaultJunctionTreeBuilder());
			try {
				super.run();	// run with new JT builder
//				this.propagate();
			} finally {
				// also when compiling fails: the next algorithm must not get this tree (#4434)
				this.getNet().setJunctionTreeBuilder(backup);
			}
		} else {
			// run anyway
			super.run();
		}

		copyMarginals(getNet());
	}

	/** Where the text of the window's status line goes, or null without a window. */
	private transient Consumer<String> statusLine;

	/**
	 * The option panel has the window: it takes the text which a propagation writes to the status line (#54).
	 * @param statusLine : takes the probability of the evidence or the explanation. Null: nobody shows it.
	 */
	public void setStatusLine(Consumer<String> statusLine) {
		this.statusLine = statusLine;
	}

	/** @return what {@link #setStatusLine(Consumer)} was given */
	protected Consumer<String> getStatusLine() {
		return statusLine;
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#propagate()
	 */
	public void propagate() {
		if (isIgnoreEvidenceUnselectedNodes()) {
			// reset evidence of nodes marked to ignore
			for (INode node : getNodesToIgnore()) {
				if (node instanceof TreeVariable) {
					((TreeVariable) node).resetEvidence();
				}
			}
		}
		Map<TreeVariable, float[]> before = probabilitiesOnScreen();
		isPropagating = true;
		try {
			super.propagate();
		} finally {
			isPropagating = false;
		}
		IJunctionTree tree = getJunctionTree();
		MaxProductJunctionTree maxTree = tree instanceof MaxProductJunctionTree ? (MaxProductJunctionTree) tree : null;
		try {
			if (maxTree != null) {
				maxTree.setCanceled(canceled);
			}
			this.updateMarginals(this.getNetwork());
			if (maxTree != null && maxTree.isEvidenceImpossible()) {
				return; // there is no explanation to mark; checkEvidence() tells the caller, as for other algorithms (#4239)
			}
			this.markMPEAs100Percent(this.getNetwork(), this.isToCalculateProbOfNonMPE());
		} catch (IllegalStateException e) { // a CancellationException is one too
			// too large to compute, or stopped: the nodes now hold sums over max-product tables, which mean nothing (#3105)
			for (Map.Entry<TreeVariable, float[]> each : before.entrySet()) {
				for (int s = 0; s < each.getValue().length; s++) {
					each.getKey().setMarginalAt(s, each.getValue()[s]);
				}
			}
			throw e;
		} finally {
			if (maxTree != null) {
				maxTree.setCanceled(null);
			}
		}
	}

	/** True when the user wants to stop the calculation; null if nobody can. */
	private transient BooleanSupplier canceled;

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#setFitCanceled(java.util.function.BooleanSupplier)
	 */
	@Override
	public void setFitCanceled(BooleanSupplier canceled) {
		super.setFitCanceled(canceled);
		this.canceled = canceled;
	}

	/** Over some nodes the calculation can take long (#4649). */
	@Override
	public boolean isPropagationLong() {
		return super.isPropagationLong() || !getNodesToIgnore().isEmpty();
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getLongPropagationText()
	 */
	@Override
	public String getLongPropagationText() {
		return getNodesToIgnore().isEmpty() ? super.getLongPropagationText() : "calculatingProbabilities";
	}
	
	
	
	/** @return the probabilities that the nodes show now */
	private Map<TreeVariable, float[]> probabilitiesOnScreen() {
		Map<TreeVariable, float[]> ret = new HashMap<TreeVariable, float[]>();
		if (getNet() == null) {
			return ret;
		}
		for (Node node : getNet().getNodes()) {
			if (node instanceof TreeVariable && node.getStatesSize() > 0) {
				float[] values = new float[node.getStatesSize()];
				for (int s = 0; s < values.length; s++) {
					values[s] = ((TreeVariable) node).getMarginalAt(s);
				}
				ret.put((TreeVariable) node, values);
			}
		}
		return ret;
	}

	@Override
	public void reset() {
		if (!isPropagating) {
			clearVirtualNodes(); // an uncertain finding is a node of its own, which would stay in the tables (#4285)
		}
		resetEvidences(getNet());
		try {
			getJunctionTree().initBeliefs();
		} catch (Exception e) {
			throw new UnsupportedOperationException(e);
		}
		if (isFirstInitialization()) {
			updateMarginals(getNet());
			copyMarginals(getNet());
			setFirstInitialization(false);
		} else {
			restoreMarginals(getNet());
		}
	}

	/**
	 * Simply invokes {@link TreeVariable#restoreMarginal()} for all nodes in the
	 * provided network.
	 * 
	 * @param net
	 */
	protected void restoreMarginals(ProbabilisticNetwork net) {
		if (net == null) {
			return;
		}
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).restoreMarginal();
			}
		}
	}

	/**
	 * Simply invokes {@link TreeVariable#copyMarginal()} for all nodes in the
	 * provided network.
	 * 
	 * @param net
	 */
	protected void copyMarginals(Graph net) {
		if (net == null) {
			return;
		}
		for (Node node : net.getNodes()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).copyMarginal();
			}
		}
	}

	/**
	 * This method customizes {@link SingleEntityNetwork#updateMarginais()},
	 * which is protected and thus not visible from this class.
	 * The modification disables marginalization by sum and enables a max product
	 * instead
	 * @param graph
	 */
	protected void updateMarginals(Graph graph) {
		if (getJunctionTree() instanceof MaxProductJunctionTree && ((MaxProductJunctionTree) getJunctionTree()).hasNodesToSumOut()) {
			updateMarginalsOfSome(graph);
			return;
		}
		for (Node node : graph.getNodes()) {
			/* Check if the node represents a numeric attribute */
			if (node.getStatesSize() == 0) {
				/* 
				 * The node represents a numeric attribute which has no
				 * potential table. Just skip it.
				 */
				continue;
			}
			this.updateMarginal(node);
		}
	}
	
	/**
	 * Maximum a posteriori over some nodes (#3105). A selected node gets, for each state, how probable the best combination
	 * of the selected nodes with that state is; a node that is summed out gets its ordinary probabilities.
	 */
	private void updateMarginalsOfSome(Graph graph) {
		List<INode> nodes = new ArrayList<>();
		for (Node node : graph.getNodes()) {
			if (node.getStatesSize() > 0 && node instanceof TreeVariable) {
				nodes.add(node);
			}
		}
		Map<INode, double[]> all = ((MaxProductJunctionTree) getJunctionTree()).exactMap().of(nodes);
		for (INode node : nodes) {
			double[] values = all.get(node);
			double sum = 0;
			for (double value : values) {
				sum += value;
			}
			TreeVariable variable = (TreeVariable) node;
			variable.initMarginalList();
			for (int s = 0; s < values.length; s++) {
				variable.setMarginalAt(s, sum > 0 ? (float) (values[s] / sum) : 0);
			}
		}
	}

	/**
	 * Updates the marginal of a node.
	 * This method customizes {@link TreeVariable#marginal()}, which is not visible.
	 * @param node
	 */
	protected void updateMarginal(INode node) {
		if ( node instanceof TreeVariable ) {
			TreeVariable treeVariable = (TreeVariable) node;
			
			// ensure marginal list is initialized
			treeVariable.initMarginalList();
			// obtain clique where node belongs and the probability distribution
			IRandomVariable relatedClique = null;
			try {
				for (Clique clique : ((SingleEntityNetwork)getNet()).getJunctionTree().getCliques()) {
					if (clique.getAssociatedProbabilisticNodesList().contains(treeVariable)) {
						relatedClique = clique;
						break;
					}
				}
			} catch (Exception e) {
				throw new IllegalStateException("Could not extract clique from " + treeVariable + " in network " + getNet(), e);
			}
			if (relatedClique == null) {
				throw new IllegalStateException("Could not extract clique from " + treeVariable + " in network " + getNet());
			}
			PotentialTable auxTab = (PotentialTable) ((PotentialTable)relatedClique.getProbabilityFunction()).clone();
			
			// iterate over nodes in clique and start doing "max-marginalization"
			int index = auxTab.indexOfVariable(treeVariable);
			for (int i = 0; i < relatedClique.getProbabilityFunction().variableCount(); i++) {
				if (i != index) {
					// extract operation of the default junction tree
					IJunctionTree jt;
					try {
						jt = this.getDefaultJunctionTreeBuilder().buildJunctionTree(getNetwork());
					} catch (InstantiationException e) {
						throw new IllegalStateException("Could not extract junction tree from builder", e);
					} catch (IllegalAccessException e) {
						throw new IllegalStateException("Could not extract junction tree from builder", e);
					}
					if ( jt instanceof IPropagationOperationHolder ) {
						IPropagationOperationHolder tree = (IPropagationOperationHolder) jt;
						
						// backup real op
						PotentialTable.ISumOperation backupOp = auxTab.getSumOperation();	
						// substitute op w/ operator for comparison (max) instead of sum (marginal)
						auxTab.setSumOperation(tree.getMaxOperation());	
						// remove maxout (this will automatically marginalize)
						auxTab.removeVariable(relatedClique.getProbabilityFunction().getVariableAt(i));
						auxTab.setSumOperation(backupOp);	// restore previous op
					} else {
						try {
							Debug.println(this.getClass(), "Unknown junction tree: " + jt);
						} catch (Throwable e) {
							e.printStackTrace();
						}
						// remove variable using default operation
						auxTab.removeVariable(relatedClique.getProbabilityFunction().getVariableAt(i));
					}
				}
			}
			
			// the table will contain the marginals. Copy values.
			for (int i = 0; i < treeVariable.getStatesSize(); i++) {
				treeVariable.setMarginalAt(i, auxTab.getValue(i));
			}
		}
	}
	
	

	/**
	 * convert the most probable state ("marginal" value) to 100%
	 * @param network : set of nodes whose most probable states will be set to 100%
	 * @param isToCalculateRelativeProb : if true, then this method will try to update
	 * the probabilities of the states other than MPE to be proportional to the new values
	 * of the MPE. For example:
	 * 		Initial: most possible state = 70%, other state = 30%
	 * 		Posterior (most possible is set to 100%): most possible state = 100%, other state = 30/70%
	 * 
	 */
	@SuppressWarnings("deprecation")
	protected void markMPEAs100Percent(Graph network, boolean isToCalculateRelativeProb) {
		// The change bellow is to adhere to feature request #3314855
		// Save the list of evidence entered
		Map<String, Integer> evidenceMap = new HashMap<>();
		// Mapping likelihood also to fix bug #3316285
		Map<String, float[]> likelihoodMap = new HashMap<>();
		// "not this state" on a node that isn't part of the explanation has to be entered again as that (#3105)
		Set<String> negative = new HashSet<>();
		// the best state of each node by itself could be of another combination that ties (#4429)
		Map<INode, Integer> explanation = Collections.emptyMap();
		if (!isToCalculateRelativeProb && getJunctionTree() instanceof IExplanationJunctionTree) {
			explanation = ((IExplanationJunctionTree) getJunctionTree()).calculateExplanation(network, this).get(0);
		}
		
		for (Node node : network.getNodes()) {
			// only consider nodes with a value in the JTree at the left side of BN compilation pane
			// (UnBBayes calls this a "marginal")
			if (node instanceof TreeVariable) {
				TreeVariable nodeWithMarginal = (TreeVariable) node;
				
				// remember evidence of this node, because we are going to clear them and restore them again
				if (nodeWithMarginal.hasEvidence() && !isToCalculateRelativeProb) {
					if (nodeWithMarginal.hasLikelihood()) {
						float[] likelihood = new float[nodeWithMarginal.getStatesSize()];
						for (int i = 0; i < nodeWithMarginal.getStatesSize(); i++) {
							likelihood[i] = nodeWithMarginal.getMarginalAt(i);
						}
						likelihoodMap.put(nodeWithMarginal.getName(), likelihood);
					} else {
						evidenceMap.put(nodeWithMarginal.getName(), nodeWithMarginal.getEvidence());
					}
				}
				
				if (getNodesToIgnore().contains(node)) {
					if (nodeWithMarginal.isNegativeFinding()) {
						negative.add(nodeWithMarginal.getName());
					}
					continue; // it isn't part of the explanation: no state is marked, and none is entered (#3105)
				}
				
				// these vars store the probability of the most probable state of this node 
				float greatestMarginal = Float.MIN_VALUE;
				int index = 0;
				for (int i = 0; i < nodeWithMarginal.getStatesSize(); i++) {
					// extract "marginals"
					float currentMarginal = nodeWithMarginal.getMarginalAt(i);
					if (currentMarginal > greatestMarginal) {
						greatestMarginal = currentMarginal;
						index = i;
					}
				}
				
				if (greatestMarginal <= 0) {
					throw new IllegalStateException("MPE = 0");
				}
				
				if (isToCalculateRelativeProb) {
					// use greatestMarginal to set probability of most probable state to 1 and alter others proportionally
					// this is equivalent to finding the value of X inthe following proportional equation:
					//		greatestMarginal = 100% :  currentMarginal = X
					//	(thus, X = 100%*currentMarginal/greatestMarginal)
					for (int i = 0; i < nodeWithMarginal.getStatesSize(); i++) {
						// if nodeWithMarginal.getMarginalAt(i) == greatestMarginal, then it sets to 1 (100%).
						// if not, it sets to X = 100%*currentMarginal/greatestMarginal (100% = 1)
						nodeWithMarginal.setMarginalAt(i, nodeWithMarginal.getMarginalAt(i)/greatestMarginal);
					}
				}
				evidenceMap.put(nodeWithMarginal.getName(), explanation.getOrDefault(node, index));
			}
		}
		// recalculate joint probability
		if ((network instanceof SingleEntityNetwork) && !isToCalculateRelativeProb) {
			try {
				SingleEntityNetwork singleEntityNetwork = (SingleEntityNetwork) network;
				// Reset evidence in order to allow changes in node which already had a different evidence set
				this.reset();
				// Enter the list of evidence again
				for (Entry<String, Integer> entry : evidenceMap.entrySet()) {
					TreeVariable node = (TreeVariable) singleEntityNetwork.getNode(entry.getKey());
					if (node != null) { // the reset removes the node of an uncertain finding (#4429)
						node.addFinding(entry.getValue(), negative.contains(entry.getKey()));
					}
				}
				// Enter the likelihood 
				for (String name : likelihoodMap.keySet()) {
					float[] likelihood = Arrays.copyOf(likelihoodMap.get(name), likelihoodMap.get(name).length);
					((TreeVariable)singleEntityNetwork.getNode(name)).addLikeliHood(likelihood);
				}
				// Finally propagate evidence
				singleEntityNetwork.updateEvidences();
				// update status
				if (getStatusLine() != null) {
					// if there is a window, update status label
					float totalEstimateProb = this.getNet().PET();
					getStatusLine().accept(ResourceController.newInstance().getBundle(ControllerResources.class.getName())
							.getString("statusEvidenceProbabilistic")
							+ (totalEstimateProb * 100.0) + "%");
				}
			} catch (CancellationException e) {
				throw e; // the caller puts the probabilities back
			} catch (Exception e) {
				throw new RuntimeException(e);
			}
		}
	}

	/**
	 * @return just delegates to {@link #getDefaultJunctionTreeBuilder()}'s
	 *         {@link INodeFilterImplementation#getNodesToIgnore()}.
	 */
	public Collection<INode> getNodesToIgnore() {
		if (defaultJunctionTreeBuilder instanceof INodeFilterImplementation) {
			return ((INodeFilterImplementation) defaultJunctionTreeBuilder).getNodesToIgnore();
		}
		return Collections.emptyList();
	}

	/**
	 * Just delegates to {@link #getDefaultJunctionTreeBuilder()}'s
	 * {@link INodeFilterImplementation#setNodesToIgnore(Collection)}.
	 * 
	 * @param toIgnore : a collection of the nodes that shall be ignored bythis
	 *                 inference algorithm.
	 * 
	 */
	public void setNodesToIgnore(Collection<INode> toIgnore) {
		if (defaultJunctionTreeBuilder instanceof INodeFilterImplementation) {
			((INodeFilterImplementation) defaultJunctionTreeBuilder).setNodesToIgnore(toIgnore);
		}
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getDescription()
	 */
	@Override
	public String getDescription() {
		return LPEText.get("mapAlgorithmDescription");
	}

	/* (non-Javadoc)
	 * @see unbbayes.prs.bn.JunctionTreeAlgorithm#getName()
	 */
	@Override
	public String getName() {
		return LPEText.get("mapAlgorithmName");
	}


	/**
	 * If this is true, then {@link #markMPEAs100Percent(Graph, boolean)}
	 *  will try to calculate
	 * the probability of the states that is not part of MPE as well.
	 * Caution: the joint probability may not be consistent if this is set to true.
	 * @return the isToCalculateProbOfNonMPE
	 */
	public boolean isToCalculateProbOfNonMPE() {
		return isToCalculateProbOfNonMPE;
	}

	/**
	 * If this is true, then {@link #markMPEAs100Percent(Graph, boolean)}
	 *  will try to calculate
	 * the probability of the states that is not part of MPE as well.
	 * Caution: the joint probability may not be consistent if this is set to true.
	 * @param isToCalculateProbOfNonMPE the isToCalculateProbOfNonMPE to set
	 */
	public void setToCalculateProbOfNonMPE(boolean isToCalculateProbOfNonMPE) {
		this.isToCalculateProbOfNonMPE = isToCalculateProbOfNonMPE;
	}

	/**
	 * This builder will be passed to {@link #getNet()} during execution of {@link #run()},
	 * so that the {@link SingleEntityNetwork#compileJT(IJunctionTree)} can use the correct 
	 * junction tree.
	 * 
	 * @return the defaultJunctionTreeBuilder
	 */
	public IJunctionTreeBuilder getDefaultJunctionTreeBuilder() {
		return defaultJunctionTreeBuilder;
	}

	/**
	 * This builder will be passed to {@link #getNet()} during execution of {@link #run()},
	 * so that the {@link SingleEntityNetwork#compileJT(IJunctionTree)} can use the correct 
	 * junction tree.
	 * @param defaultJunctionTreeBuilder the defaultJunctionTreeBuilder to set
	 */
	public void setDefaultJunctionTreeBuilder(
			IJunctionTreeBuilder defaultJunctionTreeBuilder) {
		this.defaultJunctionTreeBuilder = defaultJunctionTreeBuilder;
	}

	/**
	 * @return if true, this indicates that this junction tree algorithm performs
	 * normalization on clique tables in order to maintain consistency.
	 * If false, this junction tree algorithm does not perform normalization
	 * (e.g. it may be a junction tree algorithm for explanation, instead of probability propagation).
	 * By default, a MPE algorithm will return false, because the sum of the probabilities
	 * is not 1.
	 * @see JunctionTreeAlgorithm#isAlgorithmWithNormalization()
	 */
	public boolean isAlgorithmWithNormalization() {
		return false;
	}

	/**
	 * @return this is used in {@link #reset()} to check whether this is the first
	 *         time a reset is called.
	 */
	protected synchronized boolean isFirstInitialization() {
		return firstInitialization;
	}

	/**
	 * @param firstInitialization :
	 *                            this is used in {@link #reset()} to check whether
	 *                            this is the first time a reset is called.
	 */
	protected synchronized void setFirstInitialization(boolean firstInitialization) {
		this.firstInitialization = firstInitialization;
	}

	/**
	 * @return if true, evidence of nodes in {@link #getNodesToIgnore()} will not be
	 *         processed.
	 */
	public boolean isIgnoreEvidenceUnselectedNodes() {
		return ignoreEvidenceUnselectedNodes;
	}

	/**
	 * @param ignore : if true, evidence of nodes in {@link #getNodesToIgnore()}
	 *               will not be processed.
	 */
	public void setIgnoreEvidenceUnselectedNodes(boolean ignore) {
		this.ignoreEvidenceUnselectedNodes = ignore;
	}

}
