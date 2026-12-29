package unbbayes.gui.table;

import java.awt.GraphicsEnvironment;
import java.util.Locale;
import java.util.function.BiConsumer;

import javax.swing.JOptionPane;
import javax.swing.JTable;
import javax.swing.event.TableModelEvent;
import javax.swing.event.TableModelListener;
import javax.swing.table.TableModel;

import unbbayes.prs.INode;
import unbbayes.prs.bn.PotentialTable;
import unbbayes.util.Debug;

/**
 * Stores what is typed or pasted into a node's table: a state's name from the first column, a number from the others. Used by
 * the plain table and by the one with pages.
 * <p>
 * Afterwards the cell shows what is stored, also when the text wasn't a number and the old one stays (issue #4426).
 */
abstract class CptTableListener implements TableModelListener {

	/** Tells the user why a cell keeps its number; a test puts its own here, because a dialog waits for a click. */
	static BiConsumer<JTable, String> teller = CptTableListener::showMessage;

	private final JTable table;
	/** True while this listener writes a cell itself: that text isn't stored again. */
	private boolean writing;

	CptTableListener(JTable table) {
		this.table = table;
	}

	/** @return the table to write to, or null */
	abstract PotentialTable potentialTable();

	/** @return the index of the first value shown, which isn't 0 on a later page */
	abstract int firstCell();

	@Override
	public void tableChanged(TableModelEvent e) {
		if (writing || e.getType() != TableModelEvent.UPDATE || e.getColumn() < 0) {
			return;
		}
		PotentialTable potentials = potentialTable();
		if (potentials == null || potentials.getVariablesSize() <= 0) {
			Debug.println("No probabilistic table found");
			return;
		}
		TableModel model = (TableModel) e.getSource();
		int row = e.getLastRow();
		int column = e.getColumn();
		INode node = potentials.getVariableAt(0);
		String text = String.valueOf(model.getValueAt(row, column));
		if (column == 0) {
			int state = row - (model.getRowCount() - node.getStatesSize());
			if (text.trim().isEmpty()) {
				write(model, node.getStateAt(state), row, column);
			} else {
				node.setStateAt(text, state);
			}
			return;
		}
		int cell = firstCell() + (column - 1) * node.getStatesSize() + row;
		Locale locale = Locale.getDefault();
		TableNumber number = TableNumber.read(text, locale);
		if (number.isNumber()) {
			potentials.setValue(cell, number.getValue());
		}
		float stored = potentials.getValue(cell);
		write(model, TableNumber.show(stored, locale), row, column);
		// an emptied cell just gets its number back
		if (!number.isNumber() && !text.trim().isEmpty()) {
			teller.accept(table, TableNumber.message("tableCellKeeps", number.getProblem(), TableNumber.exact(stored, locale)));
		}
	}

	private void write(TableModel model, String text, int row, int column) {
		if (text.equals(model.getValueAt(row, column))) {
			return;
		}
		writing = true;
		try {
			model.setValueAt(text, row, column);
		} finally {
			writing = false;
		}
	}

	private static void showMessage(JTable table, String why) {
		if (!GraphicsEnvironment.isHeadless()) {
			JOptionPane.showMessageDialog(table, why, CptTableModel.resource("nothingChangedTitle"), JOptionPane.INFORMATION_MESSAGE);
		}
	}
}
