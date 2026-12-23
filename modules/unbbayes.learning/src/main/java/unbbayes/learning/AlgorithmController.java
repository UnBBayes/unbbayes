package unbbayes.learning;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.exception.InvalidParentException;


/**
 * @author Danilo 
 * 
 * This class is a factory that choose witch algorith the 
 * program will use to learn the net.
 */
public class AlgorithmController{
	
	/** Available values in pamp array at paradigm position (0) */
	public enum PARADIGMS {Scoring,IC,TreeAugmented};	
	/** Available values in pamp array at algorithm position (1) */
	public enum SCORING_ALGORITHMS {K2,B,HillClimbing,
		/** Tabu search with add, delete and reverse moves (#829); see {@link LocalSearchToolkit}. */
		Tabu,
		/**
		 * Greedy equivalence search (#830): returns the equivalence class, with undirected edges as
		 * mutual parents as in CBL-B; see {@link GesToolkit}.
		 */
		GES,
		/** Greedy equivalence search (#830), with the class extended to one DAG; see {@link GesToolkit}. */
		GES_DAG,
		/**
		 * Max-min hill climbing (#832): a skeleton from independence tests, then hill climbing (or
		 * tabu) limited to it; see {@link LocalSearchToolkit#mmhc}.
		 */
		MMHC};
	/** Available values in pamp array at metric position (2) */
	public enum METRICS {MDL,GH, GHS,
		/** Bayesian Dirichlet equivalent uniform; "BDEU:10" sets the equivalent sample size (#377). */
		BDEU,
		/** Bayesian information criterion, natural log (#829). */
		BIC,
		/** Akaike information criterion, natural log (#829). */
		AIC,
		/** Cooper and Herskovits' K2 score, natural log (#829); GH is the same in base-10 log. */
		K2};		
	
	/** IC algorithm available for pamp array at algorithm position (1) */
	public static final String INDEPENDENCE_ALGORITHM_CBLA = "CBL-A";  
	/** IC algorithm available for pamp array at algorithm position (1) */
	public static final String INDEPENDENCE_ALGORITHM_CBLB = "CBL-B";  
	/**
	 * IC algorithm: PC-stable with a G-squared test (#378). The parameter is the significance
	 * level (blank for 0.05). Returns the CPDAG: undirected edges are mutual parents, as in CBL-B.
	 */
	public static final String INDEPENDENCE_ALGORITHM_PC_STABLE = "PC-stable";
	/** IC algorithm: PC-stable, with the CPDAG extended to a DAG (every edge oriented) (#378). */
	public static final String INDEPENDENCE_ALGORITHM_PC_STABLE_DAG = "PC-stable-DAG";
	
	/**
	 * 
	 */
	public AlgorithmController(List<Node> variables,int[][] matrix, int[] vector,
	        long caseNumber, String[] pamp, boolean compacted){
		this(variables, matrix, vector, caseNumber, pamp, compacted, (StructureConstraints) null);
	}

	/**
	 * Runs a structure search under background knowledge (issue #737).
	 *
	 * @param constraints required and forbidden arcs and an order. Only K2, hill climbing, tabu, GES and
	 *        MMHC use them; null or empty constraints are accepted by every algorithm.
	 * @throws IllegalArgumentException if constraints are given to another algorithm, or are
	 *         invalid (see {@link StructureConstraints#check}).
	 * @see #AlgorithmController(List, int[][], int[], long, String[], boolean)
	 */
	public AlgorithmController(List<Node> variables,int[][] matrix, int[] vector,
	        long caseNumber, String[] pamp, boolean compacted, StructureConstraints constraints){
		this(variables, matrix, vector, caseNumber, pamp, compacted, constraints, null);
	}

	/** Whether the search's time budget ran out (issue #1090). */
	private boolean stoppedEarly;

	/**
	 * Runs a structure search under background knowledge and a time budget (issue #1090).
	 * <p>
	 * K2, hill climbing, tabu, GES and MMHC take the budget ({@link #supportsBudget}): when its deadline
	 * passes, the search stops and the variables' parent lists get the best structure it has, and
	 * {@link #isStoppedEarly()} says so. A cancel through the budget's {@link CancelFlag} throws
	 * {@link LearningCancelledException}. The other algorithms ignore the budget.
	 *
	 * @param budget the time budget and cancel switch; null for unlimited.
	 * @see #AlgorithmController(List, int[][], int[], long, String[], boolean, StructureConstraints)
	 */
	public AlgorithmController(List<Node> variables,int[][] matrix, int[] vector,
	        long caseNumber, String[] pamp, boolean compacted, StructureConstraints constraints,
	        LearningBudget budget){
	        if (constraints != null && !constraints.isEmpty() && !supportsConstraints(pamp)) {
	        	throw new IllegalArgumentException("Structure constraints are used by MMHC, Tabu, GES, GES_DAG, K2 and HillClimbing only, not by "
	        			+ pamp[0] + " " + pamp[1]);
	        }
	        if(pamp[0].equalsIgnoreCase(PARADIGMS.Scoring.name())){
	        	if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.K2.name())){
	        		stoppedEarly = K2.withBudget(variables, matrix, vector, caseNumber, pamp[2], pamp[3], compacted,
	        				constraints, budget).isStoppedEarly();
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.B.name())){
	        		B b = new B(variables, matrix, vector,caseNumber,pamp[2], pamp[3],compacted);	        			
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.HillClimbing.name())){
	        		stoppedEarly = new LocalSearchToolkit(false, variables, matrix, vector, caseNumber, pamp[2], pamp[3],
	        				compacted, constraints, budget).getResult().isStoppedEarly();
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.Tabu.name())){
	        		stoppedEarly = new LocalSearchToolkit(true, variables, matrix, vector, caseNumber, pamp[2], pamp[3],
	        				compacted, constraints, budget).getResult().isStoppedEarly();
	        	}
	        	else if(isGes(pamp)){
	        		stoppedEarly = new GesToolkit(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.GES_DAG.name()), variables,
	        				matrix, vector, caseNumber, pamp[2], pamp[3], compacted, constraints, budget).getResult()
	        				.isStoppedEarly();
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.MMHC.name())){
	        		stoppedEarly = LocalSearchToolkit.mmhc(variables, matrix, vector, caseNumber, pamp[2], pamp[3], compacted,
	        				constraints, budget).getResult().isStoppedEarly();
	        	}        		        		        	
	        } else if (pamp[0].equalsIgnoreCase(PARADIGMS.IC.name())){ 
	        	if(pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_CBLA)){
	        		CBLA cblA = new CBLA(variables,matrix,vector,caseNumber,pamp[3],compacted);	        		
	        	} else if(pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_CBLB)){
	        		CBLB cblB = new CBLB(variables,matrix,vector,caseNumber,pamp[3],compacted);	        		
	        	}
	        	else if (pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE)
	        			|| pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE_DAG)) {
	        		unbbayes.learning.constraint.PCStable.learnInto(variables, matrix, vector, caseNumber, pamp[3],
	        				compacted, pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE_DAG));
	        	}	        	
	        }	        
	} 
	
	/** @return whether the search stopped because its time budget ran out (issue #1090). */
	public boolean isStoppedEarly() {
		return stoppedEarly;
	}

	/**
	 * @param pamp paradigm, algorithm, metric and parameter.
	 * @return whether the algorithm takes a time budget (issue #1090): the same ones as
	 *         {@link #supportsConstraints}, K2, hill climbing, tabu, GES and MMHC.
	 */
	public static boolean supportsBudget(String[] pamp) {
		return supportsConstraints(pamp);
	}

	/**
	 * @param pamp paradigm, algorithm, metric and parameter.
	 * @return whether the algorithm applies {@link StructureConstraints}: K2, hill climbing, tabu, GES and MMHC.
	 */
	public static boolean supportsConstraints(String[] pamp) {
		return pamp[0].equalsIgnoreCase(PARADIGMS.Scoring.name())
				&& (pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.K2.name())
						|| pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.HillClimbing.name())
						|| pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.Tabu.name())
						|| pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.MMHC.name())
						|| isGes(pamp));
	}

	/**
	 * @param pamp paradigm, algorithm, metric and parameter.
	 * @return whether the algorithm is greedy equivalence search, GES or GES_DAG (#830).
	 */
	public static boolean isGes(String[] pamp) {
		return pamp[0].equalsIgnoreCase(PARADIGMS.Scoring.name())
				&& (pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.GES.name())
						|| pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.GES_DAG.name()));
	}

	/**
	 * Hill climbing, always by the search of {@link LocalSearchToolkit} ({@code HillClimbingSearch}), with or
	 * without search options such as {@code "restarts=10, perturb=3"} (#829). It learns the same networks as the
	 * old {@link HillClimbing} class, which ran when there were no options, on every score (HillClimbingParityTest,
	 * #889); that class is deprecated.
	 */
	private static void runHillClimbing(List<Node> variables, int[][] matrix, int[] vector, long caseNumber,
			String[] pamp, boolean compacted, StructureConstraints constraints) {
		new LocalSearchToolkit(false, variables, matrix, vector, caseNumber, pamp[2], pamp[3], compacted, constraints);
	}

	public AlgorithmController(List<Node> variables,int[][] matrix, int[] vector,
	        long caseNumber, String[] pamp, boolean compacted, int classex){
			if (pamp[0].equalsIgnoreCase(PARADIGMS.TreeAugmented.name())) {
				// TAN: the Chow-Liu tree (CL) builds the whole structure. A B search with MDL used to run
				// first, but CL clears every parent and child before drawing the tree, so its result
				// was thrown away (#366).
				CL chowliu = new CL();
				chowliu.preparar(variables, classex, (int) caseNumber, vector,
						compacted, matrix);
				variables = new ArrayList<Node>(chowliu.variaveis); 
				
			} else if(pamp[0].equalsIgnoreCase(PARADIGMS.Scoring.name())){
	        	if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.K2.name())){
	        		new K2(variables, matrix, vector, caseNumber,pamp[2],pamp[3],compacted);	        		
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.B.name())){
	        		new B(variables, matrix, vector,caseNumber,pamp[2], pamp[3],compacted);	        			
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.HillClimbing.name())){
	        		runHillClimbing(variables, matrix, vector, caseNumber, pamp, compacted, null);
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.Tabu.name())){
	        		new LocalSearchToolkit(true, variables, matrix, vector, caseNumber, pamp[2], pamp[3], compacted, null);
	        	}
	        	else if(isGes(pamp)){
	        		new GesToolkit(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.GES_DAG.name()), variables, matrix, vector,
	        				caseNumber, pamp[2], pamp[3], compacted, null);
	        	}
	        	else if(pamp[1].equalsIgnoreCase(SCORING_ALGORITHMS.MMHC.name())){
	        		LocalSearchToolkit.mmhc(variables, matrix, vector, caseNumber, pamp[2], pamp[3], compacted, null);
	        	}        		        		        	
	        } else if (pamp[0].equalsIgnoreCase(PARADIGMS.IC.name())){ 
	        	if(pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_CBLA)){
	        		new CBLA(variables,matrix,vector,caseNumber,pamp[3],compacted);	        		
	        	} else if(pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_CBLB)){
	        		new CBLB(variables,matrix,vector,caseNumber,pamp[3],compacted,classex);	        		
	        	}
	        	else if (pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE)
	        			|| pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE_DAG)) {
	        		// the class arcs are added below, as for CBL-A and CBL-B
	        		unbbayes.learning.constraint.PCStable.learnInto(variables, matrix, vector, caseNumber, pamp[3],
	        				compacted, pamp[1].equalsIgnoreCase(INDEPENDENCE_ALGORITHM_PC_STABLE_DAG));
	        	}	        	
	        }
	        
	        // if class was specified, connect class and other nodes
	        if (classex >= 0) {
	    		for (int varIndex = 0; varIndex < variables.size(); varIndex++) {
	    			// se alguma variavel não é filha da classe então passa a ser!
	    			if ((varIndex != classex)
	    					&& (!(variables.get(classex).isParentOf(variables.get(varIndex)))))
						try {
							variables.get(classex).addChild(variables.get(varIndex));
						} catch (InvalidParentException e) {
							throw new RuntimeException(e);
						}
	    			// se alguma variavel tem como filho a classe--> retirar!
	    			if ((variables.get(varIndex).isParentOf(variables.get(classex))))
	    				//variaveis.RemoveParentFrom(classex, i);
	    				variables.get(varIndex).removeParent(variables.get(classex));
	    			// se alguma variavel nao tem a classe como pai entao passa a ter
	    			if ((!(variables.get(varIndex).isChildOf(variables.get(classex)))))
						try {
							variables.get(varIndex).addParent(variables.get(classex));
						} catch (InvalidParentException e) {
							throw new RuntimeException(e);
						}
	    		}
	    		variables.get(classex).getParents().clear();
	        }
	} 

}
