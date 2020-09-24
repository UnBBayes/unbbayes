package unbbayes.gui.table;

import javax.swing.JScrollPane;
import javax.swing.JTable;

/**
 * Common interface representing a GUI Conditional Probability Table (CPT)
 * comprising a JTable inside some scroll pane ({@link JScrollPane}).
 * 
 * @author cardialfly
 */
public interface IGUIPotentialTable {

	/**
	 * @return the internal {@link JTable}
	 */
	JTable getTable();

	/**
	 * @return the panel containing the {@link #getTable()}
	 */
	JScrollPane getTopComponent();
}
