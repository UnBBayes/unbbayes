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
import java.util.Map;

import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JToolBar;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;

import unbbayes.controller.IconController;
import unbbayes.gui.table.ExcelAdapter;
import unbbayes.gui.table.IGUIPotentialTable;
import unbbayes.gui.table.ReplaceTextCellEditor;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;
import unbbayes.util.extension.bn.inference.IIndependenceCausalInfluenceCPTConverter;
import unbbayes.util.extension.bn.inference.WeightedAverageCPTConverter;

/**
 * GUI for potential tables to collect the parameters of weighted average
 * noisy-adder.
 * 
 * @author cardialfly
 */
public class WeightedAveragePotentialTableGUI extends SimpleICIPotentialTableGUI {

	/**
	 * @param potentialTable
	 */
	public WeightedAveragePotentialTableGUI(PotentialTable potentialTable) {
		super(potentialTable);
		try {
			setICICPTConverter(new WeightedAverageCPTConverter());
		} catch (Exception e) {
			Debug.println(getClass(), "Failed to initialize ICI CPT converter to weighted average", e);
		}
	}

	@Override
	public WeightedAverageCPTConverter getICICPTConverter() {
		// lazy initialization if null
		IIndependenceCausalInfluenceCPTConverter iciCPTConverter = super.getICICPTConverter();
		if (iciCPTConverter == null || !(iciCPTConverter instanceof WeightedAverageCPTConverter)) {
			iciCPTConverter = new WeightedAverageCPTConverter();
			setICICPTConverter(iciCPTConverter);
		}
		return (WeightedAverageCPTConverter) iciCPTConverter;
	}

	/**
	 * This method overrides superclass' method to substitute the drop-down list (to
	 * choose distribution type) with a button to pop-up a form to specify the
	 * weights of parents.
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

			// add a button to popup the form for inputting weights
			JButton weightButton = new JButton(
					// the label at right
					"Weight",
					// the icon at the left
					IconController.getInstance().getBoxVariablesIcon());
			weightButton.setToolTipText("Edit the weights.");
			toolBar.add(weightButton);
			toolBar.addSeparator();

			// press if ALT+W is pressed
			weightButton.setMnemonic(KeyEvent.VK_W);

			// show a form to input weights if button is pressed
			weightButton.addActionListener(new ActionListener() {
				public void actionPerformed(ActionEvent e) {

					PotentialTable table = getPotentialTable();
					if (table == null || table.variableCount() <= 1) {
						JOptionPane.showMessageDialog(wrappedTable.getTopComponent(), "No parents to set.", "Warning",
								JOptionPane.WARNING_MESSAGE);
						return;
					}

					// columns are just name of node and its weight
					String[] columnNames = { "Node", "Weight" };

					// extract the weights
					Map<String, Float> weights = getICICPTConverter().getWeights();

					// formatter of weight
					final DecimalFormat formatter = new DecimalFormat("##.##");

					// there's 1 row per parent
					String[][] data = new String[table.variableCount() - 1][columnNames.length];
					for (int varIndex = 1; varIndex < table.variableCount(); varIndex++) {

						// 1st column is parent's name
						String name = table.getVariableAt(varIndex).getName();
						data[varIndex - 1][0] = name;

						// 2nd column is the weight
						Float weight = weights.get(name);
						if (weight == null || weight.floatValue() < 0f) {
							weight = 1f;
						}
						data[varIndex - 1][1] = formatter.format(weight.floatValue());
					}

					// set up a customized table model
					TableModel model = new DefaultTableModel(data, columnNames) {
						private static final long serialVersionUID = 53361375447847778L;

						/** 1st column is not editable */
						public boolean isCellEditable(int row, int column) {
							if (column <= 0) {
								return false;
							}
							return super.isCellEditable(row, column);
						}

						/** Update weight in cpt converter if values are changed */
						public void setValueAt(Object aValue, int row, int column) {
							if (column == 1) {
								try {
									// set the weight
									float weight = parseDecimal(aValue.toString());
									if (weight < 0) {
										weight = 0f;
									}
									String nodeName = getValueAt(row, 0).toString();
									aValue = formatter.format(weight);
									Debug.println(getClass(), "Setting weight of " + nodeName + " to " + aValue);
									getICICPTConverter().getWeights().put(nodeName, weight);
								} catch (Exception e) {
									Debug.println(getClass(), "Failed to change value", e);
									return;
								}
							}
							super.setValueAt(aValue, row, column);
						}
					};

					// instantiate the table
					JTable weightTable = new JTable(model) {
						private static final long serialVersionUID = 4839120925127507889L;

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

					// let the width of the weight column to be 1/5 of the name column
					weightTable.getColumnModel().getColumn(0).setPreferredWidth(100);
					weightTable.getColumnModel().getColumn(1).setPreferredWidth(20);
					
					// Change the text cell editor to replace text instead of appending it.
					weightTable.getColumnModel().getColumn(1).setCellEditor(new ReplaceTextCellEditor());
					
					// Shows the caret while editing cell.
					weightTable.setSurrendersFocusOnKeystroke(true);

					// change color & font of header
					JTableHeader header = weightTable.getTableHeader();
					header.setBackground(Color.YELLOW);
					header.setForeground(Color.BLACK);
					header.setFont(header.getFont().deriveFont(Font.BOLD));

					// only allow 1 cell to be selected/changed
//					weightTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
					
					// Allow the selection of a single cell
					weightTable.setCellSelectionEnabled(true);
					weightTable.setRowSelectionAllowed(true);

					// Allow copy/paste between JTable and Excel
					new ExcelAdapter(weightTable);

					// do not allow rows to be dragged
					weightTable.setDragEnabled(false);

					// show the pop-up
					JDialog dialog = new JDialog();
					dialog.setTitle("Please, provide the weights.");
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

	/**
	 * Parses a decimal number accepting both the decimal point and the decimal comma
	 * (e.g. "0.5" and "0,5").
	 * @param text : the text to be parsed
	 * @return the parsed value
	 * @throws NumberFormatException if text is not a number
	 */
	public static float parseDecimal(String text) throws NumberFormatException {
		return Float.parseFloat(text.trim().replace(',', '.'));
	}

}
