package unbbayes.gui.table.extension;

import java.awt.GraphicsEnvironment;
import java.util.Locale;
import java.util.function.Consumer;

import javax.swing.JOptionPane;

import unbbayes.gui.table.CptTableModel;
import unbbayes.gui.table.TableNumber;
import unbbayes.util.extension.bn.inference.NoisyMaxTexts;

/**
 * The cells of a Noisy-MAX table, or of its table of weights: a name in the first column, then numbers, which are read and written
 * with the rules of the other tables of UnBBayes (issue #4474).
 * <p>
 * The model keeps each number whole. A cell shows up to four decimals of it, while copying and editing take all of it
 * ({@link CptTableModel#exactText}), and a paste with a text that can be read in two ways changes nothing. A text like that typed
 * into a cell is refused with a message that names both readings, and the cell keeps its number.
 */
class NumberCellsModel extends CptTableModel {

	private static final long serialVersionUID = 1L;

	/** Tells the user why a number stays as it was; a test puts its own here, because a dialog waits for a click. */
	static Consumer<String> teller = NumberCellsModel::showMessage;

	/** by row and column; null where the cell has no number */
	private final Float[][] numbers;

	/**
	 * @param names   the first column
	 * @param values  the numbers, by row and column; column 0 is not read
	 * @param columns the headers
	 */
	NumberCellsModel(String[] names, float[][] values, String[] columns) {
		super(null);
		numbers = new Float[names.length][columns.length];
		String[][] shown = new String[names.length][columns.length];
		for (int row = 0; row < names.length; row++) {
			shown[row][0] = names[row];
			for (int column = 1; column < columns.length; column++) {
				numbers[row][column] = values[row][column];
				shown[row][column] = TableNumber.show(values[row][column], Locale.getDefault());
			}
		}
		setDataVector(shown, columns);
	}

	@Override
	public Float numberAt(int row, int column) {
		return numbers != null && row >= 0 && row < numbers.length && column >= 1 && column < numbers[row].length ? numbers[row][column] : null;
	}

	@Override
	public void setValueAt(Object value, int row, int column) {
		Float old = numberAt(row, column);
		if (old == null) {
			super.setValueAt(value, row, column);
			return;
		}
		String text = value == null ? "" : value.toString();
		TableNumber number = TableNumber.read(text, Locale.getDefault());
		if (number.isNumber()) {
			numbers[row][column] = accept(number.getValue());
			super.setValueAt(TableNumber.show(numbers[row][column], Locale.getDefault()), row, column);
		} else if (!text.trim().isEmpty()) {
			// an emptied cell just keeps its number
			refuse(number, old);
		}
	}

	/** @return the number that a cell stores for this one */
	protected float accept(float typed) {
		return typed;
	}

	/** Tells the user what is wrong with a text, and the number that stays. */
	static void refuse(TableNumber number, float kept) {
		teller.accept(number.getProblem() + " " + NoisyMaxTexts.get("cellKeeps") + " " + TableNumber.exact(kept, Locale.getDefault()) + ".");
	}

	private static void showMessage(String why) {
		if (!GraphicsEnvironment.isHeadless()) {
			JOptionPane.showMessageDialog(null, why, "UnBBayes", JOptionPane.INFORMATION_MESSAGE);
		}
	}
}
