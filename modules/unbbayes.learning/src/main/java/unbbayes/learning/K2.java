package unbbayes.learning;


import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * 	 This class implements those methods needed for the k2 algorithm to work.
 * 	 The k2 algorithm is a learning algorithm which uses scoring search.
 *   <p>
 *   K2 only gives a variable parents that come before it in its order. Without constraints the
 *   order is the order of the list. With {@link StructureConstraints} (issue #737) the order's
 *   variables come first, tier by tier ({@link StructureConstraints#orderVariables(List)}), the
 *   required arcs are in every result, and forbidden arcs are never added. A required arc must
 *   agree with that order; required arcs do not count against the parent limit. Variables outside
 *   the order come after all the ordered ones, so they never become parents of ordered ones.
 *   @author     Danilo Custódio
 *   @version    1.0
 *   @see TAprendizagemTollKit
 */

public class K2 extends K2Toolkit{

    private List<Node> variablesVector;


    public K2(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted){
    	this(variables, dataBase, vector, caseNumber, metric, param, compacted, null);
    }

    /**
     * Runs K2 under background knowledge (issue #737).
     *
     * @param variables the variables; their parent lists receive the result.
     * @param dataBase the data, one row per case.
     * @param vector how many times each row repeats, if compacted.
     * @param caseNumber number of cases.
     * @param metric a {@link AlgorithmController.METRICS} name.
     * @param param K2's threshold, as a power of ten; null or empty for 0.
     * @param compacted whether {@code vector} holds row counts.
     * @param constraints required and forbidden arcs and an order; null or empty for none.
     * @throws IllegalArgumentException if the constraints are invalid (see
     *         {@link StructureConstraints#check}) or a required arc goes against K2's order.
     */
    public K2(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted, StructureConstraints constraints){
    	this(variables, dataBase, vector, caseNumber, metric, param, compacted, constraints, null);
    }

    /**
     * Runs K2 under background knowledge, and stops when cancelled (issue #1687).
     * <p>
     * K2 checks for a cancel before every score, so it stops within one score. It is cancelled by
     * {@link CancelFlag#cancel()} or by interrupting the thread that runs it. A cancelled run gives no
     * network: every variable's parent list goes back to what it held when this constructor was
     * called, and the constructor throws.
     *
     * @param variables the variables; their parent lists receive the result.
     * @param dataBase the data, one row per case.
     * @param vector how many times each row repeats, if compacted.
     * @param caseNumber number of cases.
     * @param metric a {@link AlgorithmController.METRICS} name.
     * @param param K2's threshold, as a power of ten; null or empty for 0.
     * @param compacted whether {@code vector} holds row counts.
     * @param constraints required and forbidden arcs and an order; null or empty for none.
     * @param cancelFlag the switch that stops the run; null for none (an interrupt still stops it).
     * @throws IllegalArgumentException if the constraints are invalid (see
     *         {@link StructureConstraints#check}) or a required arc goes against K2's order.
     * @throws LearningCancelledException if the run was cancelled; the parent lists are as they were.
     */
    public K2(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted, StructureConstraints constraints,
            CancelFlag cancelFlag){
    	this(variables, dataBase, vector, caseNumber, metric, param, compacted, constraints, cancelFlag,
    			(LearningBudget) null);
    }

    /**
     * Runs K2 under background knowledge with a time budget (issue #1090).
     * <p>
     * When the budget's deadline passes, K2 stops at its next score and keeps what it has: the
     * parents it chose for the variables it finished, plus the parents chosen so far for the one it
     * was on. The variables it had not reached keep their start (with constraints, their required
     * parents). Parents come only from earlier variables in K2's order, so the result has no cycle.
     * {@link #isStoppedEarly()} says whether it stopped. A cancel, through the budget's
     * {@link CancelFlag} or an interrupt, throws as in
     * {@link #K2(List, int[][], int[], long, String, String, boolean, StructureConstraints, CancelFlag)}.
     *
     * @param budget the time budget and cancel switch; null for unlimited.
     * @return the finished run, for {@link #isStoppedEarly()}.
     * @see #K2(List, int[][], int[], long, String, String, boolean, StructureConstraints, CancelFlag)
     * @throws LearningCancelledException if the run was cancelled; the parent lists are as they were.
     */
    public static K2 withBudget(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted, StructureConstraints constraints,
            LearningBudget budget){
    	// a factory, not a constructor: a constructor would make a literal null in the CancelFlag
    	// constructor's last argument ambiguous
    	return new K2(variables, dataBase, vector, caseNumber, metric, param, compacted, constraints,
    			budget == null ? null : budget.getCancelFlag(), budget);
    }

    /** Whether the time budget ran out (issue #1090). */
    private boolean stoppedEarly;

    /** @return whether the run stopped because its time budget ran out (issue #1090). */
    public boolean isStoppedEarly() {
    	return stoppedEarly;
    }

    private K2(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted, StructureConstraints constraints,
            CancelFlag cancelFlag, LearningBudget budget){
    	setCancelFlag(cancelFlag);
    	setBudget(budget);
    	// the parent lists the run will change, to put back if it is cancelled
    	List<List<Node>> start = new ArrayList<List<Node>>();
    	for (Node node : variables) {
    		start.add(new ArrayList<Node>(node.getParents()));
    	}
    	try {
    		run(variables, dataBase, vector, caseNumber, metric, param, compacted, constraints);
    	} catch (OutOfTime expired) {
    		stoppedEarly = true; // keep what was chosen: see the budget constructor
    	} catch (LearningCancelledException cancelled) {
    		for (int i = 0; i < variables.size(); i++) {
    			List<Node> parents = variables.get(i).getParents();
    			parents.clear();
    			parents.addAll(start.get(i));
    		}
    		throw cancelled;
    	}
    }

    /** The search itself: what the constructor did before the cancel hook (issue #1687). */
    private void run(List<Node> variables, int[][] dataBase, int vector[], long
            caseNumber, String metric, String param, boolean compacted, StructureConstraints constraints){
    	Object[]  zMax;
    	LearningNode z;
        LearningNode variable;
        if (constraints != null && constraints.isEmpty()) {
        	constraints = null;
        }
        this.compacted = compacted;
    	this.variablesVector = constraints == null ? variables : constraints.orderVariables(variables);
        this.dataBase        = dataBase;
        this.vector          = vector;
        this.caseNumber      = caseNumber;
        double pOld;
        double pNew;
        double variation;
        int parentsLength;
        if (param == null || param.trim().isEmpty()) {
        	// force param to be some default
        	param = "0";
        }
        try{
        	setMetric(metric);
//            try {
            	variation = Math.pow(10,Float.parseFloat(param));
//            } catch (NumberFormatException e) {
//            	e.printStackTrace();
//            	variation = 0.05;
//            }
	        boolean continueFlag = false;
    	    int length = variablesVector.size();
            constructPredecessors(variablesVector);
            if (constraints != null) {
            	applyConstraints(constraints);
            }
        	for(int i = 0; i < length;i++){
            	continueFlag      = true;
            	variable          = (LearningNode)variablesVector.get(i);
            	// the required parents, already in place, are the start
            	pOld              = constraints == null ? getG(variable,null)
            			: getG(variable, new ArrayList<Node>(variable.getParents()));
            	// required parents do not count against the limit
            	parentsLength     = variable.getNumMaxParents() + (constraints == null ? 0 : variable.getParentsSize());
            	while (continueFlag && variable.getParentsSize() < parentsLength){
                	zMax = getZMax((LearningNode)variable.clone());
                	z    = (LearningNode)zMax[0];
                	pNew = ((Double)zMax[1]).doubleValue();
                	if (z != null && pNew - pOld > variation){
                    	pOld = pNew;
                    	union(variable.getParents(), z);
                	} else{
                    	continueFlag = false;
                	}
            	}
        	}
        } catch(NumberFormatException e){
        	e.printStackTrace();
        }
    }

    /**
     * Checks the constraints, removes forbidden arcs from the candidates (the predecessors) and puts
     * the required parents in place.
     */
    private void applyConstraints(StructureConstraints constraints) {
    	List<String> names = new ArrayList<String>();
    	for (Node node : variablesVector) {
    		names.add(node.getName());
    	}
    	constraints.check(names);
    	for (int i = 0; i < variablesVector.size(); i++) {
    		LearningNode child = (LearningNode) variablesVector.get(i);
    		List<Node> candidates = child.getPredecessors();
    		child.getParents().clear();
    		for (String parentName : constraints.getRequiredParents(child.getName())) {
    			int parentIndex = names.indexOf(parentName);
    			if (parentIndex > i) {
    				throw new IllegalArgumentException("The required arc " + parentName + " -> " + child.getName()
    						+ " goes against K2's variable order; list " + parentName + " first");
    			}
    			child.getParents().add(variablesVector.get(parentIndex));
    		}
    		for (Node candidate : new ArrayList<Node>(candidates)) {
    			if (!constraints.isAllowed(candidate.getName(), child.getName())
    					|| child.getParents().contains(candidate)) {
    				candidates.remove(candidate);
    			}
    		}
    	}
    }
}
