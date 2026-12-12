package unbbayes.learning;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.util.SetToolkit;

public abstract class BToolkit extends ScoringToolkit{
	
	protected double[][] gMatrix;
    protected boolean[] forefathers;
    protected boolean[] descendants;
    protected List<Node> variablesVector;
    
	protected double[][] getGMatrix(){	
      return new double[variablesVector.size()][variablesVector.size()];
    }
    
    protected void constructGMatrix(){
    	double gi = 0;
    	double gk = 0;
    	LearningNode variable;
    	LearningNode aux;
    	ArrayList<Node> parentsAux;
    	for(int i = 0; i < variablesVector.size(); i++){
            variable   = (LearningNode)variablesVector.get(i);            
       		gi = getG(variable,variable.getPais());
       		for(int j = 0; j < variablesVector.size(); j++){
         	    if(i != j){
            		aux = (LearningNode)variablesVector.get(j);
            		if(isMember(aux, variable.getPais())){
               		    gMatrix[i][j]  = 0;
            		}else{
                 		parentsAux = SetToolkit.clone(variable.getPais());
                 		parentsAux.add(aux);
                 		gk = getG(variable,parentsAux);
                 		gMatrix[i][j] = gk - gi;
            		}
         		}else{
                    gMatrix[i][j] = Double.NEGATIVE_INFINITY;
                }      
       		}
    	}
    }
    
    protected boolean isMember(LearningNode variable, ArrayList<Node> list){
        for(int i = 0 ; i < list.size(); i++){
            if(variable.getName().equals(((LearningNode)list.get(i)).getName())){
                return true;
        	}
      	}
      	return false;
    }	
    
    /**
     * Relative tolerance under which two score gains count as a tie (issue #779). Equivalent
     * arcs (an arc and its reverse under MDL, for example) have the same gain in exact arithmetic,
     * but the computed values differ by a few ulps (about 1e-14 relative), and the sign of that
     * noise differs between macOS/arm64 and Linux/x86_64. Real differences between gains are many
     * orders of magnitude above this tolerance.
     */
    protected static final double TIE_TOLERANCE = 1e-9;

    /**
     * Finds the cell of {@link #gMatrix} with the largest gain: row {@code i} is the child,
     * column {@code j} the candidate parent.
     * <p>
     * Ties (gains within {@link #TIE_TOLERANCE} of each other, relative) are broken by
     * {@link #preferredOnTie(int, int, int, int)}, so the learned network no longer depends on
     * floating-point noise and is the same on every platform. Before issue #779 the last cell
     * scanned with {@code >=} won, which let a one-ulp difference reverse arcs on macOS.
     *
     * @return {@code {i, j}}, the child and parent of the best arc.
     */
    protected int[] maxMatrix(){
        int vector[] = new int[2];
        double max = Double.NEGATIVE_INFINITY;
        boolean found = false;
        for (int i = 0; i < variablesVector.size(); i++) {
            for (int j = 0; j < variablesVector.size(); j++) {
                double value = gMatrix[i][j];
                if (!found) {
                    // the first cell is the first candidate, even when it is -infinity
                    found = true;
                } else if (isTie(value, max)) {
                    if (!preferredOnTie(i, j, vector[0], vector[1])) {
                        continue;
                    }
                    // A tie winner may be slightly below the best gain seen. Keep the largest as the
                    // reference, so a chain of near-ties cannot drift it down and let a later cell
                    // that only ties with the real maximum win outright (issue #1388).
                    vector[0] = i;
                    vector[1] = j;
                    max = Math.max(max, value);
                    continue;
                } else if (value < max) {
                    continue;
                }
                vector[0] = i;
                vector[1] = j;
                max = value;
            }
        }
        return vector;
    }

    /**
     * @return true if the two gains are equal up to {@link #TIE_TOLERANCE} (relative to the larger
     *         magnitude, and at least absolute for gains near zero). Infinite values tie only with an
     *         equal value.
     */
    protected static boolean isTie(double a, double b) {
        if (Double.isInfinite(a) || Double.isInfinite(b)) {
            return a == b;
        }
        return Math.abs(a - b) <= TIE_TOLERANCE * Math.max(1.0, Math.max(Math.abs(a), Math.abs(b)));
    }

    /**
     * Tie-break between two arcs with the same gain: the arc whose parent comes before its child
     * in the column order of the data wins (as K2 orders them); then the lower child index; then
     * the lower parent index.
     *
     * @param i  child of the candidate arc.
     * @param j  parent of the candidate arc.
     * @param bi child of the current best arc.
     * @param bj parent of the current best arc.
     * @return true if the candidate arc should replace the current best one.
     */
    protected static boolean preferredOnTie(int i, int j, int bi, int bj) {
        boolean forward = j < i;
        boolean bestForward = bj < bi;
        if (forward != bestForward) {
            return forward;
        }
        if (i != bi) {
            return i < bi;
        }
        return j < bj;
    }

  	protected void setForefathers(LearningNode variable){
        LearningNode aux;
        ArrayList<Node> list = variable.getPais();
        for(int j = 0 ; j < variablesVector.size(); j++)
           if(variable.getName().equals(((LearningNode)variablesVector.get(j)).getName())){
                forefathers[j] = true;
                break;
        }
        for(int i = 0 ; i < list.size();i++){
            aux = (LearningNode)list.get(i);
            setForefathers(aux);
        }
    }
    
    protected void setDescendants(LearningNode variable){
        LearningNode aux;	
     	LearningNode aux2;
     	ArrayList<Node> list;
     	for(int j = 0 ; j < variablesVector.size(); j++){
            if(variable.getName().equals(((LearningNode)variablesVector.get(j)).getName())){
                descendants[j] = true;
                break;
     		}
        }
     	for(int i = 0 ; i < variablesVector.size();i++){
         	aux  = (LearningNode)variablesVector.get(i);
         	list =  aux.getPais();
         	for(int j = 0 ; j < list.size(); j++){
            	aux2 = (LearningNode)list.get(j);
            	if(variable.getName().equals(aux2.getName())){
                	setDescendants(aux);
            	}
         	}
     	}
  	}
    
    			
	
}
