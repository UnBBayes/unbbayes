package unbbayes.gui.table.extension;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.text.DecimalFormat;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;

import unbbayes.controller.IconController;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.NoisyORPlusMinusCPTConverter;

/**
 * GUI for potential tables to collect the parameters of weighted average
 * noisy-adder.
 * 
 * @author cardialfly
 */
public class NoisyORPlusMinusPotentialTableGUI extends SimpleICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public NoisyORPlusMinusPotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new NoisyORPlusMinusCPTConverter());
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to noisy OR+/OR-", e);
		}
	}

	@Override
	public NoisyORPlusMinusCPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null || !(iciCPTConverter instanceof NoisyORPlusMinusCPTConverter)) {
			iciCPTConverter = new NoisyORPlusMinusCPTConverter();
			setICICPTConverter(iciCPTConverter);
		}
		return (NoisyORPlusMinusCPTConverter) iciCPTConverter;
	}

	/**
	 * This method overrides superclass' method to substitute the drop-down list (to
	 * choose distribution type) with weight and a button to pop-up a form to
	 * specify the parents with negative influence.
	 */
	@Override
	protected IGUIPotentialTable wrapJTable(JTable jTable) {

		final IGUIPotentialTable wrappedTable = super.wrapJTable(jTable);

		try {
			// extract the top scroll pane
			JScrollPane topComponent = wrappedTable.getTopComponent();

			// the view of the scroll pane is supposedly the main JPanel
			JPanel mainPanel = (JPanel) topComponent.getViewport().getView();

			// the main panel has a toolbar at the top
			JToolBar toolBar = (JToolBar) ((BorderLayout) mainPanel.getLayout()).getLayoutComponent(BorderLayout.NORTH);

			// remove everything but the 1st component (the commit button)
			JButton commitButton = (JButton) toolBar.getComponent(0);
			toolBar.removeAll();
			toolBar.add(commitButton);
			toolBar.addSeparator();

			// add a label and text field to include weight
			JLabel weightLabel = new JLabel("Weight of nodes with positive influence: ");

			// formatter of weight
			final DecimalFormat formatter = new DecimalFormat("#.##");
			final JTextField weightField = new JTextField(
					formatter.format(getICICPTConverter().getNegativeInfluenceWeight()));
			weightField.setToolTipText(
					"The weight of nodes with positive influence compared to those with negative influence.");

			// update the weight if committed
			ActionListener updateWeightListener = new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent event) {
					try {
						Debug.println(getClass(), "Obtaining new default weight: " + weightField.getText());
						float weight = formatter.parse(weightField.getText()).floatValue();
						Debug.println(getClass(), "Setting new default weight to " + weight);
						getICICPTConverter()
								.setNegativeInfluenceWeight(weight);
					} catch (Exception e) {
						e.printStackTrace();
						weightField.setText(formatter.format(getICICPTConverter().getNegativeInfluenceWeight()));
						// write stack trace to string
						ByteArrayOutputStream stream = new ByteArrayOutputStream();
						e.printStackTrace(new PrintStream(stream));
						// show the stack trace string
						JOptionPane.showMessageDialog(null, stream.toString(), e.getMessage(),
								JOptionPane.WARNING_MESSAGE);
					}
				}
			};
			// make sure both the text field and commit button updates the weight
			weightField.addActionListener(updateWeightListener);
			commitButton.addActionListener(updateWeightListener);

			JButton negativeInfluenceButton = new JButton(
					// the label at right
					"Specify nodes with negative influence ",
					// the icon at the left
					IconController.getInstance().getBoxVariablesIcon());
			negativeInfluenceButton.setToolTipText("Open a form to select the parents with negative influence.");

			// press if ALT+W is pressed
			negativeInfluenceButton.setMnemonic(KeyEvent.VK_S);

			toolBar.add(negativeInfluenceButton);
			toolBar.addSeparator();

			toolBar.add(weightLabel);
			toolBar.add(weightField);
			toolBar.addSeparator();

			// show a form to choose nodes
			negativeInfluenceButton.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {

					PotentialTable table = getPotentialTable();
					if (table == null || table.variableCount() <= 1) {
						JOptionPane.showMessageDialog(wrappedTable.getTopComponent(), "No parents to set.", "Warning",
								JOptionPane.WARNING_MESSAGE);
						return;
					}

					// columns are just name of node and a checkbox
					String[] columnNames = { "Node", "Negative influence?" };

					// there's 1 row per parent
					Object[][] data = new Object[table.variableCount() - 1][columnNames.length];
					for (int varIndex = 1; varIndex < table.variableCount(); varIndex++) {

						// 1st column is parent's name
						INode parent = table.getVariableAt(varIndex);
						data[varIndex - 1][0] = parent;

						// 2nd column is a checkbox about
						// whether the parent is in the set of negative influence or not
						data[varIndex - 1][1] = new Boolean(
								getICICPTConverter().getNegativeInfluenceNodes().contains(parent));
					}

					// set up a customized table model
					TableModel model = new DefaultTableModel(data, columnNames) {

						private static final long serialVersionUID = 9150327913588600299L;

						/** 1st column is not editable */
						public boolean isCellEditable(int row, int column) {
							if (column <= 0) {
								return false;
							}
							return super.isCellEditable(row, column);
						}

						/** Update collection of negative influence */
						public void setValueAt(Object aValue, int row, int column) {
							if (column == 1) {
								try {
									boolean selected = Boolean.parseBoolean(aValue.toString());
									INode node = (INode) getValueAt(row, 0);
									if (selected) {
										Debug.println(getClass(), "Marking " + node + " as negative influence ");
										getICICPTConverter().getNegativeInfluenceNodes().add(node);
									} else {
										Debug.println(getClass(),
												"Marking " + node + " as default (positive) influence ");
										getICICPTConverter().getNegativeInfluenceNodes().remove(node);
									}
								} catch (Exception e) {
									Debug.println(getClass(), "Failed to change value", e);
									return;
								}
							}
							super.setValueAt(aValue, row, column);
						}

						@Override
						public Class<?> getColumnClass(int columnIndex) {
							return getValueAt(0, columnIndex).getClass();
						}
					};

					// instantiate the table
					JTable weightTable = new JTable(model) {

						private static final long serialVersionUID = 6602518732886099785L;

						/** Custom tool tip text on rows: show the description of the node. */
						@Override
						public String getToolTipText(MouseEvent event) {
							try {
								int varIndex = convertRowIndexToModel(rowAtPoint(event.getPoint()));
								return getPotentialTable().getVariableAt(varIndex).getDescription();
							} catch (Exception e) {
								Debug.println(getClass(), "Failed to show tool tip text of node description.", e);
								return super.getToolTipText(event);
							}
						}
					};

					// change color & font of header
					JTableHeader header = weightTable.getTableHeader();
					header.setBackground(Color.BLUE);
					header.setForeground(Color.WHITE);
					header.setFont(header.getFont().deriveFont(Font.BOLD));

					// Allow the selection of a single cell
					weightTable.setCellSelectionEnabled(true);
					weightTable.setRowSelectionAllowed(true);

					// do not allow rows to be dragged
					weightTable.setDragEnabled(false);

					// show the pop-up
					JDialog dialog = new JDialog();
					dialog.setTitle("Please, select the nodes.");
					dialog.setModal(true);
					dialog.add(new JScrollPane(weightTable));
					dialog.setPreferredSize(new Dimension(640 / 2, 480 / 2));
					dialog.setLocation(200, 200);
					dialog.pack();
					dialog.setVisible(true);
				}
			});

		} catch (Exception e) {
			e.printStackTrace();
			// write stack trace to string
			ByteArrayOutputStream stream = new ByteArrayOutputStream();
			e.printStackTrace(new PrintStream(stream));
			// show the stack trace string
			JOptionPane.showMessageDialog(null, stream.toString(), e.getMessage(), JOptionPane.WARNING_MESSAGE);
		}

		return wrappedTable;
	}

}
