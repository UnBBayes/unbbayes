package unbbayes.prs.mebn.ssbn;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import unbbayes.prs.Edge;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.compiler.Compiler;
import unbbayes.prs.mebn.compiler.ICompiler;
import unbbayes.prs.mebn.compiler.lpd.LpdTableWarning;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.util.Debug;

/**
 * @author Shou Matsumoto
 * @author Laecio Santos
 */
public class SSBNNode implements INode {
	
	// TODO unbbayes.prs.mebn.ssbn.SimpleSSBNNode is already playing a similar role. We should join SimpleSSBNNode and SSBNNode (e.g., wrap SimpleSSBNNode within SSBNNode).
	
	private boolean withoutInfluence;
	private static int count = 0; 
	private int id; 
	
	public enum EvaluationSSBNNodeState{
		NOT_EVALUATED, 
		EVALUATED_BELOW, 
		EVALUATING_BELOW, 
		EVALUATING_UP,
		EVALUATED_COMPLETE 
	}
	
	private EvaluationSSBNNodeState evaluationState = 
		EvaluationSSBNNodeState.NOT_EVALUATED; 
	
	// Private Attributes
	
	private ResidentNode residentNode = null;	// what resident node this instance represents
	private ProbabilisticNode  probabilisticNode = null;	// stores the UnBBayes BN ordinal node which represents this SSBNNode
	
	private List<OVInstance> arguments = null;
	
	private List<OVInstance> argumentsResidentMFrag = null; 	
	private Map<MFrag, List<OVInstance>> argumentsForMFrag = null; //For the same resident node only if node is recursive	
	/**
	 * Every distinct argument list of each MFrag, oldest first (issue #2086): more than one when
	 * this node is a parent through several input nodes of one MFrag (e.g. Z(oP) and Z(oP2) with
	 * oP and oP2 bound to the same entity). {@link #argumentsForMFrag} keeps only one of them.
	 */
	private Map<MFrag, List<List<OVInstance>>> allArgumentsForMFrag = null;
	private MFrag currentlySelectedMFragByTurnArguments = null;	// currently chosen MFrag, by argumentsForMFrag
	
	private boolean isRecursive = false; 
	
	private List<SSBNNode> parents = null;
	private Collection<SSBNNode> children = null; 
	
	private Collection<Entity> actualValues = null; // this is the possible values of this node at that moment 
													// this is useful when this node must provide some values different than the resident nodes' ones
	
	private Entity value = null; //setted when this node is a finding
	
	private List<LinkCase> linkCases;
	private Combinations combinations;
	private NodeSearch search;

	private boolean isUsingDefaultCPT = false;	// checks if this node should use defaultCPT
	
	private String strongOVSeparator = ".";	// When creating names for sets of strong OVs, this string/char separates the compound names. Ex. When separator is ".", ovs = {st,z} -> name= "st.z"
	
	private boolean cptAlreadyGenerated = false; //Indicate if the cpf already was generated
	
	private boolean inCountingChain = false; //Indicate if a counting chain gave the table (#2593)
	
	private ContextFatherSSBNNode contextFatherSSBNNode= null;
	
	private ProbabilisticNetwork probabilisticNetwork = null;
	
	private ResourceBundle resource = 
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());	
	
	private boolean permanent; //Indicate if the node is permanent or only a node test for the search of findings
	
	private String customLPDScript = null;
	
	private Collection<ResidentNodePointer> predicateContextNodeParents;
	
	// Constructors	
	
	/**
	 * Delegate to {@link #SSBNNode(ProbabilisticNetwork, ResidentNode, ProbabilisticNode, boolean)}
	 * with true as its last argument.
	 */
	protected SSBNNode (ProbabilisticNetwork pnet, ResidentNode resident , 
			ProbabilisticNode probNode) {
		this(pnet, resident, probNode, true);
	}
	
	/**
	 * At least one constructor must be visible to its subclasses in order to
	 * allow inheritance. That's why this constructor is protected instead
	 * of private.
	 */
	protected SSBNNode (ProbabilisticNetwork pnet, ResidentNode resident , 
			ProbabilisticNode probNode, boolean update) {
		
		id = count; 
		count++; 
		
		this.argumentsResidentMFrag = new ArrayList<OVInstance>(); 
		this.arguments = new ArrayList<OVInstance>();
		this.parents = new ArrayList<SSBNNode>();
		this.children = new ArrayList<SSBNNode>(); 
		this.residentNode = resident;
		this.argumentsForMFrag = new HashMap<MFrag, List<OVInstance>>(); 
		this.allArgumentsForMFrag = new HashMap<MFrag, List<List<OVInstance>>>();
		
		if (pnet == null) {
			this.probabilisticNetwork = new ProbabilisticNetwork(
					this.resource.getString("DefaultNetworkName") + "_" + System.currentTimeMillis());
		} else {
			this.probabilisticNetwork = pnet;
		}
		
		this.actualValues =  this.residentNode.getPossibleValueListIncludingEntityInstances();
		
		if (probNode == null) {
			this.setProbNode(new ProbabilisticNode(), update);
		}else{
			this.setProbNode(probNode, update);
		}
		
		if (update) {
			updateProbabilisticNodeName(); 
		}
		
		this.setUsingDefaultCPT(false);
		
		if (update) {
			try {
				if (resident.getCompiler() == null) {
					resident.setCompiler(Compiler.getInstance(resident, this));
				}
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(),e);
			}
		}
		
	}
	
	/**
	 *  This class is a temporary representation of a resident random variable instance at ssbn creation step.
	 * Basically, works as a bridge (not a design pattern) between MEBN solid resident node representation (DomainResidentNode)
	 * and the actual ProbabilisticNode on UnBBayes.
	 * @param resident: the resident node this SSBNNode represents
	 * @param probNode: this is useful when we already know which ProbabilisticNode (UnBBayes representation of a node) shall
	 * represent this node once SSBN is generated.
	 * If declared as a finding, probNode will be set to null (the value would be the 1st possible value declared
	 * by its resident node).
	 * @param probabilisticNetwork: the network which probNode should work on. If null, a new one will be created.
	 * @param update : if false, auto update of nodes is disabled in this constructor.
	 * @return a SSBNNode instance.
	 */
	public static SSBNNode getInstance(ProbabilisticNetwork probabilisticNetwork, ResidentNode resident, ProbabilisticNode probNode, boolean update) {
		return new SSBNNode(probabilisticNetwork, resident, probNode, update);
	}
	
	
	public static SSBNNode getInstance (ProbabilisticNetwork probabilisticNetwork,
			ResidentNode resident , ProbabilisticNode probNode){
		
		return new SSBNNode(probabilisticNetwork, resident,probNode);
		
	}
	
	/**
	 *  This class is a temporary representation of a resident random variable instance at ssbn creation step.
	 * Basically, works as a bridge (not a design pattern) between MEBN solid resident node representation (DomainResidentNode)
	 * and the actual ProbabilisticNode on UnBBayes. This is, for now, identical to getInstance(null, resident,null, false)
	 * @param resident: the resident node this SSBNNode represents
	 * @param net: a probabilistic network where the probabilistic node associated with this node will be inserted into.
	 * If null, a new one will be created.
	 * @return a SSBNNode instance.
	 * 
	 */
	public static SSBNNode getInstance (ProbabilisticNetwork net ,ResidentNode resident)  {
		return new SSBNNode(net,resident,null);
	}
	
	public static SSBNNode getInstance (ResidentNode resident)  {
		return new SSBNNode(null,resident,null);
	}

	
	
	
	/**
	 * This unique name is: 
	 * 
	 * name of the node resident + 
	 * name of the instance of the argument 1 + 
	 * _ + name of the instance of the argument 2 +
	 * _ + name of the instance of the argument 3 +
	 * ...
	 * _ + name of the instance of the argument n
	 * 
	 * @param resident
	 * @param list 
	 * @return the unique name (see the rules)
	 */
	public String getUniqueName(){
		return getUniqueNameFor(this.residentNode, this.getArguments()); 
	}
	
	/**
	 * This unique name is: 
	 * 
	 * name of the node resident + 
	 * name of the instance of the argument 1 + 
	 * _ + name of the instance of the argument 2 +
	 * _ + name of the instance of the argument 3 +
	 * ...
	 * _ + name of the instance of the argument n
	 * 
	 * @param resident
	 * @param list 
	 * @return the unique name (see the rules)
	 */
	public static String getUniqueNameFor(ResidentNode resident, Collection<OVInstance> list){
		StringBuilder uniqueName = new StringBuilder(); 
		
		uniqueName.append(resident.getName()); 
		for(OrdinaryVariable ov: resident.getOrdinaryVariableList()){
			OVInstance ovInstance = getArgumentByOrdinaryVariable(list, ov);
			try{
				uniqueName.append("_" + ovInstance.getEntity().getInstanceName());}
			catch(RuntimeException er){
				uniqueName.append("_?"); 
			}
		}
		
		return uniqueName.toString(); 
	}
	
	/**
	 * 
	 * @return a set of OVs that exists as this node's arguments.
	 */
	public Collection<OrdinaryVariable> getOVs () {
		Set<OrdinaryVariable> ovs = new HashSet<OrdinaryVariable>();
		for (OVInstance element : this.arguments) {
			ovs.add(element.getOv());
		}
		return ovs;
	}
	
	
	/**
	 * 
	 * @param ov
	 * @return true if ov is an argument of this node. False otherwise.
	 */
	public boolean hasOV(OrdinaryVariable ov) {
		for (OVInstance element : this.getArguments()) {
			if (element.getOv().equals(ov)) {
				return true;
			}
		}
		return false;
	}
	
	/**
	 * 
	 * @param name: the name to search for.
	 * @param isOVName: true if the search is by the name of OV. False if the search is by
	 * the name of entity instance.
	 * @return true if the node contains that OV (or entity instance) as its argument. False otherwise.
	 */
	public boolean hasOV( String name , boolean isOVName) {
		if (isOVName) {
			for (OVInstance element : this.getArguments()) {
				if (element.getOv().getName().equalsIgnoreCase(name)) {
					return true;
				}
			}
		} else {
			for (OVInstance element : this.getArguments()) {
				if (element.getEntity().getInstanceName().equalsIgnoreCase(name)) {
					return true;
				}
			}
		}
		
		return false;
	}
	
	
	/**
	 * 
	 * @param ordinaryVariables: collection of ordinaryVariables to be found as argument
	 * @return true if the node's argument contains all ordinary variables passed by its arguments.
	 * It will also return false when ovs is invalid (null or having 0 elements)
	 */
	public boolean hasAllOVs(Collection<OrdinaryVariable> ovs) {
		if (ovs == null) {
			return false;
		}
		if (ovs.size() <= 0) {
			return false;
		}
		for (OrdinaryVariable variable : ovs) {
			if (!this.hasOV(variable)) {
				return false;
			}
		}
		return true;
	}
	
	
	/**
	 * 
	 * @param ordinaryVariables: collection of ordinaryVariables to be found as argument
	 * @return true if the node's argument contains all ordinary variables passed by its arguments.
	 * It will also return false when ovs is invalid (null or having 0 elements)
	 */
	public boolean hasAllOVs(OrdinaryVariable... ovs) {
		if (ovs == null) {
			return false;
		}
		if (ovs.length <= 0) {
			return false;
		}
		for (OrdinaryVariable variable : ovs) {
			if (!this.hasOV(variable)) {
				return false;
			}
		}
		return true;
	}
	
	/**
	 * 
	 * @param ovs: array of ordinaryVariables' names to be found as argument
	 * @param isOVName: true to search by OVName. False to search by Entity Instance Name
	 * @return true if the node's argument contains all names passed by its arguments.
	 */
	public boolean hasAllOVs(boolean isOVName, String...ovs) {
		if (ovs == null) {
			return false;
		}
		for (int i = 0; i < ovs.length; i++) {
			if (!this.hasOV(ovs[i],isOVName)) {
				return false;
			}
		}
		return true;
	}
	
	
	/**
	 * Whether one of the other namings of this node's arguments in {@code mFrag} has all the given
	 * ordinary variables (by name, ignoring case). A node that is a parent through several input
	 * nodes of one MFrag, such as Z(oP) and Z(oP2) with oP and oP2 bound to the same entity, has
	 * one naming per input node, but {@link #getArguments()} holds only one of them (issue #2086).
	 * Only a node with more than one naming in {@code mFrag} can match here.
	 *
	 * @param mFrag   the MFrag whose namings to look at (usually the child's)
	 * @param ovNames the names of the ordinary variables
	 * @return true if some naming recorded by {@link #addAlternativeArgumentsForMFrag} has them all
	 */
	public boolean hasAllOVsInAnotherNaming(MFrag mFrag, String... ovNames) {
		if (ovNames == null || mFrag == null) {
			return false;
		}
		List<List<OVInstance>> namings = this.getAllArgumentsForMFrag(mFrag);
		if (namings.size() <= 1) {
			return false;
		}
		for (List<OVInstance> naming : namings) {
			boolean all = true;
			for (String name : ovNames) {
				boolean found = false;
				for (OVInstance argument : naming) {
					if (argument.getOv() != null && argument.getOv().getName().equalsIgnoreCase(name)) {
						found = true;
						break;
					}
				}
				if (!found) {
					all = false;
					break;
				}
			}
			if (all) {
				return true;
			}
		}
		return false;
	}

	/**
	 * Adds an argument. If input is null, NullPointerException should be returned.
	 * It does nothing when entityInstanceName is not null but empty!!
	 * @param ov: ordinal variable associated to this argument
	 * @param entityInstanceName: name of a OV instance (ex. !ST4, !Z0, !T1 ...)
	 */
	public void addArgument(OrdinaryVariable ov, String entityInstanceName) throws SSBNNodeGeneralException {
		
		//TODO put verification if the current argument list is the resident 
		
		if (entityInstanceName.length() <= 0) {
			throw new SSBNNodeGeneralException(); 
		}
	
		OVInstance ovInstance = OVInstance.getInstance( ov, LiteralEntityInstance.getInstance(entityInstanceName , ov.getValueType())); 
		addArgument(ovInstance);
	}
	
	/**
	 * Adds an argument. 
	 * @param ovInstance
	 */
	public void addArgument(OVInstance ovInstance){
			
		this.arguments.add(ovInstance); 
	    this.argumentsResidentMFrag.add(ovInstance); 
	    
	    updateProbabilisticNodeName(); 
	
	}

	
	/**
	 * Adds an argument at a particular position	 * 
	 * It does nothing when entityInstanceName is not null but empty!!
	 * @param ov: ordinal variable associated to this argument
	 * @param entityInstanceName: name of a OV instance (ex. !ST4, !Z0, !T1 ...)
	 * @param pos: position (when argument order is important) to add this argument
	 */
	public void addArgument(OrdinaryVariable ov, String entityInstanceName,  int pos) throws SSBNNodeGeneralException {
		if (entityInstanceName.length() <= 0) {
			return;
		}
		
		OVInstance ovInstance = OVInstance.getInstance( ov, LiteralEntityInstance.getInstance(entityInstanceName , ov.getValueType())); 
		this.arguments.add(pos, ovInstance);
		this.argumentsResidentMFrag.add(pos, ovInstance); 
		
		updateProbabilisticNodeName(); 
	}
	
	/**
	 * Remove all the arguments
	 */
	public void removeAllArguments(){
		this.arguments.clear(); 
		this.argumentsResidentMFrag.clear(); 
		
		updateProbabilisticNodeName(); 
	}
	
	
	
	
	
	/**
	 * This is the same as setting node's actual value as a unique value
	 * 
	 * @param uniqueValue: the unique value this node represents
	 */
	public void setNodeAsFinding(Entity uniqueValue) {
		value = uniqueValue; 	
	}
	
	/**
	 * @return If this node is a finging
	 */
	public boolean isFinding(){
		return (value != null); 
	}
	
	
	/**
	 * This will add a parent to this node. It may check if the resident node
	 * remains consistent. If argument is null, it throws NullPointerException.
	 * The EDGE between the probabilistic nodes is added to the network. 
	 * 
	 * @param parent the node to be added as parent. Its ProbNode will be added as
	 * this ProbNode's parent and, if said so, its resident node will be checked if it is the
	 * expected parent node by this node's resident node.
	 * 
	 * @param isCheckingParentResident true to check if parent's resident node was expected
	 * by child's resident node; false to disable check
	 * 
	 * @throws SSBNNodeGeneralException when parent has no resident node or ProbNode or 
	 * there were inconsistency when isCheckingParentResident was set to true.
	 */
	public void addParent(SSBNNode parent, boolean isCheckingParentResident) throws SSBNNodeGeneralException {
		
		if(getParents().contains(parent)){
			return; //do nothing! already is parent. 
		}
		
		// initial check. Note that if node is finding (probNode==null), then it should not have a parent
		if ((parent.getResident() == null ) || (parent.getProbNode() == null)) {
			throw new SSBNNodeGeneralException(resource.getString("InternalError"));
		}
		
		// perform consistency check
		if (isCheckingParentResident) {
			
			//verify if the parent is in the list of possible parents of the node
			//(resident/input nodes that have a edge to the node)
			ArrayList<Node> expectedParents = this.getResident().getParents();
			boolean isConsistent = false;
			InputNode input = null;
			for (int i = 0; i < expectedParents.size(); i++) {
				if (parent.getResident() == expectedParents.get(i)) {
					isConsistent = true;
					break;
				}
				if (expectedParents.get(i) instanceof InputNode) {
					input = (InputNode)expectedParents.get(i);
					if (input.getResidentNodePointer().getResidentNode() == parent.getResident()) {
						isConsistent = true;
						break;
					}
				}
			}
			if (!isConsistent) {
				throw new SSBNNodeGeneralException("InconsistencyError");
			}
			// check if both probNodes are in a same network
			if (this.getProbNode() != null) {
				if (parent.getProbNode() != null) {
					if (this.getProbabilisticNetwork() != parent.getProbabilisticNetwork()) {
						throw new SSBNNodeGeneralException(this.resource.getString("IncompatibleNetworks"));
					}
				}
			}
		}
		
		//consistency OK: add the node 
		this.getParents().add(parent);
		parent.getChildren().add(this); 
		
		if (this.getProbNode() != null) {
			if (parent.getProbNode() != null){
				Edge edge = new Edge(parent.getProbNode(), this.getProbNode());
				if (this.getProbabilisticNetwork() != null) {
					try {
						this.getProbabilisticNetwork().addEdge(edge);
					} catch (InvalidParentException e) {
						throw new SSBNNodeGeneralException(e.getMessage());
					}
//					AbstractSSBNGenerator.logManager.append("\n");
//					AbstractSSBNGenerator.logManager.append(">>EDGE>> " + edge + " created");
//					BottomUpSSBNGenerator.printAndSaveCurrentNetwork(this);
				}
			}
		}
		
	}
		
	/**
	 * Adds a parent that stands for a number, without an edge: {@link NumberNetwork} decides what the network needs of it (#2595).
	 */
	void addNumberParent(SSBNNode parent) {
		if (!getParents().contains(parent)) {
			getParents().add(parent);
			parent.getChildren().add(this);
		}
	}

	/** @return see {@link SimpleSSBNNode#isWithoutInfluence()} */
	public boolean isWithoutInfluence() {
		return withoutInfluence;
	}

	void setWithoutInfluence(boolean withoutInfluence) {
		this.withoutInfluence = withoutInfluence;
	}

	/** Points to another node in another network that is the same as this one's, without changing either (#2595). */
	void setNodeInNetwork(ProbabilisticNode node, ProbabilisticNetwork network) {
		this.probabilisticNode = node;
		this.probabilisticNetwork = network;
	}

	/**
	 * Remove all parents of the ssbnnode. 
	 * The references of the probabilistic nodes will be updated. 
	 *
	 */
	public void removeAllParents(){
		List<SSBNNode> aux = new ArrayList<SSBNNode>();
		aux.addAll(this.getParents()); 
		
		for(SSBNNode node: aux){
			this.removeParent(node); 
			node.getChildren().remove(this); 
		}
		
		removeContextFatherSSBNNode(); 
	}
	
	protected void removeParent(SSBNNode parent) {
		
		this.getParents().remove(parent);
		parent.getChildren().remove(this); 
		
		if (this.getProbNode() != null) {
			this.getProbNode().getParents().remove(this.getProbNode());
			
			Edge edge = this.getProbabilisticNetwork().getEdge(parent.getProbNode(), this.getProbNode()); 
			this.getProbabilisticNetwork().removeEdge(edge); 
		
		}
		
		// TODO solve dangling references
	}
	
	
	protected void removeParentByName(String name) {
		if (name == null) {
			return;
		}
		Collection<SSBNNode> parents = this.getParents();
		Collection<SSBNNode> removingNodes = new ArrayList<SSBNNode>();
		for (SSBNNode node : parents) {
			if (node.getName().equalsIgnoreCase(name)) {
				// we do not remove directly because of concurrent modification exception
				removingNodes.add(node);
			}
		}
		parents.removeAll(removingNodes);
		for(SSBNNode parent: removingNodes){
			parent.getChildren().remove(this); 
		}
	}
	
	
	/**
	 * 
	 * @param ovNames: names of the strong ovs
	 * @param isExactMatch: true if "only" the ovs passed by arguments should be considered (nothing more than). False
	 * if "at least" those passed by argument should be considered.
	 * @return a collection of SSBNNode which contains ONLY the ovs passed by the arguments.
	 * If invalid argument was passed, then it will return an empty collection (size = 0)
	 */
	public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch, String...ovNames ) {
		Collection<SSBNNode> parents = new ArrayList<SSBNNode>();
		if (ovNames == null) {
			return parents;
		}
		if (ovNames.length <= 0) {
			return parents;
		}
//		if (this.isFinding) {
//			return parents;
//		}
		
		// auxiliar variables to translate ov names between different MFrags
		String[] translatedOvNames = null;
		Map<SSBNNode, InputNode> parentsInputMap = this.getParentsInputMap();
		
		for (SSBNNode parent : this.parents) {
			
			// tests if this parent was an input node
			InputNode parentInput = parentsInputMap.get(parent);
			if (this.getResident().getMFrag().equals(parent.getCurrentlySelectedMFragByTurnArguments())
					|| parentInput == null) {

				// it was not an input node or we are evaluating the same mfrag. No need to name conversion
				translatedOvNames = ovNames;
			} else {
				// it was an input node and we are referencing another mfrag. We need to convert names to the bound OV names
				translatedOvNames = ovNames.clone();	// initialization
				for (int i = 0; i < ovNames.length; i++) {
					try{
						translatedOvNames[i] = parentInput.getOrdinaryVariableBoundToResidentNode(ovNames[i]).getName();
					} catch (NullPointerException npe) {
						// Expected issue. Do nothing
						Debug.println(this.getClass(),parentInput.toString() + ", ov = " + ovNames[i], npe);
					}
				}
			}
			
			if (parent.hasAllOVs(true, translatedOvNames)
					// a parent through several input nodes of this MFrag has one naming per input
					// node; any of them can be the one an "if any" clause names (issue #2086)
					|| (translatedOvNames == ovNames
							&& parent.hasAllOVsInAnotherNaming(this.getResident().getMFrag(), ovNames))) {
				if (isExactMatch) {
					if (parent.getOVs().size() == translatedOvNames.length) {
						parents.add(parent);
					}
				} else {
					parents.add(parent);
				}
			} else if (parent.getArguments().isEmpty() && !isExactMatch) {
				// nodes with no arguments should match any weak OV
				parents.add(parent);
			}
		}
		return parents;
	}
	
	
	/**
	 * 
	 * @param setOfOV: set of strong ovs
	 * @param isExactMatch: true if "only" the ovs passed by arguments should be considered (nothing more than). False
	 * if "at least" those passed by argument should be considered.
	 * @return a collection of SSBNNode which contains ONLY the ovs passed by the arguments
	 * If invalid argument was passed, then it will return an empty collection (size = 0)
	 */
	public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch, Collection<OrdinaryVariable> setOfOV) {
		
		if (setOfOV == null || setOfOV.size() <= 0) {
			return new ArrayList<SSBNNode>(0);
		}
		
		List<String> ovNames = new ArrayList<String>();
		for (OrdinaryVariable ov : setOfOV) {
			ovNames.add(ov.getName());
		}
			
		return this.getParentSetByStrongOV(isExactMatch, ovNames.toArray(new String[ovNames.size()]));
		
//		Collection<SSBNNode> parents = new ArrayList<SSBNNode>();
//		if (setOfOV == null) {
//			return parents;
//		}
////		if (this.isFinding) {
////			return parents;
////		}
//		for (SSBNNode parent : this.parents) {
//			if (parent.hasAllOVs(setOfOV)) {
//				if (isExactMatch) {
//					if (parent.getOVs().size() == setOfOV.size()) {
//						parents.add(parent);
//					}	
//				} else {
//					parents.add(parent);
//				}
//							
//			}
//		}
//		return parents;
	}
	
	/**
	 * 
	 * @param setOfOV: set of strong ovs
	 * @param isExactMatch: true if "only" the ovs passed by arguments should be considered (nothing more than). False
	 * if "at least" those passed by argument should be considered.
	 * @return a collection of SSBNNode which contains ONLY the ovs passed by the arguments
	 * If invalid argument was passed, then it will return an empty collection (size = 0)
	 */
	public Collection<SSBNNode> getParentSetByStrongOV(boolean isExactMatch,OrdinaryVariable... setOfOV) {
		if (setOfOV == null || setOfOV.length <= 0) {
			return new ArrayList<SSBNNode>(0);
		}
		String[] ovNames = new String[setOfOV.length];
		for (int i = 0; i < setOfOV.length; i++) {
			if (setOfOV[i] != null) {
				ovNames[i] = setOfOV[i].getName();
			}
		}
		
		return this.getParentSetByStrongOV(isExactMatch, ovNames);
		
//		Collection<SSBNNode> parents = new ArrayList<SSBNNode>();
//		if (setOfOV == null) {
//			return parents;
//		}
//		if (setOfOV.length <= 0) {
//			return parents;
//		}
////		if (this.isFinding) {
////			return parents;
////		}
//		for (SSBNNode parent : this.parents) {
//			if (parent.hasAllOVs(setOfOV)) {
//				if (isExactMatch) {
//					if (parent.getOVs().size() == setOfOV.length) {
//						parents.add(parent);
//					}	
//				} else {
//					parents.add(parent);
//				}
//				
//			}
//		}
//		return parents;
	}
	
	
	/**
	 * "Automagically" sets up a list containing SSBNNodes by strong ov's, considering weak OVs.
	 * Basically, looks for parents w/ only strongOVs as arguments plus parents w/ only strongOVs and
	 * weak ones
	 * @param setOfOV: set of strong ovs
	 * @return a list of SSBNNode 
	 * If invalid argument was passed, then it will return an empty collection (size = 0)
	 */
	public List<SSBNNode> getParentSetByStrongOVWithWeakOVCheck(String...strongOVs) {
		
		List<SSBNNode> ret = new ArrayList<SSBNNode>();
		// checks...
//		if (this.isFinding) {
//			return ret;
//		}
		if (strongOVs == null) {
			return ret;
		}
		if (strongOVs.length <= 0) {
			return ret;
		}
		
		// Extra rule: if only 1 strongOV is passed and its NOT a strong OV (it's ordenable), then return all parents
		if (strongOVs.length == 1) {
			OrdinaryVariable ov = this.getResident().getMFrag().getOrdinaryVariableByName(strongOVs[0]);
			if (ov != null) {
				if (ov.getValueType().hasOrder()) {
					return new ArrayList<SSBNNode>(this.getParents());
				}
			}
		}
		
		//	copy  strongOV
		ArrayList<String> strongOVList = new ArrayList<String>();
		for (String ovname : strongOVs) {
			strongOVList.add(ovname);
		}
		
		//	extracts weak OVs names at parents
		// TODO optimize to prevent redundant reading...
		List<String> weakOVs = new ArrayList<String>(this.getParentsWeakOVNames());
		
		// removes weak OVs from strong OVs
		strongOVList.removeAll(weakOVs);
		
		
		// first, obtain a list of parents containing only those strong OVs
		ret.addAll(this.getParentSetByStrongOV(true, strongOVList.toArray(new String[strongOVList.size()])));
		
		
		// adds parents with strongOVs + weakOVs
		for (String weakov : weakOVs) {			
			for (int i = weakOVs.indexOf(weakov); i < weakOVs.size(); i++) {
				@SuppressWarnings("unchecked")
				ArrayList<String> aux = (ArrayList<String>)strongOVList.clone();
				aux.add(weakOVs.get(i));
				ret.addAll(this.getParentSetByStrongOV(true, aux.toArray(new String[aux.size()])));
			}
			strongOVList.add(weakov);			
		}
		
		
		return ret;
	}
	
	/**
	 * Extracts a set of all weak Ordinal Variables within
	 * parent's arguments.
	 * If a parent is expected to be an input node, it uses the OV's from
	 * the input node, not at the correspondent resident node.
	 * @return Not null value - A set of names of all weak ordinal variables within parents.
	 */
	public Set<String> getParentsWeakOVNames() {
		Set<String> weakOVs = new HashSet<String>();
		
		// this map is used to test if a parent is expected to be an input node.
		// if so, we must take care of names for OVs, since they may change between different MFrags.
		Map<SSBNNode,InputNode> inputParentsMap = this.getParentsInputMap();
		
		for (SSBNNode parent : this.getParents()) {
			InputNode input = inputParentsMap.get(parent);
			if (this.getResident().getMFrag().equals(parent.getCurrentlySelectedMFragByTurnArguments())
					|| input == null) {
				// this node was not an input or we are dealing with same MFrag
				// use default behavior
				for (OVInstance ovi : parent.getArguments()) {
					if (ovi.getEntity().getType().hasOrder()) {
						weakOVs.add(ovi.getOv().getName());
					}
				}
			} else {
				// this node is an input node
				// take extra care for OV naming conversion
				if (input.getOrdinaryVariableList() != null) {
					for (OrdinaryVariable ov : input.getOrdinaryVariableList()) {
						if (ov.getValueType().hasOrder()) {
							weakOVs.add(ov.getName());
						}
					}
				}
			} 
		}
		
		
		return weakOVs;
	}

	/**
	 * Lists parent nodes which were originally an input node.
	 * In other words, given parent P of this node, if P was an
	 * input node before this node was converted to a SSBNNode, then
	 * this method will return P within this list.
	 * 
	 * Please, note that parent's OV names are mostly read from their original resident nodes,
	 * not from input node, so, the expected name might be different.
	 * 
	 * Example: 
	 * 			If my MFrag has the following node (THIS) ant its parent (PARENT) as an input node: 
	 * 					THIS(VAR) <- PARENT(VAR) 
	 * 			And if PARENT is declared at its original MFrag as following:
	 * 					PARENT(VAR2)
	 * 			The name of the ordinary variable for PARENT might come VAR2 instead of VAR.
	 * 
	 * @return : a map containing of all parent nodes which were once a input node as a key and its
	 * 			original input node.
	 * related to this SSBNNode. It is a non-nullable return.
	 */
	public Map<SSBNNode,InputNode> getParentsInputMap(){
		
		Map<SSBNNode,InputNode> ret = new HashMap<SSBNNode,InputNode>(); // return
		
		List<InputNode> inputList = this.getResident().getParentInputNodesList(); // list of all expected input nodes
		if (inputList == null || inputList.size() <= 0) {
			return ret;
		}
		
		// extracting resident nodes from input nodes
		Map<ResidentNode,InputNode> pointingResidentMap = new HashMap<ResidentNode,InputNode>();	// list of resident nodes pointed by input List
		for (InputNode inputNode : inputList) {
			pointingResidentMap.put(inputNode.getResidentNodePointer().getResidentNode(),inputNode);
		}
		
		
		// extracting parent SSBNNodes from ResidentNodes
		if (this.getParents() != null) {
			for (SSBNNode parent : this.getParents()) {
				if (pointingResidentMap.containsKey(parent.getResident())) {
					ret.put(parent,pointingResidentMap.get(parent.getResident()));
				}
			}
		}
		
		
		return ret;
	}

//	/**
//	 * "Automagically" sets up a map containing SSBNs by strong ov's, considering anything but argument as strong variables.
//	 * @param weakOV anything but these ovs will be considered as "strong"
//	 * @return a map containing a set name (which would be strong ov names separated by dots) and parent SSBNNodes containing such ovs as arguments.
//	 */
	/*public Map<String, SSBNNode> getParentMapByWeakOV(String...weakOVNames) {
		// TODO implement this if necessary
	}*/
	
	
	
	/**
	 * @return an entity's name as a node's name has it: a full address, such as an OWL entity's {@code http://site/onto#ST1}, is cut to what
	 *         follows its {@code #}. Any other name is kept whole: {@code #} is a sign of a name like any other (#4424)
	 */
	public static String localName(String entity) {
		int hash = entity.indexOf('#');
		return hash >= 0 && entity.lastIndexOf(':', hash) >= 0 ? entity.substring(hash + 1) : entity;
	}

	/**
	 * Returns the name of the node -> which is the same of resident's and
	 * its current arguments (entity instances) separated by underscore, with no
	 * spaces. E.g. HarmPotential_ST4_T0
	 */
	public String getName() {
		
		String name = new String(this.residentNode.getLabel());
		name = name.replaceFirst("\\(.*\\)", "");	// remove content of parenthesis
		name += "_";
		for (OVInstance ovi : this.getArguments()) {
			if (name.charAt(name.length() - 1) != '(') {
				name += "_";
			}
			
			name += localName(ovi.getEntity().getInstanceName());
		}
		name += "";
		
		//name +=" [id=" + id + "] P=" + permanent; 
		
		return name;
		
	}
	
	/**
	 * Returns the name of the node -> which is the same of resident's and
	 * its current arguments (entity instances) between parentheses, with no
	 * spaces. E.g. HarmPotential(ST4,T0)
	 */
	public String getDescription() {
		
		String name = new String(this.residentNode.getName());
		name += "(";
		for (OVInstance ovi : this.getArguments()) {
			if (name.charAt(name.length() - 1) != '(') {
				name += ",";
			}
			name += ovi.getEntity().getInstanceName();
		}
		name += ")";
		
		//name +=" [id=" + id + "] P=" + permanent; 
		
		return name;
		
	}

	/**
	 * If node is a finding, it will return a single value (a collection w/ only 1 value)
	 * @return the actualValues: node's possible values known at that moment. It might be
	 * different than resident node's ones. It might be a single value, when a finding is present.
	 * Obviously, it may be a list of entity instances.
	 * 
	 * @author Shou Matsumoto
	 * @since 08-09-2009
	 * 	Fixed it to return a single value when it is known to be a finding.
	 * 	This issue was failing to pass the JUnit test.
	 */
	public Collection<Entity> getActualValues() {
		if (this.getProbNode() == null) {			
			ArrayList<Entity> ret = new ArrayList<Entity>();
//			ret.add(this.actualValues.iterator().next());
			ret.add(this.value);
			return ret;
		} else {
			return actualValues;	
		}
	}

	/**
	 * @param actualValues the actualValues to set
	 */
	public void setActualValues(Collection<Entity> actualValues) {
		this.actualValues = actualValues;
	}

	/**
	 * @return the arguments
	 */
	public Collection<OVInstance> getArguments() {
		return arguments;
	}

	/**
	 * @return the arguments (do the same of the method getArguments() but return a List)
	 */
	public List<OVInstance> getArgumentsAsList() {
		List<OVInstance> listArguments = new ArrayList<OVInstance>(); 
        listArguments.addAll(getArguments()); 
        return listArguments;
	}
	
	public OVInstance getArgumentByOrdinaryVariable(OrdinaryVariable ov){
		for(OVInstance instance: getArguments()){
			if(instance.getOv().equals(ov)){
				return instance; 
			}
		}
		return null;
	}
	
	public static OVInstance getArgumentByOrdinaryVariable(Collection<OVInstance> instances, 
			OrdinaryVariable ov){
		
		for(OVInstance instance: instances){
			if(instance.getOv().equals(ov)){
				return instance; 
			}
		}
		return null;
	}
	
	public void delete(){
		probabilisticNetwork.removeNode(this.getProbNode()); 
	}

	/**
	 * @return whether this node has a counting chain (#2593): its table is already there and has the last helper node of the chain as its
	 *         only parent, while {@link #getParents()} still gives the parents of the model
	 */
	public boolean isInCountingChain() {
		return inCountingChain;
	}

	/** @param inCountingChain see {@link #isInCountingChain()} */
	void setInCountingChain(boolean inCountingChain) {
		this.inCountingChain = inCountingChain;
	}

	public ContextFatherSSBNNode getContextFatherSSBNNode() {
		return contextFatherSSBNNode;
	}

	/**
	 * O nó de contexto será adicionado como pai e será acrescentado um arco
	 * entre o probabilistic node do contextFatherSSBNNode e o probabilistic node
	 * deste nó (SSBNNode). 
	 * @param contextFatherSSBNNode
	 * @throws InvalidParentException when the parent is the wrong type for the child.
	 */
	public void setContextFatherSSBNNode(ContextFatherSSBNNode contextFatherSSBNNode) throws InvalidParentException {
		this.contextFatherSSBNNode = contextFatherSSBNNode;
		
		if (this.getProbNode() != null) {
			//this.getProbNode().addParent(parent.getProbNode());
			if (contextFatherSSBNNode.getProbNode() != null){
				Edge edge = new Edge(contextFatherSSBNNode.getProbNode(), this.getProbNode());
				if (this.getProbabilisticNetwork() != null) {
					this.getProbabilisticNetwork().addEdge(edge);
				}
			}
		}
	}
	
	public void removeContextFatherSSBNNode(){
		if(this.contextFatherSSBNNode != null){
			
			if (this.getProbNode() != null) {
				
				Edge edge = this.getProbabilisticNetwork().getEdge(this.contextFatherSSBNNode.getProbNode(), this.getProbNode()); 
				this.getProbabilisticNetwork().removeEdge(edge); 
			
			}
		}
	}

	
	
	
	//------------------- ORDINARY METHODS --------------------------------

	/**
	 * Set arguments for the resident node. 
	 * @param arguments the arguments to set
	 */
	public void setArguments(List<OVInstance> arguments) {
		this.arguments = arguments;
		this.argumentsResidentMFrag = arguments; 
	}

	/**
	 * @return the isUsingDefaultCPT
	 */
	public boolean isUsingDefaultCPT() {
		return isUsingDefaultCPT 
				// backward compatibility: use default distribution
				// if the entire MFrag is set to do so.
				|| residentNode.getMFrag().isUsingDefaultCPT();
	}

	/**
	 * Adds a note which determines this mode must (or not) use its default CPT distribution. It also adds a note for
	 * nodes from its MFrag.
	 * @param isUsingDefaultCPT the isUsingDefaultCPT to set
	 * 
	 * @see MFrag#setAsUsingDefaultCPT(boolean)
	 */
	public void setUsingDefaultCPT(boolean isUsingDefaultCPT) {
//		residentNode.getMFrag().setAsUsingDefaultCPT(isUsingDefaultCPT);
		this.isUsingDefaultCPT = isUsingDefaultCPT;
	}

	/**
	 * @return the parents
	 */
	public List<SSBNNode> getParents() {
		return parents;
	}

	/**
	 * This method sets a parent without checking structure consistency. Be careful when using this.
	 * @param parents the parents to set
	 */
	public void setParents(List<SSBNNode> parents) {
		this.parents = parents;
	}

	/**
	 * @return the probNode. Null if it should be a finding
	 */
	public ProbabilisticNode getProbNode() {
		return probabilisticNode;
	}
	
	/**
	 * Calls {@link #setProbNode(ProbabilisticNode, boolean)}
	 * with true as second argument.
	 */
	public void setProbNode(ProbabilisticNode probNode) {
		this.setProbNode(probNode, true);
	}
	
	
	/**
	 * Setting a probNode to null is the same of declaring it as a finding 
	 * (the value should be the 1st possible value declared by its resident node). 
	 * The new probNode should not have parents.
	 * 
	 * Note: this method set the name of the probNode (use the ssbnNode attributes for 
	 * this) and add the node in the probabilistic network
	 * 
	 * @param probNode the ProbabilisticNode (UnBBayes node representation) to set
	 * @param update : if false, the content of probNode will not be automatically updated.
	 */
	public void setProbNode(ProbabilisticNode probNode, boolean update) {
		
		// TODO treat parents and dangling references
		if (update && this.probabilisticNode != null) {
			this.getProbabilisticNetwork().removeNode(this.probabilisticNode);
		}
		this.probabilisticNode = probNode;
		
		if (update) {
			List<String> listStates = new ArrayList<String>(); 
			
			if (this.getResident() != null) {
				
				for (Entity entity : this.actualValues) {
					listStates.add(entity.getName()); 
				}
			}
			
			this.fillProbNodeStates(listStates);
			
			if (this.probabilisticNode != null) {
				updateProbabilisticNodeName(); 
				// by name: the network takes one node of each name, and may already hold another object for this one
				if (this.getProbabilisticNetwork().getNode(this.probabilisticNode.getName()) == null) {
					this.getProbabilisticNetwork().addNode(this.probabilisticNode);
				}
			}
		}
	}

	/**
	 * @return the DomainResidentNode this node represents
	 */
	public ResidentNode getResident() {
		return residentNode;
	}

	/**
	 * When creating names for sets of strong OVs, this string/char separates the compound names.
	 * Ex. When separator is ".", ovs = {st,z} -> name= "st.z"
	 * @return the strongOVSeparator
	 */
	public String getStrongOVSeparator() {
		return strongOVSeparator;
	}

	/**
	 * When creating names for sets of strong OVs, this string/char separates the compound names.
	 * Ex. When separator is ".", ovs = {st,z} -> name= "st.z"
	 * @param strongOVSeparator the strongOVSeparator to set
	 */
	public void setStrongOVSeparator(String strongOVSeparator) {
		this.strongOVSeparator = strongOVSeparator;
	}

	/**
	 * Obtains the compiler to be used by this ssbn node.
	 * This is just a delegator to {@link #getResident()}.
	 * @see {@link ResidentNode#getCompiler()}
	 * @return the current compiler
	 */
	public ICompiler getCompiler() {
		if (this.getResident() != null) {
			return this.getResident().getCompiler();
		}
		return null;
	}

	/**
	 * Sets which compiler class we should use to parse pseudocode and generate CPT.
	 * This is just a delegator to {@link #getResident()}
	 * @param compiler: the compiler to set
	 * @see {@link ResidentNode#setCompiler(ICompiler)}
	 */
	public void setCompiler(ICompiler compiler) {
		if (this.getResident() == null) {
			return;
		}
		this.getResident().setCompiler(compiler);
	}

	/**
	 * @return the probabilisticNetwork
	 */
	public ProbabilisticNetwork getProbabilisticNetwork() {
		return probabilisticNetwork;
	}
	
	public String toString(){
		String ret = "null";
		if (residentNode != null) {
			ret = residentNode.getName(); 
		}
		
		ret+="(";
		if (arguments != null) {
			for(OVInstance instance: arguments){
				ret+= instance.toString();
			}
		}
		ret+=")";
		
		if(value != null){
			ret+= " [F] ";
		}
		
		ret +=" [id=" + id + "]P=" + permanent; 
		
		return ret;  
	}
	
	/* (non-Javadoc)
	 * @see java.lang.Object#equals(java.lang.Object)
	 */
	@Override
	public boolean equals(Object obj) {
		if (obj == null) {
			return false;
		}
		if (obj instanceof INode) {
			INode node = (INode) obj;
			return this.getName().equals(node.getName());
		}
		return super.equals(obj);
	}

	public boolean isCptAlreadyGenerated() {
		return cptAlreadyGenerated;
	}

	public void setCptAlreadyGenerated(boolean cptAlreadyGenerated) {
		this.cptAlreadyGenerated = cptAlreadyGenerated;
	}

	public Collection<SSBNNode> getChildren() {
		return children;
	}

	public boolean isPermanent() {
		return permanent;
	}

	public void setPermanent(boolean permanent) {
		this.permanent = permanent;
	}

	public EvaluationSSBNNodeState getEvaluationState() {
		return evaluationState;
	}

	public void setEvaluationState(EvaluationSSBNNodeState evaluationState) {
		this.evaluationState = evaluationState;
	}

	public Entity getValue() {
		return value;
	}

	public void setValue(Entity value) {
		this.value = value;
	}

	public static int getCount() {
		return count;
	}

	public static void setCount(int count) {
		SSBNNode.count = count;
	}

	public int getId() {
		return id;
	}

	public void setId(int id) {
		this.id = id;
	}

	
	
	//------------------- PRIVATE METHODS --------------------------------
	
	private void updateProbabilisticNodeName(){
		if (this.getProbNode() != null) {
			this.getProbNode().setName(getName());
			this.getProbNode().setDescription(getDescription());
		}
	}
	
//	private String getNameByDots(String...names) {
//		String dotName = new String(names[0]);
//		for (int i = 1; i < names.length; i++) {
//			dotName.concat("." + names[i]);
//		}
//		return dotName;
//	}
	
//	private String getNameByDots(Collection<OrdinaryVariable> ovs) {
//		OrdinaryVariable[] ovArray = new OrdinaryVariable[ovs.size()];
//		int i = 0;
//		for (OrdinaryVariable variable : ovs) {
//			ovArray[i] = variable;
//			i++;
//		}
//			
//		String dotName = new String(ovArray[0].getName());
//		for (i = 1; i < ovArray.length; i++) {
//			dotName+= ("." + ovArray[i].getName());
//		}
//		return dotName;
//	}
	
//	private boolean isAllValuesBelow(int value, int[] vector) {
//		for (int i = 0; i < vector.length; i++) {
//			if(vector[i] >= value) {
//				return false;
//			}
//		}
//		return true;
//	}
	
//	private int factorial(int n) {
//		int ret = 1;
//		for (int i = 1; i <= n; i++) {
//			ret *= i;
//		}
//		return ret;
//	}
	
//	private int combination(int n , int by) {
//		if (n < by) {
//			return 1;
//		}
//		return (factorial(n) / (factorial(by)*factorial(n-by)));
//	}
	
//	private Collection<Collection<OrdinaryVariable>> getOVCombination(int byHowMany, OrdinaryVariable... ovs ){
//		
//		Collection<Collection<OrdinaryVariable>> ret = new ArrayList<Collection<OrdinaryVariable>>();
//		if (byHowMany <= 0) {
//			return ret;
//		}
//		if (byHowMany > ovs.length) {
//			return ret;
//		}
//		
//		OrdinaryVariable[] ovArray = (OrdinaryVariable[])ovs;
//		int[] indexes = new int[byHowMany];
//		
//		for (int i = 0; i < indexes.length; i++) {
//			indexes[i] = i;
//		}
//		
//		Collection<OrdinaryVariable> tempOVs = null;
//		//while (indexes[0] <= ovArray.length - indexes.length)
//		int combination = this.combination(ovArray.length, byHowMany);
//		for (int i = 0; i < combination; i++) {
//			
//			tempOVs = new ArrayList<OrdinaryVariable>();
//			for (int j = 0; j < indexes.length; j++) {
//				tempOVs.add(ovArray[indexes[j]]);
//			}
//			ret.add(tempOVs);
//			
//			indexes[indexes.length - 1]++;
//			for (int j = indexes.length - 2; j >= 0; j--) {
//				if (indexes[j + 1] > ovArray.length - (indexes.length - (j+1))) {
//					if (indexes[j] + 1 < indexes[j + 1]) {
//						indexes[j]++;
//						for (int k = j + 1; k < indexes.length; k++) {
//							indexes[k] = indexes[k-1] + 1;
//						}
//						
//					}
//				}
//			}
//		}
//		return ret;
//	}
	
//	private Collection<Collection<OrdinaryVariable>> getOVCombination(int byHowMany, Collection<OrdinaryVariable> ovs ) {
//		OrdinaryVariable[] array = new OrdinaryVariable[ovs.size()];
//		int i = 0;
//		for (OrdinaryVariable ov : ovs) {
//			array[i] = ov;
//			i++;
//		}
//		return this.getOVCombination(byHowMany, array);
//	}
	
	
//	private Collection<OrdinaryVariable> getAllParentsOV() {
//		Set<OrdinaryVariable> ovs = new HashSet<OrdinaryVariable>();
//		for (SSBNNode parent : this.getParents()) {
//			ovs.addAll(parent.getOVs());
//		}
//		return ovs;
//	}

	
	private void fillProbNodeStates(List<String> stateList) {
		if (this.getProbNode() == null) {
			return;
		}
		
		if (stateList.isEmpty() && this.getResident() != null && this.getResident().getNumber() != null) {
			this.getProbNode().appendState("number"); // until its steps are known: a table needs a state (#2595)
		}
		for(String state: stateList){
			this.getProbNode().appendState(state);
		}

		if (this.getProbNode().getProbabilityFunction() != null) {
			this.getProbNode().getProbabilityFunction().addVariable(this.getProbNode());
		}
	}

	public void setChildren(Collection<SSBNNode> children) {
		this.children = children;
	}
	
	/** @return which entities belong together in the sets of its script (#4192); null if all do, or if no set has two variables */
	public Combinations getCombinations() {
		return combinations;
	}

	public void setCombinations(Combinations combinations) {
		this.combinations = combinations;
	}

	/** @return the parts of the table, one for each combination of the unknown links (#4173); null if no link is unknown */
	public List<LinkCase> getLinkCases() {
		return linkCases;
	}

	/** @return the parents that a search through unknown links finds, with the helper nodes that say which ones count (#4183); null if there are none */
	public NodeSearch getSearch() {
		return search;
	}

	void setSearch(NodeSearch search) {
		this.search = search;
	}

	void setLinkCases(List<LinkCase> linkCases) {
		this.linkCases = linkCases;
	}

	/** Replaces all namings of the arguments in this MFrag; {@link #turnArgumentsForMFrag(MFrag)} selects the last one. */
	void setAllArgumentsForMFrag(MFrag mFrag, List<List<OVInstance>> namings) {
		allArgumentsForMFrag.put(mFrag, new ArrayList<List<OVInstance>>(namings));
		if (namings.isEmpty()) {
			argumentsForMFrag.remove(mFrag);
		} else {
			argumentsForMFrag.put(mFrag, namings.get(namings.size() - 1));
		}
	}

	public void setRecursiveOVInstanceList(List<OVInstance> listOVInstanceInputNode){
		
		isRecursive = true; 
		argumentsForMFrag.put(this.getResident().getMFrag(), listOVInstanceInputNode); 
	
	}
	
	/**
	 * @param mFrag
	 * @param listArgumentsOfMFrag
	 */
	public void addArgumentsForMFrag(MFrag mFrag, List<OVInstance> listArgumentsOfMFrag) {

		// check if this is direct recursive parent
		// (i.e., the direct parent is an instance of the current resident node)
		if (mFrag != null
				// the new MFrag should be the same if this is direct recursive
				&& mFrag.equals(this.getResident().getMFrag())
				// the arguments should be different if this is direct recursive
				&& !(new HashSet<OVInstance>(this.argumentsResidentMFrag)
						.equals(new HashSet<OVInstance>(listArgumentsOfMFrag)))) {
			// We are trying to set arguments that are different to the
			// resident's one, but we're using the same MFrag it indicates
			// that this SSBN node is "immediate recursive"
			// (an input node referencing a resident node within the same MFrag)
			// we must actively set it as recursive
			this.setRecursiveOVInstanceList(listArgumentsOfMFrag);
			return;
		}

		argumentsForMFrag.put(mFrag, listArgumentsOfMFrag);
		addAlternativeArgumentsForMFrag(mFrag, listArgumentsOfMFrag);
	}

	/**
	 * Records one more way this node's arguments are named in {@code mFrag}, without changing the
	 * arguments that {@link #turnArgumentsForMFrag(MFrag)} selects. A node that is a parent through
	 * two input nodes of one MFrag has one argument list per input node (issue #2086); the CPT
	 * compiler offers the node's value under each of them, so an {@code if any} clause on either
	 * ordinary variable finds it.
	 *
	 * @param mFrag     the MFrag (usually the child's) where the arguments are named so
	 * @param arguments the arguments, in the order of the resident node's ordinary variables;
	 *                  ignored if null or already recorded for {@code mFrag}
	 */
	public void addAlternativeArgumentsForMFrag(MFrag mFrag, List<OVInstance> arguments) {
		if (mFrag == null || arguments == null) {
			return;
		}
		List<List<OVInstance>> all = allArgumentsForMFrag.get(mFrag);
		if (all == null) {
			all = new ArrayList<List<OVInstance>>();
			allArgumentsForMFrag.put(mFrag, all);
		}
		if (!all.contains(arguments)) {
			all.add(new ArrayList<OVInstance>(arguments));
		}
	}

	/**
	 * Every distinct argument list recorded for {@code mFrag}, oldest first: one per input node
	 * this node is a parent through in that MFrag (issue #2086).
	 *
	 * @return the lists; empty, never null, if none was recorded
	 */
	public List<List<OVInstance>> getAllArgumentsForMFrag(MFrag mFrag) {
		List<List<OVInstance>> all = allArgumentsForMFrag.get(mFrag);
		return all == null ? java.util.Collections.<List<OVInstance>>emptyList()
				: java.util.Collections.unmodifiableList(all);
	}
	
	/**
	 * Clears the currently stored map of arguments for a given
	 * MFrag. Use it to reset.
	 * @see #addArgumentsForMFrag(MFrag, List)
	 * @see #turnArgumentsForMFrag(MFrag)
	 */
	public void clearArgumentsForMFrag() {
		this.argumentsForMFrag.clear();
		this.allArgumentsForMFrag.clear();
	}
	
	/**
	 * Turn the arguments of the SSBNNode for the arguments that it should 
	 * have in the given mFrag
	 * 
	 * @return TRUE if the arguments changed with success
	 *         FALSE if don't have arguments for the MFrag (the arguments isn't 
	 *         changed). 
	 *         
	 * @deprecated This is wrong, because it fails when there are 2 or more 
	 *             input nodes (of same domain resident node) in the same MFrag.
	 */
	public void turnArgumentsForMFrag(MFrag mFrag) throws MEBNException{
		
		if(mFrag.equals(this.getResident().getMFrag())){
			if(isRecursive){
				arguments = argumentsForMFrag.get(mFrag);
				this.setCurrentlySelectedMFragByTurnArguments(mFrag);
			}else{
				arguments = argumentsResidentMFrag;
			}
		}
		else{
			List<OVInstance> argumentsTemp = argumentsForMFrag.get(mFrag); 
			if(argumentsTemp != null){
				arguments = argumentsTemp; 
				this.setCurrentlySelectedMFragByTurnArguments(mFrag);
			}else{
				throw new MEBNException("Problem search for the arguments of MFrag!"); 
			}
		}
	}
	
//NEW CODE	
	public List<OVInstance> getArgumentsForMFrag(MFrag mFrag){
		return argumentsForMFrag.get(mFrag); 
	}
	
	public Map<MFrag, List<OVInstance>> getArgumentsForMFragMap(){
		return argumentsForMFrag; 
	}
	
	public void changeArgumentsToResidentMFrag(){
		arguments = argumentsResidentMFrag; 
		this.setCurrentlySelectedMFragByTurnArguments(this.getResident().getMFrag());
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#addChildNode(unbbayes.prs.INode)
	 */
	public void addChildNode(INode child) throws InvalidParentException {
		if (!this.getChildren().contains(child)) {
			this.getChildren().add((SSBNNode)child);
		}
		if (!child.getParentNodes().contains(this)) {
			child.addParentNode(this);
		}
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#addParentNode(unbbayes.prs.INode)
	 */
	public void addParentNode(INode parent) throws InvalidParentException {
		if (!this.getParents().contains(parent)) {
			this.getParents().add((SSBNNode)parent);
		}
		if (!parent.getChildNodes().contains(this)) {
			parent.addChildNode(this);
		}
	}

	/**
	 * @deprecated use {@link #setEvaluationState(unbbayes.prs.mebn.ssbn.SSBNNode.EvaluationSSBNNodeState)}
	 * @throws UnsupportedOperationException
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

	/**
	 * returns a copy of child nodes.
	 * @deprecated use {@link #getChildren()} instead
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Deprecated
	public List<INode> getChildNodes() {
		return (List)this.getChildren();
	}

	/**
	 * Returns a copy of parent nodes.
	 * @deprecated use {@link #getParents()} instead
	 */
	@SuppressWarnings({ "unchecked", "rawtypes" })
	@Deprecated
	public List<INode> getParentNodes() {
		return (List)this.getParents();
	}

	/**
	 * Returns a state of this SSBN node.
	 * In this class, a State is not a possible Entity value. It is a current evaluation state,
	 * which may be one of {@link EvaluationSSBNNodeState}
	 * @deprecated use {@link EvaluationSSBNNodeState} directly
	 */
	public String getStateAt(int index) {
		return EvaluationSSBNNodeState.values()[index].name();
	}

	/**
	 * Returns a number of states of this SSBN node.
	 * In this class, a State is not a possible Entity value. It is a current evaluation state,
	 * which may be one of {@link EvaluationSSBNNodeState}
	 * @deprecated use {@link EvaluationSSBNNodeState} directly
	 */
	public int getStatesSize() {
		return EvaluationSSBNNodeState.values().length;
	}

	/**
	 * Returns an ID of this object
	 * @deprecated use {@link #getId()} instead
	 */
	public int getType() {
		return this.getId();
	}

	public void removeChildNode(INode child) {
		this.getChildren().remove(child);
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void removeLastState() {
		throw new java.lang.UnsupportedOperationException("removeLastState");
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#removeParentNode(unbbayes.prs.INode)
	 */
	public void removeParentNode(INode parent) {
		this.getParents().remove(parent);
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void removeStateAt(int index) {
		throw new java.lang.UnsupportedOperationException("removeLastState");
	}

	/**
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#setChildNodes(java.util.List)
	 */
	public void setChildNodes(List<INode> children) {
		this.setChildren(new ArrayList(children));
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void setDescription(String text) {
		throw new java.lang.UnsupportedOperationException("setDescription");
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void setName(String name) {
		throw new java.lang.UnsupportedOperationException("setName");
	}

	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.INode#setParentNodes(java.util.List)
	 */
	public void setParentNodes(List<INode> parents) {
		this.setParents(new ArrayList(parents));
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void setStateAt(String state, int index) {
		throw new java.lang.UnsupportedOperationException("setStateAt");
	}

	/**
	 * @deprecated
	 * @throws UnsupportedOperationException
	 */
	public void setStates(List<String> states) {
		throw new java.lang.UnsupportedOperationException("setStateAt");
	}

	/**
	 * This is the last MFrag set by {@link #turnArgumentsForMFrag(MFrag)}
	 * @return the currentlySelectedMFragByTurnArguments
	 * @see #turnArgumentsForMFrag(MFrag)
	 * @see #addArgumentsForMFrag(MFrag, List)
	 */
	public MFrag getCurrentlySelectedMFragByTurnArguments() {
		return currentlySelectedMFragByTurnArguments;
	}

	/**
	 * 
	 * This is the last MFrag set by {@link #turnArgumentsForMFrag(MFrag)}
	 * @param currentlySelectedMFragByTurnArguments the currentlySelectedMFragByTurnArguments to set
	 * 
	 * @see #turnArgumentsForMFrag(MFrag)
	 * @see #addArgumentsForMFrag(MFrag, List)
	 */
	protected void setCurrentlySelectedMFragByTurnArguments(
			MFrag currentlySelectedMFragByTurnArguments) {
		this.currentlySelectedMFragByTurnArguments = currentlySelectedMFragByTurnArguments;
	}

	/**
	 * @return the LPD script of {@link #getResident()} or a custom LPD script (if
	 *         not null) set specially for this {@link SSBNNode} (the latter is
	 *         useful to temporarily modify the LPD script of a instance of a
	 *         resident node while generating an SSBN).
	 * 
	 * @see #setCustomLPDScript(String)
	 * @see unbbayes.prs.mebn.compiler.Compiler#init(SSBNNode)
	 */
	public String getTableFunction() {

		// check if there is any custom script set for this node
		String script = this.getCustomLPDScript();

		// if not, we shall return the LPD script of the original resident node
		ResidentNode resident = getResident();
		if ((script == null || script.trim().isEmpty()) && (resident != null)) {
			return resident.getTableFunction();
		}

		return script;
	}

	/**
	 * @return if not null, then this script will be used to compile the conditional
	 *         probability function of this {@link SSBNNode} instead of
	 *         {@link IResidentNode#getTableFunction()}. Set this value to null in
	 *         order to deactivate custom LPD scripts (custom scripts can be useful
	 *         to temporarily modify the LPD script of a instance of a resident node
	 *         while generating an SSBN). Default is null.
	 * 
	 * @see #getCustomLPDScript()
	 * @see #getTableFunction()
	 * @see unbbayes.prs.mebn.compiler.Compiler#init(SSBNNode)
	 */
	public String getCustomLPDScript() {
		return customLPDScript;
	}

	/** what the user should know about how the table was filled (#2594) */
	private List<LpdTableWarning> tableWarnings = java.util.Collections.emptyList();

	/** @return what the user should know about how the table was filled; only for a script in LPD 2 */
	public List<LpdTableWarning> getTableWarnings() {
		return tableWarnings;
	}

	/** @param warnings what the user should know about how the table was filled */
	public void setTableWarnings(List<LpdTableWarning> warnings) {
		this.tableWarnings = warnings;
	}

	/**
	 * @param customLPDScript : if not null, then this script will be used to
	 *                        compile the conditional probability function of this
	 *                        {@link SSBNNode} instead of
	 *                        {@link IResidentNode#getTableFunction()}. Set this
	 *                        value to null in order to deactivate custom LPD
	 *                        scripts (custom scripts can be useful to temporarily
	 *                        modify the LPD script of a instance of a resident node
	 *                        while generating an SSBN). Default is null.
	 * 
	 * @see #getCustomLPDScript()
	 * @see #getTableFunction()
	 * @see unbbayes.prs.mebn.compiler.Compiler#init(SSBNNode)
	 */
	public void setCustomLPDScript(String customLPDScript) {
		this.customLPDScript = customLPDScript;
	}

	/**
	 * @return the predicates that should be considered as parents of resident nodes
	 *         because it is related to a context node that is uncertain.
	 * 
	 * @see unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils#translateSimpleSSBNNodeListToSSBNNodeList(List,
	 *      ProbabilisticNetwork)
	 * @see unbbayes.prs.mebn.compiler.Compiler#augmentLPDScriptForContextParent()
	 * @see #setCustomLPDScript(String)
	 * @see #setPredicateContextNodeParents(Collection)
	 */
	public Collection<ResidentNodePointer> getPredicateContextNodeParents() {
		return predicateContextNodeParents;
	}

	/**
	 * @param parents : the predicates that should be considered as parents of
	 *                resident nodes because it is related to a context node that is
	 *                uncertain.
	 * 
	 * @see unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils#translateSimpleSSBNNodeListToSSBNNodeList(List,
	 *      ProbabilisticNetwork)
	 * @see unbbayes.prs.mebn.compiler.Compiler#augmentLPDScriptForContextParent()
	 * @see #setCustomLPDScript(String)
	 * @see #getPredicateContextNodeParents()
	 */
	public void setPredicateContextNodeParents(Collection<ResidentNodePointer> parents) {
		this.predicateContextNodeParents = parents;
	}

}
