package unbbayes.gui.mebn;

import java.awt.BorderLayout;
import java.util.ResourceBundle;

import javax.swing.JPanel;
import javax.swing.JSplitPane;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;
import unbbayes.prs.mebn.ResidentNode;

/**
 * Pane for edition and view of the properties of a Resident Node
 * @author Laecio Lima dos Santos (laecio@gmail.com)
 *
 */

public class ResidentNodePane extends JPanel{

	private PossibleValuesEditionPane possibleValuesEditPane; 
	private JSplitPane splitStateTable; 
	private MEBNController controller; 
	private IconController iconController = IconController.getInstance(); 

  	private static ResourceBundle resource =
  		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());
	
	/**
	 * Create a empty pane. 
	 */
	public ResidentNodePane(){

	}
	
	/**
	 * Create a resident node pane. 
	 * @param _controller
	 * @param _residentNode
	 */
	public ResidentNodePane(MEBNController _controller, ResidentNode _residentNode){
		super(); 
		
		this.setBorder(MebnToolkit.getBorderForTabPanel(resource.getString("ResidentTabTitle"))); 
		controller = _controller; 
		
		possibleValuesEditPane = new PossibleValuesEditionPane(_controller, _residentNode); 
	    
		this.setLayout(new BorderLayout()); 
	    
		this.add(new ResidentPaneOptions(_controller), BorderLayout.NORTH); 
	    this.add(possibleValuesEditPane, BorderLayout.CENTER);
	    
	}
	

	
}
