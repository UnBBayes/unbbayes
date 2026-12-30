package unbbayes.prs.msbn;

import unbbayes.prs.SameName;
import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.Clique;
import unbbayes.prs.bn.IJunctionTree;
import unbbayes.prs.bn.ImpossibleEvidenceException;
import unbbayes.prs.bn.JunctionTree;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.SingleEntityNetwork;
import unbbayes.prs.bn.TreeVariable;
import unbbayes.util.Debug;
import unbbayes.util.SetToolkit;

/**
 * SubNetwork of a multi-sectioned network.
 * @author Michael S. Onishi
 */
public class SubNetwork extends ProbabilisticNetwork {

	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
	private char[] visited;

	/** Calculates this section together with the others; null if it wasn't compiled in an MSBN. */
	private transient SectionFindings findings;

	/** The tree of that compilation: with another one, this network was compiled on its own since. */
	private transient IJunctionTree treeOfFindings;
	
	/**
	 * Child subnetworks. 
	 */
	protected List<SubNetwork> adjacents;
	
	/**
	 * Parent subnetwork.
	 */
	protected SubNetwork parent;
	
	/**
	 * Creates a new subnetwork with the specified id.
	 * @param id	The subnetwork's id.		
	 * @see unbbayes.prs.bn.SingleEntityNetwork#Network(String)
	 */
	public SubNetwork(String id) {
		super(id);
		adjacents = new ArrayList<SubNetwork>();		
	}
	
	/**
	 * Returns the number of adjacents.
	 * @return the number of adjacents.
	 */
	public int getAdjacentsSize() {
		return adjacents.size();		
	}
	
	/**
	 * Returns the adjacent subnetwork in the specified index.
	 * @param index		the index of the adjacent subnetwork.
	 * @return SubNetwork	the adjacent subnetwork in the specified index.
	 */
	public SubNetwork getAdjacentAt(int index) {
		return (SubNetwork) adjacents.get(index);		
	}
	
	/**
	 * Adds the specified subnetwork in the adjacents list.
	 * @param net	
	 */
	public void addAdjacent(SubNetwork net) {
		adjacents.add(net);			
	}
	
	/**
	 * Sets the parent of this subnetwork
	 * @param the parent of this subnetwork
	 */
	public void setParent(SubNetwork parent) {
		this.parent = parent;		
	}
	
	/**
	 *	Local version of the moralize method.
	 */
	protected void localMoralize() {
		super.moralize();				
	}
	
	/**
	 * Compiles this subnetwork in a junction tree structure.
	 * @throws Exception	If a junction tree cannot be constructed.
	 */
	protected void compileJunctionTree() throws Exception {
		super.compileJT(new JunctionTree());
	}
	
	/**
	 * Returns the junctiontree.
	 * @return the junctiontree.
	 */
	public IJunctionTree getJunctionTree() {
		return junctionTree;
	}
	
	protected void initTriangulation() {
		copiaNos = SetToolkit.clone(nodeList);
		nodeEliminationOrder = new ArrayList<Node>();
		nodeEliminationOrder.ensureCapacity(copiaNos.size()); 
	}

	/**
	 * Verify the local consistency.
	 * @see unbbayes.prs.bn.SingleEntityNetwork#verifyConsistency()
	 */
	protected void verifyConsistency() throws Exception {
		super.verifyConsistency();		
	}
	
	/**
	 * Makes the path from this subnetwork to the specified subnetwork
	 * @param net		The final subnetwork of the path to create.
	 * @return List	The path from this subnetwork to the specified subnetwork
	 */
	protected List makePath(SubNetwork net) {
		List<SubNetwork> path = new ArrayList<SubNetwork>();
		makePath(net, path);
		return path;			
	}
	
	private boolean makePath(SubNetwork net, List<SubNetwork> path) {
		if (path.contains(this)) {
			return false;
		}
		
		path.add(this);
		
		if (this.equals(net)) {
			return true;
		}
		
		for (int i = adjacents.size()-1; i>=0; i--) {
			SubNetwork netAux = (SubNetwork) adjacents.get(i);
			if (netAux.makePath(net, path)) {
				return true;				
			}			
		}
		
		if (parent.makePath(net, path)) {
			return true;			
		}	
		
		path.remove(this);
		return false;
	}
	
	/**
	 * Minimum weight triangulation.
	 * First, the not d-sepnodes are eliminated, and after, the d-sepnodes. 
	 *
	 * @param adj		  Adjacent subnetwork to make the d-sepnodes list and eliminate in the correct order.
	 * @return boolean   true if any edge was inserted, false otherwise.
	 */	
	protected boolean elimine(SubNetwork adj) {
		System.out.println("Elimine");
		
		nodeEliminationOrder.clear();
		ArrayList<Node> inter = SetToolkit.intersection(copiaNos, adj.copiaNos);				
		ArrayList<Node> auxNos = SetToolkit.clone(copiaNos);
		
		int sizeAnt = auxNos.size();
				
		SameName.removeAll(auxNos, inter);
		
//		assert inter.size() + auxNos.size() == sizeAnt;
		
		boolean inseriu = false;
		while (minimumWeightElimination(auxNos)) {
			inseriu = true;
		}
		
		while (minimumWeightElimination(inter)) {
			inseriu = true;			
		}
		
		makeAdjacents();
		
		return inseriu;
	}
	
	/**
	 * Depth-first eliminate
	 * @param caller
	 */
	protected void elimineProfundidade(SubNetwork caller) {
		System.out.println("Elimine profundidade");
		
		for (int i = adjacents.size()-1; i >= 0; i--) {
			SubNetwork ai = (SubNetwork) adjacents.get(i);			
			if (elimine(ai)) {
				updateArcsAux(ai);
			}
			ai.elimineProfundidade(this);
		}
		
		if (caller != null) {			
			if (elimine(caller)) {				
				updateArcsAux(caller);
			}
		} else if (adjacents.isEmpty()) {
			elimineAll();
		}
	}

	/** The only section of its network has no neighbor to eliminate for (#201). */
	private void elimineAll() {
		nodeEliminationOrder.clear();
		ArrayList<Node> all = SetToolkit.clone(copiaNos);
		while (minimumWeightElimination(all)) {
			// it inserted arcs, and nodes are left
		}
		makeAdjacents();
	}

	/** @return how many arcs moralization and triangulation have added */
	int getAddedArcsSize() {
		return arcosMarkov.size();
	}
	
	/**
	 * Distribute the edges inserted in this subnetwork to the adjacents.
	 */
	protected void distributeArcs() {
		System.out.println("DistributeArcs");
		
		for (int i = adjacents.size()-1; i>=0; i--) {
			SubNetwork net = (SubNetwork) adjacents.get(i);
			updateArcsBilateral(net);
			net.distributeArcs();
		}
	}
	
	/** Gives the other section each arc between two shared nodes that it doesn't have. */
	private void updateArcsAux(SubNetwork net) {
		ArrayList<Node> dsepset = SetToolkit.intersection(nodeList, net.nodeList);
		// Also the arcs that the user drew: the other section may not have them. Without them the two sections would split what
		// belongs together, and show different probabilities for the same node (#4406).
		ArrayList<Edge> arcs = new ArrayList<Edge>(arcosMarkov);
		arcs.addAll(getEdges());
		for (int i = arcs.size()-1; i>=0; i--) {
			Edge e = arcs.get(i);
			if (SameName.contains(dsepset, e.getOriginNode()) 
				&& SameName.contains(dsepset, e.getDestinationNode())) {
				
				Node a = net.getNode(e.getOriginNode().getName());
				Node b = net.getNode(e.getDestinationNode().getName()); 
				
//				assert(a != null && b != null);
				if (! SameName.contains(a.getAdjacents(), b) && ! SameName.contains(b.getAdjacents(), a)) {
					a.getAdjacents().add(b);
					b.getAdjacents().add(a);
					Edge newEdge = new Edge(a,b);
					net.arcosMarkov.add(newEdge);

					System.out.println(newEdge);
				}
			}
		}
	}
	
	private void updateArcsBilateral(SubNetwork net) {
		System.out.println("updateArcs");
		updateArcsAux(net);
		net.updateArcsAux(this);		
	}
	
	/**
	 * Initialize the visited array for the cycle detection.
	 */
	protected void initVisited() {
		visited = new char[nodeList.size()];	
	}
	
	/**
	 * Method used to verify cycles in the union graph of sub-networks.
	 * @throws Exception	If the union graph has cycle.
	 */
	protected void distributedCycle() throws Exception {
		for (int i = nodeList.size()-1; i>=0; i--) {
			dfsCycle(i, null);
		}
	}
	
	
	/**
     * Depth first search to verify cycle.
     */
    private void dfsCycle(int nodeIndex, Node caller) throws Exception {
    	if (visited[nodeIndex] != 0) {
    		if (visited[nodeIndex] == 1) {
    			// Back edge. Has cycle!
                throw new Exception("CicleNetException");
    		}
    		return;    		
    	}
    	
    	Node node = nodeList.get(nodeIndex);    	
    	visited[nodeIndex] = 1;
    	
    	for (int i = node.getChildren().size()-1; i >= 0; i--) {
    		int newIndex = getNodeIndex(node.getChildren().get(i).getName());
    		dfsCycle(newIndex, node);
    	}
    	
    	if (parent != null) {    		
	    	int index = parent.getNodeIndex(node.getName());
	    	if (index != -1) {
	    		Node next = parent.getNodeAt(index);
	    		if (caller == null || (caller != null && ! SameName.same(next, caller))) {
	    			parent.dfsCycle(index, node);
	    		}
	    	}
    	}
    	
    	for (int i = adjacents.size()-1; i>=0; i--) {
    		SubNetwork net = (SubNetwork) adjacents.get(i);
    		int index = net.getNodeIndex(node.getName());
    		if (index != -1) {
    			Node next = net.getNodeAt(index);
	    		if (caller == null || (caller != null && ! SameName.same(next, caller))) {
    				net.dfsCycle(index, node);
	    		}
    		}
    	}
    	
    	visited[nodeIndex] = 2;
    }
    
	void setFindings(SectionFindings findings) {
		this.findings = findings;
		this.treeOfFindings = findings == null ? null : junctionTree;
	}

	private boolean isPartOfMSBN() {
		return findings != null && treeOfFindings == junctionTree && !findings.isCalculating();
	}

	/**
	 * Calculates the findings of all sections of the MSBN, not only of this one (#4269).
	 * @throws unbbayes.prs.bn.ImpossibleEvidenceException if there is no answer for them. The findings stay, and the sections have
	 *         their probabilities without findings
	 */
	@Override
	public void updateEvidences(Clique rootClique, boolean isToUpdateMarginals) throws Exception {
		if (isPartOfMSBN()) {
			findings.calculate(this);
		} else {
			super.updateEvidences(rootClique, isToUpdateMarginals);
		}
	}

	/**
	 * Takes back the findings of this section, and those on its nodes in other sections. The findings on nodes that it doesn't have
	 * stay: {@link SingleAgentMSBN#clearFindings()} takes back all.
	 */
	@Override
	public void initialize() throws Exception {
		if (!isPartOfMSBN()) {
			super.initialize();
			return;
		}
		resetEvidences();
		try {
			findings.calculate(this);
		} catch (ImpossibleEvidenceException e) {
			// the other sections contradict each other: this one has its probabilities without findings, and the next calculation says so
			Debug.println(getClass(), "No answer for the findings of the other sections", e);
		}
	}

	/** Enters the findings of this section into its tables from the compilation, without the other sections. */
	void calculateAlone() throws Exception {
		junctionTree.initBeliefs();
		for (Node each : getNodes()) {
			TreeVariable node = (TreeVariable) each;
			if (!node.hasEvidence()) {
				continue;
			}
			// the calculation takes the finding from the probabilities that the node shows
			if (node.getVectorFinding() != null) {
				node.setMarginalProbabilities(node.getVectorFinding());
			} else {
				node.addFinding(node.getEvidence(), node.isNegativeFinding());
			}
		}
		// also without a finding: else the tree keeps the total of the last calculation, and a 0 would still give a message (#4287)
		super.updateEvidences(null, false);
	}

	/**
	 * @see unbbayes.prs.bn.SingleEntityNetwork#updateMarginais()
	 */
	protected void updateMarginais() {
		super.updateMarginais();
	}
	
	/*
	public void normalize() {
		for (int i = 0 ; i < junctionTree.getCliques().size(); i++) {
			Clique c1 = (Clique) junctionTree.getCliques().get(i);
			try {
				System.out.println(c1.normalize());
			} catch (Exception e) {
				e.printStackTrace();
			}
		}
	}
	*/
}