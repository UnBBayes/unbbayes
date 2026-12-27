package unbbayes.gui.mebn.finding;


import java.awt.Color;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;
import java.util.Vector;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.UIManager;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import unbbayes.actions.CaseLines;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.ParcialStateException;
import unbbayes.gui.mebn.NumberWords;
import unbbayes.prs.mebn.IResidentNode;
import unbbayes.prs.mebn.NodeNumber;
import unbbayes.prs.mebn.NumberFindings;
import unbbayes.prs.mebn.OrdinaryVariable;
import unbbayes.prs.mebn.ResidentNode;
import unbbayes.prs.mebn.entity.BooleanStatesEntityContainer;
import unbbayes.prs.mebn.entity.Entity;
import unbbayes.prs.mebn.entity.NumberEntity;
import unbbayes.prs.mebn.entity.ObjectEntity;
import unbbayes.prs.mebn.entity.ObjectEntityInstance;
import unbbayes.prs.mebn.entity.SoftEvidenceEntity;
import unbbayes.prs.mebn.entity.StateLink;
import unbbayes.prs.mebn.entity.Type;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * This panel can be used for choosing which ordinary variables
 * should fill each arguments. A combo box is created, referencing
 * each argument being filled, and all ordinary variable with the expected type
 * will be on that list.
 * 
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 * @author Shou Matsumoto (cardialfly@[yahoo,gmail].com)
 * @version 1.0 06/28/07
 *
 */

public class FindingArgumentPane extends JPanel{
	
	private static final long serialVersionUID = -3224603225710915350L;
	
	private MEBNController mebnController; 
	private IResidentNode node; 
	
	@SuppressWarnings("rawtypes")
	private JComboBox states; 
	private JComboBox<ObjectEntityInstance> argument[]; 
	
	/** in place of the states, if the node is a number */
	private JTextField number;
	private final JLabel limits = new JLabel();
	private String limitsText = " ";

	private final static int MINIMUM_LINE_SIXE_PANEL = 5; 
	
	@SuppressWarnings("deprecation")
	ResourceBundle resource = ResourceController.newInstance().getBundle(
			unbbayes.gui.mebn.resources.Resources.class.getName());
	
	
	@SuppressWarnings({ "unchecked", "rawtypes" })
	public FindingArgumentPane(IResidentNode node, MEBNController mebnController){
		
		super(); 
		
		this.node = node; 
		this.mebnController = mebnController; 
		
		if(node.getOrdinaryVariableList().size() > MINIMUM_LINE_SIXE_PANEL){
		    setLayout(new GridLayout(node.getOrdinaryVariableList().size(), 1)); 
		}
		else{
			setLayout(new GridLayout(MINIMUM_LINE_SIXE_PANEL + 1 , 1 )); 
		}
		
		argument = new JComboBox[node.getOrdinaryVariableList().size()]; 
		
		JToolBar tbArgX; 
		JButton btnArgXNumber; 
		JButton btnArgXType; 
		 
		// Building JComboBox for each argument in the node

//		List<ObjectEntityInstance> instancesInContainer = 
//			mebnController.getMultiEntityBayesianNetwork().getObjectEntityContainer().getListEntityInstances(); 
		
		int i = 0; 
		
		for(OrdinaryVariable ov: node.getOrdinaryVariableList()){
			
			tbArgX = new JToolBar(); 
			
			Vector<ObjectEntityInstance> list = new Vector<ObjectEntityInstance>(); 
			list.add(null); //make sure there is the empty entry

			//Checking which instances should go to the JComboBox
			ObjectEntity entity = node.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getObjectEntityByType(ov.getValueType());
			for(ObjectEntityInstance instance: entity.getInstanceList()){
				list.add(instance);
			}
			
			argument[i] = new JComboBox<>(list);
//			argument[i].addItemListener(new ComboListener(i)); 
			
			argument[i].setSelectedIndex(0); 
			argument[i].setEditable(true);
			
			//Adicionando componentes ao painel. 
			btnArgXNumber = new JButton("" + i);
			// the theme's button colours: a fixed light tint left the theme's light text unreadable (#573)
			btnArgXType = new JButton(ov.getValueType().getName()); 
			
			tbArgX.add(btnArgXNumber); 
			tbArgX.add(btnArgXType); 
			tbArgX.add(argument[i]); 
			tbArgX.setFloatable(false); 
			
			add(tbArgX); 
			i++; 
		}

		JLabel labelState = new JLabel(resource.getString("stateLabel")); 
		
		JButton btnLabelType = null; 
		
		/* 
		 * States 
		 * Categorical e Boolean -> States Links. 
		 * Objects -> Instances of the type Object Entity. 
		 * */
		
		if (node instanceof ResidentNode && NumberFindings.isNumber((ResidentNode) node)) {
			addNumberField((ResidentNode) node);
			return;
		}

		switch(node.getTypeOfStates()){
		case IResidentNode.BOOLEAN_RV_STATES:
			btnLabelType = new JButton(resource.getString("booleanLabel")); 
			// please, note that creating an evidence indicating "Absurd" has no sense at this moment
			List<StateLink> values = new ArrayList<StateLink>(node.getPossibleValueLinkList());
			BooleanStatesEntityContainer container = new BooleanStatesEntityContainer();
			for (StateLink state : values) {
				if (state.getState().getName().compareTo(container.getAbsurdStateEntity().getName()) == 0) {
					// if the name of this (supposed) boolean state is the same of the "absurd" state, discard it
					values.remove(state);
					break;
				}
			}			
			//states = new JComboBox(node.getPossibleValueLinkList().toArray()); 
			// include possibilities for adding soft evidences
			if (isToIncludeSoftEvidences()) {
				values.add(new StateLink(new SoftEvidenceEntity(resource.getString("softEvidence"), new ArrayList<Float>(), false)));
				values.add(new StateLink(new SoftEvidenceEntity(resource.getString("likelihoodEvidence"), new ArrayList<Float>(), true)));
			}
			states = new JComboBox(values.toArray()); 
			break; 
		case IResidentNode.CATEGORY_RV_STATES:
			btnLabelType = new JButton(resource.getString("categoricalLabel")); 
			values = new ArrayList<StateLink>(node.getPossibleValueLinkList());
			if (isToIncludeSoftEvidences()) {
				values.add(new StateLink(new SoftEvidenceEntity(resource.getString("softEvidence"), new ArrayList<Float>(), false)));
				values.add(new StateLink(new SoftEvidenceEntity(resource.getString("likelihoodEvidence"), new ArrayList<Float>(), true)));
			}
			states = new JComboBox(values.toArray()); 
			break; 
		case IResidentNode.OBJECT_ENTITY:
			StateLink link = node.getPossibleValueLinkList().get(0); 
			ObjectEntity objectEntity = (ObjectEntity)link.getState();
			btnLabelType = new JButton(objectEntity.getName());
			// TODO try using some unified class instead of using a list of StateLink for boolean/categorical nodes and a list of ObjectEntityInstance for entity nodes
			List<Entity> entities = new ArrayList<Entity>(objectEntity.getInstanceList());
			if (isToIncludeSoftEvidences()) {
				entities.add(new SoftEvidenceEntity(resource.getString("softEvidence"), new ArrayList<Float>(), false));
				entities.add(new SoftEvidenceEntity(resource.getString("likelihoodEvidence"), new ArrayList<Float>(), true));
			}
			states = new JComboBox(entities.toArray()); 
			break; 
		default:
		    break; 	
		}

		JToolBar tbStates = new JToolBar();
		
		tbStates.add(labelState);
		tbStates.add(btnLabelType); 
		tbStates.add(states); 
		tbStates.setFloatable(false); 
		
		add(tbStates); 
	}
	
	/** A field for the value of a number, with its unit, its limits and the reason why a value is refused (#2595). */
	private void addNumberField(ResidentNode resident) {
		NodeNumber type = resident.getNumber();
		setLayout(new GridLayout(Math.max(MINIMUM_LINE_SIXE_PANEL + 1, argument.length + 2), 1)); // a row for the limits
		number = new JTextField();
		number.setName("findingNumber");
		JToolBar row = new JToolBar();
		row.setFloatable(false);
		JLabel label = new JLabel(resource.getString("numberValue") + " ");
		label.setLabelFor(number);
		row.add(label);
		row.add(number);
		if (type != null && type.getType().getUnit() != null) {
			row.add(new JLabel(" " + type.getType().getUnit()));
		}
		add(row);
		String text = type == null ? "" : NumberWords.limits(type.getType());
		limits.setName("findingLimits");
		limits.setText(text.isEmpty() ? " " : text);
		add(limits);
		number.getDocument().addDocumentListener(new DocumentListener() {
			@Override
			public void insertUpdate(DocumentEvent e) {
				refuse(null);
			}

			@Override
			public void removeUpdate(DocumentEvent e) {
				refuse(null);
			}

			@Override
			public void changedUpdate(DocumentEvent e) {
				refuse(null);
			}
		});
		limitsText = limits.getText();
	}

	/** @return the field of a number, or null for a node with states */
	public JTextField getNumberField() {
		return number;
	}

	/** @return whether the field of a number has a value that the node can have. If not, the pane says why */
	public boolean isNumberRight() {
		String why = NumberWords.refusal((ResidentNode) node, number.getText());
		refuse(why);
		return why == null;
	}

	/** @param why in the place of the limits, with the field in red; null shows the limits again */
	public void refuse(String why) {
		number.putClientProperty("JComponent.outline", why == null ? null : "error");
		number.repaint();
		Color error = UIManager.getColor("Actions.Red");
		limits.setForeground(why == null ? UIManager.getColor("Label.foreground") : error == null ? Color.RED.darker() : error);
		// more than one line in a narrow window
		limits.setText(why == null ? limitsText : "<html>" + why.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
		if (why != null) {
			number.requestFocusInWindow();
		}
	}

	public ObjectEntityInstance[] getArguments() throws ParcialStateException{
		
		ObjectEntityInstance[] argumentVector = new ObjectEntityInstance[argument.length]; 
		
		for(int i = 0; i < argument.length; i++){
			if(argument[i].getSelectedItem() != null){
				Object selectedItem = argument[i].getSelectedItem();
				if (selectedItem instanceof ObjectEntityInstance) {
					argumentVector[i] = (ObjectEntityInstance)selectedItem; 
				} else {
					Debug.println("Unknown type of entity instance found: " + selectedItem);
					Type argType = node.getOrdinaryVariableByIndex(i).getValueType();
					ObjectEntity entityOfType = node.getMFrag().getMultiEntityBayesianNetwork().getObjectEntityContainer().getObjectEntityByType(argType);
					argumentVector[i] = new ObjectEntityInstance(selectedItem.toString(), entityOfType);
				}
			}
			else{
				throw new ParcialStateException(); 
			}
		}
		
		return argumentVector; 
	}
	
	public Entity getState(){
		if (number != null) {
			return NumberEntity.of(CaseLines.read(number.getText(), Locale.getDefault()));
		}
		Object selected = states.getSelectedItem();
		if (selected instanceof StateLink) {
			return ((StateLink) selected).getState();
		} else if (selected instanceof Entity) {
			return (Entity) selected;
		}
		return null;
		// the above code substitutes the following code and it is more flexible in terms of types/subtypes
//		switch(node.getTypeOfStates()){
//		case IResidentNode.BOOLEAN_RV_STATES:
//		case IResidentNode.CATEGORY_RV_STATES:
//			return ((StateLink)(states.getSelectedItem())).getState(); 
//		case IResidentNode.OBJECT_ENTITY:
//			return (ObjectEntityInstance)states.getSelectedItem(); 
//		default:
//		    return null;  	
//		}
	}
	
	public void clear(){
	
	}
	
	/**
	 * This simply delegates to {@link MEBNController#isToIncludeSoftEvidences()}
	 * @return the isToIncludeSoftEvidences : set this to true in order
	 * to activate the simple soft/likelihood evidence feature (the feature to add
	 * soft/likelihood evidences in a propositional manner from MEBN GUI but without using the Finding MFrags).
	 */
	public boolean isToIncludeSoftEvidences() {
		return mebnController.isToIncludeSoftEvidences();
	}

	/**
	 * This simply delegates to {@link MEBNController#setToIncludeSoftEvidences(boolean)}
	 * @param isToIncludeSoftEvidences the isToIncludeSoftEvidences to set: set this to true in order
	 * to activate the simple soft/likelihood evidence feature (the feature to add
	 * soft/likelihood evidences in a propositional manner from MEBN GUI but without using the Finding MFrags).
	 */
	public void setToIncludeSoftEvidences(boolean isToIncludeSoftEvidences) {
		mebnController.setToIncludeSoftEvidences(isToIncludeSoftEvidences);
	}

//	private class ComboListener implements ItemListener{
//		
////		int indice;
//		
//		public ComboListener(int i){
////			indice = i; 
//		}
//		
//		public void itemStateChanged(ItemEvent e){
//			
//			JComboBox<?> combo = (JComboBox<?>)e.getSource(); 
//			if(combo.getSelectedItem() != null){
//				
//			}
//		}
//		
//	}
	
}