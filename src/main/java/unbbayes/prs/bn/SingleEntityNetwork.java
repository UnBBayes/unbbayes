package unbbayes.prs.bn;


import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.gui.HierarchicTree;
import unbbayes.io.NetworkCompilationLogManager;
import unbbayes.io.log.TextLogManager;
import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.NodeHierarchy;
import unbbayes.prs.id.DecisionNode;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 *  Class that represents a generic network.
 *
 *@author Rommel Carvalho
 *@author Michael Onishi
 *@version 2006/09/11
 */
public class SingleEntityNetwork extends Network implements java.io.Serializable {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;	
	
	/** Load resource file from this package */
  	protected static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.prs.bn.resources.BnResources.class.getName());
  	
  	/**
  	 * Hierarchy of folders of the description nodes (#66). Never null.
  	 * @see #getNodeHierarchy()
  	 */
  	private NodeHierarchy nodeHierarchy = new NodeHierarchy();
  	
  	/**
  	 * Swing view of {@link #nodeHierarchy} returned by the deprecated {@link #getHierarchicTree()},
  	 * created only when that method is called.
  	 * @deprecated the hierarchy is {@link #getNodeHierarchy()}; this is only a view kept for
  	 * plug-ins (#66). Not serialized.
  	 */
  	@Deprecated
  	protected transient HierarchicTree hierarchicTree;
  	
  	protected boolean firstInitialization;
  	
  	/**
  	 * Decision nodes used during the transformation process
	 */
	protected ArrayList<Node> decisionNodes;
	
	protected double radius;

	/**
	 * Width of the nodes, the first number of node_size in .net files; negative when unknown.
	 * {@link #radius} is half the second number, the height (#159).
	 * @see #getNodeSizeWidth()
	 */
	protected double nodeSizeWidth = -1;

    /**
     * Processes compilation log
	 */
	protected NetworkCompilationLogManager logManager;

	/**
	 * A list of edges used during transformation process
	 * @deprecated use {@link #getMarkovArcs()} or {@link #setMarkovArcs(List)} instead
	 */
	protected List<Edge> arcosMarkov;
	
	/**
	 * Indicates whether log should be created or not
	 */
	protected boolean createLog;
           
    /**
     * Order of node elminination
     * @deprecated do not use attributes like this to keep track of nodes eliminated in triangulation process of junction tree compilation.
	 */
	protected ArrayList<Node> nodeEliminationOrder;

	/**
	 * Copy of nodes without utility nodes. This is used during transformation
	 * process.
	 */
	protected ArrayList<Node> copiaNos;
	
	/**
	 * @deprecated use {@link #getEdgesCopy()} or {@link #setEdgesCopy(List)} instead
	 */
	protected List<Edge> copiaArcos;

	/**
	 * Points to junction tree related to the graph.
	 * @deprecated use {@link #getJunctionTree()} or {@link #setJunctionTree(JunctionTree)} instead.
	 */
	protected IJunctionTree junctionTree;

	private Collection<Edge> markovArcsToBeForced = null;	
	
//	/**This is the name of the property in {@link Network#getProperty(String)} for evidences not to be reset in {@link #resetEvidences()}. Use comma separated {@link Node#getName()} for values*/
//	public static final String EVIDENCES_NOT_TO_RESET = SingleEntityNetwork.class.getName() + ".STORED_EVIDENCE";
    
    /**
     * Creates a new graph with no nodes or edges.
     */
    public SingleEntityNetwork(String name) {
    	super(name);
        arcosMarkov = new ArrayList<Edge>();
        logManager = new NetworkCompilationLogManager(); 
        // the node hierarchy is a plain model (#66): no Swing tree is created here any more
    }


    public ArrayList<Node> getDescriptionNodes()
    {   ArrayList<Node> descriptionNodes = new ArrayList<Node>();
        int size = nodeList.size();
        for (int i=0;i<size;i++)
        {   Node node = getNodeAt(i);
            if ((node.getType() == Node.PROBABILISTIC_NODE_TYPE) && (node.getInformationType() == Node.DESCRIPTION_TYPE))
            {   descriptionNodes.add(node);
            }
        }
        return descriptionNodes;
    }

    public ArrayList<Node> getExplanationNodes()
    {   ArrayList<Node> explanationNodes = new ArrayList<Node>();
        int size = nodeList.size();
        for (int i=0;i<size;i++)
        {   Node node = getNodeAt(i);
            if ((node.getType() == Node.PROBABILISTIC_NODE_TYPE) && (node.getInformationType() == Node.EXPLANATION_TYPE))
            {   explanationNodes.add(node);
            }
        }
        return explanationNodes;
    }

    /**
     *  Build the adjacent list of each node in nodeList (then adjacent list 
     *  contains all nodes that is or father or child of the origin node)_.
     */
    protected void makeAdjacentsListForNodeListElements() {
        this.clearAdjacents();
        for (int qnos = 0; qnos < nodeList.size(); qnos++) {
            nodeList.get(qnos).makeAdjacents();
        }
    }
    
    
    protected void makeAdjacents() {
    	clearAdjacents();
    	for (int z = arcosMarkov.size() - 1; z >= 0; z--) {
			Edge auxArco = arcosMarkov.get(z);
			auxArco.getOriginNode().getAdjacents().add(
				auxArco.getDestinationNode());
			auxArco.getDestinationNode().getAdjacents().add(
				auxArco.getOriginNode());
		}
	
		for (int z = copiaArcos.size() - 1; z >= 0; z--) {
			Edge auxArco = copiaArcos.get(z);
			if (auxArco.getDestinationNode().getType()
				== Node.UTILITY_NODE_TYPE) {
				copiaArcos.remove(z);
			} else {
				auxArco.getOriginNode().getAdjacents().add(
					auxArco.getDestinationNode());
				auxArco.getDestinationNode().getAdjacents().add(
					auxArco.getOriginNode());
			}
		}
//		arcosMarkov = SetToolkit.union(arcosMarkov, edges);    	
    }


    /**
     * For each node in the graph, destroys the list of their adjacent nodes.
     */
    protected void clearAdjacents() {
    	int size = nodeList.size();
        for (int qnos = 0; qnos < size; qnos++) {
            nodeList.get(qnos).clearAdjacents();
        }
    }


    /**
     *  Verify if this network has cycle.
     *
     *@throws Exception If this network has a cycle.
     *@deprecated use {@link #hasCycle()} instead.
     */
    public void verifyCycles() throws Exception {
    	int nodeSize = nodeList.size();
    	byte[] visited = new byte[nodeSize];
    	int[] pi = new int[nodeSize];
    	
    	for (int i = 0; i < nodeSize; i++) {
    		dfsCycle(i, visited, pi);
    	}
    }
    
    /**
     * @return true if network has a cycle. False otherwise.
     */
    public boolean hasCycle() {
    	// TODO migrate the verifyCycles code to here and remove verifyCycles.
    	try {
			this.verifyCycles();
    		return false;
		} catch (Exception e) {
			// TODO: stop using exception-driven methods (exceptions should not be used as test conditions)
			return true;
		}
    }
    
    /**
     * Depth first search to verify cycle.
     */
    private void dfsCycle(int nodeIndex, byte[] visited, int[] pi) throws Exception {
    	if (visited[nodeIndex] != 0) { 			
 			// Back edge. Has cycle!
    		if (visited[nodeIndex] == 1) {
                throw new Exception(resource.getString("CicleNetException") 
                					 + " " + createPath(nodeIndex, nodeIndex, pi, true));
    		}
    		return;    		
    	}
    	
    	visited[nodeIndex] = 1;    	
    	Node node = nodeList.get(nodeIndex);    	
    	for (int i = node.getChildren().size()-1; i >= 0; i--) {
    		int newIndex = getNodeIndex(node.getChildren().get(i).getName());
    		pi[newIndex] = nodeIndex; 
    		dfsCycle(newIndex, visited, pi);
    	}
    	visited[nodeIndex] = 2;
    }
    
    /**
     * Auxiliary method for dfsCycle() to construct the path of the cycle detected. 
     */
    private String createPath(int currentIndex, int nodeIndex, int[] pi, boolean first) {
    	if (currentIndex == nodeIndex && ! first) {
			return nodeList.get(currentIndex).getName();
    	}
    	return createPath(pi[currentIndex], nodeIndex, pi, false) + " " + nodeList.get(currentIndex).getName();
    }
    

    /**
     * It verifies if the network is connected
     *
     *  @throws Exception if network is disconnected.
     *  @deprecated use {@link #isConnected()} instead.
     */
    public void verifyConectivity() throws Exception {
        // a set: the propagation checks the connectivity after every run (JunctionTreeAlgorithm), and a list's
        // contains made each check quadratic in the number of nodes (#2692)
        Set<Node> visitados = new HashSet<Node>(nodeList.size() * 2);
        if (nodeList.size() <= 1) {
            return;
        }
        makeAdjacentsListForNodeListElements();
        dfsConnectivity(nodeList.get(0), visitados);
        clearAdjacents();
        if (visitados.size() != nodeList.size()) {
            throw new Exception(resource.getString("DisconectedNetException"));
        }
    }
    
    /**
     * @return true if network is fully connected (all nodes has at least one path to each other). False otherwise.
     */
    public boolean isConnected() {
    	try {
    		// TODO migrate code of verifyConectivity to here and remove verifyConectivity method.
    		this.verifyConectivity();
			return true;
		} catch (Exception e) {
			// TODO: stop using exception-driven methods (exceptions should not be used as test conditions)
			return false;
		}
    }

    /**
     * Depth first search to verify connectivity.
     */
    private void dfsConnectivity(Node no, Set<Node> visitados) {
        visitados.add(no);
        for (int i = 0; i < no.getAdjacents().size(); i++) {
            Node aux = no.getAdjacents().get(i);
            if (! visitados.contains(aux)) {
                dfsConnectivity(aux, visitados);
            }
        }
    }

	/**
	 *  Performs moralization of the network.
	 */
	protected void moralize() {
		Node auxNo;
		Node auxPai1;
		Node auxPai2;
		Edge auxArco;
		
		clearAdjacents();
	
		if (createLog) {
			logManager.append(resource.getString("moralizeLabel"));
		}
		arcosMarkov.clear();
		
		Collection<Edge> markovArcsToBeForced = getMarkovArcsToBeForced();
		if (markovArcsToBeForced != null && !markovArcsToBeForced.isEmpty()) {
			arcosMarkov.addAll(markovArcsToBeForced);
		}
		
		copiaArcos = (ArrayList<Edge>)SetToolkit.clone(edgeList);
	
		// remove the list of edges for information
		int sizeArcos = copiaArcos.size() - 1;
		for (int i = sizeArcos; i >= 0; i--) {
			auxArco = copiaArcos.get(i);
			if (auxArco.getDestinationNode().getType()
				== Node.DECISION_NODE_TYPE) {
				copiaArcos.remove(i);
			}
		}
	
		int sizeNos = nodeList.size();
		for (int n = 0; n < sizeNos; n++) {
			auxNo = nodeList.get(n);
			if (!(auxNo.getType() == Node.DECISION_NODE_TYPE)
				&& auxNo.getParents().size() > 1) {
				int sizePais = auxNo.getParents().size();
				for (int j = 0; j < sizePais - 1; j++) {
					auxPai1 = auxNo.getParents().get(j);
					for (int k = j + 1; k < sizePais; k++) {
						auxPai2 = auxNo.getParents().get(k);
						if ((hasEdge(auxPai1, auxPai2, copiaArcos) == -1)
							&& (hasEdge(auxPai1, auxPai2, arcosMarkov) == -1)) {
							auxArco = new Edge(auxPai1, auxPai2);
							if (createLog) {
								logManager.append(
									auxPai1.getName()
										+ " - "
										+ auxPai2.getName()
										+ "\n");
							}
							arcosMarkov.add(auxArco);
						}
					}
				}
			}
		}
		
		makeAdjacents();
		
		if (createLog) {
			logManager.append("\n");
		}
	}

	/**
	 * Sets the createLog.
	 * @param createLog The createLog to set
	 */
	public void setCreateLog(boolean createLog) {
		this.createLog = createLog;
	}

	/**
	 * Builds junction tree from graph.
	 * @deprecated use {@link JunctionTreeAlgorithm#buildJunctionTree(ProbabilisticNetwork, List)} instead.
	 */
	protected void compileJT(IJunctionTree jt) throws Exception {
		int menor;
		Clique auxClique;
//		Separator auxSep;
	
		resetEvidences();
		
		junctionTree = jt;
		
		this.cliques();
		this.arvoreForte();
		this.sortCliqueNodes();
		this.associateCliques();
		junctionTree.initBeliefs();
	
		// TODO why this is being called here instead in this.associateCliques()?
		int sizeNos = copiaNos.size();
		for (int c = 0; c < sizeNos; c++) {
			Node auxNode = copiaNos.get(c);
			menor = Integer.MAX_VALUE;
			if (auxNode.getType() == Node.PROBABILISTIC_NODE_TYPE) {
//				int sizeSeparadores = junctionTree.getSeparatorsSize();
				for (Separator auxSep : junctionTree.getSeparators()) {
					if (auxSep.getNodes().contains(auxNode)
							&& (auxSep.getProbabilityFunction().tableSize() < menor)) {
						((ProbabilisticNode) auxNode).setAssociatedClique(
								auxSep);
						menor = auxSep.getProbabilityFunction().tableSize();
					}
				}
			}
	
			if (menor == Integer.MAX_VALUE) {
				int sizeCliques = junctionTree.getCliques().size();
				for (int c2 = 0; c2 < sizeCliques; c2++) {
					auxClique = (Clique) junctionTree.getCliques().get(c2);
					if (auxClique.getNodes().contains(auxNode)
						&& (auxClique.getProbabilityFunction().tableSize() < menor)) {
						// the following code was changed because typechecking should be done in class level instead of checking int values
						//						if (auxNode.getType()
//							== Node.PROBABILISTIC_NODE_TYPE) {
						if (auxNode instanceof ProbabilisticNode) {
							((ProbabilisticNode) auxNode).setAssociatedClique(auxClique);
						} else {
							((DecisionNode) auxNode).setAssociatedClique(auxClique);
							break;
						}
						menor = auxClique.getProbabilityFunction().tableSize();
					}
				}
			}
		}
	
		updateMarginals();
	
		if (createLog) {
			Thread t = new Thread(new Runnable() {
				public void run() {
					makeLog();
					System.out.println("**Log ended**");
				}
			});
			t.setPriority(Thread.MIN_PRIORITY);
			t.start();
		}
		
		// we need to call "propagate" in order to reflect the evidences which was set before compilation
//		if (this.getProperty(EVIDENCES_NOT_TO_RESET) != null) {
//			// clear the flags of the evidences added before compilation
//			this.addProperty(EVIDENCES_NOT_TO_RESET, null);
//			// propagate evidences
//			this.updateEvidences();
//		}
	}

	/**
	 * Calls {@link TreeVariable#resetEvidence()} for all nodes in {@link #getNodesCopy()}.
	 * @deprecated use {@link JunctionTreeAlgorithm#resetEvidences(SingleEntityNetwork)} instead.
	 */
	public void resetEvidences() {
		for (Node node : this.getNodesCopy()) {
//			if (this.getProperty(EVIDENCES_NOT_TO_RESET) != null && this.getProperty(EVIDENCES_NOT_TO_RESET).toString().contains(node.getName())) {
//				// ignore nodes in EVIDENCES_NOT_TO_RESET
//				continue;
//			}
			if (node instanceof TreeVariable) {
				((TreeVariable)node).resetEvidence();
				// OBS utility nodes are not tree variables
			}
		}
	}
	
	public void resetLikelihoods() {
		for (Node node : this.getNodesCopy()) {
			if (node instanceof TreeVariable) {
				((TreeVariable)node).resetLikelihood();
				// OBS utility nodes are not tree variables
			}
		}
	}

	/**
	 * Returns true if this network is a Influence Diagram
	 * @return Returns true if this network is a Influence Diagram, false otherwise.
	 */
	public boolean isID() {
		for (int i = 0; i < nodeList.size(); i++) {
			if (nodeList.get(i).getType() == Node.DECISION_NODE_TYPE
				|| nodeList.get(i).getType() == Node.UTILITY_NODE_TYPE) {
	
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Returns true if this network is hybrid, in other words, if it has at least 
	 * one continuous node.
	 * @return Returns true if this network is hybrid (continuous and discrete nodes).
	 */
	public boolean isHybridBN() {
		for (int i = 0; i < nodeList.size(); i++) {
			if (nodeList.get(i).getType() == Node.CONTINUOUS_NODE_TYPE) {
				return true;
			}
		}
		return false;
	}
	
	/**
	 * Returns true if this network has only discrete probabilistic nodes, i.e. simple BN.
	 * @return Returns true if this network has only discrete probabilistic nodes, i.e. simple BN.
	 */
	public boolean isBN() {
		for (int i = 0; i < nodeList.size(); i++) {
			if (nodeList.get(i).getType() != Node.PROBABILISTIC_NODE_TYPE) {
				return false;
			}
		}
		return true;
	}

	/**
	 * @deprecated use {@link #updateMarginals()} instead
	 */
	@Deprecated
	protected void updateMarginais() {
		this.updateMarginals();
	}
	
	/**
	 * Substitutes {@link #updateMarginais()}.
	 * This method iterates over {@link #copiaNos} and
	 * runs {@link TreeVariable#marginal()} for all nodes.
	 */
	protected void updateMarginals() {
		for (Node node : copiaNos) {
			/* Check if the node represents a numeric attribute */
			if (node.getStatesSize() == 0) {
				/* 
				 * The node represents a numeric attribute which has no
				 * potential table. Just skip it.
				 */
				continue;
			}
			((TreeVariable)node).marginal();
		}
	}

	/**
	 * Identifies cliques
	 */
	protected void cliques() {
		int i;
		int j;
		Node auxNo;
		Node auxNo2;
		int e;
		Clique auxClique;
		Clique auxClique2;
		List<Clique> listaCliques = new ArrayList<Clique>();
	
		int sizeNos = copiaNos.size();
		for (i = 0; i < sizeNos; i++) {
			auxNo = copiaNos.get(i);
			e = nodeEliminationOrder.indexOf(auxNo);
			auxClique = new Clique();
			auxClique.getNodes().add(auxNo);
	
			int sizeAdjacentes = auxNo.getAdjacents().size();
			for (j = 0; j < sizeAdjacentes; j++) {
				auxNo2 = auxNo.getAdjacents().get(j);
				if (nodeEliminationOrder.indexOf(auxNo2) > e) {
					auxClique.getNodes().add(auxNo2);
				}
			}
			listaCliques.add(auxClique);
		}
	
		boolean haTroca = true; // TODO check how good is Collections#sort compared to this bubble sort
		while (haTroca) {
			haTroca = false;
			for (i = 0; i < listaCliques.size() - 1; i++) {
				auxClique = listaCliques.get(i);
				auxClique2 = listaCliques.get(i + 1);
				if (auxClique.getNodes().size() > auxClique2.getNodes().size()) {
					listaCliques.set(i + 1, auxClique);
					listaCliques.set(i, auxClique2);
					haTroca = true;
				}
			}
		}
	
		int sizeCliques = listaCliques.size();
	
		for1 : for (i = 0; i < sizeCliques; i++) {
			auxClique = listaCliques.get(i);
			for (j = i + 1; j < sizeCliques; j++) {
				auxClique2 = listaCliques.get(j);
	
				if (auxClique2.getNodes().containsAll(auxClique.getNodes())) {
					continue for1;
				}
			}
			junctionTree.getCliques().add(auxClique);
		}
		listaCliques.clear();
	}

	/**
	 * Order nodes (of cliques) and separators accourding to the elimination order.
	 */
	protected void sortCliqueNodes() {
		List listaCliques = junctionTree.getCliques();
		boolean isID = isID();
		for (int k = 0; k < listaCliques.size(); k++) {
			Clique clique = (Clique) listaCliques.get(k);
			ArrayList<Node> nosClique = clique.getNodes();
			boolean haTroca = true;
			while (haTroca) {
				haTroca = false;
				for (int i = 0; i < nosClique.size() - 1; i++) {
					Node node1 = nosClique.get(i);
					Node node2 = nosClique.get(i + 1);
					if (isID) {
						if (nodeEliminationOrder.indexOf(node1) > nodeEliminationOrder.indexOf(node2)) {
							nosClique.set(i + 1, node1);
							nosClique.set(i, node2);
							haTroca = true;
						}
					} else { 
						if (node1.getName().compareToIgnoreCase(node2.getName()) > 0 ) {
							nosClique.set(i + 1, node1);
							nosClique.set(i, node2);
							haTroca = true;
						}	
					}
				}
			}
		}
	
		for (Separator separator : junctionTree.getSeparators()) {
			ArrayList<Node> nosSeparator = separator.getNodes();
			boolean haTroca = true;
			while (haTroca) {
				haTroca = false;
				for (int i = 0; i < nosSeparator.size() - 1; i++) {
					Node node1 = nosSeparator.get(i);
					Node node2 = nosSeparator.get(i + 1);
					if (node1.getName().compareToIgnoreCase(node2.getName()) > 0 ) {
						nosSeparator.set(i + 1, node1);
						nosSeparator.set(i, node2);
						haTroca = true;
					}
					/*
					if (oe.indexOf(node1) > oe.indexOf(node2)) {
						nosSeparator.set(i + 1, node1);
						nosSeparator.set(i, node2);
						haTroca = true;
					}
					 */
				}
			}
		}
	}

	/**
	 * Whether {@link #makeLog()} also writes the log to "&lt;network id&gt;.txt" in the working
	 * folder, as the desktop always has. The action layer turns it off (issue #965): a server
	 * must not write files named after a network. With it off, {@link JunctionTreeAlgorithm}
	 * finishes the log before it returns instead of in a background thread.
	 */
	private boolean writeLogToDisk = true;

	/** @see #isWriteLogToDisk() */
	public void setWriteLogToDisk(boolean writeLogToDisk) {
		this.writeLogToDisk = writeLogToDisk;
	}

	/** True if the compilation log is also written to a file; see {@link #setWriteLogToDisk(boolean)}. */
	public boolean isWriteLogToDisk() {
		return writeLogToDisk;
	}

	/**
	 * Finishes the compilation log now, on this thread, and writes it to a file only if
	 * {@link #isWriteLogToDisk()}. Call it after compiling with {@link #isCreateLog()} on and
	 * writeLogToDisk off, when the junction tree is set; then {@link #getLog()} is whole.
	 */
	public void finishLog() {
		makeLog();
	}

	protected void makeLog() {
		makeLog(junctionTree);
	}

	/**
	 * Finishes the log over {@code tree}: the desktop's background log thread passes the tree it
	 * has just built, which the network may not have yet (issue #996).
	 */
	protected void makeLog(IJunctionTree tree) {
		long in = System.currentTimeMillis();
		try {
			logManager.finishLog(tree, nodeList);
			if (!writeLogToDisk) {
				return;
			}
			if (id != null) {
				logManager.writeToDisk(id + ".txt", false);
			} else {
				logManager.writeToDisk(TextLogManager.DEFAULT_FILENAME, false);				
			}
		} catch (java.io.IOException ioe) {
			System.err.println(ioe.getMessage());
		}
		System.out.println(
			"Log file generated in "
				+ (System.currentTimeMillis() - in)
				+ " ms");
	}

	/**
	 * Associates the nodes to a unique clique, with less space for states, which contains its family.
	 */
	protected void associateCliques() {
		int min;
		Node auxNo;
		IProbabilityFunction auxTabPot, auxUtilTab;
		Clique auxClique;
		Clique cliqueMin = null;
	
		for (int i = junctionTree.getCliques().size() - 1; i >= 0; i--) {
			auxClique = (Clique) junctionTree.getCliques().get(i);
			auxTabPot = auxClique.getProbabilityFunction();
			auxUtilTab = auxClique.getUtilityTable();
	
			int sizeNos = auxClique.getNodes().size();
			for (int c = 0; c < sizeNos; c++) {
				auxTabPot.addVariable(auxClique.getNodes().get(c));
				auxUtilTab.addVariable(auxClique.getNodes().get(c));
			}
		}
	
		for (Separator auxSep : junctionTree.getSeparators()) {
			auxTabPot = auxSep.getProbabilityFunction();
			auxUtilTab = auxSep.getUtilityTable();
			int sizeNos = auxSep.getNodes().size();
			for (int c = 0; c < sizeNos; c++) {
				auxTabPot.addVariable(auxSep.getNodes().get(c));
				auxUtilTab.addVariable(auxSep.getNodes().get(c));
			}
		}
	
		int sizeNos = nodeList.size();
		for (int n = 0; n < sizeNos; n++) {
			if (nodeList.get(n).getType() == Node.DECISION_NODE_TYPE) {
				continue;
			}
	
			min = Integer.MAX_VALUE;
			auxNo = nodeList.get(n);
	
			int sizeCliques = junctionTree.getCliques().size();
			for (int c = 0; c < sizeCliques; c++) {
				auxClique = (Clique) junctionTree.getCliques().get(c);
	
				if (auxClique.getProbabilityFunction().tableSize() < min
//					&& auxClique.getNodes().containsAll(auxNo.getParents())) {
					&& SetToolkit.containsAllExact(auxClique.getNodes(), auxNo.getParents())) {
					if (auxNo.getType() == Node.PROBABILISTIC_NODE_TYPE
//						&& !auxClique.getNodes().contains(auxNo)) {
						&& !SetToolkit.containsExact(auxClique.getNodes(), auxNo)) {
						continue;
					}
					cliqueMin = auxClique;
					min = cliqueMin.getProbabilityFunction().tableSize();
				}
			}
			// perform class check instead of int check
			if (auxNo instanceof ProbabilisticNode) {
				cliqueMin.getAssociatedProbabilisticNodes().add(auxNo);
			} else {
				cliqueMin.getAssociatedUtilityNodes().add(auxNo);
			}
			// 
//			if (auxNo.getType() == Node.PROBABILISTIC_NODE_TYPE) {
//				cliqueMin.getAssociatedProbabilisticNodes().add(auxNo);
//			} else if () {
//				cliqueMin.getAssociatedUtilityNodes().add(auxNo);
//			}
		}
	}
	
	

	/**
	 *  Builds the junction tree  - Frank Jensen
	 */
	protected void arvoreForte() {
		int ndx;
		Clique auxClique;
		Clique auxClique2;
		ArrayList<Node> uni;
		ArrayList<Node> inter;
		ArrayList<Node> auxList;
		ArrayList<Node> listaNos;
		Separator sep;
		ArrayList<Node> alpha = new ArrayList<Node>();
	
		for (int i = nodeEliminationOrder.size() - 1; i >= 0; i--) {
			alpha.add(nodeEliminationOrder.get(i));
		}
	
		if (copiaNos.size() > 1) {
			int sizeCliques = junctionTree.getCliques().size();
			for (int i = 0; i < sizeCliques; i++) {
				auxClique = (Clique) junctionTree.getCliques().get(i);
				listaNos = SetToolkit.clone(auxClique.getNodes());
				// now, there may be disconnected nodes
//				if (listaNos.size() <= 1) {
//					break;
//				}
				//calculate index
				while ((ndx = getCliqueIndex(listaNos, alpha)) <= 0
					&& listaNos.size() > 1);
				if (ndx < 0) {
					ndx = 0;
				}
				auxClique.setIndex(ndx);
				listaNos.clear();
			}
			alpha.clear();
	
			Comparator<Clique> comparador = new Comparator<Clique>() {
				public int compare(Clique o1, Clique o2) {
					Clique c1 = o1;
					Clique c2 = o2;
					if (c1.getIndex() > c2.getIndex()) {
						return 1;
					}
					if (c1.getIndex() < c2.getIndex()) {
						return -1;
					}
					return 0;
				}
			};
	
			Collections.sort(junctionTree.getCliques(), comparador);
	
			auxClique = (Clique) junctionTree.getCliques().get(0);
			uni = SetToolkit.clone(auxClique.getNodes());
	
			int sizeCliques1 = junctionTree.getCliques().size();
			for (int i = 1; i < sizeCliques1; i++) {
				auxClique = (Clique) junctionTree.getCliques().get(i);
				inter = SetToolkit.intersection(auxClique.getNodes(), uni);
//				if (inter.isEmpty() ) {
//					// if network is disconnected, there may be empty intersections. Do not create separator for them
//					Debug.println(getClass(), auxClique + " has no intersection with " + uni);
//					continue;
//				}
				for (int j = 0; j < i; j++) {
					auxClique2 = (Clique) junctionTree.getCliques().get(j);
	
					if (!auxClique2.getNodes().containsAll(inter)) {
						continue;
					}
	
					sep = new Separator(auxClique2, auxClique);
					sep.setNodes(inter);
					junctionTree.addSeparator(sep);
	
					auxList = SetToolkit.union(auxClique.getNodes(), uni);
					uni.clear();
					uni = auxList;
					break;
				}
			}
		}
	}

	/**
	 * Sub-method of strong-tree method
	 */
	protected int getCliqueIndex(ArrayList<Node> listaNos, ArrayList<Node> alpha) {
		int ndx;
		int mx;
		Node auxNo;
		Node noMax = null;
		ArrayList<Node> auxList = null;
		ArrayList<Node> vizinhos;
	
		// gets the maximum index node using alpha order (inverse of elimination order)
		mx = -1;
		int sizeNos = listaNos.size();
		for (int i = 0; i < sizeNos; i++) {
			auxNo = listaNos.get(i);
			ndx = alpha.indexOf(auxNo);
			if (mx < ndx) {
				mx = ndx;
				noMax = auxNo;
			}
		}
	
		// remove node from clique
		listaNos.remove(noMax);
		if (listaNos.isEmpty()) {
			return mx;
		}
	
		// Build list of neighbors of clique
		auxNo = listaNos.get(0);
		vizinhos = SetToolkit.clone(auxNo.getAdjacents());
		int sizeNos1 = listaNos.size();
		for (int i = 1; i < sizeNos1; i++) {
			auxNo = listaNos.get(i);
			auxList = SetToolkit.intersection(vizinhos, auxNo.getAdjacents());
			vizinhos.clear();
			vizinhos = auxList;
		}
		vizinhos.remove(noMax);
	
		ndx = 0;
		int sizeVizinhos = vizinhos.size();
		for (int i = 0; i < sizeVizinhos; i++) {
			auxNo = vizinhos.get(i);
			if (listaNos.contains(auxNo) || (alpha.indexOf(auxNo) > mx)) {
				continue;
			}
			ndx = mx;
			break;
		}
	
		return ndx;
	}

	/**
	 * Sub-routine for {@link ProbabilisticNetwork#triangula()}.
	 * It eliminates the nodes in the graph by using minimum weight heuristics.
	 * First, it eliminates nodes whose adjacent nodes are pairwise connected.
	 * After that, if there are more nodes in the graph, it eliminates them using the
	 * minimum weight heuristic.
	 *
	 * @param  auxNos  collection of nodes.
	 * @deprecated use {@link JunctionTreeAlgorithm#minimumWeightElimination(List, ProbabilisticNetwork)}
	 */
	protected boolean minimumWeightElimination(ArrayList<Node> auxNos) {
		boolean algum;
		
		algum = true;
		while (algum) {
			algum = false;
	
			for (int i = auxNos.size() - 1; i >= 0; i--) {
				Node auxNo = auxNos.get(i);
	
				if (cordas(auxNo)) {
					//N�ｽo tem cordas necess�ｽrias:teste pr�ｽximo.
					continue;
				}
	
				for (int j = auxNo.getAdjacents().size() - 1; j >= 0; j--) {
					Node v = auxNo.getAdjacents().get(j);
					//boolean removed = v.getAdjacents().remove(auxNo);				
					//assert removed;
					v.getAdjacents().remove(auxNo);
				}
				auxNos.remove(auxNo);
				algum = true;
				nodeEliminationOrder.add(auxNo);
				if (createLog) {
					logManager.append(
						"\t" + nodeEliminationOrder.size() + " " + auxNo.getName() + "\n");
				}
			}
		}
	
		if (auxNos.size() > 0) {
			Node auxNo = weight(auxNos); //auxNo: clique de peso m�ｽnimo.
			nodeEliminationOrder.add(auxNo);
			if (createLog) {
				logManager.append(
					"\t" + nodeEliminationOrder.size() + " " + auxNo.getName() + "\n");
			}
			elimine(auxNo, auxNos); //Elimine no e reduza grafo.
			return true;
		}
		
		return false;
	}

	/**
	 *  SUB-FUN�ｽ�ｽO do procedimento triangula que elimina n�ｽ e reduz o grafo. Inclui
	 *  cordas necess�ｽrias para eliminar n�ｽ. Retira-o e aos adjacentes.
	 *
	 *@param  no      n�ｽ a ser eliminado
	 *@param  auxNos  lista de n�ｽs
	 */
	private void elimine(Node no, ArrayList<Node> auxNos) {	
		for (int i = no.getAdjacents().size()-1; i > 0; i--) {
			Node auxNo1 = no.getAdjacents().get(i);
	
			for (int j = i - 1; j >= 0; j--) {
				Node auxNo2 = no.getAdjacents().get(j);
				if (! auxNo2.getAdjacents().contains(auxNo1)) {
					Edge auxArco = new Edge(auxNo1, auxNo2);
					if (createLog) {
						logManager.append(
							auxNo1.getName()
								+ resource.getString("linkedName")
								+ auxNo2.getName()
								+ "\n");
					}
					arcosMarkov.add(auxArco);
					auxNo1.getAdjacents().add(auxNo2);
					auxNo2.getAdjacents().add(auxNo1);			
					
					Debug.println(getClass(),""+auxArco);
				}
			}
		}
	
		for (int i = no.getAdjacents().size() - 1; i >= 0; i--) {
			Node auxNo1 = no.getAdjacents().get(i);
			//boolean removed = auxNo1.getAdjacents().remove(no);
			//assert removed;
			auxNo1.getAdjacents().remove(no);
		}
		auxNos.remove(no);
	}

	/**
	 *  SUB-FUN�ｽ�ｽO do m�ｽtodo pesoMinimo que utiliza a her�ｽstica do peso m�ｽnimo.
	 *
	 * @param  auxNos  n�ｽs.
	 * @return         n�ｽ cujo conjunto formado por adjacentes possui peso m�ｽnimo.
	 */
	private Node weight(ArrayList<Node> auxNos) {
		Node v;
		Node auxNo;
		double p;
	
		Node noMin = null;
		double pmin = Double.MAX_VALUE;

		for (int i = auxNos.size()-1; i >= 0; i--) {
			auxNo = auxNos.get(i);
			p = Math.log(auxNo.getStatesSize());
	
			for (int j = auxNo.getAdjacents().size()-1; j >= 0; j--) {
				v = auxNo.getAdjacents().get(j);
				p += Math.log(v.getStatesSize());
			}
			if (p < pmin) {
				pmin = p;
				noMin = auxNo;
			}
		}
		
//		assert noMin != null;
		return noMin;
	}

	/**
	 *  SUB-FUN�ｽ�ｽO do m�ｽtodo triangula.
	 *
	 *@param  no  n�ｽ.
	 *@return     true - caso haja necessidade de inserir corda para poder eliminar
	 *      o n�ｽ. false - caso contr�ｽrio.
	 */
	private boolean cordas(Node no) {
		if (no.getAdjacents().size() < 2) {
			return false;
		}
	
		for (int i = no.getAdjacents().size()-1; i > 0; i--) {
			Node auxNo1 = no.getAdjacents().get(i);
	
			for (int j = i - 1; j >=0; j--) {
				Node auxNo2 = no.getAdjacents().get(j);
				if (! auxNo2.getAdjacents().contains(auxNo1)) {
					return true;
				}
			}
		}
		return false;
	}
	
	
	/**
	 * Verifies integrity as a coherent directed acyclic graph.
	 * The output specifies what kinds of errors were detected, if any.
	 * TODO stop using exception-driven code (exceptions should not be used as test conditions)
	 */
	protected void verifyConsistency() throws Exception {
		verifyConsistency(true);
	}

	/**
	 * @param isOrderNeeded false to leave the order of the decisions to {@link JunctionTreeAlgorithm#run()}, which also accepts
	 *        decisions without an order where it makes no difference (#4120)
	 * @see #verifyConsistency()
	 */
	void verifyConsistency(boolean isOrderNeeded) throws Exception {
		if (nodeList.size() != 0) {
			
			nodeIndexes.clear();
			for (int i = nodeList.size()-1; i>=0; i--) {
				nodeIndexes.put(nodeList.get(i).getName(), new Integer(i));				
			}
			
			boolean hasError = false;
			
			Exception firstException = null;

			StringBuffer sb = new StringBuffer();

			try {
				verifyUtility();
			} catch (Exception e) {
				hasError = true;
				sb.append(e.getMessage());
				if (firstException == null) {
					firstException = e;
				}
			}
			try {
				verifyCycles();
			} catch (Exception e) {
				hasError = true;
				sb.append('\n' + e.getMessage());
				if (firstException == null) {
					firstException = e;
				}
			}
			// disconnected networks should be OK now if we are using instances of JunctionTreeAlgorithm (because it normalizes each disconnected clique after propagation)
//			try {
//				verifyConectivity();
//			} catch (Exception e) {
//				erro = true;
//				sb.append('\n' + e.getMessage());
//			}
			try {
				verifyPotentialTables();
			} catch (Exception e) {
				hasError = true;
				sb.append('\n' + e.getMessage());
				if (firstException == null) {
					firstException = e;
				}
			}
			try {
				if (isOrderNeeded) {
					sortDecisions();
				}
			} catch (Exception e) {
				hasError = true;
				sb.append('\n' + e.getMessage());
				if (firstException == null) {
					firstException = e;
				}
			}

			if (hasError) {
				throw new Exception(sb.toString(),firstException);
			}
		}
	}

	/**
	 * @return the hierarchy of folders of the description nodes, as shown in the hierarchy pane
	 * and stored in .net and XMLBIF files. Never null. Changes made to it are kept (and saved);
	 * call {@link NodeHierarchy#fireChanged()} after changing its entries directly.
	 * @see #setNodeHierarchy(NodeHierarchy)
	 */
	public NodeHierarchy getNodeHierarchy() {
		return nodeHierarchy;
	}

	/**
	 * Replaces the hierarchy of folders of the description nodes.
	 * @param nodeHierarchy : the new hierarchy. Null means a new empty hierarchy.
	 * @see #getNodeHierarchy()
	 */
	public void setNodeHierarchy(NodeHierarchy nodeHierarchy) {
		this.nodeHierarchy = (nodeHierarchy == null) ? new NodeHierarchy() : nodeHierarchy;
		// a view created by getHierarchicTree() showed the old hierarchy
		this.hierarchicTree = null;
	}

	/**
	 * Links the entries of {@link #getNodeHierarchy()} to the description nodes, and adds the
	 * description nodes that are not in the hierarchy at its top level.
	 * @see NodeHierarchy#attachNodes(java.util.Collection)
	 */
	public void updateNodeHierarchy() {
		nodeHierarchy.attachNodes(getDescriptionNodes());
	}

	/**
	 * Returns a Swing view ({@link javax.swing.JTree}) of {@link #getNodeHierarchy()}.
	 * <br/><br/>
	 * Before #66 this tree was the hierarchy itself, created with every network.
	 * It is now created the first time this method is called, through
	 * {@link HierarchicTree#createView(NodeHierarchy)} (the GUI side), and
	 * is refreshed from the hierarchy when it changed since the previous call. Edits made to the
	 * returned tree's model are written back to {@link #getNodeHierarchy()}.
	 * <br/>
	 * Calling this method loads Swing, and the returned tree belongs to the network: if a plug-in
	 * puts it in a window, the network keeps that window in memory (#53). Build a separate view
	 * with {@link HierarchicTree#createView(NodeHierarchy)} instead.
	 * @deprecated use {@link #getNodeHierarchy()}. Kept for one release for plug-ins (#66).
	 */
	@Deprecated
	public HierarchicTree getHierarchicTree() {
		if (hierarchicTree == null) {
			hierarchicTree = HierarchicTree.createView(nodeHierarchy);
		} else {
			hierarchicTree.refreshFromNodeHierarchy();
		}
		return hierarchicTree;
	}

	/**
	 * Replaces the hierarchy with the content of the given Swing tree (see
	 * {@link HierarchicTree#bindToCopyOfContent()}). Later edits made to the tree's model
	 * are written to the new hierarchy, and {@link #getHierarchicTree()} returns this tree.
	 * @param hierarchicTree : the tree. Null means an empty hierarchy.
	 * @deprecated use {@link #setNodeHierarchy(NodeHierarchy)}. Kept for one release for plug-ins (#66).
	 */
	@Deprecated
	public void setHierarchicTree(HierarchicTree hierarchicTree) {
		if (hierarchicTree == null) {
			setNodeHierarchy(null);
			return;
		}
		setNodeHierarchy(hierarchicTree.bindToCopyOfContent());
		this.hierarchicTree = hierarchicTree;
	}

	public void setRadius(double radius) {
		this.radius = radius;
	}

	public double getRadius() {
		return radius;
	}

	/**
	 * @return the width of the nodes, the first number of node_size in .net files (the second
	 * number, the height, is twice {@link #getRadius()}). If no width was set, returns
	 * twice {@link #getRadius()}, so that the nodes are square (#159).
	 * @see #setNodeSizeWidth(double)
	 */
	public double getNodeSizeWidth() {
		if (nodeSizeWidth < 0) {
			return radius * 2;
		}
		return nodeSizeWidth;
	}

	/**
	 * @param nodeSizeWidth : the width of the nodes, the first number of node_size in .net
	 * files. A negative number means unknown: {@link #getNodeSizeWidth()} then returns twice
	 * {@link #getRadius()}.
	 * @see #getNodeSizeWidth()
	 */
	public void setNodeSizeWidth(double nodeSizeWidth) {
		this.nodeSizeWidth = nodeSizeWidth;
	}

	/**
	 * Sub-method of {@link #verifyConsistency()}.
	 * This method verifies consistency of conditional probabilistic tables.
	 * @deprecated use {@link JunctionTreeAlgorithm#verifyPotentialTables(unbbayes.prs.Graph)} instead
	 */
	protected void verifyPotentialTables() throws Exception {
		ProbabilisticTable auxTabPot;
		int c;
		Node auxNo;
		ProbabilisticNode auxVP;
	
		int sizeNos = nodeList.size();
		for (c = 0; c < sizeNos; c++) {
			auxNo = nodeList.get(c);
			if (auxNo.getType() == Node.PROBABILISTIC_NODE_TYPE) {
				auxVP = (ProbabilisticNode) auxNo;
				auxTabPot = (ProbabilisticTable) auxVP.getProbabilityFunction();
				auxTabPot.verifyConsistency();
			}
		}
	}
	
	/**
	 * Sub method of {@link #verifyConsistency()}.
	 * This method asserts no utility nodes have children.
	 * @deprecated use {@link JunctionTreeAlgorithm#verifyUtility(ProbabilisticNetwork)} instead
	 */
	protected void verifyUtility() throws Exception {
		Node aux;
	
		int sizeNos = nodeList.size();
		for (int i = 0; i < sizeNos; i++) {
			aux = (Node) nodeList.get(i);
			if (aux.getType() == Node.UTILITY_NODE_TYPE
				&& aux.getChildren().size() != 0) {
				throw new Exception(
					resource.getString("variableName")
						+ aux
						+ resource.getString("hasChildName"));
			}
		}
	}

	/**
	 * Sub method of {@link #verifyConsistency()}.
	 * This method checks if decision nodes follow a linear (total) order.
	 * That is, if there is a directed path through decision nodes.
	 */
	public void sortDecisions() throws Exception {
		clearAdjacents();
		decisionNodes = new ArrayList<Node>();
		int sizeNos = nodeList.size();
		for (int i = 0; i < sizeNos; i++) {
			if (nodeList.get(i).getType() == Node.DECISION_NODE_TYPE) {
				decisionNodes.add(nodeList.get(i));
			}
		}
	
		ArrayList<Node> fila = new ArrayList<Node>();
		fila.ensureCapacity(nodeList.size()); 
		Node aux, aux2, aux3;
	
		int sizeDecisao = decisionNodes.size();
		for (int i = 0; i < sizeDecisao; i++) {
			boolean visitados[] = new boolean[nodeList.size()];
			aux = (Node) decisionNodes.get(i);
			fila.clear();
			fila.add(aux);
	
			while (fila.size() != 0) {
				aux2 = fila.remove(0);
				visitados[nodeList.indexOf(aux2)] = true;
	
				int sizeFilhos = aux2.getChildren().size();
				for (int k = 0; k < sizeFilhos; k++) {
					aux3 = (Node) aux2.getChildren().get(k);
					if (!visitados[nodeList.indexOf(aux3)]) {
						if (aux3.getType() == Node.DECISION_NODE_TYPE
							&& !aux.getAdjacents().contains(aux3)) {
							aux.getAdjacents().add(aux3);
						}
						fila.add(aux3);
					}
				}
			}
		}
	
		boolean haTroca = true;
		while (haTroca) {
			haTroca = false;
			for (int i = 0; i < decisionNodes.size() - 1; i++) {
				Node node1 = decisionNodes.get(i);
				Node node2 = decisionNodes.get(i + 1);
				if (node1.getAdjacents().size()
					< node2.getAdjacents().size()) {
					decisionNodes.set(i + 1, node1);
					decisionNodes.set(i, node2);
					haTroca = true;
				}
			}
		}
	
//		int sizeDecisao1 = decisionNodes.size();
//		for (int i = 0; i < sizeDecisao1; i++) {
//			System.out.print(decisionNodes.get(i) + " ");
//		}
//		System.out.println();
	
		for (int i = 0; i < decisionNodes.size(); i++) {
			aux = decisionNodes.get(i);
			//            System.out.print(aux.getAdjacents().size() + " ");
			if (aux.getAdjacents().size() != decisionNodes.size() - i - 1) {
				throw new Exception(
					resource.getString("DecisionOrderException"));
			}
		}
	
		clearAdjacents();
	}

	/**
	 * Return a copy of the nodes (without utility nodes).
	 *
	 * @return A copy of the nodes (without utility nodes).
	 */
	public ArrayList<Node> getNodesCopy() {
		if (copiaNos == null) {
			copiaNos = (ArrayList<Node>)nodeList.clone();
		}
		return copiaNos;
	}
	
	/**
	 * @return true if an algorithm added the node to this network for likelihood evidence: it leaves with the evidence, and it
	 * isn't part of the network that the user made (#3972). False for every node of a network that has no such nodes
	 */
	public boolean isEvidenceNode(INode node) {
		return false;
	}

	/**
	 * The nodes without those that likelihood evidence added. This is what a file keeps (#3972).
	 * @return a new list, in the order of {@link #getNodes()}
	 * @see #isEvidenceNode(INode)
	 */
	public List<Node> getOwnNodes() {
		List<Node> own = new ArrayList<Node>(getNodes());
		own.removeIf(this::isEvidenceNode);
		return own;
	}

	/**
	 * Reset the copy of the nodes. It is usually due to changes 
	 * in the network.
	 */
	public void resetNodesCopy() {
		copiaNos = (ArrayList<Node>)nodeList.clone();
	}

	public String getLog() {
		return logManager.getLog();
	}

	/**
	 * Gets the createLog.
	 * @return Returns a boolean
	 */
	public boolean isCreateLog() {
		return createLog;
	}

	/**
	 * Delegates to {@link #updateEvidences(Clique)} passing null as its argument.
	 *  @throws Exception : the message will contain any consistency error.
	 *  @deprecated use {@link unbbayes.util.extension.bn.inference.IInferenceAlgorithm#propagate()} instead
	 */
	public void updateEvidences() throws Exception {
		this.updateEvidences(null, true);
	}
	
	/**
	 * Calls the junction tree method in order to update evidences.
	 * @param rootClique : only this clique and all its descendants will be updated.
	 * This is particularly useful if only 1 clique has evidences and there are disconnected
	 * sub-networks (in such case, if we pass the root clique of the disconnected sub-network,
	 * then other disconnected portions will not be considered during the propagation, and the scope
	 * will be limited - thus, the propagation may take less time).
	 * If null, then it is equivalent to passing the top root clique as this argument.
	 * @param isToUpdateMarginals : if true, {@link #updateMarginals()} will be called at the end of this method.
	 * Use this feature in order to avoid marginal updating when several propagations are expected to be executed in a sequence, and
	 * the marginals are not required to be updated at each propagation (so that we won't run the marginal updating several times
	 * unnecessarily).
	 *  @throws Exception : the message will contain any consistency error.
	 *  @see IJunctionTree#consistency()
	 *  @see IJunctionTree#consistency(Clique)
	 *  @deprecated use {@link unbbayes.util.extension.bn.inference.IInferenceAlgorithm#propagate()} instead
	 */
	public void updateEvidences(Clique rootClique, boolean isToUpdateMarginals) throws Exception {
			
		// TODO search for evidences only in nodes reachable from rootClique
		JunctionTree tree = junctionTree instanceof JunctionTree ? (JunctionTree) junctionTree : null;
		if (tree != null) {
			tree.startPropagation();
		}
		int numEvidences = 0;	// how many nodes with evidences
		int sizeNos = this.getNodesCopy().size();
		for (int c = 0; c < sizeNos; c++) {
			TreeVariable node = (TreeVariable) copiaNos.get(c);
			if (node.hasEvidence()) {
				if (tree != null && node.getVectorFinding() != null) {
					tree.checkFinding(node.getCliqueForEvidence(), node.getVectorFinding());
				}
				node.updateEvidences();
				numEvidences++;
			}
			// TODO it is possible to check which cliques needs update at this point, so we can limit the scope further
		}

//		if (numEvidences < 1) {
//			try {
//				Debug.println(getClass(), "There is no evidence to propagate in network " + this + " for root clique " + rootClique);
//			} catch (Throwable t) {
//				t.printStackTrace();
//			}
//			return;
//		}
		
		try {
			if (rootClique != null) {
				// if there is more than 1 node with evidence, then we must consider that they may be in disconnected sub-trees of the junction tree, 
				// so need to continue even after we find empty separators
				junctionTree.consistency(rootClique,numEvidences>1);
			} else {
				junctionTree.consistency();
			}
			if (tree != null) {
				tree.finishPropagation(this, false);
			}
		} catch (Exception e) {
			if (tree != null && tree.finishPropagation(this, true)) {
				// repeated with logarithms: there is an answer after all. Write it down, or a bug would never be seen
				Debug.println(getClass(), "The propagation in float failed; repeated with logarithms", e);
				if (isToUpdateMarginals) {
					updateMarginals();
				}
				resetLikelihoods();
				return;
			}
			try {
				initialize();
			} catch (Exception e2) {
				// added this catch, because if an exception is thrown at initialize(), 
				// the exception e will be lost.
				Debug.println(getClass(), "Error during initialization", e2);
			}
			throw e;
		}
		if (isToUpdateMarginals) {
			updateMarginals();
		}
		resetLikelihoods();
	}
	
	/**
	 * Initialize the believes of a junction tree.
	 * @deprecated use {@link unbbayes.util.extension.bn.inference.IInferenceAlgorithm#run()}
	 * and/or {@link unbbayes.util.extension.bn.inference.IInferenceAlgorithm#reset()} instead
	 */
	public void initialize() throws Exception {
		resetEvidences();
		junctionTree.initBeliefs();
		if (firstInitialization) {
			updateMarginals();
			copyMarginal();
			firstInitialization = false;
		} else {
			restoreMarginais();
		}
	}

	/**
	 * To call at the end of each compilation that worked: the probabilities that the nodes have now, without findings, are the
	 * ones to go back to. The network used to keep only those of its first compilation, so after another one a reset, or
	 * findings that can't all be true, showed the numbers of the old tables (#3365).
	 * <p>
	 * After a compilation that failed, the copy of the last one that worked still counts, so don't call it then.
	 */
	void keepProbabilitiesWithoutFindings() {
		for (Node node : getNodesCopy()) {
			if (node instanceof TreeVariable) {
				((TreeVariable) node).copyMarginal();
			}
		}
		// the next initialize() makes the copy again from the new junction tree, as after the first compilation
		setFirstInitialization(true);
	}

	protected void copyMarginal() {
		for (int i = 0; i < copiaNos.size(); i++) {
			TreeVariable node = (TreeVariable) copiaNos.get(i);
			node.copyMarginal();
		}
	}

	protected void restoreMarginais() {
		for (int i = 0; i < copiaNos.size(); i++) {
			TreeVariable node = (TreeVariable) copiaNos.get(i);
			node.restoreMarginal();
		}
	}

	/**
	 * Sets the firstInitialization.
	 * @param firstInitialization The firstInitialization to set
	 */
	public void setFirstInitialization(boolean firstInitialization) {
		this.firstInitialization = firstInitialization;
	}

	/**
	 * @return the total estimated probability of the related
	 * junction tree (PET stands for "Probabilidade Estimada Total", which means
	 *  total estimated probability)
	 */
	public float PET() {
		return junctionTree.getN();
	}


	/**
	 * @return the junctionTree
	 */
	public IJunctionTree getJunctionTree() {
		return junctionTree;
	}


	/**
	 * @param junctionTree the junctionTree to set
	 */
	public  void setJunctionTree(IJunctionTree junctionTree) {
		this.junctionTree = junctionTree;
	}


	/**
	 * @return the logManager
	 */
	public NetworkCompilationLogManager getLogManager() {
		return logManager;
	}


	/**
	 * @param logManager the logManager to set
	 */
	public void setLogManager(NetworkCompilationLogManager logManager) {
		this.logManager = logManager;
	}


	/**
	 * @return the nodeEliminationOrder
	 * @deprecated do not use attributes like this to keep track of nodes eliminated in triangulation process of junction tree compilation.
	 */
	public ArrayList<Node> getNodeEliminationOrder() {
		return nodeEliminationOrder;
	}


	/**
	 * @param nodeEliminationOrder the nodeEliminationOrder to set
	 * @deprecated do not use attributes like this to keep track of nodes eliminated in triangulation process of junction tree compilation.
	 */
	public void setNodeEliminationOrder(ArrayList<Node> nodeEliminationOrder) {
		this.nodeEliminationOrder = nodeEliminationOrder;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Network#clear()
	 */
	public void clear() {
		super.clear();
		if (this.copiaNos != null) {
			this.copiaNos.clear();
		}
		this.setJunctionTree(null);
	}


	/**
	 * @return the markovArcsToBeForced : arcs (undirected) in this collection will be enforced to exist in {@link #moralize()}
	 */
	public Collection<Edge> getMarkovArcsToBeForced() {
		return markovArcsToBeForced;
	}


	/**
	 * @param markovArcsToBeForced : arcs (undirected) in this collection will be enforced to exist in {@link #moralize()}
	 */
	public void setMarkovArcsToBeForced(Collection<Edge> markovArcsToBeForced) {
		this.markovArcsToBeForced = markovArcsToBeForced;
	}


	/**
	 * @return the arcs generated when inserting non-directed arcs to this net
	 * @see #moralize()
	 */
	public List<Edge> getMarkovArcs() {
		return this.arcosMarkov;
	}


	/**
	 * @param markovArcs : the arcs generated when inserting non-directed arcs to this net
	 * @see #moralize()
	 */
	public void setMarkovArcs(List<Edge> markovArcs) {
		this.arcosMarkov = markovArcs;
	}


	/**
	 * @return the copy of arcs generated in {@link #moralize()}
	 */
	public List<Edge> getEdgesCopy() {
		return this.copiaArcos;
	}


	/**
	 * @param edgesCopy : the copy of arcs generated in {@link #moralize()}
	 */
	public void setEdgesCopy(List<Edge> edgesCopy) {
		this.copiaArcos = edgesCopy;
	}
	
	
}

