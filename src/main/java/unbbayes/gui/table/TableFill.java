package unbbayes.gui.table;

import java.text.MessageFormat;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.ResourceBundle;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.TableCheck;

/**
 * The entries of the menu <i>Fill</i> under the canvas, in the window of Core 5.0 (#2987). Each one works on the whole table of a
 * node. What a column is worth is {@link TableCheck}'s word: a column that adds up to 1 but for rounding is left as it is.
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
	private static final float ZERO = 1e-6f;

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
		if (shared.size() != 1) {
			return MessageFormat.format(words.getString("tableFillShareMany"), shared.size());
		}
		Map.Entry<Integer, float[]> only = shared.entrySet().iterator().next();
		if (only.getValue().length > MOST_NUMBERS) {
			return MessageFormat.format(words.getString("tableFillShareColumn"), only.getKey() + 1);
		}
		List<String> numbers = new ArrayList<String>();
		for (float value : only.getValue()) {
			numbers.add(format.format(value));
		}
		return MessageFormat.format(words.getString("tableFillShareOne"), only.getKey() + 1, String.join(", ", numbers));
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
		for (TableCheck.Column column : TableCheck.wrongColumnsOf(table)) {
			if (!column.getKind().canBeScaled() || column.getSum() >= 1) {
				continue; // a column with more than 1 has nothing left
			}
			float[] values = new float[states];
			int zeros = 0;
			for (int i = 0; i < states; i++) {
				values[i] = table.getValue(column.getIndex() * states + i);
				zeros += Math.abs(values[i]) <= ZERO ? 1 : 0;
			}
			if (zeros == 0) {
				continue;
			}
			float share = (float) ((1 - column.getSum()) / zeros);
			for (int i = 0; i < states; i++) {
				values[i] = Math.abs(values[i]) <= ZERO ? share : values[i];
			}
			ret.put(column.getIndex(), values);
		}
		return ret;
	}
}
