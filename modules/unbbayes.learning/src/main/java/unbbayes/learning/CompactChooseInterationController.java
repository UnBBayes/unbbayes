package unbbayes.learning;

import java.util.ArrayList;

import javax.swing.JComboBox;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;
public class CompactChooseInterationController {
	
	private CompactChooseWindow frame;
	
	public CompactChooseInterationController(CompactChooseWindow frame){
		this.frame = frame;		
	}
	
	public void actionOk(JComboBox variablesCombo, ArrayList<Node> variablesVector){
		frame.dispose();
		String name = (String)variablesCombo.getSelectedItem();
            LearningNode aux;
            for (int i = 0 ; i < variablesVector.size() ;i++ ){
                aux = (LearningNode)variablesVector.get(i);
                if (aux.getName().equals(name)){
                    aux.isRep(true);
                    break;
                }
            }            
	}
	
	public void actionCancel(){
	    frame.dispose();	
	}	

}
