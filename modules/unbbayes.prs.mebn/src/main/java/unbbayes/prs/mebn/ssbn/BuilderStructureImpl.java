package unbbayes.prs.mebn.ssbn;

import unbbayes.util.ResourceController;
import java.text.MessageFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ResourceBundle;
import java.util.stream.Collectors;

import unbbayes.io.log.ISSBNLogManager;
import unbbayes.io.log.IdentationLevel;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.Argument;
import unbbayes.prs.mebn.ContextNode;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.InputNode;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.ResidentNodePointer;
import unbbayes.prs.mebn.context.EnumSubType;
import unbbayes.prs.mebn.context.NodeFormulaTree;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstanceOrdereable;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.resources.ResourcesSSBNAlgorithmLog;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.MFragContextFailException;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.exception.UnknownContextNodeException;
import unbbayes.prs.mebn.ssbn.laskeyalgorithm.LaskeyAlgorithmParameters;
import unbbayes.util.Debug;

/**
 * Build the Grand BN from the query nodes and the finding nodes
 * 
 * (Based on SSBN Algorithm proposed in "MEBN - A language for first-order
 * bayesian knowledges bases" by Laskey, in Artificial Intelligence #172, 2008)
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author cardialfly
 * 
 * @version 2021-02-23: modified {@link JacketNode} so that it supports the same
 *          {@link OrdinaryVariable} repeating multiple times in the arguments
 *          of input nodes.
 * 
 */
public class BuilderStructureImpl implements IBuilderStructure{

	SimpleDateFormat sdf = new SimpleDateFormat("HH:mm:ss");
	
	/** How many parents a resident node with {@link ResidentNode#isToLimitQuantityOfParentsInstances()} will have. */
	public static final int MAX_NUM_PARENTS_IN_CHAIN = 2;

	private List<SimpleSSBNNode> notFinishedNodeList; 
	
	private KnowledgeBase kb; 
	
	private SSBN ssbn; 
	
	
	private long maxNumberNodes = 10000000;  
	private long numNodesCreatedInLastBuild = 0; 
	/** the combination of unknown links whose parents are made now (#4173); null if there is none */
	private LinkCases.Case building;
	private static final ResourceBundle RESOURCE = unbbayes.util.ResourceController.newInstance()
			.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName());
	
	private ResourceBundle resourceLog = 
		unbbayes.util.ResourceController.newInstance().getBundle(ResourcesSSBNAlgorithmLog.class.getName()); 
	
	//Log
	IdentationLevel level1; 
	IdentationLevel level2; 
	IdentationLevel level3; 
	IdentationLevel level4; 
	IdentationLevel level5; 
	IdentationLevel level6;

	private IMFragContextNodeEvaluationFactory contextEvaluationFactory;

	/**
	 * Default constructor should not be private, or else
	 * no class will be able to extend it.
	 */
	protected BuilderStructureImpl(){
	}
	
	public static BuilderStructureImpl newInstance(){
		return new BuilderStructureImpl(); 
	}
	
	/**
	 * @param _kb
	 * @return
	 * @deprecated just use {@link #newInstance()} and then call {@link #buildStructure(SSBN)},
	 * which will automatically update {@link #kb}
	 */
	@Deprecated
	public static BuilderStructureImpl newInstance(KnowledgeBase _kb){
		BuilderStructureImpl builder = new BuilderStructureImpl(); 
		builder.kb = _kb;
		return builder; 
	}
	
	/**
	 * 
	 * <p>
	 * <b>Pre-requisites</b> <br>
	 *     - All nodes of the SSBN are marked not finished. 
	 * <p>    
	 * <b>Pos-requisites</b> <br>
	 *     - All nodes of the SSBN are marked finished.     
	 *     
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 */
	public void buildStructure(SSBN _ssbn) throws ImplementationRestrictionException, 
	                                              SSBNNodeGeneralException {
		
		filterIsolatedFindings(_ssbn);
		searched = false;
		openLinks.clear();
		entitiesOfType.clear();
		
		notFinishedNodeList = new ArrayList<SimpleSSBNNode>();
		
		
		this.ssbn = _ssbn; 
		this.kb = ssbn.getKnowledgeBase(); 
		
		try {
			this.maxNumberNodes = Long.valueOf(
					ssbn.getParameters().getParameterValue(LaskeyAlgorithmParameters.NUMBER_NODES_LIMIT)); 
		} catch (Exception e) {
			// ignore (use default value)
			Debug.println(getClass(), "Failed to extract parameter NUMBER_NODES_LIMIT", e);
		}
		
		// reset current quantity of generated nodes.
		// CAUTION: failing to reset this value will cause the algorithm to stop
		// working after some quantity of executions,
		// because numberNodes is an attribute instead of local variable.
		numNodesCreatedInLastBuild = 0;
		
		for(SimpleSSBNNode node: ssbn.getSimpleSsbnNodeList()){
			notFinishedNodeList.add(node);
			numNodesCreatedInLastBuild++; 
		}		
		
		//Evaluate all not finished nodes
		
		//Cases: 
		//Query and Findings nodes
		//Input nodes still don't evaluated 
		
		int iteration = 0; 
		
	    level1 =  new IdentationLevel(null); 
	    
	    ISSBNLogManager logManager = ssbn.getLogManager();
	    if (logManager != null) {
			logManager.skipLine(); 
	    }
		
		while(!notFinishedNodeList.isEmpty()){
			
			if (logManager != null) {
				logManager.printText(level1, false, 
					resourceLog.getString("012_IterationNumber") + " "  + iteration); 
			}
			
			for(SimpleSSBNNode node: notFinishedNodeList){
				ssbn.stopIfCancelled();
		        try {
		        	Debug.println("Time = " + sdf.format((new Date()).getTime()));
					evaluateUnfinishedRV(node);
				} catch (ImplementationRestrictionException e) {
					e.printStackTrace();
					throw e; 
				} catch (SSBNNodeGeneralException e) {
					e.printStackTrace();
					throw e; 
				} 
				// checked here, after every node, because not every way of adding a parent looks at the limit (#3281)
				if (numNodesCreatedInLastBuild > maxNumberNodes) {
					throw new SSBNNodeGeneralException(tooManyNodes(maxNumberNodes));
				}
			}
			
			//Update list of not finished nodes 
			notFinishedNodeList.clear();

			if (logManager != null) {
				logManager.skipLine(); 
				logManager.printText(level1, false, 
					resourceLog.getString("013_NotFinishedNodesList") + ": ");
			}
			
			for(SimpleSSBNNode node: ssbn.getSimpleSsbnNodeList()){
				if(!node.isFinished()){
					if (logManager != null) {
						logManager.printText(level1, false, " - " + node.toString());
					}
					notFinishedNodeList.add(node); 
				}
			}
			
			if (logManager != null) {
				logManager.skipLine(); 
			}
			iteration++; 
			
		}
	}

	/**
	 * Evaluate a node, creating the necessary nodes and arcs to mark it as 	
	 * finished.
	 * <br/>
	 * <br/>
	 * Two cases: 
	 * <ul>
	 * <li>- Generated by a input node (contains arguments for the input MFrag)</li>
	 * <li>- Generated by a finding/query node </li>
	 * </ul>
	 * @see #evaluateMFragInstance(MFragInstance, SimpleSSBNNode)
	 * @see #evaluateNodeInMFragInstance(MFragInstance, SimpleSSBNNode)
	 */
	protected void evaluateUnfinishedRV(SimpleSSBNNode node) throws ImplementationRestrictionException, 
	                  SSBNNodeGeneralException{
		
		IdentationLevel thisLevel2; 
		level2 = new IdentationLevel(level1); 
		thisLevel2 = level2; 
		
		ISSBNLogManager logManager = ssbn.getLogManager();
		
		if (logManager != null) {
			logManager.printText(level2, false, "Evaluate unfinished node" + ": " + node);
		}
		
		//Note: In this implementation is not checked if already have an equal MFragInstance. 
		
		//Build the MFragInstance related to the node
		MFragInstance mFragInstance = newMFragInstance(node);
		
		node.setMFragInstance(mFragInstance); 
		
		//Evaluate the mFragInstances and create its nodes.
		isSetRefused = false;
		if (evaluateNodeWithSearch(node)) { // #4183
			node.setFinished(true);
			return;
		}
		List<LinkCases.Case> cases = linkCases(node, new LinkedHashMap<LinkCases.Link, Entity>(), getArguments(node)); // #4173
		if (cases.size() == 1 && cases.get(0).links.isEmpty()) {
			try {
				evaluateMFragInstance(mFragInstance, node);
			} catch (UnknownContextNodeException e) {
				if (!isSetRefused) {
					throw e;
				}
				// the search would have answered without the finding (#4192)
				UnknownContextNodeException more = new UnknownContextNodeException(e.getMessage() + ". Or change the script of "
						+ node.getResidentNode().getName() + ": a set in it asks about several variables. Without the finding, MEBN can only answer such a set"
						+ " if one parent has all its variables, or if it starts with the variable that MEBN searches for");
				more.initCause(e);
				throw more;
			}
			// a variable that a search found can be the argument of an unknown link
			cases = splitFurther(node, cases.get(0), mFragInstance);
		}
		if (cases != null) {
			evaluateNodeWithLinks(node, cases);
			node.setFinished(true);
			return;
		}
		
		// following code was moved from evaluateMFragInstance to here,
		// so that evaluateMFragInstance only performs evaluation, without creating parents.
		// 3) Create the nodes of the MFragInstance
		level3 = new IdentationLevel(level2); 
		if (logManager != null) {
			logManager.printText(level3, true, "Create the nodes of MFrag ");
		}
		evaluateNodeInMFragInstance(mFragInstance, node);	// will create parents
		
		node.setFinished(true);
		
		if (logManager != null) {
			logManager.printText(thisLevel2, true, "Unfinished node = " + node + " setted true");
			logManager.skipLine(); 
		}
	}
	
	/**
	 * Creates an empty mfrag instance and fills it
	 * with minimal information.
	 * @param node
	 * @return
	 * @throws SSBNNodeGeneralException
	 */
	public MFragInstance newMFragInstance(SimpleSSBNNode node) throws SSBNNodeGeneralException {
		
		MFragInstance mFragInstance = MFragInstance.getInstance(node.getResidentNode().getMFrag()); 
		
		//Add the arguments values to the MFrag Instance. 
		for(int i = 0; i < node.getOvArray().length; i++){
			try {
				mFragInstance.addOVValue(node.getOvArray()[i], node.getEntityArray()[i].getInstanceName());
			} catch (MFragContextFailException e) {
				//this is a bug... the context can't fail here. 
				throw new SSBNNodeGeneralException(e.getMessage()); 
			} 
		}
		
		return mFragInstance;
	}

	/**
	 * Evaluate the MFrag Instance:
	 * 1) Evaluate context nodes
	 * 2) Create parents of the original ssbnNode (based on entities found)
	 * 
	 * @param ssbnNode
	 * @param mFragInstance
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 */
	protected void evaluateMFragInstance(MFragInstance mFragInstance, SimpleSSBNNode ssbnNode) 
	      throws ImplementationRestrictionException, SSBNNodeGeneralException{
		
		IMFragContextNodeAvaliator mFragContextNodeAvaliator = getContextEvaluationFactory().getInstance(ssbn);
		
		ISSBNLogManager logManager = ssbn.getLogManager();
		if (logManager != null) {
			logManager.printText(level2, true, "Evaluate MFragInstance" + mFragInstance); 
		}
		
		// 1) Test if the MFragInstance already was evaluated
		if(mFragInstance.isEvaluated()){
			return; //Be careful here if you change the algorithm for search for
			        //mFragInstances equal to the that are evaluated... In this case
			        //maybe a new evaluation of the MFrag will be necessary 
			        //because the enter node should be other. 
		}
		
	    // 2) Evaluate MFragInstance context
		try {
			level3 = new IdentationLevel(level2); 
			if (logManager != null) {
				logManager.printText(level3, true, "Evaluate MFrag Context Nodes");
			}
			
			mFragContextNodeAvaliator.evaluateMFragContextNodes(mFragInstance);
			
		} catch (ImplementationRestrictionException e) {
			//Stop the evaluation when the context nodes fail. 
			//TODO warning... the evaluation continue, using the default distribution
//			throw e; 
//		} catch (OVInstanceFaultException e) {
//			throw new ImplementationRestrictionException(e.getMessage()); 
			mFragInstance.setUseDefaultDistribution(true); 
			addContextFailureWarning(ssbn, mFragInstance, e); // #339
			
		} catch (MFragContextFailException e) {
			//TODO warning... the evaluation continue, using the default distribution
//			throw new SSBNNodeGeneralException(e.getMessage()); 
			mFragInstance.setUseDefaultDistribution(true); 
			addContextFailureWarning(ssbn, mFragInstance, e); // #339
		
		} 
		
		// following is moved to evaluate unfinished rb
		// 3) Create the nodes of the MFragInstance
//		level3 = new IdentationLevel(level2); 
//		if (logManager != null) {
//			logManager.printText(level3, true, "Create the nodes of MFrag ");
//		}
//		evaluateNodeInMFragInstance(mFragInstance, ssbnNode);	
		
	}	
	
	private void setFinding(SimpleSSBNNode node) {
		ISSBNLogManager logManager = ssbn.getLogManager();
		List<OVInstance> argumentList = new ArrayList<OVInstance>(); 
		
		for(int i = 0; i < node.getOvArray().length; i++){
			argumentList.add(OVInstance.getInstance(node.getOvArray()[i], 
					node.getEntityArray()[i])); 
		}
		
		StateLink exactValue = kb.searchFinding(
				node.getResidentNode(), argumentList);
		
		/*
		 * Note: how the algorithm is bottom-up, is necessary continue the evaluation 
		 * to up even if the node is setted how a finding, because, above it can have
		 * a query or a node that influence the query. 
		 */
		if(exactValue!= null){
			node.setState(exactValue.getState());
			ssbn.addFindingToFindingList(node); 
			
			if (logManager != null) {
				logManager.printText(level4, false, " -> Node " + node + 
					" set as a finding. Exact Value = " + exactValue);
			}
		}
	}

	// ---- unknown links (#4173)

	/** The most combinations of unknown links for one node. The knowledge base is asked for each one. */
	static final int MAX_LINK_CASES = 4096;

	private static List<OVInstance> getArguments(SimpleSSBNNode node) {
		List<OVInstance> out = new ArrayList<OVInstance>();
		for (int i = 0; i < node.getOvArray().length; i++) {
			out.add(OVInstance.getInstance(node.getOvArray()[i], node.getEntityArray()[i]));
		}
		return out;
	}

	private List<LinkCases.Case> linkCases(SimpleSSBNNode node, Map<LinkCases.Link, Entity> links, List<OVInstance> known) throws SSBNNodeGeneralException {
		try {
			return LinkCases.of(node.getResidentNode().getMFrag(), known, links, kb, MAX_LINK_CASES);
		} catch (LinkCases.TooManyException e) {
			throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("TooManyLinks"), node.getShortName(), e.links.toString()
					.replaceAll("^\\[|\\]$", ""), String.valueOf(MAX_LINK_CASES)));
		}
	}

	/** @return the cases, if the evaluated conditions of this one still have an unknown link; else null */
	private List<LinkCases.Case> splitFurther(SimpleSSBNNode node, LinkCases.Case one, MFragInstance instance) throws SSBNNodeGeneralException {
		boolean open = false;
		List<OVInstance> known = new ArrayList<OVInstance>(getArguments(node));
		for (OrdinaryVariable variable : instance.getOvList()) {
			open |= instance.getContextNodeFatherForOv(variable) != null;
		}
		if (!open) {
			return null;
		}
		for (OrdinaryVariable variable : instance.getOvList()) {
			List<OVInstance> values = instance.getOVInstanceListForOrdinaryVariable(variable);
			if (values.size() == 1 && instance.getContextNodeFatherForOv(variable) == null) {
				known.add(values.get(0));
			}
		}
		List<LinkCases.Case> cases = linkCases(node, one.links, known);
		if (cases.isEmpty() || cases.get(0).links.size() == one.links.size()) {
			throw new IllegalStateException(node + ": " + instance.getContextNodeList());
		}
		return cases;
	}

	/** for tests of what happens without the search */
	static boolean searchByDefault = true;
	private boolean searching = searchByDefault;
	/** whether the script of the node that is evaluated now has a set that the helper nodes can't answer (#4192) */
	private boolean isSetRefused;
	private boolean searched;

	/** @return whether the last network has parents that a search through unknown links found (#4183) */
	public boolean hasSearched() {
		return searched;
	}

	/** @param searching false to leave out what is behind a searched link that nobody knows, with a warning, because the network gets too large otherwise */
	public void setSearching(boolean searching) {
		this.searching = searching;
	}

	/** The most questions about a search that the knowledge base is asked for one node. */
	private static final long MAX_SEARCH = 100000;
	private final Map<LinkCases.Link, Boolean> openLinks = new java.util.HashMap<LinkCases.Link, Boolean>();
	private final Map<String, List<String>> entitiesOfType = new java.util.HashMap<String, List<String>>();

	private List<String> entities(String type) {
		return entitiesOfType.computeIfAbsent(type, kb::getEntityByType);
	}

	/** @return whether a condition has to search for links that nobody knows */
	private boolean isSearchOpen(SimpleSSBNNode node) {
		java.util.Set<LinkCases.Link> open = new java.util.LinkedHashSet<LinkCases.Link>();
		LinkCases.searched(node.getResidentNode().getMFrag(), getArguments(node), kb, this::entities, openLinks, open);
		LinkCases.removeCovered(open, node.getResidentNode().getMFrag(), getArguments(node), kb, MAX_LINK_CASES);
		return !open.isEmpty();
	}

	/**
	 * Makes the parents that a search through unknown links can find, each with the links that decide whether it counts, and with these links as parents.
	 * @return false if there is no such search, or one that this can't do yet. Then the unknown links are left out, and the user is told
	 */
	private boolean evaluateNodeWithSearch(SimpleSSBNNode node) throws ImplementationRestrictionException, SSBNNodeGeneralException {
		ResidentNode resident = node.getResidentNode();
		if (resident.getNumber() != null || resident.isToLimitQuantityOfParentsInstances() || isSimpleContextUncertaintyEnabled(getSSBN()) || !isSearchOpen(node)) {
			return false;
		}
		for (ContextNode condition : resident.getMFrag().getContextNodeList()) {
			if (condition.getFormulaTree() != null && hasQuantifier(condition.getFormulaTree())) {
				return false;
			}
		}
		Map<ResidentNode, List<List<OrdinaryVariable>>> wanted = new LinkedHashMap<ResidentNode, List<List<OrdinaryVariable>>>();
		InputNode before = null;
		for (ResidentNode parent : resident.getResidentNodeFatherList()) {
			if (!parent.equals(resident)) {
				wanted.computeIfAbsent(parent, key -> new ArrayList<List<OrdinaryVariable>>()).add(parent.getOrdinaryVariableList());
			}
		}
		for (InputNode input : resident.getParentInputNodesList()) {
			ResidentNode parent = input.getResidentNodePointer().getResidentNode();
			if (parent.equals(resident) && input.getArgumentList().stream().anyMatch(each -> each.getOVariable().getValueType().hasOrder())) {
				before = input;
			} else {
				wanted.computeIfAbsent(parent, key -> new ArrayList<List<OrdinaryVariable>>())
						.add(java.util.Arrays.asList(input.getResidentNodePointer().getOrdinaryVariableArray()));
			}
		}
		if (wanted.isEmpty() && before == null) {
			node.setSearchComplete(true); // without parents the script gives its last else, whoever is found
			return false;
		}
		if (wanted.keySet().stream().anyMatch(parent -> parent.getNumber() != null)) {
			return false;
		}
		List<SearchedLinks.Found> found;
		UnknownContextNodeException[] unobserved = new UnknownContextNodeException[1];
		try {
			found = SearchedLinks.of(resident.getMFrag(), getArguments(node), kb, this::entities, MAX_SEARCH, () -> {
				ssbn.stopIfCancelled();
				return false;
			}, (condition, arguments, links) -> {
				UnknownContextNodeException missing = new UnknownContextNodeException(
						MFragContextNodeAvaliator2.unknownContextMessage(condition, node.getMFragInstance(), arguments));
				if (links.isEmpty()) {
					throw missing; // as without unknown links (#2480)
				}
				if (unobserved[0] == null) { // it counts as false, and the user is told once
					unobserved[0] = missing;
				}
			});
		} catch (SearchedLinks.TooManyException | LinkCases.TooManyException e) {
			return false;
		}
		if (unobserved[0] != null) {
			addContextFailureWarning(ssbn, node.getMFragInstance(), unobserved[0]);
		}
		if (found.stream().allMatch(each -> each.ways.get(0).links.isEmpty())) {
			node.setSearchComplete(true);
			return false;
		}
		for (SearchedLinks.Found each : found) {
			for (SearchedLinks.Way way : each.ways) {
				if (wanted.values().stream().anyMatch(names -> names.stream().anyMatch(variables -> !way.values.keySet().containsAll(variables)))) {
					return false; // no condition says what the variable is
				}
			}
		}
		if (!searching) {
			return false;
		}
		SearchedSets sets = SearchedSets.of(resident, getArguments(node), wanted, before == null ? null : before.getOrdinaryVariableList(), found);
		if (sets == null) {
			isSetRefused = true;
			return false; // the script asks for something that the helper nodes can't say (#4192)
		}
		searched = true;
		setFinding(node);
		MFragInstance instance = newMFragInstance(node);
		instance.setEvaluated(true);
		node.setMFragInstance(instance);
		NodeSearch search = new NodeSearch();
		SimpleSSBNNode step = before == null ? null : createRecursiveParents(node, node.getOvArray(), node.getEntityArray(), before, true);
		if (!sets.families.isEmpty()) {
			addTogether(node, search, sets, wanted);
			if (step != null) {
				search.addOwn(step, before.getOrdinaryVariableList());
				step = null;
			}
		}
		Map<ResidentNode, List<List<OrdinaryVariable>>> counted = new LinkedHashMap<ResidentNode, List<List<OrdinaryVariable>>>();
		wanted.forEach((parent, names) -> names.stream().filter(variables -> sets.isCounted(parent, variables))
				.forEach(variables -> counted.computeIfAbsent(parent, key -> new ArrayList<List<OrdinaryVariable>>()).add(variables)));
		// a parent that one flight leads to for sure doesn't depend on the links of the others
		java.util.Set<String> sure = new java.util.HashSet<String>();
		for (SearchedLinks.Found each : found) {
			counted.forEach((parent, names) -> names.stream().filter(each::isSure).forEach(variables -> sure.add(nameOf(parent, variables, each.ways.get(0)))));
		}
		boolean isStepSure = found.stream().anyMatch(each -> each.ways.size() == each.combinations);
		for (SearchedLinks.Found each : found) {
			boolean allSure = counted.values().stream().allMatch(names -> names.stream().allMatch(each::isSure)) && (step == null || isStepSure);
			for (SearchedLinks.Way way : allSure ? each.ways.subList(0, 1) : each.ways) {
				Map<SimpleSSBNNode, String> links = new LinkedHashMap<SimpleSSBNNode, String>();
				if (step != null && !isStepSure || counted.entrySet().stream().anyMatch(parent -> parent.getValue().stream()
						.anyMatch(variables -> !sure.contains(nameOf(parent.getKey(), variables, way))))) {
					links = links(node, search, way);
				}
				for (Map.Entry<ResidentNode, List<List<OrdinaryVariable>>> parent : counted.entrySet()) {
					for (List<OrdinaryVariable> variables : parent.getValue()) {
						SimpleSSBNNode made = parent(node, parent.getKey(), variables, way);
						if (made != null) {
							search.add(made, namesOf(node, parent.getKey(), variables),
									sure.contains(nameOf(parent.getKey(), variables, way)) ? new LinkedHashMap<SimpleSSBNNode, String>() : links);
						}
					}
				}
				if (step != null) {
					search.add(step, before.getOrdinaryVariableList(), isStepSure ? new LinkedHashMap<SimpleSSBNNode, String>() : links);
				}
			}
		}
		for (java.util.Set<OrdinaryVariable> set : sets.known) {
			Map<ResidentNode, List<List<OrdinaryVariable>>> parents = sets.parentsOf(set);
			for (SearchedLinks.Found each : found) {
				for (SearchedLinks.Way way : each.ways) {
					search.addKnown(set, Combinations.entities(way.values, set), parents(node, parents, way));
				}
			}
		}
		node.setSearch(search);
		return true;
	}

	/** Makes a helper for each flight, with the values of the flight and of its crew, for the sets that ask about both (#4192). */
	private void addTogether(SimpleSSBNNode node, NodeSearch search, SearchedSets sets, Map<ResidentNode, List<List<OrdinaryVariable>>> wanted)
			throws SSBNNodeGeneralException {
		List<OrdinaryVariable> own = java.util.Arrays.asList(node.getOvArray());
		for (Map.Entry<ResidentNode, List<List<OrdinaryVariable>>> parent : wanted.entrySet()) {
			for (List<OrdinaryVariable> variables : parent.getValue()) {
				if (own.containsAll(variables)) {
					SimpleSSBNNode made = parent(node, parent.getKey(), variables, sets.families.get(0).members.values().iterator().next().found.get(0).ways.get(0));
					if (made != null) {
						search.addOwn(made, namesOf(node, parent.getKey(), variables));
					}
				}
			}
		}
		for (SearchedSets.Family family : sets.families) {
			Map<ResidentNode, List<List<OrdinaryVariable>>> parents = sets.parentsOf(family.variables);
			for (Map.Entry<String, SearchedSets.Member> each : family.members.entrySet()) {
				ssbn.stopIfCancelled();
				SearchedSets.Member member = each.getValue();
				NodeSearch.Together together = new NodeSearch.Together(member.found.get(0).ways.get(0).values.get(family.searched), member.isAlways);
				for (Map.Entry<Map<String, String>, List<SearchedLinks.Way>> row : member.rows.entrySet()) {
					Map<NodeSearch.Named, SimpleSSBNNode> made = parents(node, parents, row.getValue().get(0));
					java.util.Set<Map<SimpleSSBNNode, String>> ways = new java.util.LinkedHashSet<Map<SimpleSSBNNode, String>>();
					if (member.isSure()) { // the parents themselves have the values
						ways.add(new LinkedHashMap<SimpleSSBNNode, String>());
						made.forEach((names, parent) -> search.add(parent, names.names, new LinkedHashMap<SimpleSSBNNode, String>()));
					} else {
						for (SearchedLinks.Way way : row.getValue()) {
							ways.add(links(node, search, way));
						}
					}
					together.add(row.getKey(), made, ways);
				}
				search.add(family.variables, together);
			}
		}
	}

	/** @return the parents that a way leads to, by what the MFrag calls them */
	private Map<NodeSearch.Named, SimpleSSBNNode> parents(SimpleSSBNNode node, Map<ResidentNode, List<List<OrdinaryVariable>>> parents, SearchedLinks.Way way)
			throws SSBNNodeGeneralException {
		Map<NodeSearch.Named, SimpleSSBNNode> out = new LinkedHashMap<NodeSearch.Named, SimpleSSBNNode>();
		for (Map.Entry<ResidentNode, List<List<OrdinaryVariable>>> parent : parents.entrySet()) {
			for (List<OrdinaryVariable> variables : parent.getValue()) {
				SimpleSSBNNode made = parent(node, parent.getKey(), variables, way);
				if (made != null) {
					out.put(new NodeSearch.Named(parent.getKey(), variables, namesOf(node, parent.getKey(), variables)), made);
				}
			}
		}
		return out;
	}

	/** @return the unknown links of a way as parents, each with its state */
	private Map<SimpleSSBNNode, String> links(SimpleSSBNNode node, NodeSearch search, SearchedLinks.Way way) throws SSBNNodeGeneralException {
		Map<SimpleSSBNNode, String> links = new LinkedHashMap<SimpleSSBNNode, String>();
		for (Map.Entry<LinkCases.Link, Entity> link : way.links.entrySet()) {
			search.unknown.add(link.getKey());
			links.put(parent(node, link.getKey().node, link.getKey().arguments, link.getKey()), link.getValue().getName());
		}
		return links;
	}

	/** @return what the node's MFrag calls the arguments of a parent; none for a node of the same MFrag */
	private static List<OrdinaryVariable> namesOf(SimpleSSBNNode node, ResidentNode parent, List<OrdinaryVariable> variables) {
		return parent.getMFrag() == node.getResidentNode().getMFrag() ? new ArrayList<OrdinaryVariable>() : variables;
	}

	/** @return the parent that a way leads to, or null if it would be the node itself and no unknown link leads there */
	private SimpleSSBNNode parent(SimpleSSBNNode node, ResidentNode resident, List<OrdinaryVariable> variables, SearchedLinks.Way way) throws SSBNNodeGeneralException {
		List<String> arguments = new ArrayList<String>();
		variables.forEach(variable -> arguments.add(way.values.get(variable)));
		SimpleSSBNNode made = parent(node, resident, arguments, way.links.isEmpty() ? null : way.links.keySet().iterator().next());
		if (made != null && resident.getMFrag() != node.getResidentNode().getMFrag()) {
			made.setOVArrayForMFrag(node.getResidentNode().getMFrag(), variables.toArray(new OrdinaryVariable[0]));
		}
		return made;
	}

	/** @return a parent and what the MFrag calls its arguments */
	private static String nameOf(ResidentNode parent, List<OrdinaryVariable> variables, SearchedLinks.Way way) {
		StringBuilder out = new StringBuilder(parent.getName());
		for (OrdinaryVariable variable : variables) {
			out.append('|').append(variable.getName()).append('=').append(way.values.get(variable).toLowerCase(java.util.Locale.ROOT));
		}
		return out.toString();
	}

	/** @return the parent, or null if it would be the node itself and no unknown link leads there */
	private SimpleSSBNNode parent(SimpleSSBNNode node, ResidentNode resident, List<String> arguments, LinkCases.Link link) throws SSBNNodeGeneralException {
		SimpleSSBNNode parent = SimpleSSBNNode.getInstance(resident);
		for (int i = 0; i < arguments.size(); i++) {
			OrdinaryVariable variable = resident.getOrdinaryVariableList().get(i);
			parent.setEntityForOv(variable, LiteralEntityInstance.getInstance(arguments.get(i), variable.getValueType()));
		}
		parent = addNodeToMFragInstance(node, parent);
		if (parent == null && link != null) {
			throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("LinkCycle"), link, node.getShortName()));
		}
		return parent;
	}

	private static boolean hasQuantifier(NodeFormulaTree part) {
		return part.getTypeNode() == unbbayes.prs.mebn.context.EnumType.QUANTIFIER_OPERATOR || part.getChildren().stream().anyMatch(BuilderStructureImpl::hasQuantifier);
	}

	/** Makes the parents of a node for each combination of its unknown links, with the links as parents too. */
	private void evaluateNodeWithLinks(SimpleSSBNNode node, List<LinkCases.Case> cases) throws ImplementationRestrictionException, SSBNNodeGeneralException {
		setFinding(node);
		UnknownContextNodeException unknown = null;
		List<LinkCases.Case> done = new ArrayList<LinkCases.Case>();
		java.util.Deque<LinkCases.Case> left = new java.util.ArrayDeque<LinkCases.Case>(cases);
		while (!left.isEmpty()) {
			ssbn.stopIfCancelled();
			LinkCases.Case each = left.pop();
			each.instance = newMFragInstance(node);
			each.instance.setContextNodes(each.conditions);
			try {
				for (Map.Entry<OrdinaryVariable, String> variable : each.variables.entrySet()) {
					if (each.instance.getOVInstanceListForOrdinaryVariable(variable.getKey()).isEmpty()) {
						each.instance.addOVValue(variable.getKey(), variable.getValue());
					}
				}
				if (each.contradiction) {
					each.instance.setUseDefaultDistribution(true);
				} else {
					getContextEvaluationFactory().getInstance(ssbn).evaluateMFragContextNodes(each.instance);
				}
			} catch (ImplementationRestrictionException | MFragContextFailException e) {
				each.instance.setUseDefaultDistribution(true); // this entity doesn't fit
			} catch (UnknownContextNodeException e) { // nobody observed what a condition needs: it counts as false, and the user is told once
				each.instance.setUseDefaultDistribution(true);
				if (unknown == null) {
					unknown = e;
					addContextFailureWarning(ssbn, each.instance, e);
				}
			}
			List<LinkCases.Case> more = each.instance.isUsingDefaultDistribution() ? null : splitFurther(node, each, each.instance);
			if (more != null) {
				for (int i = more.size() - 1; i >= 0; i--) {
					left.push(more.get(i));
				}
				if (done.size() + left.size() > MAX_LINK_CASES) {
					throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("TooManyLinks"), node.getShortName(),
							more.get(0).links.keySet().toString().replaceAll("^\\[|\\]$", ""), String.valueOf(MAX_LINK_CASES)));
				}
				continue;
			}
			done.add(each);
			if (each.instance.isUsingDefaultDistribution()) {
				continue;
			}
			if (isSimpleContextUncertaintyEnabled(getSSBN())) {
				for (ContextNode condition : each.instance.getContextNodeList()) {
					if (each.instance.getStateEvaluationOfContextNode(condition) == ContextNodeEvaluationState.EVALUATION_UNKNOWN) {
						throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("LinkAndUncertainCondition"),
								node.getShortName(), each.links.keySet().iterator().next(), condition));
					}
				}
			}
			node.setMFragInstance(each.instance);
			building = each;
			try {
				for (ResidentNode parent : node.getResidentNode().getResidentNodeFatherList()) {
					each.sameMFrag.addAll(createParents(node, node.getOvArray(), node.getEntityArray(), parent));
				}
				for (InputNode parent : node.getResidentNode().getParentInputNodesList()) {
					evaluateInputNodeParent(node, parent);
				}
			} finally {
				building = null;
			}
		}
		for (LinkCases.Case each : done) { // the nodes of the same MFrag that have no unknown link of their own
			for (SimpleSSBNNode parent : each.sameMFrag) {
				if (!parent.isFinished() && parent.getMFragInstance() == null && !hasLinks(parent)) {
					evaluateNodeInMFragInstance(each.instance, parent);
				}
			}
		}
		for (LinkCases.Case each : done) {
			each.combinations = Combinations.of(node, each.instance);
		}
		done = LinkCases.reduced(done);
		if (done.size() == 1 && done.get(0).links.isEmpty()) {
			node.setMFragInstance(done.get(0).instance);
			return;
		}
		MFragInstance all = newMFragInstance(node); // which parents and which distribution there are is in the cases
		all.setEvaluated(true);
		node.setMFragInstance(all);
		node.setLinkCases(done);
		for (LinkCases.Case each : done) {
			for (Map.Entry<LinkCases.Link, Entity> entry : each.links.entrySet()) {
				LinkCases.Link link = entry.getKey();
				SimpleSSBNNode parent = SimpleSSBNNode.getInstance(link.node);
				for (int i = 0; i < link.arguments.size(); i++) {
					OrdinaryVariable variable = link.node.getOrdinaryVariableList().get(i);
					parent.setEntityForOv(variable, LiteralEntityInstance.getInstance(link.arguments.get(i), variable.getValueType()));
				}
				parent = addNodeToMFragInstance(node, parent);
				if (parent == null) {
					throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("LinkCycle"), link, node.getShortName()));
				}
				each.nodes.put(parent, entry.getValue());
			}
		}
	}

	private boolean hasLinks(SimpleSSBNNode node) {
		if (searching && (node.getSearch() != null || isSearchOpen(node))) {
			return true;
		}
		return LinkCases.has(node.getResidentNode().getMFrag(), getArguments(node), kb);
	}

	/**
	 * Records that the context nodes of an MFrag instance could not be evaluated and that it
	 * uses the default distribution: an {@link SSBNWarning#CONTEXT_NODE_FAILURE} warning in
	 * {@link SSBN#getWarningList()} (shown by the GUI's warning dialog) and a line in the SSBN log (#339).
	 */
	public static void addContextFailureWarning(SSBN ssbn, MFragInstance mFragInstance, Exception e) {
		if (ssbn == null) {
			return;
		}
		if (ssbn.getWarningList() == null) {
			ssbn.setWarningList(new ArrayList<SSBNWarning>());
		}
		ssbn.getWarningList().add(SSBNWarning.contextNodeFailure(mFragInstance, e));
		ISSBNLogManager logManager = ssbn.getLogManager();
		if (logManager != null) {
			logManager.printText(null, true, "Context nodes of " + mFragInstance
					+ " could not be evaluated (" + e.getMessage() + "): using the default distribution");
		}
	}
	
	/**
	 * Evaluate a node in this MFrag. 
	 * 
	 * Evaluate is verify if the node is a finding and create its parents. This
	 * procedure is recursive (inside the MFrag Instance): the parents of the 
	 * parents will be created too, except for the parents originated from input nodes 
	 * (that will be evaluated only in other MFrag).  
	 * <b>
	 * 
	 * Pre-Requisites: <b>
	 * Context nodes already are evaluated. <b>
	 * 
	 * Pos-Requisites: <b>
	 * Set the mFragInstance of the node<b>
	 * Set the node how finished<b>
	 * Set the mFragInstance how finished (all nodes parents necessary are generated)<b>
	 * 
	 * Notes: <b>
	 * - The evaluation of the recursivity should be in this method. 
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 * @see #evaluateUnfinishedRV(SimpleSSBNNode)
	 */
	protected void evaluateNodeInMFragInstance(MFragInstance mFragInstance, SimpleSSBNNode node) 
	       throws ImplementationRestrictionException, SSBNNodeGeneralException{
		
		ssbn.stopIfCancelled(); // this method calls itself for each ancestor in the MFrag
		level4 = new IdentationLevel(level3); 
		ISSBNLogManager logManager = ssbn.getLogManager();
		if (logManager != null) {
			logManager.printText(level4, false, "Create parents of node " + node);
		}
		
		node.setMFragInstance(mFragInstance); 
		
		//------------------------------------------------------------------------------
		// Step 1: Verify if node is a finding 
		//------------------------------------------------------------------------------
		
		setFinding(node);
		
		
		//------------------------------------------------------------------------------
		// Step 2: Create the parents of node from the resident nodes
		//------------------------------------------------------------------------------
		
		//If the context node of the MFrag don't are evaluated, the creation of 
		//the parents isn't possible
		if(mFragInstance.isUsingDefaultDistribution()){
			if (logManager != null) {
				logManager.printText(level4, false, 
						" -> Node can't be evaluated: MFrag using default distribution");
			}
			return; 
		}
		
//		OrdinaryVariable[] ovFilledArray = node.getOvArray(); 
//		ILiteralEntityInstance[] entityFilledArray = node.getEntityArray(); 
	
		if (logManager != null) {
			logManager.printText(level4, false, " 1) Evaluate the resident node parents");
		}
		
		for(ResidentNode residentNodeParent: node.getResidentNode().getResidentNodeFatherList()){
			
			//CREATION OF NEW NODES: POINT 1/4
//			List<SimpleSSBNNode> createdNodesList = createParents(node, 
//					ovFilledArray, entityFilledArray, residentNodeParent);
			List<SimpleSSBNNode> createdNodesList = createParents(node, 
					node.getOvArray(), node.getEntityArray(), residentNodeParent);
			
			if (logManager != null) {
				logManager.printText(level4, false, 
						"Resident parents generates from the resident node " + 
					residentNodeParent);
			}
			
			int count = 0;
			
			//Evaluate each new node created into the MFrag Instance
			for(SimpleSSBNNode newNode: createdNodesList){
				if (logManager != null) {
					logManager.printText(level4, false, "Evaluate " + count + " - "+ newNode);
				}
				
				count= count + 1 ; 
				if (!hasLinks(newNode)) { // else it gets its own parents later (#4173)
					evaluateNodeInMFragInstance(mFragInstance, newNode); 
				}
			}
			
		}
		
		//------------------------------------------------------------------------------
		// Step 3: Create the parents of node from the input nodes
		//------------------------------------------------------------------------------
		if (logManager != null) {
			logManager.printText(level4, false, " 2) Evaluate the input node parents");
		}
		
		for(InputNode inputNodeParent: node.getResidentNode().getParentInputNodesList()){
			evaluateInputNodeParent(node, inputNodeParent);
		} // End If InputNode List 
		
		
		// If the respective algorithm parameter is enabled,
		// then also handle context nodes evaluated as "unknown" here...
		if (isSimpleContextUncertaintyEnabled(getSSBN())) {
			
			if (logManager != null) {
				logManager.printText(level4, false, " 3) Evaluate the context nodes explicitly resolved to the 'UNKNOWN' state");
			}
			
			// iterate on all context nodes in the same MFrag
			// so that we can create a parent for each unknown context node
			for (ContextNode context : mFragInstance.getContextNodeList()) {
				
				// only consider those explicitly evaluated as "UNKNOWN"
				if (!ContextNodeEvaluationState.EVALUATION_UNKNOWN.equals(mFragInstance.getStateEvaluationOfContextNode(context))) {
					continue;
				}
				
				try {
					// extract the context node's formula
					NodeFormulaTree formula = context.getFormulaTree();
					
					// make sure the root of the formula is the predicate only
					if (EnumSubType.NODE.equals(formula.getSubTypeNode())) {
						
						Object nodeVariable = formula.getNodeVariable();
						
						// the predicate (resident node) is referenced by a ResidentNodePointer
						if (nodeVariable instanceof ResidentNodePointer) {

							// extract the boolean predicate from formula
							ResidentNodePointer predicatePointer = (ResidentNodePointer) nodeVariable;

							// Virtually handle it as a parent input node.
							// Note: the constructor will not add this new input to the MFrag.
							InputNode virtualInput = new InputNode("VIRTUAL_INPUT_" + context.getName(),
									context.getMFrag());

							// this will create a new resident node pointer...
							virtualInput.setInputInstanceOf(predicatePointer.getResidentNode());

							// copy the arguments...
							OrdinaryVariable[] ovsToCopy = predicatePointer.getOrdinaryVariableArray();
							for (int index = 0; index < ovsToCopy.length; index++) {
								virtualInput.getResidentNodePointer().addOrdinaryVariable(ovsToCopy[index], index);
							}
							virtualInput.updateLabel();

							// mark this context node as a parent of the current SSBNNode
							// so that the LPD compiler can override the script later
							// by appending an if-else clause to use default distribution 
							// if context == false
							node.addPredicateContextNodeParent(predicatePointer);

							// instantiate the context node as if it were an input node
							evaluateInputNodeParent(node, virtualInput);
						}
					}
					
				} catch (QueryCancelledException e) {
					throw e; // a stop, not a failure of this context node
				} catch (Exception e) {
					Debug.println(getClass(),
							"Failed to set the uncertain context node " + context + " as parent of " + node, e);
				}
			}
		}
		
		node.setFinished(true); 
		if (logManager != null) {
			logManager.printText(level4, false, "Node " + node + " setted finished");
		}

		mFragInstance.setEvaluated(true); 
	}
	

	/**
	 * @param container : the {@link SSBN} containing the
	 *                  {@link SSBN#getParameters()} to check
	 * 
	 * @return true if {@link SSBN#getParameters()} of {@link #getSSBN()} contains
	 *         the parameter
	 *         {@link LaskeyAlgorithmParameters#ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY}
	 *         with value true. False otherwise.
	 * 
	 * @see #evaluateNodeInMFragInstance(MFragInstance, SimpleSSBNNode)
	 */
	public boolean isSimpleContextUncertaintyEnabled(SSBN container) {

		// extract the algorithm parameters from the ssbn instance
		if (container != null) {
			Parameters params = container.getParameters();

			// Note: instanceof returns false for null objects
			return (params instanceof LaskeyAlgorithmParameters)
					// check if this parameter flag is enabled
					&& Boolean.parseBoolean(
							params.getParameterValue(LaskeyAlgorithmParameters.ENABLE_SIMPLE_CONTEXT_NODE_UNCERTAINTY));
		}

		// return false by default
		return false;
	}

	/**
	 * Evaluate an input node and generate SSBN nodes from it.
	 * @param node : the input nodes are (or will be) parents of this node
	 * @param inputNodeParent : the parent to evaluate and generate
	 * @throws SSBNNodeGeneralException 
	 * @throws ImplementationRestrictionException 
	 */
	protected void evaluateInputNodeParent(SimpleSSBNNode node, InputNode inputNodeParent) throws ImplementationRestrictionException, SSBNNodeGeneralException {
		
		//RECURSIVITY 
		
		if(inputNodeParent.getResidentNodePointer().getResidentNode().equals(node.getResidentNode()) ){
			
			ISSBNLogManager logManager = ssbn.getLogManager();
			if (logManager != null) {
				logManager.printText(level4, false, " Recursivity treatment: " + node.getResidentNode());
			}
			
			// check if there is any argument tagged as "orderable"
			boolean isOrdered = false;
			for (Argument arg : inputNodeParent.getArgumentList()) {
				if (arg.getOVariable().getValueType().hasOrder()) {
					isOrdered = true;
					break;
				}
			}
			
			if (isOrdered) {
				//CREATION OF NEW NODES: POINT 2/4 
				//Assume that one of the arguments has linear order property 
				// (i.e. automatically assume T0 < T1 < T2 < ...)
				// The node of the step before stays unfinished. It then gets an MFrag instance of its own, because a condition
				// such as r = Location(x, t) can have another answer at that step (#4199).
				createRecursiveParents(node, node.getOvArray(), node.getEntityArray(), inputNodeParent, true);
			} else {
				//CREATION OF NEW NODES: POINT 3/4
				//Treat it the same way of any other node. 
				//Users must use context nodes and findings in order to guarantee acyclic network
				createParents(node, node.getOvArray(), node.getEntityArray(), inputNodeParent);
			}
			
		}else{
			//CREATION OF NEW NODES: POINT 4/4
			createParents(node, node.getOvArray(), node.getEntityArray(), inputNodeParent);	
		}
		
	
		
	}

	/**
	 * Create the SSBNNodes parents for a node (version when the parent is a 
	 * resident node). 
	 * 
	 * @param node                    Node for witch the parents will be evaluated
	 * @param ovFilledArray           Ordinary variables that already are instantiated
	 * @param entityFilledArray       Entity values for the ordinary variables of the ovFilledArray
	 * @param residentNodeParent      Parent to be evaluated
	 * 
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 */
	protected List<SimpleSSBNNode> createParents(SimpleSSBNNode node,
			OrdinaryVariable[] ovFilledArray, ILiteralEntityInstance[] entityFilledArray,
			ResidentNode residentNodeParent) throws ImplementationRestrictionException, SSBNNodeGeneralException {
		
		//TODO remove this fix for a unknown Bug (mystic)... 
		if(residentNodeParent.equals(node.getResidentNode())){
			return new ArrayList<SimpleSSBNNode>(); 
		}
		
		JacketNode nodeParent = new JacketNode(residentNodeParent); 
		
		return createParents(node, ovFilledArray, entityFilledArray, nodeParent, true); 
	}

	/**
	 * Create the SSBNNodes parents for a node (version when the parent is a input node)
	 * Note: this method don't treat recursivity. 
	 * 
	 * @param node                    Node for witch the parents will be evaluated
	 * @param ovFilledArray           Ordinary variables that already are instantiated
	 * @param entityFilledArray       Entity values for the ordinary variables of the ovFilledArray
	 * @param residentNodeParent      Parent to be evaluated
	 * 
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 */
	protected List<SimpleSSBNNode> createParents(SimpleSSBNNode node,
			OrdinaryVariable[] ovFilledArray, ILiteralEntityInstance[] entityFilledArray,
			InputNode inputNodeParent) throws ImplementationRestrictionException, SSBNNodeGeneralException {

		
		JacketNode nodeParent = new JacketNode(inputNodeParent); 
		
		return createParents(node, ovFilledArray, entityFilledArray, nodeParent, true); 
	}	
	
	/**
	 * Create the SSBNNodes parents for a node 
	 * 
	 * @param node                    Node for witch the parents will be evaluated
	 * @param ovFilledArray           Ordinary variables that already are instantiated
	 * @param entityFilledArray       Entity values for the ordinary variables of the ovFilledArray
	 * @param residentNodeParent      Parent to be evaluated
	 * @param addToMFragInstance : if false, the generated parent ssbn node will not be added to mfrag instance 
	 * 
	 * @throws ImplementationRestrictionException 
	 * @throws SSBNNodeGeneralException 
	 */	
	protected  List<SimpleSSBNNode> createParents(SimpleSSBNNode node,
			OrdinaryVariable[] ovFilledArray, 
			ILiteralEntityInstance[] entityFilledArray,
			JacketNode nodeParent, boolean addToMFragInstance) 
					throws ImplementationRestrictionException, SSBNNodeGeneralException {
		
//		if(internalDebug){
//			Debug.println("[In] CreateParents");
//			Debug.println("[Arg] Node=" + node.getResidentNode().getName());
//			Debug.print("[Arg] ovFilledArray = [");
//			for(int i = 0; i < ovFilledArray.length; i++){
//				Debug.print(ovFilledArray[i] + " ");
//			}
//			Debug.println("]");
//			Debug.print("[Arg] entityFilledArray= [");
//			for(int i = 0; i < entityFilledArray.length; i++){
//				Debug.print(entityFilledArray[i].getInstanceName() + " ");
//			}
//			Debug.println("]");
//			Debug.println("[Arg] inputNodeParent= " + nodeParent.getResidentNode());
//		}
		
		level5 = new IdentationLevel(level4); 
		
		
		List<SimpleSSBNNode> ssbnCreatedList = new ArrayList<SimpleSSBNNode>();
		
		int contextParentsCount = 0; 
		
		List<OrdinaryVariable> ovFaultForNewNodeList = new ArrayList<OrdinaryVariable>(); 
		
		//Fill the ovFault list. 
		for(OrdinaryVariable ov: nodeParent.getOrdinaryVariableList()){
			boolean find = false; 
			for(OrdinaryVariable ov2: ovFilledArray){
				if(ov2.equals(ov)){
					find = true; 
					break; 
				}
			}
			if(!find){
				ovFaultForNewNodeList.add(ov); 
			}
		}
		
		//Mount the combination of possible values for the ordinary variable fault
		List<String[]> possibleCombinationsForOvFaultList = new ArrayList<String[]>(); 
		
		List<SimpleContextNodeFatherSSBNNode> contextNodeFatherList = 
			new ArrayList<SimpleContextNodeFatherSSBNNode>(); 
		
		if(ovFaultForNewNodeList.size() > 0){
			
			for(OrdinaryVariable ov: ovFaultForNewNodeList){
				
				SimpleContextNodeFatherSSBNNode contextNodeFather = 
					node.getMFragInstance().getContextNodeFatherForOv(ov); 
				
				if(contextNodeFather != null){
					contextParentsCount++;
					contextNodeFatherList.add(contextNodeFather); 

					if(contextParentsCount > 1)	{
						//In this implementation, only one context node parent is accept 
						throw new ImplementationRestrictionException(
								ImplementationRestrictionException.MORE_THAN_ONE_CTXT_NODE_SEARCH); 
					}
				}else{
					//In this case the ov was solved using the IsA nodes. 
				}
			}
			
			possibleCombinationsForOvFaultList = node.getMFragInstance().
			        recoverCombinationsEntitiesPossibles(
					    ovFilledArray, 
				      	entityFilledArray, 
					    ovFaultForNewNodeList.toArray(
                    		 new OrdinaryVariable[ovFaultForNewNodeList.size()])); 
			
//			ssbn.getLogManager().printText(level5, false,"Possible combinations for ov fault: ");
//			for(String[] combination: possibleCombinationsForOvFaultList){
//				String combinationS = ""; 
//				for(String entity: combination){
//					combinationS+= " " + entity;
//				}
//				ssbn.getLogManager().printText(level5, false, " >" + combinationS); 
//			} 
			
			//Treat the uncertainty reference
			
			
		}else{
			possibleCombinationsForOvFaultList.add(new String[0]); //A stub element (see for below)
		}
		
		/*
		 * if node is going to have too many parents, and the LPD of node can be represented as a chain
		 * E.g. suppose E is a boolean OR:
		 * 			A  B  C	D		   A  B
		 *           \ | / /      =>    \ |
		 *            \|//               Y    C	        Note: X and Y have the same LPD of E (they are also boolean OR)
		 *             E                   \ /
		 *                                  X   D
		 *                                   \ /
		 *                                    E
		 *                                    
		 *  Then childOfChain is going to store the last child in the chain.
		 *  We store the last child, because the child is always created before the parents in the chain 
		 *  (in the above example, E is created before X, which is c
		 *  reated before Y)
		 */
		SimpleSSBNNode childOfChain = node;	
		
		//Create the new node... We pass by each combination for the ov fault list. 
		//Note that if we don't have any ov fault, we should have one stub element
		//in the possibleCombinationsForOvFaultList for pass for this loop one time. 
		Iterator<String[]> iterator = possibleCombinationsForOvFaultList.iterator();
		
		while (iterator.hasNext()) {	
			ssbn.stopIfCancelled(); // one parent for each combination of entities
			// using iterator instead of for(T obj : iterable), because there 
			//is a place where we need to call iterator.hasNext() inside the loop
			String[] possibleCombination = building == null ? iterator.next() : building.inWordsOfModel(iterator.next());
			
			SimpleSSBNNode newNode = SimpleSSBNNode.getInstance(
					nodeParent.getResidentNode()); 
			
			OrdinaryVariable[] ovArrayMFrag = 
					new OrdinaryVariable[nodeParent.getResidentNode().getOrdinaryVariableList().size()]; 
			
			//1. Add the ovInstances of the children that the father also have 
			for(int i = 0; i < node.getOvArray().length; i++){
				
				//For a input node IX1 that references the resident node RX1, we 
				//should recover the ordinary variable of the RX1's HomeMFrag that
				//correspond to the OV of the IX1's MFrag and then set it to the 
				//SSBNNode. 
				
//				OrdinaryVariable residentNodeOV = 
//					nodeParent.getCorrespondentOrdinaryVariable(node.getOvArray()[i]);
				// it happens that nodes may have the same OV in different indexes,
				// so we need to handle a collection of OVs instead of just 1.
				Collection<OrdinaryVariable> residentNodeOVs = 
						nodeParent.getCorrespondentOrdinaryVariables(node.getOvArray()[i]);
				
				if(residentNodeOVs != null){
					for (OrdinaryVariable residentNodeOV : residentNodeOVs) {
						newNode.setEntityForOv(
								residentNodeOV, 
								node.getEntityArray()[i]); 
					}
				}
				
				if(nodeParent.isInputNode()){
//					int index = nodeParent.getOrdinaryVariableIndex(node.getOvArray()[i]); 
					// again, it happens that nodes may have the same OV in different indexes,
					// so we need to handle a collection of OVs instead of just 1.
					Collection<Integer> indexes = nodeParent.getOrdinaryVariableIndexes(node.getOvArray()[i]);
					if (indexes != null) {
						for (Integer index : indexes) {
							if(index != -1){
								ovArrayMFrag[index] = node.getOvArray()[i];
							}
						}
					}
				}
			}
			
			//2. Create the new OVInstances for the combination
			for (int index = 0; index < ovFaultForNewNodeList.size(); index++) {

				// it happens that nodes may have the same OV in different indexes,
				// so we need to handle a collection of OVs instead of just 1.
				Collection<OrdinaryVariable> correspondentOVs = nodeParent
						.getCorrespondentOrdinaryVariables(ovFaultForNewNodeList.get(index));

				if (correspondentOVs != null) {
					for (OrdinaryVariable correspondentOV : correspondentOVs) {
						newNode.setEntityForOv(correspondentOV, LiteralEntityInstance.getInstance(
								possibleCombination[index], ovFaultForNewNodeList.get(index).getValueType()));
					}
				}

				if (nodeParent.isInputNode()) {
					// again, it happens that nodes may have the same OV in different indexes,
					// so we need to handle a collection of OVs instead of just 1.
					Collection<Integer> indexes2 = nodeParent
							.getOrdinaryVariableIndexes(ovFaultForNewNodeList.get(index));
					if (indexes2 != null) {
						for (Integer index2 : indexes2) {
							ovArrayMFrag[index2.intValue()] = ovFaultForNewNodeList.get(index);
						}
					}
				}
			}
			
			if(numNodesCreatedInLastBuild > maxNumberNodes){
				//TODO define exception
				throw new SSBNNodeGeneralException(tooManyNodes(maxNumberNodes)); 
			}
			
			//------- CODE EXECUTED ONLY WHEN THE CHAIN STRATEGY IS ACTIVE ---------
			// check whether we should create chains in order to limit the quantity of parents per node
			if (building == null && node.getResidentNode().isToLimitQuantityOfParentsInstances() 
					&& (childOfChain.getParentNodes().size() + 1 >= MAX_NUM_PARENTS_IN_CHAIN) 
					&& iterator.hasNext()) {
				// By adding this parent, we will reach MAX_NUM_PARENTS_IN_CHAIN, and there are more parents to add
				// hence, we must create another level in the chain
				// create new node in a chain, and set new node as a pivot for next chain
				childOfChain = this.createNodeInAChain(childOfChain, newNode, addToMFragInstance);
				// do not forget to add new node into the list of nodes created in this method
				ssbnCreatedList.add(childOfChain);	
			}
			
			if (addToMFragInstance) {
				newNode = addNodeToMFragInstance(childOfChain, newNode); 
			}
			if (newNode == null && building != null) {
				for (Map.Entry<LinkCases.Link, Entity> link : building.links.entrySet()) {
					if (java.util.Arrays.asList(possibleCombination).contains(link.getValue().getName())) { // it would be its own parent
						throw new SSBNNodeGeneralException(java.text.MessageFormat.format(RESOURCE.getString("LinkCycle"), link.getKey(), node.getShortName()));
					}
				}
			}
			if (newNode != null) {
				//Set reference for the ordinary variables list in input MFrag 
				if(nodeParent.isInputNode()){
					newNode.setOVArrayForMFrag(node.getMFragInstance().getMFragOrigin(), ovArrayMFrag);
					if (building != null) {
						building.addName(newNode, ovArrayMFrag);
					}
				}
				
				ssbnCreatedList.add(newNode); 
			}
			
		}
		
		ISSBNLogManager logManager = ssbn.getLogManager();
		
		//Add the context node parent if it exists
		if( contextParentsCount > 0 ){
			
			for(SimpleContextNodeFatherSSBNNode contextParent : contextNodeFatherList){
				if (logManager != null) {
					logManager.printText(level5, false, 
						node + " is child of the contextNode " + 
						contextParent.getContextNode().toString());
				}
				
				node.addContextParent(contextParent); 
			}
		}
		
		return ssbnCreatedList; 
	}	

	/**
	 * 
	 * If a node is going to have too many parents, and the LPD of node 
	 * can be represented as a chain like the following network: <br/>
	 * 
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
	 * This value indicates the maximum quantity of parents for nodes
	 * E, X and Y in the above example.
	 * @param childOfChain : this node is node E or X in the above example 
	 *        (i.e. node to be a child of a node in a chain).
	 * @param newParent :  this is the new parent node being currently created. 
	 *        In the above example, if childOfChain is E, then this value should 
	 *        be D. If childOfChain is X, then this value shall be C. If childOfChain, 
	 *        then this value shall be B (or alternatively, A). 
	 *        It assumes that the array of OVs and its instances are already filled
	 * @param addToMFragInstance : if false, the generated parent ssbn node will not be added to mfrag instance  
	 * @return node X in the above example if childOfChain is the node E of 
	 *        above example. If childOfChain is the node X, then this method 
	 *        returns the node Y of the example.
	 * @throws SSBNNodeGeneralException when the quantity of nodes created by 
	 *        this object exceeds {@link #maxNumberNodes}
	 */
	protected SimpleSSBNNode createNodeInAChain(SimpleSSBNNode childOfChain, 
			SimpleSSBNNode newParent, boolean addToMFragInstance) throws SSBNNodeGeneralException {
		
		SimpleSSBNNode newNode = SimpleSSBNNode.getInstance(childOfChain.getResidentNode()); 
//		SimpleSSBNNode newNode = SimpleSSBNNode.getInstance(newParent.getResidentNode());
		
		// add one level to the childOfChain (if childOfChain was not a "virtual" 
		// node in a chain, it is going to set to 1).
		newNode.setStepsForChainNodeToReachMainNode(
				childOfChain.getStepsForChainNodeToReachMainNode() + 1);
		
		// copy some default values from original node
		newNode.setMFragInstance(childOfChain.getMFragInstance());
		newNode.setEvaluatedForHomeMFrag(childOfChain.isEvaluatedForHomeMFrag());
		newNode.setDefaultDistribution(childOfChain.isDefaultDistribution());
		
		// mark it as finished, so that it is not re-evaluated 
		// (we do not want chain nodes to have parents other than the ones inherent from the main node)
		newNode.setFinished(true);
		
		// fill OVs with instances
		
		for(int i = 0; i < childOfChain.getOvArray().length; i++){
			// supposedly, new node contains the same OVs of childOfChain
			if ( (childOfChain.getOvArray()[i] != null) && (childOfChain.getEntityArray().length > i) ) {
				newNode.setEntityForOv(childOfChain.getOvArray()[i], childOfChain.getEntityArray()[i]); 
			} else {
				Debug.println(getClass(), "Could not extract OV and its instances of node "
			    + childOfChain + " for index " + i);
			}
		}
//		for(int i = 0; i < newParent.getOvArray().length; i++){
//			// supposedly, new node contains the same OVs of  childOfChain
//			newNode.setEntityForOv(newParent.getOvArray()[i], newParent.getEntityArray()[i]); 
//		}
		
		// check limit of nodes
		if(numNodesCreatedInLastBuild > maxNumberNodes){
			throw new SSBNNodeGeneralException(tooManyNodes(maxNumberNodes)); 
		}
		
		if (addToMFragInstance) {
			newNode = addNodeToMFragInstance(childOfChain, newNode); 
		}
		
		return newNode;
	}

	
	/**
	 * Create recursive parents of a node (only for nodes with only a ordereable 
	 * ordinary variable). 
	 * 
	 * @param oldNode
	 * @param ovFilledArray
	 * @param entityFilledArray
	 * @param inputNodeParent
	 * @param addToMFragInstance : if false, the generated parent ssbn node will not be added to mfrag instance 
	 * @return
	 * @throws ImplementationRestrictionException
	 * @throws SSBNNodeGeneralException
	 */

	protected  SimpleSSBNNode createRecursiveParents(SimpleSSBNNode oldNode,
			OrdinaryVariable[] ovFilledArray, ILiteralEntityInstance[] entityFilledArray,
			InputNode inputNodeParent, boolean addToMFragInstance) 
	             throws ImplementationRestrictionException, 
	                    SSBNNodeGeneralException {
		
		ResidentNode residentNode = oldNode.getResidentNode(); 
		
		//1) FIND THE ENTITY ORDEREABLE 

		if(residentNode.getOrdinaryVariablesOrdereables().size() != 1){
			if(residentNode.getOrdinaryVariablesOrdereables().size() > 1){
				throw new ImplementationRestrictionException(
						ImplementationRestrictionException.MORE_THAN_ONE_ORDEREABLE_VARIABLE);
			}else{
				throw new ImplementationRestrictionException(
						ImplementationRestrictionException.RV_NOT_RECURSIVE);
			}
		}
		
		OrdinaryVariable ovOrdereable = residentNode.getOrdinaryVariablesOrdereables().get(0); 
		
		//2) FIND THE PREVIOUS ELEMENT. 
		ObjectEntity objectEntityOrdereable = residentNode.getMFrag().
                        getMultiEntityBayesianNetwork().getObjectEntityContainer().
                        getObjectEntityByType(ovOrdereable.getValueType()); 
	
		ILiteralEntityInstance ovOrdereableActualValue = oldNode.getEntityForOv(ovOrdereable); 
		OVInstance ovInstanceOrdereable = OVInstance.getInstance(ovOrdereable, ovOrdereableActualValue); 
		
		if(ovInstanceOrdereable == null){
			throw new SSBNNodeGeneralException();
		}
		
		String nameEntity = ovInstanceOrdereable.getEntity().getInstanceName(); 
		
		ObjectEntityInstanceOrdereable objectEntityInstanceOrdereable = 
			(ObjectEntityInstanceOrdereable)objectEntityOrdereable.getInstanceByName(nameEntity);
		
		if(objectEntityInstanceOrdereable == null){
			throw new SSBNNodeGeneralException();
		}
		
		StepOrder.check(objectEntityOrdereable);
		ObjectEntityInstanceOrdereable prev = objectEntityInstanceOrdereable.getPrev(); 

		if(prev != null){

			level5 = new IdentationLevel(level4); 
			if (ssbn.getLogManager() != null) {
				ssbn.getLogManager().printText(level5, false, "Previous node = " + prev + " (" + objectEntityInstanceOrdereable + ")");
			}
			
			ILiteralEntityInstance ovOrdereablePreviusValue = 
				LiteralEntityInstance.getInstance(prev.getName(), ovOrdereable.getValueType());

			//3) BUILD THE FATHER 

			// Note: the parent and children have to have the same arguments,  
			// with exception of the recursive ordinary variable.  
			// (This keep the compatibility with the considerations of the previous
			// implemented algorithm).  
			
			SimpleSSBNNode newNode = SimpleSSBNNode.getInstance(residentNode); 
			
			for(int i = 0; i < oldNode.getOvArray().length; i++){
				
				// The new node is build by the resident node, and not for 
				// the input node. Because of this, its ordinary variable is the 
				// ov of the resident node. The input node is only a trick for 
				// model the recursion in the generative MFrag. 
				
				if(oldNode.getOvArray()[i].equals(ovOrdereable)){
					newNode.setEntityForOv(oldNode.getOvArray()[i], ovOrdereablePreviusValue); 
				}else{
					newNode.setEntityForOv(oldNode.getOvArray()[i], oldNode.getEntityArray()[i]); 
				}
				
			}
			
			//Set the ordinary variables for MFrag 
			OrdinaryVariable[] ovArrayMFrag = 
					new OrdinaryVariable[residentNode.getOrdinaryVariableList().size()];
			
			for(int i = 0; i < residentNode.getOrdinaryVariableList().size(); i++){
				ovArrayMFrag[i] = inputNodeParent.getOrdinaryVariableByIndex(i); 
			}
			newNode.setOVArrayForMFrag(residentNode.getMFrag(), ovArrayMFrag);

			if(numNodesCreatedInLastBuild > maxNumberNodes){
				//TODO define exception
				throw new SSBNNodeGeneralException(tooManyNodes(maxNumberNodes)); 
			}
			if (addToMFragInstance) {
				newNode = addNodeToMFragInstance(oldNode, newNode);
				if (building != null && newNode != null) {
					building.addName(newNode, ovArrayMFrag);
				}
			}

			return newNode; 
		
		}else{
			return null; 
		}
		
	}

	/**
	 * Add the father node to the MFragInstance of the child node and add the link
	 * between the two nodes. Verify also if the father (newNode) already exists 
	 * in the SSBN, take the already exist object if positive (return it). 
	 * 
	 * @param child  The node already present in mFragInstance 
	 * @param parent The new Node to be added. 
	 * @return       the new node
	 */
	protected SimpleSSBNNode addNodeToMFragInstance(SimpleSSBNNode child,
			SimpleSSBNNode parent) {
		
		SimpleSSBNNode testNode = parent; 
		
		parent = ssbn.addSSBNNodeIfItDontAdded(testNode);
		
		if (parent.equals(child)) {
			if (ssbn.getLogManager() != null) {
				ssbn.getLogManager().printText(level5, false, "Attempted to include " + parent + " as parent of " + child + ". Returning...");
			}
			return null;
		}
		
		if(parent == testNode){
			
			
			numNodesCreatedInLastBuild++; 
			if (ssbn.getLogManager() != null) {
				ssbn.getLogManager().printText(level5, false, "Created new node: " + parent);
			}
		}
		
		try {
			child.addParentNode(parent);
		} catch (InvalidParentException e) {
			// TODO Auto-generated catch block
			e.printStackTrace();
			throw new RuntimeException(e);
		}
		child.getMFragInstance().addSSBNNode(parent);
		if (building != null) {
			building.addParent(parent);
		}
//		child.getMFragInstance().addEdge(new SimpleEdge(parent, child));
		
		return parent;
	
	}	
	
//	/**
//	 * @param maxQuantityOfParentsInAChain : 
//	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
//	 * Suppose E is a boolean OR: <br/>
//	 * Parents: A B C D	<br/>
//	 * Child: E                  <br/>
//	 *                      <br/>
//	 * It may be represented as:<br/>
//	 *  <br/>
//	 * A B <br/>
//	 * | / <br/>
//	 * Y C <br/>
//	 * | / <br/>
//	 * X D <br/>
//	 * | / <br/>
//	 * E <br/>
//	 *              <br/><br/>
//	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
//	 * <br/>                                    
//	 * This value indicates the maximum quantity of parents for nodes
//	 * E, X and Y in the above example.
//	 * @see SimpleSSBNNode#isNodeInAVirualChain()
//	 * @see #createNodeInAChain(SimpleSSBNNode)
//	 */
//	public void setMaxQuantityOfParentsInAChain(int maxQuantityOfParentsInAChain) {
//		this.maxQuantityOfParentsInAChain = maxQuantityOfParentsInAChain;
//	}
//
//	/**
//	 * @return 
//	 * If a node is going to have too many parents, and the LPD of node can be represented as a chain like the following network: <br/>
//	 * Suppose E is a boolean OR: <br/>
//	 * Parents: A B C D	<br/>
//	 * Child: E                  <br/>
//	 *                      <br/>
//	 * It may be represented as:<br/>
//	 *  <br/>
//	 * A B <br/>
//	 * | / <br/>
//	 * Y C <br/>
//	 * | / <br/>
//	 * X D <br/>
//	 * | / <br/>
//	 * E <br/>
//	 *              <br/><br/>
//	 * Note: X and Y have the same LPD of E (they are also boolean OR) <br/>
//	 * <br/>                                    
//	 * This value indicates the maximum quantity of parents for nodes
//	 * E, X and Y in the above example.
//	 * @see SimpleSSBNNode#isNodeInAVirualChain()
//	 * @see #createNodeInAChain(SimpleSSBNNode)
//	 */
//	public int getMaxQuantityOfParentsInAChain() {
//		return maxQuantityOfParentsInAChain;
//	}

	/**
	 * @return the contextEvaluationFactory to be used
	 * to instantiate the evaluator of context nodes
	 * @see #evaluateMFragInstance(MFragInstance, SimpleSSBNNode)
	 */
	public IMFragContextNodeEvaluationFactory getContextEvaluationFactory() {
		if (contextEvaluationFactory == null) {
			contextEvaluationFactory = new MFragContextNodeEvaluationFactoryImpl();
		}
		return contextEvaluationFactory;
	}

	/**
	 * @param contextEvaluationFactory the contextEvaluationFactory
	 * to be used to instantiate the evaluator of context nodes
	 * @see #evaluateMFragInstance(MFragInstance, SimpleSSBNNode)
	 */
	public void setContextEvaluationFactory(IMFragContextNodeEvaluationFactory contextEvaluationFactory) {
		this.contextEvaluationFactory = contextEvaluationFactory;
	}

	/**
	 * @return the ssbn
	 */
	public SSBN getSSBN() {
		return ssbn;
	}

	/**
	 * @param ssbn the ssbn to set
	 */
	public void setSSBN(SSBN ssbn) {
		this.ssbn = ssbn;
	}

	/**
	 * @return the numNodesCreatedInLastBuild:
	 * number of nodes created in last full execution
	 * of {@link #buildStructure(SSBN)}
	 */
	protected long getNumNodesCreatedInLastBuild() {
		return numNodesCreatedInLastBuild;
	}

	/**
	 * @param numNodesCreatedInLastBuild :
	 * number of nodes created in last full execution
	 * of {@link #buildStructure(SSBN)}
	 */
	protected void setNumNodesCreatedInLastBuild(long numNodesCreatedInLastBuild) {
		this.numNodesCreatedInLastBuild = numNodesCreatedInLastBuild;
	}

	/**
	 * @param limit the most nodes that a question's network may have
	 * @return what to tell the user whose question needs more: it names the option that raises the limit
	 */
	public static String tooManyNodes(long limit) {
		ResourceController resources = ResourceController.newInstance();
		return MessageFormat.format(
				resources.getBundle(unbbayes.prs.mebn.ssbn.resources.Resources.class.getName()).getString("TooManyNodes"),
				String.valueOf(limit),
				resources.getBundle(unbbayes.gui.mebn.resources.Resources.class.getName()).getString("recursiveLimitBorderTitle"));
	}

	/**
	 * @return the max number of nodes allowed to be
	 * created by this class.
	 */
	public long getMaxNumberNodes() {
		return maxNumberNodes;
	}

	/**
	 * @param maxNumberNodes :
	 * the max number of nodes allowed to be
	 * created by this class
	 */
	public void setMaxNumberNodes(long maxNumberNodes) {
		this.maxNumberNodes = maxNumberNodes;
	}

	/**
	 * This class is used to offer to the resident node and the input node the 
	 * same behavior for the method "createParents"
	 * 
	 * @author Laecio Lima dos Santos (laecio@gmail.com)
	 */
	public class JacketNode{
		
		private ResidentNode residentNode; 
		private InputNode inputNode; 
		
		private boolean isResidentNode = false; 
		
		public JacketNode(ResidentNode _residentNode){
			this.residentNode = _residentNode;
			this.isResidentNode = true; 
		}

		public JacketNode(InputNode _inputNode){
			this.inputNode = _inputNode;
			this.isResidentNode = false; 		
		}

		public ResidentNode getResidentNode() {
			if(isResidentNode){
				return residentNode;
			}else{
				return inputNode.getResidentNodePointer().getResidentNode(); 
			}
		}
		
		public Collection<OrdinaryVariable> getOrdinaryVariableList() {
			if(isResidentNode){
				return residentNode.getOrdinaryVariableList(); 
			}else{
				return inputNode.getOrdinaryVariableList(); 
			}
		}
		
		public OrdinaryVariable getCorrespondentOrdinaryVariable(OrdinaryVariable ov){
			if(isResidentNode){
				return ov; 
			}else{
				return inputNode.getResidentNodePointer().getCorrespondentOrdinaryVariable(ov);
			}
		}

		/**
		 * This is similar to
		 * {@link #getCorrespondentOrdinaryVariable(OrdinaryVariable)}, but this method
		 * assumes that an input node may have the same ordinary variable in 2 or more
		 * positions in the arguments.
		 * 
		 * @param ov : the variable to find. If this jacket is a resident node, this
		 *           method will simply return this object. If this jacket is an input
		 *           node, this method will return the ordinary variable in the home
		 *           MFrag (instead of the ordinary variable in the MFrag where the
		 *           input node belongs).
		 * @return all the matching ordinary variables
		 */
		public Collection<OrdinaryVariable> getCorrespondentOrdinaryVariables(OrdinaryVariable ov) {
			// prepare the collection to return
			// use a set (no duplicates) that preserves the order
			Collection<OrdinaryVariable> ret = new LinkedHashSet<>();
			if (isResidentNode) {
				ret.add(ov);
			} else {
				// extract the index of this OV in the node pointer
				// (i.e., index of this OV in the input node
				// -- which can be different from the ovs in the original resident node)
				for (Integer index : getOrdinaryVariableIndexes(ov)) {
					// extract the corresponding OV in the original resident node
					ret.add(inputNode.getResidentNodePointer().getResidentNode().getOrdinaryVariableByIndex(index));
				}
			}
			return ret;
		}
		
		public int getOrdinaryVariableIndex(OrdinaryVariable ov){
			if(isResidentNode){
				return residentNode.getOrdinaryVariableIndex(ov); 
			}else{
				return inputNode.getResidentNodePointer().getOrdinaryVariableIndex(ov);
			}
		}
		
		/**
		 * This is similar to {@link #getOrdinaryVariableIndex(OrdinaryVariable)},
		 * but it returns all the occurrences, instead of returning the 1st 
		 * match.
		 * 
		 * @param ov : the {@link OrdinaryVariable} to search
		 * @return the indexes that matched the search.
		 */
		public Collection<Integer> getOrdinaryVariableIndexes(OrdinaryVariable ov) {
			
			// prepare the collection to return
			Collection<Integer> ret = new HashSet<>();
			
			// extract the list to search for the OV
			List<OrdinaryVariable> listToSearch = null;
			if (isResidentNode()) {
				listToSearch = residentNode.getOrdinaryVariableList();
			} else {
				listToSearch = inputNode.getResidentNodePointer().getOrdinaryVariableList();
			}
			
			// search in the list
			int index = 0;
			for (OrdinaryVariable currentOV : listToSearch) {
				if (currentOV.equals(ov)) {
					ret.add(index);
				}
				index++;
			}
			return ret;
		}
		
		public boolean isResidentNode() {
			return isResidentNode;
		}
		
		public boolean isInputNode(){
			return !isResidentNode; 
		}
		
	}
	

	/**
	 * Removes findings associated with resident nodes
	 * that are isolated (no parent no child), also
	 * considering the aliases.
	 * This is because such isolated findings are
	 * obviously disconnected from the query.
	 * @param ssbn
	 */
	public void filterIsolatedFindings(SSBN ssbn) {

		if (ssbn == null || ssbn.getSimpleSsbnNodeList() == null) {
			// nothing to perform
			return;
		}

		// extract the nodes
		List<SimpleSSBNNode> ssbnNodeList = ssbn.getSimpleSsbnNodeList();
		if (ssbnNodeList == null) {
			// nothing to perform
			return;
		}

		// iterate on the nodes and remove disconnected ones
		for (SimpleSSBNNode simpleSSBNNode : ssbnNodeList.stream()
				// ignore null entries
				.filter(Objects::nonNull)
				// only consider actual findings
				.filter(SimpleSSBNNode::isFinding)
				// ignore nodes with no resident node
				.filter(node -> (node.getResidentNode() != null))
				// ignore nodes in the query list
				.filter(node -> ssbn.getQueryList().stream().noneMatch(query -> query.getSSBNNode().equals(node)))
				// only consider disconnected ones
				.filter(node -> isDisconnectedNode(node.getResidentNode()))
				// iterate on a set to ignore duplicates
				.collect(Collectors.toSet())) {

			// remove this node because it is disconnected
			// and it is not a query
			ISSBNLogManager logManager = ssbn.getLogManager();
			if (logManager != null) {
				logManager.skipLine();
				logManager.printText(null, false, "Removing isolated finding: " + simpleSSBNNode);
			}
			simpleSSBNNode.setFinished(true);
			ssbn.getSimpleSsbnNodeList().remove(simpleSSBNNode);
		}
	}

	/**
	 * @param residentNode
	 * @return true if provided node is disconnected
	 * from the rest of the network. False otherwise.
	 */
	public boolean isDisconnectedNode(IResidentNode residentNode) {

		// check if resident may have neighbor node
		// TODO this is a too conservative search (will let pass some nodes with no neighbors)
		
		// check if resident node has resident parents
		if (residentNode.getResidentNodeFatherList() != null
				&& !residentNode.getResidentNodeFatherList().isEmpty()) {
			// this node should not be filtered out, because has neighbor
			return false;
		}
		
		// check if resident node has resident children
		if (residentNode.getResidentNodeChildList() != null
				&& !residentNode.getResidentNodeChildList().isEmpty()) {
			// this node should not be filtered out, because has neighbor
			return false;
		}
		
		// check if resident node has input parents
		if (residentNode.getParentInputNodesList() != null
				&& !residentNode.getParentInputNodesList().isEmpty()) {
			// this node should not be filtered out, because has neighbor
			return false;
		}
		
		// check if input node is referring to this resident
//		if (residentNode.getInputInstanceFromList() != null
//				&& !residentNode.getInputInstanceFromList().isEmpty()) {
//			// consider that inputs exist because they are parent of something
//			return false;
//		}
		
		// above code is superseded by method that checks for all resident node pointers (below)
		
		// check if this resident has resident node pointers (input or context nodes)
		List<ResidentNodePointer> pointers = residentNode.getAllResidentNodePointers();
		if (pointers != null && !pointers.isEmpty()) {
			// if input, then it is supposedly a parent of something.
			// if context, then uncertain context nodes can become parents of something
			return false;
		}
		
		return true;
	}

	
}



