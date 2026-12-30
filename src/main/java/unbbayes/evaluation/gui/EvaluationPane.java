package unbbayes.evaluation.gui;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridLayout;
import java.awt.event.ActionListener;
import java.awt.event.MouseEvent;
import java.text.DecimalFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;
import java.util.Set;

import javax.swing.AbstractListModel;
import javax.swing.BoxLayout;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFormattedTextField;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.ListModel;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.JTableHeader;
import javax.swing.table.TableModel;

import unbbayes.evaluation.EvidenceEvaluation;
import unbbayes.evaluation.exception.EvaluationException;
import unbbayes.gui.LongTaskProgressBar;
import unbbayes.gui.SvgIcons;
import unbbayes.gui.table.EachRowEditor;
import unbbayes.gui.table.NumberEditor;
import unbbayes.gui.table.NumberRenderer;
import unbbayes.gui.table.PercentRenderer;
import unbbayes.gui.table.RadioButtonCellEditor;
import unbbayes.gui.table.RadioButtonCellRenderer;
import unbbayes.gui.table.RowHeaderRenderer;

/**
 * The evaluation dialog: choose the target, evidence and condition nodes, run the evaluation
 * and read its confusion matrices. All of its text comes from
 * {@link unbbayes.gui.resources.GuiResources} (keys starting with "evaluation"), in English and
 * Portuguese (#74).
 */
public class EvaluationPane extends JPanel {

	private static final long serialVersionUID = 1L;
	
	/** Column of the input table where a node is chosen as the target. */
	private static final int INPUT_TARGET_COLUMN = 1;
	/** Column of the input table with the condition (finding) of a node. */
	private static final int INPUT_CONDITION_COLUMN = 4;
	/** Columns of the output table with the cost and the marginal cost. */
	private static final int OUTPUT_COST_COLUMN = 4, OUTPUT_MARGINAL_COST_COLUMN = 5;
	
	/** Size of the icons before the lines about target states, that of the text. */
	private static final int NOTE_ICON_SIZE = 16;
	
	/** the texts of the dialog, in the language it was created in */
	private final ResourceBundle resource;
	
	public JPanel mainPane;
	
	private JTable inputTable;
	private JLabel sampleSizeLabel;
	private JFormattedTextField sampleSizeTextField;
	private JLabel errorLabel;
	private JFormattedTextField errorTextField;
	/** warns about target states that were never sampled (#69); hidden when there are none */
	private StatesNote unsampledNote;
	/** names the target states that can't happen, which don't count in the PCC (#3846); hidden when there are none */
	private StatesNote impossibleNote;
	private JButton runButton;
	private JButton cancelButton;
	private JProgressBar progressBar;
	
	private JTable outputTable;
	private JScrollPane cmOutputTableScroll;
	private JLabel pccLabel;
	private JFormattedTextField pccValueTextField;
	private JPanel sampleSizePane;
	private JPanel progressBarPane;

	/** Creates the pane in the language of {@link unbbayes.util.ResourceController}. */
	public EvaluationPane() {
		this(unbbayes.util.ResourceController.newInstance().getBundle(
				unbbayes.gui.resources.GuiResources.class.getName()));
	}
	
	/**
	 * Creates the pane with the given texts.
	 * @param resource a {@link unbbayes.gui.resources.GuiResources} bundle, which sets the language.
	 */
	public EvaluationPane(ResourceBundle resource) {
		super(new GridLayout(1,1));
		this.resource = resource;
		
		mainPane = new JPanel();
		mainPane.setLayout(new BoxLayout(mainPane, BoxLayout.Y_AXIS));
		
		setUpInputPane();
		
		setUpOutputPane();
		
		add(mainPane);

	}
	
	private void setUpInputPane() {
		setUpInputTable();
		
		setUpSampleSizePane();
		
		setUpProgressBarPane();
	}
	
	private void setUpInputTable() {
		TableModel dm = new EvaluationInputTableModel();
		
		inputTable = new JTable(dm);
		inputTable.setPreferredScrollableViewportSize(new Dimension(500, 80));

		// Create the scroll pane and add the table to it.
		JScrollPane scrollPane = new JScrollPane(inputTable);

		// By index, not by the (translated) column name.
		inputTable.getColumnModel().getColumn(INPUT_TARGET_COLUMN).setCellRenderer(
				new RadioButtonCellRenderer());
		inputTable.getColumnModel().getColumn(INPUT_TARGET_COLUMN).setCellEditor(
				new RadioButtonCellEditor());

		inputTable.setDefaultEditor(Float.class, new NumberEditor());
		inputTable.setDefaultRenderer(Float.class, new NumberRenderer());
		
		mainPane.add(scrollPane);
	}
	
	private void setUpSampleSizePane() {
		sampleSizePane = new JPanel(new FlowLayout(FlowLayout.LEFT));
		
		sampleSizeLabel = new JLabel(resource.getString("evaluationSampleSize"));
		sampleSizeTextField = new JFormattedTextField(NumberFormat.getIntegerInstance());
		sampleSizeTextField.setColumns(10);
		
		errorLabel = new JLabel(resource.getString("evaluationError"));
//		NumberFormat numberFormat = DecimalFormat.getInstance();
//		numberFormat.setMaximumFractionDigits(3);
		NumberFormat numberFormat = new DecimalFormat("0.###E0");
		errorTextField = new JFormattedTextField(numberFormat);
		errorTextField.setColumns(5);
		errorTextField.setEditable(false);
		
		sampleSizePane.add(sampleSizeLabel);
		sampleSizePane.add(sampleSizeTextField);
		sampleSizePane.add(errorLabel);
		sampleSizePane.add(errorTextField);
		
		mainPane.add(sampleSizePane);
		
		// a row of its own: a second line in the row above would be cut off (#3846)
		unsampledNote = new StatesNote(SvgIcons.load(SvgIcons.LUCIDE_DIR + "triangle-alert.svg", NOTE_ICON_SIZE),
				resource.getString("evaluationUnsampledTargetStates"), resource.getString("evaluationStatesAndMore"),
				resource.getString("evaluationUnsampledTargetStatesToolTip"));
		mainPane.add(unsampledNote);
	}
	
	private void setUpProgressBarPane() {
		progressBarPane = new JPanel(new FlowLayout(FlowLayout.LEFT));
		
		runButton = new JButton(resource.getString("evaluationRun"));
		
		cancelButton = new JButton(resource.getString("evaluationCancel"));
		cancelButton.setEnabled(false);
		
		progressBar = new JProgressBar();
		progressBar.setValue(0);
		progressBar.setStringPainted(true);
		
		progressBarPane.add(runButton);
		progressBarPane.add(cancelButton);
		progressBarPane.add(progressBar);
		
		mainPane.add(progressBarPane);
	}
	
	public void updateProgressBarPane(LongTaskProgressBar ltProgressBar) {
		runButton.setEnabled(false);
		
		progressBarPane.remove(cancelButton);
		cancelButton = ltProgressBar.getCancelButton();
		// The progress bar's own button says "Cancel" in English whatever the language.
		cancelButton.setText(resource.getString("evaluationCancel"));
		progressBarPane.add(cancelButton);
		cancelButton.setEnabled(true);
		
		progressBarPane.remove(progressBar);
		progressBar = ltProgressBar.getProgressBar();
		progressBar.setBorder(null);
		progressBarPane.add(progressBar);
	}
	
	public void resetProgressBar() {
		runButton.setEnabled(true);
		cancelButton.setEnabled(false);
		progressBar.setValue(0);
	}

	private void setUpOutputPane() {
		setUpPccPane();
		
		setUpOutputTable();
		
		setUpOutputCM(new Float[0][0], new String[0]);
	}
	
	private void setUpPccPane() {
		JPanel pccPane = new JPanel(new FlowLayout(FlowLayout.LEFT));
		
		pccLabel = new JLabel(resource.getString("evaluationPCC"));
		NumberFormat numberFormat = NumberFormat.getPercentInstance();
		numberFormat.setMinimumIntegerDigits(1);
		numberFormat.setMinimumFractionDigits(2);
		numberFormat.setMaximumFractionDigits(2);
		pccValueTextField = new JFormattedTextField(numberFormat);
		pccValueTextField.setColumns(10);
		pccValueTextField.setEditable(false);
		
		pccPane.add(pccLabel);
		pccPane.add(pccValueTextField);
		
		mainPane.add(pccPane);
		
		impossibleNote = new StatesNote(SvgIcons.load(SvgIcons.LUCIDE_DIR + "info.svg", NOTE_ICON_SIZE),
				resource.getString("evaluationImpossibleTargetStates"), resource.getString("evaluationStatesAndMore"),
				resource.getString("evaluationImpossibleTargetStatesToolTip"));
		mainPane.add(impossibleNote);
	}
	
	private void setUpOutputTable() {
		TableModel dm = new EvaluationOutputTableModel();

		outputTable = new JTable(dm) {
			private static final long serialVersionUID = 1L;

		    //Implement table header tool tips.
		    protected JTableHeader createDefaultTableHeader() {
		        return new JTableHeader(columnModel) {
					private static final long serialVersionUID = 1L;

					public String getToolTipText(MouseEvent e) {
		                java.awt.Point p = e.getPoint();
		                int index = columnModel.getColumnIndexAtX(p.x);
		                int realIndex = 
		                        columnModel.getColumn(index).getModelIndex();
		                return ((EvaluationOutputTableModel)getModel()).getColumnToolTip(realIndex);
		            }
		        };
		    }
		};
		
		outputTable.setPreferredScrollableViewportSize(new Dimension(500, 70));

		// Create the scroll pane and add the table to it.
		JScrollPane scrollPane = new JScrollPane(outputTable);
		
		outputTable.setDefaultRenderer(Float.class, new PercentRenderer());
		outputTable.getColumnModel().getColumn(OUTPUT_COST_COLUMN).setCellRenderer(
				new NumberRenderer());
		outputTable.getColumnModel().getColumn(OUTPUT_MARGINAL_COST_COLUMN).setCellRenderer(
				new NumberRenderer(2, 6));
		
		mainPane.add(scrollPane);
	}
	
	public void setUpOutputCM(Float[][] rowData, final String[] header) {
		
		if (cmOutputTableScroll != null) {
			mainPane.remove(cmOutputTableScroll);
		}
		
		ListModel lm = new AbstractListModel() {
			private static final long serialVersionUID = 1L;
			
			String headers[] = header;

			public int getSize() {
				return headers.length;
			}

			public Object getElementAt(int index) {
				return headers[index];
			}
		};

		CMOutputTableModel tm = new CMOutputTableModel(rowData, header);
		JTable table = new JTable(tm);

		JList rowHeader = new JList(lm);
		rowHeader.setCellRenderer(new RowHeaderRenderer(table));
		
		cmOutputTableScroll = new JScrollPane(table);
		cmOutputTableScroll.setRowHeaderView(rowHeader);
		
		table.setPreferredScrollableViewportSize(new Dimension(500, 70));
		
		table.setDefaultRenderer(Float.class, new PercentRenderer());
		
		mainPane.add(cmOutputTableScroll);
	}

	public void setRunButtonActionListener(ActionListener actionListener) {
		runButton.addActionListener(actionListener);
		
	}
	
	public Integer getSampleSizeValue() {
		return ((Long)sampleSizeTextField.getValue()).intValue();
	}
	
	public List<String> getTargetNodeNameList() {
		List<String> targetNodeNameList = new ArrayList<String>();
		
		TableModel dm = inputTable.getModel();
		
		for (int i = 0; i < dm.getRowCount(); i++) {
			if ((Boolean)dm.getValueAt(i, 1)) {
				targetNodeNameList.add((String)dm.getValueAt(i, 0));
			}
		}
		
		return targetNodeNameList;
	}

	public List<String> getEvidenceNodeNameList() {
		List<String> evidenceNodeNameList = new ArrayList<String>();
		
		TableModel dm = inputTable.getModel();
		
		for (int i = 0; i < dm.getRowCount(); i++) {
			if ((Boolean)dm.getValueAt(i, 2)) {
				evidenceNodeNameList.add((String)dm.getValueAt(i, 0));
			}
		}
		
		return evidenceNodeNameList;
	}
	
	public float getCost(String nodeName) {
		
		TableModel dm = inputTable.getModel();
		
		for (int i = 0; i < dm.getRowCount(); i++) {
			// If it is an evidence node and it has the name given
			if ((Boolean)dm.getValueAt(i, 2) && dm.getValueAt(i, 0).equals(nodeName)) {
				// Return its cost
				return (Float)dm.getValueAt(i, 3);
			}
		}
		
		return 0.0f;
	}
	
	public Map<String, String> getNodeConditionMap() {
		Map<String, String> nodeConditionMap = new HashMap<String, String>();
		
		TableModel dm = inputTable.getModel();
		
		for (int i = 0; i < dm.getRowCount(); i++) {
			String finding = (String)dm.getValueAt(i, 4);
			if (!finding.equals("")) {
				nodeConditionMap.put((String)dm.getValueAt(i, 0), finding);
			}
		}
		
		return nodeConditionMap;
	}
	
	public void setPccValue(float pccValue) {
		pccValueTextField.setValue(pccValue);
	}
	
	public void setErrorValue(float errorValue) {
		errorTextField.setValue(errorValue);
	}
	
	/**
	 * Shows a warning below the sample size naming the target states that were never
	 * sampled, or hides it if there are none (#69).
	 * @param states names of the never sampled target states.
	 */
	public void setUnsampledTargetStates(List<String> states) {
		unsampledNote.setStates(states);
	}
	
	/** @return the text of the warning about never sampled target states, empty if hidden. */
	public String getUnsampledTargetStatesWarning() {
		return unsampledNote.getText();
	}
	
	/**
	 * Names the target states that can't happen below the PCC, which leaves them out, or hides
	 * the line if there are none (#3846).
	 * @param states names of the target states with probability 0, given the conditions.
	 */
	public void setImpossibleTargetStates(List<String> states) {
		impossibleNote.setStates(states);
	}
	
	/** @return the line about target states that can't happen, empty if hidden. */
	public String getImpossibleTargetStatesNote() {
		return impossibleNote.getText();
	}
	
	private class CMOutputTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		private String[] columnNames;
		
		private Object[][] data;
		
		public CMOutputTableModel(Float[][] data, String[] columnNames) {
			super();
			this.data = data;
			this.columnNames = columnNames;
		}

		public int getColumnCount() {
			return columnNames.length;
		}

		public int getRowCount() {
			return data.length;
		}

		public String getColumnName(int col) {
			return columnNames[col];
		}
		
		public Object getValueAt(int row, int col) {
			return data[row][col];
		}

		/**
		 * JTable uses this method to determine the default renderer/ editor for
		 * each cell. If we didn't implement this method, then the last column
		 * would contain text ("true"/"false"), rather than a check box.
		 */
		@SuppressWarnings("unchecked")
		public Class getColumnClass(int c) {
			return Float.class;
		}

		public boolean isCellEditable(int row, int col) {
			return false;
		}

	}
	
	public void addOutputValues(List<EvidenceEvaluation> evidenceEvaluationList) throws EvaluationException {
		((EvaluationOutputTableModel)outputTable.getModel()).addValues(evidenceEvaluationList);
		outputTable.revalidate();
	}

	private class EvaluationOutputTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		private String[] columnToolTips = { resource.getString("evaluationNodeColumn"),
				resource.getString("evaluationMPCCColumnToolTip"),
				resource.getString("evaluationMIColumnToolTip"),
				resource.getString("evaluationIPCCColumnToolTip"),
				resource.getString("evaluationCostColumn"),
				resource.getString("evaluationMarginalCostColumnToolTip") };
		
		private String[] columnNames = { resource.getString("evaluationNodeColumn"),
				resource.getString("evaluationMPCCColumn"),
				resource.getString("evaluationMIColumn"),
				resource.getString("evaluationIPCCColumn"),
				resource.getString("evaluationCostColumn"),
				resource.getString("evaluationMarginalCostColumn") };
		
		private Object[][] data  = new Object[0][6];
		
		public EvaluationOutputTableModel() {
			super();
			
		}

		public void addValues(List<EvidenceEvaluation> evidenceEvaluationList) throws EvaluationException {
			data = new Object[evidenceEvaluationList.size()][getColumnCount()];
			EvidenceEvaluation evidenceEvaluation;
			for (int i = 0; i < evidenceEvaluationList.size(); i++) {
				evidenceEvaluation = evidenceEvaluationList.get(i);
				data[i][0] = evidenceEvaluation.getName();
				data[i][1] = evidenceEvaluation.getMarginalPCC();
				data[i][2] = evidenceEvaluation.getMarginalImprovement();
				data[i][3] = evidenceEvaluation.getIndividualPCC();
				data[i][4] = evidenceEvaluation.getCost();
				data[i][5] = evidenceEvaluation.getMarginalCost();
			}
		}

		public int getColumnCount() {
			return columnNames.length;
		}

		public int getRowCount() {
			return data.length;
		}

		public String getColumnName(int col) {
			return columnNames[col];
		}
		
		public String getColumnToolTip(int col) {
			return columnToolTips[col];
		}

		public Object getValueAt(int row, int col) {
			return data[row][col];
		}

		/**
		 * JTable uses this method to determine the default renderer/ editor for
		 * each cell. If we didn't implement this method, then the last column
		 * would contain text ("true"/"false"), rather than a check box.
		 */
		@SuppressWarnings("unchecked")
		public Class getColumnClass(int c) {
			if (c == 0) {
				return String.class;
			} else {
				return Float.class;
			}
		}

		public boolean isCellEditable(int row, int col) {
			return false;
		}

	}

	public void addInputValues(Map<String, List<String>> nodeConditionMap) {
		Set<String> nodeNameList = nodeConditionMap.keySet();
		((EvaluationInputTableModel)inputTable.getModel()).addValues(nodeNameList);
		
		int i = 0;
		JComboBox comboBox;
		EachRowEditor rowEditor = new EachRowEditor(inputTable);
		inputTable.getColumnModel().getColumn(INPUT_CONDITION_COLUMN).setCellEditor(rowEditor);
		for (String node : nodeNameList) {
			comboBox = getComboBox(nodeConditionMap.get(node));
			rowEditor.setEditorAt(i++, new DefaultCellEditor(comboBox));
		}
		inputTable.revalidate();
	}
	
	private JComboBox getComboBox(List<String> findingList) {
		JComboBox combo = new JComboBox();
		combo.addItem("");
		for (String finding : findingList) {
			combo.addItem(finding);
		}
		return combo;
	}
	
	private class EvaluationInputTableModel extends AbstractTableModel {

		private static final long serialVersionUID = 1L;

		private String[] columnNames = { resource.getString("evaluationNodeColumn"),
				resource.getString("evaluationTargetColumn"),
				resource.getString("evaluationEvidenceColumn"),
				resource.getString("evaluationCostColumn"),
				resource.getString("evaluationConditionColumn") };

		private Object[][] data = new Object[0][5];
		
		public void addValues(Set<String> nodeNameSet) {
			data = new Object[nodeNameSet.size()][getColumnCount()];
			int i = 0;
			for (String node : nodeNameSet) {
				data[i][0] = node;
				data[i][1] = Boolean.FALSE;
				data[i][2] = Boolean.FALSE;
				data[i][3] = Float.valueOf(100f);
				data[i++][4] = "";
			}
		}
		
		public int getColumnCount() {
			return columnNames.length;
		}

		public int getRowCount() {
			return data.length;
		}

		public String getColumnName(int col) {
			return columnNames[col];
		}

		public Object getValueAt(int row, int col) {
			return data[row][col];
		}

		@SuppressWarnings("unchecked")
		public Class getColumnClass(int c) {
			if (c == 0 || c == 4) {
				return String.class;
			} else if (c == 1 || c == 2) {
				return Boolean.class;
			} else {
				return Float.class;
			}
		}

		public boolean isCellEditable(int row, int col) {
			// Just the node name is not editable
			return (col != 0);
		}

		public void setValueAt(Object value, int row, int col) {
			data[row][col] = value;
			fireTableCellUpdated(row, col);

			// If selected as target
			if (col == 1 && value.equals(Boolean.TRUE)) {
				// Make sure there is just one target selected
				resetNonSelectedValues(row, col);
				// Make sure it is not selected as evidence
				setValueAt(Boolean.FALSE, row, 2);
				fireTableCellUpdated(row, 2);
				// Make sure it does not have finding
				setValueAt("", row, 4);
				fireTableCellUpdated(row, 4);
				// If selected as evidence
			} else if (col == 2 && value.equals(Boolean.TRUE)) {
				// Make sure it is not selected as target
				setValueAt(Boolean.FALSE, row, 1);
				fireTableCellUpdated(row, 1);
				// Make sure it does not have finding
				setValueAt("", row, 4);
				fireTableCellUpdated(row, 4);
			} else if (col == 4 && !value.equals("")) {
				// Make sure it is not selected as target
				setValueAt(Boolean.FALSE, row, 1);
				fireTableCellUpdated(row, 1);
				// Make sure it is not selected as evidence
				setValueAt(Boolean.FALSE, row, 2);
				fireTableCellUpdated(row, 2);
			}
		}

		/**
		 * This will give the behavior of a ButtonGroup
		 */
		private void resetNonSelectedValues(int newRow, int col) {
			for (int row = 0; row < data.length; row++) {
				if (getValueAt(row, col).equals(Boolean.TRUE) && row != newRow) {
					setValueAt(Boolean.FALSE, row, col);
					fireTableCellUpdated(row, col);
				}
			}
		}

	}

	/**
	 * Create the GUI and show it. For thread safety, this method should be
	 * invoked from the event-dispatching thread.
	 */
	private static void createAndShowGUI() {
		// Create and set up the content pane.
		EvaluationPane newContentPane = new EvaluationPane();

		// Create and set up the window.
		JFrame frame = new JFrame(newContentPane.resource.getString("evaluationTitle"));
		frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

		newContentPane.setOpaque(true); // content panes must be opaque
		frame.setContentPane(newContentPane);

		// Display the window.
		frame.pack();
		frame.setVisible(true);
	}

	public static void main(String[] args) {

		// Schedule a job for the event-dispatching thread:
		// creating and showing this application's GUI.
		javax.swing.SwingUtilities.invokeLater(new Runnable() {
			public void run() {
				createAndShowGUI();
			}
		});

		// JFrame frame = new JFrame("Evaluation Test");
		//
		// EvaluationPane pane = new EvaluationPane();
		//
		// List<String> nodeNameList = new ArrayList<String>();
		// nodeNameList.add("Node1");
		// nodeNameList.add("Node2");
		// nodeNameList.add("Node3");
		// nodeNameList.add("Node4");
		//
		// frame.add(pane);
		// frame.setSize(800, 450);
		// frame.setVisible(true);
		// frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

	}

}
