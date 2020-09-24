package unbbayes.gui.table;

/**
 * Common interface for paged GUI for displaying potential tables.
 * 
 * @author cardialfly
 */
public interface IPagedGUIPotentialTableFactory
		extends IGUIPotentialTableFactory {

	/**
	 * @param size
	 *            : initial size of a page in the paged table.
	 */
	void setDefaultPageSize(int size);

}
