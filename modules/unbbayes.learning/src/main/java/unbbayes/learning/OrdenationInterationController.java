package unbbayes.learning;


import java.awt.event.MouseEvent;
import java.util.ArrayList;

import javax.swing.DefaultListModel;
import javax.swing.JComboBox;
import javax.swing.JList;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

public class OrdenationInterationController {
	
	private ArrayList<Node> variables;
	private OrdenationWindow frame;
	/*Paradigm algorithm metric parameter*/
	private String[] pamp;

	/** Whether the user moved a variable in the order list; K2 on an unchanged order gets a warning (#1083). */
	private boolean orderChanged = false;

	/** Asks about K2 without an order; a message box unless a test sets another (#1083). */
	private LearnerDefaults.OrderWarningPrompt orderWarningPrompt = new LearnerDefaults.OrderWarningPrompt() {
		public LearnerDefaults.OrderWarningChoice ask() {
			return showOrderWarning();
		}
	};
	
	public OrdenationInterationController(ArrayList<Node> variables, OrdenationWindow frame){
		this.variables = variables;
		this.frame = frame;				
		pamp = new String[4];			
	}
	
	public void upEvent(){
		JList ordenationJL = frame.getOrdenationJL();		
		DefaultListModel listModel   =  (DefaultListModel)ordenationJL.getModel();
		ArrayList<Node> auxVector = new ArrayList<Node>();
        String auxName = (String)ordenationJL.getSelectedValue();
        LearningNode aux = null;
        int index = ordenationJL.getSelectedIndex();
        if (index != 0){
            orderChanged = true;
            listModel.remove(index);
            index--;
            listModel.add(index, auxName);
            for (int i = 0 ; i < variables.size() ; i++ ){
                 aux = (LearningNode)variables.get(i);
                 if (aux.getName().equals(auxName)){
                     variables.remove(i);
                     for(int j = 0; j < i -1 ; j++){
                         auxVector.add(variables.get(j));
                     }
                     auxVector.add(aux);
                     for (int k = i -1 ; k < variables.size() ; k++){
                          auxVector.add(variables.get(k));
                     }
                     variables = auxVector;            
                     ordenationJL.setSelectedIndex(index);
                     break;
                 }
            }
        }			        
	}
	
	public void downEvent(){
		JList ordenationJL = frame.getOrdenationJL();		
		DefaultListModel listModel   =  (DefaultListModel)ordenationJL.getModel();
		ArrayList<Node> auxVector = new ArrayList<Node>();
        String auxName = (String)ordenationJL.getSelectedValue();
        LearningNode aux = null;
        int index = ordenationJL.getSelectedIndex();
        if (index < listModel.getSize()-1){
            orderChanged = true;
            listModel.remove(index);
            index++;
            listModel.add(index, auxName);
            for (int i = 0 ; i < variables.size() ; i++ ){
                 aux = (LearningNode)variables.get(i);
                 if (aux.getName().equals(auxName)){
                     variables.remove(i);
                     for(int j = 0; j < i +1 ; j++){
                         auxVector.add(variables.get(j));
                     }
                     auxVector.add(aux);
                     for (int k = i +1 ; k < variables.size() ; k++){
                          auxVector.add(variables.get(k));
                     }
                     variables = auxVector;    
                     ordenationJL.setSelectedIndex(index);
                     break;
                 }
            }
        }				
	}
	
	public String[] getPamp(){
		return pamp;		
	}	
	
	public void continueEvent(String p, String a, String m, String param){
		/*Paradigm Algorithm Metric Parameter*/
		// K2 on the file's own order gets a warning first (#1083, D4); null: back to the dialog to set the order
		String[] chosen = LearnerDefaults.resolve(p, a, m, param, orderChanged, orderWarningPrompt);
		if (chosen == null) {
			return;
		}
		System.arraycopy(chosen, 0, pamp, 0, pamp.length);
		if (frame != null) {
			frame.dispose();
		}
	}

	/**
	 * The K2 warning as a message box over the dialog, its texts from the Learning bundle (EN/PT).
	 *
	 * @return the user's answer; closing the box goes back to the dialog
	 */
	private LearnerDefaults.OrderWarningChoice showOrderWarning() {
		java.util.ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.learning.resources.Resources.class.getName());
		Object[] options = { resource.getString("k2UseRecommended"), resource.getString("k2KeepK2"),
				resource.getString("k2SetOrder") };
		int answer = javax.swing.JOptionPane.showOptionDialog(frame, resource.getString("k2OrderWarning"),
				resource.getString("k2OrderWarningTitle"), javax.swing.JOptionPane.DEFAULT_OPTION,
				javax.swing.JOptionPane.WARNING_MESSAGE, null, options, options[0]);
		switch (answer) {
		case 0:
			return LearnerDefaults.OrderWarningChoice.USE_RECOMMENDED;
		case 1:
			return LearnerDefaults.OrderWarningChoice.KEEP_K2;
		default:
			return LearnerDefaults.OrderWarningChoice.CANCEL;
		}
	}

	/** @param prompt asks about K2 without an order in place of the message box (tests) */
	void setOrderWarningPrompt(LearnerDefaults.OrderWarningPrompt prompt) {
		this.orderWarningPrompt = prompt;
	}

	/** @return whether the user moved a variable in the order list */
	boolean isOrderChanged() {
		return orderChanged;
	}
	
	public void relationsEvent(){
		new RelationsWindow(variables);		
	}
	

	public void doubleClickEvent(MouseEvent e){
		int nClick = e.getClickCount();
        if (nClick == 2){
             JList list = (JList)e.getSource();
             if (!list.isSelectionEmpty()){
                 LearningNode aux = null;
                 Object object = list.getSelectedValue();
                 String name = object.toString();
                 for (int i = 0 ; i < variables.size(); i++ ){
                     aux = (LearningNode)variables.get(i);
                     if (aux.getName().equals(name)){
                         break;
                     }
                 }
                 new OptionsWindow(aux);
             }
        }				
	}
	
	public void paradigmEvent(int index){			
    	JComboBox algorithmsList = frame.getAlgorithmList(); 		
        algorithmsList.removeAllItems();	    	
		JComboBox metricList = frame.getMetricList();
   	    metricList.removeAllItems();    
        if(index ==0 ){            	        	
          	for(int i = 0; i < frame.getScoringSize(); i++){			    
           		algorithmsList.addItem(frame.getPonctuatioAlgorithms(i));            		
           	}
           	for(int i = 0; i < frame.getMetricsSize(); i++){			    
           		metricList.addItem(frame.getMetrics(i));            		
           	}
           	metricList.setEnabled(true);
           	// back on score-based search: the default learner again, not the first items (#1083)
           	LearnerDefaults.select(algorithmsList, metricList);
	    } else if(index == 1) {	    	
	 	    for(int i = 0; i < frame.getIcSize(); i++){			    
           		algorithmsList.addItem(frame.getIcAlgorithms(i));            		
		    }            	            	
		    metricList.setEnabled(false);
        }		
	}	
	
	public ArrayList<Node> getVariables(){
		return this.variables;	
	}

}
