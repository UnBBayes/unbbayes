package unbbayes.gui.mebn.finding;

import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.gui.mebn.NumberWords;
import java.awt.Component;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JToolBar;
import javax.swing.border.TitledBorder;
import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.ParcialStateException;
import unbbayes.gui.mebn.auxiliary.ListCellRenderer;
import unbbayes.gui.mebn.util.OrganizerUtils;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.RandomVariableFinding;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.exception.SecondFindingException;
import unbbayes.util.Debug;

/**
 * Pane for edition of instances of the random variables (resident nodes). 
 * 
 * The panel is divided in two parts: 
 * 1) Panel for selection of node / Pane for edition of instance 
 * 2) List of instances of the node selected
 * 
 * @author Laecio Lima dos Santos
 * @version 1.0 (09/09/07)
 */

public class RandomVariableFindingEdtitionPane extends JPanel {

	private RandomVariableListPane randomVariableListPane; 
	private RandomVariableInstanceEditionPane randomVariableInstanceEditionPane; 
	private RandomVariableInstanceListPane randomVariableInstanceListPane; 
	
	private MEBNController mebnController; 
	
	private IconController iconController = IconController.getInstance(); 
  	private static ResourceBundle resource = 
  		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());

  	private static final String SELECTION_PANE = "SelectionPane"; 
  	private static final String EDITION_PANE = "EditionPane"; 
  	
  	private List<RandomVariableFinding> instanceSelected = new ArrayList<RandomVariableFinding>(); 
  	private IResidentNode residentSelected = null; 
	private boolean editingInstance = false; //user adding a new instance or only editing a instance previous created. 
	
  	private JPanel upperPanel; 
  	private JPanel downPanel; 
  	
	public RandomVariableFindingEdtitionPane(){
		//empty
	}
  	
	public RandomVariableFindingEdtitionPane(MEBNController mebnController){
		
		super(new BorderLayout()); 
		
		this.mebnController = mebnController; 
		
		upperPanel = new JPanel(new BorderLayout());
		randomVariableListPane = new RandomVariableListPane(); 
		upperPanel.add(randomVariableListPane, BorderLayout.CENTER); 
		
		downPanel = new JPanel(new BorderLayout()); 
		downPanel.add(new RandomVariableInstanceListPane(), BorderLayout.CENTER); 
		
		this.add(upperPanel, BorderLayout.CENTER); 
		this.add(downPanel, BorderLayout.PAGE_END); 
	}
	
	public void showRandomVariableInstanceListPane(IResidentNode node){
		downPanel.removeAll(); 
		randomVariableInstanceListPane = new RandomVariableInstanceListPane(node); 
		downPanel.add(randomVariableInstanceListPane, BorderLayout.CENTER); 
		downPanel.validate(); 
	}
	
	public void showRandomVariableEditionPane(ResidentNode node){
		upperPanel.removeAll(); 
		upperPanel.add(new RandomVariableInstanceEditionPane(node), BorderLayout.CENTER); 
		upperPanel.validate(); 
		if (NumberFindings.isNumber(node)) {
			mebnController.getMebnEditionPane().makeRoomFor(this); 
		}
	}
	
	public void showRandomVariableListPane(){
		upperPanel.removeAll(); 
		randomVariableListPane = new RandomVariableListPane(); 
		upperPanel.add(randomVariableListPane, BorderLayout.CENTER); 
		upperPanel.validate(); 
	}
	
	
	private class RandomVariableListPane extends JPanel{
		
		private JList jlistResident; 
		private JScrollPane scrollListObjectEntity; 
		private DefaultListModel listModel; 

		private JButton btnAddInstance; 
		private JButton btnRemoveInstance; 
		
		private JToolBar jtbOptions; 
		
		public RandomVariableListPane(){
			
			super(new BorderLayout()); 
			
			listModel = new DefaultListModel(); 
			
			List<ResidentNode> listResident = 
				OrganizerUtils.createOrderedResidentNodeList(
						mebnController.getMultiEntityBayesianNetwork()); 
			
			for(ResidentNode node: listResident){
				Debug.println(""+node);
				listModel.addElement(new ResidentNodeJacket(node));
			}
			
			jlistResident = new JList(listModel); 
			scrollListObjectEntity = new JScrollPane(jlistResident); 
			
			jlistResident.setCellRenderer(new ListCellRenderer(iconController.getYellowNodeIcon())); 
			
			jlistResident.addListSelectionListener(
		            new ListSelectionListener(){
		                public void valueChanged(ListSelectionEvent e) {
		                	if(jlistResident.getSelectedValue() != null){
		                		editingInstance = false; 
		                		btnRemoveInstance.setEnabled(false); 
		                    	residentSelected = (IResidentNode)(
		                    			((ResidentNodeJacket)jlistResident.getSelectedValue()).getResidentNode());  
		                    	showRandomVariableInstanceListPane((IResidentNode)(
		                    			((ResidentNodeJacket)jlistResident.getSelectedValue()).getResidentNode()));
		                	}
		                }
		            }  	
			 );
			
			jtbOptions = new JToolBar();
			jtbOptions.setLayout(new GridLayout(1,4)); 
			jtbOptions.setFloatable(false); 
			
			btnAddInstance = new JButton(iconController.getEdit()); 
			btnRemoveInstance = new JButton(iconController.getLessIcon()); 
			
			btnAddInstance.setToolTipText(resource.getString("editNodeFindingTip")); 
			btnRemoveInstance.setToolTipText(resource.getString("removeFindingTip")); 
			
			btnAddInstance.addActionListener(new ActionListener(){
				public void actionPerformed(ActionEvent e) {
					if(jlistResident.getSelectedValue() != null){
					   showRandomVariableEditionPane((ResidentNode)(
                   			((ResidentNodeJacket)jlistResident.getSelectedValue()).getResidentNode())); 
					}
				}
			}); 
			
			btnRemoveInstance.addActionListener(new ActionListener(){
				public void actionPerformed(ActionEvent e) {
					if(residentSelected != null){
						if(instanceSelected!=null){
							for(RandomVariableFinding instaSelected: instanceSelected)
								mebnController.removeFinding(instaSelected); 
							instanceSelected = new ArrayList<RandomVariableFinding>(); 
							showRandomVariableInstanceListPane(residentSelected); 
						}
					}
				}
			}); 
			
			
			jtbOptions.add(new JPanel()); 
			jtbOptions.add(btnAddInstance);
			jtbOptions.add(btnRemoveInstance);
			jtbOptions.add(new JPanel());
			
			this.add(scrollListObjectEntity, BorderLayout.CENTER);
			this.add(jtbOptions, BorderLayout.PAGE_END); 
		}		
		
		public void enableBtnRemoveInstance(){
			btnRemoveInstance.setEnabled(true); 
		}
		
		public void unableBtnRemoveInstance(){
			btnRemoveInstance.setEnabled(false); 
		}
		
        
        class ResidentNodeJacket{
        	
        	private IResidentNode resident; 
        	
        	public ResidentNodeJacket(IResidentNode resident){
        		this.resident = resident; 
        	}
        	
        	public String toString(){
        		// the count in the theme's accent colour, not fixed blue, which is unreadable in the dark theme (#573)
        		String accent = unbbayes.gui.mebn.auxiliary.MebnToolkit.toHtml(
        				unbbayes.gui.mebn.auxiliary.MebnToolkit.themeColor("Component.accentColor", "Label.foreground"));
        		return "<html>" + resident.toString() + "<font color=" + accent + ">" + 
        		" (" + resident.getRandomVariableFindingList().size() + ")" + "</font></html>"; 
        	}
        	
        	public IResidentNode getResidentNode(){
        		return resident; 
        	}
        	
        }
	}
	
	/**
	 * Pane contains: 
	 * - Name of DomainResidentNode 
	 * - List of arguments 
	 * - Selection of state
	 * - buttons for actions
	 * 
	 * @author Laecio Lima dos Santos (laecio@gmail.com)
	 * @version 1.0 (09/09/07)
	 */
	private class RandomVariableInstanceEditionPane extends JPanel{
		
		private final ResidentNode residentNode; 
		
		private JLabel nodeName; 
		
		private JComboBox comboState; 
		private JPanel paneArguments; 
		
		private FindingArgumentPane findingArgumentPane;  
		
		private JButton btnInsert; 
		private JButton btnBack; 
		
		private JToolBar jtbOptions; 
		
		private JToolBar jtbName; 
		
		public RandomVariableInstanceEditionPane(ResidentNode _residentNode){
			
			super(new BorderLayout()); 
			this.residentNode = _residentNode; 
			
			nodeName = new JLabel(residentNode.getName()); 
			nodeName.setAlignmentX(JLabel.CENTER_ALIGNMENT); 
			nodeName.setBackground(Color.YELLOW); 
			
			findingArgumentPane = new FindingArgumentPane(residentNode, mebnController); 
			
			btnBack = new JButton(iconController.getEditUndo()); 
			btnInsert = new JButton(iconController.getMoreIcon()); 
			
			btnBack.setToolTipText(resource.getString("backToNodeSelectionTip")); 
			btnInsert.setToolTipText(resource.getString("addFindingTip")); 
			
			
			jtbOptions = new JToolBar(); 
			jtbOptions.setLayout(new GridLayout(1,4));
			jtbOptions.add(new JPanel()); 
			jtbOptions.add(btnBack); 
			jtbOptions.add(btnInsert); 
			jtbOptions.add(new JPanel()); 
			jtbOptions.setFloatable(false); 
			
			btnBack.addActionListener(new ActionListener(){
				public void actionPerformed(ActionEvent e) {
					showRandomVariableListPane(); 
				}
			}); 
			
			btnInsert.addActionListener(new ActionListener(){
				public void actionPerformed(ActionEvent e) {
					try {
						ObjectEntityInstance[] arguments = findingArgumentPane.getArguments();
						if (findingArgumentPane.getNumberField() != null && !findingArgumentPane.isNumberRight()) {
							return;
						}
						Entity state = findingArgumentPane.getState(); 
						if (state instanceof SoftEvidenceEntity) {
							String commaSeparatedValues = JOptionPane.showInputDialog(mebnController.getMebnEditionPane(), 
									resource.getString("csvSoftEvidence"));
							List<Float> softEvidence = new ArrayList<Float>();
							if (commaSeparatedValues != null) {
								try {
									for (String value : commaSeparatedValues.trim().split(",")) {
										float prob = Float.parseFloat(value);
										if (prob < 0) {
											throw new IllegalArgumentException(resource.getString("nonNegativeError") + " : " + prob);
										}
										softEvidence.add(prob);
									}
									// a new one: the form stays open, and the finding added before has the one of the form (#3873)
									state = new SoftEvidenceEntity(state.getName(), softEvidence, 
											((SoftEvidenceEntity) state).getLikelihoodExtractor());
								} catch (Exception e2) {
									JOptionPane.showMessageDialog(mebnController.getMebnEditionPane(), 
											e2.getMessage(), 
											resource.getString("error"), 
											JOptionPane.ERROR_MESSAGE);
									return;
								}
							}
							if (softEvidence.isEmpty()) {
								// make sure we don't include this finding if it is empty
								state = null;
							}
						}
						if(state == null){
							JOptionPane.showMessageDialog(mebnController.getMebnEditionPane(), 
									resource.getString("stateUnmarked"), 
									resource.getString("error"), 
									JOptionPane.ERROR_MESSAGE);							
						}else{
                            mebnController.createRandomVariableFinding(residentNode, arguments, state); 
							showRandomVariableInstanceListPane(residentNode);
						}
					} catch (SecondFindingException e1) { // the node keeps the finding that it has (#3873)
						JOptionPane.showMessageDialog(mebnController.getMebnEditionPane(), 
									e1.getMessage(), 
									resource.getString("error"), 
									JOptionPane.ERROR_MESSAGE);
					} catch (IllegalArgumentException e1) { // the node became a number, or got states again, while this form was open (#2595)
						JOptionPane.showMessageDialog(mebnController.getMebnEditionPane(), 
									e1.getMessage(), 
									resource.getString("error"), 
									JOptionPane.ERROR_MESSAGE);
					} catch (ParcialStateException e1) {
						JOptionPane.showMessageDialog(mebnController.getMebnEditionPane(), 
									resource.getString("argumentMissing"), 
									resource.getString("error"), 
									JOptionPane.ERROR_MESSAGE);
					} 
				}
			}); 			
			
			this.add(new JScrollPane(findingArgumentPane), BorderLayout.CENTER); 
			this.add(jtbOptions, BorderLayout.PAGE_END); 
			
			TitledBorder titledBorder; 
			
			// the theme's border and title colours, as the other MEBN panels (#573)
			titledBorder = unbbayes.gui.mebn.auxiliary.MebnToolkit.getBorderForTabPanel(
					resource.getString("AddFinding") + ": " +residentNode.getName()); 
			
			this.setBorder(titledBorder); 
			
		}
		
	}
	
	/**
	 * List of Instances of a resident node. 
	 * 
	 * @author Laecio Lima dos Santos
	 * @version 1.0 (09/09/07)
	 *
	 */
	/** toString is what findings are compared by, so a number is written for the user's language only here (#4206). */
	private static String inTheList(RandomVariableFinding finding) {
		String text = finding.toString();
		return finding.getState() instanceof NumberEntity
				? text.substring(0, text.lastIndexOf('=') + 1) + NumberWords.write(((NumberEntity) finding.getState()).getValue())
				: text;
	}

	private class RandomVariableInstanceListPane extends JPanel{
		
		private IResidentNode residentNode; 
		
		private JList jlistFindings; 
		private JScrollPane scrollListObjectEntity; 
		private List<RandomVariableFinding> listInstances; 
		private DefaultListModel listModel; 
		
        public RandomVariableInstanceListPane(){
        	super(new BorderLayout()); 
        	
        	listInstances = new ArrayList<RandomVariableFinding>(); 
        	listModel = new DefaultListModel(); 
        	        	
        	jlistFindings = new JList(listModel); 
        	scrollListObjectEntity = new JScrollPane(jlistFindings); 
        	        	
        	this.add(scrollListObjectEntity, BorderLayout.CENTER);
        
		}
		
        public RandomVariableInstanceListPane(IResidentNode residentNode){
        	
        	super(new BorderLayout()); 
        	
        	this.residentNode = residentNode; 
        	
        	listInstances = new ArrayList<RandomVariableFinding>(); 
        	listModel = new DefaultListModel(); 
        	for(RandomVariableFinding finding: residentNode.getRandomVariableFindingList()){
        		listInstances.add(finding); 
        		listModel.addElement(finding); 
        	}
        	
        	jlistFindings = new JList(listModel); 
        	scrollListObjectEntity = new JScrollPane(jlistFindings); 
        	
        	jlistFindings.setCellRenderer(new ListCellRenderer(iconController.getEntityInstanceIcon()) {
        		@Override
        		public Component getListCellRendererComponent(JList list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
        			super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
        			setText(inTheList((RandomVariableFinding) value));
        			return this;
        		}
        	});
        	
        	jlistFindings.addListSelectionListener(
        			new ListSelectionListener(){
        				public void valueChanged(ListSelectionEvent e) {
        				     editingInstance = true; 
        				     instanceSelected = (List<RandomVariableFinding>)jlistFindings.getSelectedValuesList();  
        				     
        				     if(randomVariableListPane != null){
        				    	 randomVariableListPane.enableBtnRemoveInstance(); 
        				     }
        				}
        			}  	
        	);
        	
        	this.add(scrollListObjectEntity, BorderLayout.CENTER);
        
        }

		
	}
	
}
