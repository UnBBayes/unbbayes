package unbbayes.prs;

import java.util.LinkedHashSet;
import java.util.LinkedHashMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.io.CountCompatibleNetIO;
import unbbayes.prs.Node.NodeNameChangedListener;
import unbbayes.prs.bn.IProbabilityFunction;
import unbbayes.prs.bn.IRandomVariable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.util.Debug;

public class Network implements Graph{
	
	private static final long serialVersionUID = -7765241655719967464L;

	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
  			unbbayes.prs.bn.resources.BnResources.class.getName(), Locale.getDefault(), Network.class.getClassLoader());

	private Map<String, Object> properties = new HashMap<String, Object>();
	
	protected String id;
	protected String name;
	
	/**
	 *  List of nodes that this network has.
	 */
	protected ArrayList<Node> nodeList;
	/**
	 *  List of edges that this network has.
	 */
	protected List<Edge> edgeList;
	
	protected Map<String,Integer> nodeIndexes;
	
	protected NodeNameChangedListener nodeNameChangedListener;
	
	private String label = null;

	private boolean clearPropertiesOnStructureChange = false;

	private boolean isClearCountTablePropertiesOnStructureChange = true;

	protected Network() {
		nodeList = new ArrayList<>();
		edgeList = new ArrayList<>();
		// ConcurrentHashMap might be better for thread safety, although slower
		nodeIndexes = new LinkedHashMap<>();

		// Event responsible for updating the index
		// for the node that just changed its name.
		nodeNameChangedListener = event -> {
			// TODO do not allow names to be changed to existing node name
//    		if (nodeIndexes.containsKey(event.getNewName())) {
//    			throw new IllegalArgumentException(resource.getString("duplicateNodeName")+": " + event.getNewName());
//    		}
			Integer index = nodeIndexes.get(event.getOldName());

			if (index != null) {
				synchronized (nodeIndexes) {
					nodeIndexes.remove(event.getOldName());
					nodeIndexes.put(event.getNewName(), index);
				}
			}
		};
	}
	
	public Network(String name) {
		this();
		this.id = this.name = name;
	}

	/**
	 *@return    the list of all edges. Caution: a modification in this list
	 * WILL affect the original network.
	 */
	public List<Edge> getEdges() {
	    return this.edgeList;
	}

	/**
	 *@return  all nodes in the graph.
	 */
	public ArrayList<Node> getNodes() {
	    return this.nodeList;
	}

	/**
	 * This is equivalent to calling {@link #getNodes()}
	 * and then {@link ArrayList#size()}
	 *@return    how many nodes this network contains.
	 */
	public int getNodeCount() {
		return nodeList==null?0:nodeList.size();
	}

	/**
	 * Returns a node in this network given an index.
	 * @param  index : the index of the node to retrieve
	 * @return	equivalent to calling {@link #getNodes()}
	 * and then {@link ArrayList#get(int)}.
	 */
	public Node getNodeAt(int index) {
	    return nodeList.get(index);
	}

	/**
	 *  Returns the node that has the given name.
	 *
	 *@param  name  node name.
	 *@return the node that has the given name.
	 */
	public Node getNode(String name) {
		int index = getNodeIndex(name);
		if (index == -1) return null;
		return nodeList.get(index);
	}

	/**
	 * Return the index for the node with the given name.
	 * @return the index for the node with the given name.
	 * it will return a negative value if it was not found.
	 */
	public int getNodeIndex(String name) {
		Integer index = nodeIndexes.get(name);
		if (index == null) {
			return -1;    		
		}
		return index.intValue();
	}

	/**
	 *  Remove the edge.
	 *
	 *@param  edge  the edge to be removed.
	 */
	public void removeEdge(Edge edge) {
		edge.getOriginNode().removeChild(edge.getDestinationNode());
		edge.getDestinationNode().removeParent(edge.getOriginNode());
		removeArc(edge);

		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on removeArc().", e);
		}
	}

	/**
	 *  Add the node.
	 *
	 *@param  node  node to be added.
	 */
	public void addNode(Node node) {
		// basic assertions
		if (node.getName() == null || node.getName().trim().isEmpty()) {
			throw new IllegalArgumentException(
					resource.getString("mandatoryNodeName") + ": "
							+ node.getName());
		}
		if (nodeIndexes.containsKey(node.getName())) {
			throw new IllegalArgumentException(
					resource.getString("duplicateNodeName") + ": "
							+ node.getName());
		}
		nodeList.add(node);
		// Set its index and add the listener to make sure it is always updated.
		nodeIndexes.put(node.getName(), Integer.valueOf(nodeList.size() - 1));
		node.addNodeNameChangedListener(nodeNameChangedListener);

		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on addNode().",
					e);
		}
	}

	/**
	 *  Adds an edge into the net.
	 *  
	 *  - The table of the destination node will be updated with the new Variable
	 *
	 * @param  edge  An edge to be inserted.
	 * @throws InvalidParentException 
	 */
	public void addEdge(Edge edge) throws InvalidParentException {
		if (this.getEdges().contains(edge)) { // TODO use hasEdge
			// avoid duplicate edges
			Debug.println(this.getClass(),
					"Attempt to insert duplicate edge: " + edge.getOriginNode()
							+ " -> " + edge.getDestinationNode());
			return;
		}
		edge.getOriginNode().addChild(edge.getDestinationNode());
		edge.getDestinationNode().addParent(edge.getOriginNode());
		edgeList.add(edge);
		if (edge.getDestinationNode() instanceof IRandomVariable) {
			IRandomVariable v2 = (IRandomVariable) edge.getDestinationNode();
			IProbabilityFunction auxTab = v2.getProbabilityFunction();
			auxTab.addVariable(edge.getOriginNode());
		}

		// clear count tables if property is set
		try {
			if (isClearCountTablePropertiesOnStructureChange()) {
				// remove the count table of destination node, if present
				removeProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
						+ edge.getDestinationNode().getName());
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear the count table properties on addEdge(). New edge was: "
							+ edge,
					e);
		}
		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on addEdge().",
					e);
		}
	}

	/**
	 *  Remove node.
	 *
	 *@param  element  node to be removed; if it is of another network, the node with its name goes.
	 */
	public void removeNode(Node element) {
		int c;
		Node node;
		Edge edge;
		Node own = SameName.find(nodeList, element);
		if (own != null) {
			element = own;	// its parents, children and edges are those of this network
		}

		Integer index = nodeIndexes.get(element.getName());
		if (index != null && index.intValue() >= 0) {
			nodeList.remove(index.intValue());
			// nodeIndexes.remove(elemento.getName());
			nodeIndexes.clear();
			for (c = 0; c < nodeList.size(); c++) {
				node = nodeList.get(c);
				node.removeParent(element);
				node.removeChild(element);
				nodeIndexes.put(node.getName(), Integer.valueOf(c));
			}
		}

		if (!edgeList.isEmpty()) {
			edge = edgeList.get(0);
			c = 0;
			while (edge != edgeList.get(edgeList.size() - 1)) {
				if ((edge.getOriginNode() == element)
						|| (edge.getDestinationNode() == element)) {
					removeArc(edge);
				} else {
					c++;
				}
				edge = edgeList.get(c);
			}
			if ((edge.getOriginNode() == element)
					|| (edge.getDestinationNode() == element)) {
				removeArc(edge);
			}
		}

		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on removeNode().",
					e);
		}

	}

	/**
	 * Remove edge of the network. {@link #clearProperty()} will NOT be invoked
	 * regardless of the value of the flag
	 * {@link #isClearPropertiesOnStructureChange()}.
	 *
	 * @param edge
	 *            edge to be removed
	 */
	private void removeArc(Edge edge) {
		Node auxNo;
		IRandomVariable auxTabledVariable;
		PotentialTable auxPotentialTable;

		edgeList.remove(edge);

		auxNo = edge.getDestinationNode();
		if (auxNo instanceof IRandomVariable) {
			auxTabledVariable = (IRandomVariable) auxNo;
			auxPotentialTable = (PotentialTable) auxTabledVariable
					.getProbabilityFunction();
			auxPotentialTable.removeVariable(edge.getOriginNode(), true);
		}
		

		// clear count tables if property is set
		try {
			if (isClearCountTablePropertiesOnStructureChange()) {
				// remove the count table of destination node, if present
				removeProperty(CountCompatibleNetIO.DEFAULT_COUNT_TABLE_PREFIX
						+ edge.getDestinationNode().getName());
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear the count table properties on removeArc(). Old edge was: "
							+ edge,
					e);
		}
	}

	/**
	 *  Clean the node list
	 */
	protected void clearNodes() {
		nodeList.clear();

		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on clearNodes().", e);
		}
	}

	/**
	 *  Clean the edge list
	 */
	protected void clearEdges() {
	    edgeList.clear();

		// clear properties if flag is set
		try {
			if (isClearPropertiesOnStructureChange()) {
				clearPropertiesOfStructure();
			}
		} catch (Exception e) {
			Debug.println(getClass(),
					"Failed to clear properties on clearEdges().", e);
		}
	}

	/**
	 *  Verifies existence of an edge.
	 *
	 *@param  node1  : origin node
	 *@param  node2  : destination node
	 *@return      index of the edge in {@link #getEdges()}, or -1 if it does not exist.
	 */
	public int hasEdge(Node node1, Node node2) {
		// TODO use a more efficient structure (like hash map) instead of linear search on edgeList
		return hasEdge(node1, node2, edgeList);
	}

	public int hasEdge(Node node1, Node node2, List<Edge> vetArcos) {
		if (node1 == node2) {
			return 1;
		}
	
		int sizeArcos = vetArcos.size();
		Edge auxA;
		// TODO use Edge#equals
		for (int i = 0; i < sizeArcos; i++) {
			auxA = (Edge) vetArcos.get(i);
			if ((auxA.getOriginNode() == node1)
				&& (auxA.getDestinationNode() == node2)
				|| (auxA.getOriginNode() == node2)
				&& (auxA.getDestinationNode() == node1)) {
				return i;
			}
		}
		return -1;
	}
	
	/**
	 * Retorna o arco entre dois nﾃｳs caso ele exista
	 * 
	 * @param no1 Nﾃｳ origem
	 * @param no2 Nﾃｳ destino
	 * @return o arco entre no1 e no 2 caso ele exista ou null cc. 
	 */
	public Edge getEdge(Node no1, Node no2){
		
		List<Edge> vetArcos = edgeList; 
		
		if (no1 == no2) {
			return null;
		}
	
		int sizeArcos = vetArcos.size();
		Edge auxA;
		for (int i = 0; i < sizeArcos; i++) {
			auxA = (Edge) vetArcos.get(i);
			if ((auxA.getOriginNode() == no1)
				&& (auxA.getDestinationNode() == no2)
				|| (auxA.getOriginNode() == no2)
				&& (auxA.getDestinationNode() == no1)) {
				return (Edge) vetArcos.get(i);
			}
		}
		return null;
	}

	/**
	 * Seta o nome da rede.
	 *
	 * @param name nome da rede.
	 */
	public void setName(String name) {
		this.name = name;
	}

	/**
	 * Retorna o nome da rede.
	 *
	 * @return nome da rede.
	 */
	public String getName() {
		return name;
	}

	/**
	 * Returns the id.
	 * @return String
	 */
	public String getId() {
		return id;
	}

	/**
	 * @see java.lang.Object#toString()
	 */
	public String toString() {
		return ((name != null) ? name : "") + '(' + id + ')';
	}

	/**
	 * @return the nodeIndexes
	 */
	public Map<String, Integer> getNodeIndexes() {
		return nodeIndexes;
	}

	/**
	 * @param nodeIndexes the nodeIndexes to set
	 */
	public void setNodeIndexes(Map<String, Integer> nodeIndexes) {
		this.nodeIndexes = nodeIndexes;
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Graph#addProperty(java.lang.String, java.lang.Object)
	 */
	public void addProperty(String name, Object value) {
		this.getProperties().put(name, value);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Graph#removeProperty(java.lang.String)
	 */
	public void removeProperty(String name) {
		this.getProperties().remove(name);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Graph#clearProperty()
	 */
	public void clearProperty() {
		this.getProperties().clear();
	}

	/**
	 * Clears the properties because a node or an arc changed, all but the note {@link LearnedFromFile}: the other numbers still come
	 * from the file (issue #3408).
	 */
	private void clearPropertiesOfStructure() {
		String learnedFromFile = LearnedFromFile.textOf(this);
		clearProperty();
		LearnedFromFile.setText(this, learnedFromFile);
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.Graph#getProperty(java.lang.String)
	 */
	public Object getProperty(String name) {
		return this.getProperties().get(name);
	}

	/**
	 * @return the properties
	 */
	public Map<String, Object> getProperties() {
		return properties;
	}

	/**
	 * @param properties the properties to set
	 */
	public void setProperties(Map<String, Object> properties) {
		this.properties = properties;
	}
	
	/**
	 * Clears the content of this network
	 */
	public void clear() {
		if (this.getProperties() != null) {
			this.clearProperty();
		}
		if (this.nodeIndexes != null) {
			this.nodeIndexes.clear();
		}
		if (this.nodeList != null) {
			this.nodeList.clear();
		}
		if (this.edgeList != null) {
			this.edgeList.clear();
		}
	}

	@Override
	public String getLabel() {
		if (this.label == null) {
			this.label = getName();
		}
		return this.label;
	}

	@Override
	public void setLabel(String label) {
		this.label = label;
	}
	
	/**
	 * @param target
	 *            : node to retrieve markov blanket.
	 * @return nodes in the markov blanket of target node. The markov blanket
	 *         includes the parents, the children, and the parents of the
	 *         children.
	 * @see INode#getParentNodes()
	 * @see INode#getChildNodes()
	 */
	public Collection<? extends INode> getMarkovBlanket(INode target) {

		// use a set to ignore duplicates
		Set<INode> markovBlanket = new LinkedHashSet<INode>();

		// parents
		markovBlanket.addAll(target.getParentNodes());

		// children
		for (INode child : target.getChildNodes()) {
			markovBlanket.add(child);
			// parents of children
			markovBlanket.addAll(child.getParentNodes());
		}

		return markovBlanket;
	}

	/**
	 * @return true if changes to the network structure
	 * shall invoke {@link #clearProperty()}. The note {@link LearnedFromFile} stays.
	 * False otherwise.
	 * @see #addNode(Node)
	 * @see #addEdge(Edge)
	 * @see #removeEdge(Edge)
	 * @see #removeNode(Node)
	 */
	public boolean isClearPropertiesOnStructureChange() {
		return clearPropertiesOnStructureChange;
	}

	/**
	 * @param clearPropertiesOnStructureChange the clearPropertiesOnStructureChange to set
	 */
	public void setClearPropertiesOnStructureChange(
			boolean clearPropertiesOnStructureChange) {
		this.clearPropertiesOnStructureChange = clearPropertiesOnStructureChange;
	}

	/**
	 * @return the isClearCountTablePropertiesOnStructureChange
	 */
	public boolean isClearCountTablePropertiesOnStructureChange() {
		return isClearCountTablePropertiesOnStructureChange;
	}

	/**
	 * @param isClearCountTablePropertiesOnStructureChange the isClearCountTablePropertiesOnStructureChange to set
	 */
	public void setClearCountTablePropertiesOnStructureChange(
			boolean isClearCountTablePropertiesOnStructureChange) {
		this.isClearCountTablePropertiesOnStructureChange = isClearCountTablePropertiesOnStructureChange;
	}

}