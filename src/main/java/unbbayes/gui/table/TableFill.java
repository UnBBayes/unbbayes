package unbbayes.gui.table;

import java.text.DecimalFormat;
import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.TableCheck;

/**
 * The entries of the menu <i>Fill</i> under the canvas, in the window of Core 5.0 (#2987). Each one works on the whole table of a
 * node. <i>Make every column add up to 1</i> goes by {@link TableCheck}: a column that adds up to 1 but for rounding is left as it is.
 * <i>Share what is left</i> fills the cells that are 0, however little is left.
 */
public enum TableFill {

	/** divides each column that doesn't add up by its total; a column of zeros gets the same probability for every state */
	ADD_UP("tableFillAddUp"),
	/** shares equally what a column lacks to add up to 1 among its zeros */
	SHARE("tableFillShare"),
	/** the same probability for every state, in every column */
	SAME("tableFillSame");

	/** more numbers than this don't go on the line of the menu */
	private static final int MOST_NUMBERS = 6;
	/** what is left of a column can be this small and still be only float noise */
	private static final double NOISE = 1e-6;

	private final String key;

	TableFill(String key) {
		this.key = key;
	}

	/** @return the key of the entry's name among the words of the window, which also names the step of Undo */
	public String key() {
		return key;
	}

	/** @return why the entry can't do anything with this table, or null if it can */
	public String offReason(PotentialTable table, ResourceBundle words) {
		if (this == SAME) {
			return null;
		}
		for (TableCheck.Column column : TableCheck.wrongColumnsOf(table)) {
			if (!column.getKind().canBeScaled()) {
				return MessageFormat.format(words.getString("tableFillCorrectFirst"), column.getIndex() + 1);
			}
		}
		if (this == ADD_UP) {
			return TableCheck.wrongColumnsOf(table).isEmpty() ? words.getString("tableFillAllAddUp") : null;
		}
		return shared(table).isEmpty() ? words.getString("tableFillNoZeros") : null;
	}

	/** @return the line under the entry's name, which says what will happen; only for a table where the entry isn't off */
	public String describe(PotentialTable table, ResourceBundle words) {
		if (this == ADD_UP) {
			return words.getString("tableFillAddUpDoes");
		}
		NumberFormat format = NumberFormat.getInstance();
		format.setMaximumFractionDigits(4);
		if (this == SAME) {
			return MessageFormat.format(words.getString("tableFillSameDoes"), format.format(1d / states(table)));
		}
		Map<Integer, float[]> shared = shared(table);
		int states = states(table);
		int zeros = 0; // those of the table that get a number
		for (Integer column : shared.keySet()) {
			for (int i = 0; i < states; i++) {
				zeros += table.getValue(column * states + i) == 0 ? 1 : 0;
			}
		}
		if (shared.size() != 1) {
			return MessageFormat.format(words.getString("tableFillShareMany"), zeros, shared.size());
		}
		Map.Entry<Integer, float[]> only = shared.entrySet().iterator().next();
		if (only.getValue().length > MOST_NUMBERS) {
			return MessageFormat.format(words.getString(zeros == 1 ? "tableFillShareColumnOne" : "tableFillShareColumn"), zeros,
					only.getKey() + 1);
		}
		List<String> numbers = new ArrayList<String>();
		for (float value : only.getValue()) {
			numbers.add(numberOf(value));
		}
		// with a decimal comma, a comma between the numbers couldn't be told from the one inside them
		boolean comma = format instanceof DecimalFormat && ((DecimalFormat) format).getDecimalFormatSymbols().getDecimalSeparator() == ',';
		return MessageFormat.format(words.getString("tableFillShareOne"), only.getKey() + 1,
				String.join(comma ? "; " : ", ", numbers));
	}

	/** @return the number as a cell shows it, with all its digits where that would read as 1 and it isn't 1 */
	private static String numberOf(float value) {
		Locale locale = Locale.getDefault();
		String shown = TableNumber.show(value, locale);
		return value != 1 && shown.equals(TableNumber.show(1, locale)) ? TableNumber.exact(value, locale) : shown;
	}

	/** Changes the numbers of the table. It does nothing where {@link #offReason} has a reason. */
	public void apply(PotentialTable table) {
		int states = states(table);
		if (this == SAME) {
			for (int i = 0; i < table.tableSize(); i++) {
				table.setValue(i, 1f / states);
			}
		} else if (TableCheck.wrongColumnsOf(table).stream().allMatch(column -> column.getKind().canBeScaled())) {
			if (this == ADD_UP) {
				TableCheck.wrongColumnsOf(table).forEach(TableCheck.Column::makeAddUpTo1);
			} else {
				shared(table).forEach((index, values) -> {
					for (int i = 0; i < values.length; i++) {
						table.setValue(index * values.length + i, values[i]);
					}
				});
			}
		}
	}

	private static int states(PotentialTable table) {
		return table.getVariableAt(0).getStatesSize();
	}

	/** @return the new numbers of each column that has both a zero and something left, by the column's index */
	private static Map<Integer, float[]> shared(PotentialTable table) {
		int states = states(table);
		Map<Integer, float[]> ret = new LinkedHashMap<Integer, float[]>();
		for (int column = 0; column < table.tableSize() / states; column++) {
			float[] values = new float[states];
			double sum = 0;
			int zeros = 0;
			for (int i = 0; i < states; i++) {
				values[i] = table.getValue(column * states + i);
				sum += values[i];
				zeros += values[i] == 0 ? 1 : 0; // a small number that was typed is not a zero
			}
			if (zeros == 0 || !(1 - sum > NOISE)) {
				continue; // no cell to fill, or nothing left
			}
			float share = (float) ((1 - sum) / zeros);
			for (int i = 0; i < states; i++) {
				values[i] = values[i] == 0 ? share : values[i];
			}
			ret.put(column, values);
		}
		return ret;
	}
}
