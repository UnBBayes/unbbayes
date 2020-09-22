package unbbayes.gui.table;

import javax.swing.JComponent;

import unbbayes.prs.bn.PotentialTable;

/**
 * Common interface for a builder of panels for CPTs in the GUI
 * 
 * @author cardialfly
 *
 */
public interface IGUIPotentialTable {

	/**
	 * This method is responsible to represent the potential table as a JTable.
	 * 
	 * @return Returns a panel containing a JTable representing this potential table.
	 */
	JComponent makeTable();

	/**
	 * @return the potentialTable
	 */
	PotentialTable getPotentialTable();

	/**
	 * @param potentialTable
	 *            the potentialTable to set
	 */
	void setPotentialTable(PotentialTable potentialTable);

	/**
	 * @return the isToGroupHeaders : if true, then {@link #makeTable()} will
	 *         generate grouped table headers (i.e. some headers will occupy the
	 *         width of several columns). If false, the headers will not be
	 *         grouped (i.e. the width of headers will be always 1 column).
	 */
	boolean isToGroupHeaders();

	/**
	 * @param isToGroupHeaders
	 *            the isToGroupHeaders to set : if true, then
	 *            {@link #makeTable()} will generate grouped table headers (i.e.
	 *            some headers will occupy the width of several columns). If
	 *            false, the headers will not be grouped (i.e. the width of
	 *            headers will be always 1 column).
	 */
	void setToGroupHeaders(boolean isToGroup);

}