package unbbayes.prs.mebn.ssbn.laskeyalgorithm;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.stream.Collectors;

import unbbayes.io.log.ISSBNLogManager;
import unbbayes.io.log.IdentationLevel;
import unbbayes.prs.INode;
import unbbayes.prs.Network;
import unbbayes.prs.Node;
import unbbayes.prs.bn.JunctionTreeAlgorithm;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.cpt.impl.UniformTableFunction;
import unbbayes.prs.exception.InvalidParentException;
import unbbayes.prs.mebn.MFrag;
import unbbayes.prs.mebn.MultiEntityBayesianNetwork;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.exception.MEBNException;
import unbbayes.prs.mebn.kb.KnowledgeBase;
import unbbayes.prs.mebn.resources.ResourcesSSBNAlgorithmLog;
import unbbayes.prs.mebn.ssbn.NumberNetwork;
import unbbayes.prs.mebn.ssbn.NumberNotAnsweredException;
import unbbayes.prs.mebn.ssbn.BuilderLocalDistributionImpl;
import unbbayes.prs.mebn.ssbn.BuilderStructureImpl;
import unbbayes.prs.mebn.ssbn.CancellableSSBNGenerator;
import unbbayes.prs.mebn.ssbn.IBuilderLocalDistribution;
import unbbayes.prs.mebn.ssbn.IBuilderStructure;
import unbbayes.prs.mebn.ssbn.LiteralEntityInstance;
import unbbayes.prs.mebn.ssbn.MFragContextNodeEvaluationFactoryImpl;
import unbbayes.prs.mebn.ssbn.NewProbabilities;
import unbbayes.prs.mebn.ssbn.OVInstance;
import unbbayes.prs.mebn.ssbn.Parameters;
import unbbayes.prs.mebn.ssbn.Query;
import unbbayes.prs.mebn.ssbn.SSBN;
import unbbayes.prs.mebn.ssbn.SSBNWarning;
import unbbayes.prs.mebn.ssbn.SSBNNode;
import unbbayes.prs.mebn.ssbn.CountingChains;
import unbbayes.prs.mebn.ssbn.SSBNTableBudget;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNode;
import unbbayes.prs.mebn.ssbn.SimpleSSBNNodeUtils;
import unbbayes.prs.mebn.ssbn.cptgeneration.CPTForSSBNNodeGeneratorBuilder;
import unbbayes.prs.mebn.ssbn.exception.ImplementationRestrictionException;
import unbbayes.prs.mebn.ssbn.exception.ImpossibleNumbersException;
import unbbayes.prs.mebn.ssbn.exception.OVInstanceFaultException;
import unbbayes.prs.mebn.ssbn.exception.QueryCancelledException;
import unbbayes.prs.mebn.ssbn.exception.SSBNNodeGeneralException;
import unbbayes.prs.mebn.ssbn.exception.SSBNTableTooLargeException;
import unbbayes.prs.mebn.ssbn.pruner.IPruneStructure;
import unbbayes.prs.mebn.ssbn.pruner.impl.PruneStructureImpl;
import unbbayes.prs.mebn.ssbn.pruner.impl.ReachabilityMSeparationUtility;
import unbbayes.prs.mebn.ssbn.util.SSBNDebugInformationUtil;
import unbbayes.util.Debug;
import unbbayes.util.PositionAdjustmentUtils;

/**
 * Implementation of the Laskey's SSBN Algorithm
 * 
 * (Based on SSBN Algorithm proposed in
 *  "MEBN - A language for first-order bayesian knowledges bases"
 *  by Laskey, in Artificial Intelligence #172, 2008)  
 *  
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * 
 * @version 2010-05-19 - refactor to implement IMediatorAwareSSBNGenerator
 * @author Shou Matsumoto
 */

public class LaskeySSBNGenerator implements CancellableSSBNGenerator {
	
	private boolean isLogEnabled = true;
	
	private Parameters parameters; 
	
	private IBuilderStructure builderStructure; 
	private IPruneStructure pruneStructure; 
	private IBuilderLocalDistribution buildLocalDistribution; 
	
	private ResourceBundle resourceLog = 
		unbbayes.util.ResourceController.newInstance().getBundle(ResourcesSSBNAlgorithmLog.class.getName()); 
	
	private final boolean addFindings = true;

	private boolean sanityCheck = true;

	/** Largest number of cells one node's table may have; 0 or less for no limit (#2592). */
	private long maxTableCells = SSBNTableBudget.defaultMaxTableCells();

	/** Largest estimated number of cells in all cliques of the junction tree; 0 or less for no limit (#2592). */
	private long maxJunctionTreeCells = SSBNTableBudget.defaultMaxJunctionTreeCells();
	
	/** Which nodes get a chain of small tables instead of their full table (#2593). */
	private CountingChains.Mode countingChains = CountingChains.defaultMode();

	/** What a cell of the junction tree needs with its copies and the check in double precision: 28 bytes measured, and room for the rest of the program. */
	private static final int BYTES_FOR_A_CELL = 48;

	/** The stop signal of the query that runs now; null when there is none (#2960). */
	private BooleanSupplier cancelled;

	/** Whether the question that runs now is only a step of {@link #checkPrunedEvidence}, which leaves the user's new probabilities out. */
	private boolean withoutNewProbabilities;

//	private INetworkMediator mediator;
	
	public LaskeySSBNGenerator(LaskeyAlgorithmParameters _parameters){
		
		setParameters(_parameters); 
		
		//Set the default implementations. 
		setBuilderStructure(BuilderStructureImpl.newInstance()); 
		setPruneStructure(PruneStructureImpl.newInstance()); 
		setBuildLocalDistribution(BuilderLocalDistributionImpl.newInstance()); 
	
	}
	
	/**
	 * Message of the {@link IllegalArgumentException} that {@link #generateSSBN(List, KnowledgeBase)}
	 * throws when {@link LaskeyAlgorithmParameters#DO_INITIALIZATION} is off (#341).
	 */
	public static final String NO_INITIALIZATION_MESSAGE = "generateSSBN needs the initialization step: "
			+ LaskeyAlgorithmParameters.DO_INITIALIZATION + " is off, so there is no SSBN to build on.";

	/**
	 * {@inheritDoc}
	 * <p>
	 * Only this class itself with its own steps can: a subclass, or another structure builder, context evaluator, pruner
	 * or table step, may do long work that never looks at the signal. Compiling the network is Core's code and doesn't look
	 * at it either (#2913), so a stop asked for during that step takes effect when the step ends.
	 */
	@Override
	public boolean isCancellable() {
		return getClass() == LaskeySSBNGenerator.class && isExactly(getBuilderStructure(), BuilderStructureImpl.class)
				&& isExactly(((BuilderStructureImpl) getBuilderStructure()).getContextEvaluationFactory(),
						MFragContextNodeEvaluationFactoryImpl.class)
				&& isExactly(getPruneStructure(), PruneStructureImpl.class)
				&& isExactly(getBuildLocalDistribution(), BuilderLocalDistributionImpl.class)
				&& isExactly(((BuilderLocalDistributionImpl) getBuildLocalDistribution()).getCptForSSBNNodeGeneratorBuilder(),
						CPTForSSBNNodeGeneratorBuilder.class);
	}

	private static boolean isExactly(Object step, Class<?> type) {
		return step != null && step.getClass() == type;
	}

	/** {@inheritDoc} */
	@Override
	public SSBN generateSSBN(List<Query> queryList, KnowledgeBase knowledgeBase, BooleanSupplier cancelled)
			throws SSBNNodeGeneralException, ImplementationRestrictionException, MEBNException, OVInstanceFaultException,
			InvalidParentException {
		this.cancelled = cancelled;
		try {
			return generateSSBN(queryList, knowledgeBase);
		} finally {
			this.cancelled = null; // it must not stop the next query
		}
	}

	public SSBN generateSSBN(List<Query> queryList, KnowledgeBase knowledgeBase)
			throws SSBNNodeGeneralException,
			ImplementationRestrictionException, MEBNException,
			OVInstanceFaultException, InvalidParentException {
		java.util.Collection<SSBN> networks = queryList == null || queryList.isEmpty() ? new ArrayList<SSBN>()
				: queryList.get(0).getResidentNode().getMFrag().getMultiEntityBayesianNetwork().getGeneratedSSBNs();
		Set<SSBN> before = new java.util.HashSet<SSBN>(networks);
		try {
			return generate(queryList, knowledgeBase);
		} catch (SSBNTableTooLargeException | OutOfMemoryError e) {
			if (!(getBuilderStructure() instanceof BuilderStructureImpl) || !((BuilderStructureImpl) getBuilderStructure()).hasSearched()) {
				throw e;
			}
		}
		// too large with every entity that a search could find: leave out those with unknown links, and warn (#4183)
		BuilderStructureImpl builder = (BuilderStructureImpl) getBuilderStructure();
		builder.setSearching(false);
		networks.retainAll(before); // the one that is too large must not stay in memory
		try {
			return generate(queryList, knowledgeBase);
		} finally {
			builder.setSearching(true);
		}
	}

	private SSBN generate(List<Query> queryList, KnowledgeBase knowledgeBase)
			throws SSBNNodeGeneralException,
			ImplementationRestrictionException, MEBNException,
			OVInstanceFaultException, InvalidParentException {
		
		long initialTime = System.currentTimeMillis(); 
		long time0 = System.currentTimeMillis(); 
		
		SSBN ssbn = null; 
		
		//Step 1: 
		if(Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_INITIALIZATION))){
			try {
				ssbn = initialization(queryList, knowledgeBase);
			} catch (NumberNotAnsweredException e) {
				throw e; // its message is for the user
			} catch (Exception e) {
				throw new MEBNException(e);
			} 
			ssbn.setParameters(getParameters()); 
			ssbn.setCancelled(cancelled);
		}
		if (ssbn == null) {
			// every later step needs the SSBN that initialization creates (#341)
			throw new IllegalArgumentException(NO_INITIALIZATION_MESSAGE);
		}
		
		ssbn.stopIfCancelled(); // here and after each step, so that a stop during a step without checks counts too
		long inicializationTime = System.currentTimeMillis(); 
		long numberNodesAfterInitialization = ssbn.getSimpleSsbnNodeList().size(); 
		
		ISSBNLogManager logManager = null;
		if (ssbn != null) {
			logManager = ssbn.getLogManager();
		}
		
		//Step 2: 
		if(Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_BUILDER))){
			
			if (logManager != null) {
				logManager.skipLine(); 
				logManager.printText(null, false, resourceLog.getString("004_Step2_BuildingGrandBN")); 
				logManager.skipLine(); 
			}
			
			buildStructure(ssbn); 
			unbbayes.prs.mebn.ssbn.LinkCase.checkCycles(ssbn); // #4173
			
			if (logManager != null) {
				logManager.printText(null, false, resourceLog.getString("010_StepFinished")); 
				logManager.skipLine(); 
				logManager.printBox2Bar(); 
				logManager.printBox2("List of nodes: "); 
				printSimpleSSBNNodeList(ssbn); 
				logManager.printBox2Bar(); 
				logManager.skipLine(); 
				logManager.printSectionSeparation(); 
			}
			
		}
		
		long numberNodesAfterBuilder = ssbn.getSimpleSsbnNodeList().size(); 
		
		ssbn.stopIfCancelled();
		long buildStructureTime = System.currentTimeMillis(); 
		
		Set<?> leftOut = SSBNWarning.linksLeftOut(ssbn, knowledgeBase); // #4173
		
		//Step 3: 
		if(Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_PRUNE))){
			
			if (logManager != null) {
				logManager.skipLine();
				logManager.printText(null, false, resourceLog.getString("005_Step3_PruneGrandBN")); 
				logManager.skipLine(); 
			}
			
			Map<SimpleSSBNNode, Set<SimpleSSBNNode>> behind = evidenceBehindNewProbabilities(ssbn);
			pruneStruture(ssbn); 
			checkPrunedEvidence(ssbn, behind, knowledgeBase);
			
			if (logManager != null) {
				logManager.printText(null, false, resourceLog.getString("010_StepFinished")); 
				logManager.skipLine(); 
				logManager.printBox2Bar(); 
				logManager.printBox2("List of nodes: "); 
				printSimpleSSBNNodeList(ssbn); 
				logManager.printBox2Bar(); 
				logManager.skipLine(); 
				logManager.printSectionSeparation(); 
			}
		}
		
		if (ssbn.getWarningList() == null) {
			ssbn.setWarningList(new ArrayList<SSBNWarning>());
		}
		ssbn.getWarningList().addAll(SSBNWarning.unknownLinks(ssbn, leftOut)); // #4173
		
		long numberNodesAfterPrune = ssbn.getSimpleSsbnNodeList().size(); 
		ssbn.stopIfCancelled();
		long pruneTime = System.currentTimeMillis(); 
		
		//Step 4: 
		long buildCPTTime = System.currentTimeMillis(); 
		if (Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION))) {

			// run LPD compilation

			if (logManager != null) {
				logManager.skipLine();
				logManager.printText(null, false, resourceLog.getString("006_Step4_BuildCPT"));
				logManager.skipLine();
			}

			buildLocalDistribution(ssbn);
			if (logManager != null) {
				logManager.printText(null, false, resourceLog.getString("010_StepFinished"));
				logManager.skipLine();
				logManager.printSectionSeparation();
			}

			if (logManager != null) {
				long time1 = System.currentTimeMillis();
				long deltaTime = time1 - time0;
				SSBNDebugInformationUtil.printAndSaveCurrentNetwork(ssbn);
				logManager.printBox1Bar();
				logManager.printBox1(resourceLog.getString("007_ExecutionSucces"));
				logManager.printBox1(resourceLog.getString("009_Time") + ": " + deltaTime + " ms");
				logManager.printBox1Bar();
				logManager.skipLine();
			}

			// we should only clean up if the LPD scripts were compiled already.
			this.cleanUpSSBN(ssbn);

		} else {// skip LPD compilation
			// for some reason, the buildLocalDistribution is responsible for converting SSBN to ProbabilisticNetwork (because of the so called "Simple" SSBN nodes) in legacy code.
			// because of this, if CPT generation is disabled, we need to explicitly convert SSBN to Probabilistic network.
			// TODO migrate this responsibility from buildLocalDistribution to buildStructure

			// by default, we will set to uniform distribution
			
			// extract the network
			Network net =  ssbn.getNetwork();
			if (net == null) {
				// convert ssbn to probabilistic network if it was not done yet
				net =  new ProbabilisticNetwork("SSBN");
			}
			List<SSBNNode> listSSBNNode = SimpleSSBNNodeUtils.translateSimpleSSBNNodeListToSSBNNodeList(ssbn.getSimpleSsbnNodeList(), (ProbabilisticNetwork) net);
			ssbn.setSsbnNodeList(listSSBNNode); 
			ssbn.setNetwork(net); 
			
			if (listSSBNNode != null) {
				List<SSBNNode> nullArgNodes = listSSBNNode.stream().filter(n -> n.getArguments() == null).collect(Collectors.toList());
				if (!nullArgNodes.isEmpty()) {
					throw new IllegalStateException("There is a node with no arguments: " + nullArgNodes);
				}
			}
			
			// this table function will be used to make the cpts uniform
			UniformTableFunction uniformDistributionGenerator = new UniformTableFunction();
			for (Node node : net.getNodes()) {
				if (node instanceof ProbabilisticNode) {	// we only need to make probabilistic nodes uniform
					try {
						ProbabilisticNode probNode = (ProbabilisticNode) node;
						
						// TODO the following barbarity only happens when probabilistic node is generated by unbbayes.prs.mebn.ssbn.ContextFatherSSBNNode, so needs to be fixed there
						// check if cpt of current node contains itself (cpt needs to contain itself --in index 0-- or else its inconsistent)
						if (probNode.getProbabilityFunction().getVariableIndex(probNode) < 0) {	// just to avoid duplicate entry
							probNode.getProbabilityFunction().addVariable(probNode);
						}
						// force uniform distribution if this table is not a proxy
						if (probNode.getProbabilityFunction() instanceof ProbabilisticTableProxy) {
							((ProbabilisticTableProxy)probNode.getProbabilityFunction()).setUniformMode(true);
						} else {
							uniformDistributionGenerator.applyFunction((ProbabilisticTable) probNode.getProbabilityFunction());
						}
					} catch (Exception e) {
						Debug.println(SimpleSSBNNodeUtils.class, "Failed to make the distribution uniform for node " + node, e);
					}
				}
			}
			// Do not clear cache related to LPD scripts
		} // end of: skipping LPD compilation
		
		if (ssbn.getNetwork().getNodeCount() != ssbn.getNetwork().getNodeIndexes().keySet().size()) {
			// inconsistency on the quantity of indexed nodes and actual nodes
			// force synchronization
			ssbn.getNetwork().getNodeIndexes().clear();
			for (int i = 0; i < ssbn.getNetwork().getNodes().size(); i++) {
				ssbn.getNetwork().getNodeIndexes().put(ssbn.getNetwork().getNodes().get(i).getName(), i);
			}
		}
		
		ssbn.stopIfCancelled();
		if(Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.COMPILE_AND_INITIALIZE_SSBN))){
			try {
				this.compileAndInitializeSSBN(ssbn);
			} catch (SSBNTableTooLargeException e) {
				throw e; // its message says what to do: keep it as it is
			} catch (ImpossibleNumbersException e) {
				throw e; // the same
			} catch (Exception e) {
				throw new MEBNException(e);
			}
		}
		
		ssbn.stopIfCancelled();
		ssbn.setCancelled(null); // the answer is ready, and the caller keeps it
		long compilationTime = System.currentTimeMillis(); 
		long finalTime = System.currentTimeMillis();
		
		// TODO it's preferable that classes in API do not write to System streams directly. For benchmarking, profiling tools like jvisualvm (it comes with jdk) can be handy.
		Debug.println("-------------------------------------------------------------------------------");
		Debug.println("Benchmark Overview");
		Debug.println("Inicialization  Time : " + (inicializationTime  - initialTime ) + "ms");
		Debug.println("Build Structure Time : " + (buildStructureTime  - inicializationTime ) + "ms");
		Debug.println("Prune Structure Time : " + (pruneTime  - buildStructureTime ) + "ms");
		Debug.println("Build CPT Time : " + (buildCPTTime  - pruneTime ) + "ms");
		Debug.println("Compilation Time : " + (compilationTime  - buildCPTTime ) + "ms");
		Debug.println("Final Time : " + (finalTime   - initialTime ) + "ms");
		Debug.println(" ");
		Debug.println("Nodes After Initialization: " + numberNodesAfterInitialization);
		Debug.println("Nodes After Builder: " + numberNodesAfterBuilder);
		Debug.println("Nodes After Prune: " + numberNodesAfterPrune);
		Debug.println("-------------------------------------------------------------------------------");
		
		// adjust position of nodes
		try {
			PositionAdjustmentUtils.adjustPositionProbabilisticNetwork((ProbabilisticNetwork) ssbn.getNetwork());
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
		
		if (logManager != null) {
			long time1 = System.currentTimeMillis(); 
			long deltaTime = time1 - initialTime; 
			
//			SSBNDebugInformationUtil.printAndSaveCurrentNetwork(ssbn); 
			
			logManager.printBox1Bar();
			logManager.printBox1(resourceLog.getString("007_ExecutionSucces")); 
			logManager.printBox1(resourceLog.getString("009_Time") + ": " + deltaTime + " ms"); 
			logManager.printBox1Bar(); 
			logManager.skipLine(); 
		}
		
		return ssbn;
	}
	
	/**
	 * Compiles SSBN, fill findings, and propagate findings.
	 * @param ssbn : the SSBN to be compiled and whose findings will be propagated.
	 * @throws Exception : when compilation/propagation fails.
	 * @see SSBN#compileAndInitializeSSBN()
	 */
	protected void compileAndInitializeSSBN(SSBN ssbn) throws Exception {
		// the estimate fits the plain junction tree only: Noisy-MAX's factorisation (#351) and the samplers build other structures
		if (ssbn.getAlgorithm() != null && ssbn.getAlgorithm().getClass() == JunctionTreeAlgorithm.class) {
			long budget = getMaxJunctionTreeCells();
			if (budget > 0 && getBuilderStructure() instanceof BuilderStructureImpl && ((BuilderStructureImpl) getBuilderStructure()).hasSearched()) {
				// there is a smaller network to go back to: don't let this one use up the memory (#4183)
				budget = Math.min(budget, Runtime.getRuntime().maxMemory() / BYTES_FOR_A_CELL);
			}
			SSBNTableBudget.checkJunctionTree(ssbn.getProbabilisticNetwork(), budget);
		}
		ssbn.compileAndInitializeSSBN();
	}

	/**
	 * Just clean up the cache related to local probability distributions.
	 * 
	 * @param ssbn
	 * 
	 * @see #getBuildLocalDistribution()
	 * @see IBuilderLocalDistribution#cleanUpSSBN(SSBN)
	 */
	protected void cleanUpSSBN(SSBN ssbn) {
		getBuildLocalDistribution().cleanUpSSBN(ssbn);
		// the following was migrated to getBuildLocalDistribution().cleanUpSSBN(ssbn)
//		ssbn.getSimpleSsbnNodeList().clear();
//		for (SSBNNode node : ssbn.getSsbnNodeList()) {
//			node.clearArgumentsForMFrag();
////			node.setCompiler(null); // this will set resident node's compiler to null!!
//		}
//		
////		System.gc();
	}

	private void printSimpleSSBNNodeList(SSBN ssbn) {
		ISSBNLogManager logManager = ssbn.getLogManager();
		if (logManager != null) {
			for(SimpleSSBNNode node: ssbn.getSimpleSsbnNodeList()){
				String parentIdList = " ";
				for(INode nodeParent: node.getParentNodes()){
					parentIdList+= ((SimpleSSBNNode)nodeParent).getId() + " "; 
				}
				logManager.printBox2(
						"   - " + node.toString() + " Parents = [" + parentIdList +"]");
			}
			logManager.appendln("");
		}
	}
	
	//Initialization
	//Note: the findings are taken by the structure and not by the knowledge base
	private SSBN initialization(List<Query> queryList, KnowledgeBase knowledgeBase) throws Exception{
		
		SSBN ssbn = new SSBN(); 
		if (!this.isLogEnabled()) {
			ssbn.setLogManager(null);
		}
		
		//We assume that all the queries is referent to the same MEBN
		MultiEntityBayesianNetwork mebn = queryList.get(0).getMebn(); 
		
		if (!isAnsweringNumbers() || !Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION))) {
			NumberNotAnsweredException.check(mebn);
		}
		NumberNotAnsweredException.checkTypes(mebn); // not in the sanity check, which can be turned off
		
		// run basic sanity check
		if (isRunSanityCheck()) {
			sanityCheck(mebn);
		}

		//log
		ISSBNLogManager logManager = ssbn.getLogManager();
		if (logManager != null) {
			logManager.printBox1Bar(); 
			logManager.printBox1(resourceLog.getString("001_Title")); 
			logManager.printBox1("Queries:"); 
			for(int i = 0; i < queryList.size(); i++){
				logManager.printBox1("    (" + i + ") " + queryList.get(i).toString()); 
			}
			logManager.printBox1(resourceLog.getString("002_Algorithm") + ": " + 
					resourceLog.getString("002_001_LaskeyAlgorithm")); 
			logManager.printBox1Bar(); 
			
			logManager.skipLine(); 
			logManager.printText(null, false, resourceLog.getString("003_Step1_Initialization")); 
			logManager.skipLine(); 
			
		}
		ssbn.setKnowledgeBase(knowledgeBase); 
		
		//Parameters: 

		IdentationLevel in = new IdentationLevel(null); 
		
		//Add queries to the list of nodes
		IdentationLevel in1 = new IdentationLevel(in); 
		if (logManager != null) {
			logManager.printText(in1, true, 
				resourceLog.getString("011_BuildingSSBNForQueries")); 
		}
		for(Query query: queryList){
			SimpleSSBNNode ssbnNode = SimpleSSBNNode.getInstance(query.getResidentNode()); 
			query.setSSBNNode(ssbnNode); 
			
			for(OVInstance argument : query.getArguments()){
				ssbnNode.setEntityForOv(argument.getOv(), argument.getEntity()); 	
			}
			
			ssbnNode.setFinished(false); 
			ssbn.addSSBNNodeIfItDontAdded(ssbnNode);
			ssbn.addQueryToQueryList(query); 
			
			if (logManager != null) {
				logManager.printText(in1, false, " - " + ssbnNode); 
			}
			                                                                    
		}
		
		if (logManager != null) {
			logManager.skipLine(); 
		}
		//Add findings to the list of nodes
		
		if(addFindings){
			in1 = new IdentationLevel(in); 
			if (logManager != null) {
				logManager.printText(in1, true, 
					resourceLog.getString("012_BuildingSSBNForFindings")); 
			}
			for(MFrag mFrag: mebn.getMFragList()){
				for(ResidentNode residentNode: mFrag.getResidentNodeList()){
					for(RandomVariableFinding finding: residentNode.getRandomVariableFindingList()){
						
						if (withoutNewProbabilities && NewProbabilities.areGivenBy(finding.getState())) {
							continue;
						}
						if (logManager != null) {
							logManager.printText(in1, false, " - " + finding); 
						}
						ObjectEntityInstance arguments[] = finding.getArguments(); 
						List<OVInstance> ovInstanceList = new ArrayList<OVInstance>(); 
						for(int i = 0; i < arguments.length ; i++){
							OrdinaryVariable ov = residentNode.getArgumentNumber(i + 1).getOVariable();
							LiteralEntityInstance lei = LiteralEntityInstance.getInstance(arguments[i].getName() , ov.getValueType()); 
							ovInstanceList.add(OVInstance.getInstance(ov, lei)); 
						}

						SimpleSSBNNode ssbnNode = SimpleSSBNNode.getInstance(residentNode); 

						for(OVInstance argument : ovInstanceList){
							ssbnNode.setEntityForOv(argument.getOv(), argument.getEntity()); 	
						}
						ssbnNode = ssbn.addSSBNNodeIfItDontAdded(ssbnNode); 

						ssbnNode.setState(finding.getState()); 
						ssbnNode.setFinished(false); 
						
						ssbn.addFindingToFindingList(ssbnNode); 
					}
				}
			}
		}
		
		if (logManager != null) {
			logManager.skipLine(); 
			logManager.printText(null, false, resourceLog.getString("010_StepFinished")); 
			logManager.skipLine(); 
			logManager.printSectionSeparation(); 
		}
		return ssbn; 
		
	}
	
	/**
	 * Performs basic sanity check, such as:
	 * <ul>
	 * <li>All nodes must have states</li>
	 * <li>All nodes must have arguments (Feb 2020 version)</li>
	 * </ul>
	 * 
	 * @param mebn
	 * 
	 * @throws Exception : exception containing details about the failure
	 */
	protected void sanityCheck(MultiEntityBayesianNetwork mebn) throws Exception {

		// TODO use resource bundle for multi-language support

		// basic assertions
		if (mebn == null) {
			throw new NullPointerException(
					"No MEBN model provided. This is either a wrong API call or incompatible plug-in version.");
		}

		List<MFrag> mFragList = mebn.getMFragList();
		if (mFragList == null) {
			throw new NullPointerException("List of MFrags is null. This is a corrupted MEBN object.");
		}

		// check all MFrags
		for (MFrag mFrag : mFragList) {
			if (mFrag == null) {
				throw new NullPointerException("Null MFrag found in list of MFrags.");
			}

			List<ResidentNode> residentNodeList = mFrag.getResidentNodeList();
			if (residentNodeList == null) {
				throw new NullPointerException(
						"List of resident nodes in MFrag " + mFrag + " is null. This is a corrupted MEBN object.");
			}

			// check all resident nodes
			for (ResidentNode resident : residentNodeList) {
				if (resident == null) {
					throw new NullPointerException("List of resident nodes in MFrag " + mFrag
							+ " has a null node. This is a corrupted MEBN object.");
				}

				// All nodes must have states
				if (resident.getNumber() == null && resident.getPossibleValueListIncludingEntityInstances().isEmpty()) {
					throw new IllegalArgumentException("Resident node " + resident + " has no possible states.");
				}

				// All nodes must have arguments
				if (resident.getOrdinaryVariableList().isEmpty()) {
					throw new IllegalArgumentException("Resident node " + resident
							+ " has no arguments. Current version of MEBN plug-in requires arguments.");
				}

			}

		}
	}

	/**
	 * This method builds the SSBN structure (nodes and arcs) by using the {@link SimpleSSBNNode}, which are
	 * nodes created especially in order to use small amount of memory (e.g. by not using space for huge CPTs or other
	 * complementary classes). The actual BN and its probability distribution are generated at {@link #buildLocalDistribution(SSBN)}.
	 * @param ssbn
	 * @throws ImplementationRestrictionException
	 * @throws SSBNNodeGeneralException
	 * @see #getBuilderStructure()
	 */
	protected void buildStructure(SSBN ssbn) throws ImplementationRestrictionException, SSBNNodeGeneralException{
		getBuilderStructure().buildStructure(ssbn); 
	}
	
	/**
	 * Runs commands so that the generated SSBN are pruned (i.e. nodes that are independent to
	 * query nodes are not included in SSBN).
	 * {@link #getPruneStructure()} is used in order to prune.
	 * @param ssbn
	 * @see #getPruneStructure()
	 */
	protected void pruneStruture(SSBN ssbn){
		getPruneStructure().pruneStructure(ssbn); 
	}
	
	/** @return for each node that the user gave new probabilities, the other evidence that says something about it; empty for no such node */
	private Map<SimpleSSBNNode, Set<SimpleSSBNNode>> evidenceBehindNewProbabilities(SSBN ssbn) {
		Map<SimpleSSBNNode, Set<SimpleSSBNNode>> behind = new LinkedHashMap<SimpleSSBNNode, Set<SimpleSSBNNode>>();
		if (withoutNewProbabilities) {
			return behind;
		}
		Set<INode> evidence = new HashSet<INode>();
		for (SimpleSSBNNode finding : ssbn.getFindingList()) {
			if (NewProbabilities.areGivenTo(finding)) {
				behind.put(finding, new HashSet<SimpleSSBNNode>());
			} else {
				evidence.add(finding);
			}
		}
		for (Map.Entry<SimpleSSBNNode, Set<SimpleSSBNNode>> each : behind.entrySet()) {
			Set<INode> separated = ReachabilityMSeparationUtility.newInstance().getAllDSeparatedNodes(evidence,
					Collections.<INode>singleton(each.getKey()), evidence);
			for (INode finding : evidence) {
				if (!separated.contains(finding)) {
					each.getValue().add((SimpleSSBNNode) finding);
				}
			}
		}
		return behind;
	}

	/**
	 * Refuses new probabilities for a node with a state that evidence makes impossible, when the pruner took that evidence away (#3482). The pruner may do
	 * so, because a node that ends on given numbers separates its two sides, but then nothing in the network says that the state is impossible,
	 * and the answer would come from numbers that can't be. {@link SSBN#addFindings()} finds the case when the evidence is still there.
	 * <p>
	 * It asks for the probabilities of each such node, given all evidence but new probabilities. That question has a network of its own, and is asked
	 * only if the pruner took evidence away that says something about the node.
	 *
	 * @param behind what {@link #evidenceBehindNewProbabilities} gave before the pruner ran
	 */
	private void checkPrunedEvidence(SSBN ssbn, Map<SimpleSSBNNode, Set<SimpleSSBNNode>> behind, KnowledgeBase knowledgeBase)
			throws ImpossibleNumbersException {
		if (!Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.DO_CPT_GENERATION))
				|| !Boolean.valueOf(getParameters().getParameterValue(LaskeyAlgorithmParameters.COMPILE_AND_INITIALIZE_SSBN))) {
			return; // this run gives no numbers
		}
		Set<SimpleSSBNNode> left = new HashSet<SimpleSSBNNode>(ssbn.getSimpleSsbnNodeList());
		for (Map.Entry<SimpleSSBNNode, Set<SimpleSSBNNode>> each : behind.entrySet()) {
			SimpleSSBNNode node = each.getKey();
			if (!left.contains(node) || left.containsAll(each.getValue())) {
				continue;
			}
			List<OVInstance> arguments = new ArrayList<OVInstance>();
			for (int i = 0; i < node.getOvArray().length; i++) {
				arguments.add(OVInstance.getInstance(node.getOvArray()[i], node.getEntityArray()[i]));
			}
			Query query = new Query(node.getResidentNode(), arguments);
			SSBN alone = null;
			withoutNewProbabilities = true;
			try {
				alone = generateSSBN(Collections.singletonList(query), knowledgeBase);
			} catch (QueryCancelledException e) {
				throw e;
			} catch (Exception e) {
				// such as a network that is too large, while the pruned one isn't. The user's own question can still be answered
				Debug.println(getClass(), "Could not check the numbers given to " + node, e);
			} finally {
				withoutNewProbabilities = false;
			}
			if (alone != null && alone.getAlgorithm() instanceof JunctionTreeAlgorithm && query.getSSBNNode().getProbNode() != null) {
				ProbabilisticNode found = query.getSSBNNode().getProbNode();
				new NewProbabilities(node, found).ratioTo(found);
			}
		}
	}
	
	/**
	 * Builds an instance of {@link ProbabilisticNetwork} and
	 * initializes the probability distribution (e.g. initializes CPT).
	 * Subclasses may extend this method in order to personalize how the actual BN will be built.
	 * For example, if there are too many parents per node and CPT is occupying too much space,
	 * this method may be overwritten so that the CPT is initialized in another format, or
	 * to write the BN into a file, instead of initializing an instance of {@link ProbabilisticNetwork}.
	 * @param ssbn
	 * @throws MEBNException
	 * @throws SSBNNodeGeneralException
	 * @see #getBuildLocalDistribution()
	 */
	protected void buildLocalDistribution(SSBN ssbn) throws MEBNException, SSBNNodeGeneralException{
		CountingChains chains = null;
		if (getCountingChains() != CountingChains.Mode.OFF && isAbleToUseCountingChains()
				&& isExactly(ssbn.getAlgorithm(), JunctionTreeAlgorithm.class)) {
			chains = CountingChains.of(ssbn, getMaxTableCells(), getCountingChains());
		}
		checkTables(ssbn, chains);
		ssbn.setCountingChains(chains);
		NumberNetwork numbers = null;
		if (NumberNetwork.isNeededBy(ssbn)) {
			if (!isExactly(ssbn.getAlgorithm(), JunctionTreeAlgorithm.class)) {
				NumberNotAnsweredException.check(ssbn.getQueryList());
			}
			numbers = new NumberNetwork(ssbn, getMaxTableCells());
			ssbn.setNumbers(numbers);
		}
		try {
			getBuildLocalDistribution().buildLocalDistribution(ssbn); 
			if (chains != null) {
				ssbn.setHelperNodes(chains.getHelperNodes());
			}
			if (numbers != null) {
				ssbn.stopIfCancelled();
				numbers.calculate();
			}
		} finally {
			ssbn.setCountingChains(null); // they hold the simple nodes, which the clean-up lets go
		}
	}

	/**
	 * Refuses an SSBN with a table over the budget, before any table is allocated: such a node would overflow an int or run out of
	 * memory (#2592). A node with a chain is let through.
	 *
	 * @param ssbn the SSBN after the structure step
	 * @param chains the chains of the SSBN (#2593); null for none
	 * @throws SSBNTableTooLargeException naming the first node that is refused
	 */
	protected void checkTables(SSBN ssbn, CountingChains chains) throws SSBNTableTooLargeException {
		SSBNTableBudget.checkTables(ssbn, getMaxTableCells(), chains);
	}

	/**
	 * @return which nodes get a chain of small tables instead of their full table (#2593). The default is
	 *         {@link CountingChains#defaultMode()}, which is {@link CountingChains.Mode#OVER_BUDGET} unless its system property says
	 *         otherwise.
	 */
	public CountingChains.Mode getCountingChains() {
		return countingChains;
	}

	/** @param countingChains see {@link #getCountingChains()}; null for {@link CountingChains.Mode#OFF} */
	public void setCountingChains(CountingChains.Mode countingChains) {
		this.countingChains = countingChains == null ? CountingChains.Mode.OFF : countingChains;
	}

	/**
	 * Whether the steps of this generator work with counting chains, where a node's parents in the network are not those of the model.
	 * The plug-ins that extend this class (MEDG, MSSBN, Gibbs sampling, Noisy-MAX) may read the parents or fill the tables in their own
	 * way, so this is only true for this class itself with its own table step. A subclass that changes neither can override it.
	 *
	 * @return whether {@link #getCountingChains()} counts
	 */
	protected boolean isAbleToUseCountingChains() {
		return getClass() == LaskeySSBNGenerator.class && isUsingOwnTableStep();
	}

	/**
	 * @return whether this generator can answer questions to a model with numbers (#2595). A plug-in that extends this class may make tables or
	 *         propagate findings in its own way, so by default it can't.
	 */
	public boolean isAnsweringNumbers() {
		return isAbleToUseCountingChains(); // for the same reasons
	}

	/** @return whether the tables are filled by this module's own classes, not by those of a plug-in */
	protected final boolean isUsingOwnTableStep() {
		return isExactly(getBuildLocalDistribution(), BuilderLocalDistributionImpl.class)
				&& isExactly(((BuilderLocalDistributionImpl) getBuildLocalDistribution()).getCptForSSBNNodeGeneratorBuilder(),
						CPTForSSBNNodeGeneratorBuilder.class);
	}

	/**
	 * @return the largest number of cells one node's table may have; a larger one is refused with an
	 * {@link SSBNTableTooLargeException} before any table is built. 0 or less for no limit. The default is
	 * {@link SSBNTableBudget#defaultMaxTableCells()} (#2592).
	 */
	public long getMaxTableCells() {
		return maxTableCells;
	}

	/** @param maxTableCells see {@link #getMaxTableCells()} */
	public void setMaxTableCells(long maxTableCells) {
		this.maxTableCells = maxTableCells;
	}

	/**
	 * @return the largest estimated number of cells in all cliques of the junction tree; a larger SSBN is refused with an
	 * {@link SSBNTableTooLargeException} before it is compiled with a plain {@link JunctionTreeAlgorithm}. 0 or less for no
	 * limit. The default is {@link SSBNTableBudget#defaultMaxJunctionTreeCells()} (#2592).
	 */
	public long getMaxJunctionTreeCells() {
		return maxJunctionTreeCells;
	}

	/** @param maxJunctionTreeCells see {@link #getMaxJunctionTreeCells()} */
	public void setMaxJunctionTreeCells(long maxJunctionTreeCells) {
		this.maxJunctionTreeCells = maxJunctionTreeCells;
	}

	public IBuilderStructure getBuilderStructure() {
		return builderStructure;
	}

	public void setBuilderStructure(IBuilderStructure builderStructure) {
		this.builderStructure = builderStructure;
	}

	public IPruneStructure getPruneStructure() {
		return pruneStructure;
	}

	public void setPruneStructure(IPruneStructure pruneStructure) {
		this.pruneStructure = pruneStructure;
	}

	public IBuilderLocalDistribution getBuildLocalDistribution() {
		return buildLocalDistribution;
	}

	public void setBuildLocalDistribution(
			IBuilderLocalDistribution buildLocalDistribution) {
		this.buildLocalDistribution = buildLocalDistribution;
	}

	/**
	 * @return the isLogEnabled
	 */
	public boolean isLogEnabled() {
		return isLogEnabled;
	}


	/**
	 * @param isLogEnabled the isLogEnabled to set
	 */
	public void setLogEnabled(boolean isLogEnabled) {
		this.isLogEnabled = isLogEnabled;
	}
	
	/*
	 * (non-Javadoc)
	 * @see unbbayes.prs.mebn.ssbn.ISSBNGenerator#getLastIterationCount()
	 */
	public int getLastIterationCount() {
		// not a iterative method, so it is just 1 iteration
		return 1;
	}


	/**
	 * @return the parameters
	 */
	public Parameters getParameters() {
		return parameters;
	}


	/**
	 * @param parameters the parameters to set
	 */
	public void setParameters(Parameters parameters) {
		this.parameters = parameters;
	}

	/**
	 * @return the sanityCheck
	 */
	public boolean isRunSanityCheck() {
		return sanityCheck;
	}

	/**
	 * @param sanityCheck the sanityCheck to set
	 */
	public void setRunSanityCheck(boolean sanityCheck) {
		this.sanityCheck = sanityCheck;
	}
	
}
