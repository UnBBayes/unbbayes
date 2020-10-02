package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;

import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolBar;

import unbbayes.controller.IconController;
import unbbayes.gui.table.GUIPotentialTableImpl;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/**
 * GUI for potential tables to collect the parameters of noisy-min.
 * 
 * @author cardialfly
 */
public class NoisyMinPotentialTableGUI extends AbstractICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public NoisyMinPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_MIN));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to Noisy Min", e);
		}
	}

	@Override
	public SimpleICICPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null || !(iciCPTConverter instanceof SimpleICICPTConverter)) {
			iciCPTConverter = new SimpleICICPTConverter(SimpleICICPTConverter.Distribution.NOISY_MIN);
			setICICPTConverter(iciCPTConverter);
		}
		return (SimpleICICPTConverter) iciCPTConverter;
	}

	/**
	 * Tables generated with this class will now contain a "commit" button.
	 */
	@Override
	protected IGUIPotentialTable wrapJTable(JTable jTable) {
		return new GUIPotentialTableImpl(jTable) {
			/**
			 * Create a {@link JPanel} inside the top scroll pane.
			 */
			@Override
			public void updateTopComponent() {

				// the panel to contain everything
				JPanel mainPanel = new JPanel(new BorderLayout());

				// tool bar to contain the commit button
				JToolBar toolBar = new JToolBar(JToolBar.HORIZONTAL);
				toolBar.setToolTipText(getResource().getString("tableEditionTip"));
				// do not allow tool bar to "detach"
				toolBar.setFloatable(false);

				// the button to commit
				JButton commitButton = new JButton(getResource().getString("confirmLabel"),
						IconController.getInstance().getCompileIcon());
				commitButton.setToolTipText(getResource().getString("saveTip"));
				// commit if ALT+ENTER is pressed
				commitButton.setMnemonic(KeyEvent.VK_ENTER);
				// the action to perform
				commitButton.addActionListener(new ActionListener() {
					@Override
					public void actionPerformed(ActionEvent e) {
						
					}
				});

				// toolbar will be above the table
				mainPanel.add(toolBar, BorderLayout.NORTH);

				// add the table to the center
				mainPanel.add(new JScrollPane(getTable()), BorderLayout.CENTER);

				// the component to be actually accessed by the GUI
				JScrollPane topComponent = new JScrollPane(mainPanel);
				setTopComponent(topComponent);
			}

		};
	}

	/**
	 * Overwriting superclass method to disable auto commit of changes to the
	 * {@link PotentialTable}. Changes to {@link PotentialTable} should now go
	 * through a "commit" operation.
	 * 
	 * @see #makeTable()
	 */
	@Override
	public void fillWithDefaultTableChangeListener(JTable table) {
	}

}
