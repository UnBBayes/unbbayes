package unbbayes.learning;

import java.util.ArrayList;

import unbbayes.prs.Node;


public class CompactInterationController {
    
     
    private  CompactFileWindow frame;	
    
	public CompactInterationController(CompactFileWindow frame){
		this.frame = frame;
	}
	
	public void actionYes(ArrayList<Node> variablesVector){
		frame.dispose();
		new CompactChooseWindow(variablesVector);				
	}
	
	public void actionNo(){
	    frame.dispose();			
	}

}
