package unbbayes.learning;

import java.util.ArrayList;
import java.util.Map;

import unbbayes.controller.MainController;
import unbbayes.gui.LearningPNEditionDialog;
import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticNetwork;
import unbbayes.prs.bn.ProbabilisticNode;
import unbbayes.prs.bn.ProbabilisticTable;
import unbbayes.prs.bn.cpt.impl.NormalizeTableFunction;


public class ProbabilisticController extends LearningToolkit{

    //private boolean ok; 
    
    public ProbabilisticController(ArrayList<Node> variables,int[][] matrix,
                       int[] vector,long caseNumber, MainController controller, boolean compacted){
        this.compacted = compacted;
        this.dataBase = matrix;
        this.vector = vector;
        this.caseNumber = caseNumber;
    	LearningNode variable;
    	int parentsLength;
    	float[][] arrayNijk;
    	PotentialTable table;
    	//ProbabilisticNetwork net    = controller.makeNetwork(variables);
    	//BaseIO base = new NetIO();
    	ProbabilisticNetwork net = controller.makeProbabilisticNetwork(variables);
    	if (net != null) {
    		setLearnedNet(net);
    	}
        int length  = variables.size();    	
        for(int i = 0; i < length; i++) {
            variable  = (LearningNode)variables.get(i);
            table     = variable.getProbabilityFunction();
            table.addVariable(variable);
        }
    	//LearningPNEditionDialog window = new LearningPNEditionDialog(net);
        new LearningPNEditionDialog(net);
        // EM over the whole network when a family has missing values; null when it has none (#803)
        Map<LearningNode, float[][]> expected = getExpectedCounts(variables);
        for(int i = 0; i < length; i++) {
            variable  = (LearningNode)variables.get(i);
            arrayNijk = getFrequencies(variable, variable.getParents(), expected);                        
            table     = variable.getProbabilityFunction();
            parentsLength = variable.getParentsSize();
for2:       for (int j = 0; j < parentsLength; j++) {
            	Node pai = variable.getParents().get(j);
            	for (int k = 0; k < table.variableCount(); k++) {
            		if (pai == table.getVariableAt(k)) {
            			continue for2;
            		}            		
            	}
                table.addVariable(pai);
            }
            getProbability(arrayNijk, variable); 
        }                
        
        
        this.normalizeCPTs(net); // normalize the CPT of all nodes in the network
        
        controller.showProbabilisticNetwork(net);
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
	protected void normalizeCPTs(ProbabilisticNetwork net) {
		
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
}
