
package unbbayes.learning;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import unbbayes.controller.MainController;
import unbbayes.learning.constraint.Pdag;
import unbbayes.prs.Edge;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;
import unbbayes.util.Debug;

/**
 * Performs Bayesian structure and parameter learning
 * without using GUI resources.
 *
 * 
 * @author Shou Matsumoto; Edited by Young
 * @author Bo
 *
 */
public class TextModeLearningToolkit extends LearningToolkit {

	private int classVariableIndex = -1;

	/** Background knowledge for the structure search; null for none (issue #737). */
	private StructureConstraints structureConstraints = null;

	private String[] paradigmAlgorithmMetricParam = { AlgorithmController.PARADIGMS.Scoring.name(), // scoring paradigm
			AlgorithmController.SCORING_ALGORITHMS.K2.name(), // K2 algorithm
			AlgorithmController.METRICS.MDL.name(), // MDL metric
			"1" // default value of parameter is 1
	};

	/**
	 * Initializes the list of variables with the ones found in the provided network
	 * template
	 * 
	 * @param template : the template network
	 * @return the list of variables generated from the nodes found in the provided
	 *         network template
	 * @see #TextModeLearningToolkit(ProbabilisticNetwork)
	 */
	protected List<LearningNode> buildLearningNodesFromTemplate(ProbabilisticNetwork template) {

		// basic assertions
		if (template == null) {
			Debug.println(getClass(), "No template network was provided.");
			return Collections.emptyList();
		}

		// the list to return
		List<LearningNode> ret = new ArrayList<>(template.getNodeCount());

		// iterate on the nodes in the template
		int position = 0;
		for (Node templateNode : template.getNodes()) {

			// extract the name of the node
			String nodeName = null;
			if (templateNode == null) {
				nodeName = "Node" + position;
			} else {
				nodeName = templateNode.getName();
			}

			// create the learning node instance
			LearningNode learningNode = new LearningNode(nodeName, position);

			// by default, use the name as its description
			learningNode.setDescription(nodeName);

			// force this node to be active in the process
			// (it participates to the learning process)
			learningNode.setParticipa(true);

			// update position for next iteration
			position++;

			// reset the states of this learning node
			learningNode.removeStates();

			// append states to the learning node
			if (templateNode != null) {
				for (int stateIndex = 0; stateIndex < templateNode.getStatesSize(); stateIndex++) {
					String stateName = templateNode.getStateAt(stateIndex);
					learningNode.appendState(stateName);
				}
			} else {
				// use a default "absurd" state if template is invalid
				learningNode.appendState("absurd");
			}

			ret.add(learningNode);
		}

		return ret;

	}
	
	/**
	 * Constructor that initializes the list of variables with the ones found in the
	 * provided network template
	 * 
	 * @param template
	 * @see #TextModeLearningToolkit(ProbabilisticNetwork, List)
	 * @see #buildLearningNodesFromTemplate(ProbabilisticNetwork)
	 */
	public TextModeLearningToolkit(ProbabilisticNetwork template) {
		this(null, null);

		// set up the respective attributes
		setEmptyNet(template);
		this.setVariables(
				// build the learning variables from the template
				buildLearningNodesFromTemplate(template));
	}

	public TextModeLearningToolkit(ProbabilisticNetwork template, List<LearningNode> variables){
    	
		if (template != null) {
			// make sure the learning variables have the same states 
			// of the ones in the template
			for (Node learningNode : variables) { 
				Node original = template.getNode(learningNode.getName());
				learningNode.removeStates();
				for (int i = 0; i < original.getStatesSize(); i++){
					String state = original.getStateAt(i);
					learningNode.appendState(state);
				}
			}
		}
    	
    	setEmptyNet(template);
    	this.setVariables(variables);
    }
    
    public void setData(List<LearningNode> dv, int[][] matrix, int[] vector, long caseNumber, boolean compacted){
    	for (LearningNode n :  dv){
    		this.data_variables.put(n.getName(), n);	
    	}
    	    	
		this.compacted = compacted;
		this.dataBase = matrix;
		this.vector = vector;
		this.caseNumber = caseNumber;
	}
     
    /**
     * This method normalizes the Conditional Probability Table (CPT) of all nodes in a probabilistic network.
     * <br/>
     * <br/>
     * TODO create this method in {@link MainController}, and this method should simply delegate to it.
     * 
     * @param net : the network whose 
     * @see #ProbabilisticController(ArrayList, int[][], int[], long, MainController, boolean)
     * @see NormalizeTableFunction
     */
	public void normalizeCPTs(ProbabilisticNetwork net) {
		
		if (net == null || net.getNodes() == null) {
			return;	// ignore null networks
		}
		
		// use this table normalizer in order to normalize table
		NormalizeTableFunction normalizer = new NormalizeTableFunction();
		
		// iterate on all nodes
		for (Node node : net.getNodes()) {
			if (node == null) {
				continue;	// ignore invalid nodes
			}
			if (node instanceof ProbabilisticNode) {
				// extract the CPT of this node
				PotentialTable table = ((ProbabilisticNode) node).getProbabilityFunction();
				if (table != null 
						&& (table instanceof ProbabilisticTable)) { // ignore nodes with unknown or invalid CPTs
					// this should normalize the CPT
					normalizer.applyFunction((ProbabilisticTable) table);
				}
				
			}
		}
		
	}


	/** The two names in order, as one key for an unordered pair of nodes. */
	private static String pairKey(Node a, Node b) {
		return a.getName().compareTo(b.getName()) <= 0 ? a.getName() + "\u0000" + b.getName()
				: b.getName() + "\u0000" + a.getName();
	}

	/**
	 * Directions for the learned arcs that keep the network acyclic (#391).
	 * <p>
	 * IC learners return an edge they cannot orient as mutual parents: CBL-B always, PC-stable for its
	 * CPDAG. {@link #instantiateProbabilisticNetwork(List)} keeps such a pair as an undirected edge
	 * but must leave only one of the two as a parent, and used to keep whichever it visited first.
	 * Together with the arcs the learner did orient, those parents could close a directed cycle
	 * (CBL-B on contact-lenses: age -&gt; contact -&gt; astigmatism -&gt; age), and the network then failed
	 * to compile. Here the graph is extended to a DAG with
	 * {@link Pdag#toDag()} (Dor and Tarsi), which keeps every one-way arc and orients the mutual pairs
	 * without a cycle; if the graph has no consistent extension it still returns a DAG, and the steps
	 * it took are logged.
	 *
	 * @param nodes the learned variables, with their parents
	 * @return the DAG to follow, or null when no pair of nodes are mutual parents (nothing to choose)
	 */
	static Pdag acyclicOrientation(List<? extends Node> nodes) {
		List<String> names = new ArrayList<String>();
		for (Node node : nodes) {
			if (node != null) {
				names.add(node.getName());
			}
		}
		Pdag graph = new Pdag(names);
		boolean mutual = false;
		for (Node child : nodes) {
			if (child == null) {
				continue;
			}
			for (Node parent : child.getParents()) {
				if (graph.indexOf(parent.getName()) < 0 || parent.getName().equals(child.getName())) {
					continue;
				}
				if (parent.getParents().contains(child)) {
					graph.addUndirected(parent.getName(), child.getName());
					mutual = true;
				} else {
					graph.addDirected(parent.getName(), child.getName());
				}
			}
		}
		if (!mutual) {
			return null;
		}
		Pdag.DagExtension extension = graph.toDag();
		for (String warning : extension.getWarnings()) {
			Debug.println(TextModeLearningToolkit.class, "Orienting the learned edges: " + warning);
		}
		return extension.getDag();
	}

	/**
	 * Learns the Bayes net structure and parameters from the arguments of this toolkit (see arguments in constructor).
	 * TODO this method does not check for cycles.
	 * @param topology : arcs in this network will be included in new network. Set to null in order to ignore this parameter
	 * @param learnNewArcs : if true, structure learning will be used to learn new arcs. If false, then all arcs
	 * will be used from topology net. 
	 * @return a new instance of {@link ProbabilisticNetwork}
	 * @see TextModeLearningToolkit
	 * @see #getFrequencies(LearningNode, List)
	 * @see #getProbability(float[][], LearningNode)
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public ProbabilisticNetwork buildNet(boolean learnNewArcs) {
		
		// perform structure learning if it was asked
		if (learnNewArcs) {
			// the class varible to be used in augmented learning
			int classVarIndex = getClassVariableIndex();
			if (classVarIndex < 0) {
				// perform non-augmented structure learning
				new AlgorithmController(
						(List)getVariables(), getDataBase(), getVector(), getCaseNumber(), getParadigmAlgorithmMetricParam(), isCompacted(),
						getStructureConstraints());
			} else {	// class variable was specified
				if (getStructureConstraints() != null && !getStructureConstraints().isEmpty()) {
					throw new IllegalArgumentException(
							"Structure constraints are not used with a class variable (TAN, BAN); clear one of them");
				}
				
				// Bayes net augmented structure learning (BAN)
				new AlgorithmController(
						(List)getVariables(), getDataBase(), getVector(), getCaseNumber(), getParadigmAlgorithmMetricParam(), isCompacted(), 
						classVarIndex);
				
			}
			
		}
		
		ProbabilisticNetwork topology = getEmptyNet(); 
		
    	if (!learnNewArcs) {
    		// disconsider/clear all new arcs that were learned
    		for (Node var : getVariables()) {
				var.getChildNodes().clear();
				var.getParentNodes().clear();
				var.clearAdjacents();
			}
    	}
    	
    	// just create new instance
    	setLearnedNet(this.instantiateProbabilisticNetwork(getVariables()));
    	
    	if (topology != null) {
    		
    		List<ProbabilisticNode> newNodes = new ArrayList<>(topology.getNodeCount());
    		
    		// reuse arcs. TODO avoid cycles
    		for (Node childInTopology : topology.getNodes()) {
    			if (childInTopology == null) {
    				Debug.println(getClass(), "Found a null node in the list of nodes of network " 
    									+ topology + ". Ignoring...");
    				continue;	// only consider nodes that are present in topology
    			}
    			Node childInNet = getLearnedNet().getNode(childInTopology.getName());
    			if (childInNet == null) {
    				// create the node if it was not present in the learned net already
    				childInNet = new ProbabilisticNode();
    				childInNet.setName(childInTopology.getName());
    				childInNet.setDescription(childInTopology.getDescription());
    				((ProbabilisticNode)childInNet).getProbabilityFunction().addVariable(childInNet);
    				// making sure the new node has same states of its original
    				for (int stateIndex = 0; stateIndex < childInTopology.getStatesSize(); stateIndex++) {
    					childInNet.appendState(childInTopology.getStateAt(stateIndex));
					}
    				getLearnedNet().addNode(childInNet);
    				// make sure nodes are not placed all over position (0,0) in canvas.
    				adjustPosition(getLearnedNet().getNodeIndex(childInNet.getName()), getLearnedNet());
    				newNodes.add((ProbabilisticNode) childInNet);
    			}
    			
    			// reuse (x,y) position
    			childInNet.setPosition(childInTopology.getPosition().getX(), childInTopology.getPosition().getY());
    			
    			for (Node parentInTopology : childInTopology.getParents()) {
    				Node parentInNet = getLearnedNet().getNode(parentInTopology.getName());
    				if (parentInNet == null) {
        				// create the node if it was not present in the learned net already
    					parentInNet = new ProbabilisticNode();
    					parentInNet.setName(parentInTopology.getName());
    					parentInNet.setDescription(parentInTopology.getDescription());
        				((ProbabilisticNode)parentInNet).getProbabilityFunction().addVariable(parentInNet);
        				// making sure the new node has same states of its original
        				for (int stateIndex = 0; stateIndex < parentInTopology.getStatesSize(); stateIndex++) {
							parentInNet.appendState(parentInTopology.getStateAt(stateIndex));
						}
        				getLearnedNet().addNode(parentInNet);
        				// make sure nodes are not placed all over position (0,0) in canvas.
        				adjustPosition(getLearnedNet().getNodeIndex(parentInNet.getName()), getLearnedNet());
        				newNodes.add((ProbabilisticNode) parentInNet);
        			}
    				if (getLearnedNet().hasEdge(parentInNet, childInNet) >= 0) {
    					continue;	// ignore arcs that already exist
    				}
    				parentInNet.getChildren().add(childInNet); 
    				childInNet.getParents().add(parentInNet);
    				Edge edge = new Edge(parentInNet, childInNet);
    				// the following will avoid making automatic changes to sizes of CPTs, 
    				// compared to getLearnedNet().addEdge(edge);
    				getLearnedNet().getEdges().add(edge);	
    			} 
    			
    		}	// end of for each child in topology
    		
    		// populate potential tables of newly created nodes from their original CPTs
    		for (ProbabilisticNode newNode : newNodes) {
    			Node originalNode = topology.getNode(newNode.getName());
    			if (originalNode == null
    					|| !(originalNode instanceof ProbabilisticNode)) {
    				throw new RuntimeException("Failed to retrieve node " + newNode 
    						+ " from topology network, even though node is supposedly created. This can be a bug in the algorithm.");
    			}
    			if (originalNode.getStatesSize() != newNode.getStatesSize()) {
    				throw new RuntimeException("Node in topology had " + originalNode.getStatesSize() 
    				+ " states, while a new node created in the algorithm has " + newNode.getStatesSize() 
    				+ " states. This is probably a bug in the algorithm.");
    			}
    			// TODO do we need to check if the ordering of states also matches?
    			
    			// will reuse the CPT from original (topology) network.
    			PotentialTable originalTable = ((ProbabilisticNode)originalNode).getProbabilityFunction();
    			PotentialTable newTable = newNode.getProbabilityFunction();
    			
    			// make sure the variables are in the same order
    			// start from index 1, because index 0 is the node (owner) itself, and it is already included.
    			for (int varIndex = 1; varIndex < originalTable.getVariablesSize(); varIndex++) {
    				Node varInNet = getLearnedNet().getNode(originalTable.getVariableAt(varIndex).getName());
    				newTable.addVariable(varInNet);
//    				if (!originalTable.getVariableAt(varIndex).equals(newTable.getVariableAt(varIndex))) {
//    					throw new RuntimeException(
//    							"Indexes of variables in new table does not match with original table. This can be a bug in the libraries.");
//    				}
    			}
    			// since parents of new nodes are added in same ordering of original network, we can clone CPT
    			newTable.setValues(originalTable.getValues());
    		}
    	} else {
			// adjust position of nodes without using specific topology
    		ProbabilisticNetwork net = getLearnedNet();
    		for (int nodeIndex = 0; nodeIndex < net.getNodeCount(); nodeIndex++) {
    			adjustPosition(nodeIndex, net);
			}
    	}
    	 
		return getLearnedNet();
	}
	
	/**
	 * Simply moves a node to some (x,y) position in the canvas
	 * based on an algorithm proportional to the index of the node in the network.
	 * This can be used to automatically place a node to some position in the canvas,
	 * in order to avoid placing all nodes in same (x,y) position.
	 * @param nodeIndex : index of the node in the network
	 * @param net : net containing the node to move.
	 */
	protected void adjustPosition(int nodeIndex, ProbabilisticNetwork net) {
		Node n = net.getNodeAt(nodeIndex);
		if (n == null) {
			throw new IndexOutOfBoundsException(nodeIndex + " is not a valid node index in network " + net);
		}
		double x = 120*nodeIndex;
		double y = ( ( (nodeIndex % 4) * 100 ) + 10) ;
		n.setPosition( x, y);
	}

	/**
	 * Executes parameter learning on the given data.
	 * <p>
	 * The data is compressed when {@code vector} is not null: row {@code i} of the matrix then
	 * stands for {@code vector[i]} cases, as {@link TextModeConstructionController#getRepeatingRows()}
	 * returns them for a file with a count column. Before issue #390 this method always treated the
	 * data as uncompressed, so a compressed file learned every row once whatever its count.
	 *
	 * @param data_variables : the learned variables, without count columns.
	 * @param matrix         : the data, one row per (distinct) case, one column per variable.
	 * @param vector         : how many times each row repeats, or null for uncompressed data.
	 * @param caseNumber     : number of rows in {@code matrix}.
	 */
	public void runParameterLearning(List<LearningNode> data_variables, int[][] matrix, int[] vector, long caseNumber) {
		// a repetitions array is only built for compressed data (null otherwise), so it tells which is which
		setData(data_variables, matrix, vector, caseNumber, vector != null);
		forceParameterLearning();
	}
 
	/**
	 * Forces execution of parameter learning of {@link #getVariables()}. With missing values (or a
	 * parent without data), the counts are expected counts from EM over the whole network (issue
	 * #803, see {@link #getExpectedCounts(List)}); otherwise they are plain counts.
	 */
	public void forceParameterLearning() {

        int length = getVariables().size();
        // EM over the whole network when a family has missing values; null when it has none (#803)
        Map<LearningNode, float[][]> expected = getExpectedCounts(getVariables());
        
		for(int i = 0; i < length ; i++) {
        	LearningNode variable  = (LearningNode)getVariables().get(i); 
        	float[][] pre_arrayNijk =  dataBaseForEachRV.get(variable);
        	List<String> preParents = parentsForEachRV.get(variable);
        	
//        	if (variable.getName().equalsIgnoreCase("asia")){
//        		System.out.println();
//        	}
        	
//        	if (pre_arrayNijk != null) {
//        		System.out.println("");
//        	}
        	float[][] arrayNijk = getFrequencies(variable, variable.getParents(), expected);  // <- get array for data                         
        	PotentialTable table = variable.getProbabilityFunction();				// <- get table to update it according to new added parents 
        	// probably there was garbage. Clean up
        	while (table.getVariablesSize() > 1) {
        		// remove parents. Parents will be re-added later.
        		table.removeVariable(table.getVariableAt(table.getVariablesSize()-1), false);
        	}
        	int parentsLength = variable.getParentsSize();
for2:       for (int j = 0; j < parentsLength; j++) {
            	Node pai = variable.getParents().get(j);
            	for (int k = 0; k < table.variableCount(); k++) {
            		if (pai == table.getVariableAt(k)) {
            			continue for2;
            		}            		
            	}
                table.addVariable(pai);											// <- Updated table for new parents
            }
           
            if (pre_arrayNijk != null && !isSameFamily(variable, preParents, pre_arrayNijk, arrayNijk)) {
            	// the stored counts are for another parent set: their cells do not match the new table (LEARN-06, #364)
            	System.err.println("Parameter learning of " + variable.getName() + ": parents changed from " + preParents
            			+ " to " + parentsForEachRV.get(variable) + "; counts from earlier data sets are not added");
            } else if (pre_arrayNijk != null) {										// <- Add previous data to new data
            	
            	Debug.println(java.util.Arrays.toString(pre_arrayNijk[0]) + " " + java.util.Arrays.toString(arrayNijk[0]));
            	addArrays(variable, arrayNijk, pre_arrayNijk);
            	Debug.println(java.util.Arrays.toString(arrayNijk[0])); 
            }
            
        	getProbability(arrayNijk, variable); 								// <- Calculate new probabilities
        }      
		
		this.normalizeCPTs(getLearnedNet()); // normalize the CPT of all nodes in the network 
	}

	/**
	 * Whether counts stored for {@code previousParents} can be added cell by cell to the counts just
	 * made for the current parents of {@code variable}: same parents in the same order, same shape.
	 */
	protected boolean isSameFamily(LearningNode variable, List<String> previousParents, float[][] previous,
			float[][] current) {
		if (previousParents == null || !previousParents.equals(parentsForEachRV.get(variable))) {
			return false;
		}
		if (previous.length != current.length) {
			return false;
		}
		for (int j = 0; j < previous.length; j++) {
			if (previous[j].length != current[j].length) {
				return false;
			}
		}
		return true;
	}

	public void addArrays(LearningNode variable, float[][] first, float[][] second) { 
		int ri = getStateSize(variable);
        int nijLength  = getTotalParentStateSize(variable.getParents());
		 for(int i = 0; i < nijLength;i++){ 
             for(int j = 0; j < ri ; j++){ 
            	 first[j][i] = first[j][i] + second[j][i]; 
             }
		 }
	} 

	/**
	 * Simply creates a new instance of a network, but it reuses list of nodes.
	 * {@link Edge} will be rebuild.
	 * @param nodeList : nodes to include in network
	 * @param considerArcs : if true, arcs will be considered. If false, arcs will be ignored
	 * @return new instance of {@link ProbabilisticNetwork}
	 */
	public ProbabilisticNetwork instantiateProbabilisticNetwork(
			List<LearningNode> nodeList) {
		ProbabilisticNetwork net = new ProbabilisticNetwork("NewNetwork");
		// Mutual parents are an edge the learner left undirected. It stays an undirected edge, but only one
		// end keeps the other as a parent: the one this acyclic orientation picks (#391).
		Pdag orientation = acyclicOrientation(nodeList);
		java.util.Set<String> undirected = new java.util.HashSet<String>();
		int length  = nodeList.size(); 
		for (int i = 0; i < length; i++) {
			Node child = nodeList.get(i);
			net.addNode(child);
			
			// potential table must contain the node itself by default
			PotentialTable table = ((ProbabilisticNode)child).getProbabilityFunction();
			if (table.getVariableIndex(child) < 0) {	// avoid adding duplicates
				table.addVariable(child);
			}
			
			for (int j = 0; j < child.getParents().size(); j++) {
				Node parent = (Node)child.getParents().get(j);
				if (parent.getParents().contains(child)) {
					// mutual parents: remember the pair as undirected, then drop the parent on the side
					// the orientation does not keep
					undirected.add(pairKey(parent, child));
					if (orientation != null && orientation.isDirected(child.getName(), parent.getName())) {
						child.getParents().remove(j);
						j--;
						continue;	// child -> parent: the arc is added when the parent is visited
					}
					parent.getParents().remove(child);
				}
				parent.getChildren().add(child);
				Edge edge = new Edge(parent, child);
				edge.setDirection(!undirected.contains(pairKey(parent, child)));
				net.getEdges().add(edge);
			}
			
		}    
		 
		return net;
	} 
	
	/**
	 * @return the variables
	 */
	public List<LearningNode> getVariables() {
		return global_variables;
	}
 
	/**
	 * @param variables the variables to set
	 */
	public void setVariables(List<LearningNode> variables) {
		this.global_variables = variables;
	} 

	/**
	 * @return the dataBase
	 */
	public int[][] getDataBase() {
		return this.dataBase;
	} 

	/**
	 * @param the dataBase to set
	 */
	public void setDataBase(int[][] dataBase) {
		this.dataBase = dataBase;
	} 

	/**
	 * @return the vector that represents how many repetitions each row has. This is
	 *         used when {@link #isCompacted()} is true.
	 */
	public int[] getVector() {
		return this.vector;
	}

	/**
	 * @param vector : the vector that represents how many repetitions each row has.
	 *               This is used when {@link #isCompacted()} is true.
	 */
	public void setVector(int[] vector) {
		this.vector = vector;
	}
  
	/**
	 * @return the caseNumber
	 */
	public long getCaseNumber() {
		return this.caseNumber;
	}
 
	/**
	 * @param caseNumber the caseNumber to set
	 */
	public void setCaseNumber(long caseNumber) {
		this.caseNumber = caseNumber;
	}
 
	/**
	 * @return the compacted
	 */
	public boolean isCompacted() {
		return this.compacted;
	}
 
	/**
	 * @param compacted the compacted to set
	 */
	public void setCompacted(boolean compacted) {
		this.compacted = compacted;
	}

	/**
	 * @return 
	 * index in {@link #getVariables()}
	 * used in order to force the specified variable to be a class variable.
	 * A class variable is used in augmented structure learning for 
	 * efficiency.
	 * Negative values indicate that class variables are disabled.
	 * @see #buildNet(boolean)
	 * @see AlgorithmController
	 */
	public int getClassVariableIndex() {
		return classVariableIndex;
	}

	/**
	 * @param classVariableIndex 
	 * set this value to some index in {@link #getVariables()}
	 * in order to force the specified variable to be a class variable.
	 * A class variable is used in augmented structure learning for 
	 * efficiency.
	 * Set it to negative in order to disable class variable.
	 * @see #buildNet(boolean)
	 * @see AlgorithmController
	 */
	public void setClassVariableIndex(int classVariableIndex) {
		this.classVariableIndex = classVariableIndex;
	}

	/**
	 * @return the background knowledge (required and forbidden arcs, an order) used by
	 *         {@link #buildNet(boolean)}, or null for none.
	 */
	public StructureConstraints getStructureConstraints() {
		return structureConstraints;
	}

	/**
	 * Sets background knowledge for the structure search of {@link #buildNet(boolean)} (issue
	 * #737). Only K2, hill climbing, tabu and MMHC use it (see {@link #setParadigmAlgorithmMetricParam}); with
	 * another algorithm or a class variable, {@code buildNet(true)} throws
	 * {@link IllegalArgumentException}.
	 *
	 * @param constraints required and forbidden arcs and an order; null for none.
	 */
	public void setStructureConstraints(StructureConstraints constraints) {
		this.structureConstraints = constraints;
	}

	/**
	 * @return
	 * the pamp (paradigm - algorithm - metric- parameter value) array
	 * to be passed to {@link AlgorithmController}
	 * at {@link #buildNet(boolean)}
	 */
	public String[] getParadigmAlgorithmMetricParam() {
		return paradigmAlgorithmMetricParam;
	}

	/**
	 * @param paradigmAlgorithmMetricParam 
	 * the pamp (paradigm - algorithm - metric- parameter value) array
	 * to be passed to {@link AlgorithmController}
	 * at {@link #buildNet(boolean)}
	 */
	public void setParadigmAlgorithmMetricParam(
			String[] paradigmAlgorithmMetricParam) {
		this.paradigmAlgorithmMetricParam = paradigmAlgorithmMetricParam;
	} 
}
