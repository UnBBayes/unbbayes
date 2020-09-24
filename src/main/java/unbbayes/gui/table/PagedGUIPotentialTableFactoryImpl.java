package unbbayes.gui.table;

import java.awt.Color;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;

import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;

/**
 * Factory that will generate a paged visualization of the CPTs.
 * 
 * @author cardialfly
 */
public class PagedGUIPotentialTableFactoryImpl
		extends GUIPotentialTableFactoryImpl implements IPagedGUIPotentialTableFactory {

	private int defaultPageSize = 32;


	/**
	 * Default constructor
	 */
	public PagedGUIPotentialTableFactoryImpl() {
		super();
		setToGroupHeaders(false);
	}

	@Override
	public IGUIPotentialTable makeTable() {
		
		PotentialTable potentialTable = getPotentialTable();
		
		if (potentialTable == null || potentialTable.variableCount() <= 0) {
//			throw new IllegalStateException("potentialTable is not initialized.");
			// return empty panel
			return new GUIPotentialTableImpl(new JTable());
		}
		
		int nStates = 1;
		// Number of variables
		int nVariables = potentialTable.variableCount();
		Node node = (Node)potentialTable.getVariableAt(0);
		NumberFormat df = NumberFormat.getInstance(Locale.getDefault());
		df.setMaximumFractionDigits(4);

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
			column[0] = "State";
			column[1] = "Probability";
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
			column[0] = firstHeaderNode.getName();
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
					column[i + 1] = firstHeaderNode.getStateAt(i % firstHeaderNode.getStatesSize());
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
				data[r][c] = "" + "" + df.format(potentialTable.getValue(n + r));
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
		DefaultTableModel model = new DefaultTableModel();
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
				cNodeGroup = new ColumnGroup(new GroupableTableCellRenderer(), parent.getName());
				cNodeGroup.add(cNodeTempGroup);
			} else {
				cNodeGroup = new ColumnGroup(new GroupableTableCellRenderer(), parent.getName());
				cNodeGroup.add(cModel.getColumn(0));
			}
			columnIndex = 1;
			cGroup = null;
			while (columnIndex <= nStates) {
				for (int i = 0; i < parent.getStatesSize(); i++) {
					cGroup = new ColumnGroup(parent.getStateAt(i));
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

	@Override
	public void setToGroupHeaders(boolean isToGroup) {
		if (isToGroup) {
			Debug.println(getClass(), "Ignoring attempt to group headers of paged CPT GUI.");
		} else {
			super.setToGroupHeaders(isToGroup);
		}
	}

	/**
	 * @return the default size of a page of a table
	 * created by this factory.
	 */
	public int getDefaultPageSize() {
		return this.defaultPageSize;
	}
	
	/**
	 * Returns the default size of a page of a table created by this factory.
	 */
	@Override
	public void setDefaultPageSize(int size) {
		this.defaultPageSize = size;
	}

}
