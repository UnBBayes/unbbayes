package unbbayes.gui.table;

import unbbayes.prs.id.UtilityNode;
import java.util.function.Consumer;
import unbbayes.gui.WindowStyle;
import unbbayes.prs.bn.ProbabilisticNode;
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
public abstract class CptTableListener implements TableModelListener {

	/** Tells the user why a cell keeps its number; a test puts its own here, because a dialog waits for a click. */
	static BiConsumer<JTable, String> teller = CptTableListener::showMessage;
	/**
	 * A client property of the table: a {@code Consumer<String>} that shows the sentence where the table is, so no dialog
	 * opens. The new window puts it there (#2987).
	 */
	public static final String SAY = "unbbayes.gui.table.say";

	/** A client property of the table, set when something that was typed or pasted didn't count: the keys then stay there. */
	static final String REFUSED = "unbbayes.gui.table.refused";

	/** Says why nothing changed: beside the table if it has a place for that, otherwise as before. */
	@SuppressWarnings("unchecked")
	static void tell(JTable table, String why) {
		table.putClientProperty(REFUSED, Boolean.TRUE);
		Object place = table.getClientProperty(SAY);
		if (place instanceof Consumer) {
			((Consumer<String>) place).accept(why);
		} else {
			teller.accept(table, why);
		}
	}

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
		if (column == 0 && node instanceof UtilityNode && WindowStyle.current() == WindowStyle.NEW) {
			// the label Value, which a paste can write to although the cell can't be edited: it renames nothing
			write(model, CptTableModel.resource("modelTableValue"), row, column);
			return;
		}
		if (column == 0) {
			int state = row - (model.getRowCount() - node.getStatesSize());
			if (text.trim().isEmpty()) {
				write(model, node.getStateAt(state), row, column);
			} else {
				if (WindowStyle.current() == WindowStyle.NEW && isAnotherState(node, text, state)) {
					write(model, node.getStateAt(state), row, column);
					tell(table, TableNumber.message("tableStateTaken", text));
				} else {
					node.setStateAt(text, state);
				}
			}
			return;
		}
		int cell = firstCell() + (column - 1) * node.getStatesSize() + row;
		Locale locale = Locale.getDefault();
		TableNumber number = TableNumber.read(text, locale);
		boolean belowZero = number.isNumber() && number.getValue() < 0 && isNewProbability(node);
		boolean changed = number.isNumber() && number.getValue() != potentials.getValue(cell);
		if (number.isNumber() && !belowZero) {
			potentials.setValue(cell, number.getValue());
			// a number that was typed, not pasted, fills in the other one of two states; a cell that was only opened doesn't
			if (changed && table.isEditing() && node.getStatesSize() == 2 && isNewProbability(node) && number.getValue() <= 1) {
				int other = cell - row + 1 - row;
				potentials.setValue(other, 1 - number.getValue());
				write(model, TableNumber.show(potentials.getValue(other), locale), 1 - row, column);
			}
		}
		float stored = potentials.getValue(cell);
		write(model, TableNumber.show(stored, locale), row, column);
		// an emptied cell just gets its number back
		if (belowZero) {
			tell(table, TableNumber.message("tableCellKeeps", TableNumber.message("tableBelowZero"), TableNumber.exact(stored, locale)));
		} else if (!number.isNumber() && !text.trim().isEmpty()) {
			tell(table, TableNumber.message("tableCellKeeps", number.getProblem(), TableNumber.exact(stored, locale)));
		}
	}

	/** @return whether a number below 0 can't be typed into this node's table: in the new window, a table of probabilities */
	static boolean isNewProbability(INode node) {
		return WindowStyle.current() == WindowStyle.NEW && node instanceof ProbabilisticNode;
	}

	private static boolean isAnotherState(INode node, String name, int state) {
		for (int i = 0; i < node.getStatesSize(); i++) {
			if (i != state && name.trim().equals(node.getStateAt(i))) {
				return true;
			}
		}
		return false;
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
