package unbbayes.prs.bn.cpt.impl;

import java.util.Locale;
import java.util.ResourceBundle;

import unbbayes.prs.bn.PotentialTable;
import unbbayes.prs.bn.ProbabilisticTableProxy;
import unbbayes.prs.bn.cpt.ITableFunction;
import unbbayes.util.Debug;
import unbbayes.util.ResourceController;

/**
 * Normalizes each column of a table (one distribution of the owner variable, the variable at
 * index 0, per configuration of the others) so it sums to 1. A column of zeros becomes uniform.
 * <p>
 * By default every column is divided by its sum, as it always was. With
 * {@link #NormalizeTableFunction(boolean) the opt-in constructor} a column that already sums to 1
 * within float rounding is left exactly as it is (#863).
 * Dividing it by its float sum (e.g. 0.39 + 0.41 + 0.2 = 0.99999994f) would only move its values
 * in the last bits (0.39 becomes 0.39000002), and every compile calls this on every CPT (through
 * {@link unbbayes.prs.bn.JunctionTreeAlgorithm#ensureState}), so the tables a user entered
 * changed a little with each compile.
 */
public class NormalizeTableFunction implements ITableFunction {
	
	private ResourceBundle resource;

	/** If true, columns already within float rounding of 1 are left untouched (#863). */
	private final boolean keepNearlyNormalized;

	/** Default behaviour: every column is divided by its sum (bit-identical to before #863). */
	public NormalizeTableFunction() {
		this(false);
	}

	/**
	 * @param keepNearlyNormalized if true, a column whose float sum is within rounding of 1 is
	 * left exactly as it is, instead of being divided by that sum (#863). Used by
	 * {@link unbbayes.prs.bn.JunctionTreeAlgorithm#ensureState}; other callers keep the default.
	 */
	public NormalizeTableFunction(boolean keepNearlyNormalized) {
		this.keepNearlyNormalized = keepNearlyNormalized;
		try {
			this.resource = ResourceController.newInstance().getBundle(
					unbbayes.prs.bn.cpt.impl.resources.Resources.class.getName(),
					Locale.getDefault(),
					this.getClass().getClassLoader());
		} catch (Throwable t) {
			Debug.println(getClass(), "Could not normalize table", t);
		}
	}

	/**
	 * How far a column's float sum may be from 1 and still count as normalized, per state of the
	 * column: each value carries up to half an ulp of representation error, and each addition up
	 * to half an ulp of rounding, so the sum of n values that are a distribution is within about
	 * n ulps of 1. Twice that leaves room, and normalizing such a column would change nothing but
	 * rounding anyway.
	 */
	static final float TOLERANCE_PER_STATE = 2 * Math.ulp(1f);

	/**
	 * Normalizes every column of {@code table} (skipping those already within float rounding of 1
	 * when {@code keepNearlyNormalized} is set, see the class comment); a column of zeros becomes
	 * uniform.
	 */
	public void applyFunction(PotentialTable table) {
		// just for optimization
		if ((table instanceof ProbabilisticTableProxy)
				&& !((ProbabilisticTableProxy) table).isInitialized()) {
			// There's no need to normalize a temporary proxy
			return;
		}

		// size of this table
		int tableSize = table.tableSize();

		// variables included in this table
		if (table.getVariablesSize() <= 0) {
			// nothing to normalize
			return;
		}

		// number of states of owner (node at index 0) of this table
		int numStates = table.getVariableAt(0).getStatesSize();
		if (numStates == 0) {
			// nothing to normalize...
			return;
		}

		// iterate on the columns of this table
		for (int columnBaseIndex = 0; columnBaseIndex < tableSize; columnBaseIndex += numStates) {

			// calculate sum of current column
			float sum = 0f;
			for (int columnOffset = 0; columnOffset < numStates; columnOffset++) {
				sum += table.getValue(columnBaseIndex + columnOffset);
			}

			if (keepNearlyNormalized && Math.abs(sum - 1f) <= numStates * TOLERANCE_PER_STATE) {
				// already a distribution: dividing by a sum this close to 1 would only add
				// rounding noise to values the user entered (#863)
				continue;
			}

			// normalize current column
			for (int offset = 0; offset < numStates; offset++) {
				float valueToSet = 0f;
				if (sum == 0f) {
					// All values in the column were zero.
					// Use uniform distribution in this case.
					valueToSet = 1f / numStates;
				} else {
					valueToSet = table.getValue(columnBaseIndex + offset) / sum;
				}
				table.setValue(columnBaseIndex + offset, valueToSet);
			}
		}
	}

	public String getFunctionName() {
		return resource.getString("normalizeFunction");
	}
	
	public String toString() {
		return getFunctionName();
	}

	public int compareTo(ITableFunction o) {
		return this.toString().compareTo(o.toString());
	}

}
