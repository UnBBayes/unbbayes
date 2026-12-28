package unbbayes.gui.table;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.JToolBar;
import javax.swing.ScrollPaneConstants;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.DefaultTableModel;

import unbbayes.controller.IconController;
import unbbayes.gui.StepNames;
import unbbayes.prs.INode;
import unbbayes.prs.Node;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTable;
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
		this(new ProbabilisticTable());
	}

	/**
	 * Constructor which initializes {@link #isToGroupHeaders()} with false.
	 * 
	 * @see GUIPotentialTableFactoryImpl#GUIPotentialTableFactoryImpl(PotentialTable,
	 *      boolean)
	 */
	public PagedGUIPotentialTableFactoryImpl(PotentialTable potentialTable) {
		super(potentialTable, false);
	}
	
	

	@Override
	public boolean isToGroupHeaders() {
		return super.isToGroupHeaders();
	}

	/**
	 * Only false is allowed.
	 */
	@Override
	public void setToGroupHeaders(boolean isToGroup) {
		if (!isToGroup) {
			super.setToGroupHeaders(false);
		} else {
			Debug.println(getClass(), "Ignored attempt to group headers.");
		}
	}

	/**
	 * @return the default size of a page of a table created by this factory.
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
	
	

	@Override
	public IGUIPotentialTable makeTable() {
		return new PagedGUIPotentialTableImpl(getPotentialTable());
	}



	/**
	 * This is a simple default implementation of {@link IGUIPotentialTable}
	 * that represents a {@link JTable} inside a {@link JSplitPane}.
	 * 
	 * @author cardialfly
	 */
	public class PagedGUIPotentialTableImpl extends GUIPotentialTableImpl {

		private int pageSize = getDefaultPageSize();
		private int currentPageCell = 0;
		private PotentialTable potentialTable;

		/**
		 * Default constructor is protected to avoid public access, but still
		 * allowing inheritance.
		 */
		protected PagedGUIPotentialTableImpl() {
		}

		/**
		 * Default constructor initializing fields.
		 * Page size will be kept with default.
		 * 
		 * @param potentialTable
		 *            : the {@link PotentialTable} table to wrap
		 * 
		 * @see #initComponent(PotentialTable)
		 * @see #getTopComponent()
		 */
		public PagedGUIPotentialTableImpl(PotentialTable potentialTable) {
			this(potentialTable, getDefaultPageSize());
		}
		
		/**
		 * Default constructor initializing fields.
		 * 
		 * @param potentialTable
		 *            : the {@link PotentialTable} table to wrap
		 * @param pageSize
		 *            : size of the page
		 * 
		 * @see #initComponent(PotentialTable)
		 * @see #getTopComponent()
		 * @see #setPageSize(int)
		 */
		public PagedGUIPotentialTableImpl(PotentialTable potentialTable, int pageSize) {
			super();
			this.potentialTable = potentialTable;
			this.pageSize = pageSize;
			try {
				initComponent();
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}

		/**
		 * Sets up the {@link #getTable()}
		 * 
		 * 
		 * @see PagedGUIPotentialTableFactoryImpl#fillWithDefaultTableChangeListener(JTable)
		 * @see #setTable(JTable)
		 * @see #updateTopComponent()
		 * @see #getPotentialTable()
		 */
		public void initComponent() {

			if (potentialTable == null || potentialTable.variableCount() <= 0) {
				Debug.println(getClass(), "Potential table is null/empty.");
				setTable(new JTable());
				return;
			}

			// the owner of the table
			Node tableOwner = (Node) potentialTable.getVariableAt(0);
			Debug.println(getClass(),
					"Initializing GUI table of " + tableOwner + " with page size "
							+ getPageSize() + ", selected cell = "
							+ getCurrentPageCell());

			// Number of variables
			int numVars = potentialTable.variableCount();
			
			// number format to use in this table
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
			 */
			// the number of rows is the number of states the node has.
			int numRows = tableOwner.getStatesSize();
			
			// adjust the current page size
			if (pageSize <= 0) {
				pageSize = numRows;
			}
			if (pageSize > potentialTable.tableSize()) {
				pageSize = potentialTable.tableSize();
			}
			// make sure page size is compatible with rows
			if (pageSize % numRows != 0) {
				pageSize = (pageSize / numRows) * numRows;
			}
			
			// use the smaller between page size and table size
			int numColumns = (Math.min(pageSize, potentialTable.tableSize()))
					/ numRows;

			// obtain the index of 1st cell of current page
			if (currentPageCell < 0) {
				currentPageCell = 0;
			}
			// make sure page is within the table
			if (currentPageCell + pageSize >= potentialTable.tableSize()) {
				// point 1st cell of last page
				currentPageCell =  Math.max(0, potentialTable.tableSize() - pageSize);
			}
			// move the index to 1st cell in the column
			if (currentPageCell % numRows != 0) {
				currentPageCell -= (currentPageCell % numRows);
			}

			// the number of columns is the number of states that we calculated
			// before plus the column header (i.e., the 1st column).
			int numColumnsIncludingHeader = numColumns + 1;
			
			// coordinate containing states of all nodes in 1st cell of current page
			int[] currentPageCoord = potentialTable.getMultidimensionalCoord(currentPageCell);

			// Constructing the data of the data model.
			/*
			 * Ex: data[3][4 + 1]
			 * |------------------------------------------------------| 
			 * | Node State 1 |    1    |    1    |    1    |    1    | 
			 * | Node State 2 |    0    |    0    |    0    |    0    |
			 * | Node State 3 |    0    |    0    |    0    |    0    |
			 * |------------------------------------------------------|
			 */
			String[][] data = new String[numRows][numColumnsIncludingHeader];

			// Constructing the first header's row
			/*
			 * Ex: Following the example above this is the first header's row. 
			 * 
			 * |--------------|-------------------|-------------------| 
			 * | Parent 1     | State 1 | State 2 | State 1 | State 2 |
			 * |------------------------------------------------------| 
			 */
			String[] column = new String[numColumnsIncludingHeader];
			// If there is no parent, this will be the 1st header's row:
			/*
			 * |-----------|---------------| 
			 * | State     |  Probability  |
			 * |---------------------------| 
			 */
			if (numVars == 1) {
				// Table owner is the only variable in the table
				column[0] = "State";
				column[1] = "Probability";
			} else {
				// There are 2 or more variables in potentialTable
				// (i.e., there are parents)
				Node firstParent = (Node)potentialTable.getVariableAt(1);
				/*
				 * Here we get the variable "Parent 1" 
				 * and set its name in the header. 
				 * 
				 * |--------------| 
				 * | Parent 1     |
				 * |--------------- 
				 */
				column[0] = firstParent.getName();
				
				// Obtain the state associated with current page.
				// First parent is the node at index 1
				int baseState = currentPageCoord[1];
				
				// Repeats all states in the node 
				// until all the cells in the header are filled.
				/*
				 * |-------------------|-------------------| 
				 * | State 1 | State 2 | State 1 | State 2 |
				 * ----------------------------------------| 
				 */
				List<String> names = StepNames.of(firstParent);
				for (int stateIteratorIndex = 0; stateIteratorIndex < numColumns; stateIteratorIndex++) {
					// do not consider index 0, which is the header
					column[stateIteratorIndex + 1] = names.get((baseState + stateIteratorIndex) % names.size());
				}
			}

			// Filling the data of the data model.
			/*
			 * For example, fill the data with 3 rows and 5 columns (4 data + 1 header).
			 * |------------------------------------------------------| 
			 * | Node State 1 |    1    |    1    |    1    |    1    | 
			 * | Node State 2 |    0    |    0    |    0    |    0    |
			 * | Node State 3 |    0    |    0    |    0    |    0    |
			 * |------------------------------------------------------|
			 */
			// The values are arranged in the potential table as a 1-dimensional array.
			/*
			 * For example, the array would look like the following:
			 * |------------------------------------------------------------------| 
			 * | Array Position | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 | 11 | 
			 * | Array Value    | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0 | 0 | 1 | 0  | 0  |
			 * |------------------------------------------------------------------|
			 */
			// So, use the following loop to iterate by columns.
			// baseCellIndex will always point to 1st cell in the column.
			for (int columnIndex = 1, baseCellIndex = currentPageCell; columnIndex < numColumnsIncludingHeader; columnIndex++, baseCellIndex += numRows) {
				// iterate on the rows in the current column
				for (int rowIndex = 0; rowIndex < numRows; rowIndex++) {
					// So, data[row = 0][column = 3] = array[6 + 0] = 1
					data[rowIndex][columnIndex] = df.format(
							potentialTable.getValue(baseCellIndex + rowIndex));
				}
			}
			// Fill the column header (i.e., 1st column)
			// with the states of the table owner
			/*
			 * |--------------- 
			 * | Node State 1 | 
			 * | Node State 2 |
			 * | Node State 3 |
			 * |---------------
			 */
			for (int i = 0; i < numRows; i++) {
				data[i][0] = tableOwner.getStateAt(i);
			}

			// This is how the table looks so far.
			// it only contains 1 parent, though.
			/*
			 * |--------------|-------------------|-------------------| 
			 * | Parent 1     | State 1 | State 2 | State 1 | State 2 |
			 * |------------------------------------------------------| 
			 * | Node State 1 |    1    |    1    |    1    |    1    | 
			 * | Node State 2 |    0    |    0    |    0    |    0    |
			 * | Node State 3 |    0    |    0    |    0    |    0    |
			 * |------------------------------------------------------|
			 */
			DefaultTableModel model = new CptTableModel(potentialTable);
			model.setDataVector(data, column);

			final JTable table = new JTable();

			// Setup to allow grouping the header.
			table.setColumnModel(new GroupableTableColumnModel());

			// if isToGroupHeaders() == true, then headers will be grouped. If
			// false, then values in headers will repeat
			table.setTableHeader(new GroupableTableHeader(
					(GroupableTableColumnModel) table.getColumnModel(),
					new GroupableTableHeaderUI(isToGroupHeaders())));

			table.setModel(model);

			// Setup Column Groups
			GroupableTableColumnModel cModel = (GroupableTableColumnModel) table
					.getColumnModel();
			// Sets default color for parents name in first column.
			/*
			 * |--------------- 
			 * | Parent 2     |
			 * |--------------| 
			 * | Parent 1     |
			 * |--------------- 
			 */
			cModel.getColumn(0).setHeaderRenderer(new GroupableTableCellRenderer());
			// Sets default color for node's states
			/*
			 * |--------------- 
			 * | Node State 1 | 
			 * | Node State 2 |
			 * | Node State 3 |
			 * |---------------
			 */
			cModel.getColumn(0).setCellRenderer(
					new GroupableTableCellRenderer(Color.BLACK, Color.YELLOW));
			// values: right-aligned and padded (column 0 keeps the state-name renderer above)
			table.setDefaultRenderer(Object.class, new CptValueRenderer());
			// the CPT editor's look (issue #50); columns of a CPT should sum to 1
			CptTableStyle.install(table, columnValues(potentialTable, currentPageCell));

			// whether this is the first node in the iteration
			boolean isFirstNode = true;
			// root column group containing name of node
			ColumnGroup rootNodeGroup = null;
			// the root group containing names of states
			List<ColumnGroup> lastStateGroups = new ArrayList<ColumnGroup>(numColumns);
			// Let's fill all the other headers, except the first header
			// (because it has already been set)
			// Ignore index 0 (the node itself) and index 1 (the first parent).
			for (int currentParentIndex = 2/*, numRepetitions = 1*/; currentParentIndex < numVars; currentParentIndex++) {

				// number of states of previous parent in the iteration
//				int numStatesPreviousParent = potentialTable
//						.getVariableAt(currentParentIndex - 1).getStatesSize();
				
				// how many times the state must repeat in header
//				numRepetitions *= numStatesPreviousParent;

				// initialize current list of column groups of states
				List<ColumnGroup> currentStateGroups = new ArrayList<>();

				// extract the variable at the current index
				Node currentParent = (Node) potentialTable
						.getVariableAt(currentParentIndex);

				// Set the node name as a header in the first column
				if (!isFirstNode) {
					// create a new root
					ColumnGroup temp = rootNodeGroup;
					rootNodeGroup = new ColumnGroup(
							new GroupableTableCellRenderer(), currentParent.getName());
					// and previous root as child of the new one.
					rootNodeGroup.add(temp);
				} else {
					// create the root group for the 1st time
					rootNodeGroup = new ColumnGroup(
							new GroupableTableCellRenderer(), currentParent.getName());
					// and add previous root (already included in column model) 
					// as children of the new one.
					rootNodeGroup.add(cModel.getColumn(0));
				}


				// Fill column group with states in current node.
				// Iterate on all states in the node 
				// until all the cells in the header are filled.
				/*
				 * |-------------------|-------------------| 
				 * | State 1 | State 2 | State 1 | State 2 |
				 * ----------------------------------------| 
				 */
				List<String> names = StepNames.of(currentParent);
				for (int columnIndex = 1, baseCellIndex = currentPageCell; columnIndex < numColumnsIncludingHeader; columnIndex++, baseCellIndex += numRows) {
					
					// Obtain the state associated with current page.
					int stateIndex = potentialTable.getMultidimensionalCoord(baseCellIndex)[currentParentIndex];
					
					// get state associated with the index
					String state = names.get(stateIndex);

					// create a new header with this state
					ColumnGroup cGroup = new ColumnGroup(state);

					if (!isFirstNode) {
						// add respective column of previous header as child.
						// use index - 1 because index we aren't considering the
						// column header.
						cGroup.add(lastStateGroups.get(columnIndex - 1));
					} else {
						// add column of 1st header
						// (the one already in the column model)
						// as a child.
						cGroup.add(cModel.getColumn(columnIndex));
					}
					
					// this header will become a child in next iteration
					currentStateGroups.add(cGroup);
				}

				// next iteration will populate a new level in the column group
				lastStateGroups = currentStateGroups;
				currentStateGroups = new ArrayList<>(lastStateGroups.size());

				// obviously, next iteration is not the 1st node
				isFirstNode = false;
			}
			
			// the new root header with node name
			if (rootNodeGroup != null) {
				cModel.addColumnGroup(rootNodeGroup);
			}
			
			// the new root header with state names
			for (ColumnGroup group : lastStateGroups) {
				cModel.addColumnGroup(group);
			}
			table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);

			// the following code was migrated from SEN controller to here
			// (feature:3315773) Allow copy/paste between JTable and Excel
			new ExcelAdapter(table);

			// (feature:3315761) Allow the selection of a single cell
			table.setCellSelectionEnabled(true);
			table.setRowSelectionAllowed(true);

			// Change the text cell editor to replace text instead of appending
			// it for all columns.
			ReplaceTextCellEditor cellEditor = new ReplaceTextCellEditor();
			for (int i = 0; i < table.getColumnModel().getColumnCount(); i++) {
				table.getColumnModel().getColumn(i).setCellEditor(cellEditor);
			}

			// Shows the caret while editing cell.
			table.setSurrendersFocusOnKeystroke(true);

			// do not use the default listeners.
			// use the custom ones for paged tables
			fillWithPagedTableChangeListener(table);

			this.setTable(table);
		}
		

		/**
		 * This is similar to
		 * {@link GUIPotentialTableFactoryImpl#fillWithDefaultTableChangeListener(JTable)},
		 * but a listener specialized for paged tables will be instantiated
		 * instead of the default.
		 * 
		 * @param table
		 */
		protected void fillWithPagedTableChangeListener(JTable table) {

			/*
			 * This listener is pretty much the same of
			 * GUIPotentialTableFactoryImpl#fillWithDefaultTableChangeListener(
			 * JTable), but a page offset will be referenced
			 */
			table.getModel().addTableModelListener(new TableModelListener() {
				public void tableChanged(TableModelEvent e) {
					if (getPotentialTable() == null
							|| getPotentialTable().getVariablesSize() <= 0) {
						Debug.println("No probabilistic table found");
						return;
					}
					// extract first
					INode node = getPotentialTable().getVariableAt(0);
					// Change state name or reset to its previous value.
					if (e.getColumn() == 0) {
						if (!table.getValueAt(e.getLastRow(), e.getColumn())
								.toString().trim().equals("")) {
							node.setStateAt(
									table.getValueAt(e.getLastRow(),
											e.getColumn()).toString(),
									e.getLastRow() - (table.getRowCount()
											- node.getStatesSize()));
						} else {
							table.revalidate();
							table.setValueAt(
									node.getStateAt(e.getLastRow()
											- (table.getRowCount()
													- node.getStatesSize())),
									e.getLastRow(), e.getColumn());
						}
					} else if (getPotentialTable() != null) {
						// Change the CPT cell or reset to its previous value.
						String valueText = table
								.getValueAt(e.getLastRow(), e.getColumn())
								.toString().replace(',', '.');

						// NOTE: if changing a number in the table,
						// we need to make sure the page offset is considered

						try {
							float value = Float.parseFloat(valueText);
							getPotentialTable().setValue(
									(e.getColumn() - 1) * node.getStatesSize()
											+ e.getLastRow()
							// consider the page offset
											+ currentPageCell,
									value);
						} catch (NumberFormatException nfe) {
							// Just shows error message if value isn't empty.
							if (!valueText.trim().equals("")) {
								JOptionPane.showMessageDialog(null,
										getResource()
												.getString("numberFormatError"),
										getResource().getString("error"),
										JOptionPane.ERROR_MESSAGE);
							}
							table.revalidate();
							table.setValueAt("" + getPotentialTable().getValue(
									(e.getColumn() - 1) * node.getStatesSize()
											+ e.getLastRow()
							// consider the page offset
											+ currentPageCell),
									e.getLastRow(), e.getColumn());
						}
					}
				}
			});

		}

		/**
		 * Set up buttons and listeners to
		 * change pages.
		 */
		@Override
		public void updateTopComponent() {
			
			// extract main table and components
			JScrollPane topComponent = getTopComponent();
			if (topComponent == null) {
				topComponent = new JScrollPane();
			}
			JTable table = getTable();
			if (table == null) {
				setTopComponent(topComponent);
				return;
			}
			
			topComponent.removeAll();
			topComponent.setViewport(null);
			
			JScrollPane tablePane = new JScrollPane(table);
			tablePane.setPreferredSize(table.getSize());
			// force the frozen table and the corner table to "disappear",
			// or else the ones form previously selected node may be shown
			tablePane.setAlignmentX(Component.LEFT_ALIGNMENT);
			tablePane.setRowHeaderView(null);
			tablePane.setCorner(ScrollPaneConstants.UPPER_LEFT_CORNER, null);
			tablePane.getRowHeader().setPreferredSize(new Dimension(0, 0));
			
			JPanel mainPanel = new JPanel(new BorderLayout());
			mainPanel.add(tablePane, BorderLayout.CENTER);
			
			JToolBar toolBar = new JToolBar(JToolBar.HORIZONTAL);
			toolBar.setToolTipText("Navigate in pages");
			// do not allow toolbar to detach
			toolBar.setFloatable(false);
			
			// prepare icons
			IconController iconController = IconController.getInstance();
			
			// button to go to previous page
			JButton prevButton = new JButton(iconController.getGoPreviousInstance());
			prevButton.setToolTipText("Previous page (ALT + LEFT)");
			prevButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					// reduce page index
					setCurrentPageCell(getCurrentPageCell() - getPageSize());
				}
			});
			prevButton.setMnemonic(KeyEvent.VK_LEFT);
			toolBar.add(prevButton);
			
			// button to go to next page
			JButton nextButton = new JButton(iconController.getGoNextInstance());
			nextButton.setToolTipText("Next page (ALT + RIGHT)");
			nextButton.addActionListener(new ActionListener() {
				@Override
				public void actionPerformed(ActionEvent e) {
					// increase page index
					setCurrentPageCell(getCurrentPageCell() + getPageSize());
				}
			});
			nextButton.setMnemonic(KeyEvent.VK_RIGHT);
			toolBar.add(nextButton);
			
			// show/edit current page
			toolBar.add(new JLabel("Page: "));
			final JTextField currentPageTextField = new JTextField(3);
			currentPageTextField.setText(""+ getCurrentPageCell());
			currentPageTextField.addKeyListener(new KeyAdapter() {
				public void keyPressed(KeyEvent e) {
					if (e.getKeyCode() == KeyEvent.VK_ENTER) {
						try {
							setCurrentPageCell(Integer.parseInt(currentPageTextField.getText()));
						} catch (Exception t) {
							t.printStackTrace();
						}
					}
				}
			});
			currentPageTextField.setToolTipText("Index of first cell of current page");
			toolBar.add(currentPageTextField);
			
			// show/edit page size
			toolBar.add(new JLabel("Page size: "));
			final JTextField pageSizeTextField = new JTextField(3);
			pageSizeTextField.setText(""+ getPageSize());
			pageSizeTextField.addKeyListener(new KeyAdapter() {
				public void keyPressed(KeyEvent e) {
					if (e.getKeyCode() == KeyEvent.VK_ENTER) {
						try {
							setPageSize(Integer.parseInt(pageSizeTextField.getText()));
							setCurrentPageCell(0);
						} catch (Exception t) {
							t.printStackTrace();
						}
					}
				}
			});
			pageSizeTextField.setToolTipText("Number of cells in the page");
			toolBar.add(pageSizeTextField);
			
			mainPanel.add(toolBar, BorderLayout.NORTH);
			
			topComponent.setViewportView(mainPanel);
			topComponent.updateUI();
			topComponent.repaint();
			
			setTopComponent(topComponent);
		}

		/**
		 * @return the pageSize
		 */
		public int getPageSize() {
			return pageSize;
		}

		/**
		 * @param pageSize the pageSize to set
		 */
		public void setPageSize(int pageSize) {
			this.pageSize = pageSize;
			try {
				initComponent();
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
		}

		/**
		 * @return the 1st cell of the
		 * currently selected page.
		 */
		public int getCurrentPageCell() {
			return currentPageCell;
		}

		/**
		 * @param cell : the 1st cell of the
		 * currently selected page.
		 */
		public void setCurrentPageCell(int cell) {
			this.currentPageCell = cell;
			try {
				initComponent();
			} catch (Exception e) {
				Debug.println(getClass(), e.getMessage(), e);
			}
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
		
	}
}
