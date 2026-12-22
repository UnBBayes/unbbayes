package unbbayes.gui.umpst;

import javax.swing.JTable;

/**
 * Makes the UMP-ST traceability tables (on the goal, hypothesis, entity and rule forms) read-only without
 * fixing their colours (#570).
 * <p>
 * The forms used to call {@code setEnabled(false)}, {@code setBackground(Color.WHITE)} and
 * {@code setGridColor(Color.WHITE)}. In the dark theme a disabled table draws its text light grey, so the
 * text was almost unreadable on the forced white. Now the table keeps the theme's colours and stays
 * enabled, so its text has the theme's normal contrast, but it can't be edited or selected.
 */
public final class TraceabilityTables {

	private TraceabilityTables() {
	}

	/**
	 * Makes a traceability table read-only: no cell editor, no selection, no focus. Its colours are the
	 * theme's.
	 *
	 * @param table the table to set up
	 * @return the same table, for chaining
	 */
	public static JTable readOnly(JTable table) {
		// no editor for any column class: a double click edits nothing
		table.setDefaultEditor(Object.class, null);
		table.setDefaultEditor(Number.class, null);
		table.setDefaultEditor(Boolean.class, null);
		// nothing to select or focus: the table only shows the traces
		table.setRowSelectionAllowed(false);
		table.setColumnSelectionAllowed(false);
		table.setCellSelectionEnabled(false);
		table.setFocusable(false);
		return table;
	}
}
