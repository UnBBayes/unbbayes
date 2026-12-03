
package unbbayes.gui.mebn;

import java.awt.GridLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.ResourceBundle;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JToolBar;

import unbbayes.controller.IconController;
import unbbayes.controller.mebn.MEBNController;
import unbbayes.gui.mebn.auxiliary.MebnToolkit;

/**
 * JToolBar for resident editions pane with buttons for change the active pane. 
 * 
 * @author Laecio
 *
 */
public class ResidentPaneOptions extends JToolBar{

	private final IconController iconController = IconController.getInstance(); 
	private final MEBNController mebnController; 

	private static ResourceBundle resource =
		unbbayes.util.ResourceController.newInstance().getBundle(unbbayes.gui.mebn.resources.Resources.class.getName());

	ResidentPaneOptions(MEBNController mebnController){
		super(); 

		this.mebnController = mebnController; 

		setLayout(new GridLayout(1,4)); 
		JButton btnEditStates = new JButton(iconController.getStateIcon());
		btnEditStates.setBackground(MebnToolkit.getColorTabPanelButton()); 
		JButton btnEditTable = new JButton(iconController.getGridIcon());
		btnEditTable.setBackground(MebnToolkit.getColorTabPanelButton()); 
		JButton btnEditArguments = new JButton(iconController.getArgumentsIcon());
		btnEditArguments.setBackground(MebnToolkit.getColorTabPanelButton()); 
		
		JButton btnEquivalentPolymorphicNode = new JButton(iconController.getYellowNodeIcon());
		btnEquivalentPolymorphicNode.setBackground(MebnToolkit.getColorTabPanelButton()); 

		JLabel btnTriangle = new JLabel(iconController.getTriangleIcon());
		btnTriangle.setBackground(MebnToolkit.getColorTabPanelButton()); 
		btnTriangle.setEnabled(false); 

		btnEditStates.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent ae) {
				ResidentPaneOptions.this.mebnController.getMebnEditionPane().setResidentNodeTabActive();
			}
		});

		btnEditTable.addActionListener(new ActionListener(){
			public void actionPerformed(ActionEvent e){
				ResidentPaneOptions.this.mebnController.setEnableTableEditionView();
			}
		});

		btnEditArguments.addActionListener(new ActionListener(){

			public void actionPerformed(ActionEvent ae){
				ResidentPaneOptions.this.mebnController.getMebnEditionPane().setEditArgumentsTabActive();
			}

		});
		
		btnEquivalentPolymorphicNode.addActionListener(new ActionListener() {
			public void actionPerformed(ActionEvent e) {
				ResidentPaneOptions.this.mebnController.getMebnEditionPane().setEditAliasNodeTabActive();
			}
		});

		btnEditStates.setToolTipText(resource.getString("stateEditionTip")); 
		btnEditTable.setToolTipText(resource.getString("tableEditionTip")); 
		btnEditArguments.setToolTipText(resource.getString("argumentEditionTip")); 
		btnEquivalentPolymorphicNode.setToolTipText(resource.getString("btnEquivalentPolymorphicNodeTip")); 
		
		add(btnTriangle);
		add(btnEditStates);
		add(btnEditArguments);
		add(btnEditTable);
		if (this.mebnController.isPolymorphismEnabled()) {
			add(btnEquivalentPolymorphicNode);
		}
		setFloatable(false); 
	}
}