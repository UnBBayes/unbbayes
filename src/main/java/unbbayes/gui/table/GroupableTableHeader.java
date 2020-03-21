package unbbayes.gui.table;

import java.util.Iterator;

import javax.swing.plaf.TableHeaderUI;
import javax.swing.table.JTableHeader;


/**
 * This is the object which manages the header of the JTable and
 * also provides functionality for groupable headers.
 */
public class GroupableTableHeader extends JTableHeader {

	/** Auto generated serial version ID */
	private static final long serialVersionUID = 4839112759939089674L;
	
	/**
     * Identifies the UI class which draws the header.
     */    
    private static final String uiClassID = "GroupableTableHeaderUI";
    
    /**
     * Constructs a GroupableTableHeader which is initialized with cm as the
     * column model. If cm is null this method will initialize the table header
     * with a default TableColumnModel.
     * @param model the column model for the table
     * @see #GroupableTableHeader(GroupableTableColumnModel, TableHeaderUI)
     * @see GroupableTableHeaderUI
     */    
    public GroupableTableHeader(GroupableTableColumnModel model) {
        this(model, new GroupableTableHeaderUI());
    }
    
    /**
     * Constructs a GroupableTableHeader which is initialized with cm as the
     * column model. If cm is null this method will initialize the table header
     * with a default TableColumnModel.
     * @param model the column model for the table
     * @param ui : the class responsible for rendering (painting) the header columns.
     */    
    public GroupableTableHeader(GroupableTableColumnModel model, TableHeaderUI ui) {
    	super(model);
    	setUI(ui);
    	setReorderingAllowed(false);
    }
    
    
    /**
     * Sets the margins correctly for all groups within
     * the header.
     */    
    public void setColumnMargin() {
        int columnMargin = getColumnModel().getColumnMargin();
        Iterator iter = ((GroupableTableColumnModel)columnModel).columnGroupIterator();
        while (iter.hasNext()) {
            ColumnGroup cGroup = (ColumnGroup)iter.next();
            cGroup.setColumnMargin(columnMargin);
        }
    }
    
}

