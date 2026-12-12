package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.KeyEvent;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.ScrollPaneConstants;

import unbbayes.controller.IconController;
import unbbayes.gui.table.GUIPotentialTableImpl;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler;
import unbbayes.util.extension.bn.inference.ICIDistributionTypeHandler.Distribution;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.NoisyMaxTexts;
import unbbayes.util.extension.bn.inference.SimpleICICPTConverter;

/**
 * GUI for potential tables to collect the parameters of noisy-min/max/xor.
 * 
 * @author cardialfly
 */
public class SimpleICIPotentialTableGUI extends AbstractICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public SimpleICIPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new SimpleICICPTConverter(ICIDistributionTypeHandler.Distribution.NOISY_MAX));
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to Noisy min/max/xor", e);
		}
	}

	@Override
	public SimpleICICPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (!(iciCPTConverter instanceof ICIDistributionTypeHandler)) {
			iciCPTConverter = new SimpleICICPTConverter(ICIDistributionTypeHandler.Distribution.NOISY_MAX);
			setICICPTConverter(iciCPTConverter);
		}
		return (SimpleICICPTConverter) iciCPTConverter;
	}

	/**
	 * Overwriting superclass method to disable auto commit of changes to the
	 * {@link PotentialTable}. Changes to {@link PotentialTable} should now go
	 * through a "commit" operation. The {@link #wrapJTable(JTable)} will now
	 * contain a commit button to perform the update.
	 * 
	 * @see #makeTable()
	 * @see #wrapJTable(JTable)
	 */
	@Override
	public void fillWithDefaultTableChangeListener(JTable table) {
		Debug.println(getClass(), "Disabling auto-update of CPTs when JTable is changed.");
	}

	/**
	 * Tables generated with this class will now contain a "commit" button.
	 * {@link #fillWithDefaultTableChangeListener(JTable)} was overwritten to
	 * disable auto update of cells.
	 * 
	 * @see #makeTable()
	 * @see #fillWithDefaultTableChangeListener(JTable)
	 * @see #writeCPTCell(JTable, int, int, PotentialTable, boolean)
	 */
	@Override
	protected IGUIPotentialTable wrapJTable(JTable jTable) {

		// return an extended GUIPotentialTableImpl
		// which will contain a commit button
		return new GUIPotentialTableImpl(jTable) {

			/**
			 * Create a {@link JPanel} inside the top scroll pane with tool bars and
			 * buttons.
			 */
			@Override
			public void updateTopComponent() {

				// the panel to contain everything
				JPanel mainPanel = new JPanel(new BorderLayout());

				// tool bar to contain the commit button
				JToolBar toolBar = new JToolBar();
				toolBar.setToolTipText(getResource().getString("tableEditionTip"));
				mainPanel.add(toolBar, BorderLayout.NORTH);

				// the button to commit
				JButton commitButton = new JButton(
						// the label at right
						getResource().getString("confirmLabel"),
						// the icon at the left
						IconController.getInstance().getCompileIcon());
				commitButton.setToolTipText(getResource().getString("saveTip"));
				toolBar.add(commitButton);

				// commit if ALT+ENTER is pressed
				commitButton.setMnemonic(KeyEvent.VK_ENTER);

				// update the CPT only when the commit button is pressed
				commitButton.addActionListener(e -> {
					JTable jTable = getTable();
					for (int row = 0; row < jTable.getRowCount(); row++) {
						// do not consider column 0 (the column header)
						for (int column = 1; column < jTable.getColumnCount(); column++) {
							// write the value in CPT
							writeCPTCell(jTable, row, column, getPotentialTable(),
									// if this is the last row and last column, then
									// update the entire CPT to fit to ICI distribution.
									(row == (jTable.getRowCount() - 1))
											&& (column == (jTable.getColumnCount() - 1)));
						}
					}
				});

				// label before drop-down list to choose distribution
				toolBar.addSeparator();
				toolBar.add(new JLabel(NoisyMaxTexts.get("distributionLabel")));

				// drop-down list to choose distribution
				List<Distribution> supportedDistributions = getICICPTConverter().getSupportedDistributions();
				final JComboBox<ICIDistributionTypeHandler.Distribution> dropDownList = new JComboBox<>(
						supportedDistributions.toArray(new ICIDistributionTypeHandler.Distribution[supportedDistributions.size()]));
				dropDownList.setToolTipText(NoisyMaxTexts.get("distributionToolTip"));
				dropDownList.setRenderer(new javax.swing.DefaultListCellRenderer() {
					private static final long serialVersionUID = 1L;

					@Override
					public java.awt.Component getListCellRendererComponent(javax.swing.JList<?> list, Object value,
							int index, boolean isSelected, boolean cellHasFocus) {
						Object shown = (value instanceof ICIDistributionTypeHandler.Distribution)
								? NoisyMaxTexts.getDistributionName((ICIDistributionTypeHandler.Distribution) value)
								: value;
						return super.getListCellRendererComponent(list, shown, index, isSelected, cellHasFocus);
					}
				});
				// select the current distribution type
				dropDownList.setSelectedItem(getICICPTConverter().getDistributionType());
				toolBar.add(dropDownList);
				toolBar.addSeparator();

				// add listener to change distribution type
				dropDownList.addActionListener(event -> {
					try {
						ICIDistributionTypeHandler.Distribution selected = (ICIDistributionTypeHandler.Distribution) dropDownList
								.getSelectedItem();
						if (selected == null) {
							JOptionPane.showMessageDialog(dropDownList, "Selection was null", "No selection",
									JOptionPane.WARNING_MESSAGE);
							return;
						}
						getICICPTConverter().setDistributionType(selected);
					} catch (Exception e) {
						e.printStackTrace();
						// print stack trace to string
						// and show string in a dialog
						ByteArrayOutputStream stream = new ByteArrayOutputStream();
						e.printStackTrace(new PrintStream(stream));
						JOptionPane.showMessageDialog(dropDownList, stream.toString(), e.getMessage(),
								JOptionPane.WARNING_MESSAGE);
						return;
					}
				});

				// add the table to the center
				JTable table = getTable();
				JScrollPane tablePane = new JScrollPane(table);
				tablePane.setPreferredSize(table.getSize());
				// force the frozen table and the corner table to "disappear",
				// or else the ones form previously selected node may be shown
				tablePane.setAlignmentX(Component.LEFT_ALIGNMENT);
				tablePane.setRowHeaderView(null);
				tablePane.setCorner(ScrollPaneConstants.UPPER_LEFT_CORNER, null);
				tablePane.getRowHeader().setPreferredSize(new Dimension(0, 0));

				mainPanel.add(tablePane, BorderLayout.CENTER);

				// the component to be actually accessed by the GUI

				JScrollPane topComponent = new JScrollPane(mainPanel);
				setTopComponent(topComponent);
				topComponent.updateUI();

			} // end of updateTopComponent

		}; // end of new GUIPotentialTableImpl(jTable)

	}

}
