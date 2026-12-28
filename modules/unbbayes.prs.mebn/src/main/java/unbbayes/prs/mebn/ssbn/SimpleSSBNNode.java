package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import unbbayes.prs.INode;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.util.Debug;

/**
 * A SimpleSSBNNode is a node used in the construction of the grand SSBN. This
 * only have the information necessary for build the SSBN, not for the
 * construction of the CPT's.
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * 
 * @version 20210712 -- added {@link #getCustomLPDScript()} to override the LPD
 *          script when unexpected parents (e.g., context nodes) are dynamically
 *          inserted while building the SSBN.
 * @author Shou Matsumoto
 */
public class SimpleSSBNNode implements INode {

	private static int ssbnNodeCount = 0; 
	private int id; 
	
	private boolean withoutInfluence;
	private ResidentNode residentNode;
	
	private MFragInstance mFragInstance;
	
	private boolean finished; //indicate if the node already was processed 
	
	private List<SimpleSSBNNode> parents; 
	private List<INode> children; // we need to store the child nodes to test adjacency
	private List<SimpleContextNodeFatherSSBNNode> contextParents; 
	
	private OrdinaryVariable                    ovArray[];       //ordinary variables for the home MFrag 
	private ILiteralEntityInstance              entityArray[];   //values for each ordinary variable  
	private Map<MFrag, OrdinaryVariable[]>      ovArrayForMFrag; //correspondence between ov of the Home mFrag with the ov of the input MFrags. 
	/**
	 * Every distinct correspondence set for each input MFrag, in the order they were set (issue #2086).
	 * A node can be the parent of a child through two input nodes of the same resident in one MFrag,
	 * e.g. Z(oP) and Z(oP2) when oP and oP2 are bound to the same entity; {@link #ovArrayForMFrag}
	 * keeps only the last of them.
	 */
	private Map<MFrag, List<OrdinaryVariable[]>> allOvArraysForMFrag;

	private Entity state;	//if <<state != null>> this node is a finding
	
	//TODO This class don't need a reference for a ProbabilisticNode. 
	//Is necessary same changes because getProbNode is used in SSBN addFindings method 
	private ProbabilisticNode probNode = null; 
	
	private boolean defaultDistribution = false; 
	private boolean evaluatedForHomeMFrag = false; 
	
	private int stepsForChainNodeToReachMainNode = 0;	// values <= 0 indicate that this node does not belong to a chain
	
	private Collection<ResidentNodePointer> predicateContextNodeParents;

	private List<LinkCases.Case> linkCases;
	private NodeSearch search;
	private boolean searchComplete;
	
	protected SimpleSSBNNode(ResidentNode residentNode){
		
		id = SimpleSSBNNode.ssbnNodeCount; 
		SimpleSSBNNode.ssbnNodeCount++; 
		
		try {
			setResidentNode(residentNode);
		} catch (Exception e) {
			Debug.println(getClass(), "Could not set resident node of SimpleSSBNNode in constructor.", e);
		}
		
		this.finished = false;
		
		this.parents = new ArrayList<SimpleSSBNNode>(); 
		this.children = new ArrayList<INode>(); 
		this.contextParents = new ArrayList<SimpleContextNodeFatherSSBNNode>(); 
		
		this.state = null; 
		
		
		
		ovArrayForMFrag = new HashMap<MFrag, OrdinaryVariable[]>(); 
		allOvArraysForMFrag = new HashMap<MFrag, List<OrdinaryVariable[]>>();
		
	}
	
	public static SimpleSSBNNode getInstance(ResidentNode residentNode){
		return new SimpleSSBNNode(residentNode); 
	}
	
	/**
	 * Two SimpleSSBNNode are equals if: 
	 * 
	 * 1. It refers to the same Resident Node. 
	 * 2. The instantiated entity for each ordinary variable are the same. 
	 *
	 */
	@Override
	public boolean equals(Object obj) {

//		boolean result = true; 
		if (obj == null) {
			// impossible for this object to be null and call equals without throwing
			// nullpointerexception
			return false;
		}
		if (!(obj instanceof SimpleSSBNNode)) {
			return false;
		}

		SimpleSSBNNode ssbnNode = (SimpleSSBNNode) obj;

		if (this.getStepsForChainNodeToReachMainNode() != ssbnNode.getStepsForChainNodeToReachMainNode()) {
			// if they represent different levels in a chain of nodes for limiting the
			// quantity of parents per node,
			// obviously they are not the same nodes
			return false;
		}

		if (ssbnNode.getResidentNode().equals(this.getResidentNode())) {

			for (int i = 0; i < entityArray.length; i++) {
				// compare names, because we don't need the types to completely match in the
				// resulting SSBN (i.e., individuals can potentially belong to multiple entities
				// simultaneously, so type checking should be loosen -- it's the responsibility
				// of KB to ensure compatible types)
				try {
					if (entityArray[i] != ssbnNode.entityArray[i]
							&& !entityArray[i].getInstanceName().equalsIgnoreCase(ssbnNode.entityArray[i].getInstanceName())) {
						return false;
					} // else both are the same instance or both are null
				} catch (NullPointerException e) {
					// one of the instances in entityArray was null
					return false;
				}
			}
			return true;
		}

		return false;

	}

	@Override
	public String toString(){
		try {
			String ret = isNodeInAVirualChain()?("Chain" + getStepsForChainNodeToReachMainNode() + "_"):"";
			
			try {
				ret += residentNode.getName(); 
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
			
			ret+="(";
			try {
				for(int i = 0; i < ovArray.length; i++){
					ret+= "(";
					ret+= ovArray[i].getName();
					ret+= ","; 
					if(entityArray[i] != null){
						ret+= entityArray[i].getInstanceName();
					}else{
						ret+="?"; 
					}
					ret+= ")"; 
				}
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
			ret+=")";
			
			if(state != null){
				try {
					ret+= "=" + state.getName() + " [F] ";
				} catch (Exception e) {
					Debug.println(getClass(), e.getMessage(), e);
				}
			}
			
			ret+="[" + id + "]"; 
			
			return ret;  
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		return super.toString();
	}
	
	public String getShortName(){
		
		String name = new String(this.residentNode.getName());
		name += "(";
		for(int i = 0; i < entityArray.length; i++){
			if (name.charAt(name.length() - 1) != '(') {
				name += ",";
			}
			name += entityArray[i].getInstanceName();
		}
		name += ")";
		
		return name;  
	}
	
	// GET AND SET METHODS
	
	public ResidentNode getResidentNode() {
		return residentNode;
	}
	
	public void setResidentNode(ResidentNode resident) {
		this.residentNode= resident ;
		
		// initialize attributes associated with OV of new resident node
		if (residentNode != null) {
			List<OrdinaryVariable> residentOVList = residentNode.getOrdinaryVariableList();
			if (ovArray == null
					|| ovArray.length != residentOVList.size()) {
				ovArray = new OrdinaryVariable[residentOVList.size()]; 
			}
			int index = 0; 
			for(OrdinaryVariable ordinaryVariable: residentOVList){
				ovArray[index] = ordinaryVariable; 
				index++; 
			}
			
			if (entityArray == null
					|| entityArray.length != residentOVList.size()) {
				ILiteralEntityInstance[] bkp = entityArray;
				entityArray = new ILiteralEntityInstance[residentOVList.size()]; 
				if (bkp != null) {
					// initialize with old values
					System.arraycopy(bkp, 0, entityArray, 0, bkp.length);
				}
			}
		}
	}

	public boolean isFinished() {
		return finished;
	}
	
	public void setFinished(boolean finished) {
		this.finished = finished;
	}

	public List<SimpleSSBNNode> getParents() {
		return parents;
	}

	public MFragInstance getMFragInstance() {
		return mFragInstance;
	}

	public void setMFragInstance(MFragInstance mFragInstance) {
		this.mFragInstance = mFragInstance;
	}
	
	public Entity getState() {
		return state;
	}

	public void setState(Entity state) {
		this.state = state;
	}
	
	/**
	 * Whether this node was observed and lost a parent when the network was pruned (#2595, #4173). Then the evidence separates
	 * all its parents from the question, or they were observed too, so its table only multiplies everything with the same number. The script
	 * can't tell which, without the parent.
	 */
	boolean isWithoutInfluence() {
		return withoutInfluence;
	}

	public boolean isFinding(){
		return (state != null); 
	}

	public boolean isDefaultDistribution() {
		return defaultDistribution;
	}

	public void setDefaultDistribution(boolean defaultDistribution) {
		this.defaultDistribution = defaultDistribution;
	}

	public boolean isEvaluatedForHomeMFrag() {
		return evaluatedForHomeMFrag;
	}

	public void setEvaluatedForHomeMFrag(boolean evaluatedForHomeMFrag) {
		this.evaluatedForHomeMFrag = evaluatedForHomeMFrag;
	}

	/** @return what the parents are for each combination of the unknown links (#4173); null if no link is unknown */
	List<LinkCases.Case> getLinkCases() {
		return linkCases;
	}

	/** @return the parents that a search through unknown links finds (#4183), or null */
	NodeSearch getSearch() {
		return search;
	}

	void setSearch(NodeSearch search) {
		this.search = search;
		this.searchComplete = true;
	}

	/** @return whether the search for its parents left nothing out, though there are unknown links */
	boolean isSearchComplete() {
		return searchComplete;
	}

	void setSearchComplete(boolean searchComplete) {
		this.searchComplete = searchComplete;
	}

	void setLinkCases(List<LinkCases.Case> linkCases) {
		this.linkCases = linkCases;
	}

	public List<SimpleContextNodeFatherSSBNNode> getContextParents() {
		return contextParents;
	}

	/**
	 * Add a context node parent if it don't is at the context node parent list
	 * yet. 
	 */
	public void addContextParent(
			SimpleContextNodeFatherSSBNNode contextNodeParent) {
		
		if(!contextParents.contains(contextNodeParent)){
			this.contextParents.add(contextNodeParent);
		}
	}
	
	
	// OV AND ENTITIES METHODS
	
	/**
	 * Set the value of ov how the entity if this node have the ov how argument. 
	 * If it don't have, don't do anything. 
	 */
	public void setEntityForOv(OrdinaryVariable ov, ILiteralEntityInstance lei){
		
		for(int i = 0; i < ovArray.length; i++){
			if(ovArray[i].equals(ov)){
				entityArray[i] = lei; 
				break; 
			}
		}
	}
	
	public OrdinaryVariable[] getOvArray() {
		return ovArray;
	}

	public ILiteralEntityInstance[] getEntityArray() {
		return entityArray;
	}

	public ILiteralEntityInstance getEntityForOv(OrdinaryVariable ov){
		
		ILiteralEntityInstance entity = null;
		
		for(int i = 0; i < ovArray.length; i++){
			if(ovArray[i].equals(ov)){
				entity = entityArray[i]; 
				break; 
			}
		}
		
		return entity; 
	}
	
	public OrdinaryVariable[] getOvArrayForMFrag(MFrag mFrag) {
		return ovArrayForMFrag.get(mFrag);
	}
	
	/**
	 * Sets the ordinary variables of {@code mFrag} that correspond to this node's arguments. The
	 * last call wins for {@link #getOvArrayForMFrag(MFrag)}; every distinct array is also kept for
	 * {@link #getAllOvArraysForMFrag(MFrag)}.
	 */
	public void setOVArrayForMFrag(MFrag mFrag, OrdinaryVariable[] ovArray){
		this.ovArrayForMFrag.put(mFrag, ovArray); 
		if (ovArray == null) {
			return;
		}
		List<OrdinaryVariable[]> all = this.allOvArraysForMFrag.get(mFrag);
		if (all == null) {
			all = new ArrayList<OrdinaryVariable[]>();
			this.allOvArraysForMFrag.put(mFrag, all);
		}
		for (OrdinaryVariable[] known : all) {
			if (java.util.Arrays.equals(known, ovArray)) {
				return;	// the same binding again
			}
		}
		all.add(ovArray.clone());
	}

	/**
	 * Every distinct array of ordinary variables set for {@code mFrag} by
	 * {@link #setOVArrayForMFrag(MFrag, OrdinaryVariable[])}, oldest first: more than one when
	 * this node is reached through several input nodes of that MFrag (issue #2086).
	 *
	 * @return the arrays; empty, never null, if none was set
	 */
	public List<OrdinaryVariable[]> getAllOvArraysForMFrag(MFrag mFrag) {
		List<OrdinaryVariable[]> all = this.allOvArraysForMFrag.get(mFrag);
		return all == null ? Collections.<OrdinaryVariable[]>emptyList() : Collections.unmodifiableList(all);
	}
	

	/**
	 * @return the ovArrayForMFrag
	 */
	public Map<MFrag, OrdinaryVariable[]> getMapOvArrayForMFrag() {
		return ovArrayForMFrag;
	}

	/**
	 * @param ovArrayForMFrag the ovArrayForMFrag to set
	 */
	protected void setMapOvArrayForMFrag(Map<MFrag, OrdinaryVariable[]> ovArrayForMFrag) {
		this.ovArrayForMFrag = ovArrayForMFrag;
		// keep the list of all bindings in step: one binding per MFrag, as given
		this.allOvArraysForMFrag = new HashMap<MFrag, List<OrdinaryVariable[]>>();
		if (ovArrayForMFrag != null) {
			for (Map.Entry<MFrag, OrdinaryVariable[]> entry : ovArrayForMFrag.entrySet()) {
				if (entry.getValue() != null) {
					List<OrdinaryVariable[]> one = new ArrayList<OrdinaryVariable[]>();
					one.add(entry.getValue().clone());
					this.allOvArraysForMFrag.put(entry.getKey(), one);
				}
			}
		}
	}

	

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#addChildNode(unbbayes.prs.INode)
	 */
	public void addChildNode(INode child) throws InvalidParentException {
		if (!this.getChildNodes().contains(child)) {
			this.getChildNodes().add(child);
		}
		if (!child.getParentNodes().contains(this)) {
			child.getParentNodes().add(this); 
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#addParentNode(unbbayes.prs.INode)
	 */
	public void addParentNode(INode parent) throws InvalidParentException {
		this.addParent((SimpleSSBNNode)parent);
	}

	public void addParent(SimpleSSBNNode parent){
		if (!parents.contains(parent)) {
			// do insertion sort. Find index to insert
			int index = 0;
			// search first index greater than or equal to new value
			for (; index < parents.size(); index++) {
				SimpleSSBNNode current = parents.get(index);
				if (current == null || current.getName() == null) {
					break;
				}
				if (current.getName().compareTo(parent.getName()) >= 0) {
					break;
				}
			}
			
			// immediately insert before it
			parents.add(index, parent);
		}
		
		List<INode> childrenOfParent = parent.getChildNodes();
		if (!childrenOfParent.contains(this)) {

			// do insertion sort. Find index to insert
			int index = 0;
			// search first index greater than or equal to new value
			for (; index < childrenOfParent.size(); index++) {
				INode current = childrenOfParent.get(index);
				if (current == null || current.getName() == null) {
					break;
				}
				if (current.getName().compareTo(parent.getName()) >= 0) {
					break;
				}
			}
			
			// immediately insert before it
			childrenOfParent.add(index, this);
		
		}
		
		
	}
	
	/**
	 * @deprecated do not use it
	 */
	public void appendState(String state) {
		throw new java.lang.UnsupportedOperationException("appendState");
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#getAdjacentNodes()
	 */
	public List<INode> getAdjacentNodes() {
		List<INode> adjacents = new ArrayList<INode>();
		adjacents.addAll(this.getParentNodes());
		adjacents.addAll(this.getChildNodes());
		return adjacents;
	}

	public List<INode> getChildNodes() {
		return this.children;
	}

	public List<INode> getParentNodes() {
		return (List)this.getParents();
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#removeChildNode(unbbayes.prs.INode)
	 */
	public void removeChildNode(INode child) {
		this.children.remove(child);
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#removeParentNode(unbbayes.prs.INode)
	 */
	public void removeParentNode(INode parent) {
		if (isFinding()) { // without the parent, the script could give the finding a probability of 0
			withoutInfluence = true;
		}
		this.parents.remove(parent);
	}	
	
	public void setChildNodes(List<INode> children) {
		this.children = children;

		// make sure they are ordered by name
		try {
			Collections.sort(this.children, new Comparator<INode>() {
				@Override
				public int compare(INode o1, INode o2) {
					return o1.getName().compareTo(o2.getName());
				}
			});
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to sort list of children", e);
		}
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#setParentNodes(java.util.List)
	 */
	public void setParentNodes(List<INode> parents) {
		this.parents = (List)parents;
		
		// make sure they are ordered by name
		try {
			Collections.sort(this.parents, new Comparator<INode>() {
				@Override
				public int compare(INode o1, INode o2) {
					return o1.getName().compareTo(o2.getName());
				}
			});
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to sort list of parents", e);
		}
	}
	
	public String getDescription() {
		return this.toString();
	}

	public String getName() {
		return this.toString();
	}

	/**
	 * @deprecated use {@link #getState()}
	 */
	public String getStateAt(int index) {
		return this.getEntityArray()[index].getInstanceName();
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#getStatesSize()
	 */
	public int getStatesSize() {
		return this.getEntityArray().length;
	}

	/**
	 * @deprecated
	 * @see #getResidentNode()
	 */
	public int getType() {
		return this.getResidentNode().getType();
	}

	/**
	 * @deprecated
	 */
	public void removeLastState() {
		throw new java.lang.UnsupportedOperationException("removeLastState");
	}

	/**
	 * @deprecated
	 */
	public void removeStateAt(int index) {
		throw new java.lang.UnsupportedOperationException("removeStateAt");
	}

	/**
	 * @deprecated
	 */
	public void setDescription(String text) {
		throw new java.lang.UnsupportedOperationException("setDescription");
	}

	/**
	 * @deprecated
	 */
	public void setName(String name) {
		throw new java.lang.UnsupportedOperationException("setName");
	}

	/**
	 * @deprecated use {@link #setState(Entity)} or {@link #getEntityArray()}
	 * 
	 */
	public void setStateAt(String state, int index) {
		throw new java.lang.UnsupportedOperationException("setStateAt");
	}

	/**
	 * @deprecated use {@link #setState(Entity)} or {@link #getEntityArray()}
	 */
	public void setStates(List<String> states) {
		throw new java.lang.UnsupportedOperationException("setStates");
	}

	public ProbabilisticNode getProbNode() {
		return probNode;
	}

	public void setProbNode(ProbabilisticNode probNode) {
		this.probNode = probNode;
	}
	
	public int getId(){
		return id; 
	}

	/**
	 * @return  whether {@link #getStepsForChainNodeToReachMainNode()} > 0.
	 * If true, this node is a "virtual" node created just for the chain (it does not add semantics to the model, it
	 * was just for limiting the number of parents per each node). In another words, suppose E is a boolean OR: <br/>
	 * Parents: A B C D	<br/>
	 * Child: E                  <br/>
	 * ...If the chain is:
	 * <br/>
	 *  <br/>
	 * A B <br/>
	 * | / <br/>
	 * Y C <br/>
	 * | / <br/>
	 * X D <br/>
	 * | / <br/>
	 * E <br/>
	 *              <br/><br/>
	 * Then nodes X and Y will return true (because they were created just for limiting the quantity of parents
	 * to 2). All other nodes will return false.
	 * @see #getStepsForChainNodeToReachMainNode()
	 */
	public boolean isNodeInAVirualChain() {
		return this.getStepsForChainNodeToReachMainNode() > 0;
	}

	/**
	 * @return 
	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
	 * Suppose E is a boolean OR: <br/>
	 * Parents: A B C D	<br/>
	 * Child: E                  <br/>
	 *                      <br/>
	 * It may be represented as:<br/>
	 *  <br/>
	 * A B <br/>
	 * | / <br/>
	 * Y C <br/>
	 * | / <br/>
	 * X D <br/>
	 * | / <br/>
	 * E <br/>
	 *              <br/><br/>
	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
	 * <br/>                                    
	 * This value represents the number of steps needed to reach the oringinal node which forced the algorithm to create a chain 
	 * (in this case, it is node E).
	 * For example, node E needs 0 steps to reach E. X needs 1 to reach E, and Y needs 2 to reach E.
	 * @see #isNodeInAVirualChain()
	 */
	public int getStepsForChainNodeToReachMainNode() {
		return stepsForChainNodeToReachMainNode;
	}

	/**
	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
	 * Suppose E is a boolean OR: <br/>
	 * Parents: A B C D	<br/>
	 * Child: E                  <br/>
	 *                      <br/>
	 * It may be represented as:<br/>
	 *  <br/>
	 * A B <br/>
	 * | / <br/>
	 * Y C <br/>
	 * | / <br/>
	 * X D <br/>
	 * | / <br/>
	 * E <br/>
	 *              <br/><br/>
	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
	 * <br/>                                    
	 * This value represents the number of steps needed to reach the oringinal node which forced the algorithm to create a chain 
	 * (in this case, it is node E).
	 * For example, node E needs 0 steps to reach E. X needs 1 to reach E, and Y needs 2 to reach E.
	 * @param stepsForChainNodeToReachMainNode the stepsForChainNodeToReachMainNode to set
	 */
	public void setStepsForChainNodeToReachMainNode(
			int stepsForChainNodeToReachMainNode) {
		this.stepsForChainNodeToReachMainNode = stepsForChainNodeToReachMainNode;
	}

	/**
	 * @return the predicates that should be considered as parents of resident nodes
	 *         because it is related to a context node that is uncertain. This
	 *         method will return a copy, NOT a reference to the original
	 *         collection. The returned collection is non-null.
	 * 
	 * @see #addPredicateContextNodeParent(ResidentNodePointer)
	 * @see unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils#translateSimpleSSBNNodeListToSSBNNodeList(List, unbbayes.prs.bn.ProbabilisticNetwork)
	 */
	public synchronized Collection<ResidentNodePointer> getPredicateContextNodeParents() {
		if (predicateContextNodeParents == null) {
			return Collections.emptyList();
		}
		return new ArrayList<>(predicateContextNodeParents);
	}

	/**
	 * @param predicateContextNodeParents : the predicates that should be considered
	 *                                    as parents of resident nodes because it is
	 *                                    related to a context node that is
	 *                                    uncertain.
	 * 
	 * @see #addPredicateContextNodeParent(ResidentNodePointer)
	 */
	protected synchronized void setPredicateContextNodeParents(Collection<ResidentNodePointer> predicateContextNodeParents) {
		this.predicateContextNodeParents = predicateContextNodeParents;
	}

	/**
	 * Add a new predicate that should be considered as parents of resident nodes
	 * because it is related to a context node that is uncertain.
	 * 
	 * @param pointer : the predicate -- must be a pointer to a boolean resident
	 *                node.
	 * 
	 * @see #getPredicateContextNodeParents()
	 */
	public synchronized void addPredicateContextNodeParent(ResidentNodePointer pointer) {
		if (predicateContextNodeParents == null) {
			predicateContextNodeParents = new ArrayList<>();
		}
		predicateContextNodeParents.add(pointer);
	}

	/**
	 * Removes a predicate from {@link #getPredicateContextNodeParents()}.
	 * 
	 * @param pointer : the predicate to remove.
	 * 
	 * @see #addPredicateContextNodeParent(ResidentNodePointer)
	 */
	public synchronized boolean removePredicateContextNodeParent(ResidentNodePointer pointer) {
		if (predicateContextNodeParents != null) {
			return predicateContextNodeParents.remove(pointer);
		}
		return false;
	}

	/**
	 * Clears {@link #getPredicateContextNodeParents()}
	 * 
	 * @see #addPredicateContextNodeParent(ResidentNodePointer)
	 * @see #removePredicateContextNodeParent(ResidentNodePointer)
	 */
	public synchronized void clearPredicateContextNodeParent() {
		predicateContextNodeParents = null;
	}

}
