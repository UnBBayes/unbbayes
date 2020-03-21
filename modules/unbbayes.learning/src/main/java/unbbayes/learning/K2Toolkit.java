package unbbayes.learning;

import java.util.ArrayList;
import java.util.List;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
import unbbayes.util.SetToolkit;


public abstract class K2Toolkit extends ScoringToolkit{
	
     
    protected void constructPredecessors(List<Node> list){ 
        LearningNode aux;
        int length = list.size();
        for(int i = length - 1; i > 0  ; i--){
            aux = (LearningNode)list.get(i);
                for (int j = i-1; j > -1 ; j--){
                    aux.adicionaPredecessor((LearningNode)list.get(j));
                }
        }
    }    
    
    protected Object[] getZMax(LearningNode variable){    	
        LearningNode z = null;
        ArrayList<Node> parents;
        ArrayList<Node> zVector;
        double maxAux;
        maxAux = 0.0;
        double max = -1*Double.MAX_VALUE;       
        zVector = difference(SetToolkit.clone(variable.getPredecessores()), variable.getPais());
        int length = zVector.size();
        for (int i = 0 ; i < length; i++ ){
            parents = union(SetToolkit.clone(variable.getPais()), (LearningNode)zVector.get(i));
            maxAux  = getG(variable,parents);
            if (max < maxAux){
                max = maxAux;
                z = (LearningNode)zVector.get(i);
            }
        }
        return new Object[]{z,new Double(max)};        
    }    
    
    protected ArrayList<Node> union(ArrayList<Node> list, LearningNode variable){
        if (list == null){
            list = new ArrayList<Node>();
        }
        list.add(variable);
        return list;
    }
    
    protected ArrayList<Node> difference(ArrayList<Node> list1, ArrayList<Node> list2){
        LearningNode aux;
        LearningNode aux2;
        ArrayList<Node> listReturn = SetToolkit.clone(list1);
        for (int i = 0 ;  i < listReturn.size(); i++ ){
            aux = (LearningNode)listReturn.get(i);
            for (int j = 0 ; j < list2.size() ; j++ ){
                aux2 = (LearningNode)list2.get(j);
                if (aux2.getName().equals(aux.getName())){
                    listReturn.remove(i);
                }
            }
        }
        return listReturn;
    }
    
    
    

}
