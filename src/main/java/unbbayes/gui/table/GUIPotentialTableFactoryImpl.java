package unbbayes.gui.table;

import java.awt.Font;
import java.awt.FontMetrics;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableColumn;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.ResourceBundle;

import javax.swing.JDialog;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import unbbayes.draw.NamesPreference;
import unbbayes.gui.WindowStyle;
import unbbayes.gui.StepNames;
import unbbayes.prs.Node;
import unbbayes.prs.id.UtilityNode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTable;

public class GUIPotentialTableFactoryImpl implements IGUIPotentialTableFactory {
	
	private PotentialTable potentialTable;

	private boolean isToGroupHeaders = true;

	private boolean checkColumnSums = true;
	
	private static ResourceBundle resource = unbbayes.util.ResourceController.newInstance().getBundle(
			unbbayes.controller.resources.ControllerResources.class.getName(), Locale.getDefault(), GUIPotentialTableFactoryImpl.class.getClassLoader());
	
	/**
	 * Default constructor
	 */
	public GUIPotentialTableFactoryImpl() {
		this(new ProbabilisticTable());
	}
	
	
	/**
	 * Constructor which initializes {@link #isToGroupHeaders()} with true.
	 * @see #GUIPotentialTableFactoryImpl(PotentialTable, boolean)
	 */
	public GUIPotentialTableFactoryImpl(PotentialTable potentialTable) {
		this(potentialTable, true);
	}
	
	/**
	 * Default constructor initializing fields
	 * @param potentialTable : the conditional probability table that will be displayed by {@link #makeTable()}
	 * @param isToGroupHeaders : {@link #setToGroupHeaders(boolean)} will be initialized this value. If true, then 
	 * headers may occupy more than one column. If false, then headers will occupy only 1 column.
	 */
	public GUIPotentialTableFactoryImpl(PotentialTable potentialTable, boolean isToGroupHeaders) {
		this.potentialTable = potentialTable;
		this.isToGroupHeaders = isToGroupHeaders;
	}
	/**
	 * This method is responsible to represent the potential table as a JTable.
	 * @return Returns the JTable representing this potential table.
	 * TODO MIGRATE TO A DIFFERENT CLASS - GUI.TABLE.PROBABILISTICTABLE
	 */
	public IGUIPotentialTable makeTable() {
		
		if (this.potentialTable == null || this.potentialTable.variableCount() <= 0) {
//			throw new IllegalStateException("potentialTable is not initialized.");
			// return empty panel
			return new GUIPotentialTableImpl(new JTable());
		}
		
		int nStates = 1;
		// Number of variables
		int nVariables = potentialTable.variableCount();
		Node node = (Node)potentialTable.getVariableAt(0);

		// calculate the number of states by multiplying the number of
		// states that each parent (variables) has. Where variable 0 is the
		// node itself. That is why we divide the table size by the number 
		// of states in the node itself. 
		/*
		 * Ex: states = 12 / 3;
		 * 
		 * |------------------------------------------------------| 
		 * | Parent 2     |      State 1      |      State 2      |
		 * |--------------|-------------------|-------------------| 
		 * | Parent 1     | State 1 | State 2 | State 1 | State 2 |
		 * |------------------------------------------------------| 
		 * | Node State 1 |    1    |    1    |    1    |    1    | 
		 * | Node State 2 |    0    |    0    |    0    |    0    |
		 * | Node State 3 |    0    |    0    |    0    |    0    |
		 * |------------------------------------------------------|
		 * 
		 */
		nStates = potentialTable.tableSize() / node.getStatesSize();

		// the number of rows is the number of states the node has.
		int rows = node.getStatesSize();

		// the number of columns is the number of states that we calculated
		// before plus one that is the column where the parents names and
		// the states of the node itself will be placed.
		int columns = nStates + 1;
		
		// Constructing the data of the data model.
		/*
		 * Ex: data[3][4 + 1]
		 * |------------------------------------------------------| 
		 * | Node State 1 |    1    |    1    |    1    |    1    | 
		 * | Node State 2 |    0    |    0    |    0    |    0    |
		 * | Node State 3 |    0    |    0    |    0    |    0    |
		 * |------------------------------------------------------|
		 */
		String[][] data = new String[rows][columns];

		// Constructing the first header's row
		/*
		 * Ex: Following the example above this is the first header's row. 
		 * 
		 * |--------------|-------------------|-------------------| 
		 * | Parent 1     | State 1 | State 2 | State 1 | State 2 |
		 * |------------------------------------------------------| 
		 * 
		 */
		String[] column = new String[data[0].length];
		Node firstHeaderNode;
		// If there is no parent, this is going to be the first header's 
		// row:
		/*
		 * |-----------|---------------| 
		 * | State     |  Probability  |
		 * |---------------------------| 
		 * 
		 */
		if (nVariables == 1) {
			column[0] = CptTableModel.resource("tableStateHeading");
			column[1] = CptTableModel.resource("tableProbabilityHeading");
		} else {
			firstHeaderNode = (Node)potentialTable.getVariableAt(1);
			/*
			 * Ex: Here we get the variable "Parent 1" and set its name in 
			 *     the header. 
			 * 
			 * |--------------| 
			 * | Parent 1     |
			 * |--------------- 
			 * 
			 */
			column[0] = headingNameOf(firstHeaderNode);
			List<String> names = StepNames.of(firstHeaderNode);
			for (int i = 0; i < data[0].length - 1; i++) {
				if (nVariables > 1) {
					// Reapeats all states in the node until there are cells to
					// fill.
					/*
					 * Ex: Following the example above. Here the states go. 
					 * 
					 * |-------------------|-------------------| 
					 * | State 1 | State 2 | State 1 | State 2 |
					 * ----------------------------------------| 
					 * 
					 */
					column[i + 1] = names.get(i % names.size());
				}
			}
		}
		
		// Filling the data of the data model.
		/*
		 * Ex: Fill the data[3][5] constructed above.
		 * |------------------------------------------------------| 
		 * | Node State 1 |    1    |    1    |    1    |    1    | 
		 * | Node State 2 |    0    |    0    |    0    |    0    |
		 * | Node State 3 |    0    |    0    |    0    |    0    |
		 * |------------------------------------------------------|
		 */
		// The values are arranged in the potential table as a vector.
		/*
		 * Ex: This would be the vector in the potential table.
		 * |-------------------------------------------------------------------| 
		 * | Vector Position | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 
		 * | Vector Value    | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0  | 0  |
		 * |-------------------------------------------------------------------|
		 */
		// So, for each column we jump the number of values corresponding 
		// that column, that is, the number of rows. 
		for (int c = 1, n = 0; c < columns; c++, n += rows) {
			for (int r = 0; r < rows; r++) {
				// So, data[0][3] = vector[6 + 0] = 1 
				data[r][c] = TableNumber.show(potentialTable.getValue(n + r), Locale.getDefault());
			}
		}
		// Now that we filled the values, we are going to put this node's
		// states name.
		/*
		 * Ex: Fill the data[i][0] constructed above, that is, its states 
		 *     name.
		 * |--------------- 
		 * | Node State 1 | 
		 * | Node State 2 |
		 * | Node State 3 |
		 * |---------------
		 */ 
		for (int i = 0; i < rows; i++) {
			data[i][0] = node.getStateAt(i);
		}
		// a utility has one row, of values: in the new window it says so instead of the name of the state (#2987)
		if (node instanceof UtilityNode && WindowStyle.current() == WindowStyle.NEW) {
			data[0][0] = CptTableModel.resource("modelTableValue");
		}
		
		// Constructing the table so far.
		/*
		 * Ex: The table so far, following the example above.
		 * 
		 * |--------------|-------------------|-------------------| 
		 * | Parent 1     | State 1 | State 2 | State 1 | State 2 |
		 * |------------------------------------------------------| 
		 * | Node State 1 |    1    |    1    |    1    |    1    | 
		 * | Node State 2 |    0    |    0    |    0    |    0    |
		 * | Node State 3 |    0    |    0    |    0    |    0    |
		 * |------------------------------------------------------|
		 * 
		 */
		DefaultTableModel model = new CptTableModel(potentialTable);
		model.setDataVector(data, column);
		
		final JTable table = new JTable();
		
		// Setup to allow grouping the header.
		table.setColumnModel(new GroupableTableColumnModel());
		
		// if isToGroupHeaders() == true, then headers will be grouped. If false, then values in headers will repeat
		table.setTableHeader(new GroupableTableHeader(
				(GroupableTableColumnModel) table.getColumnModel(), new GroupableTableHeaderUI(isToGroupHeaders())));
		
		table.setModel(model);
		
		// Setup Column Groups
		GroupableTableColumnModel cModel = (GroupableTableColumnModel) table
				.getColumnModel();
		ColumnGroup cNodeGroup = null;
		ColumnGroup cNodeTempGroup = null;
		ColumnGroup cGroup = null;
		List<ColumnGroup> cGroupList = new ArrayList<ColumnGroup>();
		List<ColumnGroup> previousCGroupList = new ArrayList<ColumnGroup>();
		int columnIndex;
		boolean firstNode = true;
		int sizeColumn = 1;
		// Sets default color for parents name in first column.
		/*
		 * |--------------- 
		 * | Parent 2     |
		 * |--------------| 
		 * | Parent 1     |
		 * |--------------- 
		 * 
		 */
		cModel.getColumn(0).setHeaderRenderer(new GroupableTableCellRenderer());
		// Sets default color for node's states
		/*
		 * |--------------- 
		 * | Node State 1 | 
		 * | Node State 2 |
		 * | Node State 3 |
		 * |---------------
		 * 
		 */
		cModel.getColumn(0).setCellRenderer(new GroupableTableCellRenderer(Color.BLACK, Color.YELLOW));
		// values: right-aligned and padded (column 0 keeps the state-name renderer above)
		table.setDefaultRenderer(Object.class, new CptValueRenderer());
		// the CPT editor's look (issue #50); columns of a CPT should sum to 1
		CptTableStyle.install(table, columnValues(potentialTable, 0));
		// Fill all other headers, but the first (that has already been 
		// set). It ignores k = 0 (the node itself) and k = 1 (the first 
		// parent).
		for (int k = 2; k < nVariables; k++) {
			Node parent = (Node)potentialTable.getVariableAt(k);
			int nPreviousParentStates = potentialTable.getVariableAt(k-1).getStatesSize();
			sizeColumn *= nPreviousParentStates;
			// Set the node name as a header in the first column
			if (!firstNode) {
				cNodeTempGroup = cNodeGroup;
				cNodeGroup = new ColumnGroup(new GroupableTableCellRenderer(), headingNameOf(parent));
				cNodeGroup.add(cNodeTempGroup);
			} else {
				cNodeGroup = new ColumnGroup(new GroupableTableCellRenderer(), headingNameOf(parent));
				cNodeGroup.add(cModel.getColumn(0));
			}
			columnIndex = 1;
			cGroup = null;
			List<String> names = StepNames.of(parent);
			while (columnIndex <= nStates) {
				for (int i = 0; i < parent.getStatesSize(); i++) {
					cGroup = new ColumnGroup(names.get(i));
					if (!firstNode) {
						for (int j = 0; j < nPreviousParentStates; j++) {
							ColumnGroup group = previousCGroupList.get(columnIndex-1);
							cGroup.add(group);
							columnIndex++;
						}
					} else {
						for (int j = 0; j < sizeColumn; j++) {
							cGroup.add(cModel.getColumn(columnIndex++));
						}
					}
					cGroupList.add(cGroup);
				}
			}
			previousCGroupList = cGroupList;
			cGroupList = new ArrayList<ColumnGroup>();
			firstNode = false;
			// Update the number of states
			nStates /= nPreviousParentStates;
		}
		// It adds all parents' node name as header
		if (cNodeGroup != null) {
			cModel.addColumnGroup(cNodeGroup);
		}
		// It adds only the first row (here it is the last parent's states) 
		// of the header that has all other headers (all other parent's states)
		// as sub-headers.
		if (previousCGroupList != null) {
			for (ColumnGroup group : previousCGroupList) {
				cModel.addColumnGroup(group);
			}
		}
		table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
		if (WindowStyle.current() == WindowStyle.NEW) {
			fitNamesColumn(table, potentialTable);
		}
		if (nVariables == 1) {
			fitHeadings(table);
		}
		
		// the following code was migrated from SEN controller to here
		// (feature:3315773) Allow copy/paste between JTable and Excel
		new ExcelAdapter(table);
		
		// (feature:3315761) Allow the selection of a single cell
		table.setCellSelectionEnabled(true);
		table.setRowSelectionAllowed(true);
		
		

		// Change the text cell editor to replace text instead of appending it for all columns.
		ReplaceTextCellEditor cellEditor = new ReplaceTextCellEditor();
		for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
			table.getColumnModel().getColumn(i).setCellEditor(cellEditor);
		}
		

		// Shows the caret while editing cell.
		table.setSurrendersFocusOnKeystroke(true);
		
		this.fillWithDefaultTableChangeListener(table);
		

		
//		return table;
		
		return new GUIPotentialTableImpl(table);
	}

	/**
	 * Show the potential table. Used for DEBUG.
	 * 
	 * @param title Title of the window to be shown.
	 * @deprecated Use it only for debugging purpose.
	 */
	public void showTable(String title) {
		JDialog diag = new JDialog();
//		diag.getContentPane().add(new JScrollPane(makeTable()));
		diag.getContentPane().add(makeTable().getTopComponent());
		diag.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
		diag.setTitle(title);
		diag.pack();
		diag.setVisible(true);
	}
	
	/**
	 * This method is called in {@link #makeTable()} to fill the JTable with a default
	 * table change listener, which is to change the values of {@link #getPotentialTable()}.
	 * @param table
	 */
	public void fillWithDefaultTableChangeListener(final JTable table) {
		table.getModel().addTableModelListener(new CptTableListener(table) {
			@Override
			PotentialTable potentialTable() {
				return getPotentialTable();
			}

			@Override
			int firstCell() {
				return 0;
			}
		});
	}
	/**
	 * Where {@link CptTableStyle} reads the values of a column, to warn when they do not
	 * sum to 1: the cells of {@code table} under the column, read when asked, so the check
	 * follows edits. Returns {@code null} (no check) unless {@link #isToCheckColumnSums()}
	 * and the table holds probabilities.
	 *
	 * @param table     the table shown
	 * @param firstCell the index in {@code table} of the first value of model column 1
	 *                  (0, or the first cell of the page shown)
	 */
	protected CptTableStyle.ColumnValues columnValues(final PotentialTable table, final int firstCell) {
		if (!isToCheckColumnSums() || !(table instanceof ProbabilisticTable)) {
			return null;
		}
		return new CptTableStyle.ColumnValues() {
			public float[] valuesOf(int modelColumn) {
				int rows = table.getVariableAt(0).getStatesSize();
				float[] values = new float[rows];
				int base = firstCell + (modelColumn - 1) * rows;
				for (int r = 0; r < rows; r++) {
					values[r] = table.getValue(base + r);
				}
				return values;
			}
		};
	}

	/**
	 * @return whether {@link #makeTable()} marks the columns that do not sum to 1 (true by
	 * default). Only tables of probabilities are checked.
	 */
	public boolean isToCheckColumnSums() {
		return checkColumnSums;
	}

	/**
	 * @param check whether {@link #makeTable()} marks the columns that do not sum to 1; set
	 * it to false for tables that need not, such as likelihoods
	 */
	public void setToCheckColumnSums(boolean check) {
		this.checkColumnSums = check;
	}

	/**
	 * @return the resource
	 */
	public static ResourceBundle getResource() {
		return resource;
	}
	/**
	 * @param resource the resource to set
	 */
	public static void setResource(ResourceBundle resource) {
		GUIPotentialTableFactoryImpl.resource = resource;
	}
	/**
	 * @return the potentialTable
	 */
	public PotentialTable getPotentialTable() {
		return potentialTable;
	}
	/**
	 * @param potentialTable the potentialTable to set
	 */
	public void setPotentialTable(PotentialTable potentialTable) {
		this.potentialTable = potentialTable;
	}
	/**
	 * @return the isToGroupHeaders : if true, then {@link #makeTable()} will generate grouped table headers (i.e. some headers will occupy the width of several columns).
	 * If false, the headers will not be grouped (i.e. the width of headers will be always 1 column).
	 */
	public boolean isToGroupHeaders() {
		return isToGroupHeaders;
	}
	/**
	 * @param isToGroupHeaders the isToGroupHeaders to set : if true, then {@link #makeTable()} will generate grouped table headers (i.e. some headers will occupy the width of several columns).
	 * If false, the headers will not be grouped (i.e. the width of headers will be always 1 column).
	 */
	public void setToGroupHeaders(boolean isToGroup) {
		isToGroupHeaders = isToGroup;
	}


	/** Widest that the column of names gets for the sake of a parent's name, in pixels. */
	private static final int NAMES_COLUMN_MAX_WIDTH = 260;

	/** Widens the first column until the parents' names in its heading are not cut off. */
	static void fitNamesColumn(JTable table, PotentialTable potentialTable) {
		if (table.getTableHeader() == null || table.getColumnCount() == 0) {
			return;
		}
		FontMetrics metrics = table.getTableHeader()
				.getFontMetrics(table.getTableHeader().getFont().deriveFont(Font.BOLD));
		TableColumn names = table.getColumnModel().getColumn(0);
		int width = names.getPreferredWidth();
		for (int i = 1; i < potentialTable.getVariablesSize(); i++) {
			String name = headingNameOf((Node) potentialTable.getVariableAt(i));
			width = Math.max(width, Math.min(NAMES_COLUMN_MAX_WIDTH, metrics.stringWidth(name) + 3 * CptTableStyle.PADDING_X));
		}
		names.setPreferredWidth(width);
		names.setWidth(width);
	}

	/**
	 * Widens the columns of a table without parents until their headings, <i>State</i> and <i>Probability</i> in the user's
	 * language, are whole (#4842). The columns stay as wide as each other, and are never made narrower.
	 */
	static void fitHeadings(JTable table) {
		if (table.getTableHeader() == null) {
			return;
		}
		int width = 0;
		for (int i = 0; i < table.getColumnCount(); i++) {
			TableColumn column = table.getColumnModel().getColumn(i);
			TableCellRenderer renderer = column.getHeaderRenderer() != null ? column.getHeaderRenderer()
					: table.getTableHeader().getDefaultRenderer();
			width = Math.max(width, Math.max(column.getPreferredWidth(),
					renderer.getTableCellRendererComponent(table, column.getHeaderValue(), false, false, -1, i)
							.getPreferredSize().width));
		}
		for (int i = 0; i < table.getColumnCount(); i++) {
			table.getColumnModel().getColumn(i).setPreferredWidth(width);
			table.getColumnModel().getColumn(i).setWidth(width);
		}
	}

	/** @return the parent's name in the table's heading: in the new window its full name, <i>Has bronchitis</i> and not <i>B</i> (#2987) */
	static String headingNameOf(Node parent) {
		return WindowStyle.current() == WindowStyle.NEW ? NamesPreference.fullNameOf(parent) : parent.getName();
	}
}
