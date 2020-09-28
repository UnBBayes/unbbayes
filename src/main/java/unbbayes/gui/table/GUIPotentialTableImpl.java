package unbbayes.gui.table;

import java.awt.Component;
import java.awt.Dimension;

import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.ScrollPaneConstants;

import unbbayes.util.Debug;

/**
 * This is a simple default implementation of {@link IGUIPotentialTable} that
 * represents a {@link JTable} inside a {@link JSplitPane}.
 * 
 * @author cardialfly
 */
public class GUIPotentialTableImpl implements IGUIPotentialTable {

	private JTable table;

	private JScrollPane topComponent;

	/**
	 * Default constructor is protected to avoid
	 * public access, but still allowing inheritance.
	 */
	protected GUIPotentialTableImpl() {
	}
	
	/**
	 * Default constructor initializing fields.
	 * 
	 * @param table
	 *            : the table to wrap
	 * @see #setTable(JTable)
	 * @see #getTopComponent()
	 */
	public GUIPotentialTableImpl(JTable table) {
		try {
			this.setTable(table);
		} catch (Exception e) {
			// just use a catch so that subclasses may have throw exceptions
			// without corrupting constructor.
			Debug.println(getClass(), e.getMessage(), e);
		}
	}

	@Override
	public JTable getTable() {
		return table;
	}

	/**
	 * @param table
	 *            the table to set
	 */
	public void setTable(JTable table) {
		this.table = table;
		try {
			this.updateTopComponent();
		} catch (Exception e) {
			Debug.println(getClass(), e.getMessage(), e);
		}
	}
	
	/**
	 * Set up {@link #getTopComponent()}
	 */
	public void updateTopComponent() {
		if (table == null) {
			topComponent = new JScrollPane();
		} else {
			topComponent = new JScrollPane(table);
			// force the frozen table and the corner table to "disappear",
			// or else the ones form previously selected node may be shown
			topComponent.setAlignmentX(Component.LEFT_ALIGNMENT);
			topComponent.setRowHeaderView(null);
			topComponent.setCorner(ScrollPaneConstants.UPPER_LEFT_CORNER, null);
			topComponent.getRowHeader().setPreferredSize(new Dimension(0, 0));
		}
	}

	@Override
	public JScrollPane getTopComponent() {
		return topComponent;
	}

	/**
	 * @param topComponent
	 *            the topComponent to set
	 */
	protected void setTopComponent(JScrollPane topComponent) {
		this.topComponent = topComponent;
	}

}
