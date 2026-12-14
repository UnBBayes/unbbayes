package unbbayes.learning;

import java.awt.BorderLayout;
import java.awt.Container;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.ItemEvent;
import java.awt.event.ItemListener;
import java.awt.event.MouseEvent;
import java.awt.event.MouseListener;
import java.util.ArrayList;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;

import unbbayes.prs.Node;
import unbbayes.prs.bn.LearningNode;

public class OrdenationWindow extends JDialog {	
    
	/** Serialization runtime version number */
	private static final long serialVersionUID = 0;		
	
    private String[] metrics = {AlgorithmController.METRICS.MDL.name(),AlgorithmController.METRICS.GH.name(), AlgorithmController.METRICS.GHS.name(), AlgorithmController.METRICS.BDEU.name(),
    		AlgorithmController.METRICS.BIC.name(), AlgorithmController.METRICS.AIC.name(), AlgorithmController.METRICS.K2.name()};		
	private String[] paradigms = {AlgorithmController.PARADIGMS.Scoring.name(),AlgorithmController.PARADIGMS.IC.name()};	
	private String[] scoringAlgorithms = {AlgorithmController.SCORING_ALGORITHMS.K2.name(),AlgorithmController.SCORING_ALGORITHMS.B.name(), AlgorithmController.SCORING_ALGORITHMS.HillClimbing.name(),
			AlgorithmController.SCORING_ALGORITHMS.Tabu.name(), AlgorithmController.SCORING_ALGORITHMS.GES.name(),
			AlgorithmController.SCORING_ALGORITHMS.GES_DAG.name(), AlgorithmController.SCORING_ALGORITHMS.MMHC.name()};
	// CBL-A and CBL-B are not offered here (#391; Rommel 2026-12-09): they are the weakest learners in the
	// benchmark (learning-benchmark finding 5), and CBL-B could return a directed cycle. They remain in the API
	// (AlgorithmController.INDEPENDENCE_ALGORITHM_CBLA, _CBLB). Package-private so a test can read it without a display.
	static final String[] IC_ALGORITHMS = {
			AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE, AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG};     
    private JPanel northPanel;			
    private JPanel southPanel;
    private JPanel centerPanel;
    private JPanel buttonPanel;
    private JPanel ordenationPanel;
    private JPanel decisionPanel;
    public  JProgressBar progress;
    public  JLabel label;
    private JButton upButton;
    private JButton downButton;
    private JButton continueButton;
    private JButton relationsButton;
    private JList  ordenationJL;
    private DefaultListModel  listModel;
    private JComboBox algorithmsList;
    private JTextField txtParam;    
    private JComboBox paradigmList;
    private JComboBox metricList;
	private ArrayList<Node> variables;
	private OrdenationInterationController ordenationController;
	
	public OrdenationWindow(ArrayList<Node> variables){
	    super(LearningWindows.owner(),LearningWindows.title(),true);	    
	    this.variables = variables;
	    Container container = getContentPane();	    
        container.add(getCenterPanel(), BorderLayout.CENTER);                
        container.add(getSouthPanel(),BorderLayout.SOUTH);
        ordenationController = new OrdenationInterationController(variables,this);   
        setResizable(false);
        pack();
        setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
        setVisible(true); 
        
	}
	
	public OrdenationInterationController getController(){
		return ordenationController;
	}
	
	public JList getOrdenationJL(){
		return ordenationJL;		
	}	
	
	public JComboBox getMetricList(){
		return metricList;
	}

	public JComboBox getAlgorithmList(){
		return algorithmsList;
	}
	
	public int getIcSize(){
		return IC_ALGORITHMS.length;		
	}
	
	/**
	 * @deprecated use {@link #getScoringSize()} instead.
	 */
	public int getPonctuationSize(){
		return scoringAlgorithms.length;		
	}
	
	
	public int getScoringSize(){
		return scoringAlgorithms.length;		
	}
	
	
	public int getMetricsSize(){
		return metrics.length;		
	}
	
	public String getIcAlgorithms(int index){
		return IC_ALGORITHMS[index];				
	}
	
	public String getPonctuatioAlgorithms(int index){
		return scoringAlgorithms[index];				
	}
	
	public String getMetrics(int index){
		return metrics[index];				
	}
	
	private JPanel getSouthPanel(){
		southPanel = new JPanel(new GridLayout(2,1,5,5));
		label      = new JLabel(LearningWindows.text("progressVariableLabel"));
        progress   = new JProgressBar(JProgressBar.HORIZONTAL,0,100);
        progress.setStringPainted(true);
        southPanel.add(label);
        southPanel.add(progress);
        return southPanel;		
	}
	
	private JPanel getCenterPanel(){
		centerPanel = new JPanel(new GridLayout(1,2));
        centerPanel.add(getOrdenationPanel());
        centerPanel.add(getDecisionPanel());
        return centerPanel;		
	}
	
	private JPanel getOrdenationPanel(){
	   ordenationPanel  = new JPanel(new BorderLayout());
       listModel        = new DefaultListModel();
       insertList();
       ordenationJL     = new JList(listModel);
       JScrollPane ordenationJLScrollPane = new JScrollPane(ordenationJL);
       ordenationJL.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
       ordenationJL.setSelectedIndex(0);
       ordenationPanel.add(new JLabel(LearningWindows.text("variableOrderLabel")), BorderLayout.NORTH);
       ordenationPanel.add(ordenationJLScrollPane, BorderLayout.CENTER);
       ordenationJL.addMouseListener(doubleClickEvent);
       return ordenationPanel;
	}
	
	private JPanel getDecisionPanel(){
        decisionPanel  = new JPanel(new BorderLayout());
        decisionPanel.add(getNorthPanel(), BorderLayout.NORTH);        
        decisionPanel.add(getButtonPanel(),BorderLayout.CENTER);
        return decisionPanel;		
	}
	
	private JPanel getNorthPanel(){
		northPanel = new JPanel(new GridLayout(3,2,3,3));
		paradigmList = new JComboBox(paradigms);		
		northPanel.add(new JLabel(LearningWindows.text("paradigmLabel")));		
		northPanel.add(paradigmList);
		northPanel.add(new JLabel(LearningWindows.text("algorithmLabel")));		
		algorithmsList = new JComboBox(scoringAlgorithms);
        northPanel.add(algorithmsList);  
        northPanel.add(new JLabel(LearningWindows.text("metricLabel")));
	    metricList = new JComboBox(metrics);
	    northPanel.add(metricList);			        			
	    // the benchmark's best learner, GES with BIC, not the first items (K2 and MDL) (#1083, D2)
	    LearnerDefaults.select(algorithmsList, metricList);
		paradigmList.addItemListener(paradigmEvent);		
		return northPanel;		
	}
	
	private JPanel getButtonPanel(){
		buttonPanel     = new JPanel(new GridLayout(8,1,5,5));        
        txtParam        = new JTextField();
        upButton        = new JButton(LearningWindows.text("up"));
        downButton      = new JButton(LearningWindows.text("down"));
        continueButton  = new JButton(LearningWindows.text("continue"));
        relationsButton = new JButton(LearningWindows.text("relations"));       
        buttonPanel.add(upButton);
        buttonPanel.add(downButton);
        buttonPanel.add(relationsButton);        
        buttonPanel.add(new  JLabel(LearningWindows.text("parameterLabel")));
        buttonPanel.add(txtParam);
        buttonPanel.add(continueButton);
        continueButton.addActionListener(continueEvent);
        relationsButton.addActionListener(relationsEvent);
        upButton.addActionListener(upEvent);
        downButton.addActionListener(downEvent);						
		return buttonPanel;		
	}
	
	private void insertList(){
		LearningNode aux;
		for(int i = 0 ; i< variables.size(); i++){			
			aux = (LearningNode)variables.get(i);
			listModel.addElement(aux.getName());
		}				
	}
	
	ActionListener continueEvent = new ActionListener(){		
		public void actionPerformed(ActionEvent ae){	
			ordenationController.continueEvent((String)paradigmList.getSelectedItem(),
			                                   (String)algorithmsList.getSelectedItem(),
			                                   (String)metricList.getSelectedItem(),
			                                   txtParam.getText());					
		}		
	};
	
	ActionListener upEvent = new ActionListener(){		
		public void actionPerformed(ActionEvent ae){	
			ordenationController.upEvent();					
		}		
	};
	
	ActionListener downEvent = new ActionListener(){		
		public void actionPerformed(ActionEvent ae){	
			ordenationController.downEvent();					
		}		
	};
	
	ActionListener relationsEvent = new ActionListener(){		
		public void actionPerformed(ActionEvent ae){	
			ordenationController.relationsEvent();					
		}		
	};
	
	MouseListener doubleClickEvent = new MouseListener(){
        public void mouseClicked(MouseEvent e){
        	ordenationController.doubleClickEvent(e);            
        }
        public void mousePressed(MouseEvent e){}
        public void mouseReleased(MouseEvent e){}
        public void mouseEntered(MouseEvent e){}
        public void mouseExited(MouseEvent e){}
    };	
    
    ItemListener paradigmEvent = new ItemListener(){
    	public void itemStateChanged(ItemEvent ie){ 
    		ordenationController.paradigmEvent(paradigmList.getSelectedIndex());
    	}    		    	  	
    };

}
