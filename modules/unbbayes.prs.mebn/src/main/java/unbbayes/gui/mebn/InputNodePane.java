package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.util.ResourceBundle;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JToolBar;

import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.prs.mebn.InputNode;

/**
 * Pane for edition of a input node. 
 * Contains: 
 * -> A tree for selection of the property "is input of" 
 * -> A pane for selection of the arguments of the input node. 
 * 
 * @author Laecio Lima dos Santos
 * @version 1.0 05/28/07
 *
 */
public class InputNodePane extends JPanel{
	
	private InputNode inputNode; 
	private InputInstanceOfTree inputInstanceOfTree; 
	private JScrollPane inputInstanceOfTreeScroll; 
	private JPanel argumentsPane; 
	private MEBNController controller; 
	
  	private static ResourceBundle resource =
  		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());
	
	public InputNodePane(){
		
	}
	
	public InputNodePane(MEBNController _controller, InputNode _inputNode){
		
		JToolBar jtbInputInstanceOf; 
		JLabel jlInputInstanceOf; 
		JButton btnInputOfResident; 
		JButton btnInputOfBuiltIn; 
		controller = _controller; 
		
		inputNode = _inputNode; 
		
		this.setBorder(MebnToolkit.getBorderForTabPanel(resource.getString("InputTabTitle") + ": ")); 
		
		jtbInputInstanceOf = new JToolBar(); 
		
		jlInputInstanceOf = new JLabel(resource.getString("inputOf"));
		jtbInputInstanceOf.setFloatable(false); 
		
		jtbInputInstanceOf.add(jlInputInstanceOf); 
		
		/* 
		 * No artigo original da Dr. Laskey, um n� de input pode ser instancia
		 * de um n� residente ou de uma built-in... Simplificado nesta vers�o
		 * apenas para residente.  
		 */
        //btnInputOfResident = new JButton("RES"); 
        //btnInputOfBuiltIn = new JButton("BUI"); 
		//jtbInputInstanceOf.add(btnInputOfResident); 
		//jtbInputInstanceOf.add(btnInputOfBuiltIn); 
		
		inputInstanceOfTree = new InputInstanceOfTree(controller); 
		inputInstanceOfTreeScroll = new JScrollPane(inputInstanceOfTree);
		inputInstanceOfTreeScroll.setBorder(BorderFactory.createTitledBorder(BorderFactory.createLineBorder(Color.BLACK), "Resident List")); 
		
		if(_inputNode.getResidentNodePointer() != null){
		    argumentsPane = new ArgumentsTypedPane(inputNode,  _inputNode.getResidentNodePointer(), controller); 
		}
		else{
			argumentsPane = new JPanel(); 
		}
		
		setLayout(new BorderLayout());
		
		this.add(jtbInputInstanceOf, BorderLayout.NORTH); 

		inputInstanceOfTreeScroll.setMinimumSize(new Dimension(100, 100));
		inputInstanceOfTreeScroll.setPreferredSize(new Dimension(200, 200));
//		inputInstanceOfTreeScroll.setSize(new Dimension(200, 200));
		JScrollPane argumentsScrollPane = new JScrollPane(argumentsPane);
		argumentsScrollPane.setMinimumSize(new Dimension(100, 50));
		JSplitPane inputTreeAndArgSplitter = new JSplitPane(JSplitPane.VERTICAL_SPLIT, inputInstanceOfTreeScroll,
				argumentsScrollPane);
		inputTreeAndArgSplitter.setDividerSize(3);
		inputTreeAndArgSplitter.setDividerLocation(150);

//		this.add(argumentsPane, BorderLayout.SOUTH); 
//		this.add(inputInstanceOfTreeScroll, BorderLayout.CENTER);
		this.add(inputTreeAndArgSplitter, BorderLayout.CENTER);
		
		this.setVisible(true);
		this.setMinimumSize(new Dimension(100, 100));
	}
	
    
	public void updateArgumentPane(){
		this.remove(argumentsPane); 
		argumentsPane = new ArgumentsTypedPane(inputNode, inputNode.getResidentNodePointer(), controller);
		this.add(argumentsPane, BorderLayout.SOUTH); 
		validate(); 
		repaint(); 
	}

}
