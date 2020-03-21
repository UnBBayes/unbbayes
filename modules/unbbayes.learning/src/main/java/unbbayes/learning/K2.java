package unbbayes.learning;


import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

/**
 * 	 This class implements those methods needed for the k2 algorithm to work.
 * 	 The k2 algorithm is a learning algorithm which uses scoring search.
 *   @author     Danilo Custódio
 *   @version    1.0
 *   @see TAprendizagemTollKit
 */

public class K2 extends K2Toolkit{

    private List<Node> variablesVector;  
    
    
    public K2(List<Node> variables, int[][] dataBase, int vector[], long 
            caseNumber, String metric, String param, boolean compacted){    	
    	Object[]  zMax;
    	LearningNode z;
        LearningNode variable;                
        this.compacted = compacted;
    	this.variablesVector = variables;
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
    	    int length = variables.size();        
            constructPredecessors(variablesVector);                        
        	for(int i = 0; i < length;i++){
            	continueFlag      = true;
            	variable          = (LearningNode)variablesVector.get(i);
            	pOld              = getG(variable,null);
            	parentsLength     = variable.getNumeroMaximoPais();                         
            	while (continueFlag && variable.getTamanhoPais() < parentsLength){
                	zMax = getZMax((LearningNode)variable.clone());
                	z    = (LearningNode)zMax[0];
                	pNew = ((Double)zMax[1]).doubleValue();
                	if (pNew - pOld > variation){
                    	pOld = pNew;
                    	union(variable.getPais(), z);
                	} else{
                    	continueFlag = false;
                	}
            	}            	
        	}
        } catch(NumberFormatException e){
        	e.printStackTrace();
        }                   
    }
}