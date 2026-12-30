package unbbayes.prs.bn;


import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.SameName;
import unbbayes.util.SetToolkit;

/**
 *  It represents a probabilistic network
 *
 *@author     michael
 *@author     rommel
 */
public class ProbabilisticNetwork
	extends SingleEntityNetwork
	implements java.io.Serializable {

	  /** Serialization runtime version number */
	  private static final long serialVersionUID = 0;
	
	private IJunctionTreeBuilder junctionTreeBuilder = new DefaultJunctionTreeBuilder();

	/** see {@link JunctionTreeAlgorithm#getVirtualNodesToCliquesAndSeparatorsMap()}; null for none */
	private transient Map<INode, Collection<IRandomVariable>> virtualNodes;

	/** see {@link JunctionTreeAlgorithm#isToKeepVirtualNodes()} */
	private transient boolean isToKeepVirtualNodes;
	
	/**
	 * Creates a new probabilistic network. Clears log file and initializes the vector of node elimination.
	 * @see #getNodeEliminationOrder()
	 */
	public ProbabilisticNetwork(String id) {
		super(id);							
		nodeEliminationOrder = new ArrayList<Node>();
		firstInitialization = true;
	}
	

	/**
	 * The nodes that a junction tree algorithm added for likelihood evidence, each with its cliques and separators. They are here
	 * and not in the algorithm, because the next algorithm object on this network has to know them too (#3967).
	 */
	Map<INode, Collection<IRandomVariable>> getVirtualNodes() {
		if (virtualNodes == null) {
			virtualNodes = new LinkedHashMap<INode, Collection<IRandomVariable>>();
		}
		return virtualNodes;
	}

	/** {@inheritDoc} */
	@Override
	public boolean isEvidenceNode(INode node) {
		return virtualNodes != null && virtualNodes.containsKey(node);
	}

	void setVirtualNodes(Map<INode, Collection<IRandomVariable>> virtualNodes) {
		this.virtualNodes = virtualNodes;
	}

	boolean isToKeepVirtualNodes() {
		return isToKeepVirtualNodes;
	}

	void setToKeepVirtualNodes(boolean isToKeepVirtualNodes) {
		this.isToKeepVirtualNodes = isToKeepVirtualNodes;
	}

	/**
	 *  Do the triangularization process
	 *  @deprecated use {@link JunctionTreeAlgorithm#triangulate(ProbabilisticNetwork)}
	 */
	private void triangula() {		
		Node aux;
		ArrayList<Node> auxNos;

		if (createLog) {
			logManager.append(resource.getString("triangulateLabel"));
		}
		auxNos = SetToolkit.clone(nodeList);
		removeUtilityNodes(auxNos);
		copiaNos = SetToolkit.clone(auxNos);
		int sizeDecisao = decisionNodes.size();
		for (int i = 0; i < sizeDecisao; i++) {
			aux = decisionNodes.get(i);
			auxNos.remove(aux);
			auxNos.removeAll(aux.getParents());
		}

		nodeEliminationOrder = new ArrayList<Node>(copiaNos.size());

		while (minimumWeightElimination(auxNos))
			;

		//        int index;
		for (int i = decisionNodes.size() - 1; i >= 0; i--) {
			aux = decisionNodes.get(i);
			nodeEliminationOrder.add(aux);
			int sizeAdjacentes = aux.getAdjacents().size();
			for (int j = 0; j < sizeAdjacentes; j++) {
				Node v = aux.getAdjacents().get(j);
				v.getAdjacents().remove(aux);
			}
			if (createLog) {
				logManager.append(
					"\t" + nodeEliminationOrder.size() + " " + aux.getName() + "\n");
			}

			auxNos = SetToolkit.clone(aux.getParents());
			auxNos.removeAll(decisionNodes);
			auxNos.removeAll(nodeEliminationOrder);
			for (int j = 0; j < i; j++) {
				Node decision = decisionNodes.get(j);
				auxNos.removeAll(decision.getParents());
			}

			while (minimumWeightElimination(auxNos)) 
				;
		}
		
		makeAdjacents();
	}

	private void removeUtilityNodes(ArrayList<Node> nodes) {
		for (int i = nodes.size() - 1; i >= 0; i--) {
			if (nodes.get(i).getType() == Node.UTILITY_NODE_TYPE) {
				nodes.remove(i);
			}
		}
	}


	/**
	 * It does all the steps to compile a network using junction tree method.
	 * The steps are: 
	 * 1. consistency check; 
	 * 2. Moralization; 
	 * 3. Triangulation; 
	 * 4. Compilation of Junction Tree
	 * <p>
	 * For a network with decisions, {@link JunctionTreeAlgorithm#run()} does them. The steps here could give wrong expected
	 * utilities when there were several decisions (#4148).
	 * 
	 * @throws Exception if the network can't be compiled; its message is for the user
	 * @deprecated use {@link JunctionTreeAlgorithm#run()}
	 */
	public void compile() throws Exception {
		// TODO remove double dispatch (JunctionTreeAlgorithm is calling this method) by migrating this code to JunctionTreeAlgorithm class
		if (nodeList.size() == 0) {
			throw new Exception(resource.getString("EmptyNetException"));
		}
		if (createLog) {
			logManager.reset();
		}
		if (hasDecision()) {
			verifyConsistency(false); // finds every problem of the network, and names all of them in one message
			new JunctionTreeAlgorithm(this).run();
			return;
		}
		verifyConsistency();
		moralize();
		triangula();		
		
		if (getJunctionTreeBuilder() == null) {
			// initialize it if not initialized yet
			setJunctionTreeBuilder(new DefaultJunctionTreeBuilder());
		}
		
		compileJT(this.getJunctionTreeBuilder().buildJunctionTree(this));
		forgetRemovedParent();
		keepProbabilitiesWithoutFindings();
	}

	private boolean hasDecision() {
		for (Node node : nodeList) {
			if (node.getType() == Node.DECISION_NODE_TYPE) {
				return true;
			}
		}
		return false;
	}


	/**
	 * This is used in {@link #compile()} to generate instances of {@link JunctionTree}
	 * @return the junctionTreeBuilder
	 */
	public IJunctionTreeBuilder getJunctionTreeBuilder() {
		return junctionTreeBuilder;
	}


	/**
	 * This is used in {@link #compile()} to generate instances of {@link JunctionTree}
	 * @param junctionTreeBuilder the junctionTreeBuilder to set
	 */
	public void setJunctionTreeBuilder(IJunctionTreeBuilder junctionTreeBuilder) {
		this.junctionTreeBuilder = junctionTreeBuilder;
	}


	/**
	 * Removes a node, in a compiled network from the junction tree too.
	 * <p>
	 * Without compiling again, findings and <code>reset()</code> are exact when the node has no children: the answer is that
	 * of the network with the node in it and no finding on it (#4464). <b>Compile again after removing a node that has
	 * children.</b> Its children's tables change, and the tree has only an approximation then.
	 *
	 * @see unbbayes.prs.Network#removeNode(unbbayes.prs.Node)
	 */
	public void removeNode(Node nodeToRemove) {
		this.removeNode(nodeToRemove, true);
	}
	
	/** The junction tree that a node with children was taken out of (#4482). Another compilation makes another tree. */
	private transient IJunctionTree treeThatLostAParent;
	private transient String nameOfTheLostParent;

	/** Whether the node has a child of the model, not only nodes added for uncertain evidence. */
	private boolean hasChildOfItsOwn(Node node) {
		for (Node child : node.getChildren()) {
			if (!isEvidenceNode(child)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * @return the name of a node with children that {@link #removeNode(Node)} took out of the junction tree since it
	 * was compiled, or null. With such a node the tree can't give right probabilities for later findings: an algorithm
	 * that reuses the tree has to compile normally instead.
	 */
	public String getParentRemovedSinceCompile() {
		return treeThatLostAParent != null && treeThatLostAParent == getJunctionTree() ? nameOfTheLostParent : null;
	}

	/**
	 * For a copy of a network that takes its junction tree too: the copy refuses to propagate if the original does (#4482).
	 * Call it after the tree of the copy is set.
	 *
	 * @param original : the network this one was copied from
	 */
	public void keepRemovedParentOf(ProbabilisticNetwork original) {
		String removed = original.getParentRemovedSinceCompile();
		if (removed != null) {
			treeThatLostAParent = getJunctionTree();
			nameOfTheLostParent = removed;
		}
	}

	/** A compilation was made. It can keep the same tree object, so {@link #getParentRemovedSinceCompile()} can't tell. */
	void forgetRemovedParent() {
		treeThatLostAParent = null;
		nameOfTheLostParent = null;
	}

	/**
	 * Takes out a node without making the junction tree refuse to propagate, for
	 * {@link JunctionTreeAlgorithm#setAsPermanentEvidence(java.util.Map, boolean)}. That is exact with certain evidence.
	 * With other evidence, or none, it may not be, and the method goes on as it did before #4482.
	 * It goes through {@link #removeNode(Node)}, which subclasses may override.
	 */
	void removeNodeKeepingTree(Node node) {
		IJunctionTree tree = treeThatLostAParent;
		String name = nameOfTheLostParent;
		removeNode(node);
		treeThatLostAParent = tree;
		nameOfTheLostParent = name;
	}

	/**
	 * Removes a node from network. If the network is compiled and the node has children, compile it again before
	 * the next propagation: the junction tree refuses to propagate until then (#4482).
	 * @param nodeToRemove : the node, or one of another network: then the node with its name goes
	 * @param isToDeleteCliqueAndSeparator : if true, it will remove the node from cliques and separators too
	 */
	public void removeNode(Node nodeToRemove, boolean isToDeleteCliqueAndSeparator) {
		/*
		 * NOTE: this method assumes that the junction tree algorithm is implemented in a way
		 * which it ignores separators containing 0 nodes (i.e. the empty separator still represents
		 * a link between cliques, but such link is used only for accessing cliques in a 
		 * hierarchic ordering, and it is not supposed to propagate evidences - e.g. absorb will do nothing).
		 */
		Node own = SameName.find(getNodes(), nodeToRemove);
		if (own != null) {
			nodeToRemove = own;
		}
		if (isToDeleteCliqueAndSeparator && !this.isID() && !this.isHybridBN()) {
			// attempt to remove probabilistic nodes from junction tree as well
			// this only makes sense if we are attempting to remove nodes from a compiled BN
			// (nonsense if you are deleting nodes in edit mode)
			if (getJunctionTree() != null) {
				if (hasChildOfItsOwn(nodeToRemove)) {
					treeThatLostAParent = getJunctionTree();
					nameOfTheLostParent = nodeToRemove.getName();
				}
				// remove variable from separators
				if (getJunctionTree().getSeparators() != null) {
					for (Separator separator : getJunctionTree().getSeparatorsContainingAllNodes(Collections.singletonList((INode)nodeToRemove), Integer.MAX_VALUE)) {
						if (separator.getNodes().contains(nodeToRemove)) {
							PotentialTable sepTable = separator.getProbabilityFunction();
							sepTable.purgeVariableAndCopy(nodeToRemove);
							sepTable.normalize();
							separator.getNodes().remove(nodeToRemove);
						}
					}
				}
				// remove variable from cliques
				if (getJunctionTree().getCliques() != null) {
					for (Clique clique : getJunctionTree().getCliquesContainingAllNodes(Collections.singletonList((INode)nodeToRemove), Integer.MAX_VALUE)) {
						PotentialTable cliqueTable = clique.getProbabilityFunction();
						cliqueTable.purgeVariableAndCopy(nodeToRemove);
						cliqueTable.normalize();
						clique.getAssociatedProbabilisticNodesList().remove(nodeToRemove);
						clique.getNodesList().remove(nodeToRemove);
					}
				}
			}
		}
		if (getNodesCopy() != null) {
			getNodesCopy().remove(nodeToRemove);
		}
		super.removeNode(nodeToRemove);
	}

}
