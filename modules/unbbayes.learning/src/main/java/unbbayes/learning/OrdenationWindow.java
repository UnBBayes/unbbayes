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
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.text.MessageFormat;
import java.util.ArrayList;

import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JCheckBox;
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

/**
 * The algorithm window of Tools &gt; Learning: the variable order, the paradigm, algorithm, metric and
 * parameter, and (#1863) bootstrap averaging for Tabu and HillClimbing, with its progress and a Cancel.
 */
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
    /** Bootstrap averaging (#1863): the option, its three fields and the Cancel shown while it runs. */
    private JCheckBox bootstrapCheck;
    private JTextField resamplesField;
    private JTextField thresholdField;
    private JTextField seedField;
    private JButton cancelRunButton;
    /** PC-stable's bound on sparse tests (#2266): what it is, and the "no limit" option. */
    private JLabel pcBoundLabel;
    private JCheckBox pcNoLimitCheck;
	private ArrayList<Node> variables;
	private OrdenationInterationController ordenationController;
	
	/**
	 * Opens the window without the data: bootstrap averaging is not offered (TAN and BAN).
	 *
	 * @param variables the variables to learn; the window shows until the user continues or closes it
	 */
	public OrdenationWindow(ArrayList<Node> variables){
		this(variables, null, null, 0, false, true);
	}

	/**
	 * Opens the window with the data it learns from, so it can offer bootstrap averaging (#1863), which
	 * runs here before the window closes.
	 *
	 * @param variables  the variables to learn
	 * @param matrix     the state indexes, one row per case
	 * @param vector     how many times each row occurs, for compacted data; may be null
	 * @param caseNumber the number of rows read
	 * @param compacted  whether the rows carry a count
	 */
	public OrdenationWindow(ArrayList<Node> variables, int[][] matrix, int[] vector, long caseNumber,
			boolean compacted){
		this(variables, matrix, vector, caseNumber, compacted, true);
	}

	/**
	 * @param show whether to show the (modal) window now; false lets a test drive it
	 * @see #OrdenationWindow(ArrayList, int[][], int[], long, boolean)
	 */
	OrdenationWindow(ArrayList<Node> variables, int[][] matrix, int[] vector, long caseNumber,
			boolean compacted, boolean show){
	    super(LearningWindows.owner(),LearningWindows.title(),true);	    
	    this.variables = variables;
        ordenationController = new OrdenationInterationController(variables,this);   
        if (matrix != null) {
        	ordenationController.setLearningData(matrix, vector, caseNumber, compacted);
        }
	    Container container = getContentPane();	    
        container.add(getCenterPanel(), BorderLayout.CENTER);                
        container.add(getSouthPanel(),BorderLayout.SOUTH);
        updateBootstrapOption();
        updatePcBoundOption();
        // closing the window stops a bootstrap run, which would otherwise go on with nobody waiting
        addWindowListener(new WindowAdapter() {
        	public void windowClosing(WindowEvent e) {
        		ordenationController.cancelBootstrap();
        	}
        });
        setResizable(false);
        pack();
        setLocationRelativeTo(getOwner()); // centred on the UnBBayes window (#492)
        if (show) {
        	setVisible(true); 
        }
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
	
	/** @return the "Average over bootstrap resamples" option (#1863) */
	public JCheckBox getBootstrapCheck(){
		return bootstrapCheck;
	}

	/** @return the field for the number of resamples */
	public JTextField getResamplesField(){
		return resamplesField;
	}

	/** @return the field for the arc-strength threshold */
	public JTextField getThresholdField(){
		return thresholdField;
	}

	/** @return the field for the seed of the resampling */
	public JTextField getSeedField(){
		return seedField;
	}

	/** @return the button that cancels a bootstrap run, shown while one runs */
	public JButton getCancelRunButton(){
		return cancelRunButton;
	}

	/** @return the button that continues with the chosen algorithm */
	JButton getContinueButton(){
		return continueButton;
	}

	/** @return the paradigm list */
	JComboBox getParadigmList(){
		return paradigmList;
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
        JPanel options = new JPanel(new BorderLayout(3,3));
        options.add(getPcBoundPanel(), BorderLayout.NORTH);
        options.add(getBootstrapPanel(), BorderLayout.CENTER);
        decisionPanel.add(options, BorderLayout.SOUTH);
        return decisionPanel;		
	}

	/** PC-stable's rows-per-degree-of-freedom bound and its "no limit (may be slow)" option (#2266). */
	private JPanel getPcBoundPanel(){
		JPanel panel = new JPanel(new GridLayout(2,1,3,3));
		pcBoundLabel = new JLabel();
		pcNoLimitCheck = new JCheckBox(LearningWindows.text("pcNoLimitCheck"));
		pcNoLimitCheck.setToolTipText(LearningWindows.text("pcNoLimitTooltip"));
		pcNoLimitCheck.addItemListener(new ItemListener(){
			public void itemStateChanged(ItemEvent ie){
				updatePcBoundOption();
			}
		});
		panel.add(pcBoundLabel);
		panel.add(pcNoLimitCheck);
		return panel;
	}

	/** @return whether PC-stable or PC-stable-DAG is the chosen learner */
	private boolean isPcStableChosen(){
		Object algorithm = algorithmsList == null ? null : algorithmsList.getSelectedItem();
		return AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE.equals(algorithm)
				|| AlgorithmController.INDEPENDENCE_ALGORITHM_PC_STABLE_DAG.equals(algorithm);
	}

	/** Shows the bound in use; the label and the option are enabled only for PC-stable. */
	void updatePcBoundOption(){
		if (pcNoLimitCheck == null) {
			return; // the lists fire while the window is being built
		}
		boolean offered = isPcStableChosen();
		pcNoLimitCheck.setEnabled(offered);
		pcBoundLabel.setEnabled(offered);
		pcBoundLabel.setText(offered && pcNoLimitCheck.isSelected() ? LearningWindows.text("pcNoBoundLabel")
				: java.text.MessageFormat.format(LearningWindows.text("pcBoundLabel"),
						new java.text.DecimalFormat("0.##").format(
								unbbayes.learning.constraint.PCStable.TOOLKIT_MIN_ROWS_PER_DEGREE_OF_FREEDOM)));
	}

	/**
	 * @return the parameter for the learner: the text field, with {@code ", rows=0"} added when
	 *         PC-stable runs with no limit (#2266)
	 */
	String learnerParameter(){
		String param = txtParam.getText();
		return isPcStableChosen() && pcNoLimitCheck.isSelected() ? param + ", rows=0" : param;
	}

	/** @return the "no limit (may be slow)" option of PC-stable (#2266) */
	public JCheckBox getPcNoLimitCheck(){
		return pcNoLimitCheck;
	}

	/** @return the parameter field (alpha for PC-stable, options for Tabu and HillClimbing) */
	JTextField getParameterField(){
		return txtParam;
	}

	/** @return the label that shows PC-stable's bound (#2266) */
	public JLabel getPcBoundLabel(){
		return pcBoundLabel;
	}

	/** The bootstrap averaging option and its fields, with the benchmark's defaults (#1863). */
	private JPanel getBootstrapPanel(){
		JPanel bootstrapPanel = new JPanel(new BorderLayout(3,3));
		bootstrapCheck = new JCheckBox(LearningWindows.text("bootstrapCheck"));
		bootstrapCheck.setToolTipText(LearningWindows.text("bootstrapTooltip"));
		bootstrapCheck.addItemListener(new ItemListener(){
			public void itemStateChanged(ItemEvent ie){
				updateBootstrapOption();
			}
		});
		JPanel fields = new JPanel(new GridLayout(3,2,3,3));
		resamplesField = new JTextField(String.valueOf(BootstrapStructureRunner.DEFAULT_RESAMPLES));
		thresholdField = new JTextField(String.valueOf(BootstrapStructureRunner.DEFAULT_THRESHOLD));
		seedField = new JTextField(String.valueOf(BootstrapStructureRunner.DEFAULT_SEED));
		fields.add(new JLabel(LearningWindows.text("bootstrapResamplesLabel")));
		fields.add(resamplesField);
		fields.add(new JLabel(LearningWindows.text("bootstrapThresholdLabel")));
		fields.add(thresholdField);
		fields.add(new JLabel(LearningWindows.text("bootstrapSeedLabel")));
		fields.add(seedField);
		bootstrapPanel.add(bootstrapCheck, BorderLayout.NORTH);
		bootstrapPanel.add(fields, BorderLayout.CENTER);
		return bootstrapPanel;
	}

	/**
	 * Enables the bootstrap option only for Tabu and HillClimbing, and only when the window has the data;
	 * otherwise it is cleared. Its fields follow the option.
	 */
	void updateBootstrapOption(){
		if (bootstrapCheck == null) {
			return; // the lists fire while the window is being built
		}
		boolean running = ordenationController != null && ordenationController.isBootstrapRunning();
		boolean offered = ordenationController != null && ordenationController.hasLearningData()
				&& BootstrapStructureRunner.supports((String) paradigmList.getSelectedItem(),
						(String) algorithmsList.getSelectedItem());
		if (!offered && bootstrapCheck.isSelected()) {
			bootstrapCheck.setSelected(false); // fires this method again, which sets the fields
			return;
		}
		bootstrapCheck.setEnabled(offered && !running);
		boolean fieldsOn = offered && bootstrapCheck.isSelected() && !running;
		resamplesField.setEnabled(fieldsOn);
		thresholdField.setEnabled(fieldsOn);
		seedField.setEnabled(fieldsOn);
	}

	/** @return whether the user asked for bootstrap averaging and it is offered */
	boolean isBootstrapChosen(){
		return bootstrapCheck.isEnabled() && bootstrapCheck.isSelected();
	}

	/**
	 * A bootstrap run started: the choices are locked, the progress starts at 0 and Cancel shows.
	 *
	 * @param total the number of resamples
	 */
	void bootstrapStarted(int total){
		setInputsEnabled(false);
		cancelRunButton.setVisible(true);
		cancelRunButton.setEnabled(true);
		showBootstrapProgress(0, total);
	}

	/**
	 * Shows how many resamples are done, in the label and the progress bar.
	 *
	 * @param done  the resamples learned so far
	 * @param total the resamples of the run
	 */
	void showBootstrapProgress(int done, int total){
		label.setText(MessageFormat.format(LearningWindows.text("bootstrapProgress"), done, total));
		progress.setValue(total == 0 ? 0 : (int) (100L * done / total));
	}

	/** A bootstrap run ended (learned, failed or cancelled): the choices are unlocked again. */
	void bootstrapEnded(){
		cancelRunButton.setVisible(false);
		label.setText(LearningWindows.text("progressVariableLabel"));
		progress.setValue(0);
		setInputsEnabled(true);
	}

	/** Locks or unlocks everything the user could change while a run goes on. */
	private void setInputsEnabled(boolean enabled){
		paradigmList.setEnabled(enabled);
		algorithmsList.setEnabled(enabled);
		// the IC paradigm has no metric
		metricList.setEnabled(enabled && paradigmList.getSelectedIndex() == 0);
		txtParam.setEnabled(enabled);
		upButton.setEnabled(enabled);
		downButton.setEnabled(enabled);
		relationsButton.setEnabled(enabled);
		continueButton.setEnabled(enabled);
		ordenationJL.setEnabled(enabled);
		updateBootstrapOption();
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
		// bootstrap averaging is offered for Tabu and HillClimbing only (#1863)
		algorithmsList.addItemListener(new ItemListener(){
			public void itemStateChanged(ItemEvent ie){
				updateBootstrapOption();
				updatePcBoundOption();
			}
		});
		return northPanel;		
	}
	
	private JPanel getButtonPanel(){
		buttonPanel     = new JPanel(new GridLayout(8,1,5,5));        
        txtParam        = new JTextField();
        upButton        = new JButton(LearningWindows.text("up"));
        downButton      = new JButton(LearningWindows.text("down"));
        continueButton  = new JButton(LearningWindows.text("continue"));
        relationsButton = new JButton(LearningWindows.text("relations"));       
        cancelRunButton = new JButton(LearningWindows.text("bootstrapCancel"));
        cancelRunButton.setVisible(false); // only while a bootstrap run goes on (#1863)
        buttonPanel.add(upButton);
        buttonPanel.add(downButton);
        buttonPanel.add(relationsButton);        
        buttonPanel.add(new  JLabel(LearningWindows.text("parameterLabel")));
        buttonPanel.add(txtParam);
        buttonPanel.add(continueButton);
        buttonPanel.add(cancelRunButton);
        cancelRunButton.addActionListener(new ActionListener(){
        	public void actionPerformed(ActionEvent ae){
        		ordenationController.cancelBootstrap();
        	}
        });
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
				BootstrapStructureRunner bootstrap = null;
			if (isBootstrapChosen()) {
				try {
					bootstrap = BootstrapStructureRunner.parse(resamplesField.getText(), thresholdField.getText(),
							seedField.getText());
				} catch (IllegalArgumentException e) {
					// an option out of range: say which, and stay in the window (#1863)
					ordenationController.showError(e.getMessage());
					return;
				}
			}
			ordenationController.continueEvent((String)paradigmList.getSelectedItem(),
			                                   (String)algorithmsList.getSelectedItem(),
			                                   (String)metricList.getSelectedItem(),
			                                   learnerParameter(), bootstrap);					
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
